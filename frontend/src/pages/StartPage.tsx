import { useState, type ReactElement, type ReactNode } from 'react';
import {
  listProjects, listTimeEntries, listTimeProjects, readNewAnswers, readTicket, readTicketWork,
  type Result, type Ticket, type TicketWork, type TimeFilter, type WorkItem,
} from '../api/product.ts';
import { AlertIcon, ChecklistIcon, ClockIcon, FolderIcon, GripIcon, HourglassIcon, InboxIcon } from '../app/Icons.tsx';
import { formatMinutes } from '../app/duration.ts';
import { useLoad, type Loaded } from '../app/hooks.ts';
import { readRecentTickets, readStoredOrder, storeOrder, type RecentTicket } from '../app/preferences.ts';
import { hrefFor } from '../app/route.ts';
import { useSession } from '../app/session.tsx';
import { EmptyText, LoadedView } from '../app/ui.tsx';
import { useReorder } from '../app/useReorder.ts';
import { useBrand } from '../brand/BrandProvider.tsx';
import { formatDate, formatDateTime } from '../i18n/format.ts';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { today, weekOf } from './TimePage.tsx';

// The personal start page (TASK-183). Every card shows only what the person may read today: the server leaves out tickets,
// answers and times without the right for them, and nothing of it is kept in the browser except the identifiers of the
// recently opened tickets (app/preferences.ts).

const CARDS = ['assigned', 'risk', 'answers', 'recent', 'week', 'projects'] as const;
type CardId = (typeof CARDS)[number];
const CARD_TITLE: Record<CardId, MessageKey> = {
  assigned: 'start.assigned.title', risk: 'start.risk.title', answers: 'start.answers.title', recent: 'start.recent.title',
  week: 'start.week.title', projects: 'start.projects.title',
};
const CARD_ICON: Record<CardId, () => ReactElement> = {
  assigned: ChecklistIcon, risk: AlertIcon, answers: InboxIcon, recent: ClockIcon, week: HourglassIcon, projects: FolderIcon,
};
const SHOWN_ANSWERS = 5;
const SHOWN_RECENT = 5;

export function StartPage() {
  const { t } = useI18n();
  const { api } = useBrand();
  const { view } = useSession();
  const [projects, reloadProjects] = useLoad(() => listProjects(api), [api]);
  const [work, reloadWork] = useLoad(() => readTicketWork(api), [api]);
  const [timeProjects, reloadTime] = useLoad(() => listTimeProjects(api), [api]);
  const [cards, setCardsState] = useState<CardId[]>(() => readStoredOrder('cards', CARDS));
  const username = view.state === 'ready' ? view.session.username ?? '' : '';
  const who = view.state === 'ready' ? view.session.displayName ?? username : '';

  // Without a project with time rights the week has nothing to show, so its card stays away.
  const shown = cards.filter((id) => id !== 'week' || timeProjects.state !== 'ok' || timeProjects.value.length > 0);
  // A move among the shown cards keeps a hidden card at its place in the stored order.
  const setShown = (next: CardId[]) => {
    let index = 0;
    const all = cards.map((id) => (shown.includes(id) ? next[index++] ?? id : id));
    storeOrder('cards', all);
    setCardsState(all);
  };
  const { itemProps, announcement } = useReorder(shown, setShown, (id, position, count) =>
    t('dnd.position', { name: t(CARD_TITLE[id]), position, count }), 'horizontal');

  const projectKey = (id: string) => (projects.state === 'ok' ? projects.value.find((item) => item.id === id)?.key : undefined) ?? '';

  const content: Record<CardId, ReactNode> = {
    assigned: <WorkList loaded={work} retry={reloadWork} part="assigned" empty="start.assigned.empty" />,
    risk: <WorkList loaded={work} retry={reloadWork} part="atRisk" empty="start.risk.empty" />,
    answers: <Answers projectKey={projectKey} />,
    recent: <Recent username={username} />,
    week: (
      <LoadedView loaded={timeProjects} retry={reloadTime}>
        {() => <Week />}
      </LoadedView>
    ),
    projects: (
      <>
        <LoadedView loaded={projects} retry={reloadProjects}>
          {(items) => items.length === 0
            ? <EmptyText text={t('start.projects.empty')} /> : (
            <ul className="plain-list" data-testid="start-projects">
              {items.slice(0, 6).map((project) => (
                <li key={project.id}><a href={hrefFor({ name: 'project', id: project.id, tab: 'tickets' })}>{`${project.key} · ${project.name}`}</a></li>
              ))}
            </ul>
          )}
        </LoadedView>
        <p className="actions"><a className="button" href={hrefFor('projects')}>{t('start.projects.open')}</a></p>
      </>
    ),
  };

  return (
    <>
      <div className="hero">
        <h1 tabIndex={-1}>{who === '' ? t('start.title') : t('start.greeting', { name: who })}</h1>
        <p className="visually-hidden" id="cards-hint">{t('start.cards.hint')}</p>
      </div>
      <div className="card-grid">
        {shown.map((id, index) => {
          const Icon = CARD_ICON[id];
          return (
            <section key={id} aria-labelledby={`${id}-heading`} className="card reorderable" data-card={id} {...itemProps(index)}>
              <div className="card-head">
                <div className="card-icon" aria-hidden="true"><Icon /></div>
                {/* The handle is the keyboard stop of a card: Alt with the left or right arrow moves the card. */}
                <button type="button" className="card-grip" aria-label={t('dnd.handle', { name: t(CARD_TITLE[id]) })}
                  aria-describedby="cards-hint" title={t('dnd.hintHorizontal')}>
                  <GripIcon />
                </button>
              </div>
              <h2 id={`${id}-heading`}>{t(CARD_TITLE[id])}</h2>
              {content[id]}
            </section>
          );
        })}
      </div>
      <p className="visually-hidden" aria-live="polite">{announcement}</p>
    </>
  );
}

function WorkList({ loaded, retry, part, empty }: {
  readonly loaded: Loaded<TicketWork>;
  readonly retry: () => void;
  readonly part: 'assigned' | 'atRisk';
  readonly empty: MessageKey;
}) {
  const { t } = useI18n();
  return (
    <LoadedView loaded={loaded} retry={retry}>
      {(work) => work[part].length === 0
        ? <EmptyText text={t(empty)} /> : (
        <ul className="work-list" data-testid={`start-${part}`}>
          {work[part].map((item) => <WorkRow key={`${item.projectId}-${item.number}`} item={item} />)}
        </ul>
      )}
    </LoadedView>
  );
}

function WorkRow({ item }: { readonly item: WorkItem }) {
  const { t, language } = useI18n();
  return (
    <li data-number={item.number}>
      <a href={hrefFor({ name: 'ticket', projectId: item.projectId, number: item.number })}>{item.title === null ? item.key : `${item.key} · ${item.title}`}</a>
      <span className="work-meta">
        {item.status !== null && <span className="badge">{item.status}</span>}
        {item.due !== null && (
          <span className={item.overdue ? 'badge overdue' : 'badge'}>
            {t(item.overdue ? 'start.work.overdue' : 'start.work.due', { date: formatDateTime(item.due, language) })}
          </span>
        )}
      </span>
    </li>
  );
}

// The mails that joined a ticket of a project in which the person may reply and nobody marked as seen (TASK-067).
function Answers({ projectKey }: { readonly projectKey: (id: string) => string }) {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const [answers, reload] = useLoad(() => readNewAnswers(api), [api]);
  return (
    <LoadedView loaded={answers} retry={reload}>
      {(items) => items.length === 0
        ? <EmptyText text={t('start.answers.empty')} /> : (
        <>
          <ul className="work-list" data-testid="start-answers">
            {items.slice(0, SHOWN_ANSWERS).map((answer) => (
              <li key={answer.id}>
                <a href={hrefFor({ name: 'ticket', projectId: answer.projectId, number: answer.number })}>
                  {`${projectKey(answer.projectId) === '' ? '#' : `${projectKey(answer.projectId)}-`}${answer.number} · ${
                    answer.kind === 'post' ? t('inbox.postTitle') : answer.subject ?? t('inbox.noSubject')}`}</a>
                <span className="work-meta hint">{answer.kind === 'post' ? t('inbox.newPostAt', { date: formatDateTime(answer.receivedAt, language) })
                  : t('inbox.newAnswerFrom', { from: answer.fromName || answer.fromAddress || t('inbox.noSender'),
                    date: formatDateTime(answer.receivedAt, language) })}</span>
              </li>
            ))}
          </ul>
          <p className="actions"><a className="button" href={hrefFor('inbox')}>{t('start.answers.open')}</a></p>
        </>
      )}
    </LoadedView>
  );
}

// The recently opened tickets, read again with the rights of today; a ticket that is gone or no longer readable is left out.
function Recent({ username }: { readonly username: string }) {
  const { t } = useI18n();
  const { api } = useBrand();
  const [tickets, reload] = useLoad(() => readAll(readRecentTickets(username).slice(0, SHOWN_RECENT)), [api, username]);

  async function readAll(entries: readonly RecentTicket[]): Promise<Result<Ticket[]>> {
    const answers = await Promise.all(entries.map((entry) => readTicket(api, entry.projectId, entry.number)));
    const found: Ticket[] = [];
    for (const answer of answers) {
      if (answer.kind === 'ok') found.push(answer.data.value);
      else if (answer.problem.status !== 403 && answer.problem.status !== 404) return answer;
    }
    return { kind: 'ok', data: { value: found, etag: null } };
  }

  return (
    <LoadedView loaded={tickets} retry={reload}>
      {(items) => items.length === 0
        ? <EmptyText text={t('start.recent.empty')} /> : (
        <ul className="work-list" data-testid="start-recent">
          {items.map((ticket) => (
            <li key={ticket.id}>
              <a href={hrefFor({ name: 'ticket', projectId: ticket.projectId, number: ticket.number })}>
                {ticket.fields.title === undefined ? ticket.key : `${ticket.key} · ${ticket.fields.title}`}</a>
            </li>
          ))}
        </ul>
      )}
    </LoadedView>
  );
}

// The own bookings of the running week; the sums come from the server (TASK-092).
function Week() {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const days = weekOf(today());
  const filter: TimeFilter = { from: days[0] ?? today(), to: days[6] ?? today(), mine: true };
  const [entries, reload] = useLoad(() => listTimeEntries(api, filter), [api, filter.from, filter.to]);
  return (
    <LoadedView loaded={entries} retry={reload}>
      {(list) => (
        <>
          {list.totalMinutes === 0 ? <EmptyText text={t('start.week.empty')} /> : (
            <>
              <p data-testid="start-week-total" data-minutes={list.totalMinutes}>{t('start.week.total', { duration: formatMinutes(list.totalMinutes, language) })}</p>
              <ul className="work-list" data-testid="start-week">
                {days.map((day) => {
                  const sum = list.perDate.find((item) => item.date === day)?.minutes ?? 0;
                  return sum === 0 ? null : <li key={day}><span>{formatDate(day, language)}</span><span className="work-meta">{formatMinutes(sum, language)}</span></li>;
                })}
              </ul>
            </>
          )}
          <p className="actions"><a className="button" href={hrefFor('time')}>{t('start.week.open')}</a></p>
        </>
      )}
    </LoadedView>
  );
}
