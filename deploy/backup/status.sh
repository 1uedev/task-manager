#!/usr/bin/env bash
# The command "backup-status" of the backup image (TASK-133, DEC-163, O09 of the agreement of TASK-131): asks the backup
# TARGET, not the application, how old the newest complete backup point is, so a point that was never made, a target that
# was lost and a service that stopped all show up, also when the application and its database are down. It needs only the
# settings of the target (TASK_MANAGER_BACKUP_REPOSITORY and RESTIC_PASSWORD or RESTIC_PASSWORD_FILE, plus the access of the
# repository), no database.
#
#   docker compose run --rm backup backup-status
#   docker compose exec backup /opt/backup/entrypoint.sh backup-status
#
# One line in the form of the usual monitoring checks, and the same meaning as exit code:
#   0 OK        the newest point is not older than 30 minutes
#   1 WARNING   it is older than 30 minutes (TASK_MANAGER_BACKUP_WARNING, seconds)
#   2 CRITICAL  it is older than 45 minutes (TASK_MANAGER_BACKUP_CRITICAL, seconds) or the target holds no complete point
#   3 UNKNOWN   the answer could not be read: settings missing, target unreachable, damaged or unreadable list of snapshots
# The age is counted from the name of the point, the second it was made in (UTC); only a snapshot with the tag "point" counts,
# a candidate never does. The command changes nothing on the target.
cd "$(dirname "$0")" || exit 3
# shellcheck source=lib.sh
. ./lib.sh

warning=${TASK_MANAGER_BACKUP_WARNING:-1800}
critical=${TASK_MANAGER_BACKUP_CRITICAL:-2700}

unknown() { printf 'UNKNOWN: %s\n' "$*"; exit 3; }

[[ $warning =~ ^[0-9]{1,9}$ && $critical =~ ^[0-9]{1,9}$ ]] && [ "$warning" -lt "$critical" ] \
  || unknown "TASK_MANAGER_BACKUP_WARNING and TASK_MANAGER_BACKUP_CRITICAL must be whole seconds, the first smaller than the second"
[ -n "$repository" ] || unknown "TASK_MANAGER_BACKUP_REPOSITORY is not set"
[ -n "${RESTIC_PASSWORD:-}${RESTIC_PASSWORD_FILE:-}" ] || unknown "RESTIC_PASSWORD is not set"
export RESTIC_REPOSITORY=$repository

# A target that cannot be read is not the same as a target without a point: the first one is unknown, the second critical.
answer=$(restic --quiet snapshots --tag point --json 2> /dev/null) || unknown "the backup target cannot be read"
records=$(snapshot_records <<< "$answer") || unknown "the list of snapshots of the target is no complete and valid JSON list"

newest=
while IFS= read -r record; do
  [ -n "$record" ] || continue
  names=()
  tagged=false
  for tag in $record; do
    [ "$tag" != point ] || tagged=true
    [[ $tag =~ ^point=([0-9]{8}T[0-9]{6}Z)$ ]] && names+=("${BASH_REMATCH[1]}")
  done
  # The query asked for the tag "point"; an answer without it is not what was asked and decides nothing.
  [ "$tagged" = true ] || unknown "the target answered a snapshot without the tag point"
  # A snapshot with the tag "point" has exactly one name; anything else is damaged and no basis for a judgement.
  [ "${#names[@]}" -eq 1 ] || unknown "a point on the target carries no single valid name"
  if [[ -z $newest || ${names[0]} > $newest ]]; then
    newest=${names[0]}
  fi
done <<< "$records"

[ -n "$newest" ] || { printf 'CRITICAL: the backup target holds no complete backup point\n'; exit 2; }

stamp="${newest:0:4}-${newest:4:2}-${newest:6:2}T${newest:9:2}:${newest:11:2}:${newest:13:2}Z"
made=$(date -u -d "$stamp" +%s 2> /dev/null) || unknown "the name $newest of the newest point is no time"
now=$(date -u +%s) || unknown "the clock cannot be read"
age=$(( now - made ))
[ "$age" -ge -60 ] || unknown "the newest point $newest lies in the future; check the clocks of the backup service and the target"
[ "$age" -ge 0 ] || age=0

minutes=$(( age / 60 ))
if [ "$age" -gt "$critical" ]; then
  printf 'CRITICAL: the newest backup point %s is %s minutes old (limit %s minutes)\n' "$newest" "$minutes" "$(( critical / 60 ))"
  exit 2
elif [ "$age" -gt "$warning" ]; then
  printf 'WARNING: the newest backup point %s is %s minutes old (limit %s minutes)\n' "$newest" "$minutes" "$(( warning / 60 ))"
  exit 1
fi
printf 'OK: the newest backup point %s is %s minutes old\n' "$newest" "$minutes"
