import assert from 'node:assert/strict';
import { test } from 'node:test';
import { adoptable, baseOf, bind, criteriaWith, findingsOf, proposalFor as place, starts, titleWith, type EditorSource, type Finding, type Proposal, type ReviewedContent,
  type ReviewSource } from '../src/pages/requirementProposal.ts';
import { javaStrip, visibleText } from '../src/pages/visibleText.ts';

// TASK-127, rule 1: a proposal of the review goes into the editor only where it belongs without doubt.
const all = () => true;
// The sources of the start as the server builds them (TASK-148, F4): S1 the title, S2 the description as visible text, then one
// source per criterion, each with exactly the text the model receives, and the custom fields when given. A finding names every
// source here unless a test names its own ones (TASK-147, F4).
function serverSources(shown: ReviewedContent, fields: string | null = null): ReviewSource[] {
  const sources: ReviewSource[] = [];
  const add = (part: string, criterion: number | null, text: string) => sources.push({ id: `S${sources.length + 1}`, part, criterion, text });
  if (shown.title !== null && javaStrip(shown.title).text !== '') add('title', null, javaStrip(shown.title).text);
  if (shown.description !== null && visibleText(shown.description) !== '') add('description', null, visibleText(shown.description));
  for (const criterion of shown.criteria ?? []) if (javaStrip(criterion.text).text !== '') add('criterion', criterion.id, javaStrip(criterion.text).text);
  if (fields !== null) add('fields', null, fields);
  return sources;
}
const finding = (kind: string, location: string, suggestion: string | null, sources = ['S1', 'S2', 'S3', 'S4', 'S5', 'S6']): Finding =>
  ({ kind, location, reason: 'Grund', suggestion, sources });
const proposalFor = (item: Finding, shown: ReviewedContent, writable: (field: string) => boolean) => place(item, shown, writable, serverSources(shown));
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
  assert.deepEqual(starts('Banana', 'a', 2), [1, 3], 'with a limit the search ends after that many starts');
  const banana: ReviewedContent = { title: 'Banana Support', criteria: [], description: null };
  assert.equal(proposalFor(finding('unclear', 'ana', 'x'), banana, all), null);
  assert.deepEqual(proposalFor(finding('unclear', 'Banana', 'Kiwi'), banana, all), { kind: 'title', text: 'Kiwi Support' });
});

test('the one occurrence must lie in a field a source of the finding names', () => {
  const shown: ReviewedContent = { title: 'Reaktionszeit messen', criteria: [{ id: 1, text: 'Reaktionszeit' }], description: null };
  assert.equal(proposalFor(finding('unclear', 'messen', 'erfassen', ['S2']), shown, all), null, 'the criterion is the only source, the passage is in the title');
  assert.deepEqual(proposalFor(finding('unclear', 'messen', 'erfassen', ['S1']), shown, all), { kind: 'title', text: 'Reaktionszeit erfassen' });
  assert.equal(proposalFor(finding('unclear', 'bald', 'x', ['S4']), content, all), null, 'K2 is named, the passage stands in K1');
  assert.deepEqual(proposalFor(finding('unclear', 'bald', 'gleich', ['S3']), content, all), { kind: 'criterion', id: 1, text: 'Die erste Antwort kommt gleich.' });
  assert.equal(proposalFor(finding('unclear', 'freundlich', 'x', ['S1']), content, all), null, 'the description is not named');
  assert.equal(proposalFor(finding('unclear', 'zeitnah', 'x', []), content, all), null, 'no source, no place');
  assert.equal(proposalFor(finding('unclear', 'zeitnah', 'x', ['S9']), content, all), null, 'an unknown source names nothing');
  const fields: ReviewSource[] = [{ id: 'S1', part: 'fields', criterion: null, text: 'Kanal: zeitnah' }];
  assert.equal(place(finding('unclear', 'zeitnah', 'x', ['S1']), { title: null, criteria: null, description: null }, all, fields), null,
    'custom fields are no place of the editor');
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

// ---------------------------------------------------------------- TASK-148, F4: counted in exactly the texts of the sources

const list = (...items: string[]) => ({ type: 'bulletList', content: items.map((item) => ({ type: 'listItem', content: [paragraph(item)] })) });
const cell = (text: string) => ({ type: 'tableCell', attrs: { colspan: 1, rowspan: 1, colwidth: null }, content: [paragraph(text)] });

test('a multi line criterion and the same text over two list items of the description are two occurrences', () => {
  const shown: ReviewedContent = { title: 'Messung', criteria: [{ id: 1, text: 'Wert\nmessen' }],
    description: { type: 'doc', content: [list('Wert', 'messen')] } };
  assert.equal(serverSources(shown)[1]!.text, 'Wert\nmessen', 'the server gives the list items as lines');
  assert.equal(proposalFor(finding('unclear', 'Wert\nmessen', 'Wert erfassen', ['S3']), shown, all), null, 'only copying');
  const alone: ReviewedContent = { ...shown, description: { type: 'doc', content: [list('Wert', 'zählen')] } };
  assert.deepEqual(proposalFor(finding('unclear', 'Wert\nmessen', 'Wert erfassen', ['S3']), alone, all),
    { kind: 'criterion', id: 1, text: 'Wert erfassen' });
});

test('text over paragraphs, table cells and hard breaks counts as one line break', () => {
  const twice = (description: unknown) => proposalFor(finding('unclear', 'Kopf A\nKopf B', 'x', ['S3']),
    { title: 'T', criteria: [{ id: 1, text: 'Kopf A\nKopf B' }], description }, all);
  assert.equal(twice({ type: 'doc', content: [paragraph('Kopf A'), paragraph('Kopf B')] }), null, 'over two paragraphs');
  assert.equal(twice({ type: 'doc', content: [{ type: 'table', content: [{ type: 'tableRow', content: [cell('Kopf A'), cell('Kopf B')] }] }] }), null,
    'over two table cells');
  assert.equal(twice({ type: 'doc', content: [{ type: 'paragraph', content: [{ type: 'text', text: 'Kopf A' }, { type: 'hardBreak' },
    { type: 'text', text: 'Kopf B' }] }] }), null, 'over a hard break');
  assert.deepEqual(twice({ type: 'doc', content: [paragraph('Kopf A Kopf B')] }), { kind: 'criterion', id: 1, text: 'x' }, 'a space is no line break');
});

test('an occurrence in a custom field counts, and a custom field is no place', () => {
  const shown: ReviewedContent = { title: 'Antwort zeitnah', criteria: [], description: null };
  const withFields = (fields: string) => place(finding('unclear', 'zeitnah', 'sofort'), shown, all, serverSources(shown, fields));
  assert.equal(withFields('Kanal: Mail zeitnah'), null, 'the second occurrence stands in the custom fields');
  assert.deepEqual(withFields('Kanal: Mail'), { kind: 'title', text: 'Antwort sofort' });
  assert.equal(place(finding('unclear', 'Mail', 'Post'), shown, all, serverSources(shown, 'Kanal: Mail')), null, 'the only occurrence is in a custom field');
});

test('a field that no longer gives the text of its source is no place', () => {
  const shown: ReviewedContent = { title: 'Antwort zeitnah', criteria: [{ id: 1, text: 'Kommt bald.' }],
    description: { type: 'doc', content: [paragraph('Der Support antwortet.')] } };
  const stale = serverSources({ ...shown, title: 'Antwort zeitnah und klar', criteria: [{ id: 1, text: 'Kommt bald, sicher.' }],
    description: { type: 'doc', content: [paragraph('Der Support antwortet gern.')] } });
  assert.equal(place(finding('unclear', 'zeitnah und', 'x'), shown, all, stale), null, 'title');
  assert.equal(place(finding('unclear', 'bald, sicher', 'x'), shown, all, stale), null, 'criterion');
  assert.equal(place(finding('unclear', 'antwortet gern', 'x'), shown, all, stale), null, 'description');
  // TASK-148, F4: the passage stands once in the source and at the same place in the shown field, but the field changed.
  assert.equal(place(finding('unclear', 'zeitnah', 'x'), shown, all, stale), null, 'title with the passage in both');
  assert.equal(place(finding('unclear', 'Kommt', 'x'), shown, all, stale), null, 'criterion with the passage in both');
  assert.equal(place(finding('unclear', 'Support', 'x'), shown, all, stale), null, 'description with the passage in both');
  assert.notEqual(place(finding('unclear', 'Support', 'x'), shown, all, serverSources(shown)), null, 'counter case: the same field');
});

test('white space at the ends of a field is stripped as on the server, a no break space is kept', () => {
  const shown: ReviewedContent = { title: '  Antwort zeitnah ', criteria: [{ id: 1, text: ' Kommt bald.' }], description: null };
  assert.deepEqual(serverSources(shown).map((source) => source.text), ['Antwort zeitnah', ' Kommt bald.']);
  assert.deepEqual(proposalFor(finding('unclear', 'zeitnah', 'sofort'), shown, all), { kind: 'title', text: '  Antwort sofort ' });
  assert.deepEqual(proposalFor(finding('unclear', 'bald', 'gleich'), shown, all), { kind: 'criterion', id: 1, text: ' Kommt gleich.' });
});

test('a description with a left out link to a wiki page is searched in its visible text', () => {
  const shown: ReviewedContent = { title: null, criteria: null, description: { type: 'doc', content: [{ type: 'paragraph', content: [
    { type: 'text', text: 'siehe' }, { type: 'text', text: 'Geheim', marks: [{ type: 'link', attrs: { href: 'wiki:x' } }] }, { type: 'text', text: 'dort' }] }] } };
  assert.equal(serverSources(shown)[0]!.text, 'siehe dort');
  assert.equal(proposalFor(finding('unclear', 'Geheim', 'x'), shown, all), null, 'the left out text is no occurrence');
  assert.equal(proposalFor(finding('unclear', 'siehe dort', 'x'), shown, all), null, 'the separator lies in no text node');
  assert.match(JSON.stringify(proposalFor(finding('unclear', 'dort', 'hier'), shown, all)), /"text":"hier"/);
});

test('a passage that stands very often in a large description is decided after two starts (TASK-148)', () => {
  const shown: ReviewedContent = { title: null, criteria: null, description: { type: 'doc', content: [paragraph('a'.repeat(1_000_000))] } };
  const began = performance.now();
  assert.equal(proposalFor(finding('unclear', 'a', 'b'), shown, all), null);
  assert.ok(performance.now() - began < 2000, 'bounded time');
});

// ---------------------------------------------------------------- TASK-149, F4: the passage is stripped as the server strips it

test('the passage of the report: a leading no break space is no part of "Ein Ziel" and finds nothing', () => {
  const shown: ReviewedContent = { title: 'Ein Ziel', criteria: null, description: null };
  assert.equal(proposalFor(finding('unclear', ' Ziel', 'Ersatz'), shown, all), null, 'the exact passage stands nowhere');
  assert.equal(proposalFor(finding('unclear', 'Ziel ', 'Ersatz'), shown, all), null, 'trailing, too');
  assert.equal(proposalFor(finding('unclear', ' Ziel ', 'Ersatz'), shown, all), null, 'figure space and narrow no break space');
  assert.equal(proposalFor(finding('unclear', '﻿Ziel', 'Ersatz'), shown, all), null, 'a byte order mark');
  assert.deepEqual(proposalFor(finding('unclear', 'Ziel', 'Ersatz'), shown, all), { kind: 'title', text: 'Ein Ersatz' }, 'counter case');
});

test('a passage with a no break space that the text really holds is replaced with that space', () => {
  const shown: ReviewedContent = { title: 'Ein Ziel', criteria: [{ id: 1, text: 'Das Ziel' }], description: null };
  assert.deepEqual(proposalFor(finding('unclear', ' Ziel', 'Ersatz'), shown, all), { kind: 'title', text: 'EinErsatz' });
  assert.deepEqual(proposalFor(finding('unclear', ' Ziel', 'Ersatz'), shown, all), { kind: 'criterion', id: 1, text: 'DasErsatz' });
});

test('white space of Java at the ends of passage and suggestion is stripped, even where JavaScript keeps it', () => {
  const shown: ReviewedContent = { title: 'Ein Ziel', criteria: null, description: null };
  for (const edge of [' ', '\u001c', '\u001f', '　', ' ', '\t']) {
    assert.deepEqual(proposalFor(finding('unclear', `${edge}Ziel${edge}`, `${edge}Ersatz${edge}`), shown, all), { kind: 'title', text: 'Ein Ersatz' },
      `U+${edge.charCodeAt(0).toString(16)}`);
  }
});

test('a suggestion of a no break space is no empty suggestion, one of Java white space is', () => {
  const shown: ReviewedContent = { title: 'Ein Ziel', criteria: null, description: null };
  assert.deepEqual(proposalFor(finding('unclear', 'Ziel', ' Ersatz'), shown, all), { kind: 'title', text: 'Ein  Ersatz' }, 'the space stays');
  assert.equal(proposalFor(finding('unclear', 'Ziel', ' \u001c'), shown, all), null, 'only Java white space is nothing');
  assert.deepEqual(proposalFor(finding('unclear', 'Ziel', ' '), shown, all), { kind: 'title', text: 'Ein  ' }, 'a no break space is a text');
});

test('the same strip decides on the passage in a criterion, a description and a new criterion', () => {
  const shown: ReviewedContent = { title: null, criteria: [{ id: 1, text: 'Kommt bald.' }], description: { type: 'doc', content: [paragraph('Der Support antwortet.')] } };
  assert.equal(proposalFor(finding('unclear', ' bald', 'gleich'), shown, all), null, 'criterion');
  assert.equal(proposalFor(finding('unclear', ' Support', 'Dienst'), shown, all), null, 'description');
  assert.deepEqual(proposalFor(finding('unclear', ' bald', 'gleich'), shown, all), { kind: 'criterion', id: 1, text: 'Kommt gleich.' });
  assert.deepEqual(proposalFor(finding('missing_criterion', 'x', ' Neu '), shown, all), { kind: 'newCriterion', text: 'Neu' });
  assert.deepEqual(proposalFor(finding('missing_criterion', 'x', ' Neu'), shown, all), { kind: 'newCriterion', text: ' Neu' });
});

// ------------------------------------------------------------------------------------------------ TASK-153, F1: the handover
// The editor writes a proposal only where it opens with exactly the state the proposal was computed against; every condition of that
// state is tried alone, so none of them can be dropped without a test failing.
const opened = (change: { revision?: number; version?: number; content?: Partial<ReviewedContent> } = {}): EditorSource => ({
  revision: change.revision ?? 3,
  version: change.version ?? 7,
  content: { ...content, ...(change.content ?? {}) },
});
const title: Proposal = { kind: 'title', text: 'Ein neuer Titel' };

test('a proposal bound to a state is adopted by exactly that state', () => {
  const bound = bind(title, opened());
  assert.deepEqual(adoptable(bound, opened()), title);
  assert.equal(adoptable(null, opened()), null);
});

test('every part of the state alone makes the bound proposal unusable', () => {
  const bound = bind(title, opened());
  const changed: Record<string, EditorSource> = {
    revision: opened({ revision: 4 }),
    version: opened({ version: 8 }),
    title: opened({ content: { title: 'Kunden erhalten zeitnah eine Antwort.' } }),
    criteria: opened({ content: { criteria: [{ id: 1, text: 'Die erste Antwort kommt bald.' }] } }),
    description: opened({ content: { description: { type: 'doc', content: [paragraph('Der Support antwortet.')] } } }),
  };
  for (const [name, source] of Object.entries(changed)) assert.equal(adoptable(bound, source), null, name);
});

test('raw values count: white space and a no break space at the ends are another state, an unchanged one is the same', () => {
  const bound = bind(title, opened());
  assert.equal(adoptable(bound, opened({ content: { title: `${content.title} ` } })), null);
  assert.equal(adoptable(bound, opened({ content: { title: `\u00a0${content.title}` } })), null);
  assert.deepEqual(adoptable(bound, opened({ content: { title: String(content.title) } })), title);
  // A text of the criteria that differs only in the order of the criteria is another state as well.
  const reversed = opened({ content: { criteria: [...(content.criteria ?? [])].reverse() } });
  assert.equal(adoptable(bound, reversed), null);
});

test('an absent field and an empty one are different states', () => {
  const none = opened({ content: { description: null, criteria: null, title: null } });
  const bound = bind(title, none);
  assert.deepEqual(baseOf(none), { revision: 3, version: 7, title: null, criteria: null, description: null });
  assert.deepEqual(adoptable(bound, none), title);
  assert.equal(adoptable(bound, opened({ content: { description: null, criteria: [], title: null } })), null);
  assert.equal(adoptable(bound, opened({ content: { description: null, criteria: null, title: '' } })), null);
});

test('the editor starts with the proposed title or criterion only for the kind of the adopted proposal', () => {
  assert.equal(titleWith(title, 'Alt'), 'Ein neuer Titel');
  assert.equal(titleWith(null, 'Alt'), 'Alt');
  assert.equal(titleWith({ kind: 'newCriterion', text: 'X' }, 'Alt'), 'Alt');
  const drafts = [{ id: 1 as number | null, text: 'eins' }, { id: 2 as number | null, text: 'zwei' }];
  const make = (text: string) => ({ id: null as number | null, text });
  assert.deepEqual(criteriaWith(null, drafts, make), drafts);
  assert.deepEqual(criteriaWith(title, drafts, make), drafts);
  assert.deepEqual(criteriaWith({ kind: 'newCriterion', text: 'drei' }, drafts, make), [...drafts, { id: null, text: 'drei' }]);
  assert.deepEqual(criteriaWith({ kind: 'criterion', id: 2, text: 'ZWEI' }, drafts, make), [{ id: 1, text: 'eins' }, { id: 2, text: 'ZWEI' }]);
  assert.deepEqual(criteriaWith({ kind: 'criterion', id: 9, text: 'x' }, drafts, make), drafts, 'an unknown criterion changes nothing');
  assert.deepEqual(criteriaWith({ kind: 'description', document: {} }, drafts, make), drafts);
});
