import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { ANNA, createBackend } from './backend.mjs';
import { launch, open, startServer } from './support.mjs';

// TASK-182: the ticket page with the facts at the head, description across the full width, tabs and properties in two columns below it and a
// bar with the unsaved fields.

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

async function withTicket({ prepare = null, viewport = { width: 1280, height: 900 } } = {}, body) {
  const backend = createBackend();
  backend.group('Unternehmensverwaltung').fields.push(...['priority', 'customer', 'contact', 'mail']
    .map((field) => ({ resourceType: 'ticket', field, projectId: null, operation: 'read', effect: 'allow' })));
  backend.addCycle(backend.state.tickets[0], { number: 1, outcome: null,
    firstResponse: { state: 'running', dueAt: '2026-10-30T09:00:00Z', breachedAt: null },
    resolution: { state: 'running', dueAt: '2026-10-31T09:00:00Z', breachedAt: null } });
  prepare?.(backend);
  const session = await open(browser, `${base()}#/projects/${backend.project.id}/tickets/1`,
    { setup: (context, page) => backend.install(context, page, { as: ANNA }), viewport });
  try {
    await session.page.getByTestId('history').waitFor();
    await body(session.page, backend);
    assert.deepEqual(session.problems.filter((text) => !/Failed to load resource/.test(text)), [], 'no console warnings, errors or page errors');
  } finally {
    await session.context.close();
  }
}

const top = async (locator) => (await locator.boundingBox()).y;

describe('ticket page', () => {
  test('the head shows status, assignee, priority and the next deadline', async () => {
    await withTicket({}, async (page) => {
      const facts = page.getByRole('list', { name: 'Überblick' });
      await facts.locator('[data-fact=due]').waitFor();
      assert.match(await facts.locator('[data-fact=status]').innerText(), /Status\s*Neu/);
      assert.match(await facts.locator('[data-fact=assignee]').innerText(), /Zuständig\s*Niemand/);
      assert.match(await facts.locator('[data-fact=priority]').innerText(), /Priorität\s*Normal/);
      // The earliest running clock: the first response of 30 October, already past on the day the test runs or not.
      assert.match(await facts.locator('[data-fact=due]').innerText(), /30\.10\.2026/);
    });
  });

  test('the bar names the unsaved fields, keeps them across tabs and discards only after the question', async () => {
    await withTicket({}, async (page) => {
      assert.equal(await page.getByTestId('save-bar').count(), 0, 'nothing to save yet');
      await page.getByLabel('Status', { exact: true }).selectOption({ label: 'In Arbeit' });
      await page.getByLabel(/^Titel/).fill('Anmeldung genau prüfen');
      const bar = page.getByTestId('save-bar');
      await bar.getByText('Ungespeichert: Titel, Status').waitFor();
      // Another tab and back: the input is still there.
      await page.getByRole('tab', { name: 'Anhänge' }).click();
      await page.getByRole('region', { name: 'Anhänge' }).waitFor();
      await page.getByRole('tab', { name: 'Aktivität' }).click();
      assert.equal(await page.getByLabel(/^Titel/).inputValue(), 'Anmeldung genau prüfen');
      await bar.getByRole('button', { name: 'Verwerfen' }).click();
      const question = page.getByRole('dialog');
      await question.getByRole('button', { name: 'Abbrechen' }).click();
      await bar.getByRole('button', { name: 'Verwerfen' }).click();
      await question.getByRole('button', { name: 'Änderungen verwerfen' }).click();
      await bar.waitFor({ state: 'detached' });
      assert.equal(await page.getByLabel(/^Titel/).inputValue(), 'Anmeldung prüfen');
      assert.equal(await page.getByLabel('Status', { exact: true }).inputValue(), 'new');
    });
  });

  test('a field beside the description is saved with Enter and the button of the bar', async () => {
    await withTicket({}, async (page, backend) => {
      await page.getByLabel(/^Titel/).fill('Neuer Titel');
      await page.getByLabel(/^Titel/).press('Enter');
      await page.getByText('Gespeichert.').waitFor();
      await page.getByLabel('Status', { exact: true }).selectOption({ label: 'In Arbeit' });
      await page.getByTestId('save-bar').getByRole('button', { name: 'Änderungen speichern' }).click();
      await page.getByText('Gespeichert.').waitFor();
      const [first] = backend.state.tickets;
      assert.equal(first.values.title, 'Neuer Titel');
      assert.equal(first.values.status, 'in_progress');
    });
  });

  test('the tabs follow the arrow keys and leave out what the person may not see', async () => {
    await withTicket({}, async (page) => {
      const activity = page.getByRole('tab', { name: 'Aktivität' });
      await activity.focus();
      await page.keyboard.press('ArrowRight');
      assert.equal(await page.getByRole('tab', { name: 'Anhänge' }).getAttribute('aria-selected'), 'true');
      await page.keyboard.press('ArrowRight');
      assert.equal(await activity.getAttribute('aria-selected'), 'true', 'no time tab without a time right');
      assert.equal(await page.getByRole('tab', { name: 'Zeiten' }).count(), 0);
    });
  });

  test('title and description take the full width and the description grows with its text', async () => {
    await withTicket({}, async (page) => {
      const content = page.getByRole('region', { name: 'Inhalt' });
      const properties = page.getByRole('region', { name: 'Eigenschaften' });
      const whole = await page.locator('.ticket-layout').boundingBox();
      const own = await content.boundingBox();
      assert.ok(Math.abs(own.width - whole.width) < 1, `${own.width} of ${whole.width}`);
      assert.ok((await properties.boundingBox()).y > own.y + own.height - 1, 'the properties start below the content');
      const description = content.getByLabel('Beschreibung');
      const before = (await description.boundingBox()).height;
      await description.fill(Array.from({ length: 20 }, (_, index) => `Zeile ${index + 1} der Beschreibung`).join('\n'));
      const grown = (await description.boundingBox()).height;
      assert.ok(grown > before + 200, `${before} to ${grown}`);
      assert.equal(await description.evaluate((area) => area.scrollHeight - area.clientHeight), 0, 'no scrolling inside the field');
    });
  });

  test('on a phone description and conversation come before the properties', async () => {
    await withTicket({ viewport: { width: 390, height: 844 } }, async (page) => {
      const description = await top(page.getByRole('region', { name: 'Inhalt' }));
      const conversation = await top(page.getByTestId('ticket-helpdesk'));
      const properties = await top(page.getByRole('region', { name: 'Eigenschaften' }));
      assert.ok(description < conversation && conversation < properties, `${description} ${conversation} ${properties}`);
      assert.equal(await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth), 0);
    });
  });
});
