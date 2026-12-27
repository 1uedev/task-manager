import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent, type ReactNode } from 'react';
import { searchAll, type SearchOverview } from '../api/product.ts';
import { useBrand } from '../brand/BrandProvider.tsx';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { hrefFor, navigateAsked, type Route } from './route.ts';
import { strip } from '../pages/visibleText.ts';
import { Marked } from '../pages/WikiSearch.tsx';

// Suggestions start with the second character, a moment after the last keystroke.
const MIN_LENGTH = 2;
const DELAY = 250;

interface Option {
  readonly id: string;
  readonly target: Route;
  readonly key: string;
  readonly title: ReactNode;
}

interface Group {
  readonly area: 'tickets' | 'projects' | 'wiki' | 'requirements';
  readonly label: string;
  readonly options: readonly Option[];
}

const AREA_LABEL: Record<Group['area'], MessageKey> = {
  tickets: 'search.area.tickets', projects: 'search.area.projects', wiki: 'search.area.wiki', requirements: 'search.area.requirements',
};

// The quick search at the top of the application (TASK-104, rule 2, and TASK-188). "/" outside a field moves the focus here.
// While typing it shows the first hits of each area as the search of the person returns them; the arrows choose one, Enter
// opens it and Escape closes the list. Only the answer to the latest text counts. Enter without a chosen hit asks the
// overview as before: a key that names exactly one object the person may read (PLAT-12, HELP ANF-17, a project key) opens it
// directly, anything else opens "Alle" with the text, without saying whether such an object exists. Opening asks first when
// the page holds unsaved input, and a change of the page while the answer is outstanding drops it (TASK-110).
export function QuickSearch() {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const [q, setQ] = useState('');
  const [busy, setBusy] = useState(false);
  const [found, setFound] = useState<SearchOverview | null>(null);
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(-1);
  const field = useRef<HTMLInputElement>(null);
  const list = useRef<HTMLDivElement>(null);
  const latest = useRef(0);
  const suggestion = useRef(0);
  const timer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);

  // Drops a planned or outstanding suggestion and closes the list.
  function close() {
    clearTimeout(timer.current);
    suggestion.current += 1;
    setOpen(false);
    setFound(null);
    setActive(-1);
  }

  function suggest(value: string) {
    close();
    const text = strip(value).slice(0, 200);
    if (text.length < MIN_LENGTH) return;
    const ticket = suggestion.current;
    timer.current = setTimeout(() => void searchAll(api, text, language).then((result) => {
      // A refused text (too many words) shows nothing here; Enter leads to the search page, which explains it.
      if (ticket !== suggestion.current || result.kind !== 'ok') return;
      setFound(result.data.value);
      setOpen(true);
    }), DELAY);
  }

  useEffect(() => {
    const onKey = (event: globalThis.KeyboardEvent) => {
      if (event.key !== '/' || event.ctrlKey || event.metaKey || event.altKey || event.defaultPrevented) return;
      const target = event.target as HTMLElement | null;
      if (target !== null && (target.isContentEditable || ['INPUT', 'TEXTAREA', 'SELECT'].includes(target.tagName))) return;
      event.preventDefault();
      field.current?.focus();
      field.current?.select();
    };
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, []);

  // The person went elsewhere while an answer was outstanding: it no longer decides where the application goes or what
  // the list shows.
  useEffect(() => {
    const onChange = () => {
      latest.current += 1;
      setBusy(false);
      close();
    };
    globalThis.addEventListener('hashchange', onChange);
    return () => {
      globalThis.removeEventListener('hashchange', onChange);
      clearTimeout(timer.current);
    };
  }, []);

  // Hits found in one language do not stay when the person switches to another.
  useEffect(() => close, [language]);

  const groups: Group[] = [];
  if (found !== null) {
    const add = (area: Group['area'], total: number, options: Option[]) => {
      if (options.length > 0) groups.push({ area, label: `${t(AREA_LABEL[area])} (${total})`, options });
    };
    if (found.tickets !== null) {
      add('tickets', found.tickets.total, found.tickets.items.map((hit) => ({
        id: hit.id, target: { name: 'ticket', projectId: hit.projectId, number: hit.number }, key: hit.key,
        title: hit.fields.title ?? t('field.hidden'),
      })));
    }
    if (found.projects !== null) {
      add('projects', found.projects.total, found.projects.items.map((hit) => ({
        id: hit.id, target: { name: 'project', id: hit.id, tab: 'tickets' }, key: hit.key, title: hit.name,
      })));
    }
    if (found.wiki !== null) {
      add('wiki', found.wiki.total, found.wiki.items.map((hit) => ({
        id: hit.id, target: { name: 'wikiPage', projectId: hit.projectId, pageId: hit.id, language: hit.language === 'en' ? 'en' : 'de',
          published: hit.stage === 'published' }, key: hit.projectKey, title: <Marked text={hit.title} marks={hit.titleMarks} />,
      })));
    }
    if (found.requirements !== null) {
      add('requirements', found.requirements.total, found.requirements.items.map((hit) => ({
        id: hit.id, target: { name: 'requirementPage', projectId: hit.projectId, requirementId: hit.id }, key: `${hit.projectKey} ${hit.key}`,
        title: hit.title === null ? t('search.requirements.titleHidden') : <Marked text={hit.title} marks={hit.titleMarks} />,
      })));
    }
  }
  const options = groups.flatMap((group) => group.options);
  const shown = open && found !== null;
  const chosen = shown && options[active] !== undefined ? active : -1;

  useEffect(() => {
    if (chosen >= 0) document.getElementById(`quick-option-${chosen}`)?.scrollIntoView({ block: 'nearest' });
  }, [chosen]);

  function go(target: Route) {
    clearTimeout(timer.current);
    suggestion.current += 1;
    // When the page holds unsaved input and the person stays, the text and the list stay.
    if (!navigateAsked(target)) return;
    close();
    setQ('');
  }

  function onKeyDown(event: KeyboardEvent) {
    if (event.nativeEvent.isComposing) return;
    if ((event.key === 'ArrowDown' || event.key === 'ArrowUp') && !shown) {
      if (strip(q).length >= MIN_LENGTH) {
        event.preventDefault();
        suggest(q);
      }
      return;
    }
    if (!shown) return;
    if (event.key === 'Escape') {
      // Closes the list only; the text stays for another Escape or for Enter.
      event.preventDefault();
      close();
    } else if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      if (options.length === 0) return;
      const step = event.key === 'ArrowDown' ? 1 : -1;
      // From the field the arrows enter the list at its first or last entry, and past an end they return to the field.
      setActive(chosen === -1 ? (step === 1 ? 0 : options.length - 1) : chosen + step >= options.length ? -1 : chosen + step);
    } else if (event.key === 'Enter' && chosen >= 0) {
      event.preventDefault();
      go(options[chosen]!.target);
    }
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    close();
    const text = strip(q).slice(0, 200);
    const ticket = ++latest.current;
    setBusy(true);
    const result = text === '' ? null : await searchAll(api, text, language);
    if (ticket !== latest.current) return;
    setBusy(false);
    const direct = result?.kind === 'ok' ? result.data.value.direct : null;
    let target: Route;
    if (direct === null) {
      target = { name: 'searchArea', area: 'all', q: text };
    } else if (direct.kind === 'ticket' && direct.number !== null) {
      target = { name: 'ticket', projectId: direct.projectId, number: direct.number };
    } else if (direct.kind === 'requirement') {
      target = { name: 'requirementPage', projectId: direct.projectId, requirementId: direct.id };
    } else {
      target = { name: 'project', id: direct.id, tab: 'tickets' };
    }
    // When the page holds unsaved input and the person stays, the text stays in the field.
    if (navigateAsked(target)) setQ('');
  }

  let index = 0;
  return (
    <form className="quick-search" role="search" aria-label={t('quickSearch.label')} onSubmit={(event) => void submit(event)}
      onBlur={(event) => {
        if (!event.currentTarget.contains(event.relatedTarget)) close();
      }}>
      <label className="visually-hidden" htmlFor="quick-search">{t('quickSearch.label')}</label>
      <input id="quick-search" ref={field} type="search" role="combobox" value={q} maxLength={200} placeholder={t('quickSearch.placeholder')}
        aria-describedby="quick-search-hint" aria-keyshortcuts="/" aria-busy={busy} autoComplete="off"
        aria-autocomplete="list" aria-expanded={shown && options.length > 0} aria-controls="quick-search-results"
        aria-activedescendant={chosen >= 0 ? `quick-option-${chosen}` : undefined}
        onKeyDown={onKeyDown}
        onChange={(event) => {
          setQ(event.target.value);
          suggest(event.target.value);
        }} />
      <span id="quick-search-hint" className="visually-hidden">{t('quickSearch.hint')}</span>
      <kbd aria-hidden="true">/</kbd>
      {/* The pointer must not take the focus from the field, or the list would close before the click arrives. */}
      <div className="quick-results" hidden={!shown} onMouseDown={(event) => event.preventDefault()}>
        <div id="quick-search-results" role="listbox" aria-label={t('quickSearch.results')} ref={list}>
          {groups.map((group) => (
            <div key={group.area} role="group" aria-label={group.label} data-testid={`quick-${group.area}`}>
              <div className="quick-group" role="presentation">{group.label}</div>
              {group.options.map((option) => {
                const at = index++;
                return (
                  <a key={option.id} id={`quick-option-${at}`} role="option" aria-selected={at === chosen} tabIndex={-1} href={hrefFor(option.target)}
                    onClick={(event) => {
                      if (event.ctrlKey || event.metaKey || event.shiftKey) return;
                      event.preventDefault();
                      go(option.target);
                    }}>
                    <span className="item-key">{option.key}</span>
                    <span className="item-title">{option.title}</span>
                  </a>
                );
              })}
            </div>
          ))}
        </div>
        {shown && options.length === 0 && <p className="quick-empty">{t('search.none')}</p>}
        <p className="quick-foot" aria-hidden="true">{t('quickSearch.foot')}</p>
      </div>
      <span className="visually-hidden" role="status">{shown ? t('quickSearch.count', { count: options.length }) : ''}</span>
    </form>
  );
}
