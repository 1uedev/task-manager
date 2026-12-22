#!/usr/bin/env bash
# The emulated LAN link of the browser measurement (TASK-134, DEC-164, rule 1; closes F8 of the review of TASK-104 as far
# as an emulation can; reworked in TASK-168, DEC-198, after F4 of the Codex review of TASK-134). Only the TCP traffic of the
# application port between a browser on the host and the application container is delayed and limited in bandwidth: a queue
# discipline "prio" with the handle 7a11: and a filter on the protocol TCP and the port sends it into a "netem" band with a
# fixed delay and rate, on the way into the container (on the host side of its veth pair) and on the way out (inside its
# network namespace). Traffic to the database, other ports and IPv6 stay untouched (the filter is an IPv4 filter; the
# application is published on IPv4 only). This is an emulation on one machine, not a measurement over a real network; the
# report says so.
#
#   tools/measure/lan.sh up CONTAINER DELAY_MS RATE_MBIT [both|in|out]   shape the ports (default 8080) of the container; "in"
#                                                                        shapes only the way into the container, "out" only the way out
#   tools/measure/lan.sh down CONTAINER                    remove the shaping again and check that it is gone
#   tools/measure/lan.sh show CONTAINER                    print the queue disciplines and filters of both ends
#   tools/measure/lan.sh counters CONTAINER                packets that went through the delayed band: "host=N inside=M"
#   tools/measure/lan.sh probe HOST:PORT [PATH] [N]        mean time to the first byte of N requests in ms; every answer must be 200
#   tools/measure/lan.sh throughput HOST:PORT PATH BYTES   speed of one download in Mbit/s; a 200 with exactly BYTES bytes
#
# LAN_PORTS (default "8080") lists the ports the filters cover. The script only replaces a root queue discipline that is its own
# (handle 7a11:) or one that every interface has by default (noqueue, pfifo_fast, fq_codel, mq, pfifo, fq); a queue
# discipline of anybody else makes "up" refuse without changing anything. A failure while setting up removes what was
# set up. "down" removes only its own and says so if something of it is still there.
#
# Needs root rights (sudo) and the kernel modules sch_netem, sch_prio and cls_u32, which GitHub hosted runners offer.
set -euo pipefail

ports=${LAN_PORTS:-8080}
ours=7a11
command=${1:-}
usage() { sed -n '2,/^set -euo/p' "$0" | sed '$d' >&2; exit 2; }

inside() { sudo nsenter -t "$pid" -n "$@"; }
# $1 = "host" or "inside"; runs a command on that end
at() {
  local where=$1
  shift
  if [ "$where" = inside ]; then inside "$@"; else sudo "$@"; fi
}
locate() {
  [ -n "${container:-}" ] || usage
  pid=$(docker inspect -f '{{.State.Pid}}' "$container" 2> /dev/null || true)
  if [ -z "$pid" ] || [ "$pid" = 0 ]; then
    gone=1
    return 1
  fi
  # /sys shows the interfaces of the host even inside the namespace, so the peer index comes from ip: "N: eth0@ifM: ...".
  index=$(inside ip -o link show eth0 | sed -n 's/^[0-9]*: eth0@if\([0-9]*\):.*/\1/p')
  [ -n "$index" ] || { echo "lan: eth0 of $container is no veth end" >&2; exit 1; }
  host_dev=$(ip -o link | awk -F'[: @]+' -v index_="$index" '$1 == index_ { print $2 }')
  [ -n "$host_dev" ] || { echo "lan: no host end of the veth pair with the index $index" >&2; exit 1; }
}
# The state of the root queue discipline of an end: ours, default (nobody's) or foreign.
state_of() {
  local where=$1 dev=$2 line
  line=$(at "$where" tc qdisc show dev "$dev" root 2> /dev/null || true)
  case "$line" in
    *"qdisc prio $ours:"*) echo ours ;;
    "") echo default ;;
    *) if grep -Eq '^qdisc (noqueue|fq_codel|pfifo_fast|mq|pfifo|fq) ' <<< "$line"; then echo default; else echo foreign; fi ;;
  esac
}
# $1 = "host" or "inside", $2 = device, $3 = u32 match ("dport" on the way in, "sport" on the way out)
shape() {
  local where=$1 dev=$2 match=$3 port
  if [ "$(state_of "$where" "$dev")" = ours ]; then
    at "$where" tc qdisc del dev "$dev" root || return 1
  fi
  at "$where" tc qdisc add dev "$dev" root handle "$ours": prio bands 3 priomap 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 || return 1
  at "$where" tc qdisc add dev "$dev" parent "$ours":3 handle 30: netem delay "${delay}ms" rate "${rate}mbit" limit 20000 || return 1
  for port in $ports; do
    at "$where" tc filter add dev "$dev" protocol ip parent "$ours": prio 1 u32 match ip protocol 6 0xff match ip "$match" "$port" 0xffff flowid "$ours":3 || return 1
  done
}
clear_dev() {
  local where=$1 dev=$2
  if [ "$(state_of "$where" "$dev")" = ours ]; then
    at "$where" tc qdisc del dev "$dev" root 2> /dev/null || true
  fi
}
# Packets that went through the netem band of an end ("0" without the band).
sent_of() {
  local where=$1 dev=$2
  # The output of tc is read completely first: an awk that exits early would end tc with SIGPIPE under pipefail (TASK-169, H3).
  local text
  text=$(at "$where" tc -s qdisc show dev "$dev" 2> /dev/null)
  awk '/^qdisc netem/ { band = 1; next } band && /Sent/ { print $4; found = 1; exit } END { if (!found) print 0 }' <<< "$text"
}

case "$command" in
  up)
    container=${2:-}; delay=${3:-}; rate=${4:-}; directions=${5:-both}
    [[ "$delay" =~ ^[0-9]+$ ]] && [[ "$rate" =~ ^[0-9]+$ ]] && [[ "$directions" =~ ^(both|in|out)$ ]] || usage
    for port in $ports; do [[ "$port" =~ ^[0-9]+$ ]] || usage; done
    sudo modprobe sch_netem sch_prio cls_u32
    gone=0
    locate || { echo "lan: the container $container does not run" >&2; exit 1; }
    # Nothing is changed while an end belongs to somebody else.
    for end in "host $host_dev" "inside eth0"; do
      set -- $end
      if [ "$(state_of "$1" "$2")" = foreign ]; then
        echo "lan: the root queue discipline of $2 ($1) is not ours and not a default one; refusing to replace it" >&2
        exit 1
      fi
    done
    set +e
    ok=1
    if [ "$directions" != out ]; then shape host "$host_dev" dport || ok=0; fi
    if [ "$ok" = 1 ] && [ "$directions" != in ]; then shape inside eth0 sport || ok=0; fi
    # What was asked for must really be there.
    if [ "$ok" = 1 ] && [ "$directions" != out ] && [ "$(state_of host "$host_dev")" != ours ]; then ok=0; fi
    if [ "$ok" = 1 ] && [ "$directions" != in ] && [ "$(state_of inside eth0)" != ours ]; then ok=0; fi
    set -e
    if [ "$ok" != 1 ]; then
      echo "lan: setting up the link failed; removing what was set up" >&2
      clear_dev host "$host_dev"
      clear_dev inside eth0
      exit 1
    fi
    echo "lan: ports $ports of $container ($directions): TCP delayed by ${delay} ms each way and limited to ${rate} Mbit/s (host end $host_dev)"
    ;;
  down)
    container=${2:-}
    gone=0
    if ! locate; then
      echo "lan: the container ${container:-} is gone; its interfaces went with it, nothing to remove"
      exit 0
    fi
    clear_dev host "$host_dev"
    clear_dev inside eth0
    left=
    [ "$(state_of host "$host_dev")" != ours ] || left="$left $host_dev"
    [ "$(state_of inside eth0)" != ours ] || left="$left eth0(inside)"
    if [ -n "$left" ]; then
      echo "lan: the shaping of $container is still in place on:$left" >&2
      exit 1
    fi
    echo "lan: shaping of $container removed"
    ;;
  show)
    container=${2:-}
    gone=0
    locate || { echo "lan: the container ${container:-} does not run" >&2; exit 1; }
    echo "-- host end $host_dev"
    sudo tc qdisc show dev "$host_dev"
    sudo tc filter show dev "$host_dev" parent "$ours":
    echo "-- eth0 inside $container"
    inside tc qdisc show dev eth0
    inside tc filter show dev eth0 parent "$ours":
    ;;
  counters)
    container=${2:-}
    gone=0
    locate || { echo "lan: the container ${container:-} does not run" >&2; exit 1; }
    echo "host=$(sent_of host "$host_dev") inside=$(sent_of inside eth0)"
    ;;
  probe)
    address=${2:-}
    path=${3:-/actuator/health/liveness}
    count=${4:-30}
    [ -n "$address" ] || usage
    # Requests on new connections to the address; each one crosses the shaped link in both directions when the port is
    # shaped. Every answer must be a 200: a failing answer says nothing about the link (TASK-168, F4).
    for _ in $(seq "$count"); do
      curl -s -o /dev/null -w '%{http_code} %{time_starttransfer}\n' --max-time 10 "http://$address$path"
    done | awk '$1 != 200 { bad++ } { sum += $2 } END { if (bad || !NR) { print "lan: " (bad + 0) " of " NR " probe requests did not answer 200" > "/dev/stderr"; exit 1 } printf "%.2f\n", sum / NR * 1000 }'
    ;;
  throughput)
    address=${2:-}
    path=${3:-}
    expected=${4:-}
    [ -n "$address" ] && [ -n "$path" ] && [ -n "$expected" ] || usage
    # One download of a file of known size; the answer must be a 200 with exactly that many bytes. Prints Mbit/s.
    curl -s -o /dev/null -w '%{http_code} %{size_download} %{speed_download}\n' --max-time 120 "http://$address$path" \
      | awk -v want="$expected" '$1 != 200 || $2 != want { print "lan: the download answered " $1 " with " $2 " of " want " bytes" > "/dev/stderr"; exit 1 } { printf "%.1f\n", $3 * 8 / 1000000 }'
    ;;
  *) usage ;;
esac
