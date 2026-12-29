import { useRef, useState, type FormEvent } from 'react';
import {
  addTicketRelation, linkTicketPage, readTicketRelations, readWikiTree, removeTicketRelation, searchTickets, unlinkTicketPage,
  type Project, type RelationDirection, type Ticket, type TicketHit,
} from '../api/product.ts';
import { hrefFor } from '../app/route.ts';
import { useLoad } from '../app/hooks.ts';
import { EmptyText, NoticeView, SelectField, TextField, useProblemText, type Notice } from '../app/ui.tsx';
import { useBrand } from '../brand/BrandProvider.tsx';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { strip } from './visibleText.ts';

export const DIRECTIONS: readonly RelationDirection[] = ['related', 'blocks', 'blocked_by', 'duplicate_of', 'has_duplicate'];

// The answer of every change of relations.
type ChangeAnswer = ReturnType<typeof addTicketRelation>;

const PROBLEMS: Readonly<Record<string, MessageKey>> = {
  'relation.exists': 'relations.error.exists',
  'relation.too_many': 'relations.error.tooMany',
  'relation.cycle': 'relations.error.cycle',
  'relation.has_original': 'relations.error.hasOriginal',
  'relation.not_found': 'relations.error.notFound',
  'relation.busy': 'relations.error.busy',
  'auth.forbidden': 'relations.error.forbidden',
};

// The violations of a refused request that have a text of their own.
const VIOLATIONS: Readonly<Record<string, MessageKey>> = {
  'ticketId.unknown': 'relations.error.unknown',
  'ticketId.self': 'relations.error.self',
  'pageId.unknown': 'relations.error.page',
};

// The field "Beziehungen" of a ticket (TASK-193): the tickets it is related to, blocks, is blocked by or is a duplicate of, and
// the wiki pages of its project. The server decides what is shown: a ticket the person may not read is not listed or counted,
// a page without wiki.read appears without a title. Without the read rule of the field the panel is not shown at all. A change
// leaves the version of both tickets alone; only the histories change.
export function TicketRelations({ project, ticket, round, onChanged }: {
  readonly project: Project;
  readonly ticket: Ticket;
  readonly round: number;
  readonly onChanged: () => void;
}) {
  const { t, language: ui } = useI18n();
  const language = ui === 'en' ? 'en' : 'de';
  const { api } = useBrand();
  const problemText = useProblemText();
  const [view, reload] = useLoad(() => readTicketRelations(api, project.id, ticket.number, language), [api, project.id, ticket.number, language, round]);
  const [pages] = useLoad(() => readWikiTree(api, project.id, language), [api, project.id, language, round]);
  const [kind, setKind] = useState<RelationDirection>('related');
  const [query, setQuery] = useState('');
  const [found, setFound] = useState<readonly TicketHit[] | null>(null);
  const [page, setPage] = useState('');
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState<Notice | null>(null);
  // Only the answer of the latest search counts.
  const search = useRef(0);

  if (view.state !== 'ok' || !view.value.read) return null;
  const value = view.value;
  const linkedPages = new Set(value.pages.map((item) => item.pageId));
  const choices = pages.state === 'ok' ? pages.value.pages.filter((item) => item.published && !item.archived && !linkedPages.has(item.id)) : [];

  const refusal = (problem: Parameters<typeof problemText>[0]) => {
    const violation = (problem.violations ?? []).map((code) => VIOLATIONS[code]).find((key) => key !== undefined);
    return violation !== undefined ? t(violation) : problemText(problem, PROBLEMS);
  };

  async function find(event: FormEvent) {
    event.preventDefault();
    const request = ++search.current;
    const text = strip(query);
    const result = await searchTickets(api, text === '' ? { limit: 10 } : { q: text, limit: 10 });
    if (request !== search.current) return;
    if (result.kind !== 'ok') return setNotice({ kind: 'info', text: problemText(result.problem, PROBLEMS) });
    setFound(result.data.value.items.filter((item) => item.id !== ticket.id));
  }

  async function act(call: () => ChangeAnswer, success: MessageKey) {
    setBusy(true);
    setNotice(null);
    const result = await call();
    setBusy(false);
    reload();
    if (result.kind !== 'ok') return setNotice({ kind: 'info', text: refusal(result.problem) });
    setNotice({ kind: 'success', text: t(success) });
    onChanged();
  }

  return (
    <section aria-labelledby="ticket-relations" className="panel" data-testid="ticket-relations">
      <h2 id="ticket-relations">{t('relations.title')}</h2>
      {value.blocked > 0 && (
        <p className="badge overdue" data-testid="ticket-blocked">
          {value.blocked === 1 ? t('relations.blockedOne') : t('relations.blockedMany', { count: value.blocked })}
        </p>
      )}
      <NoticeView notice={notice} />
      {value.relations.length === 0 ? <EmptyText text={t('relations.empty')} /> : (
        <ul className="list" data-testid="ticket-relation-list">
          {value.relations.map((item) => (
            <li key={item.id} data-testid="ticket-relation" data-direction={item.direction} data-key={item.ticket.key}>
              <span className="label-small">{t(`relations.direction.${item.direction}`)}</span>{' '}
              <a href={hrefFor({ name: 'ticket', projectId: item.ticket.projectId, number: item.ticket.number })}>{item.ticket.key}</a>{' '}
              {item.ticket.title ?? <span className="hint">{t('relations.titleHidden')}</span>}
              {item.ticket.statusName != null && <span className="hint"> · {item.ticket.statusName}</span>}
              {item.ticket.done && <span className="badge" data-testid="ticket-relation-done"> {t('relations.done')}</span>}
              {value.edit && (
                <>
                  {' '}
                  <button type="button" className="secondary danger" disabled={busy} data-testid="ticket-relation-remove"
                    aria-label={t('relations.unlinkAria', { key: item.ticket.key })}
                    onClick={() => void act(() => removeTicketRelation(api, project.id, ticket.number, item.id, language), 'relations.unlinked')}>
                    {t('relations.unlink')}
                  </button>
                </>
              )}
            </li>
          ))}
        </ul>
      )}
      {value.edit && (
        <form className="stack" onSubmit={(event) => void find(event)} data-testid="ticket-relation-search">
          <SelectField label={t('relations.kind')} value={kind} onChange={(next) => setKind(next as RelationDirection)} disabled={busy}
            options={DIRECTIONS.map((direction) => ({ value: direction, label: t(`relations.direction.${direction}`) }))} />
          <TextField label={t('relations.search')} value={query} onChange={setQuery} maxLength={200} hint={t('relations.searchHint')} />
          <div className="actions"><button type="submit" className="secondary">{t('relations.searchSubmit')}</button></div>
          {found !== null && (found.length === 0
            ? <p className="hint">{t('relations.noResults')}</p> : (
            <ul className="list" data-testid="ticket-relation-results">
              {found.map((hit) => (
                <li key={hit.id} data-key={hit.key}>
                  {hit.key} {hit.fields.title ?? ''}{' '}
                  <button type="button" disabled={busy} aria-label={t('relations.linkAria', { key: hit.key })}
                    onClick={() => void act(() => addTicketRelation(api, project.id, ticket.number, kind, hit.id, language), 'relations.linked')}>
                    {t('relations.link')}
                  </button>
                </li>
              ))}
            </ul>
          ))}
        </form>
      )}
      <h3>{t('relations.pages')}</h3>
      {value.pages.length === 0 ? <EmptyText text={t('relations.pagesEmpty')} /> : (
        <ul className="list" data-testid="ticket-page-links">
          {value.pages.map((link) => (
            <li key={link.pageId} data-testid="ticket-page-link" data-available={link.available ? 'true' : 'false'} data-archived={link.archived ? 'true' : 'false'}>
              {link.title != null
                ? <a href={hrefFor({ name: 'wikiPage', projectId: project.id, pageId: link.pageId })}>{link.title}</a>
                : <span className="hint">{t('relations.pageUnavailable')}</span>}
              {link.archived && <span className="badge" data-testid="ticket-page-archived"> {t('relations.pageArchived')}</span>}
              {value.edit && (
                <>
                  {' '}
                  <button type="button" className="secondary danger" disabled={busy} data-testid="ticket-page-unlink"
                    aria-label={t('relations.unlinkAria', { key: link.title ?? t('relations.pageUnavailable') })}
                    onClick={() => void act(() => unlinkTicketPage(api, project.id, ticket.number, link.pageId, language), 'relations.unlinked')}>
                    {t('relations.unlink')}
                  </button>
                </>
              )}
            </li>
          ))}
        </ul>
      )}
      {value.edit && pages.state === 'ok' && (choices.length === 0 ? <p className="hint">{t('relations.noPages')}</p> : (
        <form className="inline-form" onSubmit={(event) => { event.preventDefault(); void act(() => linkTicketPage(api, project.id, ticket.number, page, language), 'relations.linked').then(() => setPage('')); }}
          data-testid="ticket-page-link-form">
          <SelectField label={t('relations.page')} value={page} onChange={setPage} disabled={busy}
            options={[{ value: '', label: t('relations.pageChoose') }, ...choices.map((item) => ({ value: item.id, label: item.title }))]} />
          <div className="actions"><button type="submit" disabled={busy || page === ''}>{t('relations.linkPage')}</button></div>
        </form>
      ))}
    </section>
  );
}
