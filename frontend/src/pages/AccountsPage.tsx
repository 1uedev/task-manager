import { useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react';
import type { ProblemInfo } from '../api/problem.ts';
import {
  ACCOUNT_AUDIT_PAGE, changeAccountEmail, clearLoginDelay, convertAccountToLocal, createAccount, deactivateAccount, listAccounts, reactivateAccount, readAccountAudit, renameAccount, resetPassword,
  type Account, type AccountAuditEntry, type IssuedAccount,
} from '../api/product.ts';
import { useBrand } from '../brand/BrandProvider.tsx';
import { useLoad, useUnsavedGuard } from '../app/hooks.ts';
import { useSession } from '../app/session.tsx';
import { ConfirmDialog, Modal } from '../app/dialog.tsx';
import { RowMenu, type MenuItem } from '../app/menu.tsx';
import { SortHeader, useSort } from '../app/sort.tsx';
import { EmptyText, LoadedView, NoticeView, PageHead, TextField, useProblemText, type Notice } from '../app/ui.tsx';
import { de } from '../i18n/de.ts';
import { LdapPanel } from './LdapPanel.tsx';
import { PortalAccountsPanel } from './PortalAccountsPanel.tsx';
import { formatDateTime } from '../i18n/format.ts';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { javaTrim } from './visibleText.ts';

export const ACCOUNTS_RIGHT = 'accounts.manage';
const USERNAME = /^[a-z0-9][a-z0-9._@+-]{2,63}$/;
const NONE: readonly Account[] = [];

// Local accounts, created by an administrator with a one time password that is shown exactly once, and the accounts that
// came from the LDAP directory at their first sign in (TASK-046). The latter have neither a password here nor a name to change.
export function AccountsPage() {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const { reloadDirectory, view, hold } = useSession();
  const ownName = view.state === 'ready' ? view.session.username : null;
  const text = useProblemText();
  const [accounts, reload, replace] = useLoad(() => listAccounts(api), [api]);
  const [username, setUsername] = useState('');
  const [displayName, setDisplayName] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [issued, setIssued] = useState<IssuedAccount | null>(null);
  // Counts changes made outside the list that belong in the log, such as the LDAP connection.
  const [auditTick, setAuditTick] = useState(0);
  const [notice, setNotice] = useState<Notice | null>(null);
  // The account whose display name is being changed, with the text typed so far.
  const [editing, setEditing] = useState<{ readonly id: string; readonly value: string } | null>(null);
  // The account whose mail address for the notifications is being changed, with the text typed so far (TASK-194).
  const [editingEmail, setEditingEmail] = useState<{ readonly id: string; readonly value: string; readonly error: string | null } | null>(null);
  const emailField = useRef<HTMLInputElement>(null);
  const editingEmailId = editingEmail?.id ?? null;
  useEffect(() => {
    if (editingEmailId !== null) emailField.current?.focus();
  }, [editingEmailId]);
  // The directory account whose conversion to a local account waits for the confirmation.
  const [converting, setConverting] = useState<string | null>(null);
  // Whether the dialog for a new account is open.
  const [creating, setCreating] = useState(false);
  // Counts the dialogs: an answer that arrives after its dialog was closed changes nothing in a later one.
  const createRound = useRef(0);
  const usernameField = useRef<HTMLInputElement>(null);
  const renameField = useRef<HTMLInputElement>(null);
  const editingId = editing?.id ?? null;
  useEffect(() => {
    if (editingId !== null) renameField.current?.focus();
  }, [editingId]);
  // Leaving with input asks first; a successful creation empties the form and so releases the guard.
  useUnsavedGuard(username !== '' || displayName !== '' || editing !== null || editingEmail !== null);

  async function submit(event: FormEvent) {
    event.preventDefault();
    const name = javaTrim(username).toLowerCase();
    const refuse = (message: string) => {
      setError(message);
      usernameField.current?.focus();
    };
    if (!USERNAME.test(name)) return refuse(t('accounts.error.username'));
    setError(null);
    const round = createRound.current;
    const result = await createAccount(api, name, javaTrim(displayName) === '' ? null : javaTrim(displayName));
    const stillOpen = round === createRound.current;
    if (result.kind !== 'ok') {
      if (stillOpen) return refuse(text(result.problem, { 'account.username_taken': 'accounts.error.taken', 'request.invalid': 'accounts.error.username' }));
      // The dialog was cancelled meanwhile; the refusal of the dropped input concerns nobody.
      return;
    }
    // A created account keeps its one time password on the page, also when its dialog was closed meanwhile.
    if (stillOpen) closeCreate();
    setIssued(result.data.value);
    reloadDirectory();
    reload();
  }

  // Cancelling the dialog, by its button or by Escape, drops the input.
  function closeCreate() {
    createRound.current += 1;
    setCreating(false);
    setUsername('');
    setDisplayName('');
    setError(null);
  }

  async function rename(account: Account, value: string, list: readonly Account[]) {
    setNotice(null);
    const result = await renameAccount(api, account.id, javaTrim(value) === '' ? null : javaTrim(value));
    if (result.kind !== 'ok') return setNotice({ kind: 'info', text: text(result.problem, { 'request.invalid': 'accounts.error.displayName' }) });
    replace({ value: list.map((item) => (item.id === account.id ? result.data.value : item)), etag: null });
    setEditing(null);
    reloadDirectory();
    setNotice({ kind: 'success', text: t('accounts.renamed', { name: account.username }) });
  }

  async function changeEmail(account: Account, value: string, list: readonly Account[]) {
    setNotice(null);
    const address = javaTrim(value);
    const result = await changeAccountEmail(api, account.id, address === '' ? null : address);
    if (result.kind !== 'ok') {
      const message = text(result.problem, { 'request.invalid': 'accounts.error.email' });
      setEditingEmail((current) => (current?.id === account.id ? { ...current, error: message } : current));
      return emailField.current?.focus();
    }
    replace({ value: list.map((item) => (item.id === account.id ? result.data.value : item)), etag: null });
    setEditingEmail(null);
    setNotice({ kind: 'success', text: t('accounts.emailSaved', { name: account.username }) });
  }

  async function convert(account: Account, list: readonly Account[]) {
    setNotice(null);
    setIssued(null);
    setConverting(null);
    const result = await convertAccountToLocal(api, account.id);
    if (result.kind !== 'ok') return setNotice({ kind: 'info', text: text(result.problem, { 'account.already_local': 'accounts.error.alreadyLocal' }) });
    if (account.username === ownName) {
      // The server ended the session of this very request. The page is left for a screen above all pages that keeps the one
      // time password until the person goes to the login, so no late answer and no action here can take it away.
      hold({ username: account.username, oneTimePassword: result.data.value.oneTimePassword, expiresAt: result.data.value.oneTimePasswordExpiresAt });
      return;
    }
    replace({ value: list.map((item) => (item.id === account.id ? result.data.value.account : item)), etag: null });
    setIssued(result.data.value);
    reloadDirectory();
    reload();
  }

  async function endDelay(account: Account, list: readonly Account[]) {
    setNotice(null);
    const result = await clearLoginDelay(api, account.id);
    if (result.kind !== 'ok') return setNotice({ kind: 'problem', problem: result.problem });
    replace({ value: list.map((item) => (item.id === account.id ? result.data.value : item)), etag: null });
    setNotice({ kind: 'success', text: t('accounts.delayCleared', { name: account.username }) });
  }

  // The state of an account as short marks (TASK-190), including what became of the one time password without ever showing it.
  const stateMarks = (account: Account): readonly StateMark[] => {
    if (!account.active) return [{ text: t('accounts.inactive'), tone: 'neutral' }];
    const marks: StateMark[] = account.kind === 'portal' ? [{ text: t('accounts.portal'), tone: 'neutral' }] : [];
    const delayed: StateMark[] = account.loginDelayedUntil
      ? [{ text: t('accounts.delayed', { date: formatDateTime(account.loginDelayedUntil, language) }), tone: 'danger' }]
      : [];
    if (account.authKind === 'ldap') return [...marks, { text: t('accounts.fromDirectory'), tone: '' }, ...delayed];
    const expires = account.oneTimePasswordExpiresAt;
    if (account.oneTimePasswordState === 'open') marks.push({ text: t('accounts.oneTimeOpen', { date: expires ? formatDateTime(expires, language) : '' }), tone: 'warning' });
    else if (account.oneTimePasswordState === 'expired') marks.push({ text: t('accounts.oneTimeExpired'), tone: 'danger' });
    else if (account.oneTimePasswordState === 'used') marks.push({ text: t('accounts.oneTimeUsed'), tone: 'warning' });
    else marks.push({ text: t('accounts.active'), tone: '' });
    return [...marks, ...delayed];
  };

  async function act(account: Account, action: 'deactivate' | 'reactivate' | 'reset', list: readonly Account[]) {
    setNotice(null);
    setIssued(null);
    if (action === 'reset') {
      const result = await resetPassword(api, account.id);
      if (result.kind === 'ok') return setIssued(result.data.value);
      return setNotice({ kind: 'problem', problem: result.problem });
    }
    const result = action === 'deactivate' ? await deactivateAccount(api, account.id) : await reactivateAccount(api, account.id);
    if (result.kind !== 'ok') {
      return setNotice({ kind: 'info', text: text(result.problem, { 'account.last_administrator': 'accounts.error.lastAdministrator' }) });
    }
    replace({ value: list.map((item) => (item.id === account.id ? result.data.value : item)), etag: null });
    reloadDirectory();
    setNotice({ kind: 'success', text: t(action === 'deactivate' ? 'accounts.deactivated' : 'accounts.reactivated', { name: account.username }) });
  }

  const convertingAccount = accounts.state === 'ok' ? accounts.value.find((account) => account.id === converting) : undefined;

  // The actions of one row. A directory account has no password and no name of its own here.
  const actions = (account: Account, list: readonly Account[]): MenuItem[] => {
    const name = { name: account.username };
    const items: MenuItem[] = [];
    if (editing?.id !== account.id && account.authKind !== 'ldap') {
      items.push({ key: 'rename', label: t('accounts.rename', name), onSelect: () => setEditing({ id: account.id, value: account.displayName ?? '' }) });
    }
    if (editingEmail?.id !== account.id && account.kind !== 'portal') {
      items.push({ key: 'email', label: t('accounts.emailChange', name), onSelect: () => setEditingEmail({ id: account.id, value: account.email ?? '', error: null }) });
    }
    if (account.loginDelayedUntil) items.push({ key: 'delay', label: t('accounts.clearDelay', name), onSelect: () => void endDelay(account, list) });
    if (account.authKind !== 'ldap') items.push({ key: 'reset', label: t('accounts.reset', name), onSelect: () => void act(account, 'reset', list) });
    if (account.authKind === 'ldap') items.push({ key: 'convert', label: t('accounts.convert', name), onSelect: () => setConverting(account.id) });
    items.push(account.active
      ? { key: 'deactivate', label: t('accounts.deactivate', name), destructive: true, onSelect: () => void act(account, 'deactivate', list) }
      : { key: 'reactivate', label: t('accounts.reactivate', name), onSelect: () => void act(account, 'reactivate', list) });
    return items;
  };

  return (
    <>
      <PageHead title={t('accounts.title')} intro={t('accounts.intro')}>
        <button type="button" onClick={() => setCreating(true)}>{t('accounts.create')}</button>
      </PageHead>
      {issued !== null && (
        <div role="status" className="success one-time" data-testid="one-time">
          <p>{t('accounts.issued', { name: issued.account.username })}</p>
          <p className="secret"><code>{issued.oneTimePassword}</code></p>
          <p className="hint">{t('accounts.issuedHint', { date: formatDateTime(issued.oneTimePasswordExpiresAt, language) })}</p>
        </div>
      )}
      {creating && (
        <Modal title={t('accounts.create')} onCancel={closeCreate} testId="account-create">
          <form onSubmit={(event) => void submit(event)} noValidate>
            <TextField label={t('accounts.username')} hint={t('accounts.usernameHint')} value={username} onChange={setUsername} required maxLength={64}
              autoComplete="off" error={error} inputRef={usernameField} />
            <TextField label={t('accounts.displayName')} value={displayName} onChange={setDisplayName} maxLength={100} autoComplete="off" />
            <p className="modal-actions">
              <button type="button" className="secondary" onClick={closeCreate}>{t('dialog.cancel')}</button>
              <button type="submit">{t('accounts.createSubmit')}</button>
            </p>
          </form>
        </Modal>
      )}
      <LdapPanel onChanged={() => setAuditTick((tick) => tick + 1)} />
      <PortalAccountsPanel onChanged={() => { reload(); reloadDirectory(); setAuditTick((tick) => tick + 1); }} />
      <NoticeView notice={notice} />
      <LoadedView loaded={accounts} retry={reload}>
        {(list) => (
          <AccountTable list={list} stateMarks={stateMarks} actions={(account) => actions(account, list)} editor={(account) => editing?.id === account.id ? (
            <form className="inline-form" onSubmit={(event) => {
              event.preventDefault();
              void rename(account, editing.value, list);
            }}>
              <TextField label={t('accounts.displayNameOf', { name: account.username })} value={editing.value} maxLength={100} inputRef={renameField}
                onChange={(value) => setEditing({ id: account.id, value })} />
              <button type="submit" className="secondary">{t('settings.save')}</button>
              <button type="button" className="tertiary" onClick={() => setEditing(null)}>{t('accounts.cancel')}</button>
            </form>
          ) : null} emailEditor={(account) => editingEmail?.id === account.id ? (
            <form className="inline-form" onSubmit={(event) => {
              event.preventDefault();
              void changeEmail(account, editingEmail.value, list);
            }}>
              <TextField label={t('accounts.emailOf', { name: account.username })} hint={t('accounts.emailHint')} value={editingEmail.value} maxLength={254}
                inputRef={emailField} error={editingEmail.error} autoComplete="off"
                onChange={(value) => setEditingEmail({ id: account.id, value, error: null })} />
              <button type="submit" className="secondary">{t('settings.save')}</button>
              <button type="button" className="tertiary" onClick={() => setEditingEmail(null)}>{t('accounts.cancel')}</button>
            </form>
          ) : null} />
        )}
      </LoadedView>
      {convertingAccount !== undefined && accounts.state === 'ok' && (
        <ConfirmDialog title={t('accounts.convertAsk', { name: convertingAccount.username })} destructive
          confirmLabel={t('accounts.convertConfirm', { name: convertingAccount.username })}
          onCancel={() => setConverting(null)} onConfirm={() => void convert(convertingAccount, accounts.value)}>
          <p>{t(convertingAccount.username === ownName ? 'accounts.convertSelfWarning' : 'accounts.convertWarning', { name: convertingAccount.username })}</p>
        </ConfirmDialog>
      )}
      <AccountAudit accounts={accounts.state === 'ok' ? accounts.value : NONE} refresh={auditTick} />
    </>
  );
}

// The account list: one line per account, sortable by name, display name and state, the actions in a menu per row (TASK-180).
interface StateMark {
  readonly text: string;
  readonly tone: '' | 'neutral' | 'warning' | 'danger';
}

function AccountTable({ list, stateMarks, actions, editor, emailEditor }: {
  readonly list: readonly Account[];
  readonly stateMarks: (account: Account) => readonly StateMark[];
  readonly actions: (account: Account) => readonly MenuItem[];
  /** The form that takes the place of the display name of the account being edited. */
  readonly editor: (account: Account) => ReactNode;
  /** The form that takes the place of the mail address of the account being edited. */
  readonly emailEditor: (account: Account) => ReactNode;
}) {
  const { t } = useI18n();
  const { sorted, sort, toggle } = useSort<Account, 'username' | 'displayName' | 'email' | 'state'>(list, {
    username: (account) => account.username,
    displayName: (account) => account.displayName ?? '',
    email: (account) => account.email ?? '',
    state: (account) => stateMarks(account).map((mark) => mark.text).join(' '),
  });
  return (
    <div className="data-table">
      <table data-testid="account-table">
        <thead>
          <tr>
            <SortHeader column="username" sort={sort} onToggle={toggle}>{t('accounts.username')}</SortHeader>
            <SortHeader column="displayName" sort={sort} onToggle={toggle}>{t('accounts.displayName')}</SortHeader>
            <SortHeader column="email" sort={sort} onToggle={toggle}>{t('accounts.email')}</SortHeader>
            <SortHeader column="state" sort={sort} onToggle={toggle}>{t('accounts.state')}</SortHeader>
            <th scope="col" className="menu-cell"><span className="visually-hidden">{t('accounts.actions')}</span></th>
          </tr>
        </thead>
        <tbody>
          {sorted.map((account) => (
            <tr key={account.id}>
              <td>{account.username}</td>
              <td>{editor(account) ?? account.displayName ?? ''}</td>
              <td data-column="email">{emailEditor(account) ?? account.email ?? (account.kind === 'portal' ? '' : <span className="hint">{t('accounts.emailNone')}</span>)}</td>
              <td><span className="marks">{stateMarks(account).map((mark) => <span key={mark.text} className={mark.tone === '' ? 'badge' : `badge ${mark.tone}`}>{mark.text}</span>)}</span></td>
              <td className="menu-cell"><RowMenu label={t('accounts.rowActions', { name: account.username })} items={actions(account)} /></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

// The audit trail of the account administration, page by page (TASK-045). It reloads whenever the list changed.
function AccountAudit({ accounts, refresh }: { readonly accounts: readonly Account[]; readonly refresh: number }) {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const text = useProblemText();
  const [entries, setEntries] = useState<AccountAuditEntry[]>([]);
  const [problem, setProblem] = useState<ProblemInfo | null>(null);
  const [more, setMore] = useState(true);
  const [busy, setBusy] = useState(false);

  async function load(before: number | null) {
    setBusy(true);
    const result = await readAccountAudit(api, before);
    setBusy(false);
    if (result.kind !== 'ok') return setProblem(result.problem);
    setProblem(null);
    setEntries((current) => (before === null ? result.data.value : [...current, ...result.data.value]));
    setMore(result.data.value.length === ACCOUNT_AUDIT_PAGE);
  }
  useEffect(() => { void load(null); }, [api, accounts, refresh]);

  const subject = (id: string | null | undefined) => accounts.find((account) => account.id === id)?.username ?? t('accounts.audit.unknown');
  const described = (entry: AccountAuditEntry): string => {
    const key = `accounts.audit.event.${entry.event}`;
    return Object.hasOwn(de, key) ? t(key as MessageKey, { account: subject(entry.accountId) }) : `${entry.event} ${subject(entry.accountId)}`;
  };

  return (
    <section aria-labelledby="accounts-audit" className="panel">
      <h2 id="accounts-audit">{t('accounts.audit.title')}</h2>
      <p className="hint">{t('accounts.audit.intro')}</p>
      {problem !== null ? <p className="empty">{text(problem)}</p>
        : entries.length === 0 ? (busy ? null : <EmptyText text={t('accounts.audit.empty')} />) : (
        <>
          <ol className="history" data-testid="accounts-audit">
            {entries.map((entry) => (
              <li key={entry.id}>
                <p className="hint">{t('accounts.audit.entry', { date: formatDateTime(entry.occurredAt, language), by: entry.actor === 'cli' ? t('accounts.audit.server') : entry.actor })}</p>
                <p>{described(entry)}</p>
              </li>
            ))}
          </ol>
          {more
            ? <p className="actions"><button type="button" className="tertiary" disabled={busy}
                onClick={() => void load(entries[entries.length - 1]?.id ?? null)}>{t('accounts.audit.more')}</button></p>
            : <p className="hint">{t('accounts.audit.end')}</p>}
        </>
      )}
    </section>
  );
}
