import { useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import {
  discardDraft, publishDraft, readDraft, readUsage, saveDraft, type Configuration, type ConfigurationUsage, type Project,
} from '../api/product.ts';
import {
  CUSTOM_PREFIX, FIELD_KINDS, customFieldsOf, keyFromName, requirementFieldsOf, mappingRows, optionsOf, workflowOf, workflowsOf, type CustomField, type CustomOption,
  type FieldKind, type Transition, type Workflow,
} from '../app/configuration.ts';
import { useBarHeight, useLoad, useUnsavedGuard } from '../app/hooks.ts';
import { Tabs } from '../app/tabs.tsx';
import { EmptyText, NoticeView, SelectField, TextField, useProblemText, type Notice } from '../app/ui.tsx';
import { useBrand } from '../brand/BrandProvider.tsx';
import { de } from '../i18n/de.ts';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { LoadingView, ProblemView } from '../states/StateViews.tsx';
import { strip } from './visibleText.ts';

// The editor of a project configuration (TASK-044): ticket types, statuses, the workflows with their required fields, and
// the custom fields. Changes go to a draft that is saved on the server and published as the next version; the server
// checks everything again and the editor only shows its reasons.

type Names = Readonly<Record<string, string>>;
type Mapping = Readonly<Record<string, string>>;
const CATEGORIES = ['open', 'in_progress', 'done'] as const;
// The kind of a status for the service deadlines (TASK-068); a status without one counts as open.
const SLA_KINDS = ['open', 'waiting', 'resolved', 'cancelled'] as const;
const STANDARD_REQUIRABLE = ['description', 'assignee'] as const;

const etagNumber = (etag: string | null): number | null => {
  const value = Number((etag ?? '').replace(/"/g, ''));
  return Number.isInteger(value) && value > 0 ? value : null;
};

/** The configuration with the optional members filled in, so the editor never has to ask whether they exist. */
function whole(config: Configuration): Configuration & { workflows: Workflow[]; customFields: CustomField[]; requirementFields: CustomField[] } {
  return {
    ...config,
    transitions: config.transitions.map((transition) => ({ ...transition, requiredFields: transition.requiredFields ?? [] })),
    workflows: workflowsOf(config).map((workflow) => ({
      ...workflow, transitions: workflow.transitions.map((transition) => ({ ...transition, requiredFields: transition.requiredFields ?? [] })),
    })),
    customFields: customFieldsOf(config).map((field) => ({ ...field, options: [...optionsOf(field)] })),
    requirementFields: requirementFieldsOf(config).map((field) => ({ ...field, options: [...optionsOf(field)] })),
  };
}

type Whole = ReturnType<typeof whole>;

// The settings of a project in tabs (TASK-189). "Allgemein" is handed in by the page; the others show parts of the same
// draft, so switching keeps every input. Publishing, saving and discarding stand in a bar that stays in view.
const TABS = ['general', 'types', 'flow', 'fields', 'requirements'] as const;
type TabId = (typeof TABS)[number];
const TAB_LABEL: Record<TabId, MessageKey> = {
  general: 'config.tab.general', types: 'config.tab.types', flow: 'config.tab.flow', fields: 'config.tab.fields',
  requirements: 'config.tab.requirements',
};

/** The tab that holds what a refusal reason is about, so that a reason about a hidden tab is marked there. */
function tabOfReason(code: string): TabId | null {
  const head = code.split(':')[0]!;
  if (head.startsWith('type.') || head.startsWith('ticketTypes.')) return 'types';
  if (head.startsWith('requirementFields.')) return 'requirements';
  if (head.startsWith('customFields.') || head.startsWith('custom.')) return 'fields';
  if (/^(status|statuses|initialStatus|transitions|workflows)(\.|$)/.test(head)) return 'flow';
  return null;
}

export function ProjectConfigurationEditor({ project, etag, onPublished, general }: {
  readonly project: Project;
  readonly etag: string;
  readonly onPublished: (project: Project, etag: string | null) => void;
  readonly general: ReactNode;
}) {
  const { t } = useI18n();
  const { api } = useBrand();
  const [draft, reload] = useLoad(() => readDraft(api, project.id), [api, project.id, project.configurationVersion]);
  // The editor starts afresh with every published version, so the note about the publication lives here.
  // It is shown in the bar, where the publication was asked for.
  const [published, setPublished] = useState<number | null>(null);
  const [tab, setTab] = useState<TabId>('general');
  // Set from an action of the bar until the next edit: the editor may be rebuilt by it and then places the focus again.
  const refocus = useRef(false);
  if (draft.state === 'loading' || (draft.state === 'problem' && draft.problem.status !== 404)) {
    const waiting = draft.state === 'loading' ? <LoadingView /> : <ProblemView problem={draft.problem} onAction={reload} actionLabel="states.retry" />;
    return (
      <section aria-labelledby="settings-config" data-testid="configuration-editor">
        <h2 id="settings-config" className="visually-hidden">{t('project.tab.settings')}</h2>
        <Tabs label={t('config.tabs')} selected={tab} onSelect={(id) => setTab(id as TabId)} tabs={TABS.map((id) => ({
          id, label: t(TAB_LABEL[id]), content: id === 'general' ? general : id === tab ? waiting : null,
        }))} />
      </section>
    );
  }
  const start = draft.state === 'ok'
    ? { configuration: draft.value.configuration, revision: draft.etag, base: draft.value.baseVersion }
    : { configuration: project.configuration, revision: null, base: project.configurationVersion };
  // A draft that started from an older published version cannot be saved or published; it is shown so it can be discarded.
  return (
    <Editor key={`${project.configurationVersion}-${start.revision ?? 'published'}`} project={project} etag={etag} start={start}
      onPublished={(next, nextEtag) => {
        setPublished(next.configurationVersion);
        onPublished(next, nextEtag);
      }}
      onEdited={() => setPublished(null)} reload={reload} general={general} tab={tab} onTab={setTab} published={published} refocus={refocus} />
  );
}

function Editor({ project, etag, start, onPublished, onEdited, reload, general, tab, onTab, published: version, refocus }: {
  readonly project: Project;
  readonly etag: string;
  readonly start: { readonly configuration: Configuration; readonly revision: string | null; readonly base: number };
  readonly onPublished: (project: Project, etag: string | null) => void;
  readonly onEdited: () => void;
  readonly reload: () => void;
  readonly general: ReactNode;
  readonly tab: TabId;
  readonly onTab: (tab: TabId) => void;
  /** The version just published, until the next edit. */
  readonly published: number | null;
  readonly refocus: { current: boolean };
}) {
  const { t } = useI18n();
  const { api } = useBrand();
  const text = useProblemText();
  const [config, setConfig] = useState<Whole>(() => whole(start.configuration));
  const [saved, setSaved] = useState(() => JSON.stringify(whole(start.configuration)));
  const [revision, setRevision] = useState(start.revision);
  const [notice, setNotice] = useState<Notice | null>(null);
  const [reasons, setReasons] = useState<readonly string[]>([]);
  const [busy, setBusy] = useState(false);
  const [mapping, setMapping] = useState<readonly string[] | null>(null);
  const dirty = JSON.stringify(config) !== saved;
  useUnsavedGuard(dirty);
  // Reasons and the assignment stand above the tabs; a refusal from the bar below brings them into view.
  const messages = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (reasons.length > 0 || mapping !== null) messages.current?.scrollIntoView({ block: 'nearest' });
  }, [reasons, mapping]);
  const setBar = useBarHeight('--config-bar-height');
  // The buttons of the bar are disabled during and often after their action, which drops the focus to the page body. It goes
  // to what the action says in the bar, else to the selected tab (review of wave 4, H3).
  const section = useRef<HTMLElement>(null);
  useEffect(() => {
    if (!refocus.current || busy || (document.activeElement !== null && document.activeElement !== document.body)) return;
    const message = section.current?.querySelector<HTMLElement>('.config-bar > :not(.actions)');
    if (message) message.tabIndex = -1;
    (message ?? section.current?.querySelector<HTMLElement>('[role=tab][aria-selected=true]'))?.focus({ preventScroll: true });
  }, [busy]);

  const published = useMemo(() => whole(project.configuration), [project.configuration]);
  const typeNames = useMemo<Names>(() => Object.fromEntries(config.ticketTypes.map((item) => [item.key, item.name])), [config.ticketTypes]);
  const statusNames = useMemo<Names>(() => Object.fromEntries(config.statuses.map((item) => [item.key, item.name])), [config.statuses]);
  const fieldNames = useMemo<Names>(() => ({
    description: t('field.description'), assignee: t('field.assignee'),
    ...Object.fromEntries(config.customFields.map((field) => [`${CUSTOM_PREFIX}${field.key}`, field.name])),
  }), [config.customFields, t]);
  const update = (change: (current: Whole) => Whole) => {
    refocus.current = false;
    onEdited();
    setConfig(change);
    setNotice(null);
    setReasons([]);
    setMapping(null);
  };

  /** Saves the draft; the revision to publish comes from the answer. */
  async function save(): Promise<string | null> {
    const result = await saveDraft(api, project.id, revision, start.base, config);
    if (result.kind === 'ok') {
      setRevision(result.data.etag);
      setSaved(JSON.stringify(config));
      return result.data.etag;
    }
    if (result.problem.status === 412 || result.problem.code === 'project.draft_stale') {
      setNotice({ kind: 'info', text: t(result.problem.code === 'project.draft_stale' ? 'config.stale' : 'config.draftConflict') });
    } else {
      setNotice({ kind: 'info', text: text(result.problem) });
      setReasons(result.problem.violations ?? []);
    }
    return null;
  }

  async function onSave() {
    refocus.current = true;
    setBusy(true);
    setNotice(null);
    setReasons([]);
    if (await save() !== null) setNotice({ kind: 'success', text: t('config.draftSaved') });
    setBusy(false);
  }

  async function onDiscard() {
    refocus.current = true;
    if (revision === null) {
      setConfig(whole(project.configuration));
      setSaved(JSON.stringify(whole(project.configuration)));
      return setNotice({ kind: 'success', text: t('config.discarded') });
    }
    setBusy(true);
    const result = await discardDraft(api, project.id, revision);
    setBusy(false);
    if (result.kind === 'ok') {
      setNotice({ kind: 'success', text: t('config.discarded') });
      return reload();
    }
    setNotice({ kind: 'info', text: text(result.problem, { 'project.draft_conflict': 'config.draftConflict' }) });
  }

  async function onPublish(statusMapping: Mapping, typeMapping: Mapping) {
    refocus.current = true;
    setBusy(true);
    setNotice(null);
    setReasons([]);
    const current = dirty || revision === null ? await save() : revision;
    const number = etagNumber(current);
    if (current === null || number === null) return setBusy(false);
    const result = await publishDraft(api, project.id, etag, number, statusMapping, typeMapping);
    setBusy(false);
    if (result.kind === 'ok') {
      setMapping(null);
      return onPublished(result.data.value, result.data.etag);
    }
    const problem = result.problem;
    if (problem.code === 'project.configuration_in_use') {
      setNotice({ kind: 'info', text: t('config.inUse') });
      return setMapping(problem.violations ?? []);
    }
    if (problem.status === 412 && problem.code === 'project.version_conflict') {
      setNotice({ kind: 'info', text: t('settings.conflict') });
      return;
    }
    setNotice({ kind: 'info', text: text(problem, {
      'project.draft_stale': 'config.stale', 'project.draft_conflict': 'config.draftConflict', 'project.configuration_incompatible': 'config.incompatible',
    }) });
    setReasons(problem.violations ?? []);
  }

  const errors = (id: TabId) => reasons.filter((code) => tabOfReason(code) === id).length;
  const content: Record<TabId, ReactNode> = {
    general,
    types: <TypesEditor config={config} update={update} />,
    flow: (
      <>
        <StatusesEditor config={config} update={update} />
        <WorkflowSection config={config} update={update} fieldNames={fieldNames} statusNames={statusNames} typeNames={typeNames} />
      </>
    ),
    fields: (
      <>
        <StandardFields config={config} update={update} />
        <CustomFieldsEditor config={config} published={published} update={update} list="customFields" />
      </>
    ),
    requirements: <CustomFieldsEditor config={config} published={published} update={update} list="requirementFields" />,
  };
  // On "Allgemein" the bar only appears when the configuration has something to say or to save.
  const bar = tab !== 'general' || dirty || revision !== null || notice !== null || version !== null;

  return (
    <section ref={section} aria-labelledby="settings-config" data-testid="configuration-editor">
      <h2 id="settings-config" className="visually-hidden">{t('project.tab.settings')}</h2>
      <div ref={messages}>
        {reasons.length > 0 && (
          <ul className="field-error" data-testid="config-reasons">{reasons.map((code) => <li key={code}>{describeReason(t, code, typeNames, statusNames, fieldNames)}</li>)}</ul>
        )}
        {mapping !== null && (
          <MappingPanel project={project} reasons={mapping} config={config} typeNames={typeNames} statusNames={statusNames} busy={busy}
            onConfirm={(statusMapping, typeMapping) => void onPublish(statusMapping, typeMapping)} onCancel={() => setMapping(null)} />
        )}
      </div>
      {tab !== 'general' && <p className="hint">{t(revision === null ? 'config.hintPublished' : 'config.hintDraft', { version: project.configurationVersion })}</p>}
      <Tabs label={t('config.tabs')} selected={tab} onSelect={(id) => onTab(id as TabId)} tabs={TABS.map((id) => ({
        id, content: content[id],
        label: errors(id) > 0 ? t('config.tabErrors', { label: t(TAB_LABEL[id]), count: errors(id) }) : t(TAB_LABEL[id]),
      }))} />
      {bar && (
        <div className="config-bar" ref={setBar}>
          {version !== null && <p role="status" className="success">{t('config.published', { version })}</p>}
          <NoticeView notice={notice} />
          <p className="actions">
            <button type="button" disabled={busy || !dirty} onClick={() => void onSave()}>{t('config.saveDraft')}</button>
            <button type="button" disabled={busy} onClick={() => void onPublish({}, {})}>{t('config.publish')}</button>
            <button type="button" className="secondary" disabled={busy || (!dirty && revision === null)} onClick={() => void onDiscard()}>{t('config.discard')}</button>
          </p>
        </div>
      )}
    </section>
  );
}

// The keys are what rules and the programming interface use; they stay out of the labels and are listed once per list.
function Keys({ items }: { readonly items: readonly { readonly key: string; readonly name: string }[] }) {
  const { t } = useI18n();
  if (items.length === 0) return null;
  return (
    <details className="keys">
      <summary>{t('config.keys')}</summary>
      <ul>{items.map((item) => <li key={item.key}>{item.name} <code>{item.key}</code></li>)}</ul>
    </details>
  );
}

type Edit = (change: (current: Whole) => Whole) => void;

// ---------------------------------------------------------------- types and statuses

function TypesEditor({ config, update }: { readonly config: Whole; readonly update: Edit }) {
  const { t } = useI18n();
  const [name, setName] = useState('');
  return (
    <fieldset>
      <legend>{t('settings.types')}</legend>
      <ul className="item-list">
        {config.ticketTypes.map((item, index) => (
          <li key={item.key}>
          <div className="item-row" role="group" aria-label={item.name || item.key}>
            <TextField label={t('config.name')} value={item.name} maxLength={80}
              onChange={(value) => update((c) => ({ ...c, ticketTypes: c.ticketTypes.map((x, i) => (i === index ? { ...x, name: value } : x)) }))} />
            <label className="check">
              <input type="checkbox" checked={item.portal === true}
                onChange={(event) => update((c) => ({ ...c, ticketTypes: c.ticketTypes.map((x, i) => (i === index ? { ...x, portal: event.target.checked } : x)) }))} />
              {` ${t('config.portalType', { name: item.name })}`}
            </label>
            <button type="button" className="secondary" disabled={config.ticketTypes.length === 1} aria-label={t('config.remove', { name: item.name })}
              onClick={() => update((c) => removeType(c, item.key))}>{t('config.removeShort')}</button>
          </div>
          </li>
        ))}
      </ul>
      <Keys items={config.ticketTypes} />
      <div className="inline-form">
        <TextField label={t('config.newType')} value={name} onChange={setName} maxLength={80} />
        <button type="button" disabled={strip(name) === ''} onClick={() => {
          update((c) => ({ ...c, ticketTypes: [...c.ticketTypes, { key: keyFromName(name, c.ticketTypes.map((x) => x.key)), name: strip(name) }] }));
          setName('');
        }}>{t('config.add')}</button>
      </div>
    </fieldset>
  );
}

function StatusesEditor({ config, update }: { readonly config: Whole; readonly update: Edit }) {
  const { t } = useI18n();
  const [name, setName] = useState('');
  return (
    <fieldset>
      <legend>{t('settings.statuses')}</legend>
      <p className="hint">{t('config.slaHint')}</p>
      <ul className="item-list">
        {config.statuses.map((item, index) => (
          <li key={item.key}>
          <div className="item-row" role="group" aria-label={item.name || item.key}>
            <TextField label={t('config.name')} value={item.name} maxLength={80}
              onChange={(value) => update((c) => ({ ...c, statuses: c.statuses.map((x, i) => (i === index ? { ...x, name: value } : x)) }))} />
            <SelectField label={t('config.category')} value={item.category}
              onChange={(value) => update((c) => ({ ...c, statuses: c.statuses.map((x, i) => (i === index ? { ...x, category: value as typeof item.category } : x)) }))}
              options={CATEGORIES.map((category) => ({ value: category, label: t(`config.category.${category}` as MessageKey) }))} />
            <SelectField label={t('config.sla')} value={item.sla ?? 'open'}
              onChange={(value) => update((c) => ({ ...c, statuses: c.statuses.map((x, i) => (i === index ? { ...x, sla: value as NonNullable<typeof item.sla> } : x)) }))}
              options={SLA_KINDS.map((kind) => ({ value: kind, label: t(`config.sla.${kind}` as MessageKey) }))} />
            <button type="button" className="secondary" disabled={config.statuses.length === 1} aria-label={t('config.remove', { name: item.name })}
              onClick={() => update((c) => removeStatus(c, item.key))}>{t('config.removeShort')}</button>
          </div>
          </li>
        ))}
      </ul>
      <Keys items={config.statuses} />
      <div className="inline-form">
        <TextField label={t('config.newStatus')} value={name} onChange={setName} maxLength={80} />
        <button type="button" disabled={strip(name) === ''} onClick={() => {
          update((c) => ({ ...c, statuses: [...c.statuses, { key: keyFromName(name, c.statuses.map((x) => x.key)), name: strip(name), category: 'in_progress' }] }));
          setName('');
        }}>{t('config.add')}</button>
      </div>
    </fieldset>
  );
}

// ---------------------------------------------------------------- workflows

function WorkflowSection({ config, update, fieldNames, statusNames, typeNames }: {
  readonly config: Whole; readonly update: Edit; readonly fieldNames: Names; readonly statusNames: Names; readonly typeNames: Names;
}) {
  const { t } = useI18n();
  return (
    <fieldset>
      <legend>{t('config.workflows')}</legend>
      <p className="hint">{t('config.workflowsHint')}</p>
      <WorkflowEditor title={t('config.defaultWorkflow')} config={config} fieldNames={fieldNames} statusNames={statusNames}
        value={{ initialStatus: config.initialStatus, transitions: config.transitions }}
        onChange={(next) => update((c) => ({ ...c, initialStatus: next.initialStatus, transitions: next.transitions }))} />
      {config.ticketTypes.map((type) => {
        const own = workflowOf(config, type.key).own;
        return (
          <div key={type.key} data-testid={`workflow-${type.key}`}>
            <label className="check">
              <input type="checkbox" checked={own} onChange={(event) => update((c) => {
                if (!event.target.checked) return { ...c, workflows: c.workflows.filter((w) => w.type !== type.key) };
                return { ...c, workflows: [...c.workflows, { type: type.key, initialStatus: c.initialStatus, transitions: c.transitions.map((x) => ({ ...x })) }] };
              })} />
              <span>{t('config.ownWorkflow', { type: typeNames[type.key] ?? type.key })}</span>
            </label>
            {own && (
              <WorkflowEditor title={t('config.workflowOf', { type: typeNames[type.key] ?? type.key })} config={config} fieldNames={fieldNames}
                statusNames={statusNames} value={workflowOf(config, type.key)}
                onChange={(next) => update((c) => ({ ...c, workflows: c.workflows.map((w) => (w.type === type.key ? { ...w, ...next } : w)) }))} />
            )}
          </div>
        );
      })}
    </fieldset>
  );
}

function WorkflowEditor({ title, config, value, onChange, fieldNames, statusNames }: {
  readonly title: string;
  readonly config: Whole;
  readonly value: { readonly initialStatus: string; readonly transitions: readonly Transition[] };
  readonly onChange: (next: { initialStatus: string; transitions: Transition[] }) => void;
  readonly fieldNames: Names;
  readonly statusNames: Names;
}) {
  const { t } = useI18n();
  const [from, setFrom] = useState(config.statuses[0]?.key ?? '');
  const [to, setTo] = useState(config.statuses[1]?.key ?? config.statuses[0]?.key ?? '');
  const statusOptions = config.statuses.map((status) => ({ value: status.key, label: status.name }));
  const emit = (initialStatus: string, transitions: readonly Transition[]) => onChange({ initialStatus, transitions: [...transitions] });
  const requirable = [...STANDARD_REQUIRABLE, ...config.customFields.map((field) => `${CUSTOM_PREFIX}${field.key}`)];
  const valid = from !== to && !value.transitions.some((x) => x.from === from && x.to === to);
  return (
    <div className="panel" role="group" aria-label={title}>
      <h3>{title}</h3>
      <SelectField label={t('config.initialStatus')} value={value.initialStatus} onChange={(next) => emit(next, value.transitions)} options={statusOptions} />
      {value.transitions.length === 0 ? <EmptyText text={t('config.noTransitions')} /> : (
        <ul className="item-list" data-testid="transitions">
          {value.transitions.map((transition) => (
            <li key={`${transition.from}>${transition.to}`} className="item-row">
              <span className="item-title">{t('config.transition', { from: statusNames[transition.from] ?? transition.from, to: statusNames[transition.to] ?? transition.to })}</span>
              <fieldset>
                <legend>{t('config.requires')}</legend>
                {requirable.map((field) => (
                  <label key={field} className="check">
                    <input type="checkbox" checked={(transition.requiredFields ?? []).includes(field)} onChange={(event) => emit(value.initialStatus,
                      value.transitions.map((x) => (x === transition ? { ...x, requiredFields: event.target.checked
                        ? [...(x.requiredFields ?? []), field] : (x.requiredFields ?? []).filter((y) => y !== field) } : x)))} />
                    <span>{fieldNames[field] ?? field}</span>
                  </label>
                ))}
              </fieldset>
              <button type="button" className="secondary" onClick={() => emit(value.initialStatus, value.transitions.filter((x) => x !== transition))}
                aria-label={t('config.removeTransition', { from: statusNames[transition.from] ?? transition.from, to: statusNames[transition.to] ?? transition.to })}>
                {t('config.removeShort')}
              </button>
            </li>
          ))}
        </ul>
      )}
      <div className="inline-form">
        <SelectField label={t('config.from')} value={from} onChange={setFrom} options={statusOptions} />
        <SelectField label={t('config.to')} value={to} onChange={setTo} options={statusOptions} />
        <button type="button" disabled={!valid} onClick={() => emit(value.initialStatus, [...value.transitions, { from, to, requiredFields: [] }])}>{t('config.addTransition')}</button>
      </div>
    </div>
  );
}

// ---------------------------------------------------------------- fixed fields and custom fields

function StandardFields({ config, update }: { readonly config: Whole; readonly update: Edit }) {
  const { t } = useI18n();
  return (
    <fieldset>
      <legend>{t('config.requiredOnCreate')}</legend>
      {STANDARD_REQUIRABLE.map((key) => (
        <label key={key} className="check">
          <input type="checkbox" checked={config.fields.find((field) => field.key === key)?.required ?? false}
            onChange={(event) => update((c) => ({ ...c, fields: c.fields.map((field) => (field.key === key ? { ...field, required: event.target.checked } : field)) }))} />
          <span>{t(`field.${key}` as MessageKey)}</span>
        </label>
      ))}
    </fieldset>
  );
}

/** The custom fields of tickets or, since TASK-098, of requirements: the same kinds and the same rule that a published field stays. */
type FieldList = 'customFields' | 'requirementFields';

function CustomFieldsEditor({ config, published, update, list }: {
  readonly config: Whole; readonly published: Whole; readonly update: Edit; readonly list: FieldList;
}) {
  const { t } = useI18n();
  const [name, setName] = useState('');
  const [kind, setKind] = useState<FieldKind>('text');
  const tickets = list === 'customFields';
  const fields = config[list];
  const locked = (key: string) => published[list].some((field) => field.key === key);
  const change = (key: string, next: (field: CustomField) => CustomField) =>
    update((c) => ({ ...c, [list]: c[list].map((field) => (field.key === key ? next(field) : field)) }));
  const remove = (key: string) => update((c) => (tickets ? removeCustomField(c, key) : { ...c, requirementFields: c.requirementFields.filter((field) => field.key !== key) }));
  return (
    <fieldset data-testid={tickets ? 'custom-fields' : 'requirement-fields'}>
      <legend>{t(tickets ? 'config.customFields' : 'config.requirementFields')}</legend>
      <p className="hint">{t(tickets ? 'config.customFieldsHint' : 'config.requirementFieldsHint')}</p>
      {fields.length === 0 ? <EmptyText text={t(tickets ? 'config.noCustomFields' : 'config.noRequirementFields')} /> : (
        <ul className="item-list">
          {fields.map((field) => (
            <li key={field.key} className="panel" data-testid={`${tickets ? 'custom' : 'requirement'}-field-${field.key}`}>
            <div role="group" aria-label={field.name || field.key}>
              <TextField label={t('config.name')} value={field.name} maxLength={80}
                onChange={(value) => change(field.key, (x) => ({ ...x, name: value }))} />
              {locked(field.key)
                ? <p className="hint">{t('config.kindFixed', { kind: t(`config.kind.${field.type}` as MessageKey) })}</p>
                : <SelectField label={t('config.kind')} value={field.type} onChange={(value) => change(field.key, (x) => ({ ...x, type: value as FieldKind, options: value === 'select' ? x.options ?? [] : [] }))}
                    options={FIELD_KINDS.map((item) => ({ value: item, label: t(`config.kind.${item}` as MessageKey) }))} />}
              <label className="check">
                <input type="checkbox" checked={field.required} onChange={(event) => change(field.key, (x) => ({ ...x, required: event.target.checked }))} />
                <span>{t(tickets ? 'config.requiredOnCreateField' : 'config.requiredForReview')}</span>
              </label>
              <label className="check">
                <input type="checkbox" checked={field.active} onChange={(event) => change(field.key, (x) => ({ ...x, active: event.target.checked }))} />
                <span>{t('config.active')}</span>
              </label>
              {field.type === 'select' && <OptionsEditor field={field} publishedField={published[list].find((x) => x.key === field.key)}
                onChange={(options) => change(field.key, (x) => ({ ...x, options }))} />}
              {!locked(field.key) && (
                <button type="button" className="secondary" aria-label={t('config.remove', { name: field.name })} onClick={() => remove(field.key)}>{t('config.removeShort')}</button>
              )}
            </div>
            </li>
          ))}
        </ul>
      )}
      <Keys items={fields.map((field) => ({ name: field.name, key: `${CUSTOM_PREFIX}${field.key}` }))} />
      <div className="inline-form">
        <TextField label={t('config.newField')} value={name} onChange={setName} maxLength={80} />
        <SelectField label={t('config.kind')} value={kind} onChange={(value) => setKind(value as FieldKind)}
          options={FIELD_KINDS.map((item) => ({ value: item, label: t(`config.kind.${item}` as MessageKey) }))} />
        <button type="button" disabled={strip(name) === ''} onClick={() => {
          const key = keyFromName(name, fields.map((x) => x.key));
          update((c) => ({ ...c, [list]: [...c[list], {
            key, name: strip(name), type: kind, required: false, active: true,
            options: kind === 'select' ? [{ key: 'option_1', name: t('config.firstOption'), active: true }] : [],
          }] }));
          setName('');
        }}>{t('config.add')}</button>
      </div>
    </fieldset>
  );
}

function OptionsEditor({ field, publishedField, onChange }: {
  readonly field: CustomField; readonly publishedField: CustomField | undefined; readonly onChange: (options: CustomOption[]) => void;
}) {
  const { t } = useI18n();
  const [name, setName] = useState('');
  const options = optionsOf(field);
  const locked = (key: string) => optionsOf(publishedField ?? { key: '', name: '', type: 'select', required: false, active: true }).some((option) => option.key === key);
  return (
    <div role="group" aria-label={t('config.options', { name: field.name })}>
      <h4>{t('config.options', { name: field.name })}</h4>
      <ul className="item-list">
        {options.map((option) => (
          <li key={option.key}>
          <div className="item-row" role="group" aria-label={option.name || option.key}>
            <TextField label={t('config.name')} value={option.name} maxLength={80}
              onChange={(value) => onChange(options.map((x) => (x.key === option.key ? { ...x, name: value } : x)))} />
            <label className="check">
              <input type="checkbox" checked={option.active} onChange={(event) => onChange(options.map((x) => (x.key === option.key ? { ...x, active: event.target.checked } : x)))} />
              <span>{t('config.optionActive')}</span>
            </label>
            {!locked(option.key) && options.length > 1 && (
              <button type="button" className="secondary" aria-label={t('config.remove', { name: option.name })}
                onClick={() => onChange(options.filter((x) => x.key !== option.key))}>{t('config.removeShort')}</button>
            )}
          </div>
          </li>
        ))}
      </ul>
      <Keys items={options} />
      <div className="inline-form">
        <TextField label={t('config.newOption')} value={name} onChange={setName} maxLength={80} />
        <button type="button" disabled={strip(name) === ''} onClick={() => {
          onChange([...options, { key: keyFromName(name, options.map((x) => x.key)), name: strip(name), active: true }]);
          setName('');
        }}>{t('config.add')}</button>
      </div>
    </div>
  );
}

// ---------------------------------------------------------------- publishing a configuration that tickets still use

/** Asks where the tickets go that use a type or status the new version no longer has (F-05 of DOMAIN_MODEL.md). */
function MappingPanel({ project, reasons, config, typeNames, statusNames, busy, onConfirm, onCancel }: {
  readonly project: Project;
  readonly reasons: readonly string[];
  readonly config: Whole;
  readonly typeNames: Names;
  readonly statusNames: Names;
  readonly busy: boolean;
  readonly onConfirm: (statusMapping: Mapping, typeMapping: Mapping) => void;
  readonly onCancel: () => void;
}) {
  const { t } = useI18n();
  const { api } = useBrand();
  const [usage] = useLoad(() => readUsage(api, project.id), [api, project.id]);
  const types = reasons.filter((reason) => reason.startsWith('type.in_use:')).map((reason) => reason.slice('type.in_use:'.length));
  const statuses = [...new Set(reasons.filter((reason) => reason.startsWith('status.')).map((reason) => reason.slice(reason.indexOf(':') + 1)))];
  const [statusMapping, setStatusMapping] = useState<Record<string, string>>({});
  const [typeMapping, setTypeMapping] = useState<Record<string, string>>({});
  const oldNames = useOldNames(project);
  // A dropped type follows the type chosen for it, and until then the first one, which is what the selection shows.
  const chosenTypes = useMemo(() => Object.fromEntries(types.map((key) => [key, typeMapping[key] ?? config.ticketTypes[0]?.key ?? ''])), [reasons, typeMapping, config]);
  const rows = useMemo(() => mappingRows(statuses, usage.state === 'ok' ? usage.value : [], config, chosenTypes), [reasons, usage, config, chosenTypes]);
  useEffect(() => {
    // A choice stays while it is still a target; another target for a dropped type replaces it (review N2 of TASK-052).
    setStatusMapping((current) => Object.fromEntries(rows.map((row) => [row.key, row.targets.includes(current[row.key] ?? '') ? current[row.key]! : row.targets[0] ?? ''])));
    setTypeMapping((current) => Object.fromEntries(types.map((key) => [key, current[key] ?? config.ticketTypes[0]?.key ?? ''])));
  }, [rows]);
  const count = (predicate: (use: ConfigurationUsage) => boolean) => usage.state === 'ok' ? usage.value.filter(predicate).reduce((sum, use) => sum + use.count, 0) : 0;
  return (
    <div role="group" aria-labelledby="mapping-title" className="panel" data-testid="mapping-panel">
      <h3 id="mapping-title">{t('config.mappingTitle')}</h3>
      <p className="hint">{t('config.mappingHint')}</p>
      {types.map((key) => (
        <SelectField key={`type-${key}`} label={t('config.mapType', { name: oldNames.types[key] ?? typeNames[key] ?? key, count: count((use) => use.type === key) })}
          value={typeMapping[key] ?? ''} onChange={(value) => setTypeMapping((current) => ({ ...current, [key]: value }))}
          options={config.ticketTypes.map((item) => ({ value: item.key, label: item.name }))} />
      ))}
      {rows.map((row) => {
        const name = oldNames.statuses[row.status] ?? statusNames[row.status] ?? row.status;
        const label = row.type === null
          ? t('config.mapStatus', { name, count: count((use) => use.status === row.status) })
          : t('config.mapStatusOfType', { name, type: oldNames.types[row.type] ?? typeNames[row.type] ?? row.type,
            count: count((use) => use.status === row.status && use.type === row.type) });
        return (
          <SelectField key={`status-${row.key}`} label={label}
            value={statusMapping[row.key] ?? ''} onChange={(value) => setStatusMapping((current) => ({ ...current, [row.key]: value }))}
            options={config.statuses.filter((item) => row.targets.includes(item.key)).map((item) => ({ value: item.key, label: item.name }))} />
        );
      })}
      <p className="actions">
        <button type="button" disabled={busy} onClick={() => onConfirm(statusMapping, typeMapping)}>{t('config.mappingConfirm')}</button>
        <button type="button" className="secondary" onClick={onCancel}>{t('config.mappingCancel')}</button>
      </p>
    </div>
  );
}

/** The names the published version gave to types and statuses, for the ones the draft removed. */
function useOldNames(project: Project): { readonly types: Names; readonly statuses: Names } {
  return useMemo(() => ({
    types: Object.fromEntries(project.configuration.ticketTypes.map((item) => [item.key, item.name])),
    statuses: Object.fromEntries(project.configuration.statuses.map((item) => [item.key, item.name])),
  }), [project.configuration]);
}

// ---------------------------------------------------------------- changes of the working copy

function removeType(config: Whole, key: string): Whole {
  return { ...config, ticketTypes: config.ticketTypes.filter((type) => type.key !== key), workflows: config.workflows.filter((workflow) => workflow.type !== key) };
}

function without(transitions: readonly Transition[], status: string): Transition[] {
  return transitions.filter((transition) => transition.from !== status && transition.to !== status);
}

/** Removes a status with every step that touches it; a first status that goes is replaced by the first one left. */
function removeStatus(config: Whole, key: string): Whole {
  const statuses = config.statuses.filter((status) => status.key !== key);
  const first = statuses[0]?.key ?? config.initialStatus;
  return {
    ...config,
    statuses,
    initialStatus: config.initialStatus === key ? first : config.initialStatus,
    transitions: without(config.transitions, key),
    workflows: config.workflows.map((workflow) => ({
      ...workflow, initialStatus: workflow.initialStatus === key ? first : workflow.initialStatus, transitions: without(workflow.transitions, key),
    })),
  };
}

/** Only a field that was never published can be removed; the others are deactivated. Steps that required it stop requiring it. */
function removeCustomField(config: Whole, key: string): Whole {
  const id = `${CUSTOM_PREFIX}${key}`;
  const strip = (transitions: readonly Transition[]) => transitions.map((x) => ({ ...x, requiredFields: (x.requiredFields ?? []).filter((field) => field !== id) }));
  return {
    ...config,
    customFields: config.customFields.filter((field) => field.key !== key),
    transitions: strip(config.transitions),
    workflows: config.workflows.map((workflow) => ({ ...workflow, transitions: strip(workflow.transitions) })),
  };
}

// ---------------------------------------------------------------- reasons

type Translate = (key: MessageKey, params?: Record<string, string | number>) => string;

/** A refused configuration or publication in words; a reason the interface does not know is shown as its code. */
export function describeReason(t: Translate, code: string, typeNames: Names, statusNames: Names, fieldNames: Names): string {
  const [head = '', subject] = code.split(':');
  const specific = `config.reason.${head}`;
  const label = subject === undefined ? '' : (head.startsWith('type.') ? typeNames[subject] : statusNames[subject]) ?? subject;
  // Asked of the catalog first, so a reason without a text is shown as its code and not reported as a missing translation.
  if (Object.hasOwn(de, specific)) return t(specific as MessageKey, { name: label });
  const field = /^(custom\.[a-z0-9_]+)\./.exec(head)?.[1];
  return field === undefined ? code : `${fieldNames[field] ?? field}: ${code}`;
}
