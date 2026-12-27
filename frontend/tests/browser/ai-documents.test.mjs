import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { ANNA, BEN, createBackend } from './backend.mjs';
import { launch, open, openAccount, startServer } from './support.mjs';

// TASK-127: the AI review of a requirement and the AI revision of a wiki draft against the in-memory backend that follows the
// contract. A finding or a revised text goes only into the editor and is saved by the normal save; the AI never approves,
// changes a status or publishes, and every text of the model stays text.

let server;
let browser;
before(async () => {
  server = await startServer();
  browser = await launch();
});
after(async () => {
  await browser?.close();
  await server?.close();
});

const base = () => server.url.replace('127.0.0.1', 'localhost');
const OLLAMA = '00000000-0000-4000-8000-0000000127a1';
const LLAMA = '00000000-0000-4000-8000-0000000127b1';
const ALL = ['criteria', 'description', 'owner', 'priority', 'title'];

function withModel(backend) {
  backend.state.ai.providers.push({ id: OLLAMA, kind: 'ollama', name: 'Ollama im Haus', baseUrl: 'http://ollama:11434', apiKey: null, caCertificate: null,
    dataPath: 'local', enabled: true, version: 1, updatedAt: '2026-11-27T08:00:00Z', updatedBy: backend.anna.id, removed: false });
  backend.state.ai.models.push({ id: LLAMA, providerId: OLLAMA, name: 'Llama', modelKey: 'llama3.2', contextTokens: 32000, outputTokens: 2000, enabled: true,
    version: 1, updatedAt: '2026-11-27T08:00:00Z', removed: false });
  for (const useCase of ['requirement_review', 'wiki_revision']) {
    backend.state.ai.assignments.set(useCase, { useCase, modelId: LLAMA, enabled: true, version: 1, updatedAt: '2026-11-27T08:00:00Z' });
  }
}

function grant(backend, accounts, actions, { read = ALL, write = ALL } = {}) {
  backend.state.groups.push({ id: `00000000-0000-4000-8000-0000001270${String(backend.state.groups.length).padStart(2, '0')}`, name: `KI ${actions.join(' ')}`,
    members: accounts.map((account) => account.id), actions: actions.map((action) => ({ action, projectId: null })),
    fields: [...read.map((field) => ({ resourceType: 'requirement', field, projectId: null, operation: 'read', effect: 'allow' })),
      ...write.map((field) => ({ resourceType: 'requirement', field, projectId: null, operation: 'write', effect: 'allow' }))] });
}

async function withApp({ prepare, as = BEN, hash }, body) {
  const backend = createBackend();
  const prepared = prepare(backend);
  const session = await open(browser, `${base()}${hash(backend, prepared)}`, { setup: (context, page) => backend.install(context, page, { as }) });
  try {
    await session.page.waitForSelector('.shell main h1');
    await body(session.page, backend, prepared);
    assert.deepEqual(session.problems.filter((text) => !/Failed to load resource/.test(text)), [], 'no console warnings, errors or page errors');
  } finally {
    await session.context.close();
  }
}

const finding = (kind, location, suggestion) => ({ kind, location, reason: 'Nicht prüfbar.', suggestion, sources: ['S1'] });
const lastWrite = (backend, pattern) => backend.state.requests.findLast((item) => item.method !== 'GET' && pattern.test(item.path));
const bodyOf = (request) => JSON.parse(request.body.toString('utf8'));
const paragraph = (...content) => ({ type: 'paragraph', content });
const text = (value, marks) => (marks ? { type: 'text', text: value, marks } : { type: 'text', text: value });
const heading = (value) => ({ type: 'heading', attrs: { level: 2 }, content: [text(value)] });

// Holds every read of an execution until the test releases it, so the test decides the order of overlapping checks (TASK-143).
async function holdRunReads(page, backend) {
  const held = [];
  await page.route('**/api/v1/ai/runs/*', async (route) => {
    const request = route.request();
    if (request.method() !== 'GET') return route.fallback();
    const answer = backend.call(backend.ben, 'GET', new URL(request.url()).pathname);
    let release;
    const done = new Promise((resolve) => { release = resolve; }).then(() => route.fulfill({ status: answer.status,
      contentType: answer.status < 400 ? 'application/json' : 'application/problem+json', body: JSON.stringify(answer.body) }));
    done.release = release;
    held.push(done);
    await done;
  });
  return held;
}

const pause = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

// TASK-148, F1: takes every start that matches as the server does at the click, but hands its answer to the page only when the
// test releases it, so the test can change inputs while the start has not answered yet.
async function holdStarts(page, backend, pattern, account = backend.ben) {
  const held = [];
  await page.route((url) => pattern.test(url.pathname), async (route) => {
    const request = route.request();
    if (request.method() !== 'POST') return route.fallback();
    const url = new URL(request.url());
    backend.state.requests.push({ method: 'POST', path: url.pathname, query: url.search, ifMatch: null, csrf: null, type: 'application/json',
      body: request.postDataBuffer(), user: account.username });
    const answer = await backend.call(account, 'POST', url.pathname, request.postDataJSON(), url.search.slice(1));
    let release;
    const done = new Promise((resolve) => { release = resolve; }).then(() => route.fulfill({ status: answer.status,
      contentType: answer.status < 400 ? 'application/json' : 'application/problem+json', body: JSON.stringify(answer.body) }));
    done.release = release;
    held.push(done);
    await done;
  });
  return held;
}
const runReads = (backend) => backend.state.requests.filter((request) => request.method === 'GET' && /\/ai\/runs\/[^/]+$/.test(request.path)).length;

async function until(condition, what) {
  for (let attempt = 0; attempt < 200; attempt += 1) {
    if (condition()) return;
    await new Promise((resolve) => setTimeout(resolve, 25));
  }
  assert.fail(`timed out waiting for ${what}`);
}

describe('AI review of a requirement', () => {
  function prepareRequirement(backend, { status = 'draft', actions = ['requirement.read', 'requirement.edit', 'ai.use'] } = {}) {
    withModel(backend);
    grant(backend, [backend.ben], actions);
    grant(backend, [backend.anna], ['requirement.read', 'requirement.approve']);
    const item = backend.addRequirement(backend.ben, 'Kunden erhalten zeitnah eine Antwort', { status, approvedBy: backend.anna,
      criteria: ['Die erste Antwort kommt bald.', 'Der Status ist sichtbar.'], description: { type: 'doc', content: [paragraph(text('Der Support antwortet.'))] } });
    backend.state.ai.reviewAnswer = { findings: [finding('unclear', 'zeitnah', 'innerhalb von 5 Minuten'),
      finding('missing_criterion', 'Abnahmekriterien', 'Die Antwort nennt die Ticketnummer.'),
      finding('other', 'Der', '<img src=x onerror="window.__xss=1">'),
      { ...finding('not_measurable', 'Kriterium K2', null), sources: ['S4'] }] };
    return { item };
  }
  const detail = (backend, { item }) => `#/requirements/${backend.project.id}/${item.id}`;

  test('rule 1: the findings of the shown revision go into the editor and are saved by the normal save only', async () => {
    await withApp({ prepare: (backend) => prepareRequirement(backend, { status: 'approved' }), hash: detail }, async (page, backend, { item }) => {
      const panel = page.getByTestId('requirement-ai');
      await panel.getByText('Prüft die gezeigte Revision 1').waitFor();
      await panel.getByTestId('requirement-ai-start').click();
      const findings = panel.getByTestId('requirement-ai-finding');
      await findings.first().waitFor();
      assert.equal(await findings.count(), 4);
      const context = backend.state.ai.contexts.at(-1);
      assert.deepEqual(context.sources.map((source) => `${source.id}:${source.part}`), ['S1:title', 'S2:description', 'S3:criterion', 'S4:criterion']);
      assert.ok(bodyOf(lastWrite(backend, /\/ai\/review$/)).revision === 1, 'exactly the shown revision');
      // A15: the proposal of the model is text, nothing of it runs.
      await findings.nth(2).getByText('Vorschlag: <img src=x onerror="window.__xss=1">').waitFor();
      assert.equal(await page.evaluate(() => window.__xss), undefined);
      assert.equal(await findings.nth(2).getByTestId('requirement-ai-take').count(), 0, 'an ambiguous passage is offered for copying only');
      await findings.nth(2).getByTestId('requirement-ai-copy-only').waitFor();
      await findings.nth(3).getByText('Quellen: S4: Kriterium K2').waitFor();
      assert.equal(item.status, 'approved', 'the review changes no status');

      await findings.first().getByTestId('requirement-ai-take').click();
      const edit = page.getByTestId('requirement-edit');
      await edit.getByText('Der Vorschlag der KI steht im Editor').waitFor();
      assert.equal(await edit.getByLabel('Titel').inputValue(), 'Kunden erhalten innerhalb von 5 Minuten eine Antwort');
      await edit.getByTestId('requirement-new-revision-hint').waitFor();
      assert.equal(await edit.getByTestId('requirement-save-state').getAttribute('data-dirty'), 'true');
      assert.equal(lastWrite(backend, /\/requirements\/[^/]+$/), undefined, 'nothing is saved before the person saves');
      const version = item.version;
      await edit.getByTestId('requirement-save').click();
      // TASK-147, H2: the message of the finished save, which the hint of the next revision above does not contain.
      await page.getByText('Gespeichert. Revision 2 ist eröffnet, die Anforderung ist wieder im Entwurf.').waitFor();
      const saved = lastWrite(backend, /\/requirements\/[^/]+$/);
      assert.equal(saved.method, 'PATCH');
      assert.equal(saved.ifMatch, `"${version}"`, 'the save names the version the editor showed');
      assert.equal(bodyOf(saved).title, 'Kunden erhalten innerhalb von 5 Minuten eine Antwort');
      assert.equal(item.revision, 2, 'A04: the save of an approved requirement opens the next revision');
      assert.equal(item.status, 'draft', 'the requirement is a draft again');
      assert.equal(item.approvedRevision, 1, 'the last approved revision stays');
      const revisions = backend.state.requirements.revisions.filter((entry) => entry.requirementId === item.id);
      assert.equal(revisions.find((entry) => entry.revision === 1).approvedBy, backend.anna.id);
      assert.equal(revisions.find((entry) => entry.revision === 1).title, 'Kunden erhalten zeitnah eine Antwort', 'the approved revision is unchanged');
      assert.equal(revisions.find((entry) => entry.revision === 2).title, 'Kunden erhalten innerhalb von 5 Minuten eine Antwort');
    });
  });

  test('a missing criterion becomes a new criterion, and a changed requirement makes the review invalid before the take over', async () => {
    await withApp({ prepare: (backend) => prepareRequirement(backend), hash: detail }, async (page, backend, { item }) => {
      const panel = page.getByTestId('requirement-ai');
      await panel.getByTestId('requirement-ai-start').click();
      const findings = panel.getByTestId('requirement-ai-finding');
      await findings.first().waitFor();
      await findings.nth(1).getByTestId('requirement-ai-take').click();
      const edit = page.getByTestId('requirement-edit');
      await edit.getByText('Der Vorschlag der KI steht im Editor').waitFor();
      const criteria = edit.getByTestId('requirement-criterion');
      assert.equal(await criteria.count(), 3);
      assert.equal(await criteria.nth(2).getAttribute('data-criterion'), 'new');
      assert.equal(await criteria.nth(2).locator('textarea').inputValue(), 'Die Antwort nennt die Ticketnummer.');
      page.once('dialog', (dialog) => void dialog.accept());
      await page.getByRole('button', { name: 'Bearbeitung schließen' }).click();

      // Someone else saved meanwhile: the server no longer confirms the suggestion, nothing goes into the editor (A09).
      await panel.getByTestId('requirement-ai-start').click();
      await findings.first().waitFor();
      backend.state.requirements.revisions.find((entry) => entry.requirementId === item.id).title = 'Kunden erhalten zeitnah eine Rückmeldung';
      await findings.first().getByTestId('requirement-ai-take').click();
      await panel.getByText('Der Vorschlag gilt nicht mehr: Die Quelle hat sich geändert.').waitFor();
      assert.equal(await page.getByTestId('requirement-edit').count(), 0);
    });
  });

  // TASK-155, F1: like holdTakeovers, but the server has answered at the click (for the version of the click); only the delivery of
  // that answer waits, so it arrives as an answer that was right when it was given.
  async function holdTakeoverDeliveries(page, backend) {
    const held = [];
    await page.route('**/api/v1/requirements/*/ai/review/*', async (route) => {
      const request = route.request();
      if (request.method() !== 'GET') return route.fallback();
      const url = new URL(request.url());
      const answer = backend.call(backend.ben, 'GET', url.pathname, {}, url.search.slice(1));
      let release;
      const done = new Promise((resolve) => { release = resolve; }).then(() => route.fulfill({ status: answer.status,
        contentType: answer.status < 400 ? 'application/json' : 'application/problem+json', body: JSON.stringify(answer.body) }));
      done.release = release;
      done.status = answer.status;
      held.push(done);
      await done;
    });
    return held;
  }

  // Holds every read of a take over (TASK-147, F3) until the test releases it.
  async function holdTakeovers(page, backend) {
    const held = [];
    await page.route('**/api/v1/requirements/*/ai/review/*', async (route) => {
      const request = route.request();
      if (request.method() !== 'GET') return route.fallback();
      let release;
      const done = new Promise((resolve) => { release = resolve; }).then(() => {
        const url = new URL(request.url());
        const answer = backend.call(backend.ben, 'GET', url.pathname, {}, url.search.slice(1));
        return route.fulfill({ status: answer.status, contentType: answer.status < 400 ? 'application/json' : 'application/problem+json',
          body: JSON.stringify(answer.body) });
      });
      done.release = release;
      held.push(done);
      await done;
    });
    return held;
  }

  // Overlapping checks of two take overs (TASK-143, F2): only the newer one goes into the editor, whatever order the answers
  // arrive in; the older one changes nothing.
  for (const order of [['old', 'new'], ['new', 'old']]) {
    test(`of two take overs only the newer one reaches the editor, answers in the order ${order.join(' then ')}`, async () => {
      await withApp({ prepare: (backend) => prepareRequirement(backend), hash: detail }, async (page, backend) => {
        const panel = page.getByTestId('requirement-ai');
        await panel.getByTestId('requirement-ai-start').click();
        const findings = panel.getByTestId('requirement-ai-finding');
        await findings.first().waitFor();
        const held = await holdTakeovers(page, backend);
        await findings.nth(0).getByTestId('requirement-ai-take').click();
        await until(() => held.length === 1, 'the check of the title proposal');
        await findings.nth(1).getByTestId('requirement-ai-take').click();
        await until(() => held.length === 2, 'the check of the new criterion');
        // TASK-149: each answer is processed completely before the next one is released. Released together, an unguarded older answer
        // and the newer one can land in one render, and the test would pass or fail by timing.
        for (const which of order) {
          const index = which === 'old' ? 0 : 1;
          held[index].release();
          await held[index];
          await pause(500);
        }
        const edit = page.getByTestId('requirement-edit');
        await edit.getByText('Der Vorschlag der KI steht im Editor').waitFor();
        await new Promise((resolve) => setTimeout(resolve, 300));
        assert.equal(await edit.getByLabel('Titel').inputValue(), 'Kunden erhalten zeitnah eine Antwort', 'the older title proposal stays out');
        const criteria = edit.getByTestId('requirement-criterion');
        assert.equal(await criteria.count(), 3, 'the newer proposal, the new criterion, is in the editor');
        assert.equal(await criteria.nth(2).locator('textarea').inputValue(), 'Die Antwort nennt die Ticketnummer.');
      });
    });
  }

  // TASK-148, F1: the review is bound from the click on to requirement, revision, version and the language of the interface.
  test('the start is locked from the click on, and a switch of the language while it waits drops it with its late answer (F1)', async () => {
    await withApp({ prepare: (backend) => prepareRequirement(backend), hash: detail }, async (page, backend) => {
      const panel = page.getByTestId('requirement-ai');
      const starts = await holdStarts(page, backend, /\/ai\/review$/);
      await panel.getByTestId('requirement-ai-start').click();
      await until(() => starts.length === 1, 'the start');
      await panel.getByText('Die KI arbeitet …').waitFor();
      assert.equal(await panel.getByTestId('requirement-ai-start').isDisabled(), true, 'the start is locked until the execution ended');
      await openAccount(page);
      await page.getByLabel('Sprache').selectOption('en');
      await page.locator('[data-testid="requirement-ai"] [data-testid="requirement-ai-start"]:enabled').waitFor();
      assert.equal(await panel.getByText('The AI is working …').count(), 0, 'the dropped execution is no longer shown as running');
      starts[0].release();
      await starts[0];
      await pause(1000);
      assert.equal(await panel.getByTestId('requirement-ai-finding').count(), 0, 'the late answer of the dropped start shows nothing');
      assert.equal(runReads(backend), 0, 'the dropped execution is not read');

      // Counter case: a new start in the new language is shown.
      await panel.getByTestId('requirement-ai-start').click();
      await until(() => starts.length === 2, 'the second start');
      starts[1].release();
      await panel.getByTestId('requirement-ai-finding').first().waitFor();
      assert.equal(bodyOf(lastWrite(backend, /\/ai\/review$/)).language, 'en');
    });
  });

  test('a switch of the language while the take over is checked inserts nothing (F1)', async () => {
    await withApp({ prepare: (backend) => prepareRequirement(backend), hash: detail }, async (page, backend) => {
      const panel = page.getByTestId('requirement-ai');
      await panel.getByTestId('requirement-ai-start').click();
      const findings = panel.getByTestId('requirement-ai-finding');
      await findings.first().waitFor();
      const held = await holdTakeovers(page, backend);
      await findings.first().getByTestId('requirement-ai-take').click();
      await until(() => held.length === 1, 'the check of the take over');
      await openAccount(page);
      await page.getByLabel('Sprache').selectOption('en');
      held[0].release();
      await held[0];
      await panel.getByText('This proposal can no longer be taken over after the new check.').waitFor();
      assert.equal(await page.getByTestId('requirement-edit').count(), 0, 'the editor stays closed');
    });
  });

  test('one write into the clipboard at a time: the other proposals wait until it ended (TASK-145, F1)', async () => {
    await withApp({ prepare: (backend) => prepareRequirement(backend), hash: detail }, async (page) => {
      await page.evaluate(() => {
        window.__writes = [];
        window.__maxOpen = 0;
        Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText: (text) => new Promise((resolve) => {
          window.__writes.push({ text, resolve, done: false });
          window.__maxOpen = Math.max(window.__maxOpen, window.__writes.filter((write) => !write.done).length);
        }) } });
      });
      const end = (index) => page.evaluate((at) => {
        window.__writes[at].done = true;
        window.__writes[at].resolve();
      }, index);
      const panel = page.getByTestId('requirement-ai');
      await panel.getByTestId('requirement-ai-start').click();
      await panel.getByTestId('requirement-ai-finding').first().waitFor();
      const copies = panel.getByRole('button', { name: 'Vorschlag kopieren' });
      assert.equal(await copies.count(), 3);
      await copies.first().click();
      await page.waitForFunction(() => window.__writes.length === 1);
      for (let index = 0; index < 3; index += 1) assert.equal(await copies.nth(index).isDisabled(), true, 'every copy waits for the open write');
      await copies.nth(1).evaluate((button) => button.click());
      await new Promise((resolve) => setTimeout(resolve, 200));
      assert.equal(await page.evaluate(() => window.__writes.length), 1, 'a disabled copy writes nothing');

      await end(0);
      await panel.getByText('Der Vorschlag ist in der Zwischenablage.').waitFor();
      await copies.nth(1).click();
      await page.waitForFunction(() => window.__writes.length === 2);
      await end(1);
      assert.deepEqual(await page.evaluate(() => window.__writes.map((write) => write.text)), ['innerhalb von 5 Minuten', 'Die Antwort nennt die Ticketnummer.']);
      assert.equal(await page.evaluate(() => window.__maxOpen), 1, 'never two writes open at once');
    });
  });

  // TASK-147, F2: the start names the version of the shown requirement, and a review belongs to exactly that version.
  test('a start for a requirement someone else saved meanwhile is refused with 412 and the requirement is read again (F2)', async () => {
    await withApp({ prepare: (backend) => prepareRequirement(backend), hash: detail }, async (page, backend, { item }) => {
      const panel = page.getByTestId('requirement-ai');
      await panel.getByTestId('requirement-ai-start').waitFor();
      // Anna saved a new title in the same draft revision: version 2, still revision 1.
      backend.state.requirements.revisions.find((entry) => entry.requirementId === item.id).title = 'Kunden erhalten zeitnah eine Rückmeldung';
      item.version += 1;
      await panel.getByTestId('requirement-ai-start').click();
      await page.getByText('Die Anforderung wurde inzwischen geändert. Sie wird neu geladen; bitte erneut prüfen lassen.').waitFor();
      await page.getByTestId('requirement-title').getByText('Kunden erhalten zeitnah eine Rückmeldung').waitFor();
      assert.deepEqual([bodyOf(lastWrite(backend, /\/ai\/review$/)).revision, bodyOf(lastWrite(backend, /\/ai\/review$/)).version], [1, 1]);
      assert.equal(backend.state.ai.runs.length, 0, 'no review of a content the person does not see');

      await page.getByTestId('requirement-ai').getByTestId('requirement-ai-start').click();
      await page.getByTestId('requirement-ai').getByTestId('requirement-ai-finding').first().waitFor();
      assert.deepEqual([bodyOf(lastWrite(backend, /\/ai\/review$/)).revision, bodyOf(lastWrite(backend, /\/ai\/review$/)).version], [1, 2]);
      const context = backend.state.ai.contexts.at(-1);
      assert.equal(context.sources[0].text, 'Kunden erhalten zeitnah eine Rückmeldung', 'the review reads the content now shown');
    });
  });

  test('a save of someone else after the review, also outside its sources, keeps the proposal out of the editor (F2)', async () => {
    await withApp({ prepare: (backend) => prepareRequirement(backend), hash: detail }, async (page, backend, { item }) => {
      const panel = page.getByTestId('requirement-ai');
      await panel.getByTestId('requirement-ai-start').click();
      const findings = panel.getByTestId('requirement-ai-finding');
      await findings.first().waitFor();
      // Anna changed only the priority: no source of the review changed, but the requirement has a new version.
      backend.state.requirements.revisions.find((entry) => entry.requirementId === item.id).priority = 'high';
      item.version += 1;
      await findings.first().getByTestId('requirement-ai-take').click();
      // TASK-148, F3: a newer version is named as such (412) and the requirement is read again, before any other check.
      await page.getByText('Die Anforderung wurde inzwischen geändert. Sie wird neu geladen; bitte erneut prüfen lassen.').waitFor();
      assert.equal(await page.getByTestId('requirement-edit').count(), 0);
      await until(() => backend.state.requests.filter((request) => request.method === 'GET' && request.path === `/api/v1/requirements/${item.id}`).length >= 2,
        'the requirement is read again');
    });
  });

  // TASK-155, F1: the requirement is read again in place exactly between the click that asked for the confirmation and the opening
  // of the editor. The person clicked take over; the server confirmed the proposal for the version of the click, but its answer is
  // still on its way. Meanwhile someone else saved the requirement and the person pressed "submit for review", which the server
  // refuses with 412 against the stale version, so the page reads the requirement again at its new version. The answer of the
  // click then arrives, right for the old version and wrong for the new one. Whatever layer stops it (the view that was replaced,
  // the inputs of the click, the comparison where the editor opens), no text of the old proposal reaches the editor or the page and
  // nothing is saved.
  test('a reload in place between the confirmation and the editor takes nothing over (F1)', async () => {
    await withApp({ prepare: (backend) => prepareRequirement(backend), hash: detail }, async (page, backend, { item }) => {
      const panel = page.getByTestId('requirement-ai');
      await panel.getByTestId('requirement-ai-start').click();
      const findings = panel.getByTestId('requirement-ai-finding');
      await findings.first().waitFor();
      const held = await holdTakeoverDeliveries(page, backend);
      await findings.nth(0).getByTestId('requirement-ai-take').click();
      await until(() => held.length === 1, 'the check of the title proposal');
      assert.equal(held[0].status, 200, 'the server confirmed the proposal for the version of the click');
      // Someone else saved the requirement: a new title, a new version.
      backend.state.requirements.revisions.find((entry) => entry.requirementId === item.id).title = 'Kunden erhalten zeitnah eine Rückmeldung';
      item.version += 1;
      const reads = () => backend.state.requests.filter((request) => request.method === 'GET' && request.path === `/api/v1/requirements/${item.id}`).length;
      const before = reads();
      await page.getByTestId('requirement-submit').click();
      await until(() => reads() > before, 'the requirement is read again');
      await page.getByTestId('requirement-title').getByText('Kunden erhalten zeitnah eine Rückmeldung').waitFor();
      held[0].release();
      await held[0];
      await pause(500);
      const proposed = 'innerhalb von 5 Minuten';
      const edit = page.getByTestId('requirement-edit');
      if (await edit.count() > 0) {
        // An editor that is open shows the requirement as it is now and nothing of the proposal.
        assert.equal(await edit.getByLabel('Titel').inputValue(), 'Kunden erhalten zeitnah eine Rückmeldung');
        assert.ok(!(await edit.textContent()).includes(proposed));
      }
      assert.equal(await page.getByText(proposed).count(), 0, 'no text of the proposal anywhere');
      assert.equal(backend.writes().filter((request) => request.method === 'PATCH' || request.method === 'PUT').length, 0, 'the requirement was not saved');
    });
  });

  test('an older revision shown in the history can be reviewed; its findings are only copied (F2)', async () => {
    await withApp({ prepare: (backend) => {
      const prepared = prepareRequirement(backend, { status: 'approved' });
      // Revision 2 is open as draft with another title; revision 1 is the approved one.
      const first = backend.state.requirements.revisions.find((entry) => entry.requirementId === prepared.item.id);
      backend.state.requirements.revisions.push({ ...structuredClone(first), revision: 2, title: 'Kunden erhalten schnell eine Antwort', approvedAt: null, approvedBy: null });
      Object.assign(prepared.item, { revision: 2, status: 'draft', version: prepared.item.version + 1 });
      return prepared;
    }, hash: detail }, async (page, backend) => {
      await page.getByTestId('requirement-history-open').click();
      await page.locator('[data-testid="requirement-revision"][data-revision="1"]').getByTestId('requirement-revision-show').click();
      const view = page.getByTestId('requirement-revision-view');
      const panel = view.getByTestId('requirement-ai');
      await panel.getByText('Prüft die gezeigte Revision 1').waitFor();
      await panel.getByTestId('requirement-ai-older').getByText('Die aktuelle Revision ist 2.', { exact: false }).waitFor();
      await panel.getByTestId('requirement-ai-start').click();
      await panel.getByTestId('requirement-ai-finding').first().waitFor();
      assert.deepEqual([bodyOf(lastWrite(backend, /\/ai\/review$/)).revision, bodyOf(lastWrite(backend, /\/ai\/review$/)).version], [1, null]);
      assert.equal(backend.state.ai.contexts.at(-1).sources[0].text, 'Kunden erhalten zeitnah eine Antwort', 'the content of revision 1');
      assert.equal(await panel.getByTestId('requirement-ai-take').count(), 0, 'no take over from an older revision');
      assert.equal(await panel.getByRole('button', { name: 'Vorschlag kopieren' }).count(), 3);
    });
  });

  // TASK-147, F3: the server checks the right to change before the editor opens; each right is withdrawn on its own.
  for (const lost of ['requirement.edit', 'the write rule of the title']) {
    test(`after ${lost} was withdrawn behind the preview the editor does not open (F3)`, async () => {
      await withApp({ prepare: (backend) => prepareRequirement(backend), hash: detail }, async (page, backend) => {
        const panel = page.getByTestId('requirement-ai');
        await panel.getByTestId('requirement-ai-start').click();
        const findings = panel.getByTestId('requirement-ai-finding');
        await findings.first().waitFor();
        const group = backend.state.groups.find((entry) => entry.members.includes(backend.ben.id) && entry.actions.some((rule) => rule.action === 'requirement.edit'));
        if (lost === 'requirement.edit') group.actions = group.actions.filter((rule) => rule.action !== 'requirement.edit');
        else group.fields = group.fields.filter((rule) => !(rule.field === 'title' && rule.operation === 'write'));
        await findings.first().getByTestId('requirement-ai-take').click();
        await panel.getByText('Sie dürfen dieses Feld der Anforderung nicht ändern. Der Vorschlag lässt sich nur kopieren.').waitFor();
        assert.equal(await page.getByTestId('requirement-edit').count(), 0, 'the editor stays closed');
        const takeover = backend.state.requests.findLast((request) => /\/ai\/review\/[^/]+$/.test(request.path));
        assert.ok(takeover, 'the take over asked the server');
      });
    });
  }

  test('without ai.use or the right to edit no review or no take over is offered', async () => {
    await withApp({ prepare: (backend) => prepareRequirement(backend, { actions: ['requirement.read'] }), hash: detail }, async (page) => {
      await page.getByTestId('requirement-content').waitFor();
      assert.equal(await page.getByTestId('requirement-ai').count(), 0);
    });
    await withApp({ prepare: (backend) => prepareRequirement(backend, { actions: ['requirement.read', 'ai.use'] }), hash: detail }, async (page) => {
      const panel = page.getByTestId('requirement-ai');
      await panel.getByTestId('requirement-ai-start').click();
      await panel.getByTestId('requirement-ai-finding').first().waitFor();
      assert.equal(await panel.getByTestId('requirement-ai-take').count(), 0, 'a reader may copy only');
    });
  });
});

// TASK-147, H1: the case of AssistDocumentsApiTest.theSourcesNameCustomFieldsAndMissingCriteriaAsShown with the same expected
// texts: no criteria give the hint text, custom fields go with their shown name and shown value.
test('H1: the stand in names sources like the server', () => {
  const backend = createBackend();
  withModel(backend);
  const fields = ['area', 'urgent', 'note'].map((key) => `custom.${key}`);
  grant(backend, [backend.ben], ['requirement.read', 'requirement.edit', 'ai.use'], { read: [...ALL, ...fields], write: [...ALL, ...fields] });
  const configuration = backend.state.configurations.get(backend.project.id);
  configuration.configuration.requirementFields = [
    { key: 'area', name: 'Bereich', type: 'select', required: false, options: [{ key: 'portal', name: 'Portal' }] },
    { key: 'urgent', name: 'Dringend', type: 'boolean', required: false },
    { key: 'note', name: 'Notiz', type: 'text', required: false }];
  const item = backend.addRequirement(backend.ben, 'Kunden erhalten zeitnah eine Antwort', { custom: { area: 'portal', urgent: true, note: 'Zeile eins\nZeile zwei' } });
  const started = backend.call(backend.ben, 'POST', `/api/v1/requirements/${item.id}/ai/review`, { revision: 1, version: item.version, language: 'de' });
  assert.equal(started.status, 202, JSON.stringify(started.body));
  const sources = Object.fromEntries(backend.state.ai.contexts.at(-1).sources.map((source) => [source.id, [source.label, source.text]]));
  assert.deepEqual(sources.S2, ['Abnahmekriterien', 'Es sind keine Abnahmekriterien erfasst.']);
  assert.deepEqual(sources.S3, ['Eigene Felder', 'Bereich: Portal\nDringend: ja\nNotiz: Zeile eins Zeile zwei']);
});

// TASK-147, F3 and H1: the case of AssistDocumentsApiTest.aTakeOverChecksTheCurrentStateAndTheRightsOnTheServer with the same
// order: the form of the request, the requirement, the execution, then the rights to change exactly the field.
test('F3 and H1: the take over route of the stand in checks in the order of the server', () => {
  const backend = createBackend();
  withModel(backend);
  backend.nora.passwordChangeRequired = false;
  grant(backend, [backend.ben], ['requirement.read', 'requirement.edit', 'ai.use'], { read: ALL, write: ['title', 'criteria'] });
  backend.state.ai.reviewAnswer = { findings: [finding('unclear', 'zeitnah', 'innerhalb von 5 Minuten')] };
  const item = backend.addRequirement(backend.ben, 'Kunden erhalten zeitnah eine Antwort');
  const other = backend.addRequirement(backend.ben, 'Ein anderer Titel');
  const start = (account, body) => backend.call(account, 'POST', `/api/v1/requirements/${item.id}/ai/review`, body);
  const said = (answer) => (answer.status === 200 || answer.status === 202 ? String(answer.status)
    : `${answer.status} ${answer.body.code === 'request.invalid' ? answer.body.violations[0] : answer.body.code}`);
  const started = start(backend.ben, { revision: 1, version: item.version, language: 'de' });
  assert.equal(started.status, 202, JSON.stringify(started.body));
  const run = started.body.runId;
  const outcome = (account, field, at = item) => said(backend.call(account, 'GET', `/api/v1/requirements/${at.id}/ai/review/${run}`, {}, `field=${field}`));

  assert.equal(outcome(backend.ben, 'title'), '200');
  assert.equal(outcome(backend.ben, 'criteria'), '200');
  assert.equal(outcome(backend.ben, 'description'), '403 auth.forbidden', 'the field the person may not write');
  assert.equal(outcome(backend.ben, 'owner'), '400 field.invalid');
  assert.equal(outcome(backend.ben, 'title', other), '404 ai.run_not_found', 'another requirement');
  assert.equal(outcome(backend.nora, 'title'), '404 requirement.not_found', 'the requirement before the execution');
  assert.equal(outcome(backend.nora, 'owner'), '400 field.invalid', 'the field first');
  assert.equal(said(start(backend.nora, { revision: 0 })), '400 revision.invalid', 'the form of the start first');
  assert.equal(said(start(backend.nora, { revision: 1, version: item.version })), '404 requirement.not_found');
  assert.equal(said(start(backend.ben, { revision: 1 })), '428 requirement.precondition_required');
  assert.equal(said(start(backend.ben, { revision: 1, version: item.version + 7 })), '412 requirement.version_conflict');

  for (const group of backend.state.groups.filter((entry) => entry.members.includes(backend.ben.id))) {
    group.actions = group.actions.filter((rule) => rule.action !== 'requirement.read');
  }
  assert.equal(outcome(backend.ben, 'title'), '404 requirement.not_found', 'the owner of the run who may no longer read the requirement');
});

describe('AI revision of a wiki draft', () => {
  function prepareWiki(backend, { actions = ['wiki.read', 'wiki.edit', 'ai.use'] } = {}) {
    withModel(backend);
    grant(backend, [backend.ben], actions, { read: [], write: [] });
    const target = backend.addWikiPage(backend.ben, 'Anleitung', { type: 'doc', content: [paragraph(text('Ziel'))] });
    const page = backend.addWikiPage(backend.ben, 'Ablauf', { type: 'doc', content: [heading('Einleitung'), paragraph(text('Eine lange Einleitung.')),
      heading('Ablauf'), paragraph(text('Erst öffnen, dann prüfen, siehe '), text('Anleitung', [{ type: 'link', attrs: { href: `wiki:${target.id}` } }])),
      heading('Ende'), paragraph(text('Schluss'))] });
    return { page, target };
  }
  const pageHash = (backend, { page }) => `#/wiki/${backend.project.id}/${page.id}`;

  test('rule 2: a section is revised, shown as a comparison and taken into the editor only; saving and publishing stay separate', async () => {
    await withApp({ prepare: (backend) => prepareWiki(backend), hash: pageHash }, async (page, backend, prepared) => {
      await page.getByTestId('wiki-edit-open').click();
      const panel = page.getByTestId('wiki-ai');
      await panel.getByLabel('Bereich').selectOption({ label: 'Abschnitt „Ablauf“' });
      await panel.getByLabel('Ziel', { exact: true }).selectOption({ label: 'Kürzer' });
      await panel.getByTestId('wiki-ai-start').click();
      const result = panel.getByTestId('wiki-ai-result');
      await result.waitFor();
      const start = bodyOf(lastWrite(backend, /\/ai\/revision$/));
      assert.deepEqual([start.revision, start.section, start.goal], [1, 2, 'shorter']);
      await result.getByText('Vergleich vorher und nachher: Ablauf').waitFor();
      await result.getByTestId('wiki-ai-diff').getByText('Kurz: Erst öffnen, dann prüfen, siehe Anleitung').waitFor();
      await result.getByText('Gekürzt.').waitFor();
      assert.equal(await page.getByTestId('wiki-save-state').getAttribute('data-dirty'), 'false', 'nothing changed before the take over');

      await result.getByTestId('wiki-ai-take').click();
      await panel.getByText('Die Überarbeitung steht im Editor und ist noch nicht gespeichert.').waitFor();
      await page.getByTestId('wiki-save-state').getByText('Ungespeicherte Änderungen').waitFor();
      assert.equal(lastWrite(backend, /\/draft$/), undefined, 'nothing is saved before the person saves');
      await page.getByTestId('wiki-save').click();
      await page.getByTestId('wiki-save-state').getByText('Revision 2', { exact: false }).waitFor();
      const saved = bodyOf(lastWrite(backend, /\/draft$/)).content;
      const json = JSON.stringify(saved);
      assert.ok(json.includes('Kurz: Erst öffnen') && json.includes(`wiki:${prepared.target.id}`) && json.includes('Eine lange Einleitung.'), json);
      assert.equal(prepared.page.publishedRevision, null, 'publishing stays a separate action');
    });
  });

  test('unsaved input blocks the start and the take over', async () => {
    await withApp({ prepare: (backend) => prepareWiki(backend), hash: pageHash }, async (page) => {
      await page.getByTestId('wiki-edit-open').click();
      const panel = page.getByTestId('wiki-ai');
      await panel.getByTestId('wiki-ai-start').click();
      await panel.getByTestId('wiki-ai-result').waitFor();
      await page.locator('.ProseMirror').click();
      await page.keyboard.type(' Eigene Eingabe');
      await panel.getByTestId('wiki-ai-dirty').waitFor();
      assert.equal(await panel.getByTestId('wiki-ai-take').isDisabled(), true);
      assert.equal(await panel.getByTestId('wiki-ai-start').isDisabled(), true);
      assert.ok((await page.locator('.ProseMirror').textContent()).includes('Eigene Eingabe'), 'the own input stays');
    });
  });

  test('a section someone changed meanwhile is not taken over', async () => {
    await withApp({ prepare: (backend) => prepareWiki(backend), hash: pageHash }, async (page, backend, prepared) => {
      await page.getByTestId('wiki-edit-open').click();
      const panel = page.getByTestId('wiki-ai');
      await panel.getByLabel('Bereich').selectOption({ label: 'Abschnitt „Einleitung“' });
      await panel.getByTestId('wiki-ai-start').click();
      await panel.getByTestId('wiki-ai-result').waitFor();
      // Someone else changed the section in the stored draft: the server no longer confirms the result (A09).
      const revision = backend.state.wiki.revisions.find((entry) => entry.pageId === prepared.page.id);
      revision.content = { ...revision.content, content: [heading('Einleitung'), paragraph(text('Neu geschrieben.')), ...revision.content.content.slice(2)] };
      await panel.getByTestId('wiki-ai-take').click();
      await panel.getByText('Die Quelle hat sich geändert.').waitFor();
      assert.equal(await panel.getByTestId('wiki-ai-result').count(), 0);
      assert.ok(!(await page.locator('.ProseMirror').textContent()).includes('Kurz:'), 'nothing went into the editor');
      assert.equal(await page.getByTestId('wiki-save-state').getAttribute('data-dirty'), 'false');
    });
  });

  test('a refused answer and a script in the answer stay without effect', async () => {
    await withApp({ prepare: (backend) => {
      const prepared = prepareWiki(backend);
      backend.state.ai.aiFail = 'ai.placeholders_changed';
      return prepared;
    }, hash: pageHash }, async (page, backend) => {
      await page.getByTestId('wiki-edit-open').click();
      const panel = page.getByTestId('wiki-ai');
      await panel.getByTestId('wiki-ai-start').click();
      await panel.getByText('Kein Vorschlag: Die Antwort hat Bilder, Links oder andere Blöcke nicht unverändert zurückgegeben.').waitFor();
      assert.equal(await panel.getByTestId('wiki-ai-result').count(), 0);

      backend.state.ai.aiFail = null;
      backend.state.ai.wikiRevise = (blocks) => [...blocks, paragraph(text('<img src=x onerror="window.__xss=1">'))];
      await panel.getByTestId('wiki-ai-start').click();
      await panel.getByTestId('wiki-ai-result').getByText('<img src=x onerror="window.__xss=1">').waitFor();
      await panel.getByTestId('wiki-ai-take').click();
      await page.locator('.ProseMirror').getByText('<img src=x onerror="window.__xss=1">').waitFor();
      assert.equal(await page.evaluate(() => window.__xss), undefined, 'A15: nothing of the answer runs');
    });
  });

  // TASK-147, F7 and H1: the stand in answers the result route like the server, in the same order and with the same sequence of
  // states as AssistDocumentsApiTest.theResultRouteMatchesTheLanguageVersionBeforeTheState. The outcomes are listed for the
  // language of the execution, no language, the other language and an unknown code.
  test('F7 and H1: the result route of the stand in matches the language version before the state, like the server', () => {
    const backend = createBackend();
    const { page, target } = prepareWiki(backend);
    const path = `/api/v1/wiki/pages/${page.id}`;
    const draft = (language) => backend.call(backend.ben, 'GET', path, {}, `language=${language}`).body.draft.revision;
    const outcome = (account, run, language, at = page) => {
      const answer = backend.call(account, 'GET', `/api/v1/wiki/pages/${at.id}/ai/revision/${run}`, {}, language ? `language=${language}` : '');
      return answer.status === 200 ? '200' : `${answer.status} ${answer.body.code === 'request.invalid' ? answer.body.violations[0] : answer.body.code}`;
    };
    const outcomes = (run, own, other) => [outcome(backend.ben, run, own), outcome(backend.ben, run, null), outcome(backend.ben, run, other),
      outcome(backend.ben, run, 'fr')];
    const start = (section, language = 'de') => {
      const answer = backend.call(backend.ben, 'POST', `${path}/ai/revision`, { revision: draft(language), section, goal: 'shorter' }, `language=${language}`);
      assert.equal(answer.status, 202, JSON.stringify(answer.body));
      return answer.body.runId;
    };
    assert.equal(backend.call(backend.ben, 'POST', `${path}/languages`, { language: 'en' }).status, 201);
    const unknown = '404 ai.run_not_found';
    const invalid = '400 language.invalid';

    backend.state.ai.aiHold = true;
    const held = start(2);
    assert.deepEqual(outcomes(held, 'de', 'en'), ['409 assist.not_ready', '409 assist.not_ready', unknown, invalid], 'running');
    assert.equal(backend.call(backend.ben, 'DELETE', `/api/v1/ai/runs/${held}`).body.state, 'cancelled');
    assert.deepEqual(outcomes(held, 'de', 'en'), ['409 ai.cancelled', '409 ai.cancelled', unknown, invalid], 'cancelled');
    backend.state.ai.aiHold = false;

    backend.state.ai.aiFail = 'ai.placeholders_changed';
    const failed = start(2);
    assert.deepEqual(outcomes(failed, 'de', 'en'), ['409 ai.placeholders_changed', '409 ai.placeholders_changed', unknown, invalid], 'failed');
    backend.state.ai.aiFail = null;

    const valid = start(2);
    assert.deepEqual(outcomes(valid, 'de', 'en'), ['200', '200', unknown, invalid], 'succeeded');
    const english = start(null, 'en');
    assert.deepEqual(outcomes(english, 'en', 'de'), ['200', unknown, unknown, invalid], 'without a code the route means the source language');

    const revision = backend.state.wiki.revisions.findLast((entry) => entry.pageId === page.id && (entry.language ?? 'de') === 'de');
    revision.content.content[3].content[0].text = 'Neu, siehe ';
    assert.deepEqual(outcomes(valid, 'de', 'en'), ['409 ai.source_changed', '409 ai.source_changed', unknown, invalid], 'succeeded, then saved');

    const withoutAi = start(1);
    for (const group of backend.state.groups.filter((entry) => entry.members.includes(backend.ben.id))) {
      group.actions = group.actions.filter((rule) => rule.action !== 'ai.use');
    }
    assert.deepEqual(outcomes(withoutAi, 'de', 'en'), ['409 ai.rights_changed', '409 ai.rights_changed', unknown, invalid], 'ai.use lost');

    assert.equal(outcome(backend.ben, valid, 'de', target), unknown, 'another page');
    backend.nora.passwordChangeRequired = false;
    assert.equal(outcome(backend.nora, valid, 'de'), '404 wiki.page_not_found', 'a page the person may not see');
    assert.equal(outcome(backend.nora, valid, 'fr'), invalid, 'the code first, like the other routes of the wiki');
    for (const group of backend.state.groups.filter((entry) => entry.members.includes(backend.ben.id))) {
      group.actions = group.actions.filter((rule) => !['wiki.read', 'wiki.edit', 'wiki.publish'].includes(rule.action));
    }
    assert.equal(outcome(backend.ben, withoutAi, 'de'), '404 wiki.page_not_found', 'the owner of the run who may no longer see the page');
  });

  // H1: a section of only an image is a source, one of nothing but paragraphs without text is none, as on the server.
  test('H1: the stand in takes a section of only an image as a source', () => {
    const backend = createBackend();
    const { page } = prepareWiki(backend);
    const path = `/api/v1/wiki/pages/${page.id}`;
    const revision = backend.state.wiki.revisions.findLast((entry) => entry.pageId === page.id);
    revision.content = { type: 'doc', content: [{ type: 'image', attrs: { src: '/api/v1/wiki/images/00000000-0000-4000-8000-000000000999', alt: '' } }] };
    const draft = backend.call(backend.ben, 'GET', path).body.draft.revision;
    assert.equal(backend.call(backend.ben, 'POST', `${path}/ai/revision`, { revision: draft, goal: 'shorter' }).status, 202);
    assert.equal(backend.state.ai.contexts.at(-1).sources[0].text, '[[IMAGE-1]]');
    revision.content = { type: 'doc', content: [{ type: 'paragraph' }, paragraph(text(' '))] };
    const empty = backend.call(backend.ben, 'POST', `${path}/ai/revision`, { revision: draft, goal: 'shorter' });
    assert.equal(empty.status, 409);
    assert.equal(empty.body.code, 'assist.no_sources');
  });

  // Holds every read of a revision result until the test releases it.
  async function holdResults(page, backend) {
    const held = [];
    await page.route('**/api/v1/wiki/pages/*/ai/revision/*', async (route) => {
      const request = route.request();
      if (request.method() !== 'GET') return route.fallback();
      let release;
      const done = new Promise((resolve) => { release = resolve; }).then(() => {
        const url = new URL(request.url());
        const answer = backend.call(backend.ben, 'GET', url.pathname, {}, url.search.slice(1));
        return route.fulfill({ status: answer.status, contentType: answer.status < 400 ? 'application/json' : 'application/problem+json',
          body: JSON.stringify(answer.body) });
      });
      done.release = release;
      held.push(done);
      await done;
    });
    return held;
  }
  const TAKEN = 'Die Überarbeitung steht im Editor und ist noch nicht gespeichert.';
  const CHANGED = 'Der Editor hat sich nach dem Klick auf „In den Editor übernehmen“ geändert. Der Vorschlag wurde nicht eingesetzt.';
  const STALE = 'Der Entwurf hat sich seit dem Start geändert. Bitte erneut überarbeiten lassen.';

  // TASK-147, F1: what the editor shows is compared right before the insertion with what it showed at the click.
  for (const change of ['types into the editor', 'changes the title', 'types and saves']) {
    test(`a late result of the take over leaves the editor as it is when the person ${change} meanwhile (F1)`, async () => {
      await withApp({ prepare: (backend) => prepareWiki(backend), hash: pageHash }, async (page, backend) => {
        await page.getByTestId('wiki-edit-open').click();
        const panel = page.getByTestId('wiki-ai');
        await panel.getByLabel('Bereich').selectOption({ label: 'Abschnitt „Ablauf“' });
        await panel.getByTestId('wiki-ai-start').click();
        await panel.getByTestId('wiki-ai-result').waitFor();
        const held = await holdResults(page, backend);
        await panel.getByTestId('wiki-ai-take').click();
        await until(() => held.length === 1, 'the read of the result');

        const editor = page.locator('.ProseMirror');
        if (change === 'changes the title') {
          await page.getByLabel(/^Titel/).fill('Ablauf neu');
        } else {
          await editor.locator('p').last().click();
          await page.keyboard.press('End');
          await page.keyboard.type(' Eigene Eingabe');
        }
        if (change === 'types and saves') {
          await page.getByTestId('wiki-save').click();
          await page.getByTestId('wiki-save-state').getByText('Revision 2', { exact: false }).waitFor();
        }
        held[0].release();
        await held[0];
        await panel.getByText(change === 'types and saves' ? STALE : CHANGED).waitFor();
        assert.equal(await panel.getByText(TAKEN).count(), 0);
        assert.ok(!(await editor.textContent()).includes('Kurz:'), 'nothing of the result went into the editor');
        if (change === 'changes the title') assert.equal(await page.getByLabel(/^Titel/).inputValue(), 'Ablauf neu');
        else assert.ok((await editor.textContent()).includes('Schluss Eigene Eingabe'), 'the own input stays');
        assert.equal(await page.getByTestId('wiki-save-state').getAttribute('data-dirty'), change === 'types and saves' ? 'false' : 'true');
      });
    });
  }

  test('a take over whose editor shows the same as at the click is inserted (F1, counter case)', async () => {
    await withApp({ prepare: (backend) => prepareWiki(backend), hash: pageHash }, async (page, backend) => {
      await page.getByTestId('wiki-edit-open').click();
      const panel = page.getByTestId('wiki-ai');
      await panel.getByTestId('wiki-ai-start').click();
      await panel.getByTestId('wiki-ai-result').waitFor();
      const held = await holdResults(page, backend);
      await panel.getByTestId('wiki-ai-take').click();
      await until(() => held.length === 1, 'the read of the result');
      held[0].release();
      await held[0];
      await panel.getByText(TAKEN).waitFor();
      assert.ok((await page.locator('.ProseMirror').textContent()).includes('Kurz:'));
    });
  });

  // TASK-147, F9: comparison and result belong to the section, goal and own goal they were asked for.
  for (const choice of ['section', 'goal', 'own goal']) {
    const change = async (panel) => {
      if (choice === 'section') await panel.getByLabel('Bereich').selectOption({ label: 'Abschnitt „Einleitung“' });
      else if (choice === 'goal') await panel.getByLabel('Ziel', { exact: true }).selectOption({ label: 'Sachlicher' });
      else await panel.getByLabel('Eigenes Ziel').fill('Für Einsteiger');
    };
    const ask = async (panel) => {
      await panel.getByLabel('Bereich').selectOption({ label: 'Abschnitt „Ablauf“' });
      if (choice === 'own goal') {
        await panel.getByLabel('Ziel', { exact: true }).selectOption({ label: 'Eigenes Ziel' });
        await panel.getByLabel('Eigenes Ziel').fill('Kürzer und freundlicher');
      }
      await panel.getByTestId('wiki-ai-start').click();
    };

    test(`a changed ${choice} drops the shown comparison, so the old result cannot be taken over (F9)`, async () => {
      await withApp({ prepare: (backend) => prepareWiki(backend), hash: pageHash }, async (page) => {
        await page.getByTestId('wiki-edit-open').click();
        const panel = page.getByTestId('wiki-ai');
        await ask(panel);
        await panel.getByTestId('wiki-ai-result').waitFor();
        await change(panel);
        await panel.getByTestId('wiki-ai-result').waitFor({ state: 'detached' });
        assert.equal(await panel.getByTestId('wiki-ai-take').count(), 0);
        assert.ok(!(await page.locator('.ProseMirror').textContent()).includes('Kurz:'));
      });
    });

    test(`a changed ${choice} while the result is read shows nothing of it, and a held take over inserts nothing (F9)`, async () => {
      await withApp({ prepare: (backend) => prepareWiki(backend), hash: pageHash }, async (page, backend) => {
        await page.getByTestId('wiki-edit-open').click();
        const panel = page.getByTestId('wiki-ai');
        const held = await holdResults(page, backend);
        await ask(panel);
        await until(() => held.length === 1, 'the read of the result after the run');
        await change(panel);
        held[0].release();
        await held[0];
        await pause(300);
        assert.equal(await panel.getByTestId('wiki-ai-result').count(), 0, 'no comparison for the earlier choice');

        await ask(panel);
        await until(() => held.length === 2, 'the read of the second result');
        held[1].release();
        await held[1];
        await panel.getByTestId('wiki-ai-result').waitFor();
        await panel.getByTestId('wiki-ai-take').click();
        await until(() => held.length === 3, 'the read of the take over');
        await change(panel);
        await panel.getByTestId('wiki-ai-result').waitFor({ state: 'detached' });
        held[2].release();
        await held[2];
        await pause(300);
        assert.equal(await panel.getByText(TAKEN).count(), 0);
        assert.ok(!(await page.locator('.ProseMirror').textContent()).includes('Kurz:'), 'the held take over inserts nothing');
        assert.equal(await page.getByTestId('wiki-save-state').getAttribute('data-dirty'), 'false');
      });
    });
  }

  // TASK-148, F1: an execution is bound from the click on to page, language version, section, goal, own goal and base revision.
  const controls = (panel) => [panel.getByLabel('Bereich'), panel.getByLabel('Ziel', { exact: true }), panel.getByLabel('Eigenes Ziel'),
    panel.getByTestId('wiki-ai-start')];

  test('from the click until the start answered the start and every choice are locked, and the start carries the choice of the click (F1)', async () => {
    await withApp({ prepare: (backend) => prepareWiki(backend), hash: pageHash }, async (page, backend) => {
      await page.getByTestId('wiki-edit-open').click();
      const panel = page.getByTestId('wiki-ai');
      const starts = await holdStarts(page, backend, /\/ai\/revision$/);
      await panel.getByLabel('Bereich').selectOption({ label: 'Abschnitt „Ablauf“' });
      await panel.getByLabel('Ziel', { exact: true }).selectOption({ label: 'Eigenes Ziel' });
      await panel.getByLabel('Eigenes Ziel').fill('Kürzer und freundlicher');
      await panel.getByTestId('wiki-ai-start').click();
      await until(() => starts.length === 1, 'the start');
      await panel.getByText('Die KI arbeitet …').waitFor();
      for (const control of controls(panel)) assert.equal(await control.isDisabled(), true, 'locked while the start waits');
      starts[0].release();
      await panel.getByTestId('wiki-ai-result').waitFor();
      const start = bodyOf(lastWrite(backend, /\/ai\/revision$/));
      assert.deepEqual([start.revision, start.section, start.goal, start.text], [1, 2, 'custom', 'Kürzer und freundlicher']);
      for (const control of controls(panel)) assert.equal(await control.isDisabled(), false, 'free again after the execution ended');
    });
  });

  test('while the run is under way the start and every choice are locked (F1)', async () => {
    await withApp({ prepare: (backend) => {
      const prepared = prepareWiki(backend);
      backend.state.ai.aiHold = true;
      return prepared;
    }, hash: pageHash }, async (page) => {
      await page.getByTestId('wiki-edit-open').click();
      const panel = page.getByTestId('wiki-ai');
      await panel.getByLabel('Ziel', { exact: true }).selectOption({ label: 'Eigenes Ziel' });
      await panel.getByLabel('Eigenes Ziel').fill('Für Einsteiger');
      await panel.getByTestId('wiki-ai-start').click();
      await panel.getByRole('button', { name: 'Abbrechen' }).waitFor();
      for (const control of controls(panel)) assert.equal(await control.isDisabled(), true, 'locked while the run is under way');
      await panel.getByRole('button', { name: 'Abbrechen' }).click();
      await page.locator('[data-testid="wiki-ai"] [data-testid="wiki-ai-start"]:enabled').waitFor();
    });
  });

  for (const phase of ['starting', 'running']) {
    test(`a save of the draft while the execution is ${phase} drops it with its late answers (F1)`, async () => {
      await withApp({ prepare: (backend) => prepareWiki(backend), hash: pageHash }, async (page, backend) => {
        await page.getByTestId('wiki-edit-open').click();
        const panel = page.getByTestId('wiki-ai');
        const starts = phase === 'starting' ? await holdStarts(page, backend, /\/ai\/revision$/) : null;
        backend.state.ai.aiHold = phase === 'running';
        await panel.getByLabel('Bereich').selectOption({ label: 'Abschnitt „Ablauf“' });
        await panel.getByTestId('wiki-ai-start').click();
        if (starts) await until(() => starts.length === 1, 'the start');
        else await panel.getByRole('button', { name: 'Abbrechen' }).waitFor();
        await panel.getByText('Die KI arbeitet …').waitFor();
        const editor = page.locator('.ProseMirror');
        await editor.locator('p').last().click();
        await page.keyboard.press('End');
        await page.keyboard.type(' Eigene Eingabe');
        await page.getByTestId('wiki-save').click();
        await page.getByTestId('wiki-save-state').getByText('Revision 2', { exact: false }).waitFor();
        await page.locator('[data-testid="wiki-ai"] [data-testid="wiki-ai-start"]:enabled').waitFor();
        assert.equal(await panel.getByText('Die KI arbeitet …').count(), 0, 'the dropped execution is no longer shown');
        const reads = runReads(backend);
        if (starts) {
          starts[0].release();
          await starts[0];
        } else {
          Object.assign(backend.state.ai.runs.at(-1), { state: 'succeeded', finishedAt: new Date().toISOString() });
        }
        await pause(1500);
        assert.equal(runReads(backend), phase === 'starting' ? 0 : reads, 'the dropped execution is no longer read');
        assert.equal(backend.state.requests.filter((request) => request.method === 'GET' && /\/ai\/revision\//.test(request.path)).length, 0,
          'no result of the dropped execution is read');
        assert.equal(await panel.getByTestId('wiki-ai-result').count(), 0);
        assert.ok((await editor.textContent()).includes('Schluss Eigene Eingabe') && !(await editor.textContent()).includes('Kurz:'));
      });
    });
  }

  test('readers without wiki.edit and people without ai.use see no revision', async () => {
    await withApp({ prepare: (backend) => prepareWiki(backend, { actions: ['wiki.read', 'wiki.edit'] }), hash: pageHash }, async (page) => {
      await page.getByTestId('wiki-edit-open').click();
      await page.getByTestId('wiki-edit').waitFor();
      assert.equal(await page.getByTestId('wiki-ai').count(), 0);
    });
  });
});
