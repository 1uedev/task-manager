import { useEffect, useId, useRef, useState, type FormEvent } from 'react';
import type { ProblemInfo } from '../api/problem.ts';
import {
  clearNotification, listNotifications, NOTIFICATIONS_PAGE, readNotificationSettings, saveNotificationSettings,
  type NotificationItem, type NotificationSettings,
} from '../api/product.ts';
import { useLoad, useUnsavedGuard } from '../app/hooks.ts';
import { EmptyText, LoadedView, PageHead, SelectField, useProblemText } from '../app/ui.tsx';
import { useBrand } from '../brand/BrandProvider.tsx';
import { de } from '../i18n/de.ts';
import { formatDateTime } from '../i18n/format.ts';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { ProblemView, LoadingView } from '../states/StateViews.tsx';

export const NOTIFICATIONS_RIGHT = 'notifications.manage';
const KINDS = ['assignment', 'answer', 'escalation'] as const;
type Kind = (typeof KINDS)[number];
const NO_SENDER = '';

// The mail notifications of stage 1 (TASK-194, DEC-208): the mailbox that sends, the language and one switch per occasion, and
// the latest notifications with their state and the reason when none was sent. Only for the right notifications.manage; the
// server checks it again. The list never shows an address or a ticket.
// What the page tells about the last thing the person did. It belongs to the page and not to the form below it, because the
// form is built anew with every version of the settings (TASK-198), and it stays until the next action or a refresh (TASK-196).
type PageNotice = { readonly kind: 'success' | 'info' | 'problem'; readonly text: string; readonly stamp: number };
type Announce = (kind: PageNotice['kind'], text: string) => void;

export function NotificationsPage() {
  const { t } = useI18n();
  const { api } = useBrand();
  const [loaded, reload, replace] = useLoad(() => readNotificationSettings(api), [api]);
  const [round, setRound] = useState(0);
  const [notice, setNotice] = useState<PageNotice | null>(null);
  const noticeRef = useRef<HTMLDivElement | null>(null);
  const stamps = useRef(0);
  const announce: Announce = (kind, text) => setNotice({ kind, text, stamp: ++stamps.current });
  // Every outcome of an action puts the focus on its notice, also when two outcomes read alike.
  useEffect(() => { if (notice !== null) noticeRef.current?.focus(); }, [notice?.stamp]);
  return (
    <>
      <PageHead title={t('notifications.title')} intro={t('notifications.intro')}>
        <button type="button" className="secondary" onClick={() => { setNotice(null); reload(); setRound((value) => value + 1); }}>{t('notifications.refresh')}</button>
      </PageHead>
      <div ref={noticeRef} tabIndex={-1} aria-live="polite" data-testid="notification-notice">
        {notice !== null && (
          notice.kind === 'problem'
            ? <p role="alert" className="field-error" data-kind="problem">{notice.text}</p>
            : <p role="status" className={notice.kind === 'success' ? 'success' : 'mode-notice'} data-kind={notice.kind}>{notice.text}</p>
        )}
      </div>
      <LoadedView loaded={loaded} retry={reload}>
        {(settings, etag) => (
          <SettingsForm key={settings.version} settings={settings} etag={etag ?? `"${settings.version}"`} onConflict={reload}
            onSaved={(next) => replace(next)} announce={announce} />
        )}
      </LoadedView>
      <NotificationList round={round} announce={announce} />
    </>
  );
}

function SettingsForm({ settings, etag, onSaved, onConflict, announce }: {
  readonly settings: NotificationSettings;
  readonly etag: string;
  readonly onSaved: (next: { readonly value: NotificationSettings; readonly etag: string | null }) => void;
  readonly onConflict: () => void;
  readonly announce: Announce;
}) {
  const { t } = useI18n();
  const { api } = useBrand();
  const text = useProblemText();
  const [mailbox, setMailbox] = useState(settings.mailboxId ?? NO_SENDER);
  const [language, setLanguage] = useState<'de' | 'en'>(settings.language);
  const [on, setOn] = useState<Readonly<Record<Kind, boolean>>>({ assignment: settings.assignment, answer: settings.answer, escalation: settings.escalation });
  const [busy, setBusy] = useState(false);
  const ids = { kinds: useId() };
  const dirty = mailbox !== (settings.mailboxId ?? NO_SENDER) || language !== settings.language || KINDS.some((kind) => on[kind] !== settings[kind]);
  useUnsavedGuard(dirty);
  // A switch needs a sender; without one the switches cannot be turned on.
  const senderChosen = mailbox !== NO_SENDER;
  const unusable = settings.mailboxId !== null && settings.mailboxId !== undefined && !settings.senderUsable;

  async function save(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    const result = await saveNotificationSettings(api, etag, {
      mailboxId: senderChosen ? mailbox : null, language, assignment: on.assignment && senderChosen, answer: on.answer && senderChosen, escalation: on.escalation && senderChosen,
    });
    setBusy(false);
    if (result.kind !== 'ok') {
      if (result.problem.code === 'notifications.version_conflict') {
        announce('info', t('notifications.error.conflict'));
        return onConflict();
      }
      // The input stays as it was typed; only a conflict replaces it with the stored settings, and says so.
      return announce('problem', text(result.problem, {
        'notifications.sender_required': 'notifications.error.senderRequired',
        'notifications.sender_invalid': 'notifications.error.senderInvalid',
      }));
    }
    announce('success', t(result.data.value.version === settings.version ? 'notifications.savedUnchanged' : 'notifications.saved'));
    onSaved({ value: result.data.value, etag: result.data.etag });
  }

  return (
    <form className="panel" onSubmit={(event) => void save(event)} aria-labelledby="notifications-settings" data-testid="notification-settings" noValidate>
      <h2 id="notifications-settings">{t('notifications.settings')}</h2>
      <SelectField label={t('notifications.sender')} hint={t('notifications.senderHint')} value={mailbox} onChange={(value) => {
        setMailbox(value);
        if (value === NO_SENDER) setOn({ assignment: false, answer: false, escalation: false });
      }} disabled={busy}
        options={[{ value: NO_SENDER, label: t('notifications.senderNone') },
          ...settings.senders.map((sender) => ({ value: sender.id, label: `${sender.name} (${sender.address})` })),
          // The chosen mailbox that can no longer send stays visible, so the person sees what is stored.
          ...(unusable && settings.mailboxId ? [{ value: settings.mailboxId, label: t('notifications.senderGone') }] : [])]} />
      {unusable && <p role="status" className="mode-notice" data-testid="notification-sender-gone">{t('notifications.senderUnusable')}</p>}
      <SelectField label={t('notifications.language')} value={language} onChange={(value) => setLanguage(value === 'en' ? 'en' : 'de')} disabled={busy}
        options={[{ value: 'de', label: t('notifications.language.de') }, { value: 'en', label: t('notifications.language.en') }]} />
      <fieldset id={ids.kinds}>
        <legend>{t('notifications.kinds')}</legend>
        {KINDS.map((kind) => (
          <div key={kind} className="field">
            <label className="check">
              <input type="checkbox" checked={on[kind]} disabled={busy || !senderChosen} data-kind={kind}
                onChange={(event) => setOn((current) => ({ ...current, [kind]: event.target.checked }))} />
              {t(`notifications.kind.${kind}` as MessageKey)}
            </label>
            <p className="hint">{t(`notifications.kind.${kind}.hint` as MessageKey)}</p>
          </div>
        ))}
        {!senderChosen && <p className="hint">{t('notifications.needSender')}</p>}
      </fieldset>
      <p className="actions">
        <button type="submit" disabled={busy || !dirty}>{t('notifications.save')}</button>
      </p>
    </form>
  );
}

function NotificationList({ round, announce }: { readonly round: number; readonly announce: Announce }) {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const text = useProblemText();
  const [items, setItems] = useState<NotificationItem[] | null>(null);
  const [problem, setProblem] = useState<ProblemInfo | null>(null);
  const [more, setMore] = useState(false);
  const [busy, setBusy] = useState(false);
  // Every request counts up its own number; only the answer of the request started last is shown.
  const request = useRef(0);

  async function load(before: number | null) {
    const mine = ++request.current;
    setBusy(true);
    const result = await listNotifications(api, before);
    if (mine !== request.current) return;
    setBusy(false);
    if (result.kind !== 'ok') return setProblem(result.problem);
    setProblem(null);
    setItems((current) => (before === null || current === null ? result.data.value : [...current, ...result.data.value]));
    setMore(result.data.value.length === NOTIFICATIONS_PAGE);
  }
  useEffect(() => { void load(null); }, [api, round]);

  // One row at a time: a second click while one is running does nothing. The answer replaces the row, so the note shows at once.
  const [clearing, setClearing] = useState<string | null>(null);
  async function clear(item: NotificationItem) {
    if (clearing !== null) return;
    setClearing(item.id);
    const result = await clearNotification(api, item.id);
    setClearing(null);
    if (result.kind === 'ok') {
      setItems((current) => current?.map((entry) => (entry.id === item.id ? result.data.value : entry)) ?? current);
      return announce('success', t('notifications.cleared'));
    }
    // Another state or a vanished row means the list is outdated: load it again and say why.
    if (result.problem.code === 'notifications.not_uncertain' || result.problem.code === 'notifications.item_not_found') void load(null);
    announce('problem', text(result.problem, {
      'notifications.not_uncertain': 'notifications.error.notUncertain',
      'notifications.item_not_found': 'notifications.error.itemNotFound',
    }));
  }

  const known = (key: string): key is MessageKey => Object.hasOwn(de, key);
  const reasonText = (item: NotificationItem) => {
    if (!item.reason) return '';
    const key = `notifications.reason.${item.reason}`;
    return known(key) ? t(key) : item.reason;
  };

  return (
    <section aria-labelledby="notifications-recent" className="panel" data-testid="notification-list">
      <h2 id="notifications-recent">{t('notifications.recent')}</h2>
      <p className="hint">{t('notifications.recentHint')} {t('notifications.clearHint')}</p>
      {problem !== null ? <ProblemView problem={problem} onAction={() => void load(null)} actionLabel="states.retry" />
        : items === null ? <LoadingView />
        : items.length === 0 ? <EmptyText text={t('notifications.empty')} /> : (
        <>
          <div className="data-table">
            <table data-testid="notification-table">
              <thead>
                <tr>
                  <th scope="col">{t('notifications.time')}</th><th scope="col">{t('notifications.kind')}</th><th scope="col">{t('notifications.person')}</th>
                  <th scope="col">{t('notifications.state')}</th><th scope="col">{t('notifications.reason')}</th><th scope="col">{t('notifications.action')}</th>
                </tr>
              </thead>
              <tbody>
                {items.map((item) => (
                  <tr key={item.id} data-state={item.state}>
                    <td>{formatDateTime(item.createdAt, language)}</td>
                    <td>{t(`notifications.kindShort.${item.kind}` as MessageKey)}</td>
                    <td>{item.recipient ?? t('notifications.unknownPerson')}</td>
                    <td>{t(`notifications.state.${item.state}` as MessageKey)}</td>
                    <td>{reasonText(item)}</td>
                    <td>
                      {item.state === 'uncertain' && item.clearedAt
                        ? t('notifications.clearedAt', { time: formatDateTime(item.clearedAt, language) })
                        : item.state === 'uncertain'
                          ? <button type="button" className="secondary" disabled={clearing !== null} data-testid="notification-clear"
                              aria-label={t('notifications.clearFor', { person: item.recipient ?? t('notifications.unknownPerson') })}
                              onClick={() => void clear(item)}>{t('notifications.clear')}</button>
                          : null}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {more
            ? <p className="actions"><button type="button" className="secondary" disabled={busy}
                onClick={() => void load(items[items.length - 1]?.position ?? null)}>{t('notifications.more')}</button></p>
            : <p className="hint">{t('notifications.end')}</p>}
        </>
      )}
    </section>
  );
}
