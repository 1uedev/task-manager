#!/usr/bin/env bash
# Checks the packaged backend against a real, initially empty PostgreSQL database:
# refusal without settings, first start with migration, graceful stop, restart without
# schema changes. Expects the TASK_MANAGER_DB_* settings for the application and the
# libpq variables PGHOST, PGPORT, PGUSER, PGPASSWORD and PGDATABASE for the same database.
set -euo pipefail

cd "$(dirname "$0")/.."
jar=$(ls target/task-manager-backend-*.jar | grep -v -- '-plain' | head -n 1)
port=${TASK_MANAGER_HTTP_PORT:-18080}
export TASK_MANAGER_HTTP_PORT=$port
logs=target/lifecycle
mkdir -p "$logs"
# The file store of the attachments (TASK-051) is a setting of the web application; it lies in a directory of its own.
export TASK_MANAGER_FILES_DIR=$PWD/$logs/files
rm -rf "$TASK_MANAGER_FILES_DIR"

pid=
phase=setup
fail() { echo "FAILED in phase '$phase': $*" >&2; exit 1; }
# Never leave the application running when the check stops early. A forced kill here is cleanup
# only; a successful stop is proven separately by the exit code and the graceful shutdown log.
cleanup() {
  if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
    echo "Cleanup: stopping leftover process $pid after phase '$phase'" >&2
    kill -KILL "$pid" 2>/dev/null || true
  fi
}
trap cleanup EXIT
# An exited child stays a zombie until it is reaped by wait, and kill -0 still succeeds for it.
alive() { kill -0 "$pid" 2>/dev/null && ! ps -o stat= -p "$pid" | grep -q Z; }
ready() { curl -fsS --connect-timeout 2 --max-time 5 "http://localhost:$port/actuator/health/readiness" 2>/dev/null | grep -q '"UP"'; }
sql() { psql -X -A -t -q -v ON_ERROR_STOP=1 -c "$1"; }
history() { sql "select version || ' ' || success || ' ' || installed_on from flyway_schema_history order by installed_rank"; }

[ "$(sql "select count(*) from information_schema.tables where table_schema = 'public'")" = 0 ] \
  || fail "database is not empty before the first start"

phase=missing-settings
echo "== Refusal without database settings"
set +e
env -u TASK_MANAGER_DB_URL -u TASK_MANAGER_DB_USER -u TASK_MANAGER_DB_PASSWORD \
  timeout 60 java -jar "$jar" > "$logs/missing-settings.log" 2>&1
code=$?
set -e
[ "$code" -ne 0 ] && [ "$code" -ne 124 ] || fail "start without settings ended with $code"
grep -q "required settings are missing: TASK_MANAGER_DB_PASSWORD (spring.datasource.password), TASK_MANAGER_DB_URL (spring.datasource.url), TASK_MANAGER_DB_USER (spring.datasource.username)" \
  "$logs/missing-settings.log" || fail "refusal does not name the missing settings"
! grep -q "Tomcat initialized" "$logs/missing-settings.log" || fail "server started before the settings check"
[ "$(sql "select count(*) from information_schema.tables where table_schema = 'public'")" = 0 ] \
  || fail "refused start changed the database"

run() {
  local name=$1 code deadline watchdog
  phase="$name: start"
  java -jar "$jar" > "$logs/$name.log" 2>&1 &
  pid=$!
  deadline=$((SECONDS + 120))
  until ready; do
    alive || { cat "$logs/$name.log"; fail "process ended before it was ready"; }
    [ "$SECONDS" -lt "$deadline" ] || { cat "$logs/$name.log"; fail "not ready within 120 s"; }
    sleep 1
  done
  phase="$name: stop"
  kill -TERM "$pid"
  # A stop that hangs is killed after 60 s; the resulting exit code 137 fails the check below.
  ( sleep 60; kill -KILL "$pid" ) 2>/dev/null &
  watchdog=$!
  set +e
  wait "$pid"
  code=$?
  set -e
  pkill -P "$watchdog" 2>/dev/null || true
  kill "$watchdog" 2>/dev/null || true
  wait "$watchdog" 2>/dev/null || true
  pid=
  [ "$code" -ne 137 ] || { cat "$logs/$name.log"; fail "no exit within 60 s after SIGTERM"; }
  # 143 = terminated by SIGTERM after the JVM shutdown hooks ran.
  [ "$code" -eq 143 ] || fail "$name: exit code $code after SIGTERM"
  grep -q "Graceful shutdown complete" "$logs/$name.log" || fail "$name: no graceful shutdown"
  ! grep -E " ERROR " "$logs/$name.log" || fail "$name: error in log"
}

echo "== First start on the empty database"
run first-start
phase="first-start: history"
after_first=$(history)
echo "$after_first"
[ "$(sql "select string_agg(version || ':' || success, ',' order by installed_rank) from flyway_schema_history")" = '0001:true,0002:true,0003:true,0004:true,0005:true,0007:true,0008:true,0009:true,0010:true,0011:true,0012:true,0013:true,0014:true,0015:true,0016:true,0017:true,0018:true,0019:true,0020:true,0021:true,0022:true,0023:true,0024:true,0025:true,0026:true,0027:true,0028:true,0030:true,0032:true,0033:true,0034:true,0035:true,0036:true,0037:true,0038:true,0039:true,0040:true,0041:true,0042:true,0043:true,0044:true,0045:true,0046:true,0047:true,0048:true,0049:true,0050:true,0051:true,0052:true,0053:true,0054:true,0055:true,0056:true,0057:true,0058:true,0059:true,0060:true,0061:true,0062:true,0063:true,0064:true,0065:true,0066:true,0067:true,0068:true,0069:true,0070:true,0071:true,0072:true,0073:true,0074:true,0075:true,0076:true,0077:true,0078:true,0079:true,0080:true' ] \
  || fail "unexpected history after first start"
grep -q 'Successfully applied 77 migrations' "$logs/first-start.log" || fail "first start did not migrate"

phase=restart
echo "== Restart"
run restart
[ "$(history)" = "$after_first" ] || fail "restart changed the migration history"
grep -q 'Schema "public" is up to date. No migration necessary.' "$logs/restart.log" || fail "restart did not report an up-to-date schema"
[ "$(sql "select string_agg(table_name, ',' order by table_name) from information_schema.tables where table_schema = 'public'")" = 'ai_assignment,ai_audit_event,ai_limit,ai_model,ai_provider,ai_run,ai_skill_selection,ai_skill_version,ai_suggestion,appearance_audit_event,appearance_mail_template,appearance_setting,file_attachment,file_audit_event,file_image,files_purge_hold,flyway_schema_history,git_audit_event,git_connection,git_link,git_oauth_state,git_provider,git_repository,helpdesk_audit_event,helpdesk_contact,helpdesk_contact_address,helpdesk_customer,helpdesk_customer_project,helpdesk_mailbox,helpdesk_message,helpdesk_portal_position,helpdesk_portal_post,helpdesk_portal_post_attachment,helpdesk_portal_seen,helpdesk_reply,helpdesk_reply_image,helpdesk_reply_mail,helpdesk_ticket_customer,identity_account,identity_audit_event,identity_ldap_setting,identity_login_throttle,identity_session,identity_setting,job,job_audit_event,job_schedule,job_worker,notifications_audit_event,notifications_item,notifications_setting,operations_audit_event,operations_backup_content,operations_backup_report,operations_restore_pending,permissions_action,permissions_audit,permissions_field,permissions_group,permissions_membership,permissions_revision,platform_company,project,project_audit_event,project_configuration,project_configuration_draft,project_member,requirement,requirement_counter,requirement_event,requirement_page_link,requirement_revision,requirement_ticket_link,search_project,search_project_tag,search_requirement,search_requirement_criterion,search_requirement_custom,search_requirement_text,search_state,search_tag,search_ticket,search_ticket_custom,search_ticket_tag,search_wiki_page,search_wiki_text,sla_audit_event,sla_calendar,sla_calendar_version,sla_clock,sla_cycle,sla_escalation,sla_rule,sla_rule_version,sla_ticket,tag,tag_audit_event,tag_project,tag_ticket,ticket,ticket_change,ticket_comment,ticket_comment_revision,ticket_counter,ticket_relation,ticket_wiki_link,time_entry,time_entry_revision,wiki_event,wiki_image,wiki_page,wiki_revision,wiki_revision_image,wiki_variant' ] \
  || fail "unexpected schema objects"
[ "$(sql "select (select count(*) from platform_company) + (select count(*) from permissions_revision) + (select count(*) from permissions_action) + (select count(*) from permissions_membership)")" = 0 ] \
  || fail "unexpected default identities or grants"
[ "$(sql "select count(*) from identity_account")" = 0 ] || fail "a migration or start created an account"

phase=bootstrap-admin
echo "== Container command: first administrator"
set +e
java -jar "$jar" bootstrap-admin lifecycle-admin > "$logs/bootstrap.out" 2> "$logs/bootstrap.err"
code=$?
set -e
[ "$code" -eq 0 ] || { cat "$logs/bootstrap.out" "$logs/bootstrap.err"; fail "bootstrap-admin exited with $code"; }
grep -q '^Account: lifecycle-admin$' "$logs/bootstrap.out" || fail "bootstrap-admin did not name the account"
secret=$(sed -n 's/^One time password (shown only now): //p' "$logs/bootstrap.out")
[ "${#secret}" -eq 20 ] || fail "bootstrap-admin did not print a one time password"
! grep -q "$secret" "$logs/bootstrap.err" || fail "one time password reached the error output"
[ "$(sql "select count(*) from identity_account where password_change_required and password_hash like '\$argon2id\$%'")" = 1 ] \
  || fail "first account is not stored as expected"
[ "$(sql "select count(*) from identity_account where password_hash like '%$secret%'")" = 0 ] || fail "one time password stored in clear"
# TASK-039: the same transaction created the company and the initial rights, and nothing beyond them.
[ "$(sql "select (select count(*) from platform_company) || ',' || (select count(*) from permissions_group) || ',' || (select count(*) from permissions_action where action_key in ('permissions.manage', 'accounts.manage', 'session_duration.manage', 'appearance.manage', 'projects.manage', 'tags.manage', 'jobs.manage', 'notifications.manage', 'helpdesk.manage', 'sla.manage', 'git.manage', 'ai.manage', 'operations.read') and project_id is null) || ',' || (select count(*) from permissions_membership m join identity_account a on a.id = m.user_id where a.username = 'lifecycle-admin') || ',' || (select count(*) from permissions_field)")" = '1,1,13,1,0' ] \
  || fail "bootstrap-admin did not create the company and the initial administration as expected"

phase=bootstrap-refused
set +e
java -jar "$jar" bootstrap-admin second-admin > "$logs/bootstrap-second.out" 2> "$logs/bootstrap-second.err"
code=$?
set -e
[ "$code" -eq 2 ] || fail "second bootstrap-admin exited with $code instead of 2"
grep -q 'bootstrap.accounts_exist' "$logs/bootstrap-second.err" || fail "second bootstrap-admin did not name the reason"
! grep -q 'One time password' "$logs/bootstrap-second.out" || fail "second bootstrap-admin printed a password"
[ "$(sql "select count(*) from identity_account")" = 1 ] || fail "second bootstrap-admin created an account"
[ "$(sql "select count(*) from platform_company")" = 1 ] || fail "second bootstrap-admin created a company"

phase=rebuild-search
set +e
java -jar "$jar" rebuild-search > "$logs/rebuild-search.out" 2> "$logs/rebuild-search.err"
code=$?
set -e
[ "$code" -eq 0 ] || { cat "$logs/rebuild-search.out" "$logs/rebuild-search.err"; fail "rebuild-search exited with $code"; }
grep -q '^Search projection rebuilt.$' "$logs/rebuild-search.out" || fail "rebuild-search did not report the rebuild"
[ "$(sql "select count(*) from search_state")" = 1 ] || fail "rebuild-search did not record the built projection"

phase=after-restore
echo "== Container command: after a restore (TASK-131)"
set +e
java -jar "$jar" after-restore "Lifecycle" > "$logs/after-restore-none.out" 2> "$logs/after-restore-none.err"
code=$?
set -e
[ "$code" -eq 2 ] || fail "after-restore without a waiting restore exited with $code instead of 2"
grep -q 'restore.not_pending' "$logs/after-restore-none.err" || fail "after-restore did not name the reason"
sql "insert into operations_restore_pending (point, restored_at) values ('20261123T000000Z', now())" > /dev/null
set +e
env TASK_MANAGER_HTTP_PORT=$port timeout 120 java -jar "$jar" > "$logs/restore-pending.log" 2>&1
code=$?
set -e
[ "$code" -ne 0 ] && [ "$code" -ne 124 ] || fail "the web server started although a restore waits"
grep -q "was not released yet" "$logs/restore-pending.log" || fail "the refusal does not name the waiting restore"
set +e
java -jar "$jar" after-restore "Lifecycle" > "$logs/after-restore.out" 2> "$logs/after-restore.err"
code=$?
set -e
[ "$code" -eq 0 ] || { cat "$logs/after-restore.out" "$logs/after-restore.err"; fail "after-restore exited with $code"; }
grep -q '^Backup point: 20261123T000000Z$' "$logs/after-restore.out" || fail "after-restore did not name the point"
grep -q 'The installation is released.' "$logs/after-restore.out" || fail "after-restore did not release the installation"
[ "$(sql "select count(*) from operations_restore_pending")" = 0 ] || fail "after-restore left the marker"
[ "$(sql "select operation || ' ' || operator from operations_audit_event")" = 'restore.released Lifecycle' ] \
  || fail "after-restore did not record what it did"

phase=schema
echo "== Schema version: migrate and the verify mode of the operations template (TASK-132)"
java -jar "$jar" migrate > "$logs/migrate.out" 2> "$logs/migrate.err" || { cat "$logs/migrate.err"; fail "migrate on a current schema failed"; }
grep -q '^Migrations applied: 0$' "$logs/migrate.out" || fail "migrate changed a current schema"
sql "insert into flyway_schema_history (installed_rank, version, description, type, script, checksum, installed_by, installed_on, execution_time, success) values (9999, '9999', 'later version', 'SQL', 'V9999__later_version.sql', 0, 'lifecycle', now(), 0, true)" > /dev/null
set +e
java -jar "$jar" migrate > "$logs/migrate-newer.out" 2> "$logs/migrate-newer.err"
code=$?
env TASK_MANAGER_SCHEMA_MODE=verify TASK_MANAGER_HTTP_PORT=$port timeout 120 java -jar "$jar" > "$logs/verify-newer.log" 2>&1
web_code=$?
set -e
[ "$code" -eq 2 ] || fail "migrate on a newer database exited with $code instead of 2"
grep -q 'newer than this image' "$logs/migrate-newer.err" || fail "migrate did not name the newer database"
[ "$web_code" -ne 0 ] && [ "$web_code" -ne 124 ] || fail "the web server started on a newer database in the verify mode"
grep -q 'newer than this image' "$logs/verify-newer.log" || fail "the web server did not name the newer database"
sql "delete from flyway_schema_history where installed_rank = 9999" > /dev/null

phase=started-with-admin
echo "== Start with an existing account, in the verify mode of the operations template (TASK-132)"
TASK_MANAGER_SCHEMA_MODE=verify run with-account
[ -d "$TASK_MANAGER_FILES_DIR/staging" ] && [ -d "$TASK_MANAGER_FILES_DIR/content" ] || fail "the web application did not prepare the file store"

phase=worker
echo "== Separate worker process (TASK-054)"
# The web runs above executed jobs themselves; the worker starts from a queue without schedules and must create them.
sql "delete from job; delete from job_schedule; delete from job_worker"
java -jar "$jar" worker > "$logs/worker.log" 2>&1 &
pid=$!
deadline=$((SECONDS + 120))
until [ "$(sql "select count(*) from job_worker")" = 1 ] \
    && [ "$(sql "select count(*) from job where kind = 'recurring.files.cleanup' and state = 'succeeded'")" = 1 ]; do
  alive || { cat "$logs/worker.log"; fail "the worker ended before it ran the clean up"; }
  [ "$SECONDS" -lt "$deadline" ] || { cat "$logs/worker.log"; fail "the worker did not run the clean up within 120 s"; }
  sleep 1
done
! curl -fsS --connect-timeout 2 --max-time 5 "http://localhost:$port/actuator/health" > /dev/null 2>&1 || fail "the worker serves HTTP"
kill -TERM "$pid"
( sleep 60; kill -KILL "$pid" ) 2>/dev/null &
watchdog=$!
set +e
wait "$pid"
code=$?
set -e
pkill -P "$watchdog" 2>/dev/null || true
kill "$watchdog" 2>/dev/null || true
wait "$watchdog" 2>/dev/null || true
pid=
[ "$code" -ne 137 ] || { cat "$logs/worker.log"; fail "the worker did not exit within 60 s after SIGTERM"; }
[ "$code" -eq 143 ] || [ "$code" -eq 0 ] || fail "worker: exit code $code after SIGTERM"
grep -q "Job executor .* stopped." "$logs/worker.log" || fail "worker: the executor did not stop in order"
! grep -E " ERROR " "$logs/worker.log" || fail "worker: error in log"
[ "$(sql "select count(*) from job_worker")" = 0 ] || fail "worker: the executor did not sign off"

phase=missing-files-dir
echo "== Refusal without a file store"
set +e
env -u TASK_MANAGER_FILES_DIR timeout 60 java -jar "$jar" > "$logs/missing-files-dir.log" 2>&1
code=$?
set -e
[ "$code" -ne 0 ] && [ "$code" -ne 124 ] || fail "start without a file store ended with $code"
grep -q "required settings are missing: TASK_MANAGER_FILES_DIR (taskmanager.files.directory)" "$logs/missing-files-dir.log" \
  || fail "refusal does not name the missing file store"

echo "Lifecycle check passed"
