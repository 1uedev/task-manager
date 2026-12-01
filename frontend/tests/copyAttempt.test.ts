import assert from 'node:assert/strict';
import { test } from 'node:test';
import { copyAgain, copyStep, NO_COPY, type CopyAttempts, type CopyEvent } from '../src/pages/copyAttempt.ts';

// TASK-147, rule 12 (F1 of the follow up review of TASK-145): the copies of a shown summary as one state model, checked for every
// order of its events against a second, independent description that reads the whole history at once.

const run: CopyEvent = { kind: 'run' };
const copy = (attempt: number): CopyEvent => ({ kind: 'copy', attempt });
const check: CopyEvent = { kind: 'check' };
const usable: CopyEvent = { kind: 'answer', usable: true };
const refused: CopyEvent = { kind: 'answer', usable: false };
const overtaken = (attempt: number): CopyEvent => ({ kind: 'overtaken', attempt });

const replay = (events: readonly CopyEvent[]): CopyAttempts => events.reduce(copyStep, NO_COPY);

// The rule written over the history: after the last start of an execution, the newest copy attempt was overtaken by a newer
// check, no check refused the content between its click and now, and the last check that began before now answered usable.
function expected(history: readonly CopyEvent[]): boolean {
  let from = 0;
  history.forEach((event, index) => {
    if (event.kind === 'run') from = index + 1;
  });
  const events = history.slice(from);
  let at = -1;
  events.forEach((event, index) => {
    if (event.kind === 'copy') at = index;
  });
  if (at < 0) return false;
  const attempt = (events[at] as { attempt: number }).attempt;
  const since = events.slice(at + 1);
  if (since.some((event) => event.kind === 'answer' && !event.usable)) return false;
  if (!since.some((event) => event.kind === 'overtaken' && event.attempt === attempt)) return false;
  const checks = events.filter((event) => event.kind === 'check' || event.kind === 'answer');
  const last = checks[checks.length - 1];
  return last !== undefined && last.kind === 'answer' && last.usable;
}

test('every order of up to seven events gives the hint exactly as the rule over the whole history says', () => {
  const alphabet: CopyEvent[] = [run, copy(1), copy(2), check, usable, refused, overtaken(1), overtaken(2)];
  let compared = 0;
  const walk = (history: CopyEvent[], state: CopyAttempts) => {
    if (copyAgain(state) !== expected(history)) assert.fail(`history ${JSON.stringify(history)}`);
    compared += 1;
    if (history.length === 7) return;
    for (const event of alphabet) {
      history.push(event);
      walk(history, copyStep(state, event));
      history.pop();
    }
  };
  walk([], NO_COPY);
  assert.equal(compared, (8 ** 8 - 1) / 7, 'all sequences of length 0 to 7');
});

test('a refusal after the click excludes the hint for that copy for good, whatever comes later (property over all orders)', () => {
  const later: CopyEvent[] = [check, usable, refused, overtaken(1)];
  const walk = (history: CopyEvent[], state: CopyAttempts) => {
    if (copyAgain(state)) assert.fail(`hint after ${JSON.stringify(history)}`);
    if (history.length === 9) return;
    for (const event of later) {
      history.push(event);
      walk(history, copyStep(state, event));
      history.pop();
    }
  };
  const start = [copy(1), check, refused];
  walk([...start], replay(start));
  const atWrite = [copy(1), check, usable, check, refused];
  walk([...atWrite], replay(atWrite));
});

test('the copy check held: a refusal, the set back and its confirmation, then the old copy answers late (report, first order)', () => {
  const state = replay([run, copy(1), check, check, refused, check, usable, overtaken(1)]);
  assert.equal(copyAgain(state), false);
  assert.equal(state.newest, 'usable', 'the summary counts again and can be copied anew');
});

test('the write held: a refusal, the set back and its confirmation, then the old write ends (report, second order)', () => {
  const state = replay([run, copy(1), check, usable, check, refused, check, usable, overtaken(1)]);
  assert.equal(copyAgain(state), false);
});

test('without a refusal the overtaken copy gets the hint once the newest check confirmed, and not while a check waits', () => {
  assert.equal(copyAgain(replay([run, copy(1), check, check, overtaken(1)])), false, 'the newer check has not answered');
  assert.equal(copyAgain(replay([run, copy(1), check, check, overtaken(1), usable])), true);
  assert.equal(copyAgain(replay([run, copy(1), check, check, usable, overtaken(1)])), true, 'the newer check answered first');
  assert.equal(copyAgain(replay([run, copy(1), check, check, usable, overtaken(1), check])), false, 'hidden while a further check waits');
  assert.equal(copyAgain(replay([run, copy(1), check, check, usable, overtaken(1), check, usable])), true, 'shown again when it confirms');
});

test('a new copy, a new execution and a stale attempt start fresh', () => {
  const refusedOnce = [run, copy(1), check, check, refused, check, usable];
  assert.equal(copyAgain(replay([...refusedOnce, copy(2), check, check, overtaken(2), usable])), true, 'the new copy has its own state');
  assert.equal(copyAgain(replay([...refusedOnce, copy(2), check, check, overtaken(1), usable])), false, 'the old copy is not the newest one');
  assert.equal(copyAgain(replay([run, copy(1), check, check, usable, overtaken(1), run])), false, 'a new execution drops the hint');
  assert.equal(copyAgain(replay([run, copy(1), check, usable])), false, 'a copy that was not overtaken gets its notice instead');
});
