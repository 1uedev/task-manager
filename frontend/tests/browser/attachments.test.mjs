import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { ANNA, BEN, createBackend } from './backend.mjs';
import { launch, open, startServer } from './support.mjs';

// TASK-051: the attachments of a ticket in the interface, against the in-memory backend that follows the contract: upload by
// file choice and by drop, the refusals with their reasons, download as a file, removal after a confirmation, the entries in
// the history and the rights of the field `attachments`.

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

async function withTicket(as, body, { prepare, locale = 'de-DE' } = {}) {
  const backend = createBackend();
  prepare?.(backend);
  const session = await open(browser, `${base()}#/projects/${backend.project.id}/tickets/1`,
    { locale, setup: (context, page) => backend.install(context, page, { as }) });
  try {
    await session.page.waitForSelector('.shell main h1');
    await session.page.getByTestId('history').waitFor();
    await body(session.page, backend);
    assert.deepEqual(session.problems.filter((text) => !/Failed to load resource/.test(text)), [], 'no console warnings, errors or page errors');
  } finally {
    await session.context.close();
  }
}

const showTab = (page, name) => page.getByRole('tab', { name, exact: true }).click();

const file = (name, text) => ({ name, mimeType: 'application/octet-stream', buffer: Buffer.from(text) });

describe('attachments of a ticket', () => {
  test('a file is attached by choosing it, listed, downloaded as a file and recorded in the history', async () => {
    await withTicket(ANNA, async (page, backend) => {
      await showTab(page, 'Anhänge');
      const section = page.getByRole('region', { name: 'Anhänge' });
      await section.getByText('Dieses Ticket hat keine Anhänge.').waitFor();
      await section.getByTestId('attachment-file').setInputFiles(file('Bericht Q3.txt', 'Inhalt des Berichts'));
      await section.getByText('Bericht Q3.txt angehängt.').waitFor();
      const item = section.getByTestId('ticket-attachments').getByRole('listitem');
      await item.getByRole('link', { name: 'Anhang Bericht Q3.txt herunterladen' }).waitFor();
      assert.match(await item.textContent(), /19 B/);
      assert.match(await item.textContent(), /Anna Admin/);

      const upload = backend.writes().find((request) => request.method === 'POST' && request.path.endsWith('/attachments'));
      assert.equal(upload.csrf, 'csrf-token-for-browser-tests-0001', 'the change carries the CSRF token');
      assert.equal(upload.type, 'application/octet-stream');
      assert.equal(upload.body.toString('utf8'), 'Inhalt des Berichts', 'the file is the raw body of the request');

      const [download] = await Promise.all([
        page.waitForEvent('download'),
        item.getByRole('link', { name: 'Anhang Bericht Q3.txt herunterladen' }).click(),
      ]);
      assert.equal(download.suggestedFilename(), 'Bericht Q3.txt');

      await showTab(page, 'Aktivität');
      await page.getByTestId('history').getByText('Anhang Bericht Q3.txt hinzugefügt (19 B)').waitFor();
    });
  });

  test('a dropped file is uploaded and the drop zone is keyboard reachable through its button', async () => {
    await withTicket(ANNA, async (page, backend) => {
      await showTab(page, 'Anhänge');
      const section = page.getByRole('region', { name: 'Anhänge' });
      await section.getByRole('button', { name: 'Datei auswählen' }).waitFor();
      await section.getByRole('button', { name: 'Datei auswählen' }).focus();
      assert.equal(await page.evaluate(() => document.activeElement?.textContent), 'Datei auswählen');
      const data = await page.evaluateHandle(() => {
        const transfer = new DataTransfer();
        transfer.items.add(new File(['abc'], 'gezogen.txt', { type: 'text/plain' }));
        return transfer;
      });
      await section.getByTestId('attachment-dropzone').dispatchEvent('drop', { dataTransfer: data });
      await section.getByText('gezogen.txt angehängt.').waitFor();
      assert.equal(backend.state.attachments.length, 1);
    });
  });

  test('refused files show their reason and leave nothing behind', async () => {
    await withTicket(ANNA, async (page, backend) => {
      await showTab(page, 'Anhänge');
      const section = page.getByRole('region', { name: 'Anhänge' });
      const input = section.getByTestId('attachment-file');
      await input.setInputFiles(file('zu gross.bin', 'x'.repeat(1001)));
      await section.getByText('zu gross.bin: Die Datei ist zu groß.').waitFor();
      await input.setInputFiles(file('programm.exe', 'abc'));
      await section.getByText(/programm\.exe: Dieser Dateityp ist nicht erlaubt/).waitFor();
      await input.setInputFiles(file('leer.txt', ''));
      await section.getByText('leer.txt: Die Datei ist leer.').waitFor();
      assert.equal(backend.state.attachments.length, 0);
      await section.getByText('Dieses Ticket hat keine Anhänge.').waitFor();
    });
  });

  test('a full file store (507) is explained and nothing is shown as attached', async () => {
    await withTicket(ANNA, async (page, backend) => {
      await showTab(page, 'Anhänge');
      const section = page.getByRole('region', { name: 'Anhänge' });
      backend.state.storageFull = true;
      await section.getByTestId('attachment-file').setInputFiles(file('Bericht.txt', 'abc'));
      await section.getByText('Bericht.txt: Der Dateispeicher ist voll.', { exact: false }).waitFor();
      assert.equal(backend.state.attachments.length, 0, 'no false success');
      await section.getByText('Dieses Ticket hat keine Anhänge.').waitFor();
      // The same file goes through again once there is room.
      backend.state.storageFull = false;
      await section.getByTestId('attachment-file').setInputFiles(file('Bericht.txt', 'abc'));
      await section.getByText('Bericht.txt angehängt.').waitFor();
    });
  });

  test('removal asks first, hides the attachment and is recorded in the history', async () => {
    await withTicket(ANNA, async (page, backend) => {
      await showTab(page, 'Anhänge');
      const section = page.getByRole('region', { name: 'Anhänge' });
      await section.getByTestId('attachment-file').setInputFiles(file('alt.txt', 'alt'));
      await section.getByRole('button', { name: 'Anhang alt.txt entfernen' }).click();
      await section.getByRole('group', { name: 'Anhang alt.txt entfernen?' }).getByRole('button', { name: 'Abbrechen' }).click();
      assert.equal(backend.state.attachments[0].removed, false, 'cancelling removes nothing');
      await section.getByRole('button', { name: 'Anhang alt.txt entfernen' }).click();
      await section.getByRole('group', { name: 'Anhang alt.txt entfernen?' }).getByRole('button', { name: 'Entfernen' }).click();
      await section.getByText('alt.txt entfernt.').waitFor();
      await section.getByText('Dieses Ticket hat keine Anhänge.').waitFor();
      assert.equal(backend.state.attachments[0].removed, true);
      await showTab(page, 'Aktivität');
      await page.getByTestId('history').getByText('Anhang alt.txt entfernt').waitFor();
    });
  });

  test('a reader sees and downloads attachments but cannot change them', async () => {
    await withTicket(BEN, async (page) => {
      await showTab(page, 'Anhänge');
      const section = page.getByRole('region', { name: 'Anhänge' });
      await section.getByRole('link', { name: 'Anhang Protokoll.txt herunterladen' }).waitFor();
      assert.equal(await section.getByTestId('attachment-dropzone').count(), 0, 'no way to add');
      assert.equal(await section.getByRole('button', { name: /entfernen/ }).count(), 0, 'no way to remove');
    }, {
      prepare: (backend) => backend.state.attachments.push({ id: '10000000-0000-4000-8000-000000000001', ticket: backend.state.tickets[0].id, name: 'Protokoll.txt', size: 10,
        sha256: 'a'.repeat(64), uploadedAt: '2026-10-21T08:00:00Z', uploadedBy: backend.anna.id, content: Buffer.from('0123456789'), removed: false }),
    });
  });

  test('without the read rule for attachments the section and its history entries are not shown', async () => {
    await withTicket(BEN, async (page, backend) => {
      assert.equal(await page.getByRole('region', { name: 'Anhänge' }).count(), 0);
      await page.getByRole('tab', { name: 'Anhänge' }).waitFor({ state: 'detached' });
      assert.equal(await page.getByTestId('history').getByText(/Anhang/).count(), 0);
      assert.ok(backend.state.requests.some((request) => request.path.endsWith('/attachments') && request.method === 'GET'), 'the interface asked and was refused');
    }, {
      prepare: (backend) => {
        backend.group('Lesen').fields = backend.group('Lesen').fields.filter((rule) => rule.field !== 'attachments');
      },
    });
  });

  // Review F1 of TASK-051: the interface offers exactly what the server allows, whatever the other fields say.
  test('the write rule for attachments alone decides whether files can be added and removed', async () => {
    const stored = (backend) => backend.state.attachments.push({ id: '10000000-0000-4000-8000-000000000002', ticket: backend.state.tickets[0].id, name: 'Beleg.txt', size: 5,
      sha256: 'a'.repeat(64), uploadedAt: '2026-10-21T08:00:00Z', uploadedBy: backend.anna.id, content: Buffer.from('Beleg'), removed: false });
    // Ben may change nothing but the attachments.
    await withTicket(BEN, async (page) => {
      await showTab(page, 'Anhänge');
      const section = page.getByRole('region', { name: 'Anhänge' });
      await section.getByTestId('attachment-dropzone').waitFor();
      await section.getByRole('button', { name: 'Anhang Beleg.txt entfernen' }).waitFor();
      await section.getByTestId('attachment-file').setInputFiles(file('Quittung.txt', 'Quittung'));
      await section.getByText('Quittung.txt angehängt.').waitFor();
    }, {
      prepare: (backend) => {
        stored(backend);
        backend.group('Lesen').actions.push({ action: 'ticket.edit', projectId: null });
        backend.group('Lesen').fields.push({ resourceType: 'ticket', field: 'attachments', projectId: null, operation: 'write', effect: 'allow' });
      },
    });
    // Anna may change every other field, but not the attachments.
    await withTicket(ANNA, async (page, backend) => {
      await showTab(page, 'Anhänge');
      const section = page.getByRole('region', { name: 'Anhänge' });
      await section.getByRole('link', { name: 'Anhang Beleg.txt herunterladen' }).waitFor();
      assert.equal(await section.getByTestId('attachment-dropzone').count(), 0, 'no way to add');
      assert.equal(await section.getByRole('button', { name: /entfernen/ }).count(), 0, 'no way to remove');
      assert.ok(!backend.writes().some((request) => request.path.includes('/attachments')));
    }, {
      prepare: (backend) => {
        stored(backend);
        const admin = backend.group('Unternehmensverwaltung');
        admin.fields = admin.fields.filter((rule) => !(rule.field === 'attachments' && rule.operation === 'write'));
      },
    });
  });

  // Review F3 of TASK-051: every file is tried and the notice names the result of each.
  test('several files are all tried and summed up', async () => {
    await withTicket(ANNA, async (page, backend) => {
      await showTab(page, 'Anhänge');
      const section = page.getByRole('region', { name: 'Anhänge' });
      await section.getByTestId('attachment-file').setInputFiles([file('eins.txt', 'eins'), file('zwei.exe', 'zwei'), file('drei.txt', 'drei')]);
      await section.getByText(/^2 von 3 Dateien angehängt \(eins\.txt, drei\.txt\)\. zwei\.exe: Dieser Dateityp ist nicht erlaubt/).waitFor();
      assert.deepEqual(backend.state.attachments.map((entry) => entry.name), ['eins.txt', 'drei.txt']);
      // The list is read again after the notice; wait for it instead of counting the moment the notice appears.
      await section.getByTestId('ticket-attachments').getByRole('listitem').nth(1).waitFor();
      assert.equal(await section.getByTestId('ticket-attachments').getByRole('listitem').count(), 2);
    });
  });

  // Review F4 of TASK-051: a download that cannot succeed is explained, not cancelled without a word.
  test('a download of a lost file is explained and the limit shown is the one of the server', async () => {
    await withTicket(ANNA, async (page) => {
      await showTab(page, 'Anhänge');
      const section = page.getByRole('region', { name: 'Anhänge' });
      await section.getByText('Höchstens 1 kB je Datei. Programme und Skripte werden abgelehnt.').waitFor();
      let downloads = 0;
      page.on('download', () => { downloads += 1; });
      await section.getByRole('link', { name: 'Anhang Verloren.txt herunterladen' }).click();
      await section.getByText('Verloren.txt: Dieser Anhang ist nicht mehr vorhanden.').waitFor();
      assert.equal(downloads, 0);
    }, {
      prepare: (backend) => backend.state.attachments.push({ id: '10000000-0000-4000-8000-000000000003', ticket: backend.state.tickets[0].id, name: 'Verloren.txt', size: 5,
        sha256: 'a'.repeat(64), uploadedAt: '2026-10-21T08:00:00Z', uploadedBy: backend.anna.id, content: null, removed: false }),
    });
  });

  // Holger's decision of 27 October 2026: documents with macros stay allowed, with a warning in the list.
  test('a document that may carry macros is attached with a warning, other files without', async () => {
    await withTicket(ANNA, async (page) => {
      await showTab(page, 'Anhänge');
      const section = page.getByRole('region', { name: 'Anhänge' });
      await section.getByTestId('attachment-file').setInputFiles([file('Kalkulation.XLSM', 'x'), file('Bericht.txt', 'y')]);
      await section.getByText(/^2 von 2 Dateien angehängt/).waitFor();
      const items = section.getByTestId('ticket-attachments').getByRole('listitem');
      await items.filter({ hasText: 'Kalkulation.XLSM' }).getByText('Kann Makros enthalten. Nur öffnen, wenn Sie der Quelle vertrauen, und Makros nicht ohne Grund aktivieren.').waitFor();
      assert.equal(await items.filter({ hasText: 'Bericht.txt' }).getByTestId('attachment-macro-warning').count(), 0);
      assert.equal(await section.getByTestId('attachment-macro-warning').count(), 1);
    });
  });

  test('English texts', async () => {
    await withTicket(ANNA, async (page) => {
      await showTab(page, 'Attachments');
      const section = page.getByRole('region', { name: 'Attachments' });
      await section.getByText('This ticket has no attachments.').waitFor();
      await section.getByTestId('attachment-file').setInputFiles(file('run.exe', 'abc'));
      await section.getByText(/run\.exe: This file type is not allowed/).waitFor();
    }, { locale: 'en-GB' });
  });
});
