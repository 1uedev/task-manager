import { useEffect, useRef, useState, type ReactNode } from 'react';
import { THEMES, useBrand, type Theme } from '../brand/BrandProvider.tsx';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { ACCOUNTS_RIGHT, AccountsPage } from '../pages/AccountsPage.tsx';
import { AI_RIGHT, AiPage } from '../pages/AiPage.tsx';
import { AppearancePage } from '../pages/AppearancePage.tsx';
import { BoardPage } from '../pages/BoardPage.tsx';
import { GroupPage, GroupsPage, PERMISSIONS_RIGHT } from '../pages/GroupsPage.tsx';
import { GitPage } from '../pages/GitPage.tsx';
import { HELPDESK_RIGHT, HelpdeskPage } from '../pages/HelpdeskPage.tsx';
import { InboxPage } from '../pages/InboxPage.tsx';
import { JOBS_RIGHT, JobsPage } from '../pages/JobsPage.tsx';
import { NOTIFICATIONS_RIGHT, NotificationsPage } from '../pages/NotificationsPage.tsx';
import { OPERATIONS_RIGHT, OperationsPage } from '../pages/OperationsPage.tsx';
import { LoginPage, PasswordPage } from '../pages/LoginPage.tsx';
import { PortalPage } from '../pages/PortalPage.tsx';
import { ProjectPage } from '../pages/ProjectPage.tsx';
import { ProjectsPage } from '../pages/ProjectsPage.tsx';
import { SearchPage } from '../pages/SearchPage.tsx';
import { QuickSearch } from './QuickSearch.tsx';
import { SLA_RIGHT, SlaPage } from '../pages/SlaPage.tsx';
import { TAGS_RIGHT, TagsPage } from '../pages/TagsPage.tsx';
import { EscalationsPage } from '../pages/EscalationsPage.tsx';
import { StartPage } from '../pages/StartPage.tsx';
import { TicketPage } from '../pages/TicketPage.tsx';
import { TimePage } from '../pages/TimePage.tsx';
import { WikiPage } from '../pages/WikiPage.tsx';
import { RequirementsPage } from '../pages/RequirementsPage.tsx';
import { LoadingView, ProblemView } from '../states/StateViews.tsx';
import {
  AlertIcon, BellIcon, BoardIcon, BranchIcon, BookIcon, BrushIcon, ChecklistIcon, ChevronIcon, ClockIcon, MenuIcon, InboxIcon, MailIcon, FolderIcon, GlobeIcon, GripIcon, HomeIcon, HourglassIcon, KeyIcon, LogoutIcon, MonitorIcon, MoonIcon, SearchIcon, ShieldIcon, SparkIcon, SunIcon, TagIcon, TimerIcon, UsersIcon,
} from './Icons.tsx';
import { readStoredOrder, storeOrder } from './preferences.ts';
import { hrefFor, section, useRoute, type Route, type RouteName } from './route.ts';
import { useSession } from './session.tsx';
import { formatDateTime } from '../i18n/format.ts';
import { useReorder } from './useReorder.ts';
import { AccountMenu } from './AccountMenu.tsx';

const NAV_LABEL: Record<RouteName, MessageKey> = {
  start: 'nav.start', projects: 'nav.projects', search: 'nav.search', inbox: 'nav.inbox', board: 'nav.board', escalations: 'nav.escalations', time: 'nav.time', wiki: 'nav.wiki', requirements: 'nav.requirements', accounts: 'nav.accounts', groups: 'nav.groups', helpdesk: 'nav.helpdesk', sla: 'nav.sla', jobs: 'nav.jobs', notifications: 'nav.notifications', operations: 'nav.operations', tags: 'nav.tags', appearance: 'nav.appearance', git: 'nav.git', ai: 'nav.ai',
};
const NAV_ICON: Record<RouteName, () => ReactNode> = {
  start: HomeIcon, projects: FolderIcon, search: SearchIcon, inbox: InboxIcon, board: BoardIcon, escalations: AlertIcon, time: HourglassIcon, wiki: BookIcon, requirements: ChecklistIcon, accounts: KeyIcon, groups: UsersIcon, helpdesk: MailIcon, sla: TimerIcon, jobs: ClockIcon, notifications: BellIcon, operations: MonitorIcon, tags: TagIcon, appearance: BrushIcon, git: BranchIcon, ai: SparkIcon,
};
const PAGE_TITLE: Record<RouteName, MessageKey> = {
  start: 'start.title', projects: 'projects.title', search: 'search.title', inbox: 'inbox.title', board: 'board.title', escalations: 'escalations.title', time: 'time.title', wiki: 'wiki.title', requirements: 'requirements.title', accounts: 'accounts.title', groups: 'groups.title', helpdesk: 'helpdesk.title', sla: 'sla.title', jobs: 'jobs.title', notifications: 'notifications.title', operations: 'operations.title', tags: 'tagsPage.title', appearance: 'appearance.title', git: 'git.title', ai: 'ai.title',
};
const THEME_LABEL: Record<Theme, MessageKey> = { light: 'theme.light', dark: 'theme.dark', system: 'theme.system' };
const THEME_ICON: Record<Theme, () => ReactNode> = { light: SunIcon, dark: MoonIcon, system: MonitorIcon };
// The main entries can be put in a personal order; the administration section stays fixed below them.
// The board is only a preview with sample cards until the real board follows after V1 (DEC-041); it stays reachable under
// #/board but is not offered in the navigation, so that nobody takes the invented cards for a defect (B13 of the UI review).
// Wiki and requirements are areas of a project and are reached from there (TASK-187); their addresses stay as they are.
const MAIN_ROUTES: readonly RouteName[] = ['start', 'projects', 'search', 'inbox', 'escalations', 'time'];
const ADMIN_GROUPS: readonly { readonly label: MessageKey; readonly routes: readonly RouteName[] }[] = [
  { label: 'nav.admin.people', routes: ['accounts', 'groups'] },
  { label: 'nav.admin.service', routes: ['helpdesk', 'sla'] },
  { label: 'nav.admin.system', routes: ['jobs', 'notifications', 'operations', 'tags', 'appearance', 'git', 'ai'] },
];

function Preferences() {
  const { t, language, languages, setLanguage } = useI18n();
  const { theme, setTheme } = useBrand();
  return (
    <div className="preferences">
      <div className="language">
        <GlobeIcon />
        <label htmlFor="language" className="visually-hidden">{t('language.label')}</label>
        <select id="language" value={language} onChange={(event) => setLanguage(event.target.value)}>
          {languages.map((code) => (
            <option key={code} value={code} lang={code}>
              {t(`language.${code}` as MessageKey)}
            </option>
          ))}
        </select>
      </div>
      <div className="theme" role="group" aria-label={t('theme.label')}>
        {THEMES.map((id) => {
          const Icon = THEME_ICON[id];
          return (
            <button key={id} type="button" aria-pressed={theme === id} title={t(THEME_LABEL[id])} onClick={() => setTheme(id)}>
              <Icon />
              <span className="visually-hidden">{t(THEME_LABEL[id])}</span>
            </button>
          );
        })}
      </div>
    </div>
  );
}

// The portal carries the same appearance with the addition "Kundenportal" (TASK-081).
function BrandMark({ addition }: { readonly addition?: MessageKey }) {
  const { brand } = useBrand();
  const { t } = useI18n();
  return (
    <div className="brand">
      {brand.logoUrl !== null
        // The name beside it is read out, so the logo itself stays silent instead of announcing a generic label.
        ? <img src={brand.logoUrl} alt="" className="brand-logo" />
        : <span className="brand-mark" aria-hidden="true">{[...brand.name][0]}</span>}
      <span className="brand-name" data-testid="brand-name">{brand.name}</span>
      {addition !== undefined && <span className="brand-addition" data-testid="brand-addition">{t(addition)}</span>}
    </div>
  );
}

// Before a complete login only the login, the password change or a connection problem is shown.
export function App() {
  const { t, language } = useI18n();
  const { brand } = useBrand();
  const { view, refresh, handover } = useSession();
  const main = useRef<HTMLElement>(null);

  useEffect(() => {
    if (view.state === 'ready' && handover === null) return;
    const title: MessageKey = handover !== null ? 'handover.title' : view.state === 'pending' ? 'password.title' : view.state === 'anonymous' ? 'login.title' : 'app.loadingApp';
    document.title = `${t(title)} · ${brand.name}`;
  }, [view.state, handover, language, brand.name, t]);

  // The handover stands above everything else: a late answer that ends the session must not take it away (TASK-050).
  if (handover !== null) {
    return (
      <div className="gate">
        <header className="gate-head">
          <BrandMark />
          <Preferences />
        </header>
        <main id="main" ref={main} tabIndex={-1}><HandoverPage /></main>
      </div>
    );
  }
  if (view.state === 'ready' && view.session.portal) return <PortalShell />;
  if (view.state === 'ready') return <Shell />;
  return (
    <div className="gate">
      <header className="gate-head">
        <BrandMark />
        <Preferences />
      </header>
      <main id="main" ref={main} tabIndex={-1}>
        {view.state === 'loading' && <><h1 className="visually-hidden" tabIndex={-1}>{t('app.loadingApp')}</h1><LoadingView /></>}
        {view.state === 'offline' && (
          <>
            <h1 tabIndex={-1}>{t('app.offline')}</h1>
            <ProblemView problem={{ kind: 'network', status: null, code: null, correlationId: null }} onAction={() => void refresh()} actionLabel="states.retry" />
          </>
        )}
        {view.state === 'anonymous' && <LoginPage />}
        {view.state === 'pending' && <PasswordPage />}
      </main>
    </div>
  );
}

// After a person converted their own account the server has ended the session. The one time password is shown here and
// nowhere else, without any action that needs a session, until the person goes to the login.
function HandoverPage() {
  const { t, language } = useI18n();
  const { handover, release, refresh } = useSession();
  if (handover === null) return null;
  return (
    <>
      <h1 tabIndex={-1}>{t('handover.title')}</h1>
      <div role="status" className="success one-time" data-testid="one-time">
        <p>{t('accounts.issued', { name: handover.username })}</p>
        <p className="secret"><code>{handover.oneTimePassword}</code></p>
        <p className="hint">{t('accounts.issuedHint', { date: formatDateTime(handover.expiresAt, language) })}</p>
        <p className="hint">{t('accounts.selfConverted')}</p>
      </div>
      <p className="actions">
        <button type="button" onClick={() => { release(); void refresh(); }}>{t('accounts.toLogin')}</button>
      </p>
    </>
  );
}

// A portal account sees only its requests: no navigation of the staff, no administration (TASK-075, DEC-105).
function PortalShell() {
  const { t, language } = useI18n();
  const { brand } = useBrand();
  const { view, signOut } = useSession();
  const who = view.state === 'ready' ? view.session.displayName ?? view.session.username ?? '' : '';
  useEffect(() => {
    document.title = `${t('portal.title')} · ${brand.name}`;
  }, [language, brand.name, t]);
  return (
    <div className="gate portal">
      <header className="gate-head">
        <BrandMark addition="portal.brandAddition" />
        <div className="portal-session">
          <p className="who" data-testid="who">{who}</p>
          <button type="button" className="link-button logout" onClick={() => void signOut()}><LogoutIcon />{t('session.logout')}</button>
          <Preferences />
        </div>
      </header>
      <main id="main" tabIndex={-1}><PortalPage /></main>
    </div>
  );
}

function pageTitle(route: Route): MessageKey {
  if (route.name === 'project' || route.name === 'ticket') return 'projects.title';
  if (route.name === 'group') return 'groups.title';
  if (route.name === 'wikiPage') return 'wiki.title';
  if (route.name === 'requirementPage') return 'requirements.title';
  if (route.name === 'searchArea') return 'search.title';
  return PAGE_TITLE[route.name];
}

function Shell() {
  const { t, language } = useI18n();
  const { brand } = useBrand();
  const { view, has } = useSession();
  const [route, visit] = useRoute();
  const current = section(route);
  const main = useRef<HTMLElement>(null);
  const first = useRef(true);
  const [order, setOrderState] = useState<RouteName[]>(() => readStoredOrder('navigation', MAIN_ROUTES));
  const setOrder = (next: RouteName[]) => {
    storeOrder('navigation', next);
    setOrderState(next);
  };
  const { itemProps, announcement } = useReorder(order, setOrder, (target, position, count) =>
    t('dnd.position', { name: t(NAV_LABEL[target]), position, count }),
  );
  const routeKey = hrefFor(route);
  const who = view.state === 'ready' ? view.session.displayName ?? view.session.username ?? '' : '';
  // On a narrow screen the navigation waits behind a button; following a link closes it again.
  const [menuOpen, setMenuOpen] = useState(false);
  const menuButton = useRef<HTMLButtonElement>(null);
  useEffect(() => setMenuOpen(false), [routeKey]);

  useEffect(() => {
    document.title = `${t(pageTitle(route))} · ${brand.name}`;
  }, [routeKey, language, brand.name, t]);

  // After a navigation the page heading takes focus so keyboard and screen reader users start at the new content.
  useEffect(() => {
    if (first.current) {
      first.current = false;
      return;
    }
    const focus = () => main.current?.querySelector('h1')?.focus();
    focus();
    // A page that loads first gets its heading a moment later, unless the person already moved into the new content.
    const timer = setTimeout(() => {
      const active = document.activeElement;
      if (active === null || active === document.body || active === main.current || !main.current?.contains(active)
        || active.tagName === 'H1') focus();
    }, 400);
    return () => clearTimeout(timer);
  }, [routeKey, visit]);

  const link = (target: RouteName) => {
    const Icon = NAV_ICON[target];
    return (
      <a href={hrefFor(target)} aria-current={target === current ? 'page' : undefined}>
        <Icon />
        <span>{t(NAV_LABEL[target])}</span>
      </a>
    );
  };

  const admin: RouteName[] = [
    ...(has(ACCOUNTS_RIGHT) ? ['accounts' as const] : []),
    ...(has(PERMISSIONS_RIGHT) ? ['groups' as const] : []),
    ...(has(HELPDESK_RIGHT) ? ['helpdesk' as const] : []),
    ...(has(SLA_RIGHT) ? ['sla' as const] : []),
    ...(has(JOBS_RIGHT) ? ['jobs' as const] : []),
    ...(has(NOTIFICATIONS_RIGHT) ? ['notifications' as const] : []),
    ...(has(OPERATIONS_RIGHT) ? ['operations' as const] : []),
    ...(has(TAGS_RIGHT) ? ['tags' as const] : []),
    'appearance',
    'git',
    ...(has(AI_RIGHT) ? ['ai' as const] : []),
  ];
  const allowed = (name: RouteName) => name !== 'accounts' && name !== 'groups' && name !== 'jobs' && name !== 'notifications' && name !== 'operations' && name !== 'helpdesk' && name !== 'sla' && name !== 'tags' && name !== 'ai'
    ? true : admin.includes(name);

  // The administration is closed until asked for, and opens by itself when one of its pages is shown.
  const inAdmin = admin.includes(current);
  const [adminOpen, setAdminOpen] = useState(inAdmin);
  useEffect(() => {
    if (inAdmin) setAdminOpen(true);
  }, [routeKey, inAdmin]);
  // Wiki pages and requirements keep their own page styles although they belong to the projects in the navigation.
  const pageKind = route.name === 'wikiPage' ? 'wiki' : route.name === 'requirementPage' ? 'requirements'
    : route.name === 'wiki' || route.name === 'requirements' ? route.name : current;

  return (
    <div className="shell">
      <a className="skip-link" href="#main" onClick={(event) => {
        event.preventDefault();
        main.current?.focus();
      }}>
        {t('app.skipToContent')}
      </a>
      <header className="sidebar" onKeyDown={(event) => {
        if (event.key !== 'Escape' || !menuOpen) return;
        event.preventDefault();
        setMenuOpen(false);
        menuButton.current?.focus();
      }}>
        <BrandMark />
        <button ref={menuButton} type="button" className="link-button menu-button" aria-expanded={menuOpen} aria-controls="main-nav"
          onClick={() => setMenuOpen(!menuOpen)}>
          <MenuIcon />
          <span className="visually-hidden">{t('nav.menu')}</span>
        </button>
        <nav id="main-nav" aria-label={t('nav.label')} className={menuOpen ? 'open' : undefined} onClick={(event) => {
          if ((event.target as Element).closest('a') !== null) setMenuOpen(false);
        }}>
          <ul className="nav-main" aria-describedby="nav-hint">
            {order.map((target, index) => (
              <li key={target} className="reorderable" data-route={target} {...itemProps(index)}>
                {link(target)}
                <span className="grip" aria-hidden="true"><GripIcon /></span>
              </li>
            ))}
          </ul>
          <p id="nav-hint" className="visually-hidden">{t('dnd.hint')}</p>
          <button type="button" className="link-button nav-section" aria-expanded={adminOpen} aria-controls="nav-admin"
            onClick={() => setAdminOpen(!adminOpen)}>
            <ShieldIcon />{t('nav.admin')}<span className="nav-chevron"><ChevronIcon /></span>
          </button>
          <div id="nav-admin" hidden={!adminOpen}>
            {ADMIN_GROUPS.map((group) => {
              const entries = group.routes.filter((target) => admin.includes(target));
              if (entries.length === 0) return null;
              return (
                <div key={group.label} role="group" aria-label={t(group.label)}>
                  <p className="nav-subsection" aria-hidden="true">{t(group.label)}</p>
                  <ul>
                    {entries.map((target) => <li key={target}>{link(target)}</li>)}
                  </ul>
                </div>
              );
            })}
          </div>
        </nav>
        <p className="visually-hidden" aria-live="polite">{announcement}</p>
      </header>
      <div className="workspace">
        <div className="topbar">
          <QuickSearch />
          <AccountMenu who={who}><Preferences /></AccountMenu>
        </div>
        <main id="main" ref={main} tabIndex={-1} className={`page-${pageKind}`}>
          {!allowed(current) && <><h1 tabIndex={-1}>{t(PAGE_TITLE[current])}</h1><ProblemView problem={{ kind: 'forbidden', status: 403, code: null, correlationId: null }} /></>}
          {route.name === 'start' && <StartPage />}
          {route.name === 'projects' && <ProjectsPage />}
          {route.name === 'project' && <ProjectPage key={route.id} id={route.id} tab={route.tab} />}
          {route.name === 'ticket' && <TicketPage key={`${route.projectId}/${route.number}`} projectId={route.projectId} number={route.number} />}
          {route.name === 'search' && <SearchPage key="search" />}
          {route.name === 'searchArea' && <SearchPage key={`${routeKey}/${visit}`} area={route.area} q={route.q} />}
          {route.name === 'board' && <BoardPage />}
          {route.name === 'accounts' && allowed('accounts') && <AccountsPage />}
          {route.name === 'groups' && allowed('groups') && <GroupsPage />}
          {route.name === 'group' && allowed('groups') && <GroupPage key={route.id} id={route.id} />}
          {route.name === 'inbox' && <InboxPage />}
          {route.name === 'escalations' && <EscalationsPage />}
          {route.name === 'time' && <TimePage />}
          {route.name === 'wiki' && <WikiPage key="wiki" projectId={null} pageId={null} />}
          {route.name === 'wikiPage' && <WikiPage key={route.projectId} projectId={route.projectId} pageId={route.pageId} entry={{ language: route.language, published: route.published === true }} />}
          {route.name === 'requirements' && <RequirementsPage key="requirements" projectId={null} requirementId={null} />}
          {route.name === 'requirementPage' && (
            <RequirementsPage key={route.projectId} projectId={route.projectId} requirementId={route.requirementId} />
          )}
          {route.name === 'helpdesk' && allowed('helpdesk') && <HelpdeskPage />}
          {route.name === 'sla' && allowed('sla') && <SlaPage />}
          {route.name === 'jobs' && allowed('jobs') && <JobsPage />}
          {route.name === 'notifications' && allowed('notifications') && <NotificationsPage />}
          {route.name === 'operations' && allowed('operations') && <OperationsPage />}
          {route.name === 'tags' && allowed('tags') && <TagsPage />}
          {route.name === 'appearance' && <AppearancePage />}
          {route.name === 'git' && <GitPage />}
          {route.name === 'ai' && allowed('ai') && <AiPage />}
        </main>
        <footer>
          <p>{t('notice.footer')}</p>
        </footer>
      </div>
    </div>
  );
}
