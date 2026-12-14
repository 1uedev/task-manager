import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { test } from 'node:test';
import { createBackend } from './backend.mjs';
import { withTicket } from './assistTicket.mjs';
import { bindAssistRequest, javaInstant } from './springBinding.mjs';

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
// A text of the catalog (TASK-149, F6): a string, or `around` + `times` times `repeat` + `around`.
const spec = (value) => (typeof value === 'string' ? value : `${value.around ?? ''}${value.repeat.repeat(value.times)}${value.around ?? ''}`);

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
    case 'own_goal_of_no_break_space_unknown_page': case 'own_goal_of_information_separator_unknown_page': case 'own_goal_of_ideographic_space_unknown_page':
    case 'own_goal_of_500_after_strip_unknown_page': case 'own_goal_of_501_unknown_page': case 'own_goal_of_500_with_no_break_spaces_unknown_page':
      body.goal = 'custom'; body.text = spec(expected.goalText); route = unknown; break;
    case 'page_of_no_break_space': case 'page_of_ideographic_space': case 'page_of_information_separator': case 'page_of_spaces_and_tabs':
      // TASK-149, F6: the whole page holds one paragraph of white space only; the server counts it as blank like isBlank (a section
      // always holds its heading, so only the whole page can be empty).
      saveDraft(backend, added, doc(paragraph(text(spec(expected.pageText)))));
      body.revision = added.draftRevision;
      body.section = null;
      break;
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

// ------------------------------------------------------------------------------------------------ tickets

function ticketSetting({ aiUse = true } = {}) {
  const backend = createBackend();
  const prepared = withTicket(backend, { aiUse, language: 'en' });
  return { backend, ...prepared, who: backend.ben, base: `/api/v1/projects/${backend.project.id}/tickets` };
}

function ticketStart(name, expected) {
  const { backend, ticket, who, base } = ticketSetting();
  const route = (tail) => `${base}/${ticket.number}/ai/${tail}`;
  switch (name) {
    case 'summary_unknown_language': return backend.call(who, 'POST', route('summary'), { language: 'fr' });
    case 'summary_german': return backend.call(who, 'POST', route('summary'), { language: 'de' });
    case 'summary_english': return backend.call(who, 'POST', route('summary'), { language: 'en' });
    case 'draft_without_channel': return backend.call(who, 'POST', route('reply-draft'), {});
    case 'draft_unknown_channel': return backend.call(who, 'POST', route('reply-draft'), { channel: 'fax' });
    case 'draft_by_mail': return backend.call(who, 'POST', route('reply-draft'), { channel: 'mail' });
    case 'draft_in_the_portal': return backend.call(who, 'POST', route('reply-draft'), { channel: 'portal' });
    default:
      if (expected.goalText === undefined) throw new Error(`the stand in does not know the case ${name}`);
      return backend.call(who, 'POST', route('reply-draft'), { channel: 'mail', goal: spec(expected.goalText) });
  }
}

// TASK-149 (F6): the texts of the sources of a ticket with the white space of Java, the same cases the server test runs.
function ticketSources(expected) {
  const { backend, ticket, mail, base, who } = ticketSetting();
  const name = `ticket sources ${expected.case}`;
  // Ben reads the description of the ticket too, as the person of the server test does.
  backend.state.groups.find((group) => group.name === 'Support').fields.push(
    { resourceType: 'ticket', field: 'description', projectId: backend.project.id, operation: 'read', effect: 'allow' });
  Object.assign(ticket.values, { title: expected.title, description: expected.description });
  Object.assign(mail, { fromName: expected.name, subject: expected.subject, body: expected.body });
  const failures = [];
  const summary = backend.call(who, 'POST', `${base}/${ticket.number}/ai/summary`, { language: 'de' });
  if (summary.status !== 202) return [`${name}: summary ${summary.status} ${JSON.stringify(summary.body)}`];
  const [fields, entry] = backend.state.ai.contexts.at(-1).sources.map((source) => source.text);
  const lines = fields.split('\n');
  if (entry !== expected.entry) failures.push(`${name}: entry ${JSON.stringify(entry)} instead of ${JSON.stringify(expected.entry)}`);
  if (expected.titleLine === null ? lines.some((line) => line.startsWith('Titel: ')) : !lines.includes(expected.titleLine)) {
    failures.push(`${name}: title line in ${JSON.stringify(fields)} expected ${JSON.stringify(expected.titleLine)}`);
  }
  if (expected.descriptionBlock === null) {
    if (lines.includes('Beschreibung:')) failures.push(`${name}: description block in ${JSON.stringify(fields)}`);
  } else if (!fields.endsWith(expected.descriptionBlock) || !fields.includes(`\n${expected.descriptionBlock}`)) {
    failures.push(`${name}: description block ${JSON.stringify(fields)} expected to end with ${JSON.stringify(expected.descriptionBlock)}`);
  }
  const draft = backend.call(who, 'POST', `${base}/${ticket.number}/ai/reply-draft`, { channel: 'mail' });
  if (draft.status !== 202) return [...failures, `${name}: draft ${draft.status} ${JSON.stringify(draft.body)}`];
  const sources = backend.state.ai.contexts.at(-1).sources;
  if (expected.draftTitle === null) {
    if (sources[0]?.kind !== 'mail') failures.push(`${name}: a blank title is no source, first ${JSON.stringify(sources[0])}`);
  } else if (sources[0]?.text !== expected.draftTitle) {
    failures.push(`${name}: draft title ${JSON.stringify(sources[0]?.text)} instead of ${JSON.stringify(expected.draftTitle)}`);
  }
  return failures;
}

function ticketOptions(expected) {
  const { backend, ticket, who, base } = ticketSetting({ aiUse: expected.who !== 'without_ai_use' });
  return backend.call(who, 'GET', `${base}/${expected.unknownTicket ? 9999 : ticket.number}/ai`);
}

// ------------------------------------------------------------------------------------------------ options

/** A portal account of a customer organization; the refusal looks at the kind of the account before any object, as the server does. */
function portalAccount(backend) {
  const portal = { id: '00000000-0000-4000-8000-0000000149e1', username: 'kunde.portal', displayName: 'Kunde', password: 'Portal-Passwort-1', active: true,
    passwordChangeRequired: false, createdAt: '2026-11-02T08:00:00Z', kind: 'portal', organizationId: '00000000-0000-4000-8000-0000000149c1', contactId: null };
  backend.state.accounts.push(portal);
  return portal;
}

function requirementOptions(expected) {
  const { backend, item } = requirementSetting();
  let who = backend.anna;
  if (expected.who === 'outsider') {
    who = backend.nora;
    who.passwordChangeRequired = false;
  }
  if (expected.who === 'without_ai_use') {
    who = backend.ben;
    group(backend, who, ['requirement.read'], { read: FIELDS });
  }
  if (expected.who === 'portal') who = portalAccount(backend);
  return backend.call(who, 'GET', `/api/v1/requirements/${item.id}/ai`, {}, expected.query);
}

function wikiOptions(expected) {
  const { backend, added } = wikiSetting();
  let who = backend.anna;
  if (expected.who === 'without_ai_use') {
    who = backend.ben;
    group(backend, who, ['wiki.read', 'wiki.edit']);
  }
  if (expected.who === 'reader_without_edit') {
    publish(backend, added);
    who = backend.ben;
    group(backend, who, ['wiki.read', 'ai.use']);
  }
  if (expected.who === 'portal') who = portalAccount(backend);
  if (expected.archived) archive(backend, added);
  const route = expected.unknownPage ? '/api/v1/wiki/pages/00000000-0000-4000-8000-00000014ffff/ai' : `/api/v1${wikiBase(added)}/ai`;
  return backend.call(who, 'GET', route, {}, expected.query);
}

test('the start routes answer every case of the shared catalog like the server', () => {
  const failures = [
    ...catalog.requests.requirement.map((expected) => disagreement(expected.case, expected, requirementStart(expected.case, expected))),
    ...catalog.requests.wiki.map((expected) => disagreement(expected.case, expected, wikiStart(expected.case, expected))),
    ...catalog.requests.ticket.map((expected) => disagreement(`ticket ${expected.case}`, expected, ticketStart(expected.case, expected))),
  ].filter(Boolean);
  assert.deepEqual(failures, []);
});

test('the option routes answer every case of the shared catalog like the server', () => {
  const failures = [];
  const check = (name, expected, answer, key) => {
    failures.push(disagreement(name, expected, answer));
    if (answer.status === 200 && key.some((entry) => expected[entry] !== answer.body[entry])) failures.push(`${name}: options ${JSON.stringify(answer.body)}`);
  };
  for (const expected of catalog.options.requirement) check(`requirement ${expected.case}`, expected, requirementOptions(expected), ['review']);
  for (const expected of catalog.options.wiki) check(`wiki ${expected.case}`, expected, wikiOptions(expected), ['revision']);
  for (const expected of catalog.options.ticket) check(`ticket ${expected.case}`, expected, ticketOptions(expected), ['summary', 'replyDraft']);
  assert.deepEqual(failures.filter(Boolean), []);
});

// ------------------------------------------------------------------------------------------------ sizes

/**
 * TASK-149, F6 and H1: the limit of the merged version at the fetch of a wiki revision in UTF-8 bytes, with the same cases as the
 * server (AssistDocumentsApiTest). The draft is 100 bytes under the limit, built from ASCII or from a letter of two bytes, the
 * revised section grows it by 100 + `over` bytes, and the returned document has exactly the size the case names.
 */
test('the merged version answers every size case of the shared catalog like the server', () => {
  const limit = catalog.limits.documentBytes;
  assert.equal(limit, 1024 * 1024);
  const bytes = (content) => Buffer.byteLength(JSON.stringify(content), 'utf8');
  const failures = [];
  for (const expected of catalog.sizes) {
    const { backend, added } = wikiSetting();
    const introduction = INTRODUCTION;
    const content = (tail) => doc(heading('Einleitung'), paragraph(text(introduction)), heading('Ablauf'), paragraph(text('Erst die Anfrage öffnen, dann alles prüfen.')),
      heading('Ende'), paragraph(text(`Schluss${tail}`)));
    const needed = limit - 100 - bytes(content(''));
    const filler = expected.filler === 'two_byte' ? 'é'.repeat(Math.floor(needed / 2)) + (needed % 2 === 1 ? 'x' : '') : 'x'.repeat(needed);
    assert.equal(bytes(content(filler)), limit - 100, `${expected.case}: the draft is 100 bytes under the limit`);
    const saved = backend.wikiCall(backend.anna, 'PUT', `${wikiBase(added)}/draft`, { title: 'Ablauf', content: content(filler) }, { headers: { 'if-match': `"${added.draftRevision}"` } });
    assert.equal(saved.status, 200, `${expected.case}: the draft itself is valid ${JSON.stringify(saved.body).slice(0, 200)}`);
    const grown = 100 + expected.over;
    backend.state.ai.wikiRevise = (blocks) => blocks.map((block, index) => {
      if (index !== 1) return block;
      return { ...block, content: [{ type: 'text', text: `${introduction} ${'y'.repeat(grown - 1)}` }] };
    });
    const started = backend.call(backend.anna, 'POST', `/api/v1${wikiBase(added)}/ai/revision`, { revision: added.draftRevision, section: 1, goal: 'clearer' });
    assert.equal(started.status, 202, `${expected.case}: ${JSON.stringify(started.body)}`);
    const fetched = backend.call(backend.anna, 'GET', `/api/v1${wikiBase(added)}/ai/revision/${started.body.runId}`, {});
    failures.push(disagreement(expected.case, expected, fetched));
    if (fetched.status === 200 && bytes(fetched.body.document) !== limit + expected.over) {
      failures.push(`${expected.case}: the returned document has ${bytes(fetched.body.document)} bytes instead of ${limit + expected.over}`);
    }
  }
  assert.deepEqual(failures.filter(Boolean), []);
});

// ------------------------------------------------------------------------------------------------ inputs

const inputs = JSON.parse(await readFile(new URL('../../../contracts/cases/assist-inputs.json', import.meta.url), 'utf8'));

/** The placeholders of a request of the input catalog, filled as AssistCatalog.fill does on the server side. */
function fill(template, values) {
  return template.replace(/\{([a-zA-Z]+)(?::([a-z]+))?\}/g, (found, name, modifier = '') => {
    const value = values[name];
    assert.notEqual(value, undefined, `a placeholder of the input catalog is not filled: ${found}`);
    switch (modifier) {
      case '': return value;
      case 'upper': return value.toUpperCase();
      case 'spaced': return `%20${value}%20`;
      case 'padded': return `000${value}`;
      case 'long': return `0${value}`;
      case 'nbsp': return `%C2%A0${value}`;
      case 'arabic': return [...value].map((digit) => `%D9%A${digit}`).join('');
      case 'hex': return `0x${Number(value).toString(16)}`;
      case 'split': return `${value}%200`;
      default: throw new Error(`a modifier of the input catalog is unknown: ${found}`);
    }
  });
}

/** The body of a case with the numbers of its placeholders: a string "{name}" is the number of that name. */
const withNumbers = (value, values) => {
  if (typeof value === 'string') return /^\{[a-zA-Z]+\}$/.test(value) && /^-?[0-9]+$/.test(values[value.slice(1, -1)] ?? '') ? Number(values[value.slice(1, -1)]) : value;
  if (Array.isArray(value)) return value.map((entry) => withNumbers(entry, values));
  if (value !== null && typeof value === 'object') return Object.fromEntries(Object.entries(value).map(([key, entry]) => [key, withNumbers(entry, values)]));
  return value;
};

function runInputs(group, backend, support, values) {
  const portal = portalAccount(backend);
  backend.state.ai.limits.personDaily = 100000;
  backend.state.ai.limits.companyDaily = 100000;
  const failures = [];
  let ran = 0;
  for (const expected of inputs.cases.filter((entry) => entry.group === group)) {
    ran += 1;
    const [method, target] = expected.request.split(' ');
    const [path, query = ''] = fill(target, values).split('?');
    const body = 'body' in expected ? withNumbers(expected.body, values) : undefined;
    const answer = backend.call(expected.who === 'portal' ? portal : support, method, path, body, query);
    failures.push(disagreement(`${group} ${expected.case}`, expected, answer));
  }
  assert.ok(ran > 0, `the input catalog has cases of the group ${group}`);
  return failures.filter(Boolean);
}

/**
 * TASK-150 (F6): the raw requests of the catalog through the Playwright adapter of the stand in (backend.exchange): method, path
 * with its raw query, header lines and the bytes of the body, answered with status, code, Allow and the presence of a body.
 */
/** The highest identifier a cursor can carry (TASK-158, H6 of the separate review). */
const HIGHEST_ID = 'ffffffff-ffff-4fff-bfff-ffffffffffff';

/** An instant as text plus some nanoseconds, with all nine digits of the fraction (TASK-158, F6). */
function instantPlusNanos(text, nanos) {
  const total = javaInstant(text) + nanos;
  const seconds = total / 1000000000n;
  const fraction = (total % 1000000000n).toString().padStart(9, '0');
  return `${new Date(Number(seconds) * 1000).toISOString().slice(0, 19)}.${fraction}Z`;
}

function runRaw(group, backend, support, values, member = null) {
  backend.state.ai.limits.personDaily = 100000;
  backend.state.ai.limits.companyDaily = 100000;
  const failures = [];
  let ran = 0;
  for (const expected of inputs.raw.filter((entry) => entry.group === group)) {
    ran += 1;
    const bytes = 'bodyBase64' in expected ? Buffer.from(expected.bodyBase64, 'base64') : 'body' in expected ? Buffer.from(fill(expected.body, values), 'utf8') : null;
    // TASK-158, F6: {newestPlusNns} is the cursor of the newest run plus N nanoseconds, read through the same exchange as the case
    // itself, so a cursor is compared with the row it was taken from, as the server test does. H6 of the separate review:
    // {newestMinusNns} is the instant minus N nanoseconds with the highest identifier, {newestHighPlusNns} plus N with the highest identifier
    // (TASK-159, H3 of the separate review).
    let target = fill(expected.path, values);
    let newest = null;
    const cursor = /\{newest(Plus|HighPlus|Minus)(\d+)ns\}/.exec(target);
    if (cursor !== null) {
      const first = backend.exchange(support, 'GET', '/api/v1/ai/admin/runs?limit=1', {}, null).body.runs[0];
      newest = first.id;
      const nanos = cursor[1] === 'Minus' ? -BigInt(cursor[2]) : BigInt(cursor[2]);
      target = target.replace(cursor[0], `${instantPlusNanos(first.startedAt, nanos)}_${cursor[1] === 'Plus' ? first.id : HIGHEST_ID}`);
    }
    const answer = backend.exchange(expected.who === 'member' ? member : support, expected.method, target, expected.headers ?? {}, bytes);
    const code = answer.status >= 400 && !answer.empty && !answer.raw ? answer.body?.code ?? null : null;
    const allow = (answer.headers?.Allow ?? '').split(',').filter(Boolean).sort();
    const empty = answer.empty === true || answer.status === 204;
    const seen = { status: answer.status, code, allow, empty };
    const wanted = { status: expected.status, code: expected.code, allow: expected.allow, empty: expected.empty };
    // TASK-155, F6: a case may also name the media type of the answer, the size of the page of runs and whether another page follows.
    if ('media' in expected) { seen.media = answer.media ?? null; wanted.media = expected.media; }
    if ('runs' in expected) { seen.runs = Array.isArray(answer.body?.runs) ? answer.body.runs.length : -1; wanted.runs = expected.runs; }
    if ('more' in expected) { seen.more = answer.body?.next != null; wanted.more = expected.more; }
    // TASK-157, F6: the cursor of the next page is the start time and the identifier of the last run of this page.
    if ('nextIsLast' in expected) {
      const last = answer.body?.runs?.[answer.body.runs.length - 1];
      seen.nextIsLast = last !== undefined && answer.body.next === `${last.startedAt}_${last.id}`;
      wanted.nextIsLast = expected.nextIsLast;
    }
    // TASK-158, F6: whether the first run of the page is the newest one (a cursor one nanosecond after the newest row excludes it).
    if ('firstIsNewest' in expected) {
      seen.firstIsNewest = newest !== null && answer.body?.runs?.[0]?.id === newest;
      wanted.firstIsNewest = expected.firstIsNewest;
    }
    if (JSON.stringify(seen) !== JSON.stringify(wanted)) failures.push(`${group} raw ${expected.case}: ${JSON.stringify(seen)} instead of ${JSON.stringify(wanted)}`);
  }
  assert.ok(ran > 0, `the input catalog has raw cases of the group ${group}`);
  return failures;
}

test('the document routes answer every input class of the shared catalog like the server', () => {
  const { backend, item } = requirementSetting();
  // As the setting of the server test: a wiki page whose draft is at revision 2 after one save, a requirement at version 1.
  const added = backend.addWikiPage(backend.anna, 'Ablauf', page(INTRODUCTION));
  saveDraft(backend, added, page(INTRODUCTION));
  assert.equal(added.draftRevision, 2);
  assert.equal(item.version, 1);
  const review = backend.call(backend.anna, 'POST', `/api/v1/requirements/${item.id}/ai/review`, { revision: 1, version: 1, language: 'de' });
  assert.equal(review.status, 202, JSON.stringify(review.body));
  const revision = backend.call(backend.anna, 'POST', `/api/v1${wikiBase(added)}/ai/revision`, { revision: 2, section: 1, goal: 'shorter' });
  assert.equal(revision.status, 202, JSON.stringify(revision.body));
  const values = { requirement: item.id, page: added.id, reviewRun: review.body.runId, revisionRun: revision.body.runId, version: '1', draftRevision: '2' };
  assert.deepEqual(runInputs('documents', backend, backend.anna, values), []);
  assert.deepEqual(runRaw('documents', backend, backend.anna, values), []);
});

test('the ticket routes answer every input class of the shared catalog like the server', () => {
  const { backend, ticket, who } = ticketSetting();
  // The number of the ticket differs from the one of the server setting; no case depends on it (the odd ones are 404 for both).
  const values = { project: backend.project.id, ticket: String(ticket.number) };
  assert.deepEqual(runInputs('ticket', backend, who, values), []);
  assert.deepEqual(runRaw('ticket', backend, who, values), []);
});

test('the status and administration routes of the AI answer every raw case of the shared catalog like the server', () => {
  // TASK-153, F6: the group `ai` of the raw catalog, run through the exchange of the stand in as the administration (ai.manage).
  const backend = createBackend();
  backend.state.groups.push({ id: '00000000-0000-4000-8000-0000001501f2', name: 'KI', members: [backend.anna.id], actions: [{ action: 'ai.manage', projectId: null }], fields: [] });
  backend.state.ai.providers.push({ id: OLLAMA, kind: 'ollama', name: 'Lokal', baseUrl: 'http://ollama:11434', apiKey: null, caCertificate: null,
    dataPath: 'local', enabled: true, version: 1, updatedAt: '2026-12-01T08:00:00Z', updatedBy: backend.anna.id, removed: false });
  backend.state.ai.models.push({ id: LLAMA, providerId: OLLAMA, name: 'Lokal', modelKey: 'llama3.2', contextTokens: 120000, outputTokens: 2000, enabled: true,
    version: 1, updatedAt: '2026-12-01T08:00:00Z', removed: false });
  // As the server test: executions exist, because the cases of the run list name the size of the page.
  // TASK-157, F6: and more than one page of the largest size (200), so the upper bound of `limit` is observed, as at the server.
  const base = Date.parse('2026-12-01T08:00:00Z');
  for (let index = 0; index < 205; index += 1) {
    const started = new Date(base + index * 1000).toISOString().replace('.000Z', 'Z');
    backend.state.ai.runs.unshift({ id: `00000000-0000-4000-8000-${String(index + 1).padStart(12, '0')}`, kind: 'test', useCase: 'ticket_summary', language: 'de', state: 'succeeded', code: null,
      truncated: false, projectId: null, objectKind: null, objectId: null, objectVersion: null, startedAt: started, finishedAt: started,
      inputTokens: 1, outputTokens: 1, accountId: backend.anna.id });
  }
  assert.deepEqual(runRaw('ai', backend, backend.anna, { provider: OLLAMA, model: LLAMA }, backend.ben), []);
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

test('the sources of a ticket are stripped like Java for every case of the shared catalog', () => {
  const failures = catalog.ticketSources.ticket.flatMap((expected) => ticketSources(expected));
  assert.deepEqual(failures, []);
  assert.ok(catalog.ticketSources.ticket.length >= 8, 'every case ran');
});

// TASK-150, F5: the shared catalog contracts/cases/ai-admin-inputs.json of the inputs of the AI administration, with the same
// cases AiApiTest#theInputsOfTheAiAdministrationFollowTheSharedCatalog runs against the server. That the stand in uses no trim at
// all is checked by stripWhitespace.test.ts over its whole source.
test('the inputs of the AI administration follow the shared catalog in the stand in', async () => {
  const inputs = JSON.parse(await readFile(new URL('../../../contracts/cases/ai-admin-inputs.json', import.meta.url), 'utf8'));
  const backend = createBackend();
  backend.state.groups.push({ id: '00000000-0000-4000-8000-0000001501f1', name: 'KI', members: [backend.anna.id], actions: [{ action: 'ai.manage', projectId: null }], fields: [] });
  backend.state.ai.providers.push({ id: OLLAMA, kind: 'ollama', name: 'Lokal', baseUrl: 'http://ollama:11434', apiKey: null, caCertificate: null,
    dataPath: 'local', enabled: true, version: 1, updatedAt: '2026-12-01T08:00:00Z', updatedBy: backend.anna.id, removed: false });
  backend.state.ai.models.push({ id: LLAMA, providerId: OLLAMA, name: 'Lokal', modelKey: 'llama3.2', contextTokens: 120000, outputTokens: 2000, enabled: true,
    version: 1, updatedAt: '2026-12-01T08:00:00Z', removed: false });
  backend.state.ai.assignments.set('ticket_summary', { useCase: 'ticket_summary', modelId: LLAMA, enabled: true, version: 1, updatedAt: '2026-12-01T08:00:00Z' });
  const anna = backend.anna;
  let counter = 0;
  for (const entry of inputs.cases) {
    const name = entry.case;
    // TASK-153, F5: {a} and {b} are the two certificates of the catalog.
    const expand = (text) => text.replaceAll('{a}', inputs.certificates.a).replaceAll('{b}', inputs.certificates.b);
    const value = expand('value' in entry ? entry.value : `${entry.prefix}${entry.fill.repeat(entry.count)}${entry.suffix}`);
    let answer;
    let updated = null;
    switch (entry.field) {
      case 'caCertificate': answer = backend.call(anna, 'POST', '/api/v1/ai/admin/providers',
        { kind: 'ollama', name: `Katalog ${++counter}`, baseUrl: 'http://ollama:11434', apiKey: null, caCertificate: value, dataPath: 'local' }); break;
      case 'caUpdate': {
        const made = backend.call(anna, 'POST', '/api/v1/ai/admin/providers',
          { kind: 'openai', name: `Katalog ${++counter}`, baseUrl: null, apiKey: 'sk-catalog-key', caCertificate: expand('{a}'), dataPath: null });
        assert.equal(made.status, 201, `${name}: ${JSON.stringify(made.body)}`);
        assert.equal(made.body.keySet, true, name);
        updated = made.body.id;
        answer = backend.call(anna, 'PUT', `/api/v1/ai/admin/providers/${updated}`,
          { kind: 'openai', name: made.body.name, baseUrl: null, caCertificate: value, dataPath: null }, '', { 'if-match': `"${made.body.version}"` });
        break;
      }
      case 'sample': answer = backend.call(anna, 'POST', '/api/v1/ai/admin/skills/ticket_summary/de/trial', { sample: value, goal: 'kurz' }); break;
      case 'accessName': answer = backend.call(anna, 'POST', '/api/v1/ai/admin/providers',
        { kind: 'ollama', name: value, baseUrl: 'http://ollama:11434', apiKey: null, dataPath: 'local' }); break;
      case 'apiKey': answer = backend.call(anna, 'POST', '/api/v1/ai/admin/providers',
        { kind: 'openai', name: `Katalog ${++counter}`, baseUrl: null, apiKey: value, dataPath: null }); break;
      case 'modelName': case 'modelKey': answer = backend.call(anna, 'POST', '/api/v1/ai/admin/models', { providerId: OLLAMA,
        name: entry.field === 'modelName' ? value : `Katalog ${++counter}`, modelKey: entry.field === 'modelKey' ? value : 'llama3.2', contextTokens: 32000, outputTokens: 2000 }); break;
      case 'skillName': case 'skillContent': {
        const tag = backend.call(anna, 'GET', '/api/v1/ai/admin/skills/ticket_summary/en').body.draftTag;
        answer = backend.call(anna, 'PUT', '/api/v1/ai/admin/skills/ticket_summary/en/draft',
          { name: entry.field === 'skillName' ? value : 'Katalog', content: entry.field === 'skillContent' ? value : 'Regel' }, '', { 'if-match': `"${tag}"` });
        break;
      }
      default: assert.fail(`unknown field ${entry.field} in ${name}`);
    }
    if (entry.valid) {
      assert.ok(answer.status >= 200 && answer.status < 300, `${name}: ${answer.status} ${JSON.stringify(answer.body)}`);
      if ('storedCa' in entry) assert.equal(answer.body.caCertificate, entry.storedCa === null ? null : expand(entry.storedCa), name);
      if ('keySet' in entry) assert.equal(answer.body.keySet, entry.keySet, name);
      if ('stored' in entry) {
        const stored = entry.field === 'skillName' ? answer.body.draft.name : entry.field === 'skillContent' ? answer.body.draft.content : answer.body.name;
        assert.equal(stored, entry.stored, name);
      }
    } else {
      assert.equal(answer.status, 400, `${name}: ${JSON.stringify(answer.body)}`);
      assert.ok(answer.body.violations.includes(inputs.violations[entry.field]), `${name}: ${JSON.stringify(answer.body)}`);
      if (updated !== null) {
        // A refused change leaves the access as it was: the key and the CA it had.
        const kept = backend.call(anna, 'GET', '/api/v1/ai/admin/providers').body.find((one) => one.id === updated);
        assert.equal(kept.keySet, entry.keySet, name);
        assert.equal(kept.caCertificate, expand(entry.storedCa), name);
      }
    }
  }
});

// ------------------------------------------------------------------------------------------------ number tokens (TASK-157, F6)

/** Binds a JSON body at the review route (an int, a long and a text) as the stand in does for a request that came over the wire. */
function bindReview(text) {
  const transport = { raw: Buffer.from(text, 'utf8'), headers: { 'content-type': 'application/json' }, rawQuery: '' };
  return bindAssistRequest('POST', '/requirements/00000000-0000-4000-8000-000000000001/ai/review', new URLSearchParams(), undefined, transport);
}

test('a number token is bound by its text as Jackson binds it: exact integers, doubles by their value, any size for a truth value', () => {
  // A long of 19 digits is read exactly, not through a double that would round it past the largest long.
  assert.equal(bindReview('{"revision":1,"version":9223372036854775807,"language":"de"}').refused, undefined);
  assert.ok(bindReview('{"revision":1,"version":9223372036854775808,"language":"de"}').refused);
  assert.ok(bindReview('{"revision":1,"version":-9223372036854775809,"language":"de"}').refused);
  assert.equal(bindReview('{"revision":1,"version":-9223372036854775808,"language":"de"}').refused, undefined);
  // TASK-158, F6: the long is also handed over exactly: two longs a double cannot tell apart stay two values, a number a double holds
  // stays a number, and the ends of the range are the exact values.
  const handed = (token) => bindReview(`{"revision":1,"version":${token},"language":"de"}`).body.version;
  assert.equal(handed('9007199254740991'), 9007199254740991);
  assert.equal(handed('9007199254740992'), 9007199254740992n);
  assert.equal(handed('9007199254740993'), 9007199254740993n);
  assert.notEqual(handed('9007199254740992'), handed('9007199254740993'));
  assert.equal(handed('9223372036854775807'), 9223372036854775807n);
  assert.equal(handed('-9223372036854775808'), -9223372036854775808n);
  assert.equal(handed('-9007199254740991'), -9007199254740991);
  assert.equal(handed('1'), 1);
  // An int from a token with a fraction is range checked as the double it is, before the fraction is cut.
  assert.equal(bindReview('{"revision":2147483647.0,"version":1,"language":"de"}').body.revision, 2147483647);
  assert.ok(bindReview('{"revision":2147483647.9,"version":1,"language":"de"}').refused);
  assert.ok(bindReview('{"revision":-2147483648.9,"version":1,"language":"de"}').refused);
  assert.equal(bindReview('{"revision":1.9,"version":1,"language":"de"}').body.revision, 1);
  assert.ok(bindReview('{"revision":1e999,"version":1,"language":"de"}').refused);
  // A number given for a text is the text of its token, also where JavaScript writes it differently.
  assert.equal(bindReview('{"revision":1,"version":1,"language":1.50}').body.language, '1.50');
  assert.equal(bindReview('{"revision":1,"version":1,"language":' + '9'.repeat(310) + '}').body.language, '9'.repeat(310));
});

test('a version beyond what a double holds is compared exactly at the review start, as the server compares a long', () => {
  const { backend, item } = requirementSetting();
  const start = (version) => backend.exchange(backend.anna, 'POST', `/api/v1/requirements/${item.id}/ai/review`, { 'Content-Type': 'application/json' },
    Buffer.from(`{"revision":1,"version":${version},"language":"de"}`, 'utf8'));
  // A stored version at the limit of a double: the neighbour a double cannot tell apart is another version (412), the same one is the same.
  item.version = 9007199254740992;
  assert.equal(start('9007199254740993').status, 412);
  assert.equal(start('9007199254740991').status, 412);
  assert.equal(start('9007199254740992').status, 202);
  // A long beyond the range of a double is a whole number like any other: a negative one is refused, a positive one conflicts.
  assert.equal(start('-9223372036854775808').status, 400);
  assert.equal(start('9223372036854775807').status, 412);
});

test('the instant of a position is read as Instant.parse of Java reads it, also at the year zero and the ends of the range', () => {
  for (const refused of ['-0000-01-01T00:00:00Z', '-00000-01-01T00:00:00Z', '-0000000000-01-01T00:00:00Z', '2000-01-01T00:00Z', '+2000-01-01T00:00:00Z']) {
    assert.equal(javaInstant(refused), null, refused);
  }
  for (const accepted of ['0000-01-01T00:00:00Z', '-0001-01-01T00:00:00Z', '-4712-01-01T00:00:00Z', '-4713-01-01T00:00:00Z', '+294276-12-31T23:59:59Z',
    '+294276-12-31T23:59:59.999999Z', '+294277-01-01T00:00:00Z']) {
    assert.notEqual(javaInstant(accepted), null, accepted);
  }
});
