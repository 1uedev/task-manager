-- Mail notifications of stage 1 (TASK-194, DEC-208). One row of settings per company and one row per notification: a notification
-- is one mail to one person about one event. The unique key (kind, event_key, recipient_id) stores each event once per person, so a
-- repeated processing of the same change, answer or escalation stage never creates a second mail. The rows hold no text of a
-- ticket, a mail or a note: the mail is built from the then valid rights of the recipient when it is sent.
create table notifications_setting (
    company_id uuid primary key,
    -- The helpdesk mailbox whose SMTP access sends the notifications; no reference, the module of the mailboxes owns that table.
    mailbox_id uuid,
    language text not null default 'de' check (language in ('de', 'en')),
    assignment_enabled boolean not null default false,
    answer_enabled boolean not null default false,
    escalation_enabled boolean not null default false,
    version bigint not null default 1,
    updated_at timestamptz not null,
    updated_by uuid
);

create table notifications_item (
    id uuid primary key,
    -- The position for paging the list, newest first.
    seq bigint generated always as identity,
    company_id uuid not null,
    project_id uuid not null,
    ticket_id uuid not null,
    kind text not null check (kind in ('assignment', 'answer', 'escalation')),
    -- Names the event once: ticket and version of the assignment, the entry of the answer, the stored stage of the escalation.
    event_key text not null check (char_length(event_key) between 1 and 200),
    recipient_id uuid not null,
    -- The group an escalation addressed; checked again at sending. Empty for the other kinds.
    group_id uuid,
    -- What the event says beyond its kind: the clock and the share of an escalation as first_response:80; empty otherwise.
    detail text check (detail is null or char_length(detail) <= 100),
    -- pending: waits for its job; sending: handed to the SMTP server, outcome open; sent; skipped: not sent on purpose, with the
    -- reason; failed: certainly not accepted; uncertain: the server may have accepted it, nobody sends it again by itself.
    state text not null check (state in ('pending', 'sending', 'sent', 'skipped', 'failed', 'uncertain')),
    reason text check (reason is null or char_length(reason) <= 100),
    job_id uuid,
    attempts integer not null default 0,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    sent_at timestamptz,
    constraint notifications_item_once unique (kind, event_key, recipient_id)
);
create index notifications_item_company_seq on notifications_item (company_id, seq desc);
create index notifications_item_open on notifications_item (updated_at, id) where state in ('pending', 'sending');

-- Changes of the settings: who switched what. No address, no text of a mail.
create table notifications_audit_event (
    id bigint generated always as identity primary key,
    occurred_at timestamptz not null,
    company_id uuid not null,
    actor_account_id uuid,
    actor text,
    event text not null check (char_length(event) between 1 and 100),
    detail text check (detail is null or char_length(detail) <= 500)
);
