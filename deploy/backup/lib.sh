#!/usr/bin/env bash
# Common parts of the backup and the restore (TASK-131, DEC-161). Both are sourced, never run on their own.

# The settings of the service. They come from the environment; none of them has a default that reaches outside this
# installation, and no password is ever written to a log or to a manifest.
#   TASK_MANAGER_BACKUP_REPOSITORY  the restic repository, for example s3:https://host/bucket or sftp:user@host:/path
#   RESTIC_PASSWORD                 the password of the repository; the operator keeps it outside the backup
#   TASK_MANAGER_BACKUP_ARCHIVE     the directory the database archives its write ahead log into (read only here)
#   TASK_MANAGER_BACKUP_FILES       the directory of the file store (read only here)
#   TASK_MANAGER_BACKUP_STATE       a directory of this service for base backups and reports
#   TASK_MANAGER_BACKUP_INTERVAL    seconds between two backup points, default 900 (rule 7)
#   TASK_MANAGER_BACKUP_BASE_AGE    seconds after which a new base backup is made, default 86400 (rule 7)
#   TASK_MANAGER_BACKUP_RETENTION   days a point stays fully restorable, default 14 (rule 8)
#   PGHOST, PGPORT, PGUSER, PGPASSWORD, PGDATABASE  the database of the application
set -euo pipefail

repository=${TASK_MANAGER_BACKUP_REPOSITORY:-}
archive=${TASK_MANAGER_BACKUP_ARCHIVE:-/archive}
files=${TASK_MANAGER_BACKUP_FILES:-/data/files}
state=${TASK_MANAGER_BACKUP_STATE:-/state}
interval=${TASK_MANAGER_BACKUP_INTERVAL:-900}
base_age=${TASK_MANAGER_BACKUP_BASE_AGE:-86400}
retention=${TASK_MANAGER_BACKUP_RETENTION:-14}

log() { printf '%s backup: %s\n' "$(date -u +%Y-%m-%dT%H:%M:%SZ)" "$*"; }
fail() { log "FAILED: $*" >&2; return 1; }

require_settings() {
  local missing=()
  [ -n "$repository" ] || missing+=(TASK_MANAGER_BACKUP_REPOSITORY)
  [ -n "${RESTIC_PASSWORD:-}${RESTIC_PASSWORD_FILE:-}" ] || missing+=(RESTIC_PASSWORD)
  [ -n "${PGHOST:-}" ] || missing+=(PGHOST)
  [ -n "${PGUSER:-}" ] || missing+=(PGUSER)
  [ -n "${PGPASSWORD:-}${PGPASSFILE:-}" ] || missing+=(PGPASSWORD)
  [ -n "${PGDATABASE:-}" ] || missing+=(PGDATABASE)
  if [ ${#missing[@]} -gt 0 ]; then
    fail "required settings are missing: ${missing[*]}"
  fi
  export RESTIC_REPOSITORY=$repository
}

# restic writes its own progress to the standard output; the service keeps the output of a command and shows it only on a
# failure, so that a normal run stays readable in the log of the container.
restic_quiet() {
  local out code
  out=$(restic --quiet "$@" 2>&1) || { code=$?; printf '%s\n' "$out" >&2; return $code; }
  printf '%s' "$out"
}

sql() { psql -X -A -t -q -v ON_ERROR_STOP=1 -c "$1"; }

# The JSON answers of restic, read as JSON (TASK-156, F7 of the follow up review of TASK-146). Text patterns never decide
# which snapshots exist or what they are called: an answer counts only as one complete JSON value with no key twice in
# any object, and every snapshot in it must be an object with a top level "id" of 64 hex digits and, if it has tags, a
# list of tags that are plain text without blanks. Anything else ends with status 1 and prints nothing.
#
# snapshot_records reads the answer of "restic snapshots --json" and prints one line per snapshot: its id, then its
# tags, separated by single blanks. backup_snapshot_id reads the answer of "restic backup --json" (one JSON object per
# line) and prints the snapshot_id of its one summary; for it, "one complete JSON value" holds per line.
unique_keys() {
  # No key twice in any object, whatever its values are (TASK-156, K2 of the separate Claude review): the stream of jq
  # gives the keys of each object in the order of the text. A key is open from its first event until its value ended (a
  # leaf event at its own path, or the closing event of its container); a key that opens again in the same object was
  # given twice, also with a list, an object or an empty container as one of its values.
  jq -n --stream -e '
    reduce inputs as $event ({open: {}, seen: {}, twice: false};
      $event[0] as $path
      | if ($event | length) == 2 then
          reduce range(0; $path | length) as $depth (.;
            if ($path[$depth] | type) == "string" then
              ($path[:$depth] | tojson) as $object
              | (if .open[$object] != $path[$depth] then
                   (if ((.seen[$object] // []) | index([$path[$depth]])) != null then .twice = true else . end)
                   | .seen[$object] = ((.seen[$object] // []) + [$path[$depth]])
                   | .open[$object] = $path[$depth]
                 else . end)
              | if $depth == ($path | length) - 1 then .open[$object] = null else . end
            else . end)
        elif ($path | length) >= 2 and ($path[-2] | type) == "string" then
          .open[$path[:-2] | tojson] = null
        else . end)
    | .twice | not' > /dev/null 2>&1
}

snapshot_records() {
  local answer
  answer=$(cat) || return 1
  unique_keys <<< "$answer" || return 1
  jq -n -r '
    [inputs] as $values
    | if ($values | length) != 1 then error("not one JSON value") else $values[0] end
    | if type != "array" then error("no list of snapshots") else .[] end
    | if type != "object" then error("a snapshot is no object") else . end
    | if (.id | type) != "string" or (.id | test("^[0-9a-f]{64}$") | not) then error("a snapshot without id") else . end
    | (.tags // []) as $tags
    | if ($tags | type) != "array" then error("tags that are no list") else . end
    | if any($tags[]; type != "string" or (test("^[!-~]+$") | not)) then error("a tag that is no plain text") else . end
    | ([.id] + $tags) | join(" ")' <<< "$answer" 2> /dev/null
}

backup_snapshot_id() {
  # restic writes one JSON object per line, many status lines and one summary; each line must be one JSON object, and
  # the key check applies to each summary line for itself (status lines repeat their keys from line to line).
  local answer summaries
  answer=$(cat) || return 1
  summaries=$(jq -R -n -r '
    inputs | select(length > 0) | . as $line | fromjson
    | if type != "object" then error("a line that is no object") else . end
    | select(.message_type == "summary") | $line' <<< "$answer" 2> /dev/null) || return 1
  [ -n "$summaries" ] && [ "$(wc -l <<< "$summaries")" -eq 1 ] || return 1
  unique_keys <<< "$summaries" || return 1
  jq -r '.snapshot_id | if type != "string" or (test("^[0-9a-f]{64}$") | not) then error("no snapshot id") else . end' \
    <<< "$summaries" 2> /dev/null
}

# The repository exists after the first start; a second init would fail, so it is only initialized when missing.
ensure_repository() {
  if restic --quiet cat config > /dev/null 2>&1; then
    return 0
  fi
  log "initializing the backup repository"
  restic_quiet init > /dev/null
}
