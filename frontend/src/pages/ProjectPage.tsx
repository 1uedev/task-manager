import { useRef, useState, type FormEvent } from 'react';
import {
  addMember, assignedProjectTags, assignProjectTag, createProjectTag, listMembers, readProject, readProjectRights, removeProjectTag,
  removeMember, updateProject, type Member, type Project,
} from '../api/product.ts';
import { CUSTOM_PREFIX, customFieldsOf } from '../app/configuration.ts';
import { useBrand } from '../brand/BrandProvider.tsx';
import { useLoad, useUnsavedGuard } from '../app/hooks.ts';
import { hrefFor, type ProjectTab } from '../app/route.ts';
import { useAccountName, useSession } from '../app/session.tsx';
import { EmptyText, LoadedView, NoticeView, PageHead, SelectField, TextField, useProblemText, type Notice } from '../app/ui.tsx';
import { TagCatalog, TagLabel, TagPicker, useTagProblemText } from './TagParts.tsx';
import { formatDateTime } from '../i18n/format.ts';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { ProjectConfigurationEditor } from './ProjectConfigurationEditor.tsx';
import { ProjectRightsTab } from './ProjectRights.tsx';
import { TicketsTab } from './TicketList.tsx';
import { GitRepositoriesTab } from './GitRepositoriesTab.tsx';
import { strip } from './visibleText.ts';

const TAB_LABEL: Record<ProjectTab, MessageKey> = {
  tickets: 'project.tab.tickets', members: 'project.tab.members', tags: 'project.tab.tags', git: 'project.tab.git', settings: 'project.tab.settings', rights: 'project.tab.rights',
};

export function statusName(project: Project, key: string | null | undefined): string {
  return project.configuration.statuses.find((status) => status.key === key)?.name ?? key ?? '';
}

export function typeName(project: Project, key: string | null | undefined): string {
  return project.configuration.ticketTypes.find((type) => type.key === key)?.name ?? key ?? '';
}

// One project with its tickets, members, tags and settings. What a tab offers follows the answers of the server.
export function ProjectPage({ id, tab }: { readonly id: string; readonly tab: ProjectTab }) {
  const { t } = useI18n();
  const { api } = useBrand();
  const [project, reload, replace] = useLoad(() => readProject(api, id), [api, id]);
  // Only the company administration and a project administration of this project get an answer; for everyone else the tab stays away.
  const [rights, reloadRights] = useLoad(() => readProjectRights(api, id), [api, id]);

  return (
    <LoadedView loaded={project} retry={reload}>
      {(value, etag) => (
        <>
          <PageHead title={`${value.key} · ${value.name}`} intro={value.description ?? undefined} />
          <nav className="tabs" aria-label={t('project.tabs')}>
            {(['tickets', 'members', 'tags', 'git', 'settings', 'rights'] as const)
              .filter((name) => (name !== 'settings' || value.manageable) && (name !== 'rights' || rights.state === 'ok')).map((name) => (
              <a key={name} href={hrefFor({ name: 'project', id, tab: name })} aria-current={name === tab ? 'page' : undefined}>{t(TAB_LABEL[name])}</a>
            ))}
          </nav>
          {tab === 'tickets' && <TicketsTab project={value} />}
          {tab === 'members' && <MembersTab project={value} />}
          {tab === 'tags' && <TagsTab project={value} />}
          {tab === 'git' && <GitRepositoriesTab projectId={id} />}
          {tab === 'settings' && value.manageable && etag !== null && (
            <SettingsTab project={value} etag={etag} onSaved={(next, nextEtag) => replace({ value: next, etag: nextEtag })} />
          )}
          {tab === 'rights' && rights.state === 'ok' && (
            <ProjectRightsTab projectId={id} rights={rights.value} reload={reloadRights}
              customNames={Object.fromEntries(customFieldsOf(value.configuration).map((field) => [`${CUSTOM_PREFIX}${field.key}`, field.name]))} />
          )}
        </>
      )}
    </LoadedView>
  );
}

function MembersTab({ project }: { readonly project: Project }) {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const { directory } = useSession();
  const name = useAccountName();
  const text = useProblemText();
  const [members, reload, replace] = useLoad(() => listMembers(api, project.id), [api, project.id]);
  const [candidate, setCandidate] = useState('');
  const [notice, setNotice] = useState<Notice | null>(null);

  async function change(etag: string, accountId: string, add: boolean) {
    setNotice(null);
    const result = add ? await addMember(api, project.id, etag, accountId) : await removeMember(api, project.id, etag, accountId);
    if (result.kind === 'ok') {
      replace(result.data);
      setCandidate('');
      return setNotice({ kind: 'success', text: t(add ? 'members.added' : 'members.removed', { name: name(accountId) }) });
    }
    if (result.problem.status === 412) reload();
    setNotice({ kind: 'info', text: text(result.problem, { 'project.version_conflict': 'members.conflict' }) });
  }

  return (
    <section aria-labelledby="member-list">
      <h2 id="member-list">{t('members.title')}</h2>
      <NoticeView notice={notice} />
      <LoadedView loaded={members} retry={reload}>
        {(items, etag) => {
          const ids = new Set(items.map((member) => member.accountId));
          const candidates = [...directory.values()].filter((entry) => entry.active && entry.kind !== 'portal' && !ids.has(entry.id));
          return (
            <>
              {items.length === 0 ? <EmptyText text={t('members.empty')} /> : (
                <ul className="item-list" data-testid="member-list">
                  {items.map((member) => (
                    <li key={member.accountId} className="item-row">
                      <span className="item-title">{name(member.accountId)}</span>
                      <span className="hint">{t('members.since', { date: formatDateTime(member.addedAt, language) })}</span>
                      {project.manageable && etag !== null && (
                        <button type="button" className="secondary" onClick={() => void change(etag, member.accountId, false)}>
                          {t('members.remove', { name: name(member.accountId) })}
                        </button>
                      )}
                    </li>
                  ))}
                </ul>
              )}
              {project.manageable && etag !== null && (
                <form className="inline-form" onSubmit={(event) => {
                  event.preventDefault();
                  if (candidate !== '') void change(etag, candidate, true);
                }}>
                  <SelectField label={t('members.add')} value={candidate} onChange={setCandidate}
                    options={[{ value: '', label: t('members.choose') }, ...candidates.map((entry) => ({ value: entry.id, label: entry.displayName ?? entry.username }))]} />
                  <button type="submit" disabled={candidate === ''}>{t('members.addSubmit')}</button>
                </form>
              )}
            </>
          );
        }}
      </LoadedView>
    </section>
  );
}

function TagsTab({ project }: { readonly project: Project }) {
  const { t } = useI18n();
  const { api } = useBrand();
  const problemText = useTagProblemText();
  const [tagName, setTagName] = useState('');
  const [notice, setNotice] = useState<Notice | null>(null);
  const [round, setRound] = useState(0);
  const [assigned, reloadAssigned] = useLoad(() => assignedProjectTags(api, project.id), [api, project.id]);
  const [assignNotice, setAssignNotice] = useState<Notice | null>(null);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (strip(tagName) === '') return;
    const result = await createProjectTag(api, project.id, strip(tagName));
    if (result.kind === 'ok') {
      setTagName('');
      setNotice({ kind: 'success', text: t('tags.created', { name: result.data.value.name }) });
      setRound((value) => value + 1);
      return;
    }
    setNotice({ kind: 'info', text: result.problem.code === 'request.invalid' ? t('tags.error.name') : problemText(result.problem) });
  }

  // Tags of the project itself come from the company catalog; changing them follows the project rights.
  async function change(target: { readonly tagId: string } | { readonly name: string }, add: boolean) {
    setAssignNotice(null);
    const result = add ? await assignProjectTag(api, project.id, target)
      : await removeProjectTag(api, project.id, 'tagId' in target ? target.tagId : '');
    if (result.kind === 'ok') return reloadAssigned();
    setAssignNotice({ kind: 'info', text: problemText(result.problem) });
  }

  return (
    <>
      <section aria-labelledby="project-own-tags">
        <h2 id="project-own-tags">{t('tags.ofProject')}</h2>
        <p className="hint">{t('tags.ofProjectHint')}</p>
        <NoticeView notice={assignNotice} />
        <LoadedView loaded={assigned} retry={reloadAssigned}>
          {(items) => (
            <>
              {items.length === 0 ? <EmptyText text={t('tags.none')} /> : (
                <ul className="chips" data-testid="project-assigned-tags">
                  {items.map((tag) => (
                    <li key={tag.id} className={tag.archived ? 'archived' : undefined}>
                      <TagLabel tag={tag} />
                      {project.manageable && <button type="button" className="chip-remove" aria-label={t('tags.remove', { name: tag.name })}
                        onClick={() => void change({ tagId: tag.id }, false)}>×</button>}
                    </li>
                  ))}
                </ul>
              )}
              {project.manageable && (
                <TagPicker label={t('tags.assign')} projectId={null} exclude={new Set(items.map((tag) => tag.id))}
                  onPick={(tag) => void change({ tagId: tag.id }, true)} onCreate={(name) => void change({ name }, true)} />
              )}
            </>
          )}
        </LoadedView>
      </section>
      <section aria-labelledby="project-tags">
        <h2 id="project-tags">{t('tags.project')}</h2>
        <NoticeView notice={notice} />
        <form className="inline-form" onSubmit={(event) => void submit(event)}>
          <TextField label={t('tags.new')} value={tagName} onChange={setTagName} maxLength={50} />
          <button type="submit" disabled={strip(tagName) === ''}>{t('tags.createSubmit')}</button>
        </form>
        <TagCatalog scope={{ kind: 'project', projectId: project.id }} round={round} />
      </section>
    </>
  );
}

function SettingsTab({ project, etag, onSaved }: { readonly project: Project; readonly etag: string; readonly onSaved: (project: Project, etag: string | null) => void }) {
  const { t } = useI18n();
  const { api } = useBrand();
  const text = useProblemText();
  const [name, setName] = useState(project.name);
  const [description, setDescription] = useState(project.description ?? '');
  const [notice, setNotice] = useState<Notice | null>(null);
  const dirty = name !== project.name || description !== (project.description ?? '');
  useUnsavedGuard(dirty);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (strip(name) === '') return setNotice({ kind: 'info', text: t('projects.error.name') });
    const result = await updateProject(api, project.id, etag, strip(name), strip(description) === '' ? null : strip(description));
    if (result.kind === 'ok') {
      onSaved(result.data.value, result.data.etag);
      return setNotice({ kind: 'success', text: t('settings.saved') });
    }
    setNotice({ kind: 'info', text: text(result.problem, { 'project.version_conflict': 'settings.conflict' }) });
  }

  return (
    <>
      <section aria-labelledby="settings-general">
        <h2 id="settings-general">{t('settings.general')}</h2>
        <NoticeView notice={notice} />
        <form onSubmit={(event) => void submit(event)} noValidate>
          <TextField label={t('projects.name')} value={name} onChange={setName} required maxLength={80} />
          <TextField label={t('projects.description')} value={description} onChange={setDescription} multiline maxLength={2000} />
          <button type="submit" disabled={!dirty}>{t('settings.save')}</button>
        </form>
      </section>
      <ProjectConfigurationEditor project={project} etag={etag} onPublished={onSaved} />
    </>
  );
}
