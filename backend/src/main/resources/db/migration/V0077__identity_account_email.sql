-- Optional mail address of an account (TASK-194, DEC-208). The notifications module sends its mails of stage 1 to it; nothing
-- else reads it. It belongs to internal accounts only and is kept by the account administration, also for directory accounts,
-- because the directory attribute is not read. The address is stored in lower case in the plain form the application sends to.
alter table identity_account add column email text;
alter table identity_account add constraint identity_account_email_form check (email is null or (
    char_length(email) between 3 and 254 and email = lower(email) and email ~ '^[^@]+@[^@]+$' and email !~ '[[:space:][:cntrl:]<>",;()\[\]\\]'));
alter table identity_account add constraint identity_account_email_internal check (email is null or kind = 'internal');
