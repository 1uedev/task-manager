import { Fragment, useEffect, useRef, useState, type FormEvent, useId } from 'react';
import {
  assignPortalTag, createPortalRequest, listPortalActivity, portalTagSuggestions, portalTicketTags, removePortalTag, type PortalTag, type Result, listPortalAttachments, listPortalProjects, listPortalTickets, markPortalSeen, portalAttachmentUrl,
  PORTAL_PAGE, postInPortal, readPortalConversation, readPortalTicket, uploadPortalAttachment, type PortalEntry, type PortalFile, type PortalFilter,
  type PortalProject, type Ticket,
} from '../api/product.ts';
import { UploadIcon } from '../app/Icons.tsx';
import type { ProblemInfo } from '../api/problem.ts';
import { useBrand } from '../brand/BrandProvider.tsx';
import { useLoad, useUnsavedGuard } from '../app/hooks.ts';
import { EmptyText, LoadedView, NoticeView, PageHead, SelectField, TextField, useProblemText, type Notice } from '../app/ui.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { formatBytes, formatDateTime } from '../i18n/format.ts';
import { TagLabel } from './TagParts.tsx';
import { useI18n } from '../i18n/I18nProvider.tsx';
import { strip } from './visibleText.ts';

// The customer portal (TASK-075, TASK-076, DEC-105, DEC-106): the requests of the organization of a portal account with filters
// and the marker of new answers of the support, creating a request with one of the offered types, and per request the
// conversation with posts and the files visible to the customer. The status is shown by its name and never changed here.
// Tags (TASK-077, DEC-108): only tags visible to the organization; set, removed or created when the groups of the account allow it.

type View =
  | { readonly kind: 'list' }
  | { readonly kind: 'create' }
  | { readonly kind: 'ticket'; readonly project: PortalProject; readonly number: number; readonly notice?: string | undefined };

const PROBLEMS: Readonly<Record<string, MessageKey>> = {
  'request.invalid': 'portal.error.invalid',
  'auth.forbidden': 'portal.error.forbidden',
  'ticket.not_found': 'portal.error.notFound',
  'project.not_found': 'portal.error.notFound',
  'attachment.too_large': 'attachments.error.tooLarge',
  'attachment.storage_full': 'attachments.error.full',
  'attachment.type_blocked': 'attachments.error.blocked',
  'attachment.empty': 'attachments.error.empty',
  'tag.not_found': 'portal.tags.error.notFound',
  'tag.archived': 'portal.tags.error.archived',
  'tag.limit_reached': 'portal.tags.error.limit',
};

export function PortalPage() {
  const { t } = useI18n();
  const { api } = useBrand();
  const [projects, reload] = useLoad(() => listPortalProjects(api), [api]);
  const [view, setView] = useState<View>({ kind: 'list' });

  if (view.kind === 'ticket') {
    return <PortalTicket project={view.project} number={view.number} notice={view.notice} onBack={() => setView({ kind: 'list' })} />;
  }
  return (
    <LoadedView loaded={projects} retry={reload}>
      {(list) => view.kind === 'create'
        ? <PortalCreate projects={list} onCancel={() => setView({ kind: 'list' })} onCreated={(project, number, notice) => setView({ kind: 'ticket', project, number, notice })} />
        : (
          <>
            <PageHead title={t('portal.title')} intro={t('portal.intro')}>
              {list.some((project) => project.ticketTypes.length > 0) && (
                <button type="button" onClick={() => setView({ kind: 'create' })}>{t('portal.create')}</button>
              )}
            </PageHead>
            {list.length === 0
              ? <EmptyText text={t('portal.noProjects')} />
              : <PortalOverview projects={list} onOpen={(project, number) => setView({ kind: 'ticket', project, number })} />}
          </>
        )}
    </LoadedView>
  );
}

// ---------------------------------------------------------------- the start page

function PortalOverview({ projects, onOpen }: {
  readonly projects: readonly PortalProject[];
  readonly onOpen: (project: PortalProject, number: number) => void;
}) {
  const { t } = useI18n();
  const [projectId, setProjectId] = useState('');
  const [status, setStatus] = useState('');
  const [state, setState] = useState<'' | 'open' | 'done'>('');
  const [text, setText] = useState('');
  const [query, setQuery] = useState('');
  const [tag, setTag] = useState('');
  const shown = projectId === '' ? projects : projects.filter((project) => project.id === projectId);
  // The tag filter offers the tags of one project, the one chosen or the only one (TASK-077).
  const single = shown.length === 1 ? shown[0] : undefined;
  const statuses = new Map<string, string>();
  shown.forEach((project) => project.statuses.forEach((item) => statuses.set(item.key, item.name)));
  const filter: PortalFilter = {
    status: status === '' ? null : status, state: state === '' ? null : state, q: query === '' ? null : query,
    tag: single !== undefined && tag !== '' ? tag : null,
  };

  function search(event: FormEvent) {
    event.preventDefault();
    setQuery(strip(text));
  }

  return (
    <>
      <form className="filters search-form" role="search" aria-label={t('portal.filters')} onSubmit={search} data-testid="portal-filters">
        {projects.length > 1 && (
          <SelectField label={t('portal.filter.project')} value={projectId} onChange={(value) => { setProjectId(value); setStatus(''); setTag(''); }}
            options={[{ value: '', label: t('portal.filter.allProjects') }, ...projects.map((project) => ({ value: project.id, label: `${project.key} ${project.name}` }))]} />
        )}
        <SelectField label={t('portal.filter.status')} value={status} onChange={setStatus}
          options={[{ value: '', label: t('portal.filter.allStatuses') }, ...[...statuses].map(([key, name]) => ({ value: key, label: name }))]} />
        <SelectField label={t('portal.filter.state')} value={state} onChange={(value) => setState(value as '' | 'open' | 'done')}
          options={[{ value: '', label: t('portal.filter.allStates') }, { value: 'open', label: t('portal.filter.open') }, { value: 'done', label: t('portal.filter.done') }]} />
        {single !== undefined && <TagFilter project={single} value={tag} onChange={setTag} />}
        <TextField label={t('portal.filter.text')} value={text} onChange={setText} maxLength={200} />
        <p className="actions"><button type="submit">{t('portal.filter.search')}</button></p>
      </form>
      {shown.map((project) => (
        <PortalProjectTickets key={project.id} project={project} filter={filter} onOpen={(number) => onOpen(project, number)} />
      ))}
    </>
  );
}

// The tag filter searches the visible tags through the suggestions, so every tag is reachable and not only the first page
// (TASK-079, F5). The chosen tag stays in the choice while other suggestions are shown.
function TagFilter({ project, value, onChange }: { readonly project: PortalProject; readonly value: string; readonly onChange: (value: string) => void }) {
  const { t } = useI18n();
  const { api } = useBrand();
  const [search, setSearch] = useState('');
  const [chosen, setChosen] = useState<{ readonly id: string; readonly name: string } | null>(null);
  const [tags] = useLoad(() => portalTagSuggestions(api, project.id, strip(search)), [api, project.id, search]);
  const items: readonly { readonly id: string; readonly name: string }[] = tags.state === 'ok' ? tags.value.items : [];
  const kept = chosen !== null && chosen.id === value && !items.some((item) => item.id === value) ? [chosen] : [];
  const options = [...kept, ...items];
  if (items.length === 0 && value === '' && search === '') return null;
  return (
    <>
      <TextField label={t('portal.filter.tagSearch')} value={search} onChange={setSearch} maxLength={50} />
      <SelectField label={t('portal.filter.tag')} value={value}
        onChange={(next) => {
          const found = options.find((item) => item.id === next);
          setChosen(found === undefined ? null : { id: found.id, name: found.name });
          onChange(next);
        }}
        options={[{ value: '', label: t('portal.filter.allTags') }, ...options.map((item) => ({ value: item.id, label: item.name }))]} />
    </>
  );
}

function PortalProjectTickets({ project, filter, onOpen }: {
  readonly project: PortalProject;
  readonly filter: PortalFilter;
  readonly onOpen: (number: number) => void;
}) {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const [tickets, reloadTickets] = useLoad(() => listPortalTickets(api, project.id, filter), [api, project.id, filter.status, filter.state, filter.q, filter.tag]);
  // Further pages below the first (TASK-078, F6); a new filter or a reload starts again with the first page only.
  const [further, setFurther] = useState<{ readonly list: readonly Ticket[]; readonly full: boolean } | null>(null);
  const [loadingMore, setLoadingMore] = useState(false);
  const [moreFailed, setMoreFailed] = useState(false);
  // Every new query starts a generation; a further page that arrives for an older one is dropped (TASK-079, F3). The
  // generation changes as soon as the filter changes or the list is loaded again, not only when the new first page arrives,
  // so a late further page of the former filter is dropped also while the new first page is still loading (TASK-080, F3).
  const generation = useRef(0);
  const query = JSON.stringify([project.id, filter.status, filter.state, filter.q, filter.tag]);
  const queried = useRef(query);
  if (queried.current !== query) {
    queried.current = query;
    generation.current += 1;
  }
  const restart = () => {
    generation.current += 1;
    setFurther(null);
    setLoadingMore(false);
    setMoreFailed(false);
  };
  useEffect(restart, [query, tickets]);
  const reload = () => {
    restart();
    reloadTickets();
  };
  const [activity] = useLoad(() => listPortalActivity(api, project.id), [api, project.id]);
  const rows = new Map((activity.state === 'ok' ? activity.value : []).map((row) => [row.number, row]));
  const statusName = (key: string | null | undefined) => project.statuses.find((item) => item.key === key)?.name ?? key ?? '';
  const headingId = `portal-project-${project.id}`;
  return (
    <section aria-labelledby={headingId} className="panel" data-testid="portal-project">
      <h2 id={headingId}>{`${project.key} ${project.name}`}</h2>
      <LoadedView loaded={tickets} retry={reload}>
        {(first) => {
          const list = [...first, ...(further?.list ?? [])];
          const hasMore = further === null ? first.length >= PORTAL_PAGE : further.full;
          async function loadMore() {
            const last = list[list.length - 1];
            if (last === undefined) return;
            const started = generation.current;
            setLoadingMore(true);
            setMoreFailed(false);
            const result = await listPortalTickets(api, project.id, filter, last.number);
            if (started !== generation.current) return;
            setLoadingMore(false);
            if (result.kind !== 'ok') return setMoreFailed(true);
            const page = result.data.value;
            setFurther((current) => ({ list: [...(current?.list ?? []), ...page], full: page.length >= PORTAL_PAGE }));
          }
          return list.length === 0
          ? <EmptyText text={t('portal.noTickets')} />
          : (
            <div className="table-scroll">
              <table data-testid="portal-tickets">
                <thead>
                  <tr>
                    <th scope="col">{t('portal.number')}</th>
                    <th scope="col">{t('portal.ticketTitle')}</th>
                    <th scope="col">{t('portal.status')}</th>
                    <th scope="col">{t('portal.updated')}</th>
                  </tr>
                </thead>
                <tbody>
                  {list.map((ticket) => {
                    const row = rows.get(ticket.number);
                    const last = row?.lastActivityAt && row.lastActivityAt > ticket.updatedAt ? row.lastActivityAt : ticket.updatedAt;
                    return (
                      <tr key={ticket.id} data-unread={row?.unread || undefined}>
                        <td>{ticket.key}</td>
                        <td>
                          <button type="button" className="link-button" onClick={() => onOpen(ticket.number)}>{ticket.fields.title ?? ''}</button>
                          {row?.unread && <span className="badge" data-testid="portal-unread">{` ${t('portal.unread')}`}</span>}
                        </td>
                        <td>{statusName(ticket.fields.status)}</td>
                        <td>{formatDateTime(last, language)}</td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
              {hasMore && (
                <p className="actions">
                  <button type="button" disabled={loadingMore} onClick={() => void loadMore()} data-testid="portal-more">{t('portal.more')}</button>
                </p>
              )}
              {moreFailed && <p role="alert" className="field-error">{t('portal.moreFailed')}</p>}
            </div>
          );
        }}
      </LoadedView>
    </section>
  );
}

// ---------------------------------------------------------------- a new request

function PortalCreate({ projects, onCancel, onCreated }: {
  readonly projects: readonly PortalProject[];
  readonly onCancel: () => void;
  readonly onCreated: (project: PortalProject, number: number, notice?: string) => void;
}) {
  const { t } = useI18n();
  const { api } = useBrand();
  const text = useProblemText();
  const offering = projects.filter((project) => project.ticketTypes.length > 0);
  const [projectId, setProjectId] = useState(offering[0]?.id ?? '');
  const project = offering.find((item) => item.id === projectId);
  const [type, setType] = useState(project?.ticketTypes[0]?.key ?? '');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [files, setFiles] = useState<File[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  useUnsavedGuard(title !== '' || description !== '' || files.length > 0);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    if (project === undefined) return;
    if (strip(title) === '') return setError(t('portal.error.title'));
    setBusy(true);
    const created = await createPortalRequest(api, project.id, { type, title: strip(title), description: strip(description) === '' ? null : description });
    if (created.kind !== 'ok') {
      setBusy(false);
      return setError(text(created.problem, PROBLEMS));
    }
    const number = created.data.value.number;
    const failed = await uploadAll(files, { upload: (file) => uploadPortalAttachment(api, project.id, number, file) });
    setBusy(false);
    setTitle('');
    setDescription('');
    setFiles([]);
    // The request exists; a refused file is named on the page of the request.
    onCreated(project, number, failed === null ? undefined : t('portal.uploadFailed', { name: failed.name, reason: text(failed.problem, PROBLEMS) }));
  }

  return (
    <>
      <PageHead title={t('portal.create')} intro={t('portal.createIntro')} />
      <form className="panel" onSubmit={(event) => void submit(event)} noValidate data-testid="portal-create">
        {offering.length > 1 && (
          <SelectField label={t('portal.filter.project')} value={projectId} onChange={(value) => {
            setProjectId(value);
            setType(offering.find((item) => item.id === value)?.ticketTypes[0]?.key ?? '');
          }} options={offering.map((item) => ({ value: item.id, label: `${item.key} ${item.name}` }))} />
        )}
        <SelectField label={t('portal.field.type')} value={type} onChange={setType}
          options={(project?.ticketTypes ?? []).map((item) => ({ value: item.key, label: item.name }))} />
        <TextField label={t('portal.ticketTitle')} value={title} onChange={setTitle} required maxLength={200} />
        <TextField label={t('portal.field.description')} value={description} onChange={setDescription} multiline maxLength={20000} />
        <FilePicker files={files} onChange={setFiles} disabled={busy} />
        {error !== null && <p role="alert" className="error">{error}</p>}
        <p className="actions">
          <button type="submit" disabled={busy || project === undefined}>{t('portal.createSubmit')}</button>
          <button type="button" className="secondary" disabled={busy} onClick={onCancel}>{t('portal.cancel')}</button>
        </p>
      </form>
    </>
  );
}

interface Refused {
  readonly name: string;
  readonly problem: ProblemInfo;
}

interface Uploads {
  upload(file: File): ReturnType<typeof uploadPortalAttachment>;
  arrived?(file: PortalFile): void;
}

/** Uploads one file after the other; returns the first refused file with the reason, or null when all arrived. */
async function uploadAll(files: readonly File[], uploads: Uploads): Promise<Refused | null> {
  for (const file of files) {
    const result = await uploads.upload(file);
    if (result.kind !== 'ok') return { name: file.name, problem: result.problem };
    uploads.arrived?.(result.data.value);
  }
  return null;
}

// While a message is being sent the list is locked: files added meanwhile would be neither sent nor reported (H7).
function FilePicker({ files, onChange, disabled = false }: { readonly files: readonly File[]; readonly onChange: (files: File[]) => void; readonly disabled?: boolean }) {
  const { t, language } = useI18n();
  const input = useRef<HTMLInputElement>(null);
  const label = useId();
  const [dropping, setDropping] = useState(false);
  return (
    <div className="field" role="group" aria-labelledby={label}>
      <span className="field-label" id={label}>{t('portal.files')}</span>
      {/* A visible place for files (TASK-184): dropped or chosen; both only add to the list, nothing is sent before the message. */}
      <div className="dropzone compact" data-testid="portal-dropzone" data-active={dropping || undefined}
        onDragOver={(event) => {
          event.preventDefault();
          if (!disabled) setDropping(true);
        }}
        onDragLeave={() => setDropping(false)}
        onDrop={(event) => {
          event.preventDefault();
          setDropping(false);
          if (!disabled) onChange([...files, ...event.dataTransfer.files]);
        }}>
        <span aria-hidden="true"><UploadIcon /></span>
        <p>{t('portal.drop')}</p>
        <button type="button" className="secondary" disabled={disabled} onClick={() => input.current?.click()}>{t('portal.choose')}</button>
        <input ref={input} type="file" multiple disabled={disabled} className="visually-hidden" tabIndex={-1} aria-hidden="true" data-testid="portal-files"
          onChange={(event) => {
            onChange([...files, ...(event.target.files ?? [])]);
            event.target.value = '';
          }} />
      </div>
      {files.length > 0 && (
        <ul className="plain-list">
          {files.map((file, index) => (
            <li key={`${file.name}-${index}`}>
              {`${file.name} (${formatBytes(file.size, language)}) `}
              <button type="button" className="link-button" disabled={disabled} onClick={() => onChange(files.filter((_, i) => i !== index))}>
                {t('portal.removeFile', { name: file.name })}
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

// ---------------------------------------------------------------- one request

const SHOWN = ['type', 'status', 'priority'] as const;

function PortalTicket({ project, number, notice, onBack }: {
  readonly project: PortalProject;
  readonly number: number;
  readonly notice?: string | undefined;
  readonly onBack: () => void;
}) {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const [round, setRound] = useState(0);
  const [ticket, reload] = useLoad(() => readPortalTicket(api, project.id, number), [api, project.id, number]);
  const [conversation, reloadConversation] = useLoad(() => readPortalConversation(api, project.id, number), [api, project.id, number, round]);
  const [files, reloadFiles] = useLoad(() => listPortalAttachments(api, project.id, number), [api, project.id, number, round]);
  // The highest position acknowledged so far; null while nothing was acknowledged.
  const seen = useRef<number | null>(null);

  // Showing the conversation clears the marker of new answers up to the highest position of an answer of the support it shows,
  // never further (TASK-080, F2): an answer that was not shown stays new, whatever its time. A failed acknowledgement is tried
  // again with the next conversation that is shown.
  useEffect(() => {
    if (conversation.state !== 'ok') return;
    const highest = conversation.value.reduce((top, entry) => Math.max(top, entry.position ?? 0), 0);
    if (seen.current !== null && highest <= seen.current) return;
    const previous = seen.current;
    seen.current = highest;
    void markPortalSeen(api, project.id, number, highest).then((result) => {
      if (result.kind !== 'ok' && seen.current === highest) seen.current = previous;
    });
  }, [conversation, api, project.id, number]);

  const name = (field: string, value: string | null | undefined) => {
    if (value === null || value === undefined) return '';
    if (field === 'status') return project.statuses.find((item) => item.key === value)?.name ?? value;
    if (field === 'type') return project.ticketTypes.find((item) => item.key === value)?.name ?? value;
    return value;
  };

  return (
    <>
      <p><button type="button" className="link-button" onClick={onBack}>{t('portal.back')}</button></p>
      <NoticeView notice={notice === undefined ? null : { kind: 'info', text: notice }} />
      <LoadedView loaded={ticket} retry={reload}>
        {(value: Ticket) => {
          const fields = value.fields as Readonly<Record<string, string | null | undefined>>;
          return (
            <article data-testid="portal-ticket">
              <PageHead title={`${value.key} ${value.fields.title ?? ''}`} />
              <StageBand category={project.statuses.find((item) => item.key === fields.status)?.category} />
              <dl className="facts">
                {SHOWN.filter((field) => fields[field] !== undefined).map((field) => (
                  <Fragment key={field}><dt>{t(`portal.field.${field}`)}</dt><dd data-field={field}>{name(field, fields[field])}</dd></Fragment>
                ))}
                <dt>{t('portal.updated')}</dt><dd>{formatDateTime(value.updatedAt, language)}</dd>
              </dl>
              {value.fields.description !== undefined && value.fields.description !== null && (
                <section aria-label={t('portal.field.description')}><p className="prewrap">{value.fields.description}</p></section>
              )}
              <PortalTags project={project} number={number} />
            </article>
          );
        }}
      </LoadedView>
      {files.state === 'ok' && files.value.length > 0 && (
        <section aria-labelledby="portal-files-heading" className="panel">
          <h2 id="portal-files-heading">{t('portal.attachments')}</h2>
          <FileLinks project={project} number={number} files={files.value} testId="portal-attachments" />
        </section>
      )}
      <section aria-labelledby="portal-conversation" className="panel">
        <h2 id="portal-conversation">{t('portal.conversation')}</h2>
        <LoadedView loaded={conversation} retry={reloadConversation}>
          {(entries) => entries.length === 0
            ? <EmptyText text={t('portal.noEntries')} />
            : (
              <ol className="plain-list conversation" data-testid="portal-conversation">
                {entries.map((entry) => <ConversationItem key={`${entry.kind}-${entry.id}`} entry={entry} project={project} number={number} />)}
              </ol>
            )}
        </LoadedView>
        <PortalPostForm project={project} number={number} onPosted={() => {
          setRound((value) => value + 1);
          reloadFiles();
        }} />
      </section>
    </>
  );
}

// ---------------------------------------------------------------- where a request stands (TASK-184)

const STAGES = ['open', 'in_progress', 'done'] as const;

// The visible status sorted into three steps by its category. Without the right to read the status, or with a status the
// project no longer offers, there is no band.
function StageBand({ category }: { readonly category: string | undefined }) {
  const { t } = useI18n();
  const reached = STAGES.findIndex((stage) => stage === category);
  if (reached < 0) return null;
  return (
    <ol className="stage-band" aria-label={t('portal.stage')} data-testid="portal-stage">
      {STAGES.map((stage, index) => (
        <li key={stage} data-stage={stage} data-passed={index < reached || undefined} aria-current={index === reached ? 'step' : undefined}>
          {t(`portal.stage.${stage}`)}
        </li>
      ))}
    </ol>
  );
}

// ---------------------------------------------------------------- the tags of a request (TASK-077)

function PortalTags({ project, number }: { readonly project: PortalProject; readonly number: number }) {
  const { t } = useI18n();
  const { api } = useBrand();
  const text = useProblemText();
  const [tags, reload] = useLoad(() => portalTicketTags(api, project.id, number), [api, project.id, number]);
  const [name, setName] = useState('');
  const [suggestions, setSuggestions] = useState<readonly PortalTag[]>([]);
  const [create, setCreate] = useState(false);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState<Notice | null>(null);

  // Suggestions while typing; only tags visible to the organization come back.
  useEffect(() => {
    if (tags.state !== 'ok' || !tags.value.writable) return;
    let current = true;
    void portalTagSuggestions(api, project.id, name).then((result) => {
      if (!current || result.kind !== 'ok') return;
      setSuggestions(result.data.value.items);
      setCreate(result.data.value.create);
    });
    return () => { current = false; };
  }, [api, project.id, name, tags.state, tags.state === 'ok' && tags.value.writable]);

  if (tags.state !== 'ok') return null;
  const { items, writable } = tags.value;
  if (items.length === 0 && !writable) return null;
  const assigned = new Set(items.map((item) => item.id));
  const offered = suggestions.filter((item) => !assigned.has(item.id) && !item.archived);
  const exact = strip(name) !== '' && suggestions.some((item) => item.name.toLocaleLowerCase() === strip(name).toLocaleLowerCase());

  async function change(pending: Promise<Result<unknown>>, done: string) {
    setBusy(true);
    setNotice(null);
    const result = await pending;
    setBusy(false);
    if (result.kind !== 'ok') return setNotice({ kind: 'info', text: text(result.problem, PROBLEMS) });
    setName('');
    setNotice({ kind: 'success', text: done });
    reload();
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    const typed = strip(name);
    if (typed === '') return;
    const known = suggestions.find((item) => item.name.toLocaleLowerCase() === typed.toLocaleLowerCase());
    void change(assignPortalTag(api, project.id, number, known === undefined ? { name: typed } : { tagId: known.id }),
      t('portal.tags.added', { name: known?.name ?? typed }));
  }

  return (
    <section aria-labelledby="portal-tags-heading" data-testid="portal-tags">
      <h2 id="portal-tags-heading">{t('portal.tags')}</h2>
      {items.length === 0
        ? <EmptyText text={t('portal.tags.none')} />
        : (
          <ul className="plain-list" data-testid="portal-tag-list">
            {items.map((item) => (
              <li key={item.id}>
                <TagLabel tag={item} />
                {writable && (
                  <button type="button" className="link-button" disabled={busy} aria-label={t('portal.tags.remove', { name: item.name })}
                    onClick={() => void change(removePortalTag(api, project.id, number, item.id), t('portal.tags.removed', { name: item.name }))}>
                    {t('portal.tags.removeShort')}
                  </button>
                )}
              </li>
            ))}
          </ul>
        )}
      {writable && (
        <form className="inline-form" onSubmit={submit} noValidate data-testid="portal-tag-form">
          <TextField label={t('portal.tags.add')} value={name} onChange={setName} maxLength={50} />
          {offered.length > 0 && (
            <ul className="plain-list tag-suggestions" aria-label={t('portal.tags.suggestions')}>
              {offered.map((item) => (
                <li key={item.id}>
                  <button type="button" className="secondary" disabled={busy}
                    onClick={() => void change(assignPortalTag(api, project.id, number, { tagId: item.id }), t('portal.tags.added', { name: item.name }))}>
                    {item.name}
                  </button>
                </li>
              ))}
            </ul>
          )}
          <p className="actions">
            <button type="submit" disabled={busy || strip(name) === '' || (!exact && !create)}>
              {exact || !create ? t('portal.tags.assign') : t('portal.tags.create', { name: strip(name) })}
            </button>
          </p>
          {!create && <p className="hint">{t('portal.tags.noCreate')}</p>}
        </form>
      )}
      <NoticeView notice={notice} />
    </section>
  );
}

function ConversationItem({ entry, project, number }: { readonly entry: PortalEntry; readonly project: PortalProject; readonly number: number }) {
  const { t, language } = useI18n();
  const who: MessageKey = entry.author === 'support'
    ? (entry.kind === 'reply' ? 'portal.entry.supportMail' : 'portal.entry.support')
    : entry.kind === 'mail' ? 'portal.entry.customerMail' : entry.own ? 'portal.entry.own' : 'portal.entry.colleague';
  return (
    <li className={`conversation-entry entry-${entry.author}${entry.own ? ' entry-own' : ''}`} data-kind={entry.kind} data-author={entry.author}>
      <p className="bubble-head"><strong>{t(who)}</strong> <time dateTime={entry.at}>{formatDateTime(entry.at, language)}</time></p>
      {entry.subject && <p><strong>{entry.subject}</strong></p>}
      {entry.body && <p className="prewrap">{entry.body}</p>}
      {entry.attachments.length > 0 && <FileLinks project={project} number={number} files={entry.attachments} />}
    </li>
  );
}

function FileLinks({ project, number, files, testId }: {
  readonly project: PortalProject;
  readonly number: number;
  readonly files: readonly PortalFile[];
  readonly testId?: string;
}) {
  const { t, language } = useI18n();
  return (
    <ul className="attachments" data-testid={testId}>
      {files.map((file) => (
        <li key={file.id}>
          <a href={portalAttachmentUrl(project.id, number, file.id)} download={file.name} aria-label={t('attachments.download', { name: file.name })}>{file.name}</a>
          <span className="hint">{` ${formatBytes(file.size, language)}`}</span>
        </li>
      ))}
    </ul>
  );
}

function PortalPostForm({ project, number, onPosted }: { readonly project: PortalProject; readonly number: number; readonly onPosted: () => void }) {
  const { t } = useI18n();
  const { api } = useBrand();
  const text = useProblemText();
  const [body, setBody] = useState('');
  const [files, setFiles] = useState<File[]>([]);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState<Notice | null>(null);
  useUnsavedGuard(strip(body) !== '' || files.length > 0);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setNotice(null);
    if (strip(body) === '') return setNotice({ kind: 'info', text: t('portal.error.body') });
    setBusy(true);
    const ids: string[] = [];
    const failed = await uploadAll(files, {
      upload: (file) => uploadPortalAttachment(api, project.id, number, file),
      arrived: (file) => { ids.push(file.id); },
    });
    if (failed !== null) {
      setBusy(false);
      // Files that arrived stay at the request and are listed there; the post waits until the person decides.
      setFiles(files.slice(ids.length));
      onPosted();
      return setNotice({ kind: 'info', text: t('portal.uploadFailed', { name: failed.name, reason: text(failed.problem, PROBLEMS) }) });
    }
    const result = await postInPortal(api, project.id, number, body, ids);
    setBusy(false);
    if (result.kind !== 'ok') return setNotice({ kind: 'info', text: text(result.problem, PROBLEMS) });
    setBody('');
    setFiles([]);
    setNotice({ kind: 'success', text: t('portal.posted') });
    onPosted();
  }

  return (
    <form className="inline-form stacked" onSubmit={(event) => void submit(event)} noValidate data-testid="portal-post">
      <h3>{t('portal.answer')}</h3>
      <TextField label={t('portal.message')} value={body} onChange={setBody} required multiline maxLength={100000} />
      <FilePicker files={files} onChange={setFiles} disabled={busy} />
      <p className="actions"><button type="submit" disabled={busy}>{t('portal.send')}</button></p>
      <NoticeView notice={notice} />
    </form>
  );
}
