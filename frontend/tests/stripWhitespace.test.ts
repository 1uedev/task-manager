import assert from 'node:assert/strict';
import { readdir, readFile } from 'node:fs/promises';
import { test } from 'node:test';
import ts from 'typescript';
import { isBlank, javaStrip, javaTrim, javaWhitespace, present, strip, stripLeading, stripTrailing } from '../src/pages/visibleText.ts';

// TASK-149, F4: javaStrip holds to Java's String.strip for every code point, as the server test StripWhitespaceCatalogTest holds
// the JDK to the same shared list; no place of the AI interface strips with JavaScript's trim.
const catalog = JSON.parse(await readFile(new URL('../../contracts/cases/strip-whitespace.json', import.meta.url), 'utf8')) as {
  ranges: [number, number][];
  strips: { name: string; value: string; stripped: string }[];
};

test('javaWhitespace answers like the list for every code point', () => {
  const listed = (codePoint: number) => catalog.ranges.some(([from, to]) => codePoint >= from && codePoint <= to);
  const wrong: string[] = [];
  for (let codePoint = 0; codePoint <= 0x10ffff; codePoint++) {
    if (codePoint >= 0xd800 && codePoint <= 0xdfff) continue; // a lone surrogate is never white space; String.fromCodePoint keeps it
    if (javaWhitespace(codePoint) !== listed(codePoint)) wrong.push(`U+${codePoint.toString(16)}`);
  }
  assert.deepEqual(wrong, []);
  for (let codePoint = 0xd800; codePoint <= 0xdfff; codePoint += 0x100) assert.equal(javaWhitespace(codePoint), false);
});

test('every named value is stripped as the list says', () => {
  assert.equal(catalog.strips.length, 12, 'every case runs');
  for (const entry of catalog.strips) {
    assert.equal(strip(entry.value), entry.stripped, entry.name);
    assert.equal(javaStrip(entry.value).text, entry.stripped, entry.name);
    assert.equal(isBlank(entry.value), entry.stripped === '', entry.name);
  }
});

test('a start of the kept part is where the white space ends', () => {
  assert.deepEqual(javaStrip('  Ziel '), { text: 'Ziel', start: 2 });
  assert.deepEqual(javaStrip(' Ziel'), { text: ' Ziel', start: 0 });
  assert.deepEqual(javaStrip('   '), { text: '', start: 3 });
});

test('JavaScript trim differs from Java strip exactly where the report said, so it must not be used', () => {
  assert.notEqual(' Ziel'.trim(), strip(' Ziel'));
  assert.notEqual('\u001cZiel'.trim(), strip('\u001cZiel'));
});

// TASK-150, F5: no file of the interface and no file of the stand in of the browser tests strips with JavaScript's trim,
// trimStart, trimEnd, trimLeft or trimRight. They are found in the syntax tree (TypeScript compiler), as a call of a member of that
// name however it is written, also through brackets; every one that remains is listed here with its count and its reason.
const TRIM_NAMES = new Set(['trim', 'trimStart', 'trimEnd', 'trimLeft', 'trimRight']);
const ALLOWED_TRIM = new Map<string, { readonly count: number; readonly why: string }>([
  ['src/api/csrf.ts', { count: 2, why: 'the cookie header of the browser: the optional white space of RFC 6265, no text of the server' }],
  ['src/brand/brand.ts', { count: 1, why: 'the ETag header: the optional white space of RFC 9110, no text of the server' }],
  ['src/i18n/format.ts', { count: 2, why: 'a decimal typed in the browser and the group character of Intl (U+202F in French): local parsing, the server receives a number' }],
]);

function trimCalls(name: string, text: string): number {
  const file = ts.createSourceFile(name, text, ts.ScriptTarget.Latest, true, name.endsWith('.tsx') ? ts.ScriptKind.TSX : name.endsWith('.ts') ? ts.ScriptKind.TS : ts.ScriptKind.JS);
  let count = 0;
  const visit = (node: ts.Node): void => {
    if (ts.isCallExpression(node)) {
      const callee = node.expression;
      if (ts.isPropertyAccessExpression(callee) && TRIM_NAMES.has(callee.name.text)) count += 1;
      else if (ts.isElementAccessExpression(callee) && ts.isStringLiteralLike(callee.argumentExpression) && TRIM_NAMES.has(callee.argumentExpression.text)) count += 1;
    }
    ts.forEachChild(node, visit);
  };
  visit(file);
  return count;
}

async function files(directory: URL, prefix: string): Promise<string[]> {
  const found: string[] = [];
  for (const entry of await readdir(directory, { withFileTypes: true })) {
    if (entry.isDirectory()) {
      if (entry.name !== 'generated') found.push(...await files(new URL(`${entry.name}/`, directory), `${prefix}${entry.name}/`));
    } else if (/\.(ts|tsx)$/.test(entry.name)) found.push(`${prefix}${entry.name}`);
  }
  return found;
}

test('the syntax finds every trim however it is written', () => {
  assert.equal(trimCalls('a.ts', 'a.trim(); b?.trimEnd(); c["trimStart"](); d\n  .trimLeft(); e.trimRight(); f.trimmed(); trim(g);'), 5);
});

test('no file of the interface or of the stand in uses JavaScript trim, trimStart or trimEnd, but for the listed reasons', async () => {
  const names = [...await files(new URL('../src/', import.meta.url), 'src/'), 'tests/browser/backend.mjs', 'tests/browser/springBinding.mjs'];
  for (const required of ['src/pages/AiPage.tsx', 'src/pages/TicketAi.tsx', 'src/pages/TagsPage.tsx', 'src/app/duration.ts']) assert.ok(names.includes(required), required);
  const found = new Map<string, number>();
  for (const name of names) {
    const count = trimCalls(name, await readFile(new URL(`../${name}`, import.meta.url), 'utf8'));
    if (count > 0) found.set(name, count);
  }
  assert.deepEqual([...found].sort(), [...ALLOWED_TRIM].map(([name, allowed]) => [name, allowed.count]).sort());
});

// TASK-150, F5: Java's String.trim for the few server rules that trim (account and display names, media types of a header).
test('javaTrim cuts the code units up to U+0020 at both ends and nothing else', () => {
  assert.equal(javaTrim('\u0000\u001c Name \t\n'), 'Name');
  assert.equal(javaTrim('\u00a0Name\u2003'), '\u00a0Name\u2003');
  assert.equal(javaTrim(' \ufeffName'), '\ufeffName');
  assert.equal(javaTrim('   '), '');
  assert.equal(stripTrailing(' a \u2003'), ' a');
  assert.equal(stripLeading('\u001c a '), 'a ');
  assert.equal(present(strip, undefined), undefined);
  assert.equal(present(strip, ' x '), 'x');
});
