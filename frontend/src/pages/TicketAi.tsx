import { useEffect, useReducer, useRef, useState, type KeyboardEvent } from 'react';
import type { ProblemInfo } from '../api/problem.ts';
import {
  readAssistOptions, startReplyDraft, startTicketSummary, type AssistChannel, type AssistOptions, type AssistSource, type AssistStarted,
  type Project, type Ticket,
} from '../api/product.ts';
import { busy, checkedContent, runText, usable, useAssistRun, type Recheck } from './assistRun.ts';
import { copyAgain, copyStep, NO_COPY } from './copyAttempt.ts';
import { useBrand } from '../brand/BrandProvider.tsx';
import { clipboardBusy, useClipboardBusy, writeClipboard } from '../app/clipboard.ts';
import { NoticeView, TextField, type Notice } from '../app/ui.tsx';
import type { LoadWatchState } from '../app/hooks.ts';
import { formatDateTime } from '../i18n/format.ts';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { useAiProblem, useAiReason } from './AiPage.tsx';
import { draftArrival, stillBound } from './clickState.ts';
import { strip } from './visibleText.ts';

const ASSIST_PROBLEMS: Readonly<Record<string, MessageKey>> = {
  'assist.no_sources': 'assist.noSources',
  'helpdesk.reply_no_contact': 'ticketHelpdesk.error.noContact',
  'helpdesk.portal_no_customer': 'ticketHelpdesk.error.portalNoCustomer',
  'auth.forbidden': 'ticketHelpdesk.error.replyForbidden',
};

// A refused start: the helpdesk and assistance codes with their own text, the codes of the AI foundation with their reason.
function useAssistProblem(): (problem: ProblemInfo) => string {
  const { t } = useI18n();
  const ai = useAiProblem();
  return (problem) => {
    const key = problem.code !== null ? ASSIST_PROBLEMS[problem.code] : undefined;
    return key ? t(key) : ai(problem);
  };
}

// AI at the ticket (TASK-126): the summary as a preview to copy and the draft of an answer that goes into the editable text
// field. Neither writes anything; a draft is sent only through the check and confirmation of the answer.

// Whether the person may start the use cases at this ticket now; nothing is shown while it is not known.
function useAssistOptions(project: Project, ticket: Ticket): AssistOptions | null {
  const { api } = useBrand();
  const [options, setOptions] = useState<AssistOptions | null>(null);
  useEffect(() => {
    let alive = true;
    setOptions(null);
    void readAssistOptions(api, project.id, ticket.number).then((result) => {
      if (alive && result.kind === 'ok') setOptions(result.data.value);
    });
    return () => {
      alive = false;
    };
  }, [api, project.id, ticket.number]);
  return options;
}

// The label of a source in the language of the page: the ticket itself or an entry of the conversation with its time.
function useSourceLabel(): (source: AssistSource) => string {
  const { t, language } = useI18n();
  return (source) => {
    if (source.kind === 'ticket') return t('assist.source.ticket');
    const date = source.at ? formatDateTime(source.at, language) : '';
    if (source.kind === 'mail') return t('assist.source.mail', { date });
    if (source.kind === 'reply') return t('assist.source.reply', { date });
    return t(source.author === 'support' ? 'assist.source.supportPost' : 'assist.source.customerPost', { date });
  };
}

// Leads to the entry a source refers to: the mail, reply or post in the ticket opens and gets the focus.
function showEntry(source: AssistSource) {
  const entry = document.querySelector<HTMLElement>(source.kind === 'ticket' ? '#ticket-fields' : `[data-entry="${CSS.escape(source.entryId)}"]`);
  if (entry === null) return;
  entry.querySelector('details')?.setAttribute('open', '');
  if (!entry.hasAttribute('tabindex')) entry.setAttribute('tabindex', '-1');
  entry.scrollIntoView({ block: 'center' });
  entry.focus();
}

function SourceLinks({ ids, sources }: { readonly ids: readonly string[]; readonly sources: readonly AssistSource[] }) {
  const { t } = useI18n();
  const label = useSourceLabel();
  const known = ids.map((id) => sources.find((source) => source.id === id)).filter((source): source is AssistSource => source !== undefined);
  if (known.length === 0) return <span className="hint">{' '}{t('assist.noSource')}</span>;
  return (
    <span className="assist-sources">
      {known.map((source) => (
        <button key={source.id} type="button" className="link-button" data-source={source.id} onClick={() => showEntry(source)}>
          {source.id}: {label(source)}
        </button>
      ))}
    </span>
  );
}

interface Point { readonly text: string; readonly sources: readonly string[] }

function points(value: unknown): Point[] {
  if (!Array.isArray(value)) return [];
  return value.filter((p): p is Point => typeof p === 'object' && p !== null && typeof (p as Point).text === 'string' && Array.isArray((p as Point).sources));
}

// How long a shown summary waits after a change for the helpdesk data, the service deadlines and the portal conversation of the
// ticket before it is checked with what they adopted until then (TASK-145, F2).
export const SOURCES_WAIT_MS = 5000;

// The summary of the ticket (rule 1): a preview of state and open points with their sources, to copy; nothing is stored.
// `round` changes with every saved change of the ticket, its history or its customer, `ticket` with every successful load of
// the ticket, also after a version conflict (TASK-142, F1), and `sources()` counts every successful answer the helpdesk data,
// the service deadlines or the portal conversation adopted, whatever started their load (TASK-144, F2). A shown summary is
// checked again by the server once for all of these changes together, as soon as none of these parts still waits for an answer
// (TASK-144, F1), at the latest SOURCES_WAIT_MS after the first change that was not checked yet (TASK-145, F2), and once more
// right before it is copied (TASK-141, F3). From a noticed change until a newer check answered, the preview says that it is
// checked again.
export function TicketAiSummary({ project, ticket, round, sources: sourceState }: {
  readonly project: Project;
  readonly ticket: Ticket;
  readonly round: number;
  readonly sources: () => LoadWatchState;
}) {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const problem = useAssistProblem();
  const reason = useAiReason();
  const label = useSourceLabel();
  const options = useAssistOptions(project, ticket);
  const { phase, start, cancel, reset, recheck } = useAssistRun<AssistStarted>();
  const [notice, setNotice] = useState<Notice | null>(null);
  // TASK-148, F1: the execution is bound from the click on to the ticket and the language of the interface; a change of them
  // while it is under way drops it. Later changes of the ticket are checked against the sources as before (TASK-141 to 147).
  const inputs = `${project.id} ${ticket.number} ${language}`;
  const bound = useRef<string | null>(null);
  const underWay = useRef(false);
  underWay.current = busy(phase);
  useEffect(() => {
    if (underWay.current && bound.current !== null && bound.current !== inputs) {
      bound.current = null;
      reset();
    }
  }, [inputs]);
  // One copy of this summary at a time, from the click until the clipboard answered (TASK-144, F3), and one write into the
  // clipboard for the whole page, also across a rebuild of this view (TASK-145, F1).
  const [copying, setCopying] = useState(false);
  const copyingNow = useRef(false);
  const writing = useClipboardBusy();
  // A change of the ticket or its sources that no check answered yet (TASK-145, F2), and the wait for sources that still load.
  const [checking, setChecking] = useState(false);
  const waiting = useRef<ReturnType<typeof setTimeout> | null>(null);
  const latest = useRef({ round, ticket });
  latest.current = { round, ticket };
  const seen = useRef({ round, ticket, answers: 0 });
  // The copy attempts of the shown execution as one state model (TASK-147, rule 12): the hint to copy again (TASK-144, H1)
  // follows from the events of checks and copies alone, see copyAttempt.ts. `copies` numbers the attempts.
  const [attempts, copyEvent] = useReducer(copyStep, NO_COPY);
  const copies = useRef(0);
  useEffect(() => {
    const last = seen.current;
    const { adopted: answers, settled } = sourceState();
    if (last.round === round && last.ticket === ticket && last.answers === answers) return;
    setChecking(true);
    if (settled) {
      checkNow();
      return;
    }
    // A part still waits for its answer: the check follows when it answered, at the latest after the wait (TASK-145, F2).
    if (waiting.current === null) {
      waiting.current = setTimeout(() => {
        waiting.current = null;
        checkNow();
      }, SOURCES_WAIT_MS);
    }
  });
  useEffect(() => () => stopWaiting(), []);
  if (options === null || !options.summary) return null;

  const run = phase.kind === 'done' ? phase.run : null;
  const content = usable(run);
  const state = content ? points(content.state) : [];
  const open = content ? points(content.open) : [];
  const sources = phase.kind === 'done' || phase.kind === 'running' ? phase.started.sources : [];

  function stopWaiting() {
    if (waiting.current === null) return;
    clearTimeout(waiting.current);
    waiting.current = null;
  }

  // Takes every change noticed so far as checked from now on: by a check or by a new start, which reads the sources anew.
  function takeChanges() {
    stopWaiting();
    seen.current = { ...latest.current, answers: sourceState().adopted };
  }

  // Checks the shown summary for every change noticed so far, with the answers the sources adopted until now.
  function checkNow() {
    takeChanges();
    setNotice(null);
    void check();
  }

  // Every check of the shown summary goes through here. The answer of a check that is still the newest one ends the mark of a
  // pending check unless a source is still awaited, and goes into the state of the copy attempts (TASK-147, rule 12).
  function check(): Promise<Recheck> {
    copyEvent({ kind: 'check' });
    return recheck().then((answer) => {
      if (answer.kind !== 'checked' || !answer.valid()) return answer;
      copyEvent({ kind: 'answer', usable: usable(answer.run) !== null });
      if (waiting.current === null) setChecking(false);
      return answer;
    });
  }

  function summarize() {
    copyEvent({ kind: 'run' });
    setNotice(null);
    takeChanges();
    setChecking(false);
    bound.current = inputs;
    void start(() => startTicketSummary(api, project.id, ticket.number, language === 'en' ? 'en' : 'de'));
  }

  function plain(shown: Record<string, unknown>): string {
    const line = (point: Point) => {
      const refs = point.sources.map((id) => sources.find((s) => s.id === id)).filter((s): s is AssistSource => s !== undefined)
        .map((s) => `${s.id}: ${label(s)}`);
      return `- ${point.text}${refs.length > 0 ? ` (${refs.join('; ')})` : ''}`;
    };
    const opened = points(shown.open);
    return [t('assist.state'), ...points(shown.state).map(line), '', t('assist.open'),
      ...(opened.length > 0 ? opened.map(line) : [`- ${t('assist.noOpen')}`])].join('\n');
  }

  async function copy() {
    if (copyingNow.current || clipboardBusy()) return;
    copyingNow.current = true;
    const mine = ++copies.current;
    copyEvent({ kind: 'copy', attempt: mine });
    setCopying(true);
    setNotice(null);
    try {
      // Copied is only what the server still confirms; an invalid summary shows its reason instead of the preview. A check that
      // a newer one overtook copies nothing (TASK-143, F2); when a newer check overtook it, the state of the copy attempts says
      // whether the person may copy again: once the newest check confirmed it, never after a refusal since the click (TASK-144,
      // H1; TASK-145, F3; TASK-147, rule 12).
      const overtakenNow = () => copyEvent({ kind: 'overtaken', attempt: mine });
      const answer = await check();
      if (answer.kind === 'overtaken') {
        if (answer.by === 'check') overtakenNow();
        return;
      }
      const fresh = checkedContent(answer);
      if (fresh === null) {
        if (answer.overtaker() === 'check') overtakenNow();
        return;
      }
      const written = await writeClipboard(plain(fresh));
      // The notice belongs to the check that is still the newest one (TASK-144, F3); a check that began during the write decides
      // anew.
      const by = answer.overtaker();
      if (by === 'check') overtakenNow();
      else if (by === null) setNotice(written === 'written' ? { kind: 'success', text: t('assist.copied') } : { kind: 'info', text: t('assist.copyFailed') });
    } finally {
      copyingNow.current = false;
      setCopying(false);
    }
  }

  return (
    <section aria-labelledby="ticket-ai-summary" className="panel" data-testid="ticket-ai-summary">
      <h2 id="ticket-ai-summary">{t('assist.summaryTitle')}</h2>
      <p className="hint">{t('assist.summaryHint')}</p>
      <p className="actions">
        <button type="button" disabled={busy(phase)}
          onClick={summarize}>
          {t(content ? 'assist.summarizeAgain' : 'assist.summarize')}
        </button>
        {phase.kind === 'running' && <button type="button" className="secondary" onClick={() => void cancel()}>{t('assist.cancel')}</button>}
      </p>
      {busy(phase) && <p role="status" className="hint">{t('assist.running')}</p>}
      {phase.kind === 'problem' && <NoticeView notice={{ kind: 'info', text: problem(phase.problem) }} />}
      {run && runText(run, reason, t) !== null && <p role="status" className="mode-notice" data-testid="assist-result">{runText(run, reason, t)}</p>}
      {content && (
        <div data-testid="assist-summary" role="status">
          <p className="hint">{t('assist.preview')}</p>
          {checking && <p className="hint" data-testid="assist-checking">{t('assist.checking')}</p>}
          {run?.truncated && <p className="hint" data-testid="assist-truncated">{t('assist.truncated')}</p>}
          <h3>{t('assist.state')}</h3>
          <ul data-testid="assist-state">
            {state.map((point, index) => <li key={index}>{point.text} <SourceLinks ids={point.sources} sources={sources} /></li>)}
          </ul>
          <h3>{t('assist.open')}</h3>
          {open.length === 0 ? <p className="hint">{t('assist.noOpen')}</p> : (
            <ul data-testid="assist-open">
              {open.map((point, index) => <li key={index}>{point.text} <SourceLinks ids={point.sources} sources={sources} /></li>)}
            </ul>
          )}
          <p className="actions"><button type="button" className="secondary" disabled={copying || writing} aria-busy={copying || writing}
            onClick={() => void copy()}>{t('assist.copy')}</button></p>
          <NoticeView notice={copyAgain(attempts) && !checking ? { kind: 'info', text: t('assist.copyAgain') } : notice} />
        </div>
      )}
    </section>
  );
}

// The draft of an answer (rule 2): an optional short goal, then the text goes into the field of the answer. A text the person
// already wrote is replaced only on request. Questions and notes are for the person and never part of the answer.
export function AiDraft({ project, ticket, channel, body, onDraft }: {
  readonly project: Project;
  readonly ticket: Ticket;
  readonly channel: AssistChannel;
  readonly body: string;
  readonly onDraft: (text: string) => void;
}) {
  const { t } = useI18n();
  const { api } = useBrand();
  const problem = useAssistProblem();
  const reason = useAiReason();
  const options = useAssistOptions(project, ticket);
  const { phase, start, cancel, reset, recheck } = useAssistRun<AssistStarted>();
  const [goal, setGoal] = useState('');
  const [pending, setPending] = useState<string | null>(null);
  const [notice, setNotice] = useState<Notice | null>(null);
  // The text of the field as it is now: what the person typed while the draft was written counts, not the text at the start
  // (TASK-141, F2).
  const current = useRef(body);
  current.current = body;
  // TASK-148, F1: an execution is bound from the click on to the ticket, the channel and the goal. While it is under way the start
  // and the goal are locked; a change of them drops it with its held draft, and right before the text goes into the field the
  // inputs of the click are compared with the current ones.
  const inputs = `${project.id} ${ticket.number} ${channel} ${strip(goal)}`;
  const bound = useRef<string | null>(null);
  const live = useRef(inputs);
  live.current = inputs;
  const kept = useRef(false);
  kept.current = busy(phase) || pending !== null;
  useEffect(() => {
    if (kept.current && bound.current !== null && bound.current !== inputs) {
      bound.current = null;
      setPending(null);
      reset();
    }
  }, [inputs]);
  if (options === null || !options.replyDraft) return null;

  async function draft() {
    setNotice(null);
    setPending(null);
    const trimmed = strip(goal);
    const clicked = live.current;
    bound.current = clicked;
    // TASK-150, F1: the raw text of the reply field at the click. The draft goes in by itself only into a field that was blank
    // then and is unchanged to the character; any change while the draft was written keeps the draft ready with the reason.
    const fieldAtClick = current.current;
    const result = await start(() => startReplyDraft(api, project.id, ticket.number, channel, trimmed === '' ? null : trimmed));
    if (result === null || !stillBound(clicked, live.current, bound.current)) return;
    const content = usable(result.run);
    const text = content && typeof content.body === 'string' ? content.body : null;
    if (text === null) return;
    const arrival = draftArrival(fieldAtClick, current.current);
    if (arrival === 'insert') {
      onDraft(text);
      setNotice({ kind: 'success', text: t('assist.draftInserted') });
    } else {
      setPending(text);
      if (arrival === 'keep_changed') setNotice({ kind: 'info', text: t('assist.draftFieldChanged') });
    }
  }

  // A held draft replaces the own text only on request and only while the server still confirms it (TASK-141, F3). A check that
  // a newer check, a new draft or discarding overtook changes neither the text field nor the held draft (TASK-143, F2).
  async function replace() {
    setNotice(null);
    const clicked = bound.current;
    if (!stillBound(clicked, live.current, bound.current)) return;
    // TASK-149, F1: the decision of the person refers to the text they saw at the click. What they typed while the server checked
    // is never overwritten; the draft stays ready and a new click asks again.
    const seen = current.current;
    const check = await recheck();
    if (check.kind === 'overtaken' || !check.valid() || !stillBound(clicked, live.current, bound.current)) return;
    const fresh = usable(check.run);
    const text = fresh && typeof fresh.body === 'string' ? fresh.body : null;
    if (text !== null && current.current !== seen) {
      setNotice({ kind: 'info', text: t('assist.draftTextChanged') });
      return;
    }
    setPending(null);
    if (text === null) return;
    onDraft(text);
    setNotice({ kind: 'success', text: t('assist.draftInserted') });
  }

  function keys(event: KeyboardEvent<HTMLDivElement>) {
    // Enter in the goal starts the draft, never the check or the sending of the answer around it.
    if (event.key === 'Enter' && (event.target as HTMLElement).tagName === 'INPUT') {
      event.preventDefault();
      if (!busy(phase)) void draft();
    }
  }

  const run = phase.kind === 'done' ? phase.run : null;
  const content = usable(run);
  const questions = content && Array.isArray(content.questions) ? content.questions.filter((q): q is string => typeof q === 'string') : [];
  const notes = content && Array.isArray(content.notes) ? content.notes.filter((n): n is string => typeof n === 'string') : [];

  return (
    <div className="assist-draft" data-testid={`assist-draft-${channel}`} onKeyDown={keys}>
      <TextField label={t('assist.goal')} hint={t('assist.goalHint')} value={goal} onChange={setGoal} maxLength={500} disabled={busy(phase)} />
      <p className="actions">
        <button type="button" className="secondary" disabled={busy(phase)} onClick={() => void draft()}>{t('assist.draft')}</button>
        {phase.kind === 'running' && <button type="button" className="secondary" onClick={() => void cancel()}>{t('assist.cancel')}</button>}
      </p>
      {busy(phase) && <p role="status" className="hint">{t('assist.running')}</p>}
      {phase.kind === 'problem' && <NoticeView notice={{ kind: 'info', text: problem(phase.problem) }} />}
      {run && runText(run, reason, t) !== null && <p role="status" className="mode-notice" data-testid="assist-result">{runText(run, reason, t)}</p>}
      {pending !== null && (
        <p className="actions" data-testid="assist-replace">
          <span className="hint">{t('assist.draftReady')}</span>{' '}
          <button type="button" className="secondary" onClick={() => void replace()}>{t('assist.replace')}</button>
          <button type="button" className="secondary" onClick={() => { setPending(null); reset(); }}>{t('assist.discard')}</button>
        </p>
      )}
      <NoticeView notice={notice} />
      {content && run?.truncated && <p className="hint" data-testid="assist-truncated">{t('assist.truncated')}</p>}
      {(questions.length > 0 || notes.length > 0) && (
        <div className="hint" data-testid="assist-notes">
          <p>{t('assist.forYou')}</p>
          <ul>
            {questions.map((question, index) => <li key={`q${index}`}>{t('assist.question', { text: question })}</li>)}
            {notes.map((note, index) => <li key={`n${index}`}>{note}</li>)}
          </ul>
        </div>
      )}
    </div>
  );
}
