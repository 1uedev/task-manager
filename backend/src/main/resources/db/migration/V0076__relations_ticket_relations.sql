-- Relations between tickets and links of tickets with wiki pages (TASK-193, DEC-207).
-- A relation joins two tickets of one company, which may lie in different projects. "related" is symmetric and stored once with
-- the smaller identifier first; "blocks" (from blocks to) and "duplicate_of" (from is a duplicate of to) are directed. Tickets
-- and wiki pages belong to other modules, so their identifiers carry no foreign key; both are never deleted. A relation is
-- organisational: it changes neither status nor version of a ticket, but it is recorded in the history of both tickets.
create table ticket_relation (
    id uuid primary key,
    company_id uuid not null,
    kind text not null check (kind in ('related', 'blocks', 'duplicate_of')),
    from_ticket uuid not null,
    to_ticket uuid not null,
    created_at timestamptz not null,
    created_by uuid not null,
    check (from_ticket <> to_ticket),
    check (kind <> 'related' or from_ticket < to_ticket),
    unique (kind, from_ticket, to_ticket)
);
create index ticket_relation_from on ticket_relation (from_ticket);
create index ticket_relation_to on ticket_relation (to_ticket);
-- A ticket is the duplicate of at most one other ticket.
create unique index ticket_relation_one_original on ticket_relation (from_ticket) where kind = 'duplicate_of';

create table ticket_wiki_link (
    ticket_id uuid not null,
    page_id uuid not null,
    company_id uuid not null,
    linked_at timestamptz not null,
    linked_by uuid not null,
    primary key (ticket_id, page_id)
);
create index ticket_wiki_link_page on ticket_wiki_link (page_id);
