import assert from 'node:assert/strict';
import { test } from 'node:test';
import { draftArrival, stillBound } from '../src/pages/clickState.ts';

// TASK-149, F1: the three conditions right before a write of the AI assistance, each proven alone.
test('inputs of the page and of the held execution that still are those of the click let the write go on', () => {
  assert.equal(stillBound('p1 7 mail Freundlich', 'p1 7 mail Freundlich', 'p1 7 mail Freundlich'), true);
});

test('without a click nothing is written', () => {
  assert.equal(stillBound(null, 'p1 7 mail Freundlich', 'p1 7 mail Freundlich'), false);
  assert.equal(stillBound(null, '', null), false);
});

test('inputs of the page that changed since the click stop the write', () => {
  assert.equal(stillBound('p1 7 mail Freundlich', 'p1 7 mail Sachlich', 'p1 7 mail Freundlich'), false);
  assert.equal(stillBound('p1 7 mail Freundlich', 'p1 8 mail Freundlich', 'p1 7 mail Freundlich'), false);
});

test('a held execution that was dropped or replaced since the click stops the write', () => {
  assert.equal(stillBound('p1 7 mail Freundlich', 'p1 7 mail Freundlich', null), false);
  assert.equal(stillBound('p1 7 mail Freundlich', 'p1 7 mail Freundlich', 'p1 7 mail Sachlich'), false);
});

// TASK-150, F1: the full table of the raw text of the reply field at the click and when the draft arrives.
test('a draft goes in by itself only into a field blank at the click and unchanged to the character', () => {
  const blank = ['', ' ', '\n', '\t \n', ' ', '\u001c'];
  const own = ['Hallo', ' Hallo ', ' ', 'x\n'];
  for (const atClick of blank) {
    assert.equal(draftArrival(atClick, atClick), 'insert', JSON.stringify(atClick));
    for (const now of [...blank, ...own]) {
      if (now !== atClick) assert.equal(draftArrival(atClick, now), 'keep_changed', `${JSON.stringify(atClick)} -> ${JSON.stringify(now)}`);
    }
  }
  for (const atClick of own) {
    assert.equal(draftArrival(atClick, atClick), 'keep_own_text', JSON.stringify(atClick));
    for (const now of [...blank, ...own]) {
      if (now !== atClick) assert.equal(draftArrival(atClick, now), 'keep_changed', `${JSON.stringify(atClick)} -> ${JSON.stringify(now)}`);
    }
  }
});
