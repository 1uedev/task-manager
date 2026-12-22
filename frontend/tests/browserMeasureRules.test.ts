import assert from 'node:assert/strict';
import { test } from 'node:test';
import { BROWSER_CLASSES, FAILURE_LIMIT, conclude, emptyShareOf, judgeClass, problemsOf } from './measure/rules.ts';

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
  const allowed = Math.floor(FAILURE_LIMIT * 210);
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
  assert.deepEqual(problemsOf([row('met')], [], ['Tickets ein Wort']), []);
});

test('every class that does not meet its target is a problem, with the counts', () => {
  const problems = problemsOf([row('target_missed'), row('failed', { class: 'Wiki ein Wort', empty: 30 })], [], ['Tickets ein Wort', 'Wiki ein Wort']);
  assert.equal(problems.length, 2);
  assert.match(problems[0] ?? '', /Tickets ein Wort: Ziel verfehlt/);
  assert.match(problems[1] ?? '', /Wiki ein Wort: Fehler oder leere Antworten .*30 empty/);
});

test('a page error and a class that was not measured are problems', () => {
  assert.equal(problemsOf([row('met')], ['boom'], ['Tickets ein Wort'])[0], 'page error: boom');
  assert.match(problemsOf([row('met')], [], [...BROWSER_CLASSES])[0] ?? '', /1 of 5 classes were measured/);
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
  assert.ok(problemsOf([row], [], ['Tickets ein Wort']).length > 0);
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
  assert.deepEqual(conclude([row('met')], [], ['Tickets ein Wort'], log), { problems: [], passed: true, exitCode: 0 });
  assert.equal(lines.length, 0);
  const bad = conclude([row('no_values', { samples: 0, empty: 210 })], [], ['Tickets ein Wort'], log);
  assert.equal(bad.exitCode, 1);
  assert.equal(bad.passed, false);
  assert.match(lines[0] ?? '', /did not pass/);
  assert.match(lines[0] ?? '', /Tickets ein Wort: keine Werte/);
  assert.equal(conclude([row('met')], ['page crashed'], ['Tickets ein Wort'], log).exitCode, 1);
  assert.equal(conclude([], [], [...BROWSER_CLASSES], log).exitCode, 1);
});

test('the share of empty answers a class may show is a rule of the profile, the target is not', async () => {
  const sixth = [1, 1, 1, 1, 1, 0];
  assert.equal((await run(sixth)).status, 'failed');
  const { page, measured, now } = scripted(sixth);
  const loose = await runClass(measured, page, { warmup: 2, repetitions: 20, target: 1000, hitSelector: 'li', log: silent, now, emptyLimit: 0.25 });
  assert.equal(loose.status, 'met');
  assert.equal(judgeClass({ ...base, p95: 1001, emptyLimit: 0.4 }), 'target_missed');
  assert.equal(judgeClass({ ...base, valid: 90, empty: 30, emptyLimit: 0.25 }), 'insufficient', 'too few valid values stay too few');
});

// TASK-169, F5: the share of empty answers is read from an option; a value that is not a number must stop the run, because
// with NaN every comparison is false and every class would meet its target.
test('the option for the share of empty answers is checked: only a finite number above 0 and below 0.5 is taken', () => {
  assert.equal(emptyShareOf('0.05'), 0.05);
  assert.equal(emptyShareOf('0.25'), 0.25);
  assert.equal(emptyShareOf('0.49'), 0.49);
  for (const bad of ['', ' ', 'abc', 'NaN', 'Infinity', '-Infinity', '0', '-0.1', '0.5', '0.51', '1', '5', '1e400', '0x10', '0.1abc', undefined, null]) {
    assert.throws(() => emptyShareOf(bad as string), /max-empty-share/, `${String(bad)} must be refused`);
  }
});

test('a share that is not a usable limit never lets a class meet its target', () => {
  for (const bad of [Number.NaN, Number.POSITIVE_INFINITY, -1, 0, 0.5, 2]) {
    assert.throws(() => judgeClass({ ...base, p95: 99999, emptyLimit: bad }), /empty limit/, `${bad} must be refused`);
  }
});

// TASK-169, H1: the expected classes are a fixed list of names, not the length of the list the script itself builds.
test('the classes of the browser measurement are a fixed list; a class that is gone or added is a problem with its name', () => {
  assert.deepEqual([...BROWSER_CLASSES], ['Tickets ein Wort', 'Wiki ein Wort', 'Anforderung ein Wort', 'Übersicht Alle', 'Schnellsuche mit Kennung']);
  const rows = BROWSER_CLASSES.map((name) => row('met', { class: name }));
  assert.deepEqual(problemsOf(rows, [], BROWSER_CLASSES), []);
  const without = problemsOf(rows.filter((r) => r.class !== 'Wiki ein Wort'), [], BROWSER_CLASSES);
  assert.equal(without.length, 2);
  assert.match(without.join('\n'), /Wiki ein Wort was not measured/);
  const renamed = problemsOf(rows.map((r) => (r.class === 'Wiki ein Wort' ? { ...r, class: 'Wiki Wort' } : r)), [], BROWSER_CLASSES);
  assert.match(renamed.join('\n'), /Wiki ein Wort was not measured/);
  assert.match(renamed.join('\n'), /Wiki Wort is not an expected class/);
  const twice = problemsOf([...rows, row('met', { class: 'Wiki ein Wort' })], [], BROWSER_CLASSES);
  assert.match(twice.join('\n'), /Wiki ein Wort was measured 2 times/);
});

// TASK-169, H2: failures and empty answers have limits of their own. A short profile loosens the one for empty answers (small
// stock); it never loosens the one for failures (a timeout stays a timeout).
test('a profile that allows many empty answers does not allow more failures', () => {
  const attempts = 210;
  assert.equal(judgeClass({ ...base, valid: 150, failures: 0, empty: 50, emptyLimit: 0.25 }), 'met');
  assert.equal(judgeClass({ ...base, valid: 150, failures: Math.floor(FAILURE_LIMIT * attempts) + 1, empty: 10, emptyLimit: 0.25 }), 'failed');
  assert.equal(judgeClass({ ...base, valid: 150, failures: Math.floor(FAILURE_LIMIT * attempts) + 1, empty: 0, emptyLimit: 0.49 }), 'failed');
  assert.equal(judgeClass({ ...base, valid: 150, failures: Math.floor(FAILURE_LIMIT * attempts), empty: 0, emptyLimit: 0.49 }), 'met');
});

test('a profile with a large empty share still needs a real share of valid values', () => {
  // 0.49 used to leave a required share of 2 percent: one valid value in 200 passed.
  assert.equal(judgeClass({ ...base, valid: 1, empty: 100, emptyLimit: 0.49, p95: 100 }), 'insufficient');
  assert.equal(judgeClass({ ...base, valid: 90, empty: 100, emptyLimit: 0.49, p95: 100 }), 'insufficient');
  assert.equal(judgeClass({ ...base, valid: 100, empty: 100, emptyLimit: 0.49, p95: 100 }), 'met');
  assert.equal(judgeClass({ ...base, valid: 180, empty: 10, emptyLimit: 0.49, p95: 100 }), 'met');
});
