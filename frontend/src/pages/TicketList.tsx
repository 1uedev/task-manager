import { useEffect, useRef, useState, type FormEvent, type MouseEvent } from 'react';
import { createTicket, listMembers, listTickets, lookupAllTags, type Member, type Project, type Tag, type TicketListItem } from '../api/product.ts';
import { CUSTOM_PREFIX, customFieldsOf, sendValue } from '../app/configuration.ts';
import { ConfirmDialog, Modal } from '../app/dialog.tsx';
import { useLoad, useUnsavedGuard } from '../app/hooks.ts';
import { hrefFor, navigate, navigateAsked } from '../app/route.ts';
import { useAccountName, useChoosable } from '../app/session.tsx';
import { SortHeader } from '../app/sort.tsx';
import { EmptyText, LoadedView, SelectField, TextField, useProblemText } from '../app/ui.tsx';
import { useBrand } from '../brand/BrandProvider.tsx';
import { formatDateTime } from '../i18n/format.ts';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { CUSTOM_ERROR, CustomFieldInput } from './CustomFieldInput.tsx';
import { statusName, typeName } from './ProjectPage.tsx';
import { SelectionBar, SelectPage, SelectTicket, TagFilter, TagLabel, useTicketSelection, type TagFilterValue, type TicketSelection } from './TagParts.tsx';
import {
  ALL_TICKETS, firstDescending, listQuery, listSearch, MY_OPEN, narrowed, OVERDUE, readListState, type ListState, type SortColumn,
} from './ticketListState.ts';
import { strip } from './visibleText.ts';

const PAGE = 50;
const PRIORITIES = ['low', 'normal', 'high', 'critical'] as const;
const VIEWS: readonly (readonly [MessageKey, Partial<ListState>])[] = [['tickets.view.all', {}], ['tickets.view.mine', MY_OPEN], ['tickets.view.overdue', OVERDUE]];

// The tickets of a project (TASK-181): views, filters and a text search kept in the address, sortable columns and a dialog for a
// new ticket. The server filters and sorts all tickets of the project and refuses a filter over a field the person may not read.
export function TicketsTab({ project }: { readonly project: Project }) {
  const { t } = useI18n();
  const { api } = useBrand();
  const name = useAccountName();
  const [state, setState] = useState<ListState>(() => readListState(globalThis.location.hash));
  const [draft, setDraft] = useState(state.q);
  const [round, setRound] = useState(0);
  const [creating, setCreating] = useState(false);
  const selection = useTicketSelection();
  const [members] = useLoad(() => listMembers(api, project.id), [api, project.id]);
  const latest = useRef(state);
  latest.current = state;
  const [tags, remember] = useFilterTags(project.id, state.tags, (gone) => update({ tags: latest.current.tags.filter((id) => !gone.includes(id)) }));

  // A link to the list without its filters, such as the tab, shows the plain list again.
  useEffect(() => {
    const onChange = () => {
      const next = readListState(globalThis.location.hash);
      setState(next);
      setDraft(next.q);
    };
    globalThis.addEventListener('hashchange', onChange);
    return () => globalThis.removeEventListener('hashchange', onChange);
  }, []);

  function update(patch: Partial<ListState>) {
    const next = { ...latest.current, ...patch };
    latest.current = next;
    if (patch.q !== undefined) setDraft(patch.q);
    globalThis.history.replaceState(globalThis.history.state, '', `${hrefFor({ name: 'project', id: project.id, tab: 'tickets' })}${listSearch(next)}`);
    setState(next);
  }

  // The search text narrows the list shortly after typing stops.
  useEffect(() => {
    if (draft === state.q) return;
    const timer = setTimeout(() => update({ q: draft }), 300);
    return () => clearTimeout(timer);
  }, [draft, state]);

  const reset = () => update({ ...ALL_TICKETS, sort: state.sort, descending: state.descending });
  const filters = listSearch({ ...state, sort: 'number', descending: true });
  const view = (patch: Partial<ListState>) => update({ ...ALL_TICKETS, ...patch, sort: state.sort, descending: state.descending });
  const tagValue: TagFilterValue = { match: state.match, tags };
  const people = members.state === 'ok' ? members.value : [];
  const statuses = project.configuration.statuses;

  return (
    <section aria-labelledby="ticket-list">
      <div className="section-head">
        <h2 id="ticket-list">{t('tickets.list')}</h2>
        <button type="button" onClick={() => setCreating(true)}>{t('tickets.create')}</button>
      </div>
      {creating && <CreateDialog project={project} onClose={() => setCreating(false)} />}
      <div className="segmented" role="group" aria-label={t('tickets.views')}>
        {VIEWS.map(([label, patch]) => (
          <button key={label} type="button" aria-pressed={filters === listSearch({ ...ALL_TICKETS, ...patch })} onClick={() => view(patch)}>{t(label)}</button>
        ))}
      </div>
      <form className="ticket-toolbar" role="search" data-testid="ticket-toolbar" onSubmit={(event) => { event.preventDefault(); update({ q: draft }); }}>
        <TextField label={t('tickets.search')} value={draft} onChange={setDraft} type="search" maxLength={200} />
        <SelectField label={t('field.status')} value={state.status} onChange={(status) => update({ status })}
          options={[{ value: '', label: t('tickets.filter.any') }, { value: 'state:open', label: t('tickets.filter.open') }, { value: 'state:done', label: t('tickets.filter.done') },
            ...statuses.map((status) => ({ value: status.key, label: status.name }))]} />
        <SelectField label={t('field.assignee')} value={state.assignee} onChange={(assignee) => update({ assignee })}
          options={[{ value: '', label: t('tickets.filter.any') }, { value: 'me', label: t('tickets.filter.me') }, { value: 'none', label: t('field.nobody') },
            ...people.map((member: Member) => ({ value: member.accountId, label: name(member.accountId) }))]} />
        <SelectField label={t('field.type')} value={state.type} onChange={(type) => update({ type })}
          options={[{ value: '', label: t('tickets.filter.any') }, ...project.configuration.ticketTypes.map((type) => ({ value: type.key, label: type.name }))]} />
        <SelectField label={t('field.priority')} value={state.priority} onChange={(priority) => update({ priority })}
          options={[{ value: '', label: t('tickets.filter.any') }, ...PRIORITIES.map((priority) => ({ value: priority, label: t(`priority.${priority}`) }))]} />
      </form>
      <details className="ticket-tags" open={state.match !== 'all' || state.tags.length > 0}>
        <summary>{t('tagFilter.legend')}</summary>
        <TagFilter projectId={project.id} value={tagValue}
          onChange={(value) => { remember(value.tags); update({ match: value.match, tags: value.tags.map((tag) => tag.id) }); }} />
      </details>
      <SelectionBar selection={selection} projectId={project.id} collapsible onDone={() => setRound((value) => value + 1)} />
      <TicketResults key={`${listSearch(state)}:${round}`} project={project} state={state} selection={selection}
        onSort={(column) => update({ sort: column, descending: state.sort === column ? !state.descending : firstDescending(column) })} onReset={reset} />
    </section>
  );
}

// The tags named by the filter of an address: their names and colors come from the catalogs. Unknown ones leave the filter.
function useFilterTags(projectId: string, ids: readonly string[], drop: (gone: readonly string[]) => void)
  : readonly [readonly Tag[], (tags: readonly Tag[]) => void] {
  const { api } = useBrand();
  const [known, setKnown] = useState<ReadonlyMap<string, Tag>>(() => new Map());
  const remember = (tags: readonly Tag[]) => setKnown((previous) => new Map([...previous, ...tags.map((tag) => [tag.id, tag] as const)]));
  const wanted = ids.filter((id) => !known.has(id)).join(',');
  useEffect(() => {
    if (wanted === '') return;
    let current = true;
    void lookupAllTags(api, projectId, wanted.split(',')).then((result) => {
      if (!current || result.kind !== 'ok') return;
      remember(result.data.value);
      const found = new Set(result.data.value.map((tag) => tag.id));
      const gone = wanted.split(',').filter((id) => !found.has(id));
      if (gone.length > 0) drop(gone);
    });
    return () => { current = false; };
  }, [api, projectId, wanted]);
  return [ids.flatMap((id) => known.get(id) ?? []), remember];
}

function TicketResults({ project, state, selection, onSort, onReset }: {
  readonly project: Project;
  readonly state: ListState;
  readonly selection: TicketSelection;
  readonly onSort: (column: SortColumn) => void;
  readonly onReset: () => void;
}) {
  const { t } = useI18n();
  const { api } = useBrand();
  const query = { ...listQuery(state), limit: PAGE };
  const [tickets, reload] = useLoad(() => listTickets(api, project.id, query), [api, project.id]);
  const [extra, setExtra] = useState<readonly TicketListItem[]>([]);
  const [more, setMore] = useState(true);
  // A second click while a page is on its way would ask for the same page twice (review of waves 2 and 3, F1).
  const [loadingMore, setLoadingMore] = useState(false);
  const loading = useRef(false);
  const [moreFailed, setMoreFailed] = useState(false);

  async function loadMore(offset: number) {
    if (loading.current) return;
    loading.current = true;
    setLoadingMore(true);
    setMoreFailed(false);
    const result = await listTickets(api, project.id, { ...query, offset });
    loading.current = false;
    setLoadingMore(false);
    if (result.kind !== 'ok') return setMoreFailed(true);
    setExtra((previous) => [...previous, ...result.data.value]);
    setMore(result.data.value.length === PAGE);
  }

  if (tickets.state === 'problem' && tickets.problem.status === 400 && (tickets.problem.violations ?? []).some((code) => code.endsWith('.not_readable'))) {
    return (
      <div role="alert" className="notice">
        <p>{t('tickets.filter.hidden')}</p>
        <button type="button" className="secondary" onClick={onReset}>{t('tickets.filter.reset')}</button>
      </div>
    );
  }
  return (
    <LoadedView loaded={tickets} retry={reload}>
      {(first) => {
        // A ticket that moved between two pages is shown once, whichever pages it came with.
        const seen = new Set<string>();
        const rows = [...first, ...extra].filter((ticket) => !seen.has(ticket.id) && seen.add(ticket.id));
        if (rows.length === 0) return <EmptyText text={t(narrowed(state) ? 'tickets.noMatch' : 'tickets.empty')} />;
        return (
          <>
            <TicketTable project={project} rows={rows} state={state} selection={selection} onSort={onSort} />
            {more && first.length === PAGE && (
              <button type="button" className="secondary" disabled={loadingMore} onClick={() => void loadMore(first.length + extra.length)}>{t('tickets.more')}</button>
            )}
            {moreFailed && <p role="alert" className="field-error">{t('tickets.moreFailed')}</p>}
          </>
        );
      }}
    </LoadedView>
  );
}

function TicketTable({ project, rows, state, selection, onSort }: {
  readonly project: Project;
  readonly rows: readonly TicketListItem[];
  readonly state: ListState;
  readonly selection: TicketSelection;
  readonly onSort: (column: SortColumn) => void;
}) {
  const { t, language } = useI18n();
  const name = useAccountName();
  const sort = { column: state.sort, descending: state.descending };
  const hidden = <span className="hidden-field">{t('field.hidden')}</span>;
  const head = (column: SortColumn, label: MessageKey) => <SortHeader column={column} sort={sort} onToggle={onSort}>{t(label)}</SortHeader>;

  // A click anywhere in a row opens the ticket; the key stays the link for the keyboard.
  function open(event: MouseEvent<HTMLTableRowElement>, ticket: TicketListItem) {
    if (event.target instanceof Element && event.target.closest('a, button, input, label, select') !== null) return;
    if ((globalThis.getSelection?.()?.toString() ?? '') !== '') return;
    navigateAsked({ name: 'ticket', projectId: project.id, number: ticket.number });
  }

  return (
    <div className="table-scroll">
      <table className="data-table ticket-list" data-testid="ticket-table">
        <thead>
          <tr>
            <th scope="col"><SelectPage selection={selection} items={rows} /></th>
            {head('number', 'tickets.key')}
            {head('title', 'field.title')}
            {head('priority', 'field.priority')}
            {head('status', 'field.status')}
            {head('assignee', 'field.assignee')}
            {head('type', 'field.type')}
            {head('due', 'tickets.due')}
            <th scope="col">{t('tickets.tags')}</th>
            <th scope="col">{t('tickets.updated')}</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((ticket) => (
            <tr key={ticket.id} className="clickable" onClick={(event) => open(event, ticket)}>
              <td><SelectTicket selection={selection} id={ticket.id} ticketKey={ticket.key} /></td>
              <td><a href={hrefFor({ name: 'ticket', projectId: project.id, number: ticket.number })}>{ticket.key}</a></td>
              <td>{'title' in ticket.fields ? ticket.fields.title : hidden}</td>
              <td>{ticket.priority === undefined ? hidden : <span className={`priority priority-${ticket.priority}`}>{t(`priority.${ticket.priority}`)}</span>}</td>
              <td>{'status' in ticket.fields ? statusName(project, ticket.fields.status) : hidden}</td>
              <td>{'assignee' in ticket.fields ? name(ticket.fields.assignee) || t('field.nobody') : hidden}</td>
              <td>{'type' in ticket.fields ? typeName(project, ticket.fields.type) : hidden}</td>
              <td>
                {ticket.overdue === true && <span className="overdue">{t('tickets.overdue')}</span>}
                {ticket.due !== undefined && <time dateTime={ticket.due}>{formatDateTime(ticket.due, language)}</time>}
              </td>
              <td>
                {ticket.tags === undefined ? hidden : ticket.tags.length > 0 && (
                  <ul className="chips">
                    {ticket.tags.map((tag) => <li key={tag.id} className={tag.archived ? 'archived' : undefined}><TagLabel tag={tag} /></li>)}
                  </ul>
                )}
              </td>
              <td><time dateTime={ticket.updatedAt}>{formatDateTime(ticket.updatedAt, language)}</time></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

// A new ticket in a dialog; leaving it with unsaved input asks first.
function CreateDialog({ project, onClose }: { readonly project: Project; readonly onClose: () => void }) {
  const { t } = useI18n();
  const [asking, setAsking] = useState(false);
  const dirty = useRef(false);
  const cancel = () => (dirty.current ? setAsking(true) : onClose());
  return (
    <>
      <Modal title={t('tickets.create')} onCancel={cancel} testId="ticket-create">
        <CreateTicket project={project} onDirty={(value) => { dirty.current = value; }} onCancel={cancel} />
      </Modal>
      {asking && (
        <ConfirmDialog title={t('tickets.discard.title')} confirmLabel={t('tickets.discard.confirm')} destructive onConfirm={onClose} onCancel={() => setAsking(false)}>
          <p>{t('tickets.discard.text')}</p>
        </ConfirmDialog>
      )}
    </>
  );
}

function CreateTicket({ project, onDirty, onCancel }: {
  readonly project: Project;
  readonly onDirty: (dirty: boolean) => void;
  readonly onCancel: () => void;
}) {
  const { t } = useI18n();
  const { api } = useBrand();
  const text = useProblemText();
  const name = useAccountName();
  const config = project.configuration;
  const [members] = useLoad(() => listMembers(api, project.id), [api, project.id]);
  const [type, setType] = useState(config.ticketTypes[0]?.key ?? '');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [assignee, setAssignee] = useState('');
  const [custom, setCustom] = useState<Readonly<Record<string, string>>>({});
  const [customErrors, setCustomErrors] = useState<Readonly<Record<string, string>>>({});
  const [error, setError] = useState<string | null>(null);
  const [titleError, setTitleError] = useState<string | null>(null);
  const titleInput = useRef<HTMLInputElement>(null);
  const [busy, setBusy] = useState(false);
  const required = (key: string) => config.fields.find((field) => field.key === key)?.required ?? false;
  const fields = customFieldsOf(config).filter((field) => field.active);
  const choosable = useChoosable();
  const persons = members.state === 'ok'
    ? members.value.filter((member: Member) => choosable(member.accountId)).map((member: Member) => ({ id: member.accountId, name: name(member.accountId) }))
    : [];
  const dirty = title !== '' || description !== '' || Object.values(custom).some((value) => value !== '');
  onDirty(dirty);
  useUnsavedGuard(dirty);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setTitleError(null);
    if (strip(title) === '') {
      // The refusal belongs to the field: marked invalid, named under it and focused (UI review B4).
      setError(null);
      setTitleError(t('tickets.error.title'));
      return titleInput.current?.focus();
    }
    const values: Record<string, string | number | boolean> = {};
    const errors: Record<string, string> = {};
    for (const field of fields) {
      const value = sendValue(field.type, custom[field.key] ?? '');
      if (value === undefined) errors[field.key] = t('custom.error.invalid');
      else if (value !== null) values[field.key] = value;
      else if (field.required) errors[field.key] = t('custom.error.required');
    }
    setCustomErrors(errors);
    if (Object.keys(errors).length > 0) return;
    setBusy(true);
    setError(null);
    const result = await createTicket(api, project.id, {
      type,
      title: strip(title),
      ...(strip(description) !== '' ? { description: strip(description) } : {}),
      ...(assignee !== '' ? { assignee } : {}),
      ...(Object.keys(values).length > 0 ? { customFields: values } : {}),
    });
    setBusy(false);
    if (result.kind === 'ok') {
      setTitle('');
      setDescription('');
      setCustom({});
      return navigate({ name: 'ticket', projectId: project.id, number: result.data.value.number });
    }
    const reasons = (result.problem.violations ?? []).map((code) => {
      const match = /^custom\.([a-z0-9_]+)\.([a-z_]+)$/.exec(code);
      const key = match === null ? undefined : CUSTOM_ERROR[match[2] ?? ''];
      const label = fields.find((field) => field.key === match?.[1])?.name;
      return key === undefined || label === undefined ? null : `${label}: ${t(key)}`;
    }).filter((reason): reason is string => reason !== null);
    const base = text(result.problem, { 'ticket.required_field_inaccessible': 'tickets.error.requiredField', 'request.invalid': 'tickets.error.invalid', 'auth.forbidden': 'tickets.error.forbidden' });
    setError(reasons.length > 0 ? `${base} ${reasons.join(' ')}` : base);
  }

  const people = members.state === 'ok' ? members.value.filter((member: Member) => choosable(member.accountId)) : [];
  return (
    <form onSubmit={(event) => void submit(event)} noValidate>
      <SelectField label={t('field.type')} value={type} onChange={setType} options={config.ticketTypes.map((item) => ({ value: item.key, label: item.name }))} />
      <TextField label={t('field.title')} value={title} onChange={(value) => { setTitle(value); setTitleError(null); }} error={titleError} inputRef={titleInput} required maxLength={200} />
      <TextField label={t('field.description')} value={description} onChange={setDescription} multiline required={required('description')} maxLength={20000} />
      <SelectField label={t('field.assignee')} value={assignee} onChange={setAssignee}
        options={[{ value: '', label: t('field.nobody') }, ...people.map((member: Member) => ({ value: member.accountId, label: name(member.accountId) }))]} />
      {fields.map((field) => (
        <CustomFieldInput key={field.key} field={field} value={custom[field.key] ?? ''} people={persons} error={customErrors[field.key] ?? null}
          onChange={(value) => setCustom((current) => ({ ...current, [field.key]: value }))} />
      ))}
      {error !== null && <p role="alert" className="field-error">{error}</p>}
      <p className="modal-actions">
        <button type="button" className="secondary" onClick={onCancel}>{t('dialog.cancel')}</button>
        <button type="submit" disabled={busy}>{t('tickets.createSubmit')}</button>
      </p>
    </form>
  );
}
