import { useEffect, useRef, useState } from 'react';
import type { ProblemInfo } from '../api/problem.ts';
import {
  readRequirementAssist, readRequirementTakeover, startRequirementReview, type Requirement, type RequirementReviewSource,
  type RequirementReviewStarted,
} from '../api/product.ts';
import { clipboardBusy, useClipboardBusy, writeClipboard } from '../app/clipboard.ts';
import { NoticeView, type Notice } from '../app/ui.tsx';
import { useBrand } from '../brand/BrandProvider.tsx';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { useAiProblem, useAiReason } from './AiPage.tsx';
import { busy, runText, usable, useAssistRun } from './assistRun.ts';
import { stillBound } from './clickState.ts';
import { bind, fieldOf, findingsOf, proposalFor, type BoundProposal, type Finding, type Proposal } from './requirementProposal.ts';

// The AI review of a requirement (TASK-127, rule 1): findings on the shown revision with passage, reason and proposal. A
// proposal goes only into the editor, after the server confirmed the suggestion once more; the AI approves nothing and changes
// no status. Every text of the model is shown as text.
//
// TASK-147: the start names the version of the shown requirement for its current revision, and a proposal goes into the editor
// only for exactly that version (F2). Before the editor opens, the server reads the suggestion once more and checks the current
// revision and version, `requirement.edit`, the status and the write right of the target field (F3). In the history an older
// revision can be reviewed; its findings can only be copied.
//
// TASK-148, F1: an execution is bound from the click on to the requirement, the shown revision, its version and the language of
// the interface. While it is under way the start is locked; any change of these inputs drops it, and right before a proposal goes
// into the editor the inputs of the click are compared with the current ones.

const PROBLEMS: Readonly<Record<string, MessageKey>> = {
  'assist.no_sources': 'assist.noSources',
  'requirement.revision_not_found': 'assist.review.revisionGone',
  'requirement.version_conflict': 'assist.review.changed',
  'requirement.precondition_required': 'assist.review.changed',
  'assist.review_not_current': 'assist.review.notCurrent',
  'requirement.discarded': 'assist.review.discarded',
  'auth.forbidden': 'assist.review.noWrite',
};

function useReviewProblem(): (problem: ProblemInfo) => string {
  const { t } = useI18n();
  const ai = useAiProblem();
  return (problem) => {
    const key = problem.code !== null ? PROBLEMS[problem.code] : undefined;
    return key ? t(key) : ai(problem);
  };
}

const kindKey = (kind: string): MessageKey => `assist.review.kind.${kind}` as MessageKey;

function useSourceLabel(): (source: RequirementReviewSource) => string {
  const { t } = useI18n();
  return (source) => (source.part === 'criterion' && source.criterion !== null
    ? t('assist.review.source.criterion', { criterion: source.criterion })
    : t(`assist.review.source.${source.part}` as MessageKey));
}

const writable = (requirement: Requirement, field: string) => (requirement.access.writableFields as readonly string[]).includes(field);

export function RequirementAiReview({ requirement, revision = requirement.revision, onTakeOver, onStale }: {
  readonly requirement: Requirement;
  /** The shown revision: the current one, or an older one in the history, whose findings can only be copied. */
  readonly revision?: number;
  /** Absent: no take over into the editor. */
  readonly onTakeOver?: (proposal: BoundProposal) => void;
  /** The requirement changed since it was shown (412): it is read again. */
  readonly onStale?: () => void;
}) {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const problem = useReviewProblem();
  const reason = useAiReason();
  const label = useSourceLabel();
  const { phase, start, cancel, reset, recheck } = useAssistRun<RequirementReviewStarted>();
  const [allowed, setAllowed] = useState<boolean | null>(null);
  const [notice, setNotice] = useState<Notice | null>(null);
  // One write of the AI assistance into the clipboard for the whole page (TASK-145, F1).
  const writing = useClipboardBusy();
  // Numbers the take overs: only the newest one while this view is shown may open the editor.
  const takes = useRef(0);
  useEffect(() => () => {
    takes.current += 1;
  }, []);
  const current = revision === requirement.revision;
  // The inputs of the click and the inputs as they are now (TASK-148, F1).
  // An older revision is bound without the version, which only names the current one.
  const inputs = current ? `${requirement.id} ${revision} current ${requirement.version} ${language}` : `${requirement.id} ${revision} older ${language}`;
  const bound = useRef<string | null>(null);
  const live = useRef(inputs);
  live.current = inputs;
  // Texts after an answer in the language shown then, not the one of the click.
  const say = useRef(t);
  say.current = t;
  const underWay = useRef(false);
  underWay.current = busy(phase);
  useEffect(() => {
    if (underWay.current && bound.current !== null && bound.current !== inputs) {
      bound.current = null;
      takes.current += 1;
      reset();
    }
  }, [inputs]);
  useEffect(() => {
    let alive = true;
    setAllowed(null);
    void readRequirementAssist(api, requirement.id, revision).then((result) => {
      if (alive) setAllowed(result.kind === 'ok' && result.data.value.review);
    });
    return () => {
      alive = false;
    };
  }, [api, requirement.id, revision]);
  if (allowed !== true) return null;

  const run = phase.kind === 'done' ? phase.run : null;
  const content = usable(run);
  const findings = findingsOf(content);
  const sources = phase.kind === 'done' || phase.kind === 'running' ? phase.started.sources : [];
  // A proposal goes into the editor only for the current revision at exactly the shown version, which the person may change.
  const editable = onTakeOver !== undefined && current && requirement.access.edit && requirement.status !== 'discarded' && phase.kind === 'done'
    && phase.started.revision === requirement.revision && phase.started.version === requirement.version;
  const place = (finding: Finding) => (editable ? proposalFor(finding, requirement.content, (field) => writable(requirement, field), sources) : null);

  // The start names the version of the shown requirement for the current revision; a newer one answers 412, and the
  // requirement is read again (TASK-147, F2).
  function begin() {
    setNotice(null);
    takes.current += 1;
    bound.current = inputs;
    void start(async () => {
      const started = await startRequirementReview(api, requirement.id, revision, current ? requirement.version : null, language === 'en' ? 'en' : 'de');
      if (started.kind !== 'ok' && started.problem.status === 412) onStale?.();
      return started;
    });
  }

  async function takeOver(index: number, proposal: Proposal) {
    if (phase.kind !== 'done' || onTakeOver === undefined) return;
    setNotice(null);
    const mine = ++takes.current;
    const field = fieldOf(proposal);
    const shown = { revision: requirement.revision, version: requirement.version };
    const clicked = inputs;
    // Only what the server still confirms for the revision as it is now, with the right to change exactly this field, goes into
    // the editor (prüffall A09; TASK-147, F3); a newer take over or start, or leaving the view, takes nothing over.
    const answer = await readRequirementTakeover(api, requirement.id, phase.started.runId, field);
    if (mine !== takes.current) return;
    if (answer.kind !== 'ok') {
      // A newer version is read again and named by the page; any other refusal is named here, and the suggestion is read again.
      if (answer.problem.status === 412 && onStale !== undefined) return onStale();
      setNotice({ kind: 'info', text: problem(answer.problem) });
      void recheck();
      return;
    }
    const value = answer.data.value;
    const finding = value.revision === shown.revision && value.version === shown.version ? findingsOf(value.content)[index] : undefined;
    const fresh = finding === undefined ? null : place(finding);
    if (fresh === null || fieldOf(fresh) !== field) return setNotice({ kind: 'info', text: say.current('assist.review.gone') });
    // The requirement as it is shown now right before the insertion (TASK-148, F1): a reload meanwhile takes nothing over.
    if (!stillBound(clicked, live.current, bound.current)) return setNotice({ kind: 'info', text: say.current('assist.review.gone') });
    // The proposal goes on together with the state the server confirmed it for, so the editor can check it where it writes (TASK-153, F1).
    onTakeOver(bind(fresh, requirement));
  }

  async function copy(finding: Finding) {
    if (clipboardBusy()) return;
    setNotice(null);
    const written = await writeClipboard(finding.suggestion ?? '');
    setNotice(written === 'written' ? { kind: 'success', text: t('assist.review.copied') } : { kind: 'info', text: t('assist.copyFailed') });
  }

  return (
    <section aria-labelledby="requirement-ai-title" className="panel" data-testid="requirement-ai">
      <h2 id="requirement-ai-title">{t('assist.review.title')}</h2>
      <p className="hint">{t('assist.review.hint', { revision })}</p>
      {!current && <p className="hint" data-testid="requirement-ai-older">{t('assist.review.older', { revision: requirement.revision })}</p>}
      <p className="actions">
        <button type="button" disabled={busy(phase)} data-testid="requirement-ai-start" onClick={begin}>
          {t(content ? 'assist.review.again' : 'assist.review.start')}
        </button>
        {phase.kind === 'running' && <button type="button" className="secondary" onClick={() => void cancel()}>{t('assist.cancel')}</button>}
      </p>
      {busy(phase) && <p role="status" className="hint">{t('assist.running')}</p>}
      {phase.kind === 'problem' && !(phase.problem.status === 412 && onStale !== undefined) && <NoticeView notice={{ kind: 'info', text: problem(phase.problem) }} />}
      {run && runText(run, reason, t) !== null && <p role="status" className="mode-notice" data-testid="assist-result">{runText(run, reason, t)}</p>}
      {content && (
        <div data-testid="requirement-ai-findings" role="status">
          <p className="hint">{t('assist.preview')}</p>
          {findings.length === 0 ? <p className="hint">{t('assist.review.none')}</p> : (
            <ol className="stack">
              {findings.map((finding, index) => {
                const proposal = place(finding);
                const shown = finding.sources.map((id) => sources.find((source) => source.id === id)).filter((s): s is RequirementReviewSource => s !== undefined);
                return (
                  <li key={index} className="card stack" data-testid="requirement-ai-finding" data-kind={finding.kind}>
                    <strong>{t(kindKey(finding.kind))}</strong>
                    <span data-testid="requirement-ai-location">{t('assist.review.location', { text: finding.location })}</span>
                    <span>{t('assist.review.reason', { text: finding.reason })}</span>
                    {finding.suggestion !== null && <span data-testid="requirement-ai-suggestion">{t('assist.review.suggestion', { text: finding.suggestion })}</span>}
                    {shown.length > 0 && <span className="hint">{t('assist.review.sources', { sources: shown.map((s) => `${s.id}: ${label(s)}`).join('; ') })}</span>}
                    {finding.suggestion !== null && (
                      <span className="actions">
                        {proposal !== null && (
                          <button type="button" data-testid="requirement-ai-take" onClick={() => void takeOver(index, proposal)}>{t('assist.review.takeOver')}</button>
                        )}
                        <button type="button" className="secondary" disabled={writing} aria-busy={writing}
                          onClick={() => void copy(finding)}>{t('assist.review.copy')}</button>
                        {proposal === null && editable && <span className="hint" data-testid="requirement-ai-copy-only">{t('assist.review.onlyCopy')}</span>}
                      </span>
                    )}
                  </li>
                );
              })}
            </ol>
          )}
          <NoticeView notice={notice} />
        </div>
      )}
    </section>
  );
}
