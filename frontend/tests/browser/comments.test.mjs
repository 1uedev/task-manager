import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { ANNA, BEN, createBackend } from './backend.mjs';
import { launch, open, startServer } from './support.mjs';

// TASK-192: the internal notes of a ticket in the interface, against the in-memory backend that follows the contract: the audience
// shown before saving, adding, changing and retracting, the versions of a note, the entries without text in the history and the rights.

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

async function withTicket(as, body, { prepare } = {}) {
  const backend = createBackend();
  prepare?.(backend);
  const session = await open(browser, `${base()}#/projects/${backend.project.id}/tickets/1`,
    { locale: 'de-DE', setup: (context, page) => backend.install(context, page, { as }) });
  try {
    await session.page.waitForSelector('.shell main h1');
    await session.page.getByTestId('history').waitFor();
    await body(session.page, backend);
    assert.deepEqual(session.problems.filter((text) => !/Failed to load resource/.test(text)), [], 'no console warnings, errors or page errors');
  } finally {
    await session.context.close();
  }
}

const showNotes = (page) => page.getByRole('tab', { name: 'Interne Notizen', exact: true }).click();
const notes = (page) => page.getByTestId('ticket-notes');

// A note of someone else, as the server would hold it.
const foreignNote = (backend, text = 'Rückruf vereinbart, Kunde meldet sich morgen.') => {
  const at = '2026-12-01T08:00:00Z';
  backend.state.comments.push({ id: 'aaaaaaaa-0000-4000-8000-000000000001', ticket: backend.state.tickets[0].id, authorId: backend.ben.id, body: text, createdAt: at, updatedAt: at,
    retractedAt: null, retractedBy: null, version: 1, revisions: [{ revision: 1, kind: 'created', occurredAt: at, actorId: backend.ben.id, body: text }] });
};
const grantBenNotes = (backend) => {
  const group = backend.group('Lesen');
  group.fields.push({ resourceType: 'ticket', field: 'comments', projectId: null, operation: 'read', effect: 'allow' });
};

describe('internal notes of a ticket', () => {
  test('a note is added with the audience shown before saving, listed, and recorded in the history without its text', async () => {
    await withTicket(ANNA, async (page, backend) => {
      await showNotes(page);
      const section = notes(page);
      await section.getByText('Noch keine interne Notiz.').waitFor();
      assert.match(await section.getByTestId('notes-audience').textContent(), /Kunden und Portalkonten sehen diese Notizen nie/);
      assert.match(await section.getByTestId('note-form').textContent(), /nur für Mitarbeitende sichtbar/, 'the audience stands at the field before saving');
      const version = backend.state.tickets[0].version;
      await section.getByLabel('Neue interne Notiz').fill('Kunde ruft zurück.\nZweite Zeile.');
      await section.getByTestId('note-add').click();
      await section.getByText('Die Notiz wurde gespeichert.').waitFor();
      const note = section.getByTestId('note');
      assert.match(await note.textContent(), /Anna Admin/);
      assert.equal(await note.getByTestId('note-body').textContent(), 'Kunde ruft zurück.\nZweite Zeile.');
      assert.equal(await section.getByLabel('Neue interne Notiz').inputValue(), '', 'the field is empty after saving');

      const write = backend.writes().find((request) => request.method === 'POST' && request.path.endsWith('/comments'));
      assert.equal(write.csrf, 'csrf-token-for-browser-tests-0001');
      assert.deepEqual(JSON.parse(write.body.toString('utf8')), { body: 'Kunde ruft zurück.\nZweite Zeile.' });
      assert.equal(backend.state.tickets[0].version, version, 'the version of the ticket stays');

      await page.getByRole('tab', { name: 'Aktivität', exact: true }).click();
      await page.getByText('Interne Notiz hinzugefügt').waitFor();
      assert.doesNotMatch(await page.getByTestId('history').textContent(), /Kunde ruft zurück/, 'the history never carries the text');
    });
  });

  test('an empty note is refused in the form and sends nothing', async () => {
    await withTicket(ANNA, async (page, backend) => {
      await showNotes(page);
      const section = notes(page);
      await section.getByLabel('Neue interne Notiz').fill('   ');
      await section.getByTestId('note-add').click();
      await section.getByText(/Bitte einen Text eingeben/).waitFor();
      assert.equal(backend.writes().filter((request) => request.path.endsWith('/comments')).length, 0);
    });
  });

  test('the own note is changed with its version, shows as edited and keeps both versions', async () => {
    await withTicket(ANNA, async (page, backend) => {
      await showNotes(page);
      const section = notes(page);
      await section.getByLabel('Neue interne Notiz').fill('Erste Fassung');
      await section.getByTestId('note-add').click();
      await section.getByTestId('note-edit').click();
      await section.getByLabel('Notiz ändern').fill('Zweite Fassung');
      await section.getByTestId('note-save').click();
      await section.getByText('Die Notiz wurde geändert.').waitFor();
      await section.getByTestId('note-edited').waitFor();
      assert.equal(await section.getByTestId('note-body').textContent(), 'Zweite Fassung');
      const write = backend.writes().find((request) => request.method === 'PUT');
      assert.equal(write.ifMatch, '"1"', 'the change carries the version it saw');
      await section.getByTestId('note-versions').click();
      const versions = section.getByTestId('note-revision');
      await versions.nth(1).waitFor();
      assert.match(await versions.nth(0).textContent(), /Fassung 1, angelegt.*Erste Fassung/s);
      assert.match(await versions.nth(1).textContent(), /Fassung 2, geändert.*Zweite Fassung/s);
      await page.getByRole('tab', { name: 'Aktivität', exact: true }).click();
      await page.getByText('Interne Notiz geändert').waitFor();
    });
  });

  test('an unchanged text saves nothing', async () => {
    await withTicket(ANNA, async (page, backend) => {
      await showNotes(page);
      const section = notes(page);
      await section.getByLabel('Neue interne Notiz').fill('Gleich');
      await section.getByTestId('note-add').click();
      await section.getByTestId('note-edit').click();
      await section.getByTestId('note-save').click();
      await section.getByText('Der Text ist unverändert, es wurde nichts gespeichert.').waitFor();
      assert.equal(backend.writes().filter((request) => request.method === 'PUT').length, 0);
    });
  });

  test('retracting asks first, hides the text and keeps the versions for the readers', async () => {
    await withTicket(ANNA, async (page, backend) => {
      await showNotes(page);
      const section = notes(page);
      await section.getByLabel('Neue interne Notiz').fill('Vertraulicher Hinweis');
      await section.getByTestId('note-add').click();
      await section.getByTestId('note-retract').click();
      await section.getByTestId('note-retract-ask').waitFor();
      // The question says plainly that the text stays readable in the versions and cannot be deleted.
      assert.match(await section.getByTestId('note-retract-ask').textContent(), /unter „Fassungen anzeigen“ lesen.*nicht löschen/);
      assert.equal(backend.writes().filter((request) => request.path.endsWith('/retract')).length, 0, 'nothing is sent before the confirmation');
      await section.getByTestId('note-retract-confirm').click();
      await section.getByText('Die Notiz wurde zurückgezogen.').waitFor();
      await section.getByTestId('note-retracted-text').waitFor();
      assert.match(await section.getByTestId('note-retracted-text').textContent(), /in den Fassungen aber weiter lesbar/);
      assert.doesNotMatch(await section.getByTestId('note').textContent(), /Vertraulicher Hinweis/, 'the list shows no text of a retracted note');
      assert.equal(await section.getByTestId('note-edit').count(), 0, 'a retracted note is not changed any more');
      await section.getByTestId('note-versions').click();
      await section.getByTestId('note-revision').nth(1).waitFor();
      assert.match(await section.getByTestId('note-revisions').textContent(), /Vertraulicher Hinweis/);
      await page.getByRole('tab', { name: 'Aktivität', exact: true }).click();
      await page.getByText('Interne Notiz zurückgezogen').waitFor();
    });
  });

  test('a note of someone else is shown without change or retract', async () => {
    await withTicket(ANNA, async (page) => {
      await showNotes(page);
      const section = notes(page);
      await section.getByText('Rückruf vereinbart, Kunde meldet sich morgen.').waitFor();
      assert.match(await section.getByTestId('note').textContent(), /Ben Leser/);
      assert.equal(await section.getByTestId('note-edit').count(), 0);
      assert.equal(await section.getByTestId('note-retract').count(), 0);
    }, { prepare: (backend) => foreignNote(backend) });
  });

  test('a change against a note that moved on keeps the typed text and explains the conflict', async () => {
    await withTicket(ANNA, async (page, backend) => {
      await showNotes(page);
      const section = notes(page);
      await section.getByLabel('Neue interne Notiz').fill('Original');
      await section.getByTestId('note-add').click();
      await section.getByTestId('note-edit').click();
      await section.getByLabel('Notiz ändern').fill('Mein Entwurf');
      backend.state.comments[0].version += 1;
      await section.getByTestId('note-save').click();
      await section.getByText(/Die Notiz wurde inzwischen geändert/).waitFor();
      assert.equal(await section.getByLabel('Notiz ändern').inputValue(), 'Mein Entwurf', 'the typed text stays');
    });
  });

  test('without the read rule of the field the section does not exist', async () => {
    await withTicket(BEN, async (page) => {
      await page.getByRole('tab', { name: 'Aktivität', exact: true }).waitFor();
      await page.waitForTimeout(300);
      assert.equal(await page.getByRole('tab', { name: 'Interne Notizen', exact: true }).count(), 0);
    }, { prepare: (backend) => foreignNote(backend) });
  });

  test('a reader without the right to write sees the notes but no form and no buttons', async () => {
    await withTicket(BEN, async (page) => {
      await showNotes(page);
      const section = notes(page);
      await section.getByText('Rückruf vereinbart, Kunde meldet sich morgen.').waitFor();
      assert.equal(await section.getByTestId('note-form').count(), 0);
      assert.equal(await section.getByTestId('note-edit').count(), 0);
    }, { prepare: (backend) => {
      foreignNote(backend);
      grantBenNotes(backend);
    } });
  });
});
