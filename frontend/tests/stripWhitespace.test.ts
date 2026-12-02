import assert from 'node:assert/strict';
import { readdir, readFile } from 'node:fs/promises';
import { test } from 'node:test';
import { isBlank, javaStrip, javaWhitespace, strip } from '../src/pages/visibleText.ts';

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

// The places of the AI interface where text comes from or goes to the server: none strips with trim (TASK-149, F4). A new file of
// the AI interface is found by its name; a legitimate use needs the name of the file in the list below with its reason.
const AI_FILES_WITH_ALLOWED_TRIM = new Map<string, string>();

test('no file of the AI interface uses JavaScript trim, trimStart or trimEnd', async () => {
  const pages = (await readdir(new URL('../src/pages/', import.meta.url))).filter((name) => /Ai[A-Z.]|^Ai|assist|copyAttempt|requirementProposal|visibleText/.test(name));
  const files = [...pages.map((name) => `../src/pages/${name}`), '../src/app/clipboard.ts'];
  for (const required of ['AiPage.tsx', 'RequirementAi.tsx', 'TicketAi.tsx', 'WikiAi.tsx', 'assistRun.ts', 'copyAttempt.ts', 'requirementProposal.ts', 'visibleText.ts']) {
    assert.ok(files.includes(`../src/pages/${required}`), `${required} is found`);
  }
  const offenders: string[] = [];
  for (const file of files) {
    const source = await readFile(new URL(file, import.meta.url), 'utf8');
    const name = file.split('/').pop()!;
    if (/\.trim(Start|End)?\(/.test(source) && !AI_FILES_WITH_ALLOWED_TRIM.has(name)) offenders.push(name);
  }
  assert.deepEqual(offenders, []);
});
