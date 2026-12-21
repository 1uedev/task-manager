// One class of the browser measurement (TASK-168, F1): the repetitions of a class against an abstract page, so that a test can
// feed it answers with and without a hit, failures and slow answers. tests/measure/search-browser.mjs gives it the real page.
import { judgeClass, percentile, round } from './rules.ts';

export interface Page {
  locator(selector: string): { count(): Promise<number> };
}

export interface MeasuredClass<P extends Page = Page> {
  readonly name: string;
  /** The class is about finding something: an answer that shows no hit is no valid value. */
  readonly needsHit: boolean;
  prepare(page: P): Promise<void>;
  trigger(page: P): Promise<void>;
  visible(page: P): Promise<unknown>;
}

export interface ClassRow {
  class: string; samples: number; failures: number; empty: number; p50_ms: number | null; p95_ms: number | null; p99_ms: number | null;
  max_ms: number | null; target_p95_ms: number; status: string; met: boolean | null;
}

export async function runClass<P extends Page>(measured: MeasuredClass<P>, page: P, options: {
  warmup: number; repetitions: number; target: number; hitSelector: string; log: { log(message: string): void; error(message: string): void };
  now?: () => number; errorLimit?: number;
}): Promise<ClassRow> {
  const { warmup, repetitions, target, hitSelector, log } = options;
  const now = options.now ?? (() => performance.now());
  const times: number[] = [];
  let failures = 0;
  let empty = 0;
  for (let index = 0; index < warmup + repetitions; index += 1) {
    await measured.prepare(page);
    const started = now();
    let elapsed: number;
    try {
      await measured.trigger(page);
      await measured.visible(page);
      elapsed = now() - started;
    } catch (error) {
      failures += 1;
      if (failures <= 3) log.error(`${measured.name}: ${String((error as Error).message).split('\n')[0]}`);
      continue;
    }
    // An answer that shows no hit where a hit must be is counted, not timed.
    if (measured.needsHit && (await page.locator(hitSelector).count()) === 0) {
      empty += 1;
      if (empty <= 3) log.error(`${measured.name}: the answer shows no hit`);
      continue;
    }
    if (index >= warmup) times.push(elapsed);
  }
  const p95 = percentile(times, 0.95);
  const status = judgeClass({ valid: times.length, failures, empty, attempts: warmup + repetitions, repetitions, p95, target,
    ...(options.errorLimit === undefined ? {} : { errorLimit: options.errorLimit }) });
  log.log(`${measured.name}: ${times.length} values, ${failures} failures, ${empty} without a hit, p95 ${round(p95)} ms`);
  return { class: measured.name, samples: times.length, failures, empty, p50_ms: round(percentile(times, 0.5)), p95_ms: round(p95),
    p99_ms: round(percentile(times, 0.99)), max_ms: round(times.length ? Math.max(...times) : null), target_p95_ms: target,
    // Too few valid values meet no target, however fast they were (TASK-110, H4); the status says why a class did not.
    status, met: p95 === null ? null : status === 'met' };
}
