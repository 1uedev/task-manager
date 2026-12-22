// The success rule of the browser measurement (TASK-168, F1). It is kept apart from the browser run so that a test can feed it
// answers a browser would produce. A class meets its target only when its repetitions are valid values: an answer that
// shows no hit where hits must be ("Keine Treffer") is no valid value, a repetition that never showed its answer is a
// failure, and the run ends with a failing status when any class does not meet its target, a page error happened or a
// class has no value at all.

/** Share of the attempts (warm up included) that may fail (no answer in time) before the class is "failed". A profile never loosens it. */
export const FAILURE_LIMIT = 0.05;
/** Share of the attempts that may answer without a hit, when the profile says nothing (the reference stock). */
export const EMPTY_LIMIT = 0.05;

/** The classes of the browser measurement, fixed here and not derived from the script that builds them (TASK-169, H1). */
export const BROWSER_CLASSES = ['Tickets ein Wort', 'Wiki ein Wort', 'Anforderung ein Wort', 'Übersicht Alle', 'Schnellsuche mit Kennung'] as const;

/** The option --max-empty-share: a finite number above 0 and below 0.5, else the run must not start (TASK-169, F5). */
export function emptyShareOf(value: string | null | undefined): number {
  const text = typeof value === 'string' ? value.trim() : '';
  const number = /^\d+(\.\d+)?$/.test(text) ? Number(text) : Number.NaN;
  if (!Number.isFinite(number) || number <= 0 || number >= 0.5) {
    throw new Error(`--max-empty-share must be a number above 0 and below 0.5, not ${JSON.stringify(value)}`);
  }
  return number;
}

export const STATUS_TEXT: Record<string, string> = {
  met: 'Ziel erfüllt',
  target_missed: 'Ziel verfehlt',
  insufficient: 'zu wenige gültige Werte',
  failed: 'Fehler oder leere Antworten',
  no_values: 'keine Werte',
};

export type ClassStatus = 'met' | 'target_missed' | 'insufficient' | 'failed' | 'no_values';

export function judgeClass({ valid, failures, empty, attempts, repetitions, p95, target, emptyLimit = EMPTY_LIMIT }: {
  valid: number; failures: number; empty: number; attempts: number; repetitions: number; p95: number | null; target: number;
  /** Share of the attempts that may answer without a hit; short profiles with a small stock loosen it, never the target and never the failures. */
  emptyLimit?: number;
}): ClassStatus {
  // A limit that is not a number (every comparison with NaN is false) or not a real share would let every class meet its target.
  if (!Number.isFinite(emptyLimit) || emptyLimit <= 0 || emptyLimit >= 0.5) throw new Error(`the empty limit ${emptyLimit} is no share above 0 and below 0.5`);
  if (valid === 0 || p95 === null) return 'no_values';
  if (failures > FAILURE_LIMIT * attempts || empty > emptyLimit * attempts) return 'failed';
  // The valid values must be at least the share the two limits leave (90 percent at the default of 5 and 5 percent).
  if (valid < (1 - FAILURE_LIMIT - emptyLimit) * repetitions) return 'insufficient';
  return p95 <= target ? 'met' : 'target_missed';
}

/** Everything that stops the run from passing, as sentences for the log and the result file. */
export function problemsOf(rows: readonly { class: string; status: string; samples: number; failures: number; empty: number }[],
  pageErrors: readonly string[], expectedClasses: readonly string[]): string[] {
  const problems: string[] = [];
  const measured = new Map<string, number>();
  for (const row of rows) measured.set(row.class, (measured.get(row.class) ?? 0) + 1);
  const missing = expectedClasses.filter((name) => !measured.has(name));
  if (rows.length !== expectedClasses.length || missing.length > 0) problems.push(`${rows.length} of ${expectedClasses.length} classes were measured`);
  for (const name of missing) problems.push(`${name} was not measured`);
  for (const [name, times] of measured) {
    if (!expectedClasses.includes(name)) problems.push(`${name} is not an expected class`);
    else if (times > 1) problems.push(`${name} was measured ${times} times`);
  }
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
export function conclude(rows: Parameters<typeof problemsOf>[0], pageErrors: readonly string[], expectedClasses: readonly string[],
  log: { error(message: string): void }): { problems: string[]; passed: boolean; exitCode: 0 | 1 } {
  const problems = problemsOf(rows, pageErrors, expectedClasses);
  if (problems.length > 0) log.error(`the browser measurement did not pass:\n  ${problems.join('\n  ')}`);
  return { problems, passed: problems.length === 0, exitCode: problems.length === 0 ? 0 : 1 };
}
