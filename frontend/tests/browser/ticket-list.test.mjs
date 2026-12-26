import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { ANNA, BEN, createBackend } from './backend.mjs';
import { launch, open, startServer } from './support.mjs';

// TASK-181: the ticket list of a project with views, filters and sorting kept in the address, rows that open their ticket and
// the dialog for a new one, against the in-memory backend that follows contracts/tickets.openapi.yaml.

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

async function withList({ as = ANNA, query = '', prepare = null } = {}, body) {
  const backend = createBackend();
  prepare?.(backend);
  const session = await open(browser, `${base()}#/projects/${backend.project.id}/tickets${query}`,
    { setup: (context, page) => backend.install(context, page, { as }), viewport: { width: 1400, height: 900 } });
  try {
    await session.page.waitForSelector('.shell main h1');
    await body(session.page, backend);
    assert.deepEqual(session.problems.filter((text) => !/Failed to load resource/.test(text)), [], 'no console warnings, errors or page errors');
  } finally {
    await session.context.close();
  }
}

// PLAT-2 is done and assigned to Anna, PLAT-3 is open and assigned to her.
const assignments = (backend) => {
  const [first, second] = backend.state.tickets;
  second.values = { ...second.values, status: 'done', assignee: backend.anna.id };
  backend.state.tickets.push({ ...first, id: '00000000-0000-4000-8000-000000000103', key: 'PLAT-3', number: 3,
    values: { ...first.values, title: 'Zuletzt angelegt', assignee: backend.anna.id } });
};

const keys = (page) => page.getByTestId('ticket-table').locator('tbody tr td:nth-child(2) a').allInnerTexts();
const listRequests = (backend) => backend.state.requests.filter((item) => item.method === 'GET' && /\/api\/v1\/projects\/[^/]+\/tickets$/.test(item.path));
const until = async (page, expected) => {
  await page.getByTestId('ticket-table').waitFor();
  await page.waitForFunction((wanted) => [...document.querySelectorAll('[data-testid=ticket-table] tbody tr td:nth-child(2) a')].map((link) => link.textContent).join() === wanted,
    expected.join());
};

describe('ticket list', () => {
  test('a view and the filters narrow the list, stay in the address and survive a reload and the way back', async () => {
    await withList({ prepare: assignments }, async (page, backend) => {
      await until(page, ['PLAT-3', 'PLAT-2', 'PLAT-1']);
      const all = page.getByRole('button', { name: 'Alle', exact: true });
      assert.equal(await all.getAttribute('aria-pressed'), 'true');

      await page.getByRole('button', { name: 'Meine offenen' }).click();
      await until(page, ['PLAT-3']);
      assert.match(await page.evaluate(() => location.hash), /\?status=state%3Aopen&assignee=me$/);
      assert.equal(await page.getByRole('button', { name: 'Meine offenen' }).getAttribute('aria-pressed'), 'true');
      assert.equal(await all.getAttribute('aria-pressed'), 'false');
      assert.match(listRequests(backend).at(-1).query, /state=open/);
      assert.match(listRequests(backend).at(-1).query, /assignee=me/);

      await page.reload();
      await until(page, ['PLAT-3']);
      assert.equal(await page.getByLabel('Zuständig').inputValue(), 'me');

      await page.getByTestId('ticket-table').getByRole('link', { name: 'PLAT-3' }).click();
      await page.waitForSelector('h1:has-text("PLAT-3")');
      await page.goBack();
      await until(page, ['PLAT-3']);

      await page.getByLabel('Zuständig').selectOption({ label: 'Niemand' });
      await until(page, ['PLAT-1']);
      // The tab is a link to the plain list; it drops the filters.
      await page.getByRole('navigation', { name: 'Bereiche des Projekts' }).getByRole('link', { name: 'Tickets' }).click();
      await until(page, ['PLAT-3', 'PLAT-2', 'PLAT-1']);
    });
  });

  test('a column head sorts in the server and a second click turns the order', async () => {
    await withList({ prepare: assignments }, async (page, backend) => {
      await until(page, ['PLAT-3', 'PLAT-2', 'PLAT-1']);
      const head = page.getByTestId('ticket-table').getByRole('columnheader', { name: 'Titel' });
      await head.getByRole('button').click();
      await until(page, ['PLAT-1', 'PLAT-2', 'PLAT-3']);
      assert.equal(await head.getAttribute('aria-sort'), 'ascending');
      assert.match(listRequests(backend).at(-1).query, /sort=title&order=asc/);
      await head.getByRole('button').click();
      await until(page, ['PLAT-3', 'PLAT-2', 'PLAT-1']);
      assert.equal(await head.getAttribute('aria-sort'), 'descending');
    });
  });

  test('typing in the search narrows the list and a search without hits says so', async () => {
    await withList({ prepare: assignments }, async (page) => {
      await until(page, ['PLAT-3', 'PLAT-2', 'PLAT-1']);
      const search = page.getByLabel('Suchen in Titel, Beschreibung oder Kennung');
      await search.fill('tags');
      await until(page, ['PLAT-2']);
      assert.match(await page.evaluate(() => location.hash), /\?q=tags$/);
      await search.fill('plat-1');
      await until(page, ['PLAT-1']);
      await search.fill('gibt es nicht');
      await page.getByText('Kein Ticket passt zu diesen Filtern.').waitFor();
    });
  });

  test('a click in a row opens its ticket, the checkbox of the row only selects', async () => {
    await withList({ prepare: assignments }, async (page) => {
      await until(page, ['PLAT-3', 'PLAT-2', 'PLAT-1']);
      await page.getByRole('checkbox', { name: 'Ticket PLAT-2 auswählen' }).check();
      await page.getByText('1 Ticket ausgewählt').waitFor();
      assert.doesNotMatch(await page.evaluate(() => location.hash), /tickets\/2$/);
      await page.getByTestId('ticket-table').getByRole('cell', { name: 'Suche nach Tags' }).click();
      await page.waitForSelector('h1:has-text("PLAT-2")');
    });
  });

  test('priority and deadline appear with their read rules, the view Overdue narrows to them', async () => {
    await withList({ prepare: (backend) => {
      assignments(backend);
      const group = backend.group('Unternehmensverwaltung');
      group.fields.push(...['priority', 'customer'].map((field) => ({ resourceType: 'ticket', field, projectId: null, operation: 'read', effect: 'allow' })));
      backend.addCycle(backend.state.tickets[0], { number: 1, outcome: null,
        firstResponse: { state: 'running', dueAt: '2026-10-30T09:00:00Z', breachedAt: '2026-10-30T09:00:00Z' },
        resolution: { state: 'running', dueAt: '2026-10-31T09:00:00Z', breachedAt: null } });
    } }, async (page) => {
      await until(page, ['PLAT-3', 'PLAT-2', 'PLAT-1']);
      const row = page.getByTestId('ticket-table').locator('tbody tr', { has: page.getByRole('link', { name: 'PLAT-1' }) });
      await row.getByText('Normal').waitFor();
      await row.getByText('Überfällig').waitFor();
      await page.getByRole('button', { name: 'Überfällige' }).click();
      await until(page, ['PLAT-1']);
    });
  });

  test('a filter over a field the person may not read is refused with its own message and can be reset', async () => {
    await withList({ as: BEN, query: '?priority=high' }, async (page) => {
      await page.getByText('Nach einem dieser Felder dürfen Sie in diesem Projekt nicht filtern oder sortieren.').waitFor();
      assert.equal(await page.getByTestId('ticket-table').count(), 0);
      await page.getByRole('button', { name: 'Filter zurücksetzen' }).click();
      await until(page, ['PLAT-2', 'PLAT-1']);
      // Without their read rule priority is shown as hidden.
      assert.equal(await page.getByTestId('ticket-table').locator('tbody tr td:nth-child(4)').first().innerText(), 'Verborgen');
    });
  });

  test('further pages continue the list from where it stands', async () => {
    await withList({ prepare: (backend) => {
      const [first] = backend.state.tickets;
      for (let number = 3; number <= 60; number++) {
        backend.state.tickets.push({ ...first, id: `00000000-0000-4000-8000-000000000${number + 100}`, key: `PLAT-${number}`, number, values: { ...first.values } });
      }
    } }, async (page, backend) => {
      const rows = page.getByTestId('ticket-table').locator('tbody tr');
      await rows.nth(49).waitFor();
      assert.equal(await rows.count(), 50);
      await page.getByRole('button', { name: 'Weitere Tickets laden' }).click();
      await rows.nth(59).waitFor();
      assert.equal(await rows.count(), 60);
      assert.match(listRequests(backend).at(-1).query, /offset=50/);
      assert.equal(await page.getByRole('button', { name: 'Weitere Tickets laden' }).count(), 0);
    });
  });

  test('a double click on "Weitere Tickets laden" asks for the page once, and a failed page says so (review of waves 2 and 3, F1, H5)', async () => {
    await withList({ prepare: (backend) => {
      const [first] = backend.state.tickets;
      for (let number = 3; number <= 60; number++) {
        backend.state.tickets.push({ ...first, id: `00000000-0000-4000-8000-000000000${number + 100}`, key: `PLAT-${number}`, number, values: { ...first.values } });
      }
    } }, async (page, backend) => {
      const rows = page.getByTestId('ticket-table').locator('tbody tr');
      const more = page.getByRole('button', { name: 'Weitere Tickets laden' });
      await rows.nth(49).waitFor();
      // The first try fails: the page names it and offers the same step again.
      const refuse = (route) => route.fulfill({ status: 500, contentType: 'application/problem+json', body: JSON.stringify({ status: 500, code: 'internal' }) });
      await page.route(/offset=50/, refuse);
      await more.click();
      await page.getByText('Die weiteren Tickets konnten nicht geladen werden.').waitFor();
      assert.equal(await rows.count(), 50);
      await page.unroute(/offset=50/, refuse);

      let release;
      const held = new Promise((resolve) => { release = resolve; });
      await page.route(/offset=50/, async (route) => {
        await held;
        await route.fallback();
      });
      const before = listRequests(backend).filter((item) => /offset=50/.test(item.query)).length;
      await more.dblclick();
      release();
      await rows.nth(59).waitFor();
      assert.equal(listRequests(backend).filter((item) => /offset=50/.test(item.query)).length - before, 1, 'the page was asked for once');
      assert.equal(await rows.count(), 60);
      assert.equal(await page.getByText('Die weiteren Tickets konnten nicht geladen werden.').count(), 0);
    });
  });

  test('Escape asks and answers every time, the dialog never closes behind the page (review of waves 2 and 3, H2)', async () => {
    await withList({}, async (page) => {
      await until(page, ['PLAT-2', 'PLAT-1']);
      await page.getByRole('button', { name: 'Neues Ticket' }).click();
      const dialog = page.getByTestId('ticket-create');
      await dialog.getByLabel(/^Titel/).fill('Halb fertig');
      const question = page.getByTestId('confirm-dialog');
      for (let press = 1; press <= 8; press++) {
        await page.keyboard.press('Escape');
        await page.waitForFunction((asking) => (document.querySelector('[data-testid=confirm-dialog]') !== null) === asking, press % 2 === 1);
        assert.equal(await dialog.evaluate((element) => element.open), true, `after press ${press} the dialog is still open`);
      }
      assert.equal(await question.count(), 0);
      await page.keyboard.press('Escape');
      await question.getByRole('button', { name: 'Verwerfen' }).click();
      await dialog.waitFor({ state: 'detached' });
      await page.getByRole('button', { name: 'Neues Ticket' }).click();
      await dialog.waitFor();
    });
  });

  test('at 320 px the views and filters fit also with wider text', async () => {
    await withList({}, async (page) => {
      await until(page, ['PLAT-2', 'PLAT-1']);
      await page.setViewportSize({ width: 320, height: 640 });
      // Other systems have wider fonts than this one; the spacing stands in for them.
      await page.addStyleTag({ content: '* { letter-spacing: 0.08em !important; }' });
      const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
      assert.ok(overflow <= 0, `overflow ${overflow}px`);
    });
  });

  test('the dialog for a new ticket asks before unsaved input is dropped', async () => {
    await withList({}, async (page, backend) => {
      await until(page, ['PLAT-2', 'PLAT-1']);
      await page.getByRole('button', { name: 'Neues Ticket' }).click();
      const dialog = page.getByTestId('ticket-create');
      await page.keyboard.press('Escape');
      await dialog.waitFor({ state: 'detached' });

      await page.getByRole('button', { name: 'Neues Ticket' }).click();
      await dialog.getByLabel(/^Titel/).fill('Halb fertig');
      await dialog.getByRole('button', { name: 'Abbrechen' }).click();
      const question = page.getByTestId('confirm-dialog');
      await question.getByRole('button', { name: 'Abbrechen' }).click();
      assert.equal(await dialog.getByLabel(/^Titel/).inputValue(), 'Halb fertig', 'the input stays');
      await dialog.getByRole('button', { name: 'Abbrechen' }).click();
      await question.getByRole('button', { name: 'Verwerfen' }).click();
      await dialog.waitFor({ state: 'detached' });
      assert.equal(backend.state.tickets.length, 2);
    });
  });
});
