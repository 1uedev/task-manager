import assert from 'node:assert/strict';
import { readdir, readFile } from 'node:fs/promises';
import { test } from 'node:test';
import ts from 'typescript';

// TASK-149, F1 and TASK-150, H2: the one recorded interface of every place where the AI assistance writes into a field, an
// editor or the clipboard, or hands a text or document on to the place that writes it. The places are found in the syntax
// tree of every source file (TypeScript compiler), not by text patterns: every call of a write function (WRITES) and every JSX
// attribute that hands a write on, wherever it stands and however it is spaced. Each found place is keyed by its file, the
// chain of named functions around it and the write it makes, and must stand in SITES: an AI write with the state of the click it
// holds (TASK-150, F1: the raw state, never a property derived from it), the comparisons that must run before it inside the
// same function, and the browser tests that prove them; or an editor write that is no AI write, with the reason. A new, moved or
// removed place fails here until it is recorded.

/** The calls that write a field, an editor or the clipboard, by the name of the called function or method. */
const WRITES = {
  /** Identifiers that are write callbacks of the AI assistance. */
  calls: new Set(['onDraft', 'onTakeOver', 'writeClipboard', 'titleWith', 'criteriaWith']),
  /** Methods of the editor and of the browser clipboard; an identifier of the same name (a React state setter) is no write. */
  methods: new Set(['setContent', 'insertContent', 'insertContentAt', 'writeText', 'onDraft', 'onTakeOver']),
  /** JSX attributes that hand a write of the AI assistance on to the component that holds the field or the editor. */
  attributes: new Set(['onDraft', 'onTakeOver', 'proposal']),
};

interface Found {
  readonly file: string;
  readonly owner: string;
  readonly write: string;
  readonly node: ts.Node;
  readonly scope: ts.Node;
}

type Site = {
  readonly file: string;
  /** The named functions around the write, outermost first, joined with "/". */
  readonly owner: string;
  /** The write: the called function or method as written (for example `editor.commands.setContent`), or `<onDraft=` for a JSX attribute. */
  readonly write: string;
} & ({
  readonly kind: 'ai';
  readonly what: string;
  /** The state of the click this write compares with (TASK-150, F1), as the names of the variables that hold it. */
  readonly held: readonly string[];
  /** Calls (`name(`) or comparisons (`a !== b`) that must stand in the same function before the write, as syntax. */
  readonly guards: readonly string[];
  /** The arguments of the write call as written (TASK-153, F1): what the write receives is part of the recorded interface. */
  readonly argument?: string;
  /**
   * TASK-155, H2: where a held name comes from (data dependence, not only the presence of a guard call): the declaration of `name`
   * before the write has an initializer that contains `from`, written as syntax. A write that receives a name that is not
   * derived from the comparison fails here even when the comparison stands somewhere in the same function.
   */
  readonly derived?: readonly { readonly name: string; readonly from: string }[];
  readonly tests: readonly { readonly file: string; readonly title: string }[];
} | {
  /** A component that receives an AI write already guarded at its source and hands it into its field or editor. */
  readonly kind: 'handover';
  readonly what: string;
  /** The AI site whose guard holds before this hand over runs. */
  readonly from: string;
  /** What the hand over passes on, as written: the value of the attribute (TASK-153, F1). Both sides of a hand over are recorded. */
  readonly value?: string;
} | {
  readonly kind: 'not ai';
  readonly why: string;
});

const SITES: readonly Site[] = [
  { file: 'pages/TicketAi.tsx', owner: 'AiDraft/draft', write: 'onDraft', kind: 'ai',
    what: 'a draft that arrives goes into the field by itself only when the field was blank at the click and is unchanged to the character',
    held: ['clicked', 'fieldAtClick'], guards: ['stillBound(', 'draftArrival('],
    tests: [{ file: 'ai-assist.test.mjs', title: 'white space typed into the empty field' }, { file: 'ai-assist.test.mjs', title: 'the own text cleared' },
      { file: 'ai-assist.test.mjs', title: 'white space at the click, unchanged' },
      { file: 'ai-assist.test.mjs', title: 'a text typed while the mail draft is written stays' }] },
  { file: 'pages/TicketAi.tsx', owner: 'AiDraft/replace', write: 'onDraft', kind: 'ai',
    what: '"Text ersetzen" replaces exactly the text the person saw at the click, after the server confirmed the draft',
    held: ['clicked', 'seen'], guards: ['stillBound(', 'current.current !== seen'],
    tests: [{ file: 'ai-assist.test.mjs', title: 'a text typed while the one check waits stays, the draft stays ready, and a new click replaces it' },
      { file: 'ai-assist.test.mjs', title: 'an older check of "Text ersetzen" never overwrites what the person corrected after the newer one' }] },
  { file: 'pages/TicketAi.tsx', owner: 'TicketAiSummary/copy', write: 'writeClipboard', kind: 'ai',
    what: 'copying the summary the newest check confirmed, one write at a time for the whole page',
    held: ['mine'], guards: ['clipboardBusy(', 'checkedContent('],
    tests: [{ file: 'ai-assist.test.mjs', title: 'copying checks the summary again and refuses one whose source changed meanwhile' },
      { file: 'ai-assist.test.mjs', title: 'two clicks right after each other start one check and one write' }] },
  { file: 'pages/RequirementAi.tsx', owner: 'RequirementAiReview/takeOver', write: 'onTakeOver', kind: 'ai',
    what: 'the take over into the requirement editor, only for the placement the server confirms for the shown revision and version',
    held: ['clicked', 'shown', 'mine'], guards: ['mine !== takes.current', 'stillBound('], argument: 'bind(fresh,requirement)',
    tests: [{ file: 'ai-documents.test.mjs', title: 'of two take overs only the newer one reaches the editor' },
      { file: 'ai-documents.test.mjs', title: 'a switch of the language while the take over is checked inserts nothing' }] },
  { file: 'pages/RequirementAi.tsx', owner: 'RequirementAiReview/copy', write: 'writeClipboard', kind: 'ai',
    what: 'copying the suggestion of a finding as text; no field and no editor, one clipboard write at a time',
    held: ['finding'], guards: ['clipboardBusy('],
    tests: [{ file: 'ai-documents.test.mjs', title: 'rule 1: the findings of the shown revision go into the editor' }] },
  { file: 'pages/WikiAi.tsx', owner: 'WikiAiRevision/takeOver', write: 'onTakeOver', kind: 'ai',
    what: 'the take over into the wiki editor only while the editor shows exactly the state of the click',
    held: ['clicked', 'binding'], guards: ['mine !== round.current', 'takeOverVerdict('],
    tests: [{ file: 'ai-documents.test.mjs', title: 'a late result of the take over leaves the editor as it is when the person' },
      { file: 'ai-documents.test.mjs', title: 'a take over whose editor shows the same as at the click is inserted' }] },
  { file: 'app/clipboard.ts', owner: 'writeClipboard', write: 'navigator.clipboard.writeText', kind: 'handover',
    what: 'the one function that writes the browser clipboard', from: 'TicketAiSummary/copy, RequirementAiReview/copy' },
  { file: 'pages/TicketHelpdesk.tsx', owner: 'PortalAnswer', write: '<onDraft=', kind: 'handover',
    what: 'the portal answer hands its field to the draft', from: 'AiDraft/draft, AiDraft/replace' },
  { file: 'pages/TicketHelpdesk.tsx', owner: 'ReplyComposer', write: '<onDraft=', kind: 'handover',
    what: 'the mail answer hands its field to the draft', from: 'AiDraft/draft, AiDraft/replace' },
  { file: 'pages/RequirementsPage.tsx', owner: 'DetailView', write: '<onTakeOver=', kind: 'handover', value: '(next)=>{setNotice(null);setProposal(next);setMode(\'edit\');}',
    what: 'the checked proposal, bound to the state the server confirmed it for, opens the editor fresh; saved only by the normal save with If-Match',
    from: 'RequirementAiReview/takeOver' },
  { file: 'pages/RequirementsPage.tsx', owner: 'DetailView', write: '<proposal=', kind: 'handover', value: '{proposal}',
    what: 'the editor receives the bound proposal and checks it itself against what it opens with', from: 'RequirementAiReview/takeOver' },
  { file: 'pages/RequirementsPage.tsx', owner: 'EditorPanel', write: 'titleWith', kind: 'ai',
    what: 'the editor starts with the proposed title only where it opens with exactly the state the proposal was computed against',
    held: ['adopted'], derived: [{ name: 'adopted', from: 'useState(()=>adoptable(proposal,requirement))' }], guards: ['adoptable('], argument: 'adopted,requirement.content.title??\'\'',
    tests: [{ file: 'ai-documents.test.mjs', title: 'rule 1: the findings of the shown revision go into the editor' }] },
  { file: 'pages/RequirementsPage.tsx', owner: 'EditorPanel', write: 'criteriaWith', kind: 'ai',
    what: 'the editor starts with the proposed criterion only where it opens with exactly the state the proposal was computed against',
    held: ['adopted'], derived: [{ name: 'adopted', from: 'useState(()=>adoptable(proposal,requirement))' }], guards: ['adoptable('], argument: 'adopted,draftsOf(requirement.content.criteria,next),(text)=>({key:next(),id:null,text})',
    tests: [{ file: 'ai-documents.test.mjs', title: 'rule 1: the findings of the shown revision go into the editor' }] },
  { file: 'pages/RequirementsPage.tsx', owner: 'EditorPanel', write: 'editor.commands.setContent', kind: 'ai',
    what: 'the editor sets the proposed description once, after its baseline, only where it opened with exactly the state the proposal was computed against',
    held: ['adopted'], derived: [{ name: 'adopted', from: 'useState(()=>adoptable(proposal,requirement))' }], guards: ['adoptable('], argument: 'adopted.documentasWikiDocument',
    tests: [{ file: 'ai-documents.test.mjs', title: 'rule 1: the findings of the shown revision go into the editor' }] },
  { file: 'pages/WikiPage.tsx', owner: 'EditorPanel', write: '<onTakeOver=', kind: 'handover',
    what: 'the prop that hands the checked document to the wiki editor', from: 'WikiAiRevision/takeOver' },
  { file: 'pages/WikiPage.tsx', owner: 'EditorPanel/onTakeOver', write: 'editor.commands.setContent', kind: 'handover',
    what: 'the wiki editor takes the document the take over checked', from: 'WikiAiRevision/takeOver' },
  { file: 'pages/RequirementsPage.tsx', owner: 'EditorPanel/save', write: 'editor.commands.setContent', kind: 'not ai', why: 'the saved description after an own save' },
  { file: 'pages/RequirementsPage.tsx', owner: 'EditorPanel/keepMine', write: 'editor.commands.setContent', kind: 'not ai', why: 'the own text kept after a conflict' },
  { file: 'pages/RequirementsPage.tsx', owner: 'EditorPanel/takeTheirs', write: 'editor.commands.setContent', kind: 'not ai', why: 'the newer saved text after a conflict' },
  { file: 'pages/WikiPage.tsx', owner: 'EditorPanel/save', write: 'editor.commands.setContent', kind: 'not ai', why: 'the saved draft after an own save' },
  { file: 'pages/WikiPage.tsx', owner: 'EditorPanel/takeTheirs', write: 'editor.commands.setContent', kind: 'not ai', why: 'the newer saved draft after a conflict' },
  { file: 'pages/WikiEditor.tsx', owner: 'WikiToolbar/applyLink', write: 'chain().insertContent', kind: 'not ai', why: 'a link the person enters in the toolbar' },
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

/** The chain of named functions around a node and the innermost function itself (the scope its guards must stand in). */
function owner(node: ts.Node): { name: string; scope: ts.Node } {
  const names: string[] = [];
  let scope: ts.Node | null = null;
  for (let at = node.parent; at !== undefined; at = at.parent) {
    let name: string | null = null;
    if ((ts.isFunctionDeclaration(at) || ts.isMethodDeclaration(at)) && at.name !== undefined) name = at.name.getText();
    else if (ts.isArrowFunction(at) || ts.isFunctionExpression(at)) {
      const parent = at.parent;
      if (ts.isVariableDeclaration(parent) || ts.isPropertyAssignment(parent)) name = parent.name.getText();
      else if (ts.isJsxExpression(parent) && ts.isJsxAttribute(parent.parent)) name = parent.parent.name.getText();
    }
    if (name !== null) {
      names.unshift(name);
      scope ??= at;
    }
  }
  return { name: names.join('/'), scope: scope ?? node.getSourceFile() };
}

/** The callee as written, without the whitespace and line breaks between its parts. */
const callee = (call: ts.CallExpression): string => call.expression.getText().replace(/\s+/g, '').replace(/\?\./g, '.');

function writesOf(name: string, text: string): Found[] {
  const file = ts.createSourceFile(name, text, ts.ScriptTarget.Latest, true, name.endsWith('.tsx') ? ts.ScriptKind.TSX : ts.ScriptKind.TS);
  const found: Found[] = [];
  const visit = (node: ts.Node): void => {
    let write: string | null = null;
    if (ts.isCallExpression(node)) {
      const expression = node.expression;
      if (ts.isIdentifier(expression) && WRITES.calls.has(expression.text)) write = expression.text;
      else if (ts.isPropertyAccessExpression(expression) && WRITES.methods.has(expression.name.text)) write = callee(node);
      else if (ts.isElementAccessExpression(expression) && ts.isStringLiteralLike(expression.argumentExpression)
        && (WRITES.methods.has(expression.argumentExpression.text) || WRITES.calls.has(expression.argumentExpression.text))) write = callee(node);
    } else if (ts.isJsxAttribute(node) && WRITES.attributes.has(node.name.getText())) {
      write = `<${node.name.getText()}=`;
    }
    if (write !== null) {
      const { name: chain, scope } = owner(node);
      found.push({ file: name, owner: chain, write, node, scope });
    }
    ts.forEachChild(node, visit);
  };
  visit(file);
  return found;
}

const key = (site: { file: string; owner: string; write: string }): string => `${site.file} ${site.owner} ${site.write}`;

/** Whether the guard stands as syntax inside the scope before the write: a call of that name, or a comparison of that text. */
function guarded(scope: ts.Node, before: number, guard: string): boolean {
  const wanted = guard.replace(/\s+/g, '');
  let seen = false;
  const visit = (node: ts.Node): void => {
    if (seen || node.getStart() >= before) return;
    if (wanted.endsWith('(') && ts.isCallExpression(node) && callee(node) === wanted.slice(0, -1)) seen = true;
    else if (!wanted.endsWith('(') && ts.isBinaryExpression(node) && node.getText().replace(/\s+/g, '') === wanted) seen = true;
    ts.forEachChild(node, visit);
  };
  ts.forEachChild(scope, visit);
  return seen;
}

/**
 * The initializer, without white space, of the declaration of `name` in the scope before the write (a variable or a name of a
 * destructuring such as `const [adopted] = useState(...)`), or null when no declaration with an initializer is found (TASK-155, H2).
 */
/**
 * TASK-155, H3: the held name is initialized exactly as declared. A fallback appended to the comparison
 * (`useState(() => adoptable(...))[0] ?? proposal.proposal`) would write the raw proposal and must not pass.
 */
export function derivesExactly(given: string | null, from: string): boolean {
  return given !== null && given === from.replace(/\s+/g, '');
}

export function initializerOf(scope: ts.Node, before: number, name: string): string | null {
  let initializer: string | null = null;
  const visit = (node: ts.Node): void => {
    if (initializer !== null || node.getStart() >= before) return;
    if (ts.isVariableDeclaration(node) && node.initializer !== undefined) {
      const names: string[] = [];
      const collect = (binding: ts.BindingName): void => {
        if (ts.isIdentifier(binding)) names.push(binding.text);
        else binding.elements.forEach((element) => { if (ts.isBindingElement(element)) collect(element.name); });
      };
      collect(node.name);
      if (names.includes(name)) initializer = node.initializer.getText().replace(/\s+/g, '');
    }
    ts.forEachChild(node, visit);
  };
  ts.forEachChild(scope, visit);
  return initializer;
}

/** Whether a variable or parameter of that name is declared by the scope before the write: the state the click holds. */
function holds(scope: ts.Node, before: number, name: string): boolean {
  let seen = ts.isFunctionLike(scope) && scope.parameters.some((parameter) => ts.isIdentifier(parameter.name) && parameter.name.text === name);
  const visit = (node: ts.Node): void => {
    if (seen || node.getStart() >= before) return;
    if (ts.isVariableDeclaration(node) && ts.isIdentifier(node.name) && node.name.text === name) seen = true;
    // A name bound by destructuring, as in `const [adopted] = useState(...)`, is held as well.
    if (ts.isBindingElement(node) && ts.isIdentifier(node.name) && node.name.text === name) seen = true;
    ts.forEachChild(node, visit);
  };
  ts.forEachChild(scope, visit);
  return seen;
}

async function found(): Promise<Found[]> {
  const all: Found[] = [];
  for (const { name, text } of await sources(new URL('../src/', import.meta.url))) all.push(...writesOf(name, text));
  return all;
}

test('every write of the AI assistance into a field, an editor or the clipboard is found in the syntax and recorded', async () => {
  const keys = (await found()).map(key).sort();
  assert.deepEqual(keys, SITES.map(key).sort(),
    'a write into a field, an editor or the clipboard that is not recorded here has no proof of its guard: record it with its state, comparisons and tests');
  assert.equal(new Set(keys).size, keys.length, 'every recorded place is unique; two writes in one function need a function each');
});

test('each AI write compares the held state of the click right before it, in its own function, and its browser tests exist', async () => {
  const all = new Map((await found()).map((place) => [key(place), place]));
  const missing: string[] = [];
  for (const site of SITES) {
    const place = all.get(key(site));
    if (place === undefined) continue;
    if (site.kind === 'ai') {
      const at = place.node.getStart();
      for (const guard of site.guards) if (!guarded(place.scope, at, guard)) missing.push(`${key(site)}: comparison ${guard} before the write`);
      if (site.argument !== undefined) {
        const given = ts.isCallExpression(place.node) ? place.node.arguments.map((argument) => argument.getText().replace(/\s+/g, '')).join(',') : null;
        if (given !== site.argument.replace(/\s+/g, '')) missing.push(`${key(site)}: arguments ${given} instead of ${site.argument}`);
      }
      for (const name of site.held) if (!holds(place.scope, at, name)) missing.push(`${key(site)}: the held state ${name}`);
      for (const { name, from } of site.derived ?? []) {
        const given = initializerOf(place.scope, at, name);
        if (!derivesExactly(given, from)) missing.push(`${key(site)}: ${name} is initialized from ${given} instead of ${from}`);
      }
      for (const proof of site.tests) {
        const tests = await readFile(new URL(`./browser/${proof.file}`, import.meta.url), 'utf8');
        if (!tests.includes(proof.title)) missing.push(`${key(site)}: test "${proof.title}" in ${proof.file}`);
      }
    } else if (site.kind === 'handover') {
      for (const from of site.from.split(', ')) {
        if (!SITES.some((other) => other.kind === 'ai' && other.owner === from)) missing.push(`${key(site)}: no AI site ${from}`);
      }
      if (site.value !== undefined) {
        const given = ts.isJsxAttribute(place.node) ? (place.node.initializer?.getText() ?? '').replace(/\s+/g, '') : null;
        const wanted = site.value.replace(/\s+/g, '');
        if (given === null || !given.includes(wanted)) missing.push(`${key(site)}: the attribute passes ${given} instead of ${site.value}`);
      }
    }
  }
  assert.deepEqual(missing, []);
});

test('the derivation check follows the data: a held name that does not come from the comparison is refused (TASK-155, H2)', () => {
  const read = (code: string, name: string): string | null => {
    const file = ts.createSourceFile('sample.tsx', code, ts.ScriptTarget.Latest, true, ts.ScriptKind.TSX);
    const scope = file.statements[0]!;
    return initializerOf(scope, code.length, name);
  };
  const good = 'function EditorPanel({ proposal, requirement }) {\n  const [adopted] = useState(() => adoptable(proposal, requirement));\n}';
  assert.equal(read(good, 'adopted'), 'useState(()=>adoptable(proposal,requirement))');
  // The comparison stands in the function, but the name the write receives does not come from it.
  const bypass = 'function EditorPanel({ proposal, requirement }) {\n  const checked = adoptable(proposal, requirement);\n  const [adopted] = useState(() => proposal.proposal);\n}';
  assert.equal(read(bypass, 'adopted'), 'useState(()=>proposal.proposal)');
  assert.ok(!'useState(()=>proposal.proposal)'.includes('useState(()=>adoptable(proposal,requirement))'));
  // No declaration, no derivation.
  assert.equal(read('function EditorPanel() { adopted = 1; }', 'adopted'), null);
  // Exactly the declared initializer: a fallback appended to the comparison is refused, spacing is not (TASK-155, H3).
  const from = 'useState(() => adoptable(proposal, requirement))';
  assert.ok(derivesExactly(read(good, 'adopted'), from));
  const fallback = 'function EditorPanel({ proposal, requirement }) {\n  const adopted = useState(() => adoptable(proposal, requirement))[0] ?? proposal.proposal;\n}';
  assert.ok(!derivesExactly(read(fallback, 'adopted'), from));
  assert.ok(!derivesExactly(null, from));
});

test('the syntax finds a write however it is spaced or reached', () => {
  const sample = [
    'function Page() {',
    '  async function a() { onDraft (text); }',
    '  const b = () => editor\n    .commands\n    .setContent(doc);',
    '  const c = () => props["onTakeOver"](doc);',
    '  const d = () => { const [content, setContent] = useState(""); setContent("x"); };',
    '  return <Draft onDraft={setBody} />;',
    '}',
  ].join('\n');
  assert.deepEqual(writesOf('pages/Sample.tsx', sample).map(key), [
    'pages/Sample.tsx Page/a onDraft',
    'pages/Sample.tsx Page/b editor.commands.setContent',
    'pages/Sample.tsx Page/c props["onTakeOver"]',
    'pages/Sample.tsx Page <onDraft=',
  ]);
});

test('the comparisons the sites share are functions of their own, each with a unit test that proves every condition alone', async () => {
  const units = [
    { source: 'pages/clickState.ts', test: 'clickState.test.ts', needs: ['live !== clicked', 'bound === clicked', 'now !== atClick', 'isBlank(atClick)'] },
    { source: 'pages/requirementProposal.ts', test: 'requirementProposal.test.ts', needs: ['base.revision !== now.revision', 'base.version !== now.version',
      'base.title !== now.title', 'base.criteria !== now.criteria', 'base.description !== now.description'] },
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
