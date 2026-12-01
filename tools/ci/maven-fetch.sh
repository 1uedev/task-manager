#!/usr/bin/env bash
# Fetches the Maven distribution of the wrapper and the dependencies of a Maven project before its build, repeated on a
# network failure through net-retry.sh. Maven Central limits unauthenticated downloads per address (429); when it keeps
# refusing the distribution, the wrapper takes the same file from Google's mirror of Maven Central. The source does not
# change what runs: the wrapper accepts the file only with the checksum distributionSha256Sum of the repository.
#
#   tools/ci/maven-fetch.sh PROJECT_DIRECTORY
#
# MAVEN_FETCH_WAITS: waits before the repetitions at Maven Central (default "30 90"); the mirror and the dependencies
# use the waits of net-retry.sh.
set -uo pipefail

[ "$#" -eq 1 ] || { echo "usage: maven-fetch.sh PROJECT_DIRECTORY" >&2; exit 2; }
here=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
cd "$1" || exit 2
grep -q '^distributionSha256Sum=[0-9a-f]\{64\}$' .mvn/wrapper/maven-wrapper.properties \
  || { echo "maven-fetch: the wrapper names no distributionSha256Sum; no second source without it" >&2; exit 2; }
mirror=https://maven-central.storage-download.googleapis.com/maven2
# The wrapper names the reason of a failed download (429, timeout) only in verbose mode.
export MVNW_VERBOSE=true
if ! NET_RETRY_WAITS="${MAVEN_FETCH_WAITS-30 90}" "$here/net-retry.sh" ./mvnw --batch-mode --version; then
  echo "maven-fetch: Maven Central did not deliver the distribution; taking it from $mirror," \
    "accepted only with the checksum of the wrapper" >&2
  MVNW_REPOURL=$mirror "$here/net-retry.sh" ./mvnw --batch-mode --version || exit 1
fi
unset MVNW_VERBOSE
exec "$here/net-retry.sh" ./mvnw --batch-mode --no-transfer-progress dependency:go-offline
