-- Fixes after the reviews of the mail notifications (TASK-196, DEC-209).
--
-- 1. One rule for a mail address (finding F3 of the Claude review, hint H2 of the Codex review of TASK-194). The check of
--    identity_account.email now states the form the application accepts and sends to: every host name label at most 63
--    characters, every atom of the local part at most 64, the whole local part at most 64, the whole address at most 254. The
--    pattern is the one of taskmanager.platform.MailAddress; a test compares both. An address stored before this migration that
--    breaks the rule (only a host name label of 64 characters can) is removed instead of making the migration fail: the account
--    then shows "Keine Mailadresse" in the account administration and no notification is stored for it, until the
--    administration enters a valid address. The number is reported as a notice of the migration.
do $$
declare
    removed integer;
begin
    update identity_account set email = null
    where email is not null and not (
        position('@' in email) <= 65
        and email ~ '^[a-z0-9!#$%&''*+/=?^_`{|}~-]{1,64}(\.[a-z0-9!#$%&''*+/=?^_`{|}~-]{1,64})*@[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)*$');
    get diagnostics removed = row_count;
    if removed > 0 then
        raise notice 'V0079: % mail address(es) of accounts removed because they break the address rule', removed;
    end if;
end $$;

alter table identity_account drop constraint identity_account_email_form;
alter table identity_account add constraint identity_account_email_form check (email is null or (
    char_length(email) between 3 and 254 and email = lower(email) and position('@' in email) <= 65
    and email ~ '^[a-z0-9!#$%&''*+/=?^_`{|}~-]{1,64}(\.[a-z0-9!#$%&''*+/=?^_`{|}~-]{1,64})*@[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)*$'
    and email !~ '[[:space:][:cntrl:]<>",;()\[\]\\]'));

-- 2. Clearing an uncertain notification (finding F7 of the Codex review). The administration marks a notification whose
--    acceptance by the mail server stayed unknown as cleared: it stays uncertain and is never sent, the mark records who
--    looked at it and when. Only an uncertain notification can carry the mark.
alter table notifications_item add column cleared_at timestamptz;
alter table notifications_item add column cleared_by uuid;
alter table notifications_item add constraint notifications_item_cleared
    check ((cleared_at is null) = (cleared_by is null) and (cleared_at is null or state = 'uncertain'));
