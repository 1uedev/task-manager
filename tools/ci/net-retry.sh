#!/usr/bin/env bash
# Runs a command that fetches from an external source (an image build, an image pull) and repeats it only when it
# failed with a known network failure of that source: a refused or timed out connection, a failed name lookup or an
# overloaded registry or mirror (429, 502, 503, 504). Any other failure ends at once with the code of the command,
# so a real error of a build is never hidden or delayed. A repeated image build reuses the layers already built.
#
#   tools/ci/net-retry.sh COMMAND [ARGUMENT ...]
#
# NET_RETRY_WAITS lists the waits in seconds before each repetition (default "60 120 240 300", about 12 minutes,
# enough for the outages of the Ubuntu mirrors and of Maven Central seen in CI). A longer outage still fails, with
# the last output of the command and the note that every repetition failed.
set -uo pipefail

[ "$#" -ge 1 ] || { echo "usage: net-retry.sh COMMAND [ARGUMENT ...]" >&2; exit 2; }
read -r -a waits <<< "${NET_RETRY_WAITS-60 120 240 300}"
for wait in "${waits[@]}"; do
  [[ "$wait" =~ ^[0-9]+$ ]] || { echo "net-retry: NET_RETRY_WAITS holds '$wait', not a number of seconds" >&2; exit 2; }
done

# The signatures of a network failure of an external source, as apt, Maven, npm, curl, Java and Docker print them.
# The Maven wrapper prints the reason of a failed download with wget only when MVNW_VERBOSE is true.
signatures='Could not connect to |Unable to connect to |[Cc]onnect(ion)? timed out|Read timed out|Connection refused|connection reset by peer|'
signatures+='Temporary failure resolving|Could not resolve |unable to resolve host address|no such host|Network is unreachable|No route to host|i/o timeout|TLS handshake timeout|'
signatures+='net/http: request canceled|unexpected EOF|ETIMEDOUT|ECONNRESET|ECONNREFUSED|EAI_AGAIN|socket hang up|'
signatures+='HTTP response code: (429|502|503|504)|status code:? (429|502|503|504)|(429|502|503|504) (Too Many Requests|Bad Gateway|Service Unavailable|Gateway Time-?out)|'
signatures+='toomanyrequests'

log=$(mktemp)
trap 'rm -f "$log"' EXIT
attempts=$(( ${#waits[@]} + 1 ))
for (( attempt = 1; ; attempt++ )); do
  "$@" 2>&1 | tee "$log"
  code=${PIPESTATUS[0]}
  [ "$code" -eq 0 ] && exit 0
  if ! grep -qE -- "$signatures" "$log"; then
    exit "$code"
  fi
  if [ "$attempt" -ge "$attempts" ]; then
    echo "net-retry: '${*:1:3}' failed $attempts times with a network failure of an external source; giving up" >&2
    exit "$code"
  fi
  wait=${waits[attempt - 1]}
  echo "net-retry: '${*:1:3}' failed with a network failure of an external source (attempt $attempt of $attempts);" \
    "next attempt in $wait seconds" >&2
  sleep "$wait"
done
