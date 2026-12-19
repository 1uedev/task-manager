#!/usr/bin/env bash
# Fetches the mail server of the reference measurement (TASK-134, DEC-164): GreenMail standalone, the same test mail
# server the backend tests use, as one jar that the measurement stack mounts into the pinned Java image. The jar is
# checked against the checksum below before any use; a different file ends the script without a start. Synthetic mails
# only, no real mailbox is ever touched.
#
#   tools/measure/fetch-greenmail.sh [TARGET]      default tools/measure/greenmail-standalone.jar
set -euo pipefail
cd "$(dirname "$0")/../.."

version=2.1.3
sha256=9457fdaf45ded6c87bf84a321a5ced4b4b5e72b1d03686b778df381378afc4c8
target=${1:-tools/measure/greenmail-standalone.jar}
url=https://repo1.maven.org/maven2/com/icegreen/greenmail-standalone/$version/greenmail-standalone-$version.jar

if [ -f "$target" ] && [ "$(sha256sum "$target" | cut -d' ' -f1)" = "$sha256" ]; then
  echo "fetch-greenmail: $target is the expected file"
  exit 0
fi
part=$(mktemp "$target.XXXXXX")
trap 'rm -f "$part"' EXIT
tools/ci/net-retry.sh curl -fsSL --retry 6 --retry-delay 30 --connect-timeout 20 --max-time 300 -o "$part" "$url"
actual=$(sha256sum "$part" | cut -d' ' -f1)
[ "$actual" = "$sha256" ] || { echo "fetch-greenmail: the downloaded file has the checksum $actual, expected $sha256" >&2; exit 1; }
mv "$part" "$target"
trap - EXIT
echo "fetch-greenmail: $target stored"
