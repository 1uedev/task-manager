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
#   tools/measure/browser-check.sh
#
# MEASURE_BROWSER_RESULTS (default browser-results), MEASURE_REPETITIONS (200), MEASURE_LAN_DELAY_MS (2 each way, so a
# round trip of 4 ms), MEASURE_LAN_RATE_MBIT (100), MEASURE_REFERENCE_ARGS (narrows the stock for a smoke run),
# RESTORE_CHECK_SKIP_BUILD=1 (the image task-manager:demo exists).
set -euo pipefail
cd "$(dirname "$0")/../.."

compose=tools/restore/compose.restore.yaml
project=tm-measure-browser
export COMPOSE_PROJECT_NAME=$project
export TASK_MANAGER_PORT=${TASK_MANAGER_PORT:-18093}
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
cleanup() {
  [ -z "$container" ] || tools/measure/lan.sh down "$container" > /dev/null 2>&1 || true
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
  > "$results/seed-reference.log" 2>&1 || { tail -20 "$results/seed-reference.log"; fail "the reference stock could not be created"; }
unset one_time bootstrap
tail -n 2 "$results/seed-reference.log"
echo "stock created in $((SECONDS - seed_started)) s"
dc exec -T db psql -X -q -v ON_ERROR_STOP=1 -U taskmanager -d taskmanager -c "vacuum analyze" > /dev/null

commit=${GITHUB_SHA:-unknown}
build="image of the Dockerfile on $(uname -sm), $(nproc) vCPU; installation and browser on the same machine"
measure() {
  local name=$1 network=$2
  (cd frontend && TASK_MANAGER_URL=$url npm run --silent measure:search -- --user ref001 --repetitions "${MEASURE_REPETITIONS:-200}" \
    --out "$results/$name" --commit "$commit" --build "$build" --network "$network") \
    || fail "the browser measurement $name failed"
}

step "Browser measurement over the loopback of the machine"
base_ms=$(tools/measure/lan.sh probe "127.0.0.1:$TASK_MANAGER_PORT")
echo "mean time to the first byte of a health request without shaping: $base_ms ms"
measure loopback "loopback of the machine, no shaping"

step "Browser measurement over the emulated LAN link (${delay} ms each way, ${rate} Mbit/s)"
tools/measure/lan.sh up "$container" "$delay" "$rate"
tools/measure/lan.sh show "$container" > "$results/lan-shaping.txt" 2>&1
cat "$results/lan-shaping.txt"
lan_ms=$(tools/measure/lan.sh probe "127.0.0.1:$TASK_MANAGER_PORT")
echo "mean time to the first byte of a health request with shaping: $lan_ms ms"
awk -v a="$base_ms" -v b="$lan_ms" 'BEGIN { exit !(b - a >= 3) }' \
  || fail "the shaping is not in effect: $base_ms ms without and $lan_ms ms with it, the difference is under 3 ms"
measure lan "emulated LAN link: ${delay} ms each way (round trip $((2 * delay)) ms), ${rate} Mbit/s, only the application port, tc netem"
tools/measure/lan.sh down "$container"
container=
# The browser must feel the link too, not only curl: the plain requests of the page, timed inside the page, take at least
# 3 ms longer over the emulated link than over the loopback (a round trip of 4 ms is planned).
python3 -I - "$results/loopback" "$results/lan" <<'PY' || fail "the emulated link does not show in the requests of the browser"
import glob, json, sys
loop, lan = (json.load(open(sorted(glob.glob(f"{folder}/browser-*.json"))[-1]))["transport"]["p50_ms"] for folder in sys.argv[1:3])
print(f"plain requests of the page: p50 {loop} ms over the loopback, {lan} ms over the emulated link")
sys.exit(0 if lan - loop >= 3 else 1)
PY

cat > "$results/emulation.json" <<JSON
{"task": "TASK-134", "kind": "emulation on one machine", "delayMsEachWay": $delay, "rateMbit": $rate, "port": 8080,
 "probeMsWithoutShaping": $base_ms, "probeMsWithShaping": $lan_ms, "machine": "$(uname -sm), $(nproc) vCPU"}
JSON
cat "$results/emulation.json"
echo
echo "Browser measurement done. Results: $results"
