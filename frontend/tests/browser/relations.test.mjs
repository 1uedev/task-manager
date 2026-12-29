import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { ANNA, BEN, createBackend } from './backend.mjs';
import { launch, open, startServer } from './support.mjs';

// TASK-193: the relations of tickets (related, blocks, duplicate) and the links with wiki pages, shown from both sides, with the
// histories of both tickets, the mark in the ticket list and the section "Tickets" of a wiki page, against the in-memory backend
// that follows the contract.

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

function grant(backend, accounts, actions, { relations = ['read', 'write'] } = {}) {
  backend.state.groups.push({ id: `00000000-0000-4000-8000-0000000193${String(backend.state.groups.length).padStart(2, '0')}`,
    name: `Beziehungen ${actions.join(' ')}`, members: accounts.map((account) => account.id), actions: actions.map((action) => ({ action, projectId: null })),
    fields: relations.map((operation) => ({ resourceType: 'ticket', field: 'relations', projectId: null, operation, effect: 'allow' })) });
}

async function withApp({ prepare, as = ANNA, hash, locale = 'de-DE' }, body) {
  const backend = createBackend();
  const prepared = prepare?.(backend);
  const session = await open(browser, `${base()}${hash(backend, prepared)}`, { locale, setup: (context, page) => backend.install(context, page, { as }) });
  try {
    await session.page.waitForSelector('.shell main h1');
    await body(session.page, backend, prepared);
    assert.deepEqual(session.problems.filter((text) => !/Failed to load resource/.test(text)), [], 'no console warnings, errors or page errors');
  } finally {
    await session.context.close();
  }
}

const ticketHash = (backend, number) => `#/projects/${backend.project.id}/tickets/${number}`;
const firstTicket = (backend) => ticketHash(backend, 1);
const bodyOf = (request) => JSON.parse(request.body.toString('utf8'));
const lastWrite = (backend, pattern) => backend.state.requests.findLast((item) => item.method !== 'GET' && pattern.test(item.path));
const relationRights = ['project.read', 'ticket.read', 'ticket.edit', 'wiki.read'];

describe('relations of tickets', () => {
  test('a relation is created from the ticket page, shown on both tickets and removed from the other side', async () => {
    await withApp({ prepare: (backend) => grant(backend, [backend.anna], relationRights), hash: firstTicket, as: ANNA }, async (page, backend) => {
      const panel = page.getByTestId('ticket-relations');
      await panel.waitFor();
      await panel.getByText('Keine Beziehungen zu anderen Tickets.').waitFor();
      await panel.getByLabel('Art der Beziehung').selectOption({ label: 'Blockiert' });
      await panel.getByLabel('Ticket suchen').fill('Suche nach Tags');
      await panel.getByRole('button', { name: 'Suchen', exact: true }).click();
      await panel.getByRole('button', { name: 'PLAT-2 verknüpfen' }).click();
      const relation = panel.getByTestId('ticket-relation');
      await relation.waitFor();
      assert.equal(await relation.getAttribute('data-direction'), 'blocks');
      assert.equal(await relation.getAttribute('data-key'), 'PLAT-2');
      const written = lastWrite(backend, /\/relations\/projects\/.+\/tickets\/1$/);
      assert.deepEqual(bodyOf(written), { kind: 'blocks', ticketId: backend.state.tickets[1].id });
      assert.equal(written.ifMatch, null, 'a relation names no version');
      assert.equal(backend.state.tickets[0].version, 1, 'the version of the ticket stays');
      assert.equal(backend.state.tickets[1].version, 1, 'the version of the other ticket stays');
      // The history of this ticket names the new relation.
      await page.getByTestId('history').getByText('Beziehung „Blockiert“ zu PLAT-2 angelegt').waitFor();

      // The other side sees the same relation as "blocked by" and a mark of its own.
      await page.goto(`${base()}${ticketHash(backend, 2)}`);
      const other = page.getByTestId('ticket-relations');
      await other.getByTestId('ticket-relation').waitFor();
      assert.equal(await other.getByTestId('ticket-relation').getAttribute('data-direction'), 'blocked_by');
      await other.getByTestId('ticket-blocked').getByText('Blockiert durch ein offenes Ticket').waitFor();
      await page.getByTestId('history').getByText('Beziehung „Blockiert durch“ zu PLAT-1 angelegt').waitFor();

      // Removed from the other side: gone on both and in both histories.
      await other.getByRole('button', { name: 'Beziehung zu PLAT-1 lösen' }).click();
      await other.getByText('Keine Beziehungen zu anderen Tickets.').waitFor();
      assert.equal(backend.state.relations.items.length, 0);
      await page.getByTestId('history').getByText('Beziehung „Blockiert durch“ zu PLAT-1 gelöst').waitFor();
      await page.goto(`${base()}${ticketHash(backend, 1)}`);
      await page.getByTestId('ticket-relations').getByText('Keine Beziehungen zu anderen Tickets.').waitFor();
      await page.getByTestId('history').getByText('Beziehung „Blockiert“ zu PLAT-2 gelöst').waitFor();
    });
  });

  test('a cycle and a second original are refused with their own notice', async () => {
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], relationRights);
        const [first, second] = backend.state.tickets;
        backend.call(backend.anna, 'POST', `/relations/projects/${backend.project.id}/tickets/1`, { kind: 'blocks', ticketId: second.id });
        backend.call(backend.anna, 'POST', `/relations/projects/${backend.project.id}/tickets/1`, { kind: 'duplicate_of', ticketId: second.id });
        return first;
      },
      hash: firstTicket,
    }, async (page, backend) => {
      await page.goto(`${base()}${ticketHash(backend, 2)}`);
      const panel = page.getByTestId('ticket-relations');
      await panel.getByTestId('ticket-relation').first().waitFor();
      await panel.getByLabel('Art der Beziehung').selectOption({ label: 'Blockiert' });
      await panel.getByRole('button', { name: 'Suchen', exact: true }).click();
      await panel.getByRole('button', { name: 'PLAT-1 verknüpfen' }).click();
      await panel.getByText('Diese Beziehung würde einen Kreis bilden.').waitFor();
      await panel.getByLabel('Art der Beziehung').selectOption({ label: 'Duplikat von' });
      await panel.getByRole('button', { name: 'PLAT-1 verknüpfen' }).click();
      await panel.getByText('Diese Beziehung würde einen Kreis bilden.').waitFor();
      assert.equal(backend.state.relations.items.length, 2, 'nothing was added');
    });
  });

  test('without the write rule the relations are only read and without the read rule the panel is gone', async () => {
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], relationRights);
        grant(backend, [backend.ben], ['project.read', 'ticket.read'], { relations: ['read'] });
        backend.call(backend.anna, 'POST', `/relations/projects/${backend.project.id}/tickets/1`, { kind: 'related', ticketId: backend.state.tickets[1].id });
      },
      hash: firstTicket,
      as: BEN,
    }, async (page, backend) => {
      const panel = page.getByTestId('ticket-relations');
      await panel.getByTestId('ticket-relation').waitFor();
      assert.equal(await panel.getByTestId('ticket-relation-remove').count(), 0);
      assert.equal(await panel.getByTestId('ticket-relation-search').count(), 0);
      backend.state.groups.at(-1).fields = [];
      await page.reload();
      await page.getByTestId('history').waitFor();
      assert.equal(await page.getByTestId('ticket-relations').count(), 0, 'no read rule, no panel');
    });
  });

  test('a ticket the person may not read is neither listed nor counted', async () => {
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], relationRights);
        grant(backend, [backend.ben], ['project.read', 'ticket.read'], { relations: ['read'] });
        backend.call(backend.anna, 'POST', `/relations/projects/${backend.project.id}/tickets/1`, { kind: 'blocked_by', ticketId: backend.state.tickets[1].id });
        // The second ticket belongs to a project Ben is not a member of.
        backend.state.tickets[1].projectId = '00000000-0000-4000-8000-000000000193';
      },
      hash: firstTicket,
      as: BEN,
    }, async (page) => {
      const panel = page.getByTestId('ticket-relations');
      await panel.getByText('Keine Beziehungen zu anderen Tickets.').waitFor();
      assert.equal(await panel.getByTestId('ticket-blocked').count(), 0, 'a hidden blocker is not counted');
      assert.equal(await page.getByTestId('history').getByText(/Beziehung/).count(), 0, 'and the history does not name it');
    });
  });

  test('a wiki page is linked and unlinked, an archived page keeps the link with its mark and the page shows the ticket', async () => {
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], [...relationRights, 'wiki.edit', 'wiki.publish']);
        const doc = { type: 'doc', content: [{ type: 'paragraph', content: [{ type: 'text', text: 'Ablauf' }] }] };
        return { page: backend.addWikiPage(backend.anna, 'Betriebshandbuch', doc, { publish: true }) };
      },
      hash: firstTicket,
    }, async (page, backend, { page: wiki }) => {
      const panel = page.getByTestId('ticket-relations');
      await panel.getByTestId('ticket-page-link-form').waitFor();
      await panel.getByLabel('Wikiseite').selectOption({ label: 'Betriebshandbuch' });
      await panel.getByRole('button', { name: 'Seite verknüpfen' }).click();
      const link = panel.getByTestId('ticket-page-link');
      await link.waitFor();
      assert.equal(await link.getAttribute('data-available'), 'true');
      assert.match(await link.textContent(), /Betriebshandbuch/);
      assert.deepEqual(bodyOf(lastWrite(backend, /\/relations\/projects\/.+\/tickets\/1\/pages$/)), { pageId: wiki.id });
      await page.getByTestId('history').getByText('Wikiseite „Betriebshandbuch“ verknüpft').waitFor();

      // The page lists the ticket.
      await page.goto(`${base()}#/wiki/${backend.project.id}/${wiki.id}`);
      const tickets = page.getByTestId('wiki-tickets');
      await tickets.getByTestId('wiki-ticket').waitFor();
      assert.match(await tickets.getByTestId('wiki-ticket').textContent(), /PLAT-1/);

      // An archived page keeps the link and is marked.
      wiki.archived = true;
      await page.goto(`${base()}${ticketHash(backend, 1)}`);
      const archived = page.getByTestId('ticket-relations').getByTestId('ticket-page-link');
      await archived.waitFor();
      assert.equal(await archived.getAttribute('data-archived'), 'true');
      await archived.getByTestId('ticket-page-archived').waitFor();

      // Removing the link works for an archived page too.
      await archived.getByTestId('ticket-page-unlink').click();
      await page.getByTestId('ticket-relations').getByText('Keine Wikiseiten verknüpft.').waitFor();
      assert.equal(backend.state.relations.pages.length, 0);
    });
  });

  test('a page without wiki.read is shown as unavailable and without a title', async () => {
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.ben], ['project.read', 'ticket.read'], { relations: ['read'] });
        const doc = { type: 'doc', content: [{ type: 'paragraph' }] };
        const wiki = backend.addWikiPage(backend.anna, 'Interne Anleitung', doc, { publish: true });
        backend.state.relations.pages.push({ ticketId: backend.state.tickets[0].id, pageId: wiki.id, createdAt: '2026-12-29T08:00:00Z', createdBy: backend.anna.id });
      },
      hash: firstTicket,
      as: BEN,
    }, async (page) => {
      const link = page.getByTestId('ticket-relations').getByTestId('ticket-page-link');
      await link.waitFor();
      assert.equal(await link.getAttribute('data-available'), 'false');
      assert.equal(await link.textContent(), 'Seite nicht verfügbar');
    });
  });

  test('the list marks a ticket that has an open blocker', async () => {
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], relationRights);
        backend.call(backend.anna, 'POST', `/relations/projects/${backend.project.id}/tickets/1`, { kind: 'blocks', ticketId: backend.state.tickets[1].id });
      },
      hash: (backend) => `#/projects/${backend.project.id}/tickets`,
    }, async (page) => {
      const marks = page.getByTestId('ticket-blocked-mark');
      await marks.first().waitFor();
      assert.equal(await marks.count(), 1, 'only the blocked ticket carries the mark');
      assert.match(await page.getByRole('row', { name: /Suche nach Tags/ }).textContent(), /Blockiert/);
    });
  });
});
