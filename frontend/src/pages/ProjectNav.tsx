import { listRequirementProjects, listWikiProjects, readProject, readProjectRights } from '../api/product.ts';
import { useLoad } from '../app/hooks.ts';
import { hrefFor, type ProjectTab } from '../app/route.ts';
import { useBrand } from '../brand/BrandProvider.tsx';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';

export type ProjectArea = ProjectTab | 'wiki' | 'requirements';

const AREAS: readonly ProjectArea[] = ['tickets', 'wiki', 'requirements', 'members', 'tags', 'git', 'settings', 'rights'];
const LABEL: Record<ProjectArea, MessageKey> = {
  tickets: 'project.tab.tickets', wiki: 'project.tab.wiki', requirements: 'project.tab.requirements', members: 'project.tab.members',
  tags: 'project.tab.tags', git: 'project.tab.git', settings: 'project.tab.settings', rights: 'project.tab.rights',
};

function hrefOfArea(projectId: string, area: ProjectArea): string {
  if (area === 'wiki') return hrefFor({ name: 'wikiPage', projectId, pageId: null });
  if (area === 'requirements') return hrefFor({ name: 'requirementPage', projectId, requirementId: null });
  return hrefFor({ name: 'project', id: projectId, tab: area });
}

// The common navigation of one project (TASK-187). It offers exactly what the person can reach: the areas of the project
// only when the project itself can be read, wiki and requirements only when their own lists contain the project, so a
// person with access to the wiki but not to the project still sees that area. The current area is always shown.
export function ProjectNav({ projectId, current, manageable, rights }: {
  readonly projectId: string;
  readonly current: ProjectArea;
  readonly manageable: boolean | null; // null: the project itself cannot be read
  readonly rights: boolean;
}) {
  const { t } = useI18n();
  const { api } = useBrand();
  const [wikis] = useLoad(() => listWikiProjects(api), [api, projectId]);
  const [requirements] = useLoad(() => listRequirementProjects(api), [api, projectId]);
  const reachable: Record<ProjectArea, boolean> = {
    tickets: manageable !== null,
    wiki: wikis.state === 'ok' && wikis.value.some((project) => project.projectId === projectId),
    requirements: requirements.state === 'ok' && requirements.value.some((project) => project.projectId === projectId),
    members: manageable !== null,
    tags: manageable !== null,
    git: manageable !== null,
    settings: manageable === true,
    rights,
  };
  return (
    <nav className="tabs project-nav" aria-label={t('project.tabs')}>
      {AREAS.filter((area) => area === current || reachable[area]).map((area) => (
        <a key={area} href={hrefOfArea(projectId, area)} aria-current={area === current ? 'page' : undefined}>{t(LABEL[area])}</a>
      ))}
    </nav>
  );
}

// For the pages of wiki and requirements, which do not read the project themselves.
export function ProjectAreaNav({ projectId, current }: { readonly projectId: string; readonly current: 'wiki' | 'requirements' }) {
  const { api } = useBrand();
  const [project] = useLoad(() => readProject(api, projectId), [api, projectId]);
  const [rights] = useLoad(() => readProjectRights(api, projectId), [api, projectId]);
  return <ProjectNav projectId={projectId} current={current} manageable={project.state === 'ok' ? project.value.manageable : null} rights={rights.state === 'ok'} />;
}
