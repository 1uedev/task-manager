import assert from 'node:assert/strict';
import { test } from 'node:test';
import { findingsOf, proposalFor as place, starts, type Finding, type ReviewedContent, type ReviewSource } from '../src/pages/requirementProposal.ts';

// TASK-127, rule 1: a proposal of the review goes into the editor only where it belongs without doubt.
const all = () => true;
// The sources of the start: S1 title, S2 description, S3 and S4 the criteria K1 and K2. A finding names every source here unless a
// test names its own ones (TASK-147, F4).
const SOURCES: ReviewSource[] = [{ id: 'S1', part: 'title', criterion: null }, { id: 'S2', part: 'description', criterion: null },
  { id: 'S3', part: 'criterion', criterion: 1 }, { id: 'S4', part: 'criterion', criterion: 2 }];
const finding = (kind: string, location: string, suggestion: string | null, sources = ['S1', 'S2', 'S3', 'S4']): Finding =>
  ({ kind, location, reason: 'Grund', suggestion, sources });
const proposalFor = (item: Finding, shown: ReviewedContent, writable: (field: string) => boolean) => place(item, shown, writable, SOURCES);
const paragraph = (text: string) => ({ type: 'paragraph', content: [{ type: 'text', text }] });
const content: ReviewedContent = {
  title: 'Kunden erhalten zeitnah eine Antwort',
  criteria: [{ id: 1, text: 'Die erste Antwort kommt bald.' }, { id: 2, text: 'Der Status ist sichtbar.' }],
  description: { type: 'doc', content: [paragraph('Der Support antwortet freundlich.'), paragraph('Am Wochenende gilt nichts.')] },
};

test('a missing criterion becomes a new criterion', () => {
  assert.deepEqual(proposalFor(finding('missing_criterion', 'Abnahmekriterien', 'Die Antwort nennt eine Ticketnummer.'), content, all),
    { kind: 'newCriterion', text: 'Die Antwort nennt eine Ticketnummer.' });
});

test('a passage found exactly once is replaced in its field', () => {
  assert.deepEqual(proposalFor(finding('unclear', 'zeitnah', 'innerhalb von 5 Minuten'), content, all),
    { kind: 'title', text: 'Kunden erhalten innerhalb von 5 Minuten eine Antwort' });
  assert.deepEqual(proposalFor(finding('not_measurable', 'bald', 'innerhalb von 4 Stunden'), content, all),
    { kind: 'criterion', id: 1, text: 'Die erste Antwort kommt innerhalb von 4 Stunden.' });
  const description = proposalFor(finding('unclear', 'freundlich', 'sachlich und freundlich'), content, all);
  assert.equal(description?.kind, 'description');
  assert.match(JSON.stringify(description), /sachlich und freundlich/);
  assert.match(JSON.stringify(content.description), /antwortet freundlich\./, 'the shown content is not changed');
});

test('an unclear place, a read only field or no proposal leaves only copying', () => {
  assert.equal(proposalFor(finding('unclear', 'Der', 'Ein'), content, all), null, 'the passage appears more than once');
  assert.equal(proposalFor(finding('unclear', 'gibt es nicht', 'x'), content, all), null);
  assert.equal(proposalFor(finding('unclear', 'zeitnah', null), content, all), null);
  assert.equal(proposalFor(finding('unclear', 'zeitnah', 'x'), content, (field) => field !== 'title'), null);
  assert.equal(proposalFor(finding('missing_criterion', '', 'neu'), content, (field) => field !== 'criteria'), null);
  assert.equal(proposalFor(finding('unclear', 'freundlich', 'zwei\nZeilen'), content, all), null);
  assert.equal(proposalFor(finding('unclear', 'zeitnah', 'x'.repeat(200)), content, all), null, 'the title would be too long');
});

test('a replacement with dollar signs stays as written', () => {
  assert.deepEqual(proposalFor(finding('unclear', 'zeitnah', 'für $& Kunden'), content, all),
    { kind: 'title', text: 'Kunden erhalten für $& Kunden eine Antwort' });
});

test('only findings of the known form are shown', () => {
  const list = findingsOf({ findings: [finding('unclear', 'a', null), { kind: 'approve', location: 'a', reason: 'b', suggestion: null, sources: [] },
    { kind: 'other', location: 1, reason: 'b', suggestion: null, sources: [] }] });
  assert.equal(list.length, 1);
  assert.deepEqual(findingsOf(null), []);
});

// ---------------------------------------------------------------- TASK-147, F4: exactly one visible occurrence in a named field

test('overlapping occurrences count: "ana" stands twice in "Banana", so only copying is offered', () => {
  assert.deepEqual(starts('Banana', 'ana'), [1, 3]);
  const banana: ReviewedContent = { title: 'Banana Support', criteria: [], description: null };
  assert.equal(proposalFor(finding('unclear', 'ana', 'x'), banana, all), null);
  assert.deepEqual(proposalFor(finding('unclear', 'Banana', 'Kiwi'), banana, all), { kind: 'title', text: 'Kiwi Support' });
});

test('the one occurrence must lie in a field a source of the finding names', () => {
  const shown: ReviewedContent = { title: 'Reaktionszeit messen', criteria: [{ id: 1, text: 'Reaktionszeit' }], description: null };
  assert.equal(proposalFor(finding('unclear', 'messen', 'erfassen', ['S3']), shown, all), null, 'the criterion is the only source, the passage is in the title');
  assert.deepEqual(proposalFor(finding('unclear', 'messen', 'erfassen', ['S1']), shown, all), { kind: 'title', text: 'Reaktionszeit erfassen' });
  assert.equal(proposalFor(finding('unclear', 'bald', 'x', ['S4']), content, all), null, 'K2 is named, the passage stands in K1');
  assert.deepEqual(proposalFor(finding('unclear', 'bald', 'gleich', ['S3']), content, all), { kind: 'criterion', id: 1, text: 'Die erste Antwort kommt gleich.' });
  assert.equal(proposalFor(finding('unclear', 'freundlich', 'x', ['S1']), content, all), null, 'the description is not named');
  assert.equal(proposalFor(finding('unclear', 'zeitnah', 'x', []), content, all), null, 'no source, no place');
  assert.equal(proposalFor(finding('unclear', 'zeitnah', 'x', ['S9']), content, all), null, 'an unknown source names nothing');
  const fields: ReviewSource[] = [{ id: 'S1', part: 'fields', criterion: null }];
  assert.equal(place(finding('unclear', 'zeitnah', 'x', ['S1']), content, all, fields), null, 'custom fields are no place of the editor');
});

test('occurrences across marks and text nodes count, and the replaced one lies inside one text node', () => {
  const bold = [{ type: 'bold' }];
  const split: ReviewedContent = { title: 'Titel', criteria: [], description: { type: 'doc', content: [
    { type: 'paragraph', content: [{ type: 'text', text: 'Die Ant' }, { type: 'text', text: 'wort kommt.', marks: bold }] },
    { type: 'paragraph', content: [{ type: 'text', text: 'Eine Antwort per Mail.' }] }] } };
  assert.equal(proposalFor(finding('unclear', 'Antwort', 'Rückmeldung'), split, all), null, 'one occurrence spans two nodes, so there are two');
  assert.equal(proposalFor(finding('unclear', 'Die Antwort', 'Die Rückmeldung'), split, all), null, 'the only occurrence spans two nodes');
  const proposal = proposalFor(finding('unclear', 'per Mail', 'per Mail und Portal'), split, all);
  assert.equal(proposal?.kind, 'description');
  assert.match(JSON.stringify(proposal), /Eine Antwort per Mail und Portal\./);
  assert.match(JSON.stringify(proposal), /"text":"wort kommt\.","marks":\[\{"type":"bold"\}\]/, 'other nodes keep their marks');
  const broken: ReviewedContent = { title: null, criteria: null, description: { type: 'doc', content: [
    { type: 'paragraph', content: [{ type: 'text', text: 'Zeile eins' }, { type: 'hardBreak' }, { type: 'text', text: 'Zeile zwei' }] }] } };
  assert.equal(proposalFor(finding('unclear', 'Zeile', 'Satz'), broken, all), null, 'two occurrences on both sides of a hard break');
  assert.equal(proposalFor(finding('unclear', 'eins\nZeile', 'x'), broken, all), null, 'a passage over a hard break lies in no text node');
  const joined: ReviewedContent = { ...broken, title: 'Nur einsZeile' };
  assert.deepEqual(proposalFor(finding('unclear', 'einsZeile', 'eins'), joined, all), { kind: 'title', text: 'Nur eins' },
    'the person sees a line break between both nodes, so the text before and after it does not join into a second occurrence');
  const list: ReviewedContent = { title: null, criteria: null, description: { type: 'doc', content: [
    { type: 'bulletList', content: [{ type: 'listItem', content: [{ type: 'paragraph', content: [{ type: 'text', text: 'Punkt A' }] }] }] }] } };
  assert.match(JSON.stringify(proposalFor(finding('unclear', 'Punkt A', 'Punkt B'), list, all)), /Punkt B/, 'text inside a list counts as well');
});

test('an unreadable field is no visible text and no place', () => {
  const hidden: ReviewedContent = { title: null, criteria: [{ id: 1, text: 'Antwort zeitnah' }], description: null };
  assert.deepEqual(proposalFor(finding('unclear', 'zeitnah', 'sofort'), hidden, all), { kind: 'criterion', id: 1, text: 'Antwort sofort' });
});
