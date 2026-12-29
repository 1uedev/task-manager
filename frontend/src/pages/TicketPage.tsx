import { useEffect, useId, useMemo, useRef, useState, type FormEvent } from 'react';
import {
  assignTicketTag, assignTicketTagByName, listMembers, lookupAllTags, readHistory, readProject, readTicket, removeTicketTag, SLA_PRIORITIES, ticketTags, updateTicket,
  type CustomValues, type Project, type RelationDirection, type Result, type Tag, type Ticket, type TicketChange,
} from '../api/product.ts';
import {
  CUSTOM_PREFIX, customFieldsOf, formText, nextStatuses, parseViolation, requiredFor, sendValue, statusKeysOf, type CustomField,
} from '../app/configuration.ts';
import { useBrand } from '../brand/BrandProvider.tsx';
import { ConfirmDialog } from '../app/dialog.tsx';
import { Tabs } from '../app/tabs.tsx';
import { useBarHeight, useLoad, useLoadWatch, useUnsavedGuard } from '../app/hooks.ts';
import { hrefFor } from '../app/route.ts';
import { recordRecentTicket } from '../app/preferences.ts';
import { useAccountName, useChoosable, useSession } from '../app/session.tsx';
import { EmptyText, LoadedView, NoticeView, PageHead, SelectField, TextField, useProblemText, type Notice } from '../app/ui.tsx';
import { formatBytes, formatDateTime } from '../i18n/format.ts';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { CUSTOM_ERROR, CustomFieldInput, useCustomText } from './CustomFieldInput.tsx';
import { TicketAttachments } from './TicketAttachments.tsx';
import { TicketComments } from './TicketComments.tsx';
import { GitLinksPanel, useGitHistoryText } from './GitLinks.tsx';
import { TicketAiSummary } from './TicketAi.tsx';
import { TicketHelpdesk } from './TicketHelpdesk.tsx';
import { DIRECTIONS, TicketRelations } from './TicketRelations.tsx';
import { TicketRequirements } from './TicketRequirements.tsx';
import { TicketSla } from './TicketSla.tsx';
import { TicketTime } from './TimePage.tsx';
import { TagLabel, TagPicker, useTagProblemText } from './TagParts.tsx';
import { statusName, typeName } from './ProjectPage.tsx';
import { strip } from './visibleText.ts';

const FIELDS = ['title', 'description', 'type', 'status', 'assignee'] as const;
// The parts of the ticket page whose loads carry sources of the AI summary (TASK-144): helpdesk data with mails and sent
// replies, service deadlines with the priority, and the portal conversation.
const SUMMARY_SOURCES = ['helpdesk', 'sla', 'portal'] as const;
type Field = (typeof FIELDS)[number];
type Draft = Record<Field, string>;
// The text of every custom field control by field key.
type CustomDraft = Readonly<Record<string, string>>;
const FIELD_LABEL: Record<Field | 'tags' | 'attachments' | 'customer' | 'contact' | 'mail' | 'priority' | 'comments', MessageKey> = {
  title: 'field.title', description: 'field.description', type: 'field.type', status: 'field.status', assignee: 'field.assignee', tags: 'field.tags',
  attachments: 'field.attachments', customer: 'field.customer', contact: 'field.contact', mail: 'field.mail', priority: 'field.priority', comments: 'field.comments',
};

function customDraftOf(ticket: Ticket, fields: readonly CustomField[]): CustomDraft {
  return Object.fromEntries(fields.map((field) => [field.key, formText(ticket.customFields[field.key])]));
}

function draftOf(ticket: Ticket): Draft {
  const fields = ticket.fields as Partial<Record<Field, string | null>>;
  return Object.fromEntries(FIELDS.map((field) => [field, fields[field] ?? ''])) as Draft;
}

// One ticket: the readable fields, a form for the writable ones, tags and history. Rights and rules stay on the server;
// the page only shows what the answer allows and keeps the input when the server refuses or the ticket changed meanwhile.
export function TicketPage({ projectId, number }: { readonly projectId: string; readonly number: number }) {
  const { api } = useBrand();
  const [project, reloadProject] = useLoad(() => readProject(api, projectId), [api, projectId]);
  const [ticket, reloadTicket, replaceTicket] = useLoad(() => readTicket(api, projectId, number), [api, projectId, number]);
  const [round, setRound] = useState(0);
  // Counts refusals: after one the rights may have changed, so tags and history are loaded again from scratch and their old
  // content is not shown meanwhile, even though the ticket version stayed the same (finding F1 of the review of TASK-030).
  const [refusals, setRefusals] = useState(0);

  // The start page offers the recently opened tickets again (TASK-183); only their identifiers are kept in this browser.
  const { view: session } = useSession();
  const username = session.state === 'ready' ? session.session.username ?? '' : '';
  const opened = ticket.state === 'ok' && ticket.value.projectId === projectId && ticket.value.number === number;
  useEffect(() => {
    if (opened) recordRecentTicket(username, { projectId, number });
  }, [opened, username, projectId, number]);

  // A person may read the ticket but not its project (TASK-110, F2): the project answers 404 like an unknown one. The ticket
  // is shown with what its own answer allows, without the configuration of the project.
  const hidden = project.state === 'problem' && project.problem.status === 404;
  const view = (projectValue: Project | null) => (
    <LoadedView loaded={ticket} retry={reloadTicket}>
      {(ticketValue, etag) => (
        <TicketView key={ticketValue.id} project={projectValue ?? hiddenProject(projectId, ticketValue)} limited={projectValue === null}
          ticket={ticketValue} etag={etag ?? `"${ticketValue.version}"`} round={round} refusals={refusals}
          onChanged={(next, nextEtag) => {
            replaceTicket({ value: next, etag: nextEtag });
            setRound((value) => value + 1);
          }}
          onRefused={() => {
            reloadTicket();
            setRefusals((value) => value + 1);
          }}
          reloadTicket={reloadTicket} />
      )}
    </LoadedView>
  );
  if (hidden) return view(null);
  return (
    <LoadedView loaded={project} retry={reloadProject}>
      {(projectValue) => view(projectValue)}
    </LoadedView>
  );
}

// The project of a ticket whose project the person may not read: its identifier and the key from the ticket, no name and an
// empty configuration, so types, statuses and custom fields show their keys and offer no choices.
function hiddenProject(id: string, ticket: Ticket): Project {
  return {
    id, key: ticket.key.slice(0, ticket.key.lastIndexOf('-')), name: '', description: null, version: 0, manageable: false,
    configurationVersion: ticket.configurationVersion, createdAt: ticket.createdAt, updatedAt: ticket.updatedAt,
    configuration: { ticketTypes: [], statuses: [], initialStatus: '', transitions: [], customFields: [], fields: [] },
  };
}

function TicketView({ project, limited, ticket, etag, round, refusals, onChanged, onRefused, reloadTicket }: {
  readonly project: Project;
  // The person may not read the project: type, status and custom fields cannot be offered without its configuration.
  readonly limited: boolean;
  readonly ticket: Ticket;
  readonly etag: string;
  readonly round: number;
  readonly refusals: number;
  readonly onChanged: (ticket: Ticket, etag: string | null) => void;
  // The server refused a change: ticket, tags, history and the rights of the session are read again.
  readonly onRefused: () => void;
  readonly reloadTicket: () => void;
}) {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const name = useAccountName();
  const choosable = useChoosable();
  const { directory, refresh } = useSession();
  const text = useProblemText();
  const customFields = customFieldsOf(project.configuration);
  const customText = useCustomText();
  const [base, setBase] = useState<Draft>(() => draftOf(ticket));
  const [draft, setDraft] = useState<Draft>(() => draftOf(ticket));
  const [customBase, setCustomBase] = useState<CustomDraft>(() => customDraftOf(ticket, customFields));
  const [customDraft, setCustomDraft] = useState<CustomDraft>(() => customDraftOf(ticket, customFields));
  const [customErrors, setCustomErrors] = useState<Readonly<Record<string, string>>>({});
  const [notice, setNotice] = useState<Notice | null>(null);
  const [conflict, setConflict] = useState(false);
  const [busy, setBusy] = useState(false);
  const [members] = useLoad(() => listMembers(api, project.id), [api, project.id]);
  // Counts additions and removals of attachments, which change the history but not the version of the ticket (TASK-051).
  const [attachmentChanges, setAttachmentChanges] = useState(0);
  // The loads of the parts whose content is a source of the AI summary (TASK-144): every adopted answer, whatever started the
  // load, lets a shown summary be checked again once, as soon as none of these parts still waits for an answer.
  const sources = useLoadWatch(SUMMARY_SOURCES);
  // The fields of the form stand in two columns, so they name the form they belong to.
  const formId = useId();
  const [factsSlot, setFactsSlot] = useState<HTMLUListElement | null>(null);
  const [customerSlot, setCustomerSlot] = useState<HTMLDivElement | null>(null);
  // Tabs the person has no content for are left out; unknown until the part behind it has its answer.
  const [hasTime, setHasTime] = useState(true);
  const [hasAttachments, setHasAttachments] = useState(true);
  const [hasNotes, setHasNotes] = useState(true);
  const [discarding, setDiscarding] = useState(false);
  const conflictBox = useRef<HTMLDivElement>(null);
  // The refusal of an empty title belongs to its field (review of waves 2 and 3, H4); the success message is brought into view,
  // because the bar that was used to save has gone by then and the message stands at the top (H3).
  const [titleError, setTitleError] = useState<string | null>(null);
  const titleInput = useRef<HTMLInputElement>(null);
  const noticeBox = useRef<HTMLDivElement>(null);
  const setBar = useBarHeight('--save-bar-height');
  useEffect(() => {
    if (notice?.kind === 'success') noticeBox.current?.scrollIntoView({ block: 'nearest' });
  }, [notice]);
  // The bar with the save button is at the bottom; the explanation of a conflict at the top is brought into view.
  useEffect(() => {
    if (conflict) conflictBox.current?.scrollIntoView({ block: 'nearest' });
  }, [conflict]);
  const readable = new Set(Object.keys(ticket.fields));
  const writable = new Set<string>(limited ? ticket.writableFields.filter((field) => field !== 'type' && field !== 'status'
    && !field.startsWith(CUSTOM_PREFIX)) : ticket.writableFields);
  const changed = FIELDS.filter((field) => writable.has(field) && draft[field] !== base[field]);
  const customChanged = customFields.filter((field) => writable.has(`${CUSTOM_PREFIX}${field.key}`) && customDraft[field.key] !== customBase[field.key]);
  const dirty = changed.length > 0 || customChanged.length > 0;
  useUnsavedGuard(dirty);

  // A newer version from the server replaces what was shown, but never what the person typed and did not save.
  useEffect(() => {
    const fresh = draftOf(ticket);
    setDraft((current) => Object.fromEntries(FIELDS.map((field) => [field, current[field] !== base[field] ? current[field] : fresh[field]])) as Draft);
    setBase(fresh);
    const freshCustom = customDraftOf(ticket, customFields);
    setCustomDraft((current) => Object.fromEntries(customFields.map((field) => [field.key, current[field.key] !== customBase[field.key] ? current[field.key] ?? '' : freshCustom[field.key] ?? ''])));
    setCustomBase(freshCustom);
  }, [ticket]);

  const config = project.configuration;
  // The steps of the workflow of the type the ticket will have, from the status it has now.
  const statusOptions = useMemo(() => {
    const allowed = new Set(nextStatuses(config, draft.type, base.status));
    return config.statuses.filter((status) => allowed.has(status.key)).map((status) => ({ value: status.key, label: status.name }));
  }, [config, base.status, draft.type]);
  const required = draft.status !== base.status ? requiredFor(config, draft.type, base.status, draft.status) : [];
  const fieldName = (id: string) => id.startsWith(CUSTOM_PREFIX)
    ? customFields.find((field) => `${CUSTOM_PREFIX}${field.key}` === id)?.name ?? id : t(FIELD_LABEL[id as Field] ?? 'field.title');
  const people = members.state === 'ok'
    ? members.value.map((member) => member.accountId).filter(choosable)
    : [...directory.values()].filter((entry) => entry.active && entry.kind !== 'portal').map((entry) => entry.id);
  const persons = people.map((id) => ({ id, name: name(id) }));

  async function save(event: FormEvent) {
    event.preventDefault();
    if (changed.length === 0 && customChanged.length === 0) return;
    setTitleError(null);
    if (changed.includes('title') && strip(draft.title) === '') {
      setTitleError(t('tickets.error.title'));
      return titleInput.current?.focus();
    }
    const change: TicketChange = {};
    for (const field of changed) {
      const value = field === 'title' ? strip(draft.title) : draft[field];
      Object.assign(change, { [field]: (field === 'description' || field === 'assignee') && value === '' ? null : value });
    }
    const values: Record<string, string | number | boolean | null> = {};
    const errors: Record<string, string> = {};
    for (const field of customChanged) {
      const value = sendValue(field.type, customDraft[field.key] ?? '');
      if (value === undefined) errors[field.key] = t('custom.error.invalid');
      else values[field.key] = value;
    }
    setCustomErrors(errors);
    if (Object.keys(errors).length > 0) return;
    if (customChanged.length > 0) Object.assign(change, { customFields: values satisfies CustomValues });
    // What was sent; input typed while the answer is outstanding is not part of it and stays unsaved (finding F2).
    const sent = draft;
    const sentCustom = customDraft;
    setBusy(true);
    setNotice(null);
    const result = await updateTicket(api, project.id, ticket.number, etag, change);
    setBusy(false);
    if (result.kind === 'ok') {
      const fresh = draftOf(result.data.value);
      const freshCustom = customDraftOf(result.data.value, customFields);
      setConflict(false);
      setBase(fresh);
      setDraft((current) => Object.fromEntries(FIELDS.map((field) => [field, current[field] !== sent[field] ? current[field] : fresh[field]])) as Draft);
      setCustomBase(freshCustom);
      setCustomDraft((current) => Object.fromEntries(customFields.map((field) => [field.key,
        current[field.key] !== sentCustom[field.key] ? current[field.key] ?? '' : freshCustom[field.key] ?? ''])));
      onChanged(result.data.value, result.data.etag);
      return setNotice({ kind: 'success', text: t('ticket.saved') });
    }
    if (result.problem.status === 412) {
      // Someone else saved first: load the current version, keep the input and let the person decide.
      setConflict(true);
      reloadTicket();
      return;
    }
    if (result.problem.status === 403) {
      onRefused();
      // The message says the rights are reloaded, so it waits for them.
      await refresh();
    }
    const reasons = (result.problem.violations ?? []).map((code) => violationText(code)).filter((reason): reason is string => reason !== null);
    const base = text(result.problem, {
      'ticket.transition_not_allowed': 'ticket.error.transition',
      'ticket.required_field_inaccessible': 'ticket.error.requiredFieldInaccessible',
      'request.invalid': 'tickets.error.invalid',
      'auth.forbidden': 'ticket.error.forbidden',
    });
    setNotice({ kind: 'info', text: reasons.length > 0 ? `${base} ${reasons.join(' ')}` : base });
  }

  // A reason the server names for the input, in words; null for one the interface has no text for.
  function violationText(code: string): string | null {
    const parsed = parseViolation(code);
    const key = parsed === null ? undefined : CUSTOM_ERROR[parsed.reason];
    return parsed === null || key === undefined ? null : `${fieldName(parsed.field)}: ${t(key)}`;
  }

  const display = (field: Field): string => {
    const value = (ticket.fields as Partial<Record<Field, string | null>>)[field];
    if (field === 'status') return statusName(project, value);
    if (field === 'type') return typeName(project, value);
    if (field === 'assignee') return value ? name(value) : t('field.nobody');
    return value ?? '';
  };

  const input = (field: Field) => {
    const label = t(FIELD_LABEL[field]);
    const set = (value: string) => {
      if (field === 'title') setTitleError(null);
      setDraft((current) => ({ ...current, [field]: value }));
    };
    switch (field) {
      case 'title':
        return <TextField form={formId} label={label} value={draft.title} onChange={set} required maxLength={200} error={titleError} inputRef={titleInput} />;
      case 'description':
        return <TextField form={formId} label={label} value={draft.description} onChange={set} multiline maxLength={20000} />;
      case 'type':
        return <SelectField form={formId} label={label} value={draft.type} onChange={set} options={config.ticketTypes.map((item) => ({ value: item.key, label: item.name }))} />;
      case 'status':
        return <SelectField form={formId} label={label} value={draft.status} onChange={set} options={statusOptions} />;
      case 'assignee':
        return <SelectField form={formId} label={label} value={draft.assignee} onChange={set}
          options={[{ value: '', label: t('field.nobody') }, ...people.map((id) => ({ value: id, label: name(id) }))]} />;
    }
  };

  const fieldView = (field: Field) => {
    if (!readable.has(field)) return <p key={field} className="hint" data-field={field}>{t('ticket.hiddenField', { field: t(FIELD_LABEL[field]) })}</p>;
    if (writable.has(field)) return <div key={field} data-field={field}>{input(field)}</div>;
    return (
      <div key={field} className="field readonly" data-field={field}>
        <span className="label-small">{t(FIELD_LABEL[field])}</span>
        <p className={field === 'description' ? 'prewrap' : undefined}>{display(field) || t('field.empty')}</p>
      </div>
    );
  };

  function discard() {
    setDraft(base);
    setCustomDraft(customBase);
    setCustomErrors({});
    setNotice(null);
    setConflict(false);
  }

  const unsaved = [...changed.map((field) => t(FIELD_LABEL[field])), ...customChanged.map((field) => field.name)].join(', ');

  return (
    <>
      {limited
        ? <p className="breadcrumb">{project.key}</p>
        : <p className="breadcrumb"><a href={hrefFor({ name: 'project', id: project.id, tab: 'tickets' })}>{`${project.key} · ${project.name}`}</a></p>}
      <PageHead title={readable.has('title') ? `${ticket.key} · ${display('title')}` : ticket.key}
        intro={t('ticket.meta', { version: ticket.version, by: name(ticket.updatedBy), date: formatDateTime(ticket.updatedAt, language) })} />
      <ul className="ticket-facts" aria-label={t('ticket.facts')} ref={setFactsSlot}>
        {(['status', 'assignee'] as const).filter((field) => readable.has(field)).map((field) => (
          <li key={field} data-fact={field}><span className="label-small">{t(FIELD_LABEL[field])}</span> <span className="badge">{display(field) || t('field.empty')}</span></li>
        ))}
      </ul>
      {conflict && (
        <div role="alert" className="state state-problem" data-testid="ticket-conflict" ref={conflictBox}>
          <p className="state-title">{t('ticket.conflict.title')}</p>
          <p>{t('ticket.conflict.text')}</p>
          <p className="actions">
            <button type="button" className="secondary" onClick={() => {
              setDraft(draftOf(ticket));
              setConflict(false);
            }}>{t('ticket.conflict.discard')}</button>
          </p>
        </div>
      )}
      {limited && <p className="hint" data-testid="ticket-project-hidden">{t('ticket.projectHidden')}</p>}
      <div ref={noticeBox}>{!dirty && <NoticeView notice={notice} />}</div>
      <div className="ticket-layout">
        <section aria-labelledby="ticket-fields" className="panel ticket-content">
          <h2 id="ticket-fields">{t('ticket.fields')}</h2>
          <form id={formId} onSubmit={(event) => void save(event)} noValidate>
            {(['title', 'description'] as const).map(fieldView)}
            {writable.size === 0 && <p className="hint">{t('ticket.readOnly')}</p>}
          </form>
        </section>
        <div className="ticket-main">
          <Tabs label={t('ticket.tabs')} tabs={[
            {
              id: 'activity', label: t('ticket.tab.activity'), content: (
                <>
                  <TicketAiSummary key={`ai-${refusals}`} project={project} ticket={ticket} round={round + attachmentChanges}
                    sources={sources.state} />
                  <TicketHelpdesk key={`helpdesk-${refusals}`} project={project} ticket={ticket} round={round} onChanged={() => setAttachmentChanges((value) => value + 1)}
                    onLoad={sources.reports.helpdesk} onPortalLoad={sources.reports.portal} customerSlot={customerSlot} />
                  <History key={`history-${refusals}`} project={project} ticket={ticket} round={round + attachmentChanges} />
                </>
              ),
            },
            {
              id: 'time', label: t('ticket.tab.time'), hidden: !hasTime, content: (
                <TicketTime key={`time-${refusals}`} projectId={project.id} ticketNumber={ticket.number} round={round} onAvailable={setHasTime} />
              ),
            },
            {
              id: 'notes', label: t('ticket.tab.notes'), hidden: !hasNotes, content: (
                <TicketComments key={`notes-${refusals}`} project={project} ticket={ticket} round={round + attachmentChanges}
                  onChanged={() => setAttachmentChanges((value) => value + 1)} onAvailable={setHasNotes} />
              ),
            },
            {
              id: 'attachments', label: t('ticket.tab.attachments'), hidden: !hasAttachments, content: (
                <TicketAttachments key={`attachments-${refusals}`} project={project} ticket={ticket} round={round}
                  onChanged={() => setAttachmentChanges((value) => value + 1)} onAvailable={setHasAttachments} />
              ),
            },
          ]} />
        </div>
        <div className="ticket-side">
          <section aria-labelledby="ticket-properties" className="panel">
            <h2 id="ticket-properties">{t('ticket.properties')}</h2>
            {(['status', 'assignee', 'type'] as const).map(fieldView)}
            {required.length > 0 && <p className="hint" data-testid="transition-requires">{t('ticket.requires', { fields: required.map(fieldName).join(', ') })}</p>}
            {customFields.map((field) => {
              const id = `${CUSTOM_PREFIX}${field.key}`;
              const shown = field.key in ticket.customFields;
              if (writable.has(id)) {
                return (
                  <div key={id} data-field={id}>
                    <CustomFieldInput form={formId} field={field} value={customDraft[field.key] ?? ''} people={persons} error={customErrors[field.key] ?? null}
                      onChange={(value) => setCustomDraft((current) => ({ ...current, [field.key]: value }))} />
                  </div>
                );
              }
              if (!shown) return null;
              return (
                <div key={id} className="field readonly" data-field={id}>
                  <span className="label-small">{field.name}</span>
                  <p className={field.type === 'longtext' ? 'prewrap' : undefined}>{customText(field, ticket.customFields[field.key], name)}</p>
                </div>
              );
            })}
            {limited && Object.entries(ticket.customFields).map(([key, value]) => (
              <div key={key} className="field readonly" data-field={`${CUSTOM_PREFIX}${key}`}>
                <span className="label-small">{key}</span>
                <p>{typeof value === 'boolean' ? t(value ? 'custom.yes' : 'custom.no') : String(value)}</p>
              </div>
            ))}
          </section>
          <TicketSla key={`sla-${refusals}`} project={project} ticket={ticket} round={round + attachmentChanges} onChanged={() => setAttachmentChanges((value) => value + 1)}
            onLoad={sources.reports.sla} factsSlot={factsSlot} />
          <div className="slot" ref={setCustomerSlot} />
          <TicketTags key={`tags-${refusals}`} project={project} ticket={ticket} round={round} />
          <TicketRelations key={`relations-${refusals}`} project={project} ticket={ticket} round={round} onChanged={() => setAttachmentChanges((value) => value + 1)} />
          <TicketRequirements key={`requirements-${refusals}`} project={project} ticket={ticket} round={round} onChanged={() => setAttachmentChanges((value) => value + 1)} />
          <GitLinksPanel key={`git-${refusals}`} target={{ kind: 'ticket', projectId: project.id, number: ticket.number }} round={round}
            onChanged={() => setAttachmentChanges((value) => value + 1)} />
        </div>
      </div>
      {dirty && (
        <div className="save-bar" data-testid="save-bar" ref={setBar}>
          <p className="save-text">{t('ticket.unsaved', { fields: unsaved })}</p>
          <NoticeView notice={notice} />
          <p className="actions">
            <button type="submit" form={formId} disabled={busy}>{t('ticket.save')}</button>
            <button type="button" className="secondary" disabled={busy} onClick={() => setDiscarding(true)}>{t('ticket.discard')}</button>
          </p>
        </div>
      )}
      {discarding && (
        <ConfirmDialog title={t('ticket.discardTitle')} confirmLabel={t('ticket.discardConfirm')} destructive
          onCancel={() => setDiscarding(false)} onConfirm={() => {
            setDiscarding(false);
            discard();
          }}>
          <p>{t('ticket.discardText')}</p>
        </ConfirmDialog>
      )}
    </>
  );
}

function TicketTags({ project, ticket, round }: { readonly project: Project; readonly ticket: Ticket; readonly round: number }) {
  const { t } = useI18n();
  const { api } = useBrand();
  const problemText = useTagProblemText();
  const [assigned, reload] = useLoad(() => ticketTags(api, project.id, ticket.number), [api, project.id, ticket.number, round]);
  const [notice, setNotice] = useState<Notice | null>(null);

  // Without the read rule for tags the section is not shown at all.
  if (assigned.state === 'problem' && (assigned.problem.status === 403 || assigned.problem.status === 404)) return null;
  // The server names tags among the writable fields exactly when it accepts assigning and removing them (review F1 of TASK-051).
  const editable = ticket.writableFields.includes('tags');

  async function settle(result: Result<true>) {
    if (result.kind === 'ok') return reload();
    // Without the read rule any more the section disappears on reload; the session reads its rights again on its own.
    if (result.problem.status === 403) reload();
    setNotice({ kind: 'info', text: problemText(result.problem) });
  }

  async function change(tagId: string, add: boolean) {
    setNotice(null);
    await settle(add ? await assignTicketTag(api, project.id, ticket.number, tagId) : await removeTicketTag(api, project.id, ticket.number, tagId));
  }

  async function create(name: string, catalog: 'company' | 'project') {
    setNotice(null);
    await settle(await assignTicketTagByName(api, project.id, ticket.number, name, catalog));
  }

  return (
    <section aria-labelledby="ticket-tags" className="panel">
      <h2 id="ticket-tags">{t('field.tags')}</h2>
      <NoticeView notice={notice} />
      <LoadedView loaded={assigned} retry={reload}>
        {(items) => (
          <>
            {items.length === 0 ? <EmptyText text={t('tags.none')} /> : (
              <ul className="chips" data-testid="ticket-tags">
                {items.map((tag) => (
                  <li key={tag.id} className={tag.archived ? 'archived' : undefined} title={tag.description ?? undefined}>
                    <TagLabel tag={tag} />
                    {editable && <button type="button" className="chip-remove" aria-label={t('tags.remove', { name: tag.name })} onClick={() => void change(tag.id, false)}>×</button>}
                  </li>
                ))}
              </ul>
            )}
            {editable && <TagPicker label={t('tags.assign')} projectId={project.id} exclude={new Set(items.map((tag) => tag.id))}
              onPick={(tag) => void change(tag.id, true)} onCreate={(name, catalog) => void create(name, catalog)} />}
          </>
        )}
      </LoadedView>
    </section>
  );
}

function parseJson(raw: string | null | undefined): Record<string, unknown> | null {
  if (raw === null || raw === undefined) return null;
  try {
    const value: unknown = JSON.parse(raw);
    return typeof value === 'object' && value !== null && !Array.isArray(value) ? value as Record<string, unknown> : null;
  } catch {
    return null;
  }
}

function parseReference(raw: string | null | undefined): { readonly name: string } | null {
  const value = parseJson(raw);
  return value !== null && typeof value.name === 'string' ? { name: value.name } : null;
}

// A received mail carries its sender, a reply of the helpdesk its recipient (TASK-058).
function parseMail(raw: string | null | undefined): { readonly from: string | null; readonly to: string | null; readonly subject: string | null } | null {
  const value = parseJson(raw);
  if (value === null) return null;
  return { from: typeof value.from === 'string' ? value.from : null, to: typeof value.reply === 'string' && typeof value.to === 'string' ? value.to : null,
    subject: typeof value.subject === 'string' ? value.subject : null };
}

function parseAttachment(raw: string | null | undefined): { readonly name: string; readonly size: number } | null {
  if (raw === null || raw === undefined) return null;
  try {
    const value: unknown = JSON.parse(raw);
    if (typeof value === 'object' && value !== null && 'name' in value && 'size' in value && typeof value.name === 'string' && typeof value.size === 'number') {
      return { name: value.name, size: value.size };
    }
  } catch {
    // Not a description; the entry is shown without a name.
  }
  return null;
}

function History({ project, ticket, round }: { readonly project: Project; readonly ticket: Ticket; readonly round: number }) {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const name = useAccountName();
  const [history, reload] = useLoad(() => readHistory(api, project.id, ticket.number), [api, project.id, ticket.number, round, ticket.version]);
  // The tags the history names, looked up by identifier, so archived and merged tags keep their names (TASK-072).
  const tagIds = history.state === 'ok'
    ? [...new Set(history.value.flatMap((entry) => entry.changes.filter((change) => change.field === 'tags').flatMap((change) => [change.from, change.to])
      .filter((id): id is string => typeof id === 'string' && id !== '')))].sort()
    : [];
  const tagKey = tagIds.join(',');
  const [named] = useLoad(() => lookupAllTags(api, project.id, tagIds),
    [api, project.id, tagKey]);
  const tagNames = new Map((named.state === 'ok' ? named.value : []).map((tag) => [tag.id, tag.mergedInto === null
    ? tag.name : t('history.tagMerged', { name: tag.name, target: tag.mergedInto.name })]));

  const customText = useCustomText();
  const custom = customFieldsOf(project.configuration);
  const value = (field: string, raw: string | null | undefined) => {
    if (raw === null || raw === undefined || raw === '') return t('field.empty');
    if (field.startsWith(CUSTOM_PREFIX)) {
      const definition = custom.find((item) => `${CUSTOM_PREFIX}${item.key}` === field);
      return definition === undefined ? raw : customText(definition, raw, name);
    }
    if (field === 'status') return statusName(project, raw);
    if (field === 'type') return typeName(project, raw);
    if (field === 'assignee') return name(raw);
    if (field === 'tags') return tagNames.get(raw) ?? raw.slice(0, 8);
    if (field === 'priority' && (SLA_PRIORITIES as readonly string[]).includes(raw)) return t(`priority.${raw}` as MessageKey);
    return raw;
  };

  // The attachment as the server describes it in the history: a JSON text with its name and size.
  const attachmentText = (added: string | null | undefined, removed: string | null | undefined) => {
    const described = parseAttachment(added ?? removed);
    if (described === null) return t(added ? 'history.attachmentAdded' : 'history.attachmentRemoved', { name: t('field.empty'), size: '' });
    return t(added ? 'history.attachmentAdded' : 'history.attachmentRemoved', { name: described.name, size: formatBytes(described.size, language) });
  };

  // A requirement link as the server keeps it in the history: "ANF-n:revision" (TASK-097).
  const gitText = useGitHistoryText();
  const requirementText = (from: string | null | undefined, to: string | null | undefined) => {
    const part = (raw: string | null | undefined) => {
      const at = (raw ?? '').lastIndexOf(':');
      return at < 0 ? { key: raw ?? '', revision: '' } : { key: (raw ?? '').slice(0, at), revision: (raw ?? '').slice(at + 1) };
    };
    const before = part(from);
    const after = part(to);
    if (!from) return t('history.requirementLinked', { key: after.key, revision: after.revision });
    if (!to) return t('history.requirementUnlinked', { key: before.key });
    return t('history.requirementSwitched', { key: after.key, from: before.revision, to: after.revision });
  };

  // A relation as the server keeps it in the history (TASK-193): view, ticket id and key separated by colons; a wiki page has the word wiki, the page id and the title.
  const relationText = (from: string | null | undefined, to: string | null | undefined) => {
    const raw = to ?? from ?? '';
    const parts = raw.split(':');
    const kind = parts[0] ?? '';
    const label = parts.slice(2).join(':');
    const added = to !== null && to !== undefined;
    if (kind === 'wiki') {
      return t(added ? 'history.pageLinked' : 'history.pageUnlinked', { title: label === '' ? t('history.pageUnavailable') : label });
    }
    const direction = (DIRECTIONS as readonly string[]).includes(kind) ? t(`relations.direction.${kind as RelationDirection}`) : kind;
    return t(added ? 'history.relationAdded' : 'history.relationRemoved', { label: direction, key: label });
  };

  // An internal note as the server keeps it in the history: only the kind and the identifier, never the text (TASK-192).
  const commentText = (stored: string | null) => t(stored?.startsWith('edited:') ? 'history.commentEdited' : stored?.startsWith('retracted:') ? 'history.commentRetracted' : 'history.commentAdded');
  // Customer and contact as the server keeps them in the history: a JSON text with the name they had then (TASK-057).
  const referenceText = (raw: string | null | undefined) => parseReference(raw)?.name ?? t('field.empty');
  const mailText = (raw: string | null | undefined) => {
    const mail = parseMail(raw);
    if (mail?.to) return t('history.replyConfirmed', { to: mail.to, subject: mail.subject ?? t('inbox.noSubject') });
    return t('history.mailReceived', { from: mail?.from ?? t('inbox.noSender'), subject: mail?.subject ?? t('inbox.noSubject') });
  };

  return (
    <section aria-labelledby="ticket-history" className="panel">
      <h2 id="ticket-history">{t('history.title')}</h2>
      <LoadedView loaded={history} retry={reload}>
        {(entries) => entries.length === 0
          ? <EmptyText text={t('history.empty')} /> : (
          <ol className="history" data-testid="history">
            {[...entries].reverse().map((entry, index) => (
              <li key={`${entry.version}-${index}`}>
                <p className="hint">{t('history.entry', { version: entry.version, by: name(entry.actor), date: formatDateTime(entry.occurredAt, language) })}</p>
                <ul>
                  {entry.changes.map((change, position) => (
                    <li key={position}>
                      {change.field === 'tags'
                        ? t(change.to ? 'history.tagAdded' : 'history.tagRemoved', { tag: value('tags', change.to ?? change.from) })
                        : change.field === 'requirements'
                        ? requirementText(change.from, change.to)
                        : change.field === 'relations'
                        ? relationText(change.from, change.to)
                        : change.field === 'git'
                        ? gitText(change.from, change.to)
                        : change.field === 'comments'
                        ? commentText(change.to ?? change.from)
                        : change.field === 'attachments'
                        ? attachmentText(change.to, change.from)
                        : change.field === 'mail'
                        ? mailText(change.to ?? change.from)
                        : change.field === 'customer' || change.field === 'contact'
                        ? t('history.change', { field: t(FIELD_LABEL[change.field]), from: referenceText(change.from), to: referenceText(change.to) })
                        : t('history.change', { field: change.field.startsWith(CUSTOM_PREFIX)
                          ? custom.find((item) => `${CUSTOM_PREFIX}${item.key}` === change.field)?.name ?? change.field
                          : t(FIELD_LABEL[change.field as Field] ?? 'field.title'), from: value(change.field, change.from), to: value(change.field, change.to) })}
                    </li>
                  ))}
                </ul>
              </li>
            ))}
          </ol>
        )}
      </LoadedView>
    </section>
  );
}
