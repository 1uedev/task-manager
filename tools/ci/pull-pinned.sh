#!/usr/bin/env bash
# Pulls the external images that the given Compose files pin by digest (image: name[:tag]@sha256:...) through
# net-retry.sh before a check starts them, so that "up" and "run" find them on the host and a short outage of the
# registry ends in a repetition instead of a failed check. Images already on the host are not pulled again; images
# that a file names through a variable (the images of the application) are left to the check itself.
#
#   tools/ci/pull-pinned.sh COMPOSE_FILE ...
set -euo pipefail

[ "$#" -ge 1 ] || { echo "usage: pull-pinned.sh COMPOSE_FILE ..." >&2; exit 2; }
here=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
refs=$(sed -nE 's/^[[:space:]]*image:[[:space:]]*"?([a-z0-9][a-z0-9._\/-]*(:[A-Za-z0-9._-]+)?@sha256:[0-9a-f]{64})"?[[:space:]]*(#.*)?$/\1/p' "$@" \
  | sort -u)
for ref in $refs; do
  if docker image inspect "$ref" > /dev/null 2>&1; then
    echo "pull-pinned: $ref is on this host"
  else
    "$here/net-retry.sh" docker pull --quiet "$ref"
  fi
done
