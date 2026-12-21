// The success rule of the browser measurement (TASK-168, F1). It is kept apart from the browser run so that a test can feed it
// answers a browser would produce. A class meets its target only when its repetitions are valid values: an answer that
// shows no hit where hits must be ("Keine Treffer") is no valid value, a repetition that never showed its answer is a
// failure, and the run ends with a failing status when any class does not meet its target, a page error happened or a
// class has no value at all.

/** Share of the attempts (warm up included) that may be failures or empty answers before the class is "failed". */
export const ERROR_LIMIT = 0.05;

export const STATUS_TEXT: Record<string, string> = {
  met: 'Ziel erfüllt',
  target_missed: 'Ziel verfehlt',
  insufficient: 'zu wenige gültige Werte',
  failed: 'Fehler oder leere Antworten',
  no_values: 'keine Werte',
};

export type ClassStatus = 'met' | 'target_missed' | 'insufficient' | 'failed' | 'no_values';

export function judgeClass({ valid, failures, empty, attempts, repetitions, p95, target, errorLimit = ERROR_LIMIT }: {
  valid: number; failures: number; empty: number; attempts: number; repetitions: number; p95: number | null; target: number;
  /** Share of the attempts that may fail or answer without a hit; short profiles with a small stock loosen it, never the target. */
  errorLimit?: number;
}): ClassStatus {
  if (valid === 0 || p95 === null) return 'no_values';
  if (failures + empty > errorLimit * attempts) return 'failed';
  // The valid values must be at least the share the error limit leaves (90 percent at the default of 5 percent).
  if (valid < Math.max(0, 1 - 2 * errorLimit) * repetitions) return 'insufficient';
  return p95 <= target ? 'met' : 'target_missed';
}

/** Everything that stops the run from passing, as sentences for the log and the result file. */
export function problemsOf(rows: readonly { class: string; status: string; samples: number; failures: number; empty: number }[],
  pageErrors: readonly string[], expectedClasses: number): string[] {
  const problems: string[] = [];
  if (rows.length !== expectedClasses) problems.push(`${rows.length} of ${expectedClasses} classes were measured`);
  for (const row of rows) {
    if (row.status !== 'met') {
      problems.push(`${row.class}: ${STATUS_TEXT[row.status] ?? row.status} (${row.samples} valid, ${row.failures} failures, ${row.empty} empty)`);
    }
  }
  for (const message of pageErrors) problems.push(`page error: ${message}`);
  return problems;
}

export function percentile(values: readonly number[], share: number): number | null {
  const ordered = [...values].sort((a, b) => a - b);
  return ordered.length === 0 ? null : (ordered[Math.max(0, Math.ceil(share * ordered.length) - 1)] ?? null);
}

export const round = (value: number | null): number | null => (value === null ? null : Math.round(value * 10) / 10);

/** The end of a run: its problems and the exit status the script has to end with (1 whenever there is a problem). */
export function conclude(rows: Parameters<typeof problemsOf>[0], pageErrors: readonly string[], expectedClasses: number,
  log: { error(message: string): void }): { problems: string[]; passed: boolean; exitCode: 0 | 1 } {
  const problems = problemsOf(rows, pageErrors, expectedClasses);
  if (problems.length > 0) log.error(`the browser measurement did not pass:\n  ${problems.join('\n  ')}`);
  return { problems, passed: problems.length === 0, exitCode: problems.length === 0 ? 0 : 1 };
}
