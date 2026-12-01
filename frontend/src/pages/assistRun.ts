import { useEffect, useRef, useState } from 'react';
import { cancelAiRun, readAiRun, type AiRun, type Result } from '../api/product.ts';
import type { ProblemInfo } from '../api/problem.ts';
import { useBrand } from '../brand/BrandProvider.tsx';
import type { useI18n } from '../i18n/I18nProvider.tsx';

// The course of one execution of the AI assistance (TASK-126, shared with TASK-127): started, read until it ended, read again
// before a suggestion is used. A later start or leaving the page drops the answers of an earlier one.

// `starting` is the time from the click until the start answered (TASK-148, F1): the execution counts as running from the click
// on, so the start and every input it is bound to stay locked until it ended.
export type AssistPhase<S> =
  | { readonly kind: 'idle' }
  | { readonly kind: 'starting' }
  | { readonly kind: 'running'; readonly started: S; readonly run: AiRun | null }
  | { readonly kind: 'done'; readonly started: S; readonly run: AiRun }
  | { readonly kind: 'problem'; readonly problem: ProblemInfo };

type Started = { readonly runId: string };

// What overtook a check (TASK-144, H1): `check` when only a newer check of the same execution began, `run` when a later start,
// a cancel, a reset or leaving the page came first.
export type Overtaker = 'check' | 'run';

// The answer of a check of a finished execution (TASK-143, F2): `overtaken` when a newer check, a later start, a reset or leaving
// the page came first, else `checked` with the run as the server reads it now. `valid()` tells right before an effect whether
// the check still is the newest one, `overtaker()` what came first when it no longer is (TASK-144).
export type Recheck =
  | { readonly kind: 'overtaken'; readonly by: Overtaker }
  | { readonly kind: 'checked'; readonly run: AiRun | null; readonly valid: () => boolean; readonly overtaker: () => Overtaker | null };
type Finished<S> = { readonly started: S; readonly run: AiRun } | null;
type Reason = (code: string | null | undefined) => string;
type Translate = ReturnType<typeof useI18n>['t'];

// Starts an execution and reads it until it ended; a later start or leaving the page drops the answers of an earlier one.
// A finished execution can be read again: the server checks its suggestion against the sources as they are now (TASK-141, F3).
export function useAssistRun<S extends Started>() {
  const { api } = useBrand();
  const [phase, setPhaseState] = useState<AssistPhase<S>>({ kind: 'idle' });
  const current = useRef<AssistPhase<S>>(phase);
  const round = useRef(0);
  // Numbers every check of a finished execution (TASK-142, F2): only the answer of the newest one counts.
  const checks = useRef(0);
  useEffect(() => () => {
    round.current += 1;
  }, []);

  function setPhase(next: AssistPhase<S>) {
    current.current = next;
    setPhaseState(next);
  }

  async function start(begin: () => Promise<Result<S>>): Promise<Finished<S>> {
    const mine = ++round.current;
    setPhase({ kind: 'starting' });
    const started = await begin();
    if (mine !== round.current) return null;
    if (started.kind !== 'ok') {
      setPhase({ kind: 'problem', problem: started.problem });
      return null;
    }
    const value = started.data.value;
    setPhase({ kind: 'running', started: value, run: null });
    for (;;) {
      const read = await readAiRun(api, value.runId);
      if (mine !== round.current) return null;
      if (read.kind !== 'ok') {
        setPhase({ kind: 'problem', problem: read.problem });
        return null;
      }
      const run = read.data.value;
      if (run.state !== 'queued' && run.state !== 'running') {
        setPhase({ kind: 'done', started: value, run });
        return { started: value, run };
      }
      setPhase({ kind: 'running', started: value, run });
      await new Promise((resolve) => setTimeout(resolve, 700));
      if (mine !== round.current) return null;
    }
  }

  async function cancel() {
    if (phase.kind !== 'running') return;
    const id = phase.started.runId;
    round.current += 1;
    const result = await cancelAiRun(api, id);
    setPhase(result.kind === 'ok' ? { kind: 'done', started: phase.started, run: result.data.value } : { kind: 'idle' });
  }

  function reset() {
    round.current += 1;
    setPhase({ kind: 'idle' });
  }

  // Reads the finished execution again. The answer is `checked` with the run, or with null when nothing was finished or the
  // reading failed; an answer that no longer counts comes without content and with its reason. Every check has a number of its
  // own (TASK-142, F2). A check that a newer check, a later start, a reset or leaving the page overtook ends as `overtaken`
  // (TASK-143, F2): it changes nothing, and the caller does nothing with it either, neither display nor clipboard, text field,
  // editor or a held draft. `valid()` tells the caller right before its own effect whether the check still is the newest one.
  function recheck(): Promise<Recheck> {
    const shown = current.current;
    const mine = round.current;
    const check = ++checks.current;
    const overtaker = (): Overtaker | null => (mine !== round.current ? 'run' : check !== checks.current ? 'check' : null);
    const valid = () => overtaker() === null;
    if (shown.kind !== 'done') return Promise.resolve({ kind: 'checked', run: null, valid, overtaker });
    return readAiRun(api, shown.started.runId).then((read): Recheck => {
      const by = overtaker() ?? (current.current !== shown ? 'run' : null);
      if (by !== null) return { kind: 'overtaken', by };
      if (read.kind !== 'ok') {
        setPhase({ kind: 'problem', problem: read.problem });
        return { kind: 'checked', run: null, valid, overtaker };
      }
      setPhase({ kind: 'done', started: shown.started, run: read.data.value });
      return { kind: 'checked', run: read.data.value, valid, overtaker };
    });
  }

  // Whether the phase is still the one shown: an answer that arrives later belongs to it only then.
  const stillShown = (phase: AssistPhase<S>) => current.current === phase;

  return { phase, start, cancel, reset, recheck, stillShown };
}

// Whether an execution is under way, from the click on until it ended (TASK-148, F1): the start and its bound inputs are locked.
export const busy = (phase: AssistPhase<unknown>): boolean => phase.kind === 'starting' || phase.kind === 'running';

// The content of a check that is still the newest one and whose suggestion still counts, else null (TASK-143, F2).
export function checkedContent(check: Recheck): Record<string, unknown> | null {
  return check.kind === 'checked' && check.valid() ? usable(check.run) : null;
}

// The content of a suggestion that still counts, else null.
export function usable(run: AiRun | null): Record<string, unknown> | null {
  return run !== null && run.state === 'succeeded' && !run.invalid && run.content ? run.content as Record<string, unknown> : null;
}

// What the person reads about an execution that ended without a usable suggestion, or null when it has one.
export function runText(run: AiRun, reason: Reason, t: Translate): string | null {
  if (run.state === 'succeeded' && run.invalid) return t('assist.invalid', { reason: reason(run.invalid) });
  if (run.state === 'cancelled') return t('assist.cancelled');
  if (run.state !== 'succeeded') return t('assist.failed', { reason: reason(run.code ?? run.state) });
  return null;
}
