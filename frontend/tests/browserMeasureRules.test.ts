import assert from 'node:assert/strict';
import { test } from 'node:test';
import { ERROR_LIMIT, conclude, judgeClass, problemsOf } from './measure/rules.ts';

const base = { valid: 200, failures: 0, empty: 0, attempts: 210, repetitions: 200, p95: 300, target: 1000 };

test('a class with all repetitions valid and the 95th percentile in the target meets it', () => {
  assert.equal(judgeClass(base), 'met');
});

test('a class that is too slow misses its target', () => {
  assert.equal(judgeClass({ ...base, p95: 1001 }), 'target_missed');
  assert.equal(judgeClass({ ...base, p95: 1000 }), 'met');
});

test('answers without a hit are no valid values: a class that only ever shows "Keine Treffer" fails', () => {
  assert.equal(judgeClass({ ...base, valid: 0, empty: 210, p95: null }), 'no_values');
  assert.equal(judgeClass({ ...base, valid: 100, empty: 110, p95: 100 }), 'failed');
});

test('a few empty answers or failures stay below the limit, more do not', () => {
  const allowed = Math.floor(ERROR_LIMIT * 210);
  assert.equal(judgeClass({ ...base, valid: 200 - 0, empty: allowed }), 'met');
  assert.equal(judgeClass({ ...base, valid: 190, empty: allowed + 1 }), 'failed');
  assert.equal(judgeClass({ ...base, valid: 190, failures: allowed + 1 }), 'failed');
});

test('too few valid values meet no target, however fast they were', () => {
  assert.equal(judgeClass({ ...base, valid: 170, repetitions: 200, attempts: 210 }), 'insufficient');
});

test('a class without a value is told apart from a slow one', () => {
  assert.equal(judgeClass({ ...base, valid: 0, p95: null, failures: 210 }), 'no_values');
});

const row = (status: string, extra = {}) => ({ class: 'Tickets ein Wort', status, samples: 200, failures: 0, empty: 0, ...extra });

test('a run with every class met and no page error has no problem', () => {
  assert.deepEqual(problemsOf([row('met')], [], 1), []);
});

test('every class that does not meet its target is a problem, with the counts', () => {
  const problems = problemsOf([row('target_missed'), row('failed', { class: 'Wiki ein Wort', empty: 30 })], [], 2);
  assert.equal(problems.length, 2);
  assert.match(problems[0] ?? '', /Tickets ein Wort: Ziel verfehlt/);
  assert.match(problems[1] ?? '', /Wiki ein Wort: Fehler oder leere Antworten .*30 empty/);
});

test('a page error and a class that was not measured are problems', () => {
  assert.equal(problemsOf([row('met')], ['boom'], 1)[0], 'page error: boom');
  assert.match(problemsOf([row('met')], [], 5)[0] ?? '', /1 of 5 classes were measured/);
});

import { runClass, type MeasuredClass, type Page } from './measure/runner.ts';

const silent = { log() {}, error() {} };

/** A page whose answers are scripted: hits[i] is the number of hits the i-th answer shows. */
function scripted(hits: number[], options: { fail?: (index: number) => boolean; needsHit?: boolean } = {}) {
  let index = -1;
  let clock = 0;
  const page: Page = { locator: () => ({ count: async () => hits[index % hits.length] ?? 0 }) };
  const measured: MeasuredClass = {
    name: 'Tickets ein Wort', needsHit: options.needsHit ?? true,
    prepare: async () => { index += 1; },
    trigger: async () => { clock += 100; },
    visible: async () => { if (options.fail?.(index)) throw new Error('timeout waiting for the answer\nmore'); },
  };
  return { page, measured, now: () => clock };
}

const run = (hits: number[], options = {}, repetitions = 20, warmup = 2) => {
  const { page, measured, now } = scripted(hits, options);
  return runClass(measured, page, { warmup, repetitions, target: 1000, hitSelector: 'li', log: silent, now });
};

test('a class whose answers all show hits meets its target', async () => {
  const row = await run([3]);
  assert.equal(row.status, 'met');
  assert.equal(row.samples, 20);
  assert.equal(row.empty, 0);
});

test('a class whose answers all show "Keine Treffer" has no value and fails the run (the finding of the review)', async () => {
  const row = await run([0]);
  assert.equal(row.status, 'no_values');
  assert.equal(row.samples, 0);
  assert.equal(row.empty, 22);
  assert.equal(row.met, null);
  assert.ok(problemsOf([row], [], 1).length > 0);
});

test('a class that is empty in every second answer fails, one that is empty rarely does not', async () => {
  assert.equal((await run([1, 0])).status, 'failed');
  const rare = Array.from({ length: 22 }, (_, i) => (i === 5 ? 0 : 1));
  const row = await run(rare);
  assert.equal(row.empty, 1);
  assert.equal(row.status, 'met');
});

test('an empty answer is not timed', async () => {
  const row = await run([1, 1, 0, 1], {}, 20, 0);
  assert.equal(row.empty, 5);
  assert.equal(row.samples, 15);
});

test('a class that never shows its answer fails with the first line of the error', async () => {
  const lines: string[] = [];
  const { page, measured, now } = scripted([1], { fail: () => true });
  const row = await runClass(measured, page, { warmup: 2, repetitions: 20, target: 1000, hitSelector: 'li', log: { log() {}, error: (m) => lines.push(m) }, now });
  assert.equal(row.status, 'no_values');
  assert.equal(row.failures, 22);
  assert.equal(lines.length, 3);
  assert.match(lines[0] ?? '', /timeout waiting for the answer$/);
});

test('a class that is about no hit (the quick search) does not look for one', async () => {
  const row = await run([0], { needsHit: false });
  assert.equal(row.status, 'met');
});

test('too slow answers miss the target', async () => {
  const { page, measured } = scripted([1]);
  let clock = 0;
  const slow = { ...measured, trigger: async () => { clock += 2000; } };
  const row = await runClass(slow, page, { warmup: 0, repetitions: 10, target: 1000, hitSelector: 'li', log: silent, now: () => clock });
  assert.equal(row.status, 'target_missed');
  assert.equal(row.met, false);
});

test('a run with a problem ends with status 1 and says why; a good run ends with 0', () => {
  const lines: string[] = [];
  const log = { error: (message: string) => lines.push(message) };
  assert.deepEqual(conclude([row('met')], [], 1, log), { problems: [], passed: true, exitCode: 0 });
  assert.equal(lines.length, 0);
  const bad = conclude([row('no_values', { samples: 0, empty: 210 })], [], 1, log);
  assert.equal(bad.exitCode, 1);
  assert.equal(bad.passed, false);
  assert.match(lines[0] ?? '', /did not pass/);
  assert.match(lines[0] ?? '', /Tickets ein Wort: keine Werte/);
  assert.equal(conclude([row('met')], ['page crashed'], 1, log).exitCode, 1);
  assert.equal(conclude([], [], 5, log).exitCode, 1);
});

test('the share of empty answers a class may show is a rule of the profile, the target is not', async () => {
  const sixth = [1, 1, 1, 1, 1, 0];
  assert.equal((await run(sixth)).status, 'failed');
  const { page, measured, now } = scripted(sixth);
  const loose = await runClass(measured, page, { warmup: 2, repetitions: 20, target: 1000, hitSelector: 'li', log: silent, now, errorLimit: 0.25 });
  assert.equal(loose.status, 'met');
  assert.equal(judgeClass({ ...base, p95: 1001, errorLimit: 0.9 }), 'target_missed');
  assert.equal(judgeClass({ ...base, valid: 90, empty: 30, errorLimit: 0.25 }), 'insufficient', 'too few valid values stay too few');
});
