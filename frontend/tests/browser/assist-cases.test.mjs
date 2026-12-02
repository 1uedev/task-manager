import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { test } from 'node:test';
import { createBackend } from './backend.mjs';

// TASK-148 (F3, F6): the shared case catalog contracts/cases/assist-routes.json against the stand in, with the same cases
// AssistDocumentsApiTest runs against the server. Each case starts from a fresh stand in; a case this side does not know fails.

const catalog = JSON.parse(await readFile(new URL('../../../contracts/cases/assist-routes.json', import.meta.url), 'utf8'));
const OLLAMA = '00000000-0000-4000-8000-0000001481a1';
const LLAMA = '00000000-0000-4000-8000-0000001481b1';
const FIELDS = ['title', 'description', 'criteria', 'priority', 'owner'];
const paragraph = (...content) => ({ type: 'paragraph', content });
const text = (value, marks) => (marks ? { type: 'text', text: value, marks } : { type: 'text', text: value });
const heading = (value) => ({ type: 'heading', attrs: { level: 2 }, content: [text(value)] });
const doc = (...content) => ({ type: 'doc', content });

function withModel(backend) {
  backend.state.ai.providers.push({ id: OLLAMA, kind: 'ollama', name: 'Lokal', baseUrl: 'http://ollama:11434', apiKey: null, caCertificate: null,
    dataPath: 'local', enabled: true, version: 1, updatedAt: '2026-12-01T08:00:00Z', updatedBy: backend.anna.id, removed: false });
  backend.state.ai.models.push({ id: LLAMA, providerId: OLLAMA, name: 'Lokal', modelKey: 'llama3.2', contextTokens: 120000, outputTokens: 2000, enabled: true,
    version: 1, updatedAt: '2026-12-01T08:00:00Z', removed: false });
  for (const useCase of ['requirement_review', 'wiki_revision']) {
    backend.state.ai.assignments.set(useCase, { useCase, modelId: LLAMA, enabled: true, version: 1, updatedAt: '2026-12-01T08:00:00Z' });
  }
}

let groups = 0;
/** A group of its own with actions and field rules of requirements, so a test can take the person out of exactly it. */
function group(backend, account, actions, { read = [], write = [] } = {}) {
  const added = { id: `00000000-0000-4000-8000-0000001482${String(groups++ % 100).padStart(2, '0')}`, name: `Fall ${groups}`, members: [account.id],
    actions: actions.map((action) => ({ action, projectId: null })),
    fields: [...read.map((field) => ({ resourceType: 'requirement', field, projectId: null, operation: 'read', effect: 'allow' })),
      ...write.map((field) => ({ resourceType: 'requirement', field, projectId: null, operation: 'write', effect: 'allow' }))] };
  backend.state.groups.push(added);
  return added;
}
const leave = (account, ...from) => from.forEach((entry) => { entry.members = entry.members.filter((id) => id !== account.id); });

function disagreement(name, expected, answer) {
  const code = answer.status >= 400 ? answer.body?.code ?? null : null;
  if (answer.status !== expected.status || code !== expected.code) {
    return `${name}: ${answer.status} ${code} instead of ${expected.status} ${expected.code} (${JSON.stringify(answer.body)})`;
  }
  if (expected.violations && JSON.stringify(answer.body.violations) !== JSON.stringify(expected.violations)) {
    return `${name}: violations ${JSON.stringify(answer.body.violations)} instead of ${JSON.stringify(expected.violations)}`;
  }
  return null;
}

// ------------------------------------------------------------------------------------------------ requirements

function requirementSetting() {
  const backend = createBackend();
  withModel(backend);
  const editor = backend.anna;
  group(backend, editor, ['requirement.read', 'requirement.edit', 'requirement.approve', 'wiki.read', 'wiki.edit', 'wiki.publish', 'ai.use'],
    { read: FIELDS, write: FIELDS });
  backend.state.ai.reviewAnswer = { findings: [{ kind: 'not_measurable', location: 'zeitnah', reason: 'Nicht messbar', suggestion: 'innerhalb von 5 Minuten',
    sources: ['S1'] }] };
  const item = backend.addRequirement(editor, 'Kunden erhalten zeitnah eine Antwort', {
    description: doc(paragraph(text('Der Support antwortet auf neue Anfragen.'))),
    criteria: ['Die erste Antwort kommt zeitnah.', 'Die Kundschaft sieht den Status im Portal.'] });
  return { backend, editor, item };
}

const etag = (backend, item) => backend.requirementCall(backend.anna, 'GET', `/requirements/${item.id}`).etag;
function change(backend, item, method, tail, body = {}) {
  const answer = backend.requirementCall(backend.anna, method, `/requirements/${item.id}${tail}`, body, { headers: { 'if-match': etag(backend, item) } });
  assert.ok(answer.status === 200, `${method} ${tail}: ${JSON.stringify(answer.body)}`);
  return answer;
}
const saveTitle = (backend, item) => change(backend, item, 'PATCH', '', { title: 'Kunden erhalten bald eine Antwort' });
function openRevision2(backend, item) {
  change(backend, item, 'POST', '/submit');
  change(backend, item, 'POST', '/approve', { revision: 1 });
  change(backend, item, 'PATCH', '', { title: 'Kunden erhalten schnell eine Antwort' });
  assert.equal(item.revision, 2);
}

function requirementTakeover(name) {
  const { backend, item } = requirementSetting();
  const p = backend.ben;
  const read = group(backend, p, ['requirement.read'], { read: ['description', 'criteria', 'priority', 'owner'] });
  const titleRead = group(backend, p, [], { read: ['title'] });
  const edit = group(backend, p, ['requirement.edit']);
  const write = group(backend, p, [], { write: ['title'] });
  const ai = group(backend, p, ['ai.use']);
  let revision = 1;
  switch (name) {
    case 'started_on_older_revision': case 'started_on_older_revision_and_saved': case 'expired_started_on_older_revision': openRevision2(backend, item); break;
    case 'started_on_discarded': change(backend, item, 'POST', '/discard'); break;
    case 'running': backend.state.ai.aiHold = true; break;
    case 'failed': backend.state.ai.aiFail = 'ai.invalid_output'; break;
    default: break;
  }
  const current = revision === item.revision;
  const started = backend.call(p, 'POST', `/api/v1/requirements/${item.id}/ai/review`, { revision, version: current ? item.version : null, language: 'de' });
  assert.equal(started.status, 202, `${name}: ${JSON.stringify(started.body)}`);
  const run = started.body.runId;
  switch (name) {
    case 'read_lost': case 'read_lost_and_unknown_field': leave(p, read); break;
    case 'title_saved': case 'started_on_older_revision_and_saved': saveTitle(backend, item); break;
    case 'priority_saved': change(backend, item, 'PATCH', '', { priority: 'high' }); break;
    case 'submitted': change(backend, item, 'POST', '/submit'); break;
    case 'new_revision': openRevision2(backend, item); break;
    case 'discarded': change(backend, item, 'POST', '/discard'); break;
    case 'title_read_rule_lost': leave(p, titleRead); break;
    case 'ai_use_lost': leave(p, ai); break;
    case 'expired': backend.state.ai.aiExpired = true; break;
    case 'expired_and_saved': backend.state.ai.aiExpired = true; saveTitle(backend, item); break;
    case 'expired_started_on_older_revision': backend.state.ai.aiExpired = true; break;
    case 'expired_and_new_revision': backend.state.ai.aiExpired = true; openRevision2(backend, item); break;
    case 'expired_and_discarded': backend.state.ai.aiExpired = true; change(backend, item, 'POST', '/discard'); break;
    case 'expired_and_edit_lost': backend.state.ai.aiExpired = true; leave(p, edit); break;
    case 'ai_use_lost_and_saved': leave(p, ai); saveTitle(backend, item); break;
    case 'title_read_rule_lost_and_saved': leave(p, titleRead); saveTitle(backend, item); break;
    case 'edit_lost': leave(p, edit); break;
    case 'write_rule_lost': leave(p, write); break;
    case 'edit_lost_and_title_read_rule_lost': leave(p, edit, titleRead); break;
    case 'edit_lost_and_saved': leave(p, edit); saveTitle(backend, item); break;
    case 'unchanged': case 'unknown_field': case 'run_of_another_person': case 'run_of_another_requirement': case 'running': case 'failed':
    case 'started_on_older_revision': case 'started_on_discarded': break;
    default: throw new Error(`the stand in does not know the case ${name}`);
  }
  const who = name === 'run_of_another_person' ? backend.anna : p;
  const target = name === 'run_of_another_requirement' ? backend.addRequirement(backend.anna, 'Ein anderer Titel') : item;
  return backend.call(who, 'GET', `/api/v1/requirements/${target.id}/ai/review/${run}`, {}, `field=${name.endsWith('unknown_field') ? 'owner' : 'title'}`);
}

// TASK-149, F3: a case about an expired suggestion runs once per row state of the catalog; the stand in keeps no rows, so both
// states are the same expiry and must give the same answer (the server runs them with the row kept and with the row deleted).
const rowStates = (name) => (name.startsWith('expired') ? catalog.expiredRows : ['kept']);

test('the take over route of the requirement answers every case of the shared catalog like the server', () => {
  assert.deepEqual(catalog.expiredRows, ['kept', 'deleted']);
  const failures = catalog.takeover.requirement.flatMap((expected) => rowStates(expected.case)
    .map((state) => disagreement(`${expected.case} (${state})`, expected, requirementTakeover(expected.case)))).filter(Boolean);
  assert.deepEqual(failures, []);
});

function requirementStart(name, expected) {
  const { backend, item } = requirementSetting();
  const body = { revision: 1, version: item.version, language: 'de' };
  let who = backend.anna;
  const outsider = backend.nora;
  outsider.passwordChangeRequired = false;
  switch (name) {
    case 'empty_body_hidden_requirement': return backend.call(outsider, 'POST', `/api/v1/requirements/${item.id}/ai/review`, null);
    case 'unknown_language_hidden_requirement': body.language = 'fr'; who = outsider; break;
    case 'hidden_requirement': who = outsider; break;
    case 'unknown_revision': body.revision = 7; break;
    case 'current_without_version': body.version = null; break;
    case 'current_with_older_version': saveTitle(backend, item); break;
    case 'without_ai_use': who = backend.ben; group(backend, who, ['requirement.read'], { read: FIELDS }); break;
    case 'english': body.language = 'en'; break;
    case 'german': break;
    default: throw new Error(`the stand in does not know the case ${name}`);
  }
  const started = backend.call(who, 'POST', `/api/v1/requirements/${item.id}/ai/review`, body);
  if (started.status === 202 && expected.labels) {
    const labels = backend.state.ai.contexts.at(-1).sources.map((source) => source.label);
    if (JSON.stringify(labels) !== JSON.stringify(expected.labels)) return { status: 599, body: { code: `labels ${JSON.stringify(labels)}` } };
    // The start answer names every source with the text the model received (contract RequirementReviewSource, TASK-148, F4).
    const said = backend.state.ai.contexts.at(-1).sources.map((source) => source.text);
    const named = started.body.sources.map((source) => source.text);
    if (!said.every((text) => typeof text === 'string' && text !== '') || JSON.stringify(said) !== JSON.stringify(named)) {
      return { status: 599, body: { code: `texts ${JSON.stringify(said)} ${JSON.stringify(named)}` } };
    }
  }
  return started;
}

// ------------------------------------------------------------------------------------------------ wiki

const INTRODUCTION = 'Dieser Text ist eine sehr lange und ausführliche Einleitung.';
const page = (introduction, end = 'Schluss') => doc(heading('Einleitung'), paragraph(text(introduction)), heading('Ablauf'),
  paragraph(text('Erst die Anfrage öffnen, dann alles prüfen.')), heading('Ende'), paragraph(text(end)));

function wikiSetting() {
  const backend = createBackend();
  withModel(backend);
  group(backend, backend.anna, ['wiki.read', 'wiki.edit', 'wiki.publish', 'ai.use']);
  const added = backend.addWikiPage(backend.anna, 'Ablauf', page(INTRODUCTION));
  return { backend, added };
}
const wikiBase = (added) => `/wiki/pages/${added.id}`;
function wikiChange(backend, added, method, tail, body, headers = {}) {
  const answer = backend.wikiCall(backend.anna, method, `${wikiBase(added)}${tail}`, body, { headers });
  assert.ok(answer.status === 200, `${method} ${tail}: ${JSON.stringify(answer.body)}`);
  return answer;
}
const saveDraft = (backend, added, content) => wikiChange(backend, added, 'PUT', '/draft', { title: 'Ablauf', content },
  { 'if-match': `"${added.draftRevision}"` });
const publish = (backend, added) => wikiChange(backend, added, 'POST', '/publish', { revision: added.draftRevision }, { 'if-match': `"${added.draftRevision}"` });
const archive = (backend, added) => wikiChange(backend, added, 'POST', '/archive', { version: added.version });

function wikiResult(name) {
  const { backend, added } = wikiSetting();
  const p = backend.ben;
  const read = group(backend, p, ['wiki.read']);
  const edit = group(backend, p, ['wiki.edit']);
  const publishing = group(backend, p, ['wiki.publish']);
  const ai = group(backend, p, ['ai.use']);
  if ((name.startsWith('edit_lost') || name === 'expired_and_edit_lost') && !name.endsWith('unpublished')) publish(backend, added);
  if (name === 'running') backend.state.ai.aiHold = true;
  if (name === 'failed') backend.state.ai.aiFail = 'ai.invalid_output';
  const started = backend.call(p, 'POST', `/api/v1${wikiBase(added)}/ai/revision`, { revision: added.draftRevision, section: 1, goal: 'shorter' });
  assert.equal(started.status, 202, `${name}: ${JSON.stringify(started.body)}`);
  const run = started.body.runId;
  const sectionSaved = page('Eine andere Einleitung.');
  switch (name) {
    case 'other_section_saved': saveDraft(backend, added, page(INTRODUCTION, 'Schluss neu')); break;
    case 'published': publish(backend, added); break;
    case 'section_saved': saveDraft(backend, added, sectionSaved); break;
    case 'heading_inserted_before': saveDraft(backend, added, doc(heading('Vorwort'), paragraph(text('Neu.')), heading('Einleitung'),
      paragraph(text(INTRODUCTION)), heading('Ende'), paragraph(text('Schluss')))); break;
    case 'all_wiki_rights_lost': leave(p, read, edit, publishing); break;
    case 'read_lost_edit_kept': leave(p, read); break;
    case 'edit_lost': leave(p, edit); break;
    case 'edit_lost_unpublished': leave(p, edit, publishing); break;
    case 'archived': archive(backend, added); break;
    case 'archived_without_publish': leave(p, publishing); archive(backend, added); break;
    case 'ai_use_lost': leave(p, ai); break;
    case 'expired': backend.state.ai.aiExpired = true; break;
    case 'expired_and_section_saved': backend.state.ai.aiExpired = true; saveDraft(backend, added, sectionSaved); break;
    case 'expired_and_edit_lost': backend.state.ai.aiExpired = true; leave(p, edit); break;
    case 'expired_and_archived': backend.state.ai.aiExpired = true; archive(backend, added); break;
    case 'edit_lost_and_section_saved': leave(p, edit); saveDraft(backend, added, sectionSaved); break;
    case 'archived_and_section_saved': saveDraft(backend, added, sectionSaved); archive(backend, added); break;
    case 'ai_use_lost_and_section_saved': leave(p, ai); saveDraft(backend, added, sectionSaved); break;
    case 'unchanged': case 'unknown_language': case 'other_language': case 'run_of_another_person': case 'running': case 'failed': break;
    default: throw new Error(`the stand in does not know the case ${name}`);
  }
  const who = name === 'run_of_another_person' ? backend.anna : p;
  const language = name === 'unknown_language' ? 'language=fr' : name === 'other_language' ? 'language=en' : '';
  return backend.call(who, 'GET', `/api/v1${wikiBase(added)}/ai/revision/${run}`, {}, language);
}

test('the result route of the wiki answers every case of the shared catalog like the server', () => {
  const failures = catalog.takeover.wiki.flatMap((expected) => rowStates(expected.case)
    .map((state) => disagreement(`${expected.case} (${state})`, expected, wikiResult(expected.case)))).filter(Boolean);
  assert.deepEqual(failures, []);
});

function wikiStart(name, expected) {
  const { backend, added } = wikiSetting();
  const unknown = '/api/v1/wiki/pages/00000000-0000-4000-8000-00000014ffff/ai/revision';
  let route = `/api/v1${wikiBase(added)}/ai/revision`;
  let query = '';
  const body = { revision: added.draftRevision, section: 1, goal: 'shorter' };
  let who = backend.anna;
  switch (name) {
    case 'empty_body_unknown_page': return backend.call(who, 'POST', unknown, null);
    case 'empty_own_goal_unknown_language_unknown_page': body.goal = 'custom'; body.text = ' '; route = unknown; query = 'language=fr'; break;
    case 'unknown_language_unknown_page': route = unknown; query = 'language=fr'; break;
    case 'unknown_page': route = unknown; break;
    case 'reader_without_edit': publish(backend, added); who = backend.ben; group(backend, who, ['wiki.read', 'ai.use']); break;
    case 'archived': archive(backend, added); break;
    case 'missing_language_version': query = 'language=en'; break;
    case 'older_revision': saveDraft(backend, added, page('Neu.')); break;
    case 'older_revision_and_unknown_section': saveDraft(backend, added, page('Neu.')); body.section = 9; break;
    case 'unknown_section': body.section = 9; break;
    case 'without_ai_use': who = backend.ben; group(backend, who, ['wiki.read', 'wiki.edit']); break;
    case 'german_section': break;
    case 'english_section': case 'english_whole_page': {
      backend.addWikiLanguage(added, 'en', backend.anna, { title: 'Process', content: doc(heading('Introduction'), paragraph(text('A long introduction.'))) });
      query = 'language=en';
      body.revision = added.variants.en.draftRevision;
      body.section = name === 'english_section' ? 1 : null;
      break;
    }
    default: throw new Error(`the stand in does not know the case ${name}`);
  }
  const started = backend.call(who, 'POST', route, body, query);
  if (started.status === 202 && expected.labels) {
    const labels = backend.state.ai.contexts.at(-1).sources.map((source) => source.label);
    if (JSON.stringify(labels) !== JSON.stringify(expected.labels)) return { status: 599, body: { code: `labels ${JSON.stringify(labels)}` } };
  }
  return started;
}

test('the start routes answer every case of the shared catalog like the server', () => {
  const failures = [
    ...catalog.requests.requirement.map((expected) => disagreement(expected.case, expected, requirementStart(expected.case, expected))),
    ...catalog.requests.wiki.map((expected) => disagreement(expected.case, expected, wikiStart(expected.case, expected))),
  ].filter(Boolean);
  assert.deepEqual(failures, []);
});

// ------------------------------------------------------------------------------------------------ visible text

const documents = JSON.parse(await readFile(new URL('../../../contracts/cases/visible-text.json', import.meta.url), 'utf8'));

test('the description source of the stand in is the visible text of every document of the shared catalog', () => {
  const failures = [];
  for (const entry of documents.cases) {
    const { backend } = requirementSetting();
    const item = backend.addRequirement(backend.anna, 'Titel', { description: entry.document, criteria: ['K'] });
    const started = backend.call(backend.anna, 'POST', `/api/v1/requirements/${item.id}/ai/review`, { revision: 1, version: item.version, language: 'de' });
    assert.equal(started.status, 202, `${entry.case}: ${JSON.stringify(started.body)}`);
    const description = started.body.sources.find((source) => source.part === 'description');
    const text = description === undefined ? '' : description.text;
    if (text !== entry.text) failures.push(`${entry.case}: ${JSON.stringify(text)}`);
    const sent = backend.state.ai.contexts.at(-1).sources.find((source) => source.part === 'description');
    if ((sent?.text ?? '') !== text) failures.push(`${entry.case}: the model received ${JSON.stringify(sent?.text)}`);
  }
  assert.deepEqual(failures, []);
  assert.equal(documents.cases.length, 20, 'every case ran');
});
