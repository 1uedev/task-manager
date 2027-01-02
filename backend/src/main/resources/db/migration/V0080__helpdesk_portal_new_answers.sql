-- Posts of portal accounts as new customer answers (TASK-197, DEC-211). Like a mail that joins an existing ticket (V0052), a
-- post of a portal account is new until a person who may reply in the project marks it as seen for everybody. Every post of a
-- portal account joins a ticket that exists already, so each one carries its time of joining; answers of the support never do.
-- Posts written before this migration stay unmarked and are no new answers.
alter table helpdesk_portal_post add column joined_at timestamptz;
alter table helpdesk_portal_post add column seen_at timestamptz;
alter table helpdesk_portal_post add column seen_by uuid;
alter table helpdesk_portal_post add column version bigint not null default 1;
alter table helpdesk_portal_post add constraint helpdesk_portal_post_new_answer
    check ((seen_at is null) = (seen_by is null) and (seen_at is null or joined_at is not null)
        and (joined_at is null or author_kind = 'customer'));
create index helpdesk_portal_post_new_answer on helpdesk_portal_post (company_id, project_id, joined_at desc)
    where joined_at is not null and seen_at is null;
