import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import type { ProblemInfo } from '../api/problem.ts';
import type { Result, Versioned } from '../api/product.ts';
import { useI18n } from '../i18n/I18nProvider.tsx';
import { setNavigationGuard } from './route.ts';

export type Loaded<T> =
  | { readonly state: 'loading' }
  | { readonly state: 'problem'; readonly problem: ProblemInfo }
  | { readonly state: 'ok'; readonly value: T; readonly etag: string | null };

// What a load tells a watcher (TASK-144): `pending` while an answer of the current dependencies is outstanding, and `adopted`
// once a successful answer of the server became the shown state. A failed answer, an answer that a newer load or `replace`
// overtook, and `replace` itself adopt nothing.
export type LoadReport = { readonly pending: boolean; readonly adopted: boolean };

// Loads on mount and whenever a dependency changes; an older answer never replaces a newer one. A watcher learns about every
// load through `report`: the start already in the layout phase, so that it is known before any effect of the same render runs.
export function useLoad<T>(load: () => Promise<Result<T>>, deps: readonly unknown[], report?: (report: LoadReport) => void)
  : readonly [Loaded<T>, () => void, (next: Versioned<T>) => void] {
  const [state, setState] = useState<Loaded<T>>({ state: 'loading' });
  const [round, setRound] = useState(0);
  const latest = useRef(0);
  const watcher = useRef(report);
  watcher.current = report;
  useLayoutEffect(() => {
    watcher.current?.({ pending: true, adopted: false });
    return () => {
      // Dependencies changed or the part left the page: the answer of this load no longer counts.
      latest.current += 1;
      watcher.current?.({ pending: false, adopted: false });
    };
  }, [...deps, round]);
  useEffect(() => {
    const ticket = ++latest.current;
    setState((current) => (current.state === 'ok' ? current : { state: 'loading' }));
    void load().then((result) => {
      if (ticket !== latest.current) return;
      setState(result.kind === 'ok' ? { state: 'ok', value: result.data.value, etag: result.data.etag } : { state: 'problem', problem: result.problem });
      watcher.current?.({ pending: false, adopted: result.kind === 'ok' });
    });
  }, [...deps, round]);
  const reload = useCallback(() => setRound((value) => value + 1), []);
  const replace = useCallback((next: Versioned<T>) => {
    latest.current += 1;
    setState({ state: 'ok', value: next.value, etag: next.etag });
    watcher.current?.({ pending: false, adopted: false });
  }, []);
  return [state, reload, replace] as const;
}

// Several loads watched together (TASK-144): `state()` tells how many successful answers they adopted, whatever started the
// load, and whether none of them still waits for an answer. It reads the reports as they arrived, also before React rendered
// them, so that one render never sees a settled state with an outdated count. Every report that matters renders the owner again.
export type LoadWatchState = { readonly adopted: number; readonly settled: boolean };
export function useLoadWatch<K extends string>(names: readonly K[]): {
  readonly reports: Readonly<Record<K, (report: LoadReport) => void>>;
  readonly state: () => LoadWatchState;
} {
  const pending = useRef(new Map<K, boolean>());
  const adopted = useRef(0);
  const [, setReports] = useState(0);
  const reports = useMemo(() => Object.fromEntries(names.map((name) => [name, (report: LoadReport) => {
    pending.current.set(name, report.pending);
    if (report.adopted) adopted.current += 1;
    if (report.adopted || !report.pending) setReports((value) => value + 1);
  }])) as Record<K, (report: LoadReport) => void>, [names.join('\u0000')]);
  const state = useCallback(() => ({ adopted: adopted.current, settled: ![...pending.current.values()].some(Boolean) }), []);
  return { reports, state };
}

// A bar that stays at the lower edge tells its height to the style sheet, so that the browser keeps a focused control clear of
// it (review of waves 2 and 3, F2; wave 4, F2). Returns the reference of the bar.
export function useBarHeight(property: string): (bar: HTMLElement | null) => void {
  const [bar, setBar] = useState<HTMLElement | null>(null);
  useEffect(() => {
    if (bar === null) return;
    const root = document.documentElement;
    const measure = () => root.style.setProperty(property, `${bar.offsetHeight}px`);
    measure();
    const observer = new ResizeObserver(measure);
    observer.observe(bar);
    return () => {
      observer.disconnect();
      root.style.removeProperty(property);
    };
  }, [bar, property]);
  return setBar;
}

// Unsaved input: leaving the page or the browser tab asks first, in the language of the interface.
export function useUnsavedGuard(dirty: boolean): void {
  const { t } = useI18n();
  useEffect(() => {
    if (!dirty) return;
    const message = t('unsaved.confirm');
    const beforeUnload = (event: BeforeUnloadEvent) => {
      event.preventDefault();
    };
    globalThis.addEventListener('beforeunload', beforeUnload);
    setNavigationGuard(() => globalThis.confirm(message));
    return () => {
      globalThis.removeEventListener('beforeunload', beforeUnload);
      setNavigationGuard(null);
    };
  }, [dirty, t]);
}
