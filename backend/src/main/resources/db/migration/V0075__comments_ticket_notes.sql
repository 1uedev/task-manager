-- Internal notes at tickets (TASK-192, DEC-206). A comment is plain text of a person at one ticket and is never shown to a
-- customer. It is never deleted: a change and a retraction keep every earlier text as a revision. The newest revision always
-- equals the row. The text is stored here only; the ticket history, the events and the logs name the kind of change and the
-- identifier, never the text.
create table ticket_comment (
    id uuid primary key,
    company_id uuid not null,
    project_id uuid not null,
    ticket_id uuid not null references ticket (id),
    author_id uuid not null,
    body text not null check (char_length(body) between 1 and 20000),
    created_at timestamptz not null,
    updated_at timestamptz not null,
    retracted_at timestamptz,
    retracted_by uuid,
    version bigint not null check (version > 0),
    check ((retracted_at is null) = (retracted_by is null))
);
create index ticket_comment_ticket on ticket_comment (ticket_id, created_at, id);

create table ticket_comment_revision (
    comment_id uuid not null references ticket_comment (id),
    revision integer not null check (revision > 0),
    kind text not null check (kind in ('created', 'edited', 'retracted')),
    occurred_at timestamptz not null,
    actor_id uuid not null,
    body text not null check (char_length(body) between 1 and 20000),
    primary key (comment_id, revision)
);
