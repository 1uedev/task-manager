import assert from 'node:assert/strict';
import { readdir, readFile } from 'node:fs/promises';
import { test } from 'node:test';

// TASK-149, F1: every place where the AI assistance writes into a field, an editor or the clipboard compares, right before it
// writes, the state the decision of the person referred to. This list names each place, the comparison that guards it and the
// browser tests that prove the guard; a new or removed place fails here until it is listed with its guard and its tests.
interface Site {
  readonly file: string;
  readonly pattern: 'onDraft' | 'onTakeOver' | 'writeClipboard' | 'clipboard api';
  readonly count: number;
  /** Texts that must stand in the file: the comparison with the state of the click right before the write. */
  readonly guards: readonly string[];
  /** Titles (parts) of browser tests that prove the guard in the named file. */
  readonly tests: readonly { readonly file: string; readonly title: string }[];
  readonly what: string;
}

const PATTERNS: Readonly<Record<Site['pattern'], RegExp>> = {
  onDraft: /\bonDraft[(=]/g,
  onTakeOver: /\bonTakeOver[(=]/g,
  writeClipboard: /\bwriteClipboard\(/g,
  'clipboard api': /navigator\.clipboard/g,
};

const SITES: readonly Site[] = [
  { file: 'pages/TicketAi.tsx', pattern: 'onDraft', count: 2, what: 'draft into an empty field and replacing the own text after the check (two calls)',
    guards: ["strip(current.current) === ''", 'current.current !== seen', 'stillBound(clicked, live.current, bound.current)'],
    tests: [{ file: 'ai-assist.test.mjs', title: 'a text typed while the mail draft is written stays' },
      { file: 'ai-assist.test.mjs', title: 'a text typed while the portal draft is written stays' },
      { file: 'ai-assist.test.mjs', title: 'answer binds the text of the click' }] },
  { file: 'pages/TicketHelpdesk.tsx', pattern: 'onDraft', count: 2, what: 'the two answer forms (portal and mail) that hand their field to the draft',
    guards: ['<AiDraft'], tests: [{ file: 'ai-assist.test.mjs', title: 'answer binds the text of the click' }] },
  { file: 'pages/TicketAi.tsx', pattern: 'writeClipboard', count: 1, what: 'copying the summary after the check of the copy',
    guards: ['copyingNow.current', 'clipboardBusy()'],
    tests: [{ file: 'ai-assist.test.mjs', title: 'copying checks the summary again and refuses one whose source changed meanwhile' }] },
  { file: 'pages/RequirementAi.tsx', pattern: 'writeClipboard', count: 1, what: 'copying the suggestion of a finding (no field, no editor)',
    guards: ['clipboardBusy()'], tests: [{ file: 'ai-documents.test.mjs', title: 'rule 1: the findings of the shown revision go into the editor' }] },
  { file: 'pages/RequirementAi.tsx', pattern: 'onTakeOver', count: 1, what: 'the take over into the requirement editor, only for the placement the server confirms',
    guards: ['!stillBound(clicked, live.current, bound.current)', 'mine !== takes.current'],
    tests: [{ file: 'ai-documents.test.mjs', title: 'of two take overs only the newer one reaches the editor' },
      { file: 'ai-documents.test.mjs', title: 'a switch of the language while the take over is checked inserts nothing' }] },
  { file: 'pages/RequirementsPage.tsx', pattern: 'onTakeOver', count: 1, what: 'the editor that opens fresh with the proposal; saved only by the normal save with If-Match',
    guards: ['setProposal(next)'], tests: [{ file: 'ai-documents.test.mjs', title: 'rule 1: the findings of the shown revision go into the editor' }] },
  { file: 'pages/WikiAi.tsx', pattern: 'onTakeOver', count: 1, what: 'the take over into the wiki editor after the comparison with the state of the click',
    guards: ['takeOverVerdict(clicked, shown(), binding, live.current, bound.current)'],
    tests: [{ file: 'ai-documents.test.mjs', title: 'a late result of the take over leaves the editor as it is when the person' },
      { file: 'ai-documents.test.mjs', title: 'a take over whose editor shows the same as at the click is inserted' }] },
  { file: 'pages/WikiPage.tsx', pattern: 'onTakeOver', count: 1, what: 'the prop that hands the checked document to the editor',
    guards: ['onTakeOver={'], tests: [{ file: 'ai-documents.test.mjs', title: 'a late result of the take over leaves the editor as it is when the person' }] },
  { file: 'app/clipboard.ts', pattern: 'writeClipboard', count: 1, what: 'the one function that writes the clipboard', guards: ['export async function writeClipboard'],
    tests: [{ file: 'ai-assist.test.mjs', title: 'copying checks the summary again and refuses one whose source changed meanwhile' }] },
  { file: 'app/clipboard.ts', pattern: 'clipboard api', count: 1, what: 'the only use of the browser clipboard', guards: ['navigator.clipboard.writeText'],
    tests: [{ file: 'ai-assist.test.mjs', title: 'copying checks the summary again and refuses one whose source changed meanwhile' }] },
];

async function sources(directory: URL, prefix = ''): Promise<{ name: string; text: string }[]> {
  const found: { name: string; text: string }[] = [];
  for (const entry of await readdir(directory, { withFileTypes: true })) {
    if (entry.isDirectory()) {
      if (entry.name === 'generated') continue;
      found.push(...await sources(new URL(`${entry.name}/`, directory), `${prefix}${entry.name}/`));
    } else if (/\.(ts|tsx)$/.test(entry.name)) {
      found.push({ name: `${prefix}${entry.name}`, text: await readFile(new URL(entry.name, directory), 'utf8') });
    }
  }
  return found;
}

test('every write of the AI assistance into a field, an editor or the clipboard is listed with its guard and its tests', async () => {
  const files = await sources(new URL('../src/', import.meta.url));
  const found = new Map<string, number>();
  for (const { name, text } of files) {
    for (const [pattern, expression] of Object.entries(PATTERNS)) {
      const count = text.match(expression)?.length ?? 0;
      if (count > 0) found.set(`${name} ${pattern}`, count);
    }
  }
  const listed = new Map<string, number>();
  for (const site of SITES) listed.set(`${site.file} ${site.pattern}`, (listed.get(`${site.file} ${site.pattern}`) ?? 0) + site.count);
  assert.deepEqual([...found].sort(), [...listed].sort(),
    'a write site of the AI assistance that is not listed here has no proof of its guard: list it with the comparison and the browser test');
});

test('each listed write site still holds its comparison and its browser tests exist', async () => {
  const missing: string[] = [];
  for (const site of SITES) {
    const text = await readFile(new URL(`../src/${site.file}`, import.meta.url), 'utf8');
    for (const guard of site.guards) if (!text.includes(guard)) missing.push(`${site.file}: guard "${guard}"`);
    for (const proof of site.tests) {
      const tests = await readFile(new URL(`./browser/${proof.file}`, import.meta.url), 'utf8');
      if (!tests.includes(proof.title)) missing.push(`${site.file}: test "${proof.title}" in ${proof.file}`);
    }
  }
  assert.deepEqual(missing, []);
});

test('the comparisons the sites share are functions of their own, each with a unit test that proves every condition alone', async () => {
  const units = [
    { source: 'pages/clickState.ts', test: 'clickState.test.ts', needs: ['clicked === null', 'live !== clicked', 'bound === clicked'] },
    { source: 'pages/wikiTakeOver.ts', test: 'wikiTakeOver.test.ts', needs: ['now === null', 'now.revision !== clicked.revision', 'now.document !== clicked.document',
      '!sameBinding(binding, live)', 'bound !== binding'] },
  ];
  const missing: string[] = [];
  for (const unit of units) {
    const text = await readFile(new URL(`../src/${unit.source}`, import.meta.url), 'utf8');
    for (const part of unit.needs) if (!text.includes(part)) missing.push(`${unit.source}: ${part}`);
    await readFile(new URL(`./${unit.test}`, import.meta.url), 'utf8').catch(() => missing.push(`${unit.test} does not exist`));
  }
  assert.deepEqual(missing, []);
});
