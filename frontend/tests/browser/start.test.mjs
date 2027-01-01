import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { ANNA, BEN, createBackend } from './backend.mjs';
import { launch, open, openAccount, startServer } from './support.mjs';

// TASK-183: the personal start page. Every card shows only what the person may read, against the in-memory backend that
// follows the contract; the rules of the server are tested against the real backend (SlaApiTest).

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

const today = () => {
  const now = new Date();
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
};

async function withStart({ prepare = null, as = ANNA } = {}, body) {
  const backend = createBackend();
  prepare?.(backend);
  const session = await open(browser, `${base()}#/`, { locale: 'de-DE', setup: (context, page) => backend.install(context, page, { as }) });
  try {
    await session.page.locator('.card-grid').waitFor();
    await body(session.page, backend);
    assert.deepEqual(session.problems.filter((text) => !/Failed to load resource/.test(text)), [], 'no console warnings, errors or page errors');
  } finally {
    await session.context.close();
  }
}

// Anna works on ticket 1 with a missed deadline, a customer answer joined it and Anna booked time today.
function working(backend) {
  const [first] = backend.state.tickets;
  first.values = { ...first.values, assignee: backend.anna.id };
  backend.group('Unternehmensverwaltung').fields.push(...['priority', 'customer', 'contact', 'mail']
    .map((field) => ({ resourceType: 'ticket', field, projectId: null, operation: 'read', effect: 'allow' })));
  backend.addCycle(first, { number: 1, outcome: null,
    firstResponse: { state: 'running', dueAt: '2026-10-30T09:00:00Z', breachedAt: '2026-10-30T09:00:00Z' },
    resolution: { state: 'running', dueAt: '2026-10-31T09:00:00Z', breachedAt: null } });
  backend.state.groups.push({ id: '00000000-0000-4000-8000-000000007301', name: 'Support und Zeiten', members: [backend.anna.id],
    actions: ['helpdesk.reply', 'time.book'].map((action) => ({ action, projectId: null })), fields: [] });
  backend.addMail({ state: 'ticket', reason: null, ticketId: first.id, subject: 'Re: Anmeldung', joinedAt: '2026-10-29T08:00:00Z' });
  backend.addCustomerPost(backend.state.tickets[1], 'Ein Beitrag im Portal.', { createdAt: '2026-10-29T08:01:00Z', joinedAt: '2026-10-29T08:01:00Z' });
  const at = '2026-10-29T08:00:00Z';
  backend.state.time.push({ id: '00000000-0000-4000-8000-000000007302', projectId: backend.project.id, personId: backend.anna.id, date: today(), minutes: 90,
    description: 'Prüfung', ticketId: null, cancelledAt: null, cancelledBy: null, createdAt: at, createdBy: backend.anna.id, updatedAt: at, updatedBy: backend.anna.id,
    version: 1, revisions: [] });
}

const card = (page, name) => page.getByRole('region', { name });

describe('start page', () => {
  test('shows the own work, deadlines at risk, new answers, the week and the projects', async () => {
    await withStart({ prepare: working }, async (page) => {
      await page.getByTestId('start-assigned').waitFor();
      assert.match(await card(page, 'Mir zugewiesen').innerText(), /PLAT-1 · Anmeldung prüfen[\s\S]*Neu[\s\S]*Überfällig seit 30\.10\.2026/);
      assert.match(await card(page, 'Fristen in Gefahr').innerText(), /PLAT-1/);
      assert.match(await card(page, 'Neue Kundenantworten').innerText(), /PLAT-1 · Re: Anmeldung/);
      assert.match(await card(page, 'Neue Kundenantworten').innerText(), /PLAT-2 · Beitrag im Kundenportal[\s\S]*am /);
      assert.equal(await page.getByTestId('start-week-total').getAttribute('data-minutes'), '90');
      assert.match(await card(page, 'Meine Projekte').innerText(), /PLAT · Plattform/);
      assert.equal(await page.getByRole('region', { name: 'Unternehmensauftritt' }).count(), 0);
      assert.equal(await page.getByRole('region', { name: 'Suche' }).count(), 0);
    });
  });

  test('a person without the rights sees no work, no answers and no week card', async () => {
    await withStart({ as: BEN }, async (page) => {
      await page.getByText('Ihnen ist kein offenes Ticket zugewiesen.').waitFor();
      await page.getByText('Keine Frist ist überschritten oder in den nächsten 24 Stunden fällig.').waitFor();
      await page.getByText('Keine neuen Kundenantworten.').waitFor();
      await card(page, 'Meine Woche').waitFor({ state: 'detached' });
    });
  });

  test('the recently viewed tickets stay in this browser as identifiers only and logging out removes them', async () => {
    await withStart({}, async (page, backend) => {
      await page.getByText('Hier stehen die zuletzt geöffneten Tickets.', { exact: false }).waitFor();
      for (const number of [2, 1]) {
        await page.goto(`${base()}#/projects/${backend.project.id}/tickets/${number}`);
        await page.getByTestId('history').waitFor();
      }
      await page.getByRole('link', { name: 'Start' }).click();
      await page.getByTestId('start-recent').waitFor();
      assert.deepEqual(await page.getByTestId('start-recent').locator('a').allInnerTexts().then((texts) => texts.map((text) => text.split(' ')[0])), ['PLAT-1', 'PLAT-2']);
      const stored = JSON.parse(await page.evaluate(() => localStorage.getItem('taskmanager.recent')));
      assert.deepEqual(stored, { user: 'anna', tickets: [{ projectId: backend.project.id, number: 1 }, { projectId: backend.project.id, number: 2 }] });
      await openAccount(page);
      await page.getByRole('button', { name: 'Abmelden' }).click();
      await page.getByRole('heading', { name: 'Anmelden' }).waitFor();
      assert.equal(await page.evaluate(() => localStorage.getItem('taskmanager.recent')), null);
    });
  });

  test('an ended session removes the recently viewed tickets as logging out does (review of waves 2 and 3, H6)', async () => {
    await withStart({}, async (page, backend) => {
      await page.goto(`${base()}#/projects/${backend.project.id}/tickets/1`);
      await page.getByTestId('history').waitFor();
      assert.notEqual(await page.evaluate(() => localStorage.getItem('taskmanager.recent')), null);
      await page.route('**/api/v1/tickets/work', (route) => route.fulfill({ status: 401, contentType: 'application/problem+json',
        body: JSON.stringify({ status: 401, code: 'auth.required', correlationId: '0f8b7c1e-1111-4222-8333-444455556666' }) }));
      await page.getByRole('link', { name: 'Start' }).click();
      await page.getByRole('heading', { name: 'Anmelden' }).waitFor();
      assert.equal(await page.evaluate(() => localStorage.getItem('taskmanager.recent')), null);
    });
  });

  test('the list of another account is not shown', async () => {
    await withStart({ as: BEN }, async (page, backend) => {
      await page.evaluate((projectId) => localStorage.setItem('taskmanager.recent', JSON.stringify({ user: 'anna', tickets: [{ projectId, number: 1 }] })), backend.project.id);
      await page.reload();
      await page.getByText('Hier stehen die zuletzt geöffneten Tickets.', { exact: false }).waitFor();
      assert.equal(await page.getByTestId('start-recent').count(), 0);
    });
  });

  test('a failed load says so and can be repeated', async () => {
    await withStart({ prepare: working }, async (page) => {
      let down = true;
      await page.route('**/api/v1/tickets/work', (route) => (down
        ? route.fulfill({ status: 503, contentType: 'application/json', body: JSON.stringify({ code: 'server.unavailable', status: 503, correlationId: '0f8b7c1e-1111-4222-8333-444455556666' }) })
        : route.fallback()));
      await page.reload();
      const assigned = card(page, 'Mir zugewiesen');
      await assigned.getByRole('button', { name: 'Erneut versuchen' }).waitFor();
      down = false;
      await assigned.getByRole('button', { name: 'Erneut versuchen' }).click();
      await page.getByTestId('start-assigned').waitFor();
    });
  });
});
