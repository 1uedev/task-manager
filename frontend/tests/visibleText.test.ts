import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { test } from 'node:test';
import { javaStrip, javaWhitespace, visibleText, visibleTextOf } from '../src/pages/visibleText.ts';

// TASK-148 (F4, F6): the visible text of a document as the server builds it. The shared catalog runs against the server in
// WikiPlainTextTest and against the stand in in assist-cases.test.mjs.
const catalog = JSON.parse(await readFile(new URL('../../contracts/cases/visible-text.json', import.meta.url), 'utf8')) as {
  cases: { case: string; document: unknown; text: string }[];
};

test('every document of the shared catalog gives the text of the server', () => {
  const failures = catalog.cases.filter((entry) => visibleText(entry.document) !== entry.text)
    .map((entry) => `${entry.case}: ${JSON.stringify(visibleText(entry.document))}`);
  assert.deepEqual(failures, []);
  assert.equal(catalog.cases.length, 20, 'every case ran');
});

test('every text node that shows text lies at its place in the visible text', () => {
  for (const entry of catalog.cases) {
    const shown = visibleTextOf(entry.document);
    for (const piece of shown.pieces) {
      const from = Math.max(0, piece.from);
      const to = Math.min(shown.text.length, piece.to);
      if (from < to) assert.equal(shown.text.slice(from, to), piece.node.text.slice(from - piece.from, to - piece.from), entry.case);
    }
  }
});

test('white space as Java decides it', () => {
  for (const codePoint of [0x09, 0x0a, 0x0b, 0x0c, 0x0d, 0x1c, 0x1d, 0x1e, 0x1f, 0x20, 0x1680, 0x2000, 0x200a, 0x2028, 0x2029, 0x205f, 0x3000]) {
    assert.equal(javaWhitespace(codePoint), true, codePoint.toString(16));
  }
  for (const codePoint of [0xa0, 0x2007, 0x202f, 0x85, 0x200b, 0xfeff, 0x41]) assert.equal(javaWhitespace(codePoint), false, codePoint.toString(16));
  assert.deepEqual(javaStrip('  a 　'), { text: '  a', start: 0 });
  assert.deepEqual(javaStrip(' \t\n'), { text: '', start: 3 });
  assert.deepEqual(javaStrip(' x😀'), { text: 'x😀', start: 1 });
});
