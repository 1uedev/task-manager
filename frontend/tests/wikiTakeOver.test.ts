import assert from 'node:assert/strict';
import { test } from 'node:test';
import { sameBinding, takeOverVerdict, type Binding, type EditorShown } from '../src/pages/wikiTakeOver.ts';

// TASK-149, F1: every comparison right before the AI revision of a wiki draft goes into the editor, proven alone. The page also
// drops an execution as soon as an input changes, so through the interface some comparisons are only a second layer behind the
// first one; here each one is exercised on its own, so removing one fails a test.
const clicked: EditorShown = { revision: 4, document: '{"type":"doc","content":[]}' };
const binding: Binding = { pageId: 'p1', language: 'de', section: '2', goal: 'custom', own: 'Kürzer fassen', revision: 4 };

test('an editor that shows what it showed at the click and the same inputs let the document in', () => {
  assert.equal(takeOverVerdict(clicked, { ...clicked }, binding, { ...binding }, binding), 'insert');
});

test('an editor that cannot be read now (a save runs, a conflict is open, own input) lets nothing in', () => {
  assert.equal(takeOverVerdict(clicked, null, binding, binding, binding), 'changedMeanwhile');
});

test('another revision in the editor lets nothing in', () => {
  assert.equal(takeOverVerdict(clicked, { ...clicked, revision: 5 }, binding, binding, binding), 'changedMeanwhile');
  assert.equal(takeOverVerdict(clicked, { ...clicked, revision: 3 }, binding, binding, binding), 'changedMeanwhile');
});

test('another document in the editor under the same revision lets nothing in', () => {
  assert.equal(takeOverVerdict(clicked, { ...clicked, document: '{"type":"doc","content":[{"type":"paragraph"}]}' }, binding, binding, binding), 'changedMeanwhile');
});

test('every input of the click counts: page, language, section, goal, own goal and revision', () => {
  const changes: Partial<Binding>[] = [{ pageId: 'p2' }, { language: 'en' }, { section: '3' }, { goal: 'shorter' }, { own: 'Etwas anderes' }, { own: null }, { revision: 5 }];
  for (const change of changes) {
    const live = { ...binding, ...change };
    assert.equal(sameBinding(binding, live), false, JSON.stringify(change));
    assert.equal(takeOverVerdict(clicked, clicked, binding, live, binding), 'choiceChanged', JSON.stringify(change));
  }
  assert.equal(sameBinding(null, binding), false);
});

test('a binding the page dropped meanwhile, or replaced by another one, lets nothing in', () => {
  assert.equal(takeOverVerdict(clicked, clicked, binding, binding, null), 'choiceChanged');
  assert.equal(takeOverVerdict(clicked, clicked, binding, binding, { ...binding }), 'choiceChanged', 'another object, even with equal values, is another execution');
});

test('the editor is compared before the inputs, so a changed editor is named first', () => {
  assert.equal(takeOverVerdict(clicked, { ...clicked, revision: 9 }, binding, { ...binding, section: '9' }, null), 'changedMeanwhile');
});
