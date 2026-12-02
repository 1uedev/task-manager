import { useEffect, useRef, useState } from 'react';
import type { ProblemInfo } from '../api/problem.ts';
import {
  readWikiAiResult, readWikiAssist, startWikiRevision, type WikiDocument, type WikiLanguage, type WikiRevisionGoal, type WikiRevisionResult,
  type WikiRevisionStarted,
} from '../api/product.ts';
import { NoticeView, SelectField, TextField, type Notice } from '../app/ui.tsx';
import { useBrand } from '../brand/BrandProvider.tsx';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { useAiProblem, useAiReason } from './AiPage.tsx';
import { busy, runText, usable, useAssistRun } from './assistRun.ts';
import { blocksOf, diffBlocks, type DocNode } from './wikiDiff.ts';
import { strip } from './visibleText.ts';
import { DiffView } from './WikiDiffView.tsx';

// The AI revision of a wiki draft (TASK-127, rule 2): a section or the whole version of the saved draft with a goal. The result
// is shown as a comparison of the section before and after; taking it over only puts the whole document the server assembled
// into the editor, which then has an unsaved change. Saving works as before, publishing stays a separate action.
//
// TASK-147: the result goes into the editor only when, right before the insertion, the editor still shows exactly what it
// showed at the click on "Übernehmen" (F1), and comparison and result belong to the section, goal and own goal they were
// asked for: changing one of them drops both, also a result that is still being read (F9).
//
// TASK-148, F1: an execution is bound from the click on to every input its start is made of: page, language version, section,
// goal, own goal and the base revision. From the click until it ended the start and the choices are locked; any change that is
// still possible drops it with its start answer, its result and a running take over, and right before the insertion the inputs
// of the click are compared with the current ones as well as the editor.

const GOALS: readonly WikiRevisionGoal[] = ['shorter', 'clearer', 'factual', 'custom'];
const PROBLEMS: Readonly<Record<string, MessageKey>> = {
  'assist.no_sources': 'assist.wiki.empty',
  'assist.not_ready': 'assist.running',
  'wiki.section_changed': 'assist.wiki.stale',
  'wiki.version_conflict': 'assist.wiki.stale',
  'wiki.page_archived': 'wiki.error.archived',
};

function useRevisionProblem(): (problem: ProblemInfo) => string {
  const { t } = useI18n();
  const ai = useAiProblem();
  return (problem) => {
    const key = problem.code !== null ? PROBLEMS[problem.code] : undefined;
    return key ? t(key) : ai(problem);
  };
}

const plain = (node: DocNode): string => (node.text ?? '') + (node.content ?? []).map(plain).join('');

/** The headings at the top of a document with their number as the server counts the sections. */
export function sectionsOf(document: WikiDocument): { readonly section: number; readonly heading: string }[] {
  const blocks = ((document as DocNode).content ?? []).filter((block) => block.type === 'heading');
  return blocks.map((block, index) => ({ section: index + 1, heading: strip(plain(block)) }));
}

/** The inputs an execution is bound to from the click on (TASK-148, F1). */
interface Binding {
  readonly pageId: string;
  readonly language: WikiLanguage;
  readonly section: string;
  readonly goal: WikiRevisionGoal;
  readonly own: string | null;
  readonly revision: number;
}

const sameBinding = (a: Binding | null, b: Binding) => a !== null && a.pageId === b.pageId && a.language === b.language && a.section === b.section
  && a.goal === b.goal && a.own === b.own && a.revision === b.revision;

/** What the editor shows when nothing of it is unsaved: the saved revision it builds on and its document as JSON. */
export interface EditorShown { readonly revision: number; readonly document: string }

export function WikiAiRevision({ pageId, language, base, dirty, blocked, shown, onTakeOver }: {
  readonly pageId: string;
  readonly language: WikiLanguage;
  /** The saved draft the editor shows; the revision works on it. */
  readonly base: { readonly revision: number; readonly content: WikiDocument };
  readonly dirty: boolean;
  /** A conflict or a running save. */
  readonly blocked: boolean;
  /** Reads the editor as it is at this moment: null while a save runs, a conflict is open or own input is unsaved (F1). */
  readonly shown: () => EditorShown | null;
  readonly onTakeOver: (document: WikiDocument) => void;
}) {
  const { t } = useI18n();
  const { api } = useBrand();
  const problem = useRevisionProblem();
  const reason = useAiReason();
  const { phase, start, cancel, reset } = useAssistRun<WikiRevisionStarted>();
  const [allowed, setAllowed] = useState<boolean | null>(null);
  const [section, setSection] = useState('');
  const [goal, setGoal] = useState<WikiRevisionGoal>('shorter');
  const [own, setOwn] = useState('');
  const [ownError, setOwnError] = useState<string | null>(null);
  const [result, setResult] = useState<WikiRevisionResult | null>(null);
  const [notice, setNotice] = useState<Notice | null>(null);
  const round = useRef(0);
  // The inputs of the click and the inputs as they are now (TASK-148, F1).
  const bound = useRef<Binding | null>(null);
  const live = useRef<Binding>({ pageId, language, section, goal, own: null, revision: base.revision });
  live.current = { pageId, language, section, goal, own: goal === 'custom' ? strip(own) : null, revision: base.revision };
  useEffect(() => {
    let alive = true;
    setAllowed(null);
    void readWikiAssist(api, pageId, language).then((answer) => {
      if (alive) setAllowed(answer.kind === 'ok' && answer.data.value.revision);
    });
    return () => {
      alive = false;
      round.current += 1;
    };
  }, [api, pageId, language]);
  // Another page, language version or base revision while an execution is under way drops it (TASK-148, F1); a result that is
  // already shown stays as a stale comparison that cannot be taken over.
  const drop = useRef<() => void>(() => undefined);
  const underWay = useRef(false);
  underWay.current = busy(phase);
  useEffect(() => {
    if (underWay.current && bound.current !== null && !sameBinding(bound.current, live.current)) drop.current();
  }, [pageId, language, base.revision]);
  if (allowed !== true) return null;

  const sections = sectionsOf(base.content);
  const run = phase.kind === 'done' ? phase.run : null;

  // A changed section, goal or own goal drops the comparison and every answer still read for the earlier choice (F9), also while
  // the start has not answered yet (TASK-148, F1).
  function choose<T>(set: (value: T) => void): (value: T) => void {
    return (value) => {
      set(value);
      discard();
    };
  }

  async function begin() {
    setNotice(null);
    setResult(null);
    if (goal === 'custom' && strip(own) === '') return setOwnError(t('assist.wiki.ownMissing'));
    setOwnError(null);
    const mine = ++round.current;
    const binding = live.current;
    bound.current = binding;
    const done = await start(() => startWikiRevision(api, binding.pageId, binding.language, binding.revision,
      binding.section === '' ? null : Number(binding.section), binding.goal, binding.own));
    if (done === null || mine !== round.current || !sameBinding(bound.current, live.current) || usable(done.run) === null) return;
    const read = await readWikiAiResult(api, binding.pageId, binding.language, done.started.runId);
    if (mine !== round.current || !sameBinding(bound.current, live.current)) return;
    if (read.kind !== 'ok') return setNotice({ kind: 'info', text: problem(read.problem) });
    setResult(read.data.value);
  }

  // The server reads the suggestion once more with every check and assembles it into the draft as it is now; only a result for
  // exactly the revision the editor shows, without own unsaved input, goes into the editor. What the editor showed at the click
  // is compared once more right before the insertion: a save, a conflict, own input in title, content or alignment, or another
  // document meanwhile leave the editor as it is (F1).
  async function takeOver() {
    const clicked = shown();
    const binding = bound.current;
    if (phase.kind !== 'done' || clicked === null || result === null || result.revision !== clicked.revision || binding === null) return;
    setNotice(null);
    const mine = ++round.current;
    const read = await readWikiAiResult(api, binding.pageId, binding.language, phase.started.runId);
    if (mine !== round.current) return;
    if (read.kind !== 'ok') {
      setResult(null);
      return setNotice({ kind: 'info', text: problem(read.problem) });
    }
    if (read.data.value.revision !== clicked.revision) {
      setResult(null);
      return setNotice({ kind: 'info', text: t('assist.wiki.stale') });
    }
    const now = shown();
    if (now === null || now.revision !== clicked.revision || now.document !== clicked.document) {
      return setNotice({ kind: 'info', text: t('assist.wiki.changedMeanwhile') });
    }
    // The inputs of the click once more right before the insertion (TASK-148, F1).
    if (!sameBinding(binding, live.current) || bound.current !== binding) return setNotice({ kind: 'info', text: t('assist.wiki.choiceChanged') });
    onTakeOver(read.data.value.document as unknown as WikiDocument);
    setResult(null);
    reset();
    setNotice({ kind: 'success', text: t('assist.wiki.taken') });
  }

  function discard() {
    round.current += 1;
    bound.current = null;
    setResult(null);
    setNotice(null);
    reset();
  }
  drop.current = discard;

  const current = result !== null && result.revision === base.revision;
  return (
    <section aria-labelledby="wiki-ai-title" className="card stack" data-testid="wiki-ai">
      <h3 id="wiki-ai-title">{t('assist.wiki.title')}</h3>
      <p className="hint">{t('assist.wiki.hint')}</p>
      <SelectField label={t('assist.wiki.section')} value={section} onChange={choose(setSection)} disabled={busy(phase)}
        options={[{ value: '', label: t('assist.wiki.whole') },
          ...sections.map((item) => ({ value: String(item.section), label: t('assist.wiki.sectionOption', { heading: item.heading }) }))]} />
      <SelectField label={t('assist.wiki.goal')} value={goal} onChange={choose((value: string) => setGoal(value as WikiRevisionGoal))}
        disabled={busy(phase)}
        options={GOALS.map((value) => ({ value, label: t(`assist.wiki.goal.${value}` as MessageKey) }))} />
      {goal === 'custom' && (
        <TextField label={t('assist.wiki.own')} hint={t('assist.wiki.ownHint')} value={own} onChange={choose(setOwn)} maxLength={500} error={ownError}
          disabled={busy(phase)} />
      )}
      {dirty && <p className="hint" data-testid="wiki-ai-dirty">{t('assist.wiki.dirty')}</p>}
      <p className="actions">
        <button type="button" className="secondary" disabled={busy(phase) || dirty || blocked} data-testid="wiki-ai-start"
          onClick={() => void begin()}>{t('assist.wiki.start')}</button>
        {phase.kind === 'running' && <button type="button" className="secondary" onClick={() => void cancel()}>{t('assist.cancel')}</button>}
      </p>
      {busy(phase) && <p role="status" className="hint">{t('assist.running')}</p>}
      {phase.kind === 'problem' && <NoticeView notice={{ kind: 'info', text: problem(phase.problem) }} />}
      {run && runText(run, reason, t) !== null && <p role="status" className="mode-notice" data-testid="assist-result">{runText(run, reason, t)}</p>}
      {result !== null && (
        <div className="stack" data-testid="wiki-ai-result" role="status">
          <p className="hint">{t('assist.preview')}</p>
          <p className="hint">{t('assist.wiki.compare', { part: result.heading === null ? t('assist.wiki.whole') : result.heading })}</p>
          <div lang={language}>
            <DiffView entries={diffBlocks(blocksOf(result.original as DocNode), blocksOf(result.revised as DocNode))} testId="wiki-ai-diff" lang={language} />
          </div>
          {result.notes.length > 0 && (
            <div className="hint" data-testid="wiki-ai-notes">
              <p>{t('assist.wiki.notes')}</p>
              <ul>{result.notes.map((note, index) => <li key={index}>{note}</li>)}</ul>
            </div>
          )}
          {!current && <p className="hint">{t('assist.wiki.stale')}</p>}
          <p className="actions">
            <button type="button" disabled={dirty || blocked || !current} data-testid="wiki-ai-take" onClick={() => void takeOver()}>{t('assist.wiki.takeOver')}</button>
            <button type="button" className="secondary" onClick={discard}>{t('assist.wiki.discard')}</button>
          </p>
        </div>
      )}
      <NoticeView notice={notice} />
    </section>
  );
}
