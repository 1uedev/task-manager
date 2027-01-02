import { useEffect, useRef, useState, type FormEvent } from 'react';
import { createPortal } from 'react-dom';
import type { ProblemInfo } from '../api/problem.ts';
import {
  answerInPortal, listPortalPosts, markAnswerSeen, previewReply, readReplyForm, readTicketHelpdesk, sendReply, sendReplyAgain, setTicketCustomer, settleReply, ticketCustomerOptions, type Project, type Reply, type ReplyMail,
  type Ticket, type TicketHelpdesk as HelpdeskView,
} from '../api/product.ts';
import { useBrand } from '../brand/BrandProvider.tsx';
import { useLoad, useUnsavedGuard, type LoadReport } from '../app/hooks.ts';
import { NoticeView, SelectField, TextField, useProblemText, type Notice } from '../app/ui.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { formatBytes, formatDateTime } from '../i18n/format.ts';
import { useI18n } from '../i18n/I18nProvider.tsx';
import { useHelpdeskCode } from './HelpdeskPage.tsx';
import { ANSWER_PROBLEMS } from './InboxPage.tsx';
import { MailView } from './MailView.tsx';
import { AiDraft } from './TicketAi.tsx';
import { strip } from './visibleText.ts';

// Customer, contact and the mails of a ticket (TASK-057). Each part follows the rules of its ticket field, which only the
// server knows: a part without the read rule is not shown, and the choice is offered only with the write rules.
export function TicketHelpdesk({ project, ticket, round, onChanged, onLoad, onPortalLoad, customerSlot }: {
  readonly project: Project;
  readonly ticket: Ticket;
  readonly round: number;
  // The history shows the change, so it is read again afterwards.
  readonly onChanged: () => void;
  // Every load of the helpdesk data and of the portal conversation, whatever started it: a successful answer may change the
  // sources of a shown AI summary (TASK-144).
  readonly onLoad?: (report: LoadReport) => void;
  readonly onPortalLoad?: (report: LoadReport) => void;
  // Where customer and contact are shown: the properties column of the ticket page (TASK-182).
  readonly customerSlot: HTMLElement | null;
}) {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const text = useProblemText();
  const code = useHelpdeskCode();
  const [view, reload, replace] = useLoad(() => readTicketHelpdesk(api, project.id, ticket.number), [api, project.id, ticket.number, round], onLoad);
  const [editing, setEditing] = useState(false);
  const [notice, setNotice] = useState<Notice | null>(null);
  const [answers, setAnswers] = useState(0);

  if (view.state !== 'ok') return null;
  const value = view.value;
  const readable = new Set(value.readable);
  if (readable.size === 0) return null;
  const writable = value.writable.includes('customer') && value.writable.includes('contact');
  const conversation = readable.has('mail') || value.portalAnswerAllowed || (value.replyAllowed && value.contact !== null && value.contact !== undefined);
  const nothingByMail = (value.mails?.length ?? 0) === 0 && (value.replies?.length ?? 0) === 0;

  return (
    <>
      {customerSlot !== null && (readable.has('customer') || readable.has('contact')) && createPortal(
        <section aria-labelledby="ticket-customer-title" className="panel" data-testid="ticket-customer-panel">
          <h2 id="ticket-customer-title">{t('ticketHelpdesk.customerTitle')}</h2>
          {readable.has('customer') && (
            <p data-testid="ticket-customer"><span className="label-small">{t('field.customer')}</span>{' '}
              {value.customer?.name ?? t('ticketHelpdesk.noCustomer')}</p>
          )}
          {readable.has('contact') && (
            <p data-testid="ticket-contact"><span className="label-small">{t('field.contact')}</span>{' '}
              {value.contact ? `${value.contact.name} (${value.contact.addresses.join(', ')})` : t('ticketHelpdesk.noContact')}</p>
          )}
          {writable && !editing && (
            <p className="actions"><button type="button" className="secondary" onClick={() => setEditing(true)}>{t('ticketHelpdesk.change')}</button></p>
          )}
          {writable && editing && (
            <CustomerChoice projectId={project.id} number={ticket.number} customerId={value.customer?.id ?? ''} contactId={value.contact?.id ?? ''}
              onCancel={() => setEditing(false)}
              onSaved={(result) => {
                setEditing(false);
                if (result.kind === 'ok') {
                  replace({ value: result.value, etag: null });
                  setNotice({ kind: 'success', text: t('ticketHelpdesk.saved') });
                  onChanged();
                } else {
                  setNotice({ kind: 'info', text: text(result.problem, { 'request.invalid': 'ticketHelpdesk.error.invalid', 'auth.forbidden': 'ticketHelpdesk.error.forbidden' }) });
                  reload();
                }
              }} />
          )}
          <NoticeView notice={notice} />
        </section>, customerSlot)}
      {conversation && (
        <section aria-labelledby="ticket-helpdesk" className="panel" data-testid="ticket-helpdesk">
          <h2 id="ticket-helpdesk">{t('ticketHelpdesk.title')}</h2>
          {readable.has('mail') && (
            <MailThread value={value} project={project} ticket={ticket} onChanged={() => {
              reload();
              onChanged();
            }} />
          )}
          {readable.has('mail') && <PortalThread project={project} ticket={ticket} round={round + answers} onLoad={onPortalLoad} emptyHint={nothingByMail}
            answerSeenAllowed={value.answerSeenAllowed} onChanged={onChanged} />}
          {value.portalAnswerAllowed && (
            <PortalAnswer project={project} ticket={ticket} onSent={() => {
              setAnswers((count) => count + 1);
              reload();
              onChanged();
            }} />
          )}
          {value.replyAllowed && value.contact && (
            <ReplyComposer project={project} ticket={ticket} onSent={() => {
              reload();
              onChanged();
            }} />
          )}
        </section>
      )}
    </>
  );
}

// The posts of the customer portal (TASK-076): posts of portal accounts and answers of the support through the portal, oldest
// first, with the files a post carries. Shown with the read rule of the mails. A new post of a customer (TASK-197) stays
// highlighted like a new mail until a person who may reply marks it as seen for everybody.
function PortalThread({ project, ticket, round, onLoad, emptyHint, answerSeenAllowed, onChanged }: {
  readonly project: Project;
  readonly ticket: Ticket;
  readonly round: number;
  readonly onLoad: ((report: LoadReport) => void) | undefined;
  // No mail either: without portal posts the conversation says that it has no messages yet.
  readonly emptyHint: boolean;
  readonly answerSeenAllowed: boolean;
  readonly onChanged: () => void;
}) {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const [posts, reloadPosts] = useLoad(() => listPortalPosts(api, project.id, ticket.number), [api, project.id, ticket.number, round], onLoad);
  // The button of a marked post disappears with the reload, so the notice lives here and the focus goes to the heading of the
  // posts, right above it (as for the mails, TASK-088 F2).
  const [notice, setNotice] = useState<Notice | null>(null);
  const heading = useRef<HTMLHeadingElement>(null);
  if (posts.state !== 'ok') return null;
  if (posts.value.length === 0) return emptyHint ? <p className="hint">{t('ticketHelpdesk.noMessages')}</p> : null;
  return (
    <>
      <h3 ref={heading} tabIndex={-1}>{t('ticketHelpdesk.portal')}</h3>
      <NoticeView notice={notice} />
      <ul className="plain-list" data-testid="ticket-portal-posts">
        {posts.value.map((post) => (
          <li key={post.id} data-author={post.authorKind} data-entry={post.id} className={post.newAnswer ? 'new-answer' : undefined}>
            <p className="label-small">{t(post.authorKind === 'support' ? 'ticketHelpdesk.portalSupport' : 'ticketHelpdesk.portalCustomer',
              { date: formatDateTime(post.createdAt, language) })}
              {post.newAnswer && <>{' '}<span className="badge new-answer" data-testid="new-answer">{t('ticketHelpdesk.newAnswer')}</span></>}</p>
            <p className="prewrap mail-body">{post.body}</p>
            {post.attachments.map((file) => (
              <p key={file.id} className="hint">{t('inbox.file', { name: file.name, size: formatBytes(file.size, language) })}</p>
            ))}
            {post.newAnswer && answerSeenAllowed && <AnswerSeen id={post.id} version={post.version} onDone={(next) => {
              setNotice(next);
              heading.current?.focus();
              reloadPosts();
              onChanged();
            }} />}
          </li>
        ))}
      </ul>
    </>
  );
}

// An answer through the portal (TASK-076): it appears at once in the portal and counts as first response; no mail is sent.
function PortalAnswer({ project, ticket, onSent }: { readonly project: Project; readonly ticket: Ticket; readonly onSent: () => void }) {
  const { t } = useI18n();
  const { api, brand } = useBrand();
  const text = useProblemText();
  const [open, setOpen] = useState(false);
  const [body, setBody] = useState('');
  const [busy, setBusy] = useState(false);
  const sending = useRef(false);
  const [notice, setNotice] = useState<Notice | null>(null);
  useUnsavedGuard(open && strip(body) !== '');

  if (!open) {
    return (
      <>
        <p className="actions"><button type="button" onClick={() => { setNotice(null); setOpen(true); }}>{t('ticketHelpdesk.portalCompose')}</button></p>
        <NoticeView notice={notice} />
      </>
    );
  }

  async function send(event: FormEvent) {
    event.preventDefault();
    // One sending at a time: a second press while the first one runs sends nothing (prüffall A11, TASK-126).
    if (sending.current) return;
    setNotice(null);
    if (strip(body) === '') return setNotice({ kind: 'info', text: t('ticketHelpdesk.error.replyInvalid') });
    sending.current = true;
    setBusy(true);
    const result = await answerInPortal(api, project.id, ticket.number, body);
    sending.current = false;
    setBusy(false);
    if (result.kind !== 'ok') {
      return setNotice({ kind: 'info', text: text(result.problem, { ...REPLY_PROBLEMS, 'helpdesk.portal_no_customer': 'ticketHelpdesk.error.portalNoCustomer' }) });
    }
    setBody('');
    setOpen(false);
    setNotice({ kind: 'success', text: t('ticketHelpdesk.portalSent') });
    onSent();
  }

  return (
    <form className="inline-form" onSubmit={(event) => void send(event)} noValidate data-testid="portal-answer">
      <h3>{t('ticketHelpdesk.portalCompose')}</h3>
      <p className="hint">{t('ticketHelpdesk.portalHint')}</p>
      <AiDraft project={project} ticket={ticket} channel="portal" body={body} onDraft={setBody} />
      <TextField label={t('ticketHelpdesk.body')} value={body} onChange={setBody} required multiline maxLength={100000} />
      <p className="actions">
        <button type="submit" disabled={busy}>{t('ticketHelpdesk.portalSend')}</button>
        <button type="button" className="secondary" disabled={busy} onClick={() => { setOpen(false); setNotice(null); }}>{t('helpdesk.cancel')}</button>
      </p>
      <NoticeView notice={notice} />
    </form>
  );
}

// The mails of the ticket and its replies, oldest first (TASK-058). A reply shows where its sending stands; a failed one can be
// sent again, an uncertain one only after the person confirmed that the customer may get it twice, or recorded as arrived.
function MailThread({ value, project, ticket, onChanged }: {
  readonly value: HelpdeskView;
  readonly project: Project;
  readonly ticket: Ticket;
  readonly onChanged: () => void;
}) {
  const { t, language } = useI18n();
  const code = useHelpdeskCode();
  // The button of a marked answer disappears with the reload, so the notice lives here and the focus goes to the heading of
  // the mails, right above it (TASK-088, F2).
  const [notice, setNotice] = useState<Notice | null>(null);
  const heading = useRef<HTMLHeadingElement>(null);
  const mails = value.mails ?? [];
  const replies = value.replies ?? [];
  const entries = [
    ...mails.map((mail) => ({ at: mail.receivedAt, mail, reply: null })),
    ...replies.map((reply) => ({ at: reply.createdAt, mail: null, reply })),
  ].sort((a, b) => a.at.localeCompare(b.at));
  if (entries.length === 0) return null;
  return (
    <>
      <h3 ref={heading} tabIndex={-1}>{t('ticketHelpdesk.mails')}</h3>
      <NoticeView notice={notice} />
      <ul className="plain-list" data-testid="ticket-mails">
        {entries.map(({ mail, reply }) => mail !== null ? (
          <li key={mail.id} data-mail={mail.id} data-entry={mail.id} className={mail.newAnswer ? 'new-answer' : undefined}>
            <details open={mail.newAnswer}>
              <summary>{t('ticketHelpdesk.mail', { subject: mail.subject ?? t('inbox.noSubject'), from: mail.fromAddress ?? t('inbox.noSender'),
                date: formatDateTime(mail.receivedAt, language) })}
                {mail.newAnswer && <>{' '}<span className="badge new-answer" data-testid="new-answer">{t('ticketHelpdesk.newAnswer')}</span></>}</summary>
              <p className="prewrap mail-body">{mail.body ?? t('inbox.noBody')}</p>
              {mail.attachments.map((file, index) => (
                <p key={index} className="hint">{t('inbox.file', { name: file.name, size: formatBytes(file.size, language) })}
                  {file.refusal ? ` ${code(file.refusal)}` : ''}</p>
              ))}
            </details>
            {mail.newAnswer && value.answerSeenAllowed && <AnswerSeen id={mail.id} version={mail.version} onDone={(next) => {
              setNotice(next);
              heading.current?.focus();
              onChanged();
            }} />}
          </li>
        ) : reply !== null && (
          <li key={reply.id} data-reply={reply.id} data-entry={reply.id}>
            <details>
              <summary>{t('ticketHelpdesk.reply', { subject: reply.subject, to: reply.toAddress, date: formatDateTime(reply.createdAt, language) })}{' '}
                <span className={`badge reply-${reply.state}`} data-testid="reply-state">{t(`ticketHelpdesk.replyState.${reply.state}` as MessageKey)}</span></summary>
              <p className="prewrap mail-body">{reply.body}</p>
              {reply.errorCode && reply.state !== 'sent' && <p className="hint">{code(reply.errorCode)}</p>}
            </details>
            {value.replyAllowed && (reply.state === 'failed' || reply.state === 'uncertain') && (
              <ReplyRecovery project={project} ticket={ticket} reply={reply} onChanged={onChanged} />
            )}
          </li>
        ))}
      </ul>
    </>
  );
}

// A new answer of the customer (TASK-067) stays highlighted until a person who may reply marks it as seen for everybody.
function AnswerSeen({ id, version, onDone }: {
  readonly id: string;
  readonly version: number;
  readonly onDone: (notice: Notice) => void;
}) {
  const { t } = useI18n();
  const { api } = useBrand();
  const text = useProblemText();
  const [busy, setBusy] = useState(false);

  async function seen() {
    setBusy(true);
    const result = await markAnswerSeen(api, id, version);
    setBusy(false);
    onDone(result.kind === 'ok' ? { kind: 'success', text: t('inbox.answerSeen') }
      : { kind: 'info', text: text(result.problem, { ...ANSWER_PROBLEMS, 'helpdesk.version_conflict': 'ticketHelpdesk.answerChanged',
        'helpdesk.answer_not_new': 'ticketHelpdesk.answerChanged', 'helpdesk.message_not_found': 'ticketHelpdesk.answerChanged' }) });
  }

  return (
    <p className="actions" data-testid="answer-seen">
      <button type="button" className="secondary" disabled={busy} onClick={() => void seen()}>{t('inbox.markSeen')}</button></p>
  );
}

function ReplyRecovery({ project, ticket, reply, onChanged }: {
  readonly project: Project;
  readonly ticket: Ticket;
  readonly reply: Reply;
  readonly onChanged: () => void;
}) {
  const { t } = useI18n();
  const { api } = useBrand();
  const text = useProblemText();
  const [accepted, setAccepted] = useState(false);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState<Notice | null>(null);
  const uncertain = reply.state === 'uncertain';

  async function act(settle: boolean) {
    setBusy(true);
    setNotice(null);
    const result = settle
      ? await settleReply(api, project.id, ticket.number, reply.id, reply.version)
      : await sendReplyAgain(api, project.id, ticket.number, reply.id, reply.version, accepted);
    setBusy(false);
    if (result.kind !== 'ok') {
      return setNotice({ kind: 'info', text: text(result.problem, REPLY_PROBLEMS) });
    }
    onChanged();
  }

  return (
    <div className="inline-form" data-testid="reply-recovery">
      {uncertain && <p className="hint">{t('ticketHelpdesk.uncertainHint')}</p>}
      {uncertain && (
        <label className="check"><input type="checkbox" checked={accepted} onChange={(event) => setAccepted(event.target.checked)} />
          {' '}{t('ticketHelpdesk.duplicateAccepted')}</label>
      )}
      <p className="actions">
        <button type="button" disabled={busy || (uncertain && !accepted)} onClick={() => void act(false)}>{t('ticketHelpdesk.sendAgain')}</button>
        {uncertain && <button type="button" className="secondary" disabled={busy} onClick={() => void act(true)}>{t('ticketHelpdesk.settle')}</button>}
      </p>
      <NoticeView notice={notice} />
    </div>
  );
}

type ReplyDraft = { readonly mailbox: string; readonly to: string; readonly subject: string; readonly body: string };

const REPLY_PROBLEMS: Readonly<Record<string, MessageKey>> = {
  'request.invalid': 'ticketHelpdesk.error.replyInvalid',
  'auth.forbidden': 'ticketHelpdesk.error.replyForbidden',
  'helpdesk.reply_no_contact': 'ticketHelpdesk.error.noContact',
  'helpdesk.version_conflict': 'ticketHelpdesk.error.replyChanged',
  'helpdesk.reply_uncertain': 'ticketHelpdesk.error.replyChanged',
  'helpdesk.reply_not_failed': 'ticketHelpdesk.error.replyChanged',
  'helpdesk.reply_not_uncertain': 'ticketHelpdesk.error.replyChanged',
};

// A reply to the contact of the ticket (TASK-058): written, then checked once more with recipient and sender in view, and only
// then confirmed. The server sends it in the background; the thread shows where it stands.
function ReplyComposer({ project, ticket, onSent }: { readonly project: Project; readonly ticket: Ticket; readonly onSent: () => void }) {
  const { t } = useI18n();
  const { api, brand } = useBrand();
  const text = useProblemText();
  const [open, setOpen] = useState(false);
  const [form] = useLoad(() => (open ? readReplyForm(api, project.id, ticket.number) : Promise.resolve({ kind: 'ok' as const, data: { value: null, etag: null } })),
    [api, project.id, ticket.number, open]);
  const [mailbox, setMailbox] = useState('');
  const [to, setTo] = useState('');
  const [subject, setSubject] = useState<string | null>(null);
  const [body, setBody] = useState('');
  // The checked reply: the draft as it went to the check and the finished mail the server set from it in the template and the
  // language of the contact (TASK-082). The confirmation sends exactly this draft, never the fields as they are later.
  const [checked, setChecked] = useState<{ readonly draft: ReplyDraft; readonly mail: ReplyMail } | null>(null);
  // Every edit, cancel and new check counts up; the answer of a check for an older count is dropped (F1 of the review).
  const round = useRef(0);
  const checkRegion = useRef<HTMLDivElement | null>(null);
  const checkButton = useRef<HTMLButtonElement | null>(null);
  const backToForm = useRef(false);
  const sending = useRef(false);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState<Notice | null>(null);
  useUnsavedGuard(open && strip(body) !== '');
  // The focus goes to the checked mail and, on the way back, to the button of the check (H1 of the review).
  useEffect(() => {
    if (checked !== null) checkRegion.current?.focus();
    else if (backToForm.current) {
      backToForm.current = false;
      checkButton.current?.focus();
    }
  }, [checked]);

  if (!open) {
    return (
      <>
        <p className="actions"><button type="button" onClick={() => { setNotice(null); setOpen(true); }}>{t('ticketHelpdesk.compose')}</button></p>
        <NoticeView notice={notice} />
      </>
    );
  }
  if (form.state !== 'ok' || form.value === null) {
    return form.state === 'problem' ? <NoticeView notice={{ kind: 'info', text: text(form.problem, REPLY_PROBLEMS) }} /> : null;
  }
  const options = form.value;
  if (options.mailboxes.length === 0) {
    return <p className="hint" data-testid="reply-no-mailbox">{t('ticketHelpdesk.noSender')}</p>;
  }
  const chosenMailbox = mailbox || options.suggestedMailbox || options.mailboxes[0]?.id || '';
  const chosenTo = to || options.recipients[0] || '';
  const chosenSubject = subject ?? options.subject ?? '';
  const sender = options.mailboxes.find((item) => item.id === (checked?.draft.mailbox ?? chosenMailbox));

  function edited<T>(set: (value: T) => void): (value: T) => void {
    return (value) => {
      round.current += 1;
      setBusy(false);
      set(value);
    };
  }

  async function check(event: FormEvent) {
    event.preventDefault();
    setNotice(null);
    if (strip(chosenSubject) === '' || strip(body) === '') {
      return setNotice({ kind: 'info', text: t('ticketHelpdesk.error.replyInvalid') });
    }
    const mine = ++round.current;
    const draft: ReplyDraft = { mailbox: chosenMailbox, to: chosenTo, subject: strip(chosenSubject), body };
    setBusy(true);
    const result = await previewReply(api, project.id, ticket.number, draft.mailbox, draft.to, draft.subject, draft.body);
    if (mine !== round.current) return;
    setBusy(false);
    if (result.kind !== 'ok') return setNotice({ kind: 'info', text: text(result.problem, REPLY_PROBLEMS) });
    setChecked({ draft, mail: result.data.value });
  }

  async function confirm(draft: ReplyDraft) {
    // One confirmation at a time: a second press while the first one runs sends nothing (prüffall A11, TASK-126).
    if (sending.current) return;
    sending.current = true;
    setBusy(true);
    const result = await sendReply(api, project.id, ticket.number, draft.mailbox, draft.to, draft.subject, draft.body);
    sending.current = false;
    setBusy(false);
    if (result.kind !== 'ok') {
      backToForm.current = true;
      setChecked(null);
      return setNotice({ kind: 'info', text: text(result.problem, REPLY_PROBLEMS) });
    }
    round.current += 1;
    setOpen(false);
    setChecked(null);
    setBody('');
    setSubject(null);
    setNotice({ kind: 'success', text: t('ticketHelpdesk.replyQueued') });
    onSent();
  }

  return (
    <form className="inline-form" onSubmit={(event) => void check(event)} noValidate data-testid="reply-form">
      <h3>{t('ticketHelpdesk.compose')}</h3>
      {checked === null ? (
        <>
          <SelectField label={t('ticketHelpdesk.from')} value={chosenMailbox} onChange={edited(setMailbox)}
            options={options.mailboxes.map((item) => ({ value: item.id, label: `${item.name} <${item.address}>` }))} />
          <SelectField label={t('ticketHelpdesk.to')} value={chosenTo} onChange={edited(setTo)}
            options={options.recipients.map((address) => ({ value: address, label: `${options.contactName} <${address}>` }))} />
          <TextField label={t('ticketHelpdesk.subject')} value={chosenSubject} onChange={edited(setSubject)} required maxLength={998} />
          <AiDraft project={project} ticket={ticket} channel="mail" body={body} onDraft={edited(setBody)} />
          <TextField label={t('ticketHelpdesk.body')} value={body} onChange={edited(setBody)} required multiline maxLength={100000} />
          <p className="actions">
            <button type="submit" ref={checkButton} disabled={busy}>{t('ticketHelpdesk.check')}</button>
            <button type="button" className="secondary" onClick={() => { round.current += 1; setBusy(false); setOpen(false); setNotice(null); }}>
              {t('helpdesk.cancel')}
            </button>
          </p>
        </>
      ) : (
        <div data-testid="reply-check" ref={checkRegion} tabIndex={-1} aria-label={t('ticketHelpdesk.checkRegion')}>
          <p>{t('ticketHelpdesk.confirmText', { to: `${options.contactName} <${checked.draft.to}>`, from: sender ? `${sender.name} <${sender.address}>` : '' })}</p>
          <p><strong>{checked.draft.subject}</strong></p>
          <p className="hint" data-testid="reply-language">{t(checked.mail.language === 'en' ? 'ticketHelpdesk.mailLanguageEn' : 'ticketHelpdesk.mailLanguageDe')}</p>
          <MailView mail={checked.mail} logoUrl={brand.logoUrl} testId="reply-mail" />
          <p className="actions">
            <button type="button" disabled={busy} onClick={() => void confirm(checked.draft)}>{t('ticketHelpdesk.confirm')}</button>
            <button type="button" className="secondary" disabled={busy} onClick={() => { backToForm.current = true; setChecked(null); }}>
              {t('ticketHelpdesk.back')}
            </button>
          </p>
        </div>
      )}
      <NoticeView notice={notice} />
    </form>
  );
}

type Saved = { readonly kind: 'ok'; readonly value: HelpdeskView } | { readonly kind: 'problem'; readonly problem: ProblemInfo };

function CustomerChoice({ projectId, number, customerId, contactId, onCancel, onSaved }: {
  readonly projectId: string;
  readonly number: number;
  readonly customerId: string;
  readonly contactId: string;
  readonly onCancel: () => void;
  readonly onSaved: (result: Saved) => void;
}) {
  const { t } = useI18n();
  const { api } = useBrand();
  const [options] = useLoad(() => ticketCustomerOptions(api, projectId, number), [api, projectId, number]);
  const [customer, setCustomer] = useState(customerId);
  const [contact, setContact] = useState(contactId);
  const [busy, setBusy] = useState(false);
  const list = options.state === 'ok' ? options.value : [];
  const contacts = list.find((option) => option.id === customer)?.contacts ?? [];

  async function save() {
    setBusy(true);
    const result = await setTicketCustomer(api, projectId, number, customer === '' ? null : customer, customer === '' || contact === '' ? null : contact);
    setBusy(false);
    onSaved(result.kind === 'ok' ? { kind: 'ok', value: result.data.value } : { kind: 'problem', problem: result.problem });
  }

  return (
    <div className="inline-form" data-testid="customer-choice">
      <SelectField label={t('field.customer')} value={customer} onChange={(value) => { setCustomer(value); setContact(''); }}
        options={[{ value: '', label: t('ticketHelpdesk.noCustomer') }, ...list.map((option) => ({ value: option.id, label: option.name }))]} />
      <SelectField label={t('field.contact')} value={contact} onChange={setContact} disabled={customer === ''}
        options={[{ value: '', label: t('ticketHelpdesk.noContact') }, ...contacts.map((option) => ({ value: option.id, label: option.name }))]} />
      <p className="actions">
        <button type="button" disabled={busy} onClick={() => void save()}>{t('ticketHelpdesk.save')}</button>
        <button type="button" className="secondary" onClick={onCancel}>{t('helpdesk.cancel')}</button>
      </p>
    </div>
  );
}
