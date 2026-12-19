#!/usr/bin/env bash
# The emulated LAN link of the browser measurement (TASK-134, DEC-164, rule 1; closes F8 of the review of TASK-104 as far
# as an emulation can). Only the traffic of the application port between a browser on the host and the application
# container is delayed and limited in bandwidth: a queue discipline "prio" with a filter on the port sends it into a
# "netem" band with a fixed delay and rate, on the way into the container (on the host side of its veth pair) and on the
# way out (inside its network namespace). Traffic to the database and every other port stays untouched. This is an
# emulation on one machine, not a measurement over a real network; the report says so.
#
#   tools/measure/lan.sh up CONTAINER DELAY_MS RATE_MBIT   shape the application port 8080 of the container
#   tools/measure/lan.sh down CONTAINER                    remove the shaping again
#   tools/measure/lan.sh show CONTAINER                    print the queue disciplines of both ends
#   tools/measure/lan.sh probe HOST:PORT                   mean time to the first byte of a health request in milliseconds
#
# Needs root rights (sudo) and the kernel modules sch_netem, sch_prio and cls_u32, which GitHub hosted runners offer.
set -euo pipefail

port=8080
command=${1:-}
usage() { sed -n '2,/^set -euo/p' "$0" | sed '$d' >&2; exit 2; }

inside() { sudo nsenter -t "$pid" -n "$@"; }
locate() {
  [ -n "${container:-}" ] || usage
  pid=$(docker inspect -f '{{.State.Pid}}' "$container")
  [ -n "$pid" ] && [ "$pid" != 0 ] || { echo "lan: the container $container does not run" >&2; exit 1; }
  # /sys shows the interfaces of the host even inside the namespace, so the peer index comes from ip: "N: eth0@ifM: ...".
  index=$(inside ip -o link show eth0 | sed -n 's/^[0-9]*: eth0@if\([0-9]*\):.*/\1/p')
  [ -n "$index" ] || { echo "lan: eth0 of $container is no veth end" >&2; exit 1; }
  host_dev=$(ip -o link | awk -F'[: @]+' -v index_="$index" '$1 == index_ { print $2 }')
  [ -n "$host_dev" ] || { echo "lan: no host end of the veth pair with the index $index" >&2; exit 1; }
}
# $1 = "host" or "inside", $2 = device, $3 = u32 match ("dport" on the way in, "sport" on the way out)
shape() {
  local where=$1 dev=$2 match=$3 run=(sudo)
  [ "$where" = inside ] && run=(sudo nsenter -t "$pid" -n)
  "${run[@]}" tc qdisc del dev "$dev" root 2> /dev/null || true
  "${run[@]}" tc qdisc add dev "$dev" root handle 1: prio bands 3 priomap 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1
  "${run[@]}" tc qdisc add dev "$dev" parent 1:3 handle 30: netem delay "${delay}ms" rate "${rate}mbit" limit 20000
  "${run[@]}" tc filter add dev "$dev" protocol ip parent 1: prio 1 u32 match ip "$match" "$port" 0xffff flowid 1:3
}
clear_dev() {
  local where=$1 dev=$2 run=(sudo)
  [ "$where" = inside ] && run=(sudo nsenter -t "$pid" -n)
  "${run[@]}" tc qdisc del dev "$dev" root 2> /dev/null || true
}

case "$command" in
  up)
    container=${2:-}; delay=${3:-}; rate=${4:-}
    [[ "$delay" =~ ^[0-9]+$ ]] && [[ "$rate" =~ ^[0-9]+$ ]] || usage
    sudo modprobe sch_netem sch_prio cls_u32
    locate
    shape host "$host_dev" dport
    shape inside eth0 sport
    echo "lan: port $port of $container delayed by ${delay} ms each way and limited to ${rate} Mbit/s (host end $host_dev)"
    ;;
  down)
    container=${2:-}
    locate
    clear_dev host "$host_dev"
    clear_dev inside eth0
    echo "lan: shaping of $container removed"
    ;;
  show)
    container=${2:-}
    locate
    echo "-- host end $host_dev"
    sudo tc qdisc show dev "$host_dev"
    sudo tc filter show dev "$host_dev" parent 1:
    echo "-- eth0 inside $container"
    inside tc qdisc show dev eth0
    inside tc filter show dev eth0 parent 1:
    ;;
  probe)
    address=${2:-}
    [ -n "$address" ] || usage
    # Thirty requests on new connections to the published port; each one crosses the shaped link in both directions, so the
    # difference between a run with and without shaping shows that the emulation is in effect.
    for _ in $(seq 30); do
      curl -s -o /dev/null -w '%{time_starttransfer}\n' --max-time 5 "http://$address/actuator/health/liveness"
    done | awk '{ sum += $1 } END { printf "%.2f\n", sum / NR * 1000 }'
    ;;
  *) usage ;;
esac
