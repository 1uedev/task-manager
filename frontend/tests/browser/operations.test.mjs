import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { ANNA, BEN, createBackend, operationsReport } from './backend.mjs';
import { launch, open, openAdmin, startServer } from './support.mjs';

// TASK-133: the page "Betrieb" against the in-memory backend that follows the contract. Only a holder of operations.read sees
// the entry and the page; the page shows levels in words, the file store with its limits, the backup age and the mailboxes.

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

function withRight(backend) {
  backend.state.groups.push({ id: '00000000-0000-4000-8000-0000000fffff', name: 'Betrieb', members: [backend.anna.id], actions: [{ action: 'operations.read', projectId: null }], fields: [] });
}

async function withApp({ prepare = withRight, as = ANNA, locale = 'de-DE', hash = '#/operations', report = null } = {}, body) {
  const backend = createBackend();
  prepare?.(backend);
  if (report !== null) backend.state.operations = report;
  const session = await open(browser, `${base()}${hash}`, { locale, setup: (context, page) => backend.install(context, page, { as }) });
  try {
    await session.page.waitForSelector('.shell main h1');
    await body(session.page, backend);
    assert.deepEqual(session.problems.filter((text) => !/Failed to load resource/.test(text)), [], 'no console warnings, errors or page errors');
  } finally {
    await session.context.close();
  }
}

describe('operations state', () => {
  test('without operations.read there is no entry, no request and the page refuses', async () => {
    await withApp({ prepare: null }, async (page, backend) => {
      await openAdmin(page);
      assert.equal(await page.getByRole('navigation').getByRole('link', { name: 'Betrieb' }).count(), 0);
      await page.getByText('Sie haben für diese Aktion keine Berechtigung.').first().waitFor();
      assert.equal(backend.state.requests.filter((request) => request.path.startsWith('/api/v1/operations')).length, 0, 'the page asks nothing it may not');
    });
    await withApp({ prepare: null, as: BEN, hash: '#/start' }, async (page) => {
      await openAdmin(page);
      assert.equal(await page.getByRole('navigation').getByRole('link', { name: 'Betrieb' }).count(), 0);
    });
  });

  test('a holder sees the entry and every section of a healthy installation', async () => {
    await withApp({}, async (page) => {
      await openAdmin(page);
      await page.getByRole('navigation').getByRole('link', { name: 'Betrieb' }).waitFor();
      const status = page.getByTestId('operations-status');
      await status.getByText('Alles in Ordnung.').waitFor();
      assert.equal(await status.getAttribute('data-level'), 'ok');
      assert.match(await page.getByTestId('operations-version').innerText(), /Version 0\.1\.0[\s\S]*Datenbankschema 0074/);
      assert.match(await page.getByTestId('operations-database').innerText(), /In Ordnung[\s\S]*Die Datenbank antwortet\./);
      const files = await page.getByTestId('operations-files').innerText();
      assert.match(files, /40 Prozent belegt, 40 GB belegt, 60 GB frei\./);
      assert.match(files, /Warnung ab 70 Prozent, kritisch ab 85 Prozent\. Ab 90 Prozent nimmt die Anwendung keine neuen Dateien an\./);
      assert.equal(await page.getByTestId('operations-files-refused').count(), 0);
      assert.match(await page.getByTestId('operations-jobs').innerText(), /0 warten, 1 laufen\.[\s\S]*Aktive Ausführer: 2/);
      assert.match(await page.getByTestId('operations-replies').innerText(), /0 in Arbeit, 0 gescheitert, 0 mit unklarem Ausgang\./);
      const backup = await page.getByTestId('operations-backup').innerText();
      assert.match(backup, /15 Minuten alt/);
      assert.match(backup, /Punkt 20261218T094500Z/);
      assert.match(backup, /Warnung ab 30 Minuten, kritisch ab 45 Minuten/);
      assert.match(await page.getByTestId('operations-mailbox-table').innerText(), /Support[\s\S]*In Ordnung/);
      assert.match(await page.getByTestId('operations-monitoring').innerText(), /ist eingerichtet/);
    });
  });

  test('levels are written out and the sections show what is wrong', async () => {
    const report = operationsReport({
      status: 'critical',
      fileStore: { status: 'critical', readable: true, percentUsed: 92, usedBytes: 92_000_000_000, availableBytes: 8_000_000_000, refuseFromPercent: 90, warningFromPercent: 70, criticalFromPercent: 85 },
      jobs: { status: 'critical', queued: 3, running: 0, failedRecently: 2, failedRetained: 5, oldestDueSeconds: 1800, activeWorkers: 0, backlog: true },
      mailReplies: { status: 'warning', pending: 1, failed: 1, uncertain: 2 },
      mailboxes: { status: 'warning', total: 2, enabled: 2, stale: 1, items: [
        { name: 'Support', enabled: true, status: 'warning', polledAt: '2026-12-18T09:50:00Z', errorCode: 'helpdesk.imap_login_failed' },
        { name: 'Alt', enabled: false, status: 'ok' }] },
      backup: { status: 'critical', reported: true, point: '20261218T090000Z', databaseTime: '2026-12-18T09:00:00Z', reportedAt: '2026-12-18T09:01:00Z', ageSeconds: 3600, warningAfterSeconds: 1800, criticalAfterSeconds: 2700 },
      monitoringConfigured: false,
    });
    await withApp({ report }, async (page) => {
      const status = page.getByTestId('operations-status');
      await status.getByText('Kritischer Zustand', { exact: false }).waitFor();
      assert.equal(await status.getAttribute('data-level'), 'critical');
      const files = page.getByTestId('operations-files');
      assert.match(await files.innerText(), /Kritisch[\s\S]*92 Prozent belegt/);
      await page.getByTestId('operations-files-refused').getByText('Neue Uploads werden zurzeit abgewiesen').waitFor();
      const jobs = await page.getByTestId('operations-jobs').innerText();
      assert.match(jobs, /Kritisch/);
      assert.match(jobs, /2 in den letzten 24 Stunden, 5 noch aufbewahrt/);
      assert.match(jobs, /Rückstau/);
      assert.match(jobs, /seit 30 Minuten/);
      const replies = await page.getByTestId('operations-replies').innerText();
      assert.match(replies, /Warnung[\s\S]*1 in Arbeit, 1 gescheitert, 2 mit unklarem Ausgang\./);
      assert.match(replies, /Gescheiterte und unsichere Antworten/);
      assert.match(await page.getByTestId('operations-backup').innerText(), /Kritisch[\s\S]*60 Minuten alt/);
      const rows = await page.getByTestId('operations-mailbox-table').locator('tbody tr').allInnerTexts();
      assert.match(rows[0], /Support[\s\S]*Warnung[\s\S]*Noch keiner[\s\S]*helpdesk\.imap_login_failed/);
      assert.match(rows[1], /Alt[\s\S]*Ausgeschaltet/);
      assert.match(await page.getByTestId('operations-monitoring').innerText(), /ist aus/);
    });
  });

  test('without a reported backup point and without a database the page says so', async () => {
    await withApp({ report: operationsReport({ status: 'warning', backup: { status: 'warning', reported: false, warningAfterSeconds: 1800, criticalAfterSeconds: 2700 } }) }, async (page) => {
      await page.getByTestId('operations-backup').getByText('noch keinen Punkt gemeldet', { exact: false }).waitFor();
      assert.match(await page.getByTestId('operations-backup').innerText(), /Warnung/);
    });
    const down = { status: 'critical', checkedAt: '2026-12-18T10:00:00Z', version: '0.1.0', database: { status: 'critical' },
      fileStore: operationsReport().fileStore };
    await withApp({ report: down }, async (page) => {
      await page.getByTestId('operations-database').getByText('Die Datenbank antwortet nicht', { exact: false }).waitFor();
      assert.equal(await page.getByText('Nicht lesbar, weil die Datenbank nicht antwortet.').count(), 4, 'jobs, replies, mailboxes and backup');
      await page.getByText('Das Datenbankschema ist nicht lesbar.').waitFor();
    });
  });

  test('the English page names the same facts', async () => {
    await withApp({ locale: 'en-US' }, async (page) => {
      await page.getByTestId('operations-status').getByText('Everything is fine.').waitFor();
      assert.match(await page.getByTestId('operations-files').innerText(), /40 percent used/);
      assert.match(await page.getByTestId('operations-backup').innerText(), /15 minutes old/);
      await openAdmin(page);
      assert.equal(await page.getByRole('navigation').getByRole('link', { name: 'Operations' }).count(), 1);
    });
  });

  test('refresh asks again and shows the newer state', async () => {
    await withApp({}, async (page, backend) => {
      await page.getByTestId('operations-status').getByText('Alles in Ordnung.').waitFor();
      backend.state.operations = operationsReport({ status: 'warning', mailReplies: { status: 'warning', pending: 0, failed: 1, uncertain: 0 } });
      await page.getByRole('button', { name: 'Aktualisieren' }).click();
      await page.getByTestId('operations-status').getByText('Es gibt Warnungen.', { exact: false }).waitFor();
      assert.equal(backend.state.requests.filter((request) => request.path === '/api/v1/operations/overview').length, 2);
    });
  });
});
