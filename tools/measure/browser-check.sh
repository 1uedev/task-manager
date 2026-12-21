#!/usr/bin/env bash
# The browser measurement over an emulated LAN link (TASK-134, DEC-164, rule 1; F8 of the review of TASK-104). It starts
# the application with PostgreSQL from the compose file of the restore drill, puts the reference stock under it
# (20 projects, 90,000 tickets, 100 accounts, wiki pages, requirements), and runs the browser measurement of the search
# (frontend/tests/measure/search-browser.mjs: Chrome from the click until the first page of the answer is visible) twice
# against the same installation: once over the loopback of the machine, once with the traffic of the application port
# delayed and limited by tools/measure/lan.sh. The difference between the two is what the emulated link costs.
#
# The shaping is an emulation on one machine: delay and bandwidth are fixed values, no loss, no jitter, no real switch
# or WLAN. Only synthetic data. The frontend dependencies must be installed (npm ci in frontend).
#
# Proofs of the emulated link (TASK-168, F4 of the Codex review of TASK-134), evaluated by tools/measure/linkproof.py:
# every direction on its own (in, out) and both together get a delay proof with curl on the application port, a control
# port that is not shaped (8082) that must stay as it was, the packet counters of the delayed band on both ends, and a
# download of a file of known size over a shaped copy port (8081) and over the control port. Every probe answer must be a
# 200. The proofs run in the network namespace of the container with a throwaway web server of the host; the browser proof
# (p50 of the plain requests of the page at least one delay longer) cannot tell directions apart and says so.
#
#   tools/measure/browser-check.sh
#
# MEASURE_BROWSER_RESULTS (default browser-results), MEASURE_REPETITIONS (200), MEASURE_LAN_DELAY_MS (2 each way, so a
# round trip of 4 ms), MEASURE_LAN_RATE_MBIT (100), MEASURE_REFERENCE_ARGS (narrows the stock for a smoke run),
# RESTORE_CHECK_SKIP_BUILD=1 (the image task-manager:demo exists).
set -euo pipefail
cd "$(dirname "$0")/../.."

compose=tools/restore/compose.restore.yaml
# A project name of its own per run, so that two runs on one machine never take down each other's volumes (F4).
project=${MEASURE_BROWSER_PROJECT:-tm-measure-browser-$$}
export COMPOSE_PROJECT_NAME=$project
free_port() { python3 -I -c 'import socket; s = socket.socket(); s.bind(("127.0.0.1", 0)); print(s.getsockname()[1])'; }
export TASK_MANAGER_PORT=${TASK_MANAGER_PORT:-$(free_port)}
secret() { printf 'measure-%s' "$(head -c 18 /dev/urandom | base64 | tr -d '/+=')"; }
export TASK_MANAGER_DB_PASSWORD="${TASK_MANAGER_DB_PASSWORD:-$(secret)}"
export TASK_MANAGER_DEMO_PASSWORD="${TASK_MANAGER_DEMO_PASSWORD:-$(secret)}"
export TASK_MANAGER_BACKUP_PASSWORD="${TASK_MANAGER_BACKUP_PASSWORD:-$(secret)}"
export TASK_MANAGER_BACKUP_DB_PASSWORD="${TASK_MANAGER_BACKUP_DB_PASSWORD:-$(secret)}"
export TASK_MANAGER_APP_DB_PASSWORD="${TASK_MANAGER_APP_DB_PASSWORD:-$(secret)}"
export TASK_MANAGER_MIGRATE_DB_PASSWORD="${TASK_MANAGER_MIGRATE_DB_PASSWORD:-$(secret)}"
export TASK_MANAGER_SECRET_KEY="${TASK_MANAGER_SECRET_KEY:-$(head -c 32 /dev/urandom | base64)}"
results=${MEASURE_BROWSER_RESULTS:-browser-results}
mkdir -p "$results"
results=$(cd "$results" && pwd)
url=http://127.0.0.1:$TASK_MANAGER_PORT
delay=${MEASURE_LAN_DELAY_MS:-2}
rate=${MEASURE_LAN_RATE_MBIT:-100}

dc() { docker compose -f "$compose" "$@"; }
step() { echo; echo "== $*"; }
fail() { echo "FAILED: $*" >&2; exit 1; }
container=
probe_dir=
cleanup() {
  [ -z "$probe_dir" ] || sudo pkill -f "http.server .* --directory $probe_dir" > /dev/null 2>&1 || true
  [ -z "$container" ] || tools/measure/lan.sh down "$container" > /dev/null 2>&1 || true
  [ -z "$probe_dir" ] || rm -rf "$probe_dir"
  dc logs app db > "$results/containers.log" 2>&1 || true
  dc down -v --remove-orphans > /dev/null 2>&1 || true
}
trap cleanup EXIT

step "Build the image and start the installation"
dc down -v --remove-orphans > /dev/null 2>&1 || true
if [ "${RESTORE_CHECK_SKIP_BUILD:-0}" != 1 ]; then
  tools/ci/net-retry.sh docker compose -f "$compose" build app
fi
tools/ci/pull-pinned.sh "$compose"
dc create db app > /dev/null 2>&1
dc run --rm --no-deps --user 0:0 --entrypoint bash db -c 'chown 999:999 /archive' > /dev/null
dc up -d db app
deadline=$((SECONDS + 240))
until curl -fsS --max-time 5 "$url/actuator/health/readiness" 2> /dev/null | grep -q '"UP"'; do
  [ "$SECONDS" -lt "$deadline" ] || { dc logs app; fail "the installation did not become ready"; }
  sleep 2
done
container=$(dc ps -q app)

step "The reference stock"
bootstrap=$(dc run --rm app bootstrap-admin admin)
one_time=$(printf '%s' "$bootstrap" | sed -n 's/^One time password (shown only now): //p' | tr -d '\r')
[ -n "$one_time" ] || fail "bootstrap-admin printed no one time password"
read -r -a reference_args <<< "${MEASURE_REFERENCE_ARGS:-}"
seed_started=$SECONDS
TASK_MANAGER_ONE_TIME_PASSWORD=$one_time python3 -I tools/demo/demo.py --url "$url" seed --profile reference "${reference_args[@]}" \
  > "$results/seed-reference.log" 2>&1 || {
    tail -20 "$results/seed-reference.log"
    # The log of the application at the failure: a 500 of the seeding has to show its cause (TASK-168), the artifacts are not readable.
    echo "--- last lines of the application log"
    dc logs --no-color --tail 150 app 2>&1 | cut -c1-400 || true
    fail "the reference stock could not be created"
  }
unset one_time bootstrap
tail -n 2 "$results/seed-reference.log"
echo "stock created in $((SECONDS - seed_started)) s"
dc exec -T db psql -X -q -v ON_ERROR_STOP=1 -U taskmanager -d taskmanager -c "vacuum analyze" > /dev/null

commit=${GITHUB_SHA:-unknown}
build="image of the Dockerfile on $(uname -sm), $(nproc) vCPU; installation and browser on the same machine"
measure() {
  local name=$1 network=$2
  (cd frontend && TASK_MANAGER_URL=$url npm run --silent measure:search -- --user ref001 --repetitions "${MEASURE_REPETITIONS:-200}" \
    --out "$results/$name" --commit "$commit" --build "$build" --network "$network" ${MEASURE_BROWSER_ARGS:-}) \
    || fail "the browser measurement $name failed"
}

step "Browser measurement over the loopback of the machine"
base_ms=$(tools/measure/lan.sh probe "127.0.0.1:$TASK_MANAGER_PORT")
echo "mean time to the first byte of a health request without shaping: $base_ms ms"
measure loopback "loopback of the machine, no shaping"

# The proofs of the link run against copies of the port that the container has in its own network namespace: 8081 is shaped
# like the application port, 8082 is not. The files are 6 MB (long enough for a speed, short enough for the slow link).
shaped_port=8081
control_port=8082
big_bytes=6000000
container_ip=
start_probe_servers() {
  local pid
  probe_dir=$(mktemp -d)
  head -c "$big_bytes" /dev/zero > "$probe_dir/big.bin"
  printf 'ok\n' > "$probe_dir/small.txt"
  chmod -R a+rX "$probe_dir"
  pid=$(docker inspect -f '{{.State.Pid}}' "$container")
  container_ip=$(docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' "$container")
  [ -n "$container_ip" ] || fail "the address of the container is unknown"
  for port in "$shaped_port" "$control_port"; do
    sudo nsenter -t "$pid" -n timeout 3000 python3 -I -m http.server "$port" --bind 0.0.0.0 --directory "$probe_dir" \
      > "$results/probe-server-$port.log" 2>&1 &
  done
  for port in "$shaped_port" "$control_port"; do
    deadline=$((SECONDS + 30))
    until curl -fsS --max-time 3 -o /dev/null "http://$container_ip:$port/small.txt" 2> /dev/null; do
      [ "$SECONDS" -lt "$deadline" ] || fail "the probe server on port $port did not start"
      sleep 1
    done
  done
}

# One proof of one direction. The shaping is set up and left in place; the caller takes it down. Prints nothing; writes
# $results/NAME-proof-DIRECTION.json and fails when a check of tools/measure/linkproof.py fails.
prove() {
  local name=$1 direction=$2 link_delay=$3 link_rate=$4
  local base control_base before shaped control_shaped after shaped_mbit control_mbit
  export LAN_PORTS="8080 $shaped_port"
  base=$(tools/measure/lan.sh probe "127.0.0.1:$TASK_MANAGER_PORT") || fail "the probe of the application port failed before shaping"
  control_base=$(tools/measure/lan.sh probe "$container_ip:$control_port" /small.txt) || fail "the probe of the control port failed before shaping"
  tools/measure/lan.sh up "$container" "$link_delay" "$link_rate" "$direction"
  tools/measure/lan.sh show "$container" > "$results/$name-shaping-$direction.txt" 2>&1
  before=$(tools/measure/lan.sh counters "$container")
  shaped=$(tools/measure/lan.sh probe "127.0.0.1:$TASK_MANAGER_PORT") || fail "the probe of the application port failed with shaping"
  control_shaped=$(tools/measure/lan.sh probe "$container_ip:$control_port" /small.txt) || fail "the probe of the control port failed with shaping"
  # The shaped copy port is probed over the same path as the control port; its small file is not part of the delay proof.
  tools/measure/lan.sh probe "$container_ip:$shaped_port" /small.txt 5 > /dev/null || fail "the probe of the shaped copy port failed"
  shaped_mbit=$(tools/measure/lan.sh throughput "$container_ip:$shaped_port" /big.bin "$big_bytes") || fail "the download over the shaped port failed"
  control_mbit=$(tools/measure/lan.sh throughput "$container_ip:$control_port" /big.bin "$big_bytes") || fail "the download over the control port failed"
  after=$(tools/measure/lan.sh counters "$container")
  base_ms=$base
  shaped_ms=$shaped
  printf '{"direction": "%s", "delay_ms": %s, "rate_mbit": %s, "base_ms": %s, "shaped_ms": %s, "control_base_ms": %s, "control_shaped_ms": %s, "counters_before": "%s", "counters_after": "%s", "shaped_mbit": %s, "control_mbit": %s}\n' \
    "$direction" "$link_delay" "$link_rate" "$base" "$shaped" "$control_base" "$control_shaped" "$before" "$after" "$shaped_mbit" "$control_mbit" \
    > "$results/$name-proof-$direction.input.json"
  python3 -I tools/measure/linkproof.py < "$results/$name-proof-$direction.input.json" > "$results/$name-proof-$direction.json" \
    || fail "the proof of the emulated link $name ($direction) failed, see $results/$name-proof-$direction.json"
  echo "proof $name ($direction): application port $base -> $shaped ms, control port $control_base -> $control_shaped ms, shaped $shaped_mbit and control $control_mbit Mbit/s, packets $before -> $after"
}

# One run over an emulated link: the proofs of the direction (the LAN link also of each single direction), the browser
# measurement with both directions shaped, shaping off.
shaped() {
  local name=$1 link_delay=$2 link_rate=$3 description=$4 single=$5 direction
  if [ "$single" = yes ]; then
    for direction in in out; do
      step "Proof of the direction $direction of $description (${link_delay} ms, ${link_rate} Mbit/s)"
      prove "$name" "$direction" "$link_delay" "$link_rate"
      tools/measure/lan.sh down "$container"
    done
  fi
  step "Browser measurement over $description (${link_delay} ms each way, ${link_rate} Mbit/s)"
  prove "$name" both "$link_delay" "$link_rate"
  cat "$results/$name-shaping-both.txt"
  measure "$name" "$description: ${link_delay} ms each way (round trip $((2 * link_delay)) ms), ${link_rate} Mbit/s, only the application port, tc netem"
  tools/measure/lan.sh down "$container"
  # The browser sees the link too (it cannot tell directions apart; the direction proofs above do that).
  python3 -I - "$results/loopback" "$results/$name" "$link_delay" <<'PY' || fail "the emulated link $name does not show in the requests of the browser"
import glob, json, sys
loop, link = (json.load(open(sorted(glob.glob(f"{folder}/browser-*.json"))[-1]))["transport"]["p50_ms"] for folder in sys.argv[1:3])
print(f"plain requests of the page: p50 {loop} ms over the loopback, {link} ms over the emulated link")
sys.exit(0 if link - loop >= float(sys.argv[3]) else 1)
PY
  printf '{"name": "%s", "delayMsEachWay": %s, "rateMbit": %s, "probeMsWithoutShaping": %s, "probeMsWithShaping": %s, "directionsProved": "%s"}\n' \
    "$name" "$link_delay" "$link_rate" "$base_ms" "$shaped_ms" "$([ "$single" = yes ] && echo 'in, out, both' || echo 'both')" >> "$results/emulation.jsonl"
}
: > "$results/emulation.jsonl"
start_probe_servers
shaped lan "$delay" "$rate" "the emulated LAN link" yes
shaped slow "${MEASURE_SLOW_DELAY_MS:-15}" "${MEASURE_SLOW_RATE_MBIT:-20}" "an emulated slow link (office over VPN)" no
container=
echo "machine: $(uname -sm), $(nproc) vCPU; kind: emulation on one machine, tc netem, only the application port" > "$results/emulation.txt"
cat "$results/emulation.jsonl"
for report in "$results"/*/browser-*.md "$results"/*-proof-*.json; do
  [ -f "$report" ] || continue
  echo; echo "== $report"; cat "$report"
done
echo
echo "Browser measurement done. Results: $results"
