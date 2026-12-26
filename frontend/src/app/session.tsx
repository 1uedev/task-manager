import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { onForbidden, onSessionLost, readSession, type SessionState } from '../api/client.ts';
import { logout as endSession, readDirectory, type DirectoryEntry } from '../api/product.ts';
import { useBrand } from '../brand/BrandProvider.tsx';
import { useI18n } from '../i18n/I18nProvider.tsx';
import { clearRecentTickets } from './preferences.ts';

// The login of this browser as the server reports it. The interface never decides on its own that someone is logged in:
// every state comes from GET /session, and a 401 on any other call returns to the login.
export type SessionView =
  | { readonly state: 'loading' }
  | { readonly state: 'offline' }
  | { readonly state: 'anonymous'; readonly reason: 'none' | 'expired' | 'loggedOut' }
  | { readonly state: 'pending'; readonly session: SessionState }
  | { readonly state: 'ready'; readonly session: SessionState };

// What a person must still take with them after the server ended their session as part of a change to their own account: the
// one time password of the converted account, shown exactly once. It lives only here, in memory, above every page.
export interface Handover {
  readonly username: string;
  readonly oneTimePassword: string;
  readonly expiresAt: string;
}

interface SessionContext {
  readonly view: SessionView;
  readonly handover: Handover | null;
  hold(handover: Handover): void;
  release(): void;
  refresh(): Promise<void>;
  signOut(): Promise<void>;
  // Names of the accounts for showing who is a member, assigned or changed something; empty until loaded.
  readonly directory: ReadonlyMap<string, DirectoryEntry>;
  readonly reloadDirectory: () => void;
  readonly has: (right: string) => boolean;
}

const Context = createContext<SessionContext | null>(null);

export function SessionProvider({ children }: { readonly children: ReactNode }) {
  const { api, reload } = useBrand();
  const [view, setView] = useState<SessionView>({ state: 'loading' });
  const [directory, setDirectory] = useState<ReadonlyMap<string, DirectoryEntry>>(new Map());
  const [directoryRound, setDirectoryRound] = useState(0);
  const [handover, setHandover] = useState<Handover | null>(null);

  const refresh = useCallback(async () => {
    const result = await readSession(api);
    if (result.kind !== 'ok') return setView({ state: 'offline' });
    const session = result.data;
    if (!session.authenticated) return setView((current) => ({ state: 'anonymous', reason: current.state === 'anonymous' ? current.reason : 'none' }));
    setView(session.full ? { state: 'ready', session } : { state: 'pending', session });
  }, [api]);

  useEffect(() => {
    void refresh();
    const stopLost = onSessionLost(() => {
      // An ended session leaves nothing of the person in this browser either (review of waves 2 and 3, H6).
      clearRecentTickets();
      setView({ state: 'anonymous', reason: 'expired' });
    });
    // A refusal means the rights may have changed; the navigation and every offered action follow the fresh state.
    const stopForbidden = onForbidden(() => void refresh());
    return () => {
      stopLost();
      stopForbidden();
    };
  }, [refresh]);

  // The company appearance needs a complete login; it is loaded again whenever the login changes.
  const ready = view.state === 'ready';
  // A portal account may not read the account directory of the staff (TASK-075); it never needs names of other accounts.
  const portal = view.state === 'ready' && view.session.portal;
  useEffect(() => {
    reload();
  }, [ready, reload]);

  useEffect(() => {
    if (!ready || portal) {
      setDirectory(new Map());
      return;
    }
    const abort = new AbortController();
    void readDirectory(api).then((result) => {
      if (!abort.signal.aborted && result.kind === 'ok') setDirectory(new Map(result.data.value.map((entry) => [entry.id, entry])));
    });
    return () => abort.abort();
  }, [api, ready, portal, directoryRound]);

  // Logging out also removes the CSRF cookie. GET /session issues a new one for the anonymous session before the login
  // form is shown again, whatever stage the login had reached; otherwise the next login would be refused.
  const signOut = useCallback(async () => {
    // The recently opened tickets belong to this person only (TASK-183).
    clearRecentTickets();
    await endSession(api);
    await readSession(api);
    setView({ state: 'anonymous', reason: 'loggedOut' });
  }, [api]);

  const hold = useCallback((next: Handover) => setHandover(next), []);
  const release = useCallback(() => setHandover(null), []);

  const value = useMemo<SessionContext>(() => ({
    view,
    handover,
    hold,
    release,
    refresh,
    signOut,
    directory,
    reloadDirectory: () => setDirectoryRound((round) => round + 1),
    has: (right) => view.state === 'ready' && view.session.rights.includes(right),
  }), [view, handover, hold, release, refresh, signOut, directory]);
  return <Context.Provider value={value}>{children}</Context.Provider>;
}

export function useSession(): SessionContext {
  const value = useContext(Context);
  if (!value) throw new Error('SessionProvider is missing');
  return value;
}

// The name to show for an account: the display name, else the login name, else a shortened identifier.
// The fixed actor of tickets the mail intake opened without a person (TASK-057).
export const MAIL_INTAKE = '00000000-0000-0000-0000-00004d41494c';

// Whether an account may be chosen as assignee or for a person field: never a portal account (TASK-078, F5). An account the
// directory does not know stays choosable; the server checks the choice anyway.
export function useChoosable(): (id: string) => boolean {
  const { directory } = useSession();
  return useCallback((id) => directory.get(id)?.kind !== 'portal', [directory]);
}

export function useAccountName(): (id: string | null | undefined) => string {
  const { directory } = useSession();
  const { t } = useI18n();
  return useCallback((id) => {
    if (!id) return '';
    if (id === MAIL_INTAKE) return t('helpdesk.intakeActor');
    const entry = directory.get(id);
    return entry ? entry.displayName ?? entry.username : id.slice(0, 8);
  }, [directory, t]);
}
