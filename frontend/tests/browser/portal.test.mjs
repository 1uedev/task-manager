import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { ANNA, createBackend, newTag } from './backend.mjs';
import { launch, open, startServer } from './support.mjs';

// TASK-075: portal accounts in the account administration and the reading view of a portal account, against the in-memory
// backend that follows the contract. The rules themselves are tested against the real backend (PortalAccountsApiTest).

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
const NORDWERK = '00000000-0000-4000-8000-00000000c001';
const SUEDTECHNIK = '00000000-0000-4000-8000-00000000c003';

function withCustomers(backend) {
  const stamp = { version: 1, createdAt: '2026-11-02T08:00:00Z', createdBy: backend.anna.id, updatedAt: '2026-11-02T08:00:00Z', updatedBy: backend.anna.id };
  backend.state.helpdesk.customers.push({ id: NORDWERK, name: 'Nordwerk', projects: [backend.project.id], ...stamp });
  backend.state.helpdesk.customers.push({ id: SUEDTECHNIK, name: 'Südtechnik', projects: [backend.project.id], ...stamp });
  backend.state.helpdesk.contacts.push({ id: '00000000-0000-4000-8000-00000000c002', customerId: NORDWERK, name: 'Lea Lang', addresses: ['lea@nordwerk.example'], ...stamp });
  const [first, second] = backend.state.tickets;
  backend.state.helpdesk.ticketCustomers.set(first.id, { customerId: NORDWERK, contactId: null });
  backend.state.helpdesk.ticketCustomers.set(second.id, { customerId: SUEDTECHNIK, contactId: null });
}

async function session(backend, as, hash) {
  return open(browser, `${base()}${hash}`, { locale: 'de-DE', setup: (context, page) => backend.install(context, page, { as }) });
}

// The heading of a page is there before its lists (each has a read of its own), so a test waits for what it reads. Where it
// expects that something is absent there is nothing to wait for: this waits for the answer of that read and two frames of the page.
async function afterRead(page, pathEnd, action) {
  const answer = page.waitForResponse((response) => new URL(response.url()).pathname.endsWith(pathEnd));
  await action();
  await (await answer).finished();
  await page.evaluate(() => new Promise((done) => requestAnimationFrame(() => requestAnimationFrame(done))));
}

async function finish(opened) {
  try {
    assert.deepEqual(opened.problems.filter((text) => !/Failed to load resource/.test(text)), [], 'no console warnings, errors or page errors');
  } finally {
    await opened.context.close();
  }
}

describe('portal accounts', () => {
  test('the administration creates a portal account with organization, contact and project', async () => {
    const backend = createBackend();
    withCustomers(backend);
    const admin = await session(backend, ANNA, '#/accounts');
    const page = admin.page;
    const panel = page.getByTestId('portal-accounts');
    await panel.getByText('Neues Portalkonto anlegen').click();
    const form = panel.getByTestId('portal-account-form');
    await form.getByLabel('Anmeldename').fill('lea.lang');
    await form.getByLabel('Kundenorganisation').selectOption({ label: 'Nordwerk' });
    await form.getByLabel('Kontakt').selectOption({ label: 'Lea Lang' });
    await form.getByLabel('PLAT Plattform').check();
    await form.getByRole('button', { name: 'Portalkonto anlegen' }).click();
    await panel.getByTestId('portal-one-time').waitFor();
    const created = backend.state.accounts.find((item) => item.username === 'lea.lang');
    assert.equal(created.kind, 'portal');
    assert.equal(created.organizationId, NORDWERK);
    assert.equal(created.contactId, '00000000-0000-4000-8000-00000000c002');
    assert.match(await panel.getByTestId('portal-account-table').locator('tr', { hasText: 'lea.lang' }).innerText(), /Nordwerk[\s\S]*Lea Lang[\s\S]*PLAT/);
    // The list of all accounts marks it, and the choice of assignees leaves it out.
    assert.match(await page.getByTestId('account-table').locator('tr', { hasText: 'lea.lang' }).innerText(), /Portalkonto/);
    await finish(admin);
  });

  test('a refused contact is explained and nothing is created', async () => {
    const backend = createBackend();
    withCustomers(backend);
    backend.state.helpdesk.contacts.push({ ...backend.state.helpdesk.contacts[0], id: '00000000-0000-4000-8000-00000000c004', customerId: NORDWERK, name: 'Alter Kontakt' });
    const admin = await session(backend, ANNA, '#/accounts');
    const panel = admin.page.getByTestId('portal-accounts');
    await panel.getByText('Neues Portalkonto anlegen').click();
    const form = panel.getByTestId('portal-account-form');
    await form.getByLabel('Anmeldename').fill('kunde.zwei');
    await form.getByLabel('Kundenorganisation').selectOption({ label: 'Nordwerk' });
    await form.getByLabel('Kontakt').selectOption({ label: 'Alter Kontakt' });
    // The contact moved to another organization in the meantime.
    backend.state.helpdesk.contacts.find((entry) => entry.name === 'Alter Kontakt').customerId = SUEDTECHNIK;
    await form.getByRole('button', { name: 'Portalkonto anlegen' }).click();
    // The reason is named for itself (TASK-078, H3).
    await form.getByRole('alert').filter({ hasText: 'Der gewählte Kontakt gehört nicht mehr zu dieser Organisation.' }).waitFor();
    assert.equal(backend.state.accounts.some((item) => item.username === 'kunde.zwei'), false);
    await finish(admin);
  });

  test('a portal account sees only the requests of its organization and no internal navigation', async () => {
    const backend = createBackend();
    withCustomers(backend);
    const admin = await session(backend, ANNA, '#/accounts');
    const panel = admin.page.getByTestId('portal-accounts');
    await panel.getByText('Neues Portalkonto anlegen').click();
    const form = panel.getByTestId('portal-account-form');
    await form.getByLabel('Anmeldename').fill('lea.lang');
    await form.getByLabel('Kundenorganisation').selectOption({ label: 'Nordwerk' });
    await form.getByLabel('PLAT Plattform').check();
    await form.getByRole('button', { name: 'Portalkonto anlegen' }).click();
    await panel.getByTestId('portal-one-time').waitFor();
    await finish(admin);

    const lea = backend.state.accounts.find((item) => item.username === 'lea.lang');
    lea.passwordChangeRequired = false;
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    await page.getByRole('heading', { name: 'Ihre Anfragen' }).waitFor();
    assert.equal(await page.locator('.sidebar').count(), 0, 'no internal navigation');
    const rows = page.getByTestId('portal-tickets').locator('tbody tr');
    await rows.first().waitFor();
    assert.equal(await rows.count(), 1);
    assert.match(await rows.first().innerText(), /Anmeldung prüfen/);
    await page.getByRole('button', { name: 'Anmeldung prüfen' }).click();
    await page.getByTestId('portal-ticket').waitFor();
    assert.match(await page.getByTestId('portal-ticket').innerText(), /Ablauf mit synthetischen Konten/);
    await page.getByRole('button', { name: 'Zurück zur Übersicht' }).click();
    await page.getByTestId('portal-tickets').waitFor();
    // The portal never asks for the account directory of the staff.
    assert.equal(backend.state.requests.some((item) => item.user === 'lea.lang' && item.path.includes('/directory/accounts')), false);
    await finish(portal);
  });
});

// TASK-076: the conversation of the portal. Lea Lang of Nordwerk is a portal account in the group "Portal"; the type "Aufgabe"
// of the project is offered in the portal; Anna answers as support.
function withLea(backend) {
  withCustomers(backend);
  const lea = { id: '00000000-0000-4000-8000-0000000000e1', username: 'lea.lang', displayName: 'Lea Lang', password: 'Portal-Passwort-1', active: true,
    passwordChangeRequired: false, createdAt: '2026-11-02T08:00:00Z', kind: 'portal', organizationId: NORDWERK, contactId: '00000000-0000-4000-8000-00000000c002' };
  backend.state.accounts.push(lea);
  backend.state.members.get(backend.project.id).push({ accountId: lea.id, addedAt: '2026-11-02T08:00:00Z' });
  const rule = (field, operation) => ({ resourceType: 'ticket', field, projectId: null, operation, effect: 'allow' });
  backend.state.groups.push({ id: '00000000-0000-4000-8000-0000000000e2', name: 'Portal', purpose: 'portal', members: [lea.id],
    actions: ['ticket.read', 'ticket.create', 'portal.answer'].map((action) => ({ action, projectId: null })),
    fields: [...['title', 'description', 'type', 'status', 'attachments'].map((field) => rule(field, 'read')), ...['title', 'description', 'attachments'].map((field) => rule(field, 'write'))] });
  backend.state.groups.push({ id: '00000000-0000-4000-8000-0000000000e3', name: 'Support', members: [backend.anna.id],
    actions: [{ action: 'helpdesk.reply', projectId: null }], fields: ['customer', 'contact', 'mail'].map((field) => rule(field, 'read')) });
  backend.state.configurations.get(backend.project.id).configuration.ticketTypes[0].portal = true;
  return lea;
}

// TASK-081: the portal shows the company appearance with the addition "Kundenportal".
describe('portal appearance', () => {
  test('the portal head carries the company name, color and logo with the addition Kundenportal', async () => {
    const backend = createBackend({ accent: '#7c3aed', brandName: 'Nordlicht Service' });
    backend.state.appearance.logo = { contentType: 'image/png', size: 67, url: '/api/v1/appearance/logo?v=3' };
    withLea(backend);
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    await page.getByRole('heading', { name: 'Ihre Anfragen' }).waitFor();
    // The appearance of the full session arrives on its own request; wait for it instead of reading the default (H3 of the review of TASK-082).
    await page.getByTestId('brand-name').getByText('Nordlicht Service', { exact: true }).waitFor();
    await page.waitForFunction(() => document.title === 'Ihre Anfragen · Nordlicht Service');
    assert.equal(await page.getByTestId('brand-addition').innerText(), 'Kundenportal');
    assert.equal(await page.locator('header img.brand-logo').getAttribute('src'), '/api/v1/appearance/logo?v=3');
    assert.equal(await page.evaluate(() => getComputedStyle(document.documentElement).getPropertyValue('--brand-primary').trim()), '#7c3aed');
    assert.equal(await page.title(), 'Ihre Anfragen · Nordlicht Service');
    await finish(portal);
  });
});

describe('portal conversation', () => {
  test('a portal account creates a request with a file and writes in its conversation', async () => {
    const backend = createBackend();
    withLea(backend);
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    await page.getByRole('button', { name: 'Neue Anfrage' }).click();
    const form = page.getByTestId('portal-create');
    // Only the offered type is in the choice.
    assert.deepEqual(await form.getByLabel('Typ').locator('option').allInnerTexts(), ['Aufgabe']);
    await form.getByLabel('Titel').fill('Drucker defekt');
    await form.getByLabel('Beschreibung').fill('Seit heute Morgen');
    await form.getByTestId('portal-files').setInputFiles({ name: 'foto.png', mimeType: 'image/png', buffer: Buffer.from('bild') });
    await form.getByRole('button', { name: 'Anfrage senden' }).click();
    await page.getByTestId('portal-ticket').waitFor();
    assert.match(await page.locator('[data-field="status"]').innerText(), /Neu/);
    assert.match(await page.getByTestId('portal-attachments').innerText(), /foto\.png/);
    const created = backend.state.tickets.at(-1);
    assert.deepEqual(backend.state.helpdesk.ticketCustomers.get(created.id), { customerId: NORDWERK, contactId: '00000000-0000-4000-8000-00000000c002' });

    const post = page.getByTestId('portal-post');
    await post.getByLabel('Nachricht').fill('Hier noch ein Foto.');
    await post.getByTestId('portal-files').setInputFiles({ name: 'zweites.png', mimeType: 'image/png', buffer: Buffer.from('bild2') });
    await post.getByRole('button', { name: 'Nachricht senden' }).click();
    await post.getByText('Ihre Nachricht ist angekommen.').waitFor();
    const entry = page.getByTestId('portal-conversation').locator(':scope > li').last();
    assert.match(await entry.innerText(), /Sie[\s\S]*Hier noch ein Foto\.[\s\S]*zweites\.png/);
    assert.equal(backend.state.helpdesk.posts.at(-1).attachmentIds.length, 1);
    await finish(portal);
  });

  test('the support answers in the portal and the start page marks the new answer until it is opened', async () => {
    const backend = createBackend();
    withLea(backend);
    const ticket = backend.state.tickets[0];
    const admin = await session(backend, ANNA, `#/projects/${backend.project.id}/tickets/${ticket.number}`);
    const helpdesk = admin.page.getByTestId('ticket-helpdesk');
    await helpdesk.getByRole('button', { name: 'Im Portal antworten' }).click();
    await helpdesk.getByTestId('portal-answer').getByLabel('Text').fill('Ein Techniker kommt morgen.');
    await helpdesk.getByRole('button', { name: 'Im Portal veröffentlichen' }).click();
    await helpdesk.getByText('Die Antwort steht im Portal.').waitFor();
    assert.match(await helpdesk.getByTestId('ticket-portal-posts').innerText(), /Support im Portal[\s\S]*Ein Techniker kommt morgen\./);
    await finish(admin);

    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    const row = page.getByTestId('portal-tickets').locator('tr', { hasText: 'Anmeldung prüfen' });
    await row.getByTestId('portal-unread').waitFor();
    await row.getByRole('button', { name: 'Anmeldung prüfen' }).click();
    const conversation = page.getByTestId('portal-conversation');
    await conversation.waitFor();
    assert.match(await conversation.innerText(), /Support[\s\S]*Ein Techniker kommt morgen\./);
    await afterRead(page, '/activity', () => page.getByRole('button', { name: 'Zurück zur Übersicht' }).click());
    await page.getByTestId('portal-tickets').waitFor();
    assert.equal(await page.getByTestId('portal-unread').count(), 0, 'opened, so no longer new');
    await finish(portal);
  });


  test('the portal uses the width of the window, puts the heading above the reply field and tells the entries apart (UI review B20)', async () => {
    const backend = createBackend();
    withLea(backend);
    const ticket = backend.state.tickets[0];
    const admin = await session(backend, ANNA, `#/projects/${backend.project.id}/tickets/${ticket.number}`);
    const helpdesk = admin.page.getByTestId('ticket-helpdesk');
    await helpdesk.getByRole('button', { name: 'Im Portal antworten' }).click();
    await helpdesk.getByTestId('portal-answer').getByLabel('Text').fill('Ein Techniker kommt morgen.');
    await helpdesk.getByRole('button', { name: 'Im Portal veröffentlichen' }).click();
    await helpdesk.getByText('Die Antwort steht im Portal.').waitFor();
    await finish(admin);

    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    await page.getByTestId('portal-tickets').waitFor();
    const list = await page.locator('main').boundingBox();
    assert.ok(list.width > 700, `the portal list uses the width of the window, not a narrow column (was ${list.width}px)`);
    await page.getByTestId('portal-tickets').getByRole('button', { name: 'Anmeldung prüfen' }).click();
    const post = page.getByTestId('portal-post');
    await post.getByLabel('Nachricht').fill('Danke, wir sind im Büro.');
    await post.getByRole('button', { name: 'Nachricht senden' }).click();
    await post.getByText('Ihre Nachricht ist angekommen.').waitFor();
    const conversation = page.getByTestId('portal-conversation');
    await conversation.locator(':scope > li.entry-own').waitFor();

    const heading = await post.getByRole('heading', { name: 'Antworten' }).boundingBox();
    const field = await post.getByLabel('Nachricht').boundingBox();
    assert.ok(heading.y + heading.height <= field.y, 'the heading of the reply form is above its field');
    assert.ok(field.width > 400, `the reply field is as wide as the form (was ${field.width}px)`);

    const background = (selector) => conversation.locator(selector).first().evaluate((node) => getComputedStyle(node).backgroundColor);
    assert.notEqual(await background(':scope > li.entry-own'), await background(':scope > li.entry-support'), 'own and support entries look different');
    await finish(portal);
  });
  test('a request shows its stage, the messages stand as bubbles and files can be dropped (TASK-184)', async () => {
    const backend = createBackend();
    withLea(backend);
    const ticket = backend.state.tickets[0];
    const admin = await session(backend, ANNA, `#/projects/${backend.project.id}/tickets/${ticket.number}`);
    const helpdesk = admin.page.getByTestId('ticket-helpdesk');
    await helpdesk.getByRole('button', { name: 'Im Portal antworten' }).click();
    await helpdesk.getByTestId('portal-answer').getByLabel('Text').fill('Ein Techniker kommt morgen.');
    await helpdesk.getByRole('button', { name: 'Im Portal veröffentlichen' }).click();
    await helpdesk.getByText('Die Antwort steht im Portal.').waitFor();
    await finish(admin);

    ticket.values = { ...ticket.values, status: 'in_progress' };
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    const filters = page.getByTestId('portal-filters');
    await filters.waitFor();
    const tops = await filters.locator('.field, button[type=submit]').evaluateAll((nodes) => nodes.map((node) => Math.round(node.getBoundingClientRect().bottom)));
    assert.ok(tops.length > 1 && Math.max(...tops) - Math.min(...tops) < 30, `the filters stand in one row (${tops.join(', ')})`);
    await page.getByTestId('portal-tickets').getByRole('button', { name: 'Anmeldung prüfen' }).click();
    const stage = page.getByTestId('portal-stage');
    await stage.waitFor();
    assert.deepEqual(await stage.locator('li').allInnerTexts().then((texts) => texts.map((text) => text.replace('● ', ''))), ['Eingegangen', 'In Bearbeitung', 'Erledigt']);
    assert.equal(await stage.locator('li[aria-current=step]').getAttribute('data-stage'), 'in_progress');
    assert.equal(await stage.locator('li[data-passed]').getAttribute('data-stage'), 'open');

    const post = page.getByTestId('portal-post');
    const data = await page.evaluateHandle(() => {
      const transfer = new DataTransfer();
      transfer.items.add(new File(['bild'], 'gezogen.png', { type: 'image/png' }));
      return transfer;
    });
    await post.getByTestId('portal-dropzone').dispatchEvent('drop', { dataTransfer: data });
    await post.getByText('gezogen.png', { exact: false }).first().waitFor();
    assert.equal(backend.state.requests.some((item) => item.user === 'lea.lang' && item.method === 'POST' && item.path.includes('/attachments')), false,
      'dropping only adds to the list');
    await post.getByLabel('Nachricht').fill('Danke.');
    await post.getByRole('button', { name: 'Nachricht senden' }).click();
    await post.getByText('Ihre Nachricht ist angekommen.').waitFor();
    const conversation = page.getByTestId('portal-conversation');
    await conversation.locator(':scope > li.entry-own').getByText('gezogen.png', { exact: false }).waitFor();

    const whole = await conversation.boundingBox();
    const support = await conversation.locator(':scope > li.entry-support').boundingBox();
    const own = await conversation.locator(':scope > li.entry-own').boundingBox();
    assert.ok(Math.abs(support.x - whole.x) < 1, 'support speaks from the left');
    assert.ok(Math.abs(own.x + own.width - (whole.x + whole.width)) < 1, 'own messages stand on the right');
    await finish(portal);
  });

  test('files cannot be added while a message is being sent (review of waves 2 and 3, H7)', async () => {
    const backend = createBackend();
    withLea(backend);
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    await page.getByTestId('portal-tickets').getByRole('button', { name: 'Anmeldung prüfen' }).click();
    const post = page.getByTestId('portal-post');
    await post.waitFor();
    await post.getByTestId('portal-files').setInputFiles({ name: 'erste.txt', mimeType: 'text/plain', buffer: Buffer.from('eins') });
    await post.getByLabel('Nachricht').fill('Mit Datei.');
    let release;
    const held = new Promise((resolve) => { release = resolve; });
    await page.route(/\/attachments\?/, async (route) => {
      await held;
      await route.fallback();
    });
    const requested = page.waitForRequest(/\/attachments\?/);
    await post.getByRole('button', { name: 'Nachricht senden' }).click();
    await requested;
    assert.equal(await post.getByRole('button', { name: 'Dateien auswählen' }).isDisabled(), true, 'the choice is locked while sending');
    const data = await page.evaluateHandle(() => {
      const transfer = new DataTransfer();
      transfer.items.add(new File(['zwei'], 'zweite.txt', { type: 'text/plain' }));
      return transfer;
    });
    await post.getByTestId('portal-dropzone').dispatchEvent('drop', { dataTransfer: data });
    assert.equal(await post.getByText('zweite.txt', { exact: false }).count(), 0, 'a file dropped meanwhile is not taken into the list');
    release();
    await post.getByText('Ihre Nachricht ist angekommen.').waitFor();
    await finish(portal);
  });

  test('an internal attachment reaches the portal only after it is released, and the list filters', async () => {
    const backend = createBackend();
    withLea(backend);
    const ticket = backend.state.tickets[0];
    backend.state.attachments.push({ id: '00000000-0000-4000-8000-0000000000f1', ticket: ticket.id, name: 'handbuch.pdf', size: 4, sha256: 'a'.repeat(64),
      uploadedAt: '2026-11-02T08:00:00Z', uploadedBy: backend.anna.id, content: Buffer.from('%PDF'), removed: false, visibility: 'internal' });
    const portalBefore = await session(backend, { username: 'lea.lang' }, '#/');
    await afterRead(portalBefore.page, '/attachments', () => portalBefore.page.getByRole('button', { name: 'Anmeldung prüfen' }).click());
    await portalBefore.page.getByTestId('portal-conversation').or(portalBefore.page.getByText('Noch keine Nachrichten.')).first().waitFor();
    assert.equal(await portalBefore.page.getByTestId('portal-attachments').count(), 0);
    await finish(portalBefore);

    const admin = await session(backend, ANNA, `#/projects/${backend.project.id}/tickets/${ticket.number}`);
    await admin.page.getByRole('tab', { name: 'Anhänge' }).click();
    await admin.page.getByTestId('attachment-visibility').filter({ hasText: 'Intern' }).waitFor();
    await admin.page.getByRole('button', { name: 'handbuch.pdf für Kunden freigeben' }).click();
    await admin.page.getByText('handbuch.pdf ist jetzt im Portal sichtbar.').waitFor();
    await finish(admin);

    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    await page.getByLabel('Offen oder erledigt').selectOption({ label: 'Erledigt' });
    await page.getByRole('button', { name: 'Suchen' }).click();
    await page.getByText('Noch keine Anfragen.').waitFor();
    await page.getByLabel('Offen oder erledigt').selectOption({ label: 'Offen' });
    await page.getByLabel('Text').fill('anmeldung');
    await page.getByRole('button', { name: 'Suchen' }).click();
    await page.getByRole('button', { name: 'Anmeldung prüfen' }).click();
    assert.match(await page.getByTestId('portal-attachments').innerText(), /handbuch\.pdf/);
    await finish(portal);
  });
});

// TASK-078: findings of the review of TASK-075.
describe('portal review findings', () => {
  test('the portal reaches more than one page of requests and shows each key once', async () => {
    const backend = createBackend();
    withLea(backend);
    for (let index = 0; index < 50; index += 1) {
      const ticket = backend.addTicket(`Anfrage ${index + 3}`, null, backend.anna);
      backend.state.helpdesk.ticketCustomers.set(ticket.id, { customerId: NORDWERK, contactId: null });
    }
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    const rows = page.getByTestId('portal-tickets').locator('tbody tr');
    await rows.first().waitFor();
    assert.equal(await rows.count(), 50, 'the first page');
    assert.match(await rows.first().innerText(), /^PLAT-52\b/);
    assert.doesNotMatch(await page.getByTestId('portal-tickets').innerText(), /PLAT-\d+-\d+/, 'no number twice');
    await page.getByTestId('portal-more').click();
    await page.getByRole('button', { name: 'Anmeldung prüfen' }).waitFor();
    assert.equal(await rows.count(), 51, 'the oldest request on the second page');
    assert.equal(await page.getByTestId('portal-more').count(), 0, 'no further page');
    await page.getByRole('button', { name: 'Anmeldung prüfen' }).click();
    await page.getByTestId('portal-ticket').waitFor();
    assert.match(await page.locator('main h1').innerText(), /^PLAT-1 Anmeldung prüfen$/);
    await finish(portal);
  });

  test('a portal account is never offered as assignee or person', async () => {
    const backend = createBackend();
    withLea(backend);
    backend.state.configurations.get(backend.project.id).configuration.customFields = [
      { key: 'reviewer', name: 'Prüfer', type: 'user', required: false, active: true }];
    const admin = await session(backend, ANNA, `#/projects/${backend.project.id}/tickets/1`);
    const page = admin.page;
    const assignee = page.getByLabel('Zuständig');
    // The member list loads after the field appears; without it the check below would say nothing.
    await assignee.locator('option', { hasText: 'Ben Leser' }).waitFor({ state: 'attached' });
    const offered = await assignee.locator('option').allInnerTexts();
    assert.ok(offered.length > 1, 'staff is offered');
    assert.equal(offered.some((text) => /Lea Lang/.test(text)), false, 'not on the ticket');
    await page.goto(`${base()}#/projects/${backend.project.id}/tickets`);
    await page.getByRole('button', { name: 'Neues Ticket' }).click();
    const dialog = page.getByTestId('ticket-create');
    const create = dialog.getByLabel('Zuständig');
    await create.locator('option', { hasText: 'Ben Leser' }).waitFor({ state: 'attached' });
    assert.equal((await create.locator('option').allInnerTexts()).some((text) => /Lea Lang/.test(text)), false, 'not in a new ticket');
    const reviewer = dialog.getByLabel(/^Prüfer/);
    await reviewer.locator('option', { hasText: 'Ben Leser' }).waitFor({ state: 'attached' });
    assert.ok((await reviewer.locator('option').count()) > 1, 'staff is offered for the person field');
    assert.equal((await reviewer.locator('option').allInnerTexts()).some((text) => /Lea Lang/.test(text)), false, 'not for a person field');
    await finish(admin);
  });
});

// TASK-077: tags in the portal. Lea sees only tags visible to customers; with ticket.edit, the write rule for tags and tag.create
// in a group of her own she sets, removes and creates tags; the support releases a tag of Nordwerk for all customers.
function withLeaTags(backend, { write = false } = {}) {
  const lea = withLea(backend);
  const portal = backend.state.groups.find((group) => group.purpose === 'portal');
  portal.fields.push({ resourceType: 'ticket', field: 'tags', projectId: null, operation: 'read', effect: 'allow' });
  if (write) {
    backend.state.groups.push({ id: '00000000-0000-4000-8000-0000000000e4', name: 'Portal Tags', members: [lea.id],
      actions: ['ticket.edit', 'tag.create'].map((action) => ({ action, projectId: null })),
      fields: [{ resourceType: 'ticket', field: 'tags', projectId: null, operation: 'write', effect: 'allow' }] });
  }
  const tag = (name, visibility, extra = {}) => {
    const created = newTag(name, backend.project.id, backend.anna, { visibility, ...extra });
    backend.state.tags.push(created);
    return created;
  };
  const internal = tag('Eskalation intern', 'internal');
  const shown = tag('Wartung', 'customer');
  const [first] = backend.state.tickets;
  backend.state.ticketTags.push({ ticket: first.id, tag: internal.id }, { ticket: first.id, tag: shown.id });
  const other = backend.addTicket('Zweite Anfrage', null, backend.anna);
  backend.state.helpdesk.ticketCustomers.set(other.id, { customerId: NORDWERK, contactId: null });
  return { lea, internal, shown, first };
}

describe('portal tags', () => {
  test('the portal shows only tags visible to customers and filters by them', async () => {
    const backend = createBackend();
    withLeaTags(backend);
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    const rows = page.getByTestId('portal-tickets').locator('tbody tr');
    await rows.first().waitFor();
    assert.equal(await rows.count(), 2);
    const filter = page.getByLabel('Tag', { exact: true });
    await filter.locator('option', { hasText: 'Wartung' }).waitFor({ state: 'attached' });
    assert.deepEqual(await filter.locator('option').allInnerTexts(), ['Alle Tags', 'Wartung'], 'no internal tag offered');
    await filter.selectOption({ label: 'Wartung' });
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="portal-tickets"] tbody tr').length === 1);
    assert.match(await rows.first().innerText(), /Anmeldung prüfen/);
    await page.getByRole('button', { name: 'Anmeldung prüfen' }).click();
    const tags = page.getByTestId('portal-tags');
    await tags.getByText('Wartung').waitFor();
    assert.doesNotMatch(await tags.innerText(), /Eskalation/, 'the internal tag stays hidden');
    assert.equal(await page.getByTestId('portal-tag-form').count(), 0, 'the group "Portal" writes no tags');
    await finish(portal);
  });

  test('an authorized portal account creates, sets and removes tags, internal ones stay', async () => {
    const backend = createBackend();
    const { internal, first } = withLeaTags(backend, { write: true });
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    await page.getByRole('button', { name: 'Anmeldung prüfen' }).click();
    const tags = page.getByTestId('portal-tags');
    const form = tags.getByTestId('portal-tag-form');
    await form.getByLabel('Tag hinzufügen').fill('Rückruf');
    await form.getByRole('button', { name: '„Rückruf“ anlegen' }).click();
    await tags.getByText('Tag „Rückruf“ hinzugefügt.').waitFor();
    await tags.getByTestId('portal-tag-list').getByText('Rückruf').waitFor();
    const created = backend.state.tags.find((tag) => tag.name === 'Rückruf');
    assert.equal(created.visibility, 'customer');
    assert.equal(created.organizationId, NORDWERK);
    await tags.getByRole('button', { name: 'Tag Wartung entfernen' }).click();
    await tags.getByText('Tag „Wartung“ entfernt.').waitFor();
    // A suggestion sets an existing tag with one click.
    await form.getByRole('button', { name: 'Wartung' }).click();
    await tags.getByText('Tag „Wartung“ hinzugefügt.').waitFor();
    const held = backend.state.ticketTags.filter((entry) => entry.ticket === first.id).map((entry) => entry.tag);
    assert.ok(held.includes(internal.id), 'the internal tag stays at the request');
    assert.equal(held.length, 3);
    assert.doesNotMatch(await tags.innerText(), /Eskalation/);
    await finish(portal);
  });

  test('the tag care shows the visibility and releases a tag of one organization for all customers', async () => {
    const backend = createBackend();
    withLeaTags(backend);
    backend.state.groups.push({ id: '00000000-0000-4000-8000-0000000000e5', name: 'Tagpflege', members: [backend.anna.id], actions: [{ action: 'tags.manage', projectId: null }], fields: [] });
    const own = newTag('Rückruf', backend.project.id, backend.anna, { visibility: 'customer', organizationId: NORDWERK });
    backend.state.tags.push(own);
    const admin = await session(backend, ANNA, `#/projects/${backend.project.id}/tags`);
    const page = admin.page;
    const catalog = page.getByTestId('catalog-project');
    await catalog.waitFor();
    assert.match(await catalog.locator('li', { hasText: 'Rückruf' }).innerText(), /Kunde, eine Organisation/);
    assert.match(await catalog.locator('li', { hasText: 'Wartung' }).innerText(), /Kunde/);
    assert.doesNotMatch(await catalog.locator('li', { hasText: 'Eskalation intern' }).innerText(), /Kunde/);
    await page.getByRole('button', { name: 'Rückruf bearbeiten' }).click();
    const form = page.getByRole('form', { name: 'Tag Rückruf bearbeiten' });
    await form.getByTestId('tag-release').check();
    await form.getByRole('button', { name: 'Speichern' }).click();
    await page.getByText('Tag Rückruf gespeichert.').waitFor();
    assert.equal(own.organizationId, null);
    assert.equal(own.visibility, 'customer');
    // An internal tag becomes visible to customers.
    await page.getByRole('button', { name: 'Eskalation intern bearbeiten' }).click();
    const second = page.getByRole('form', { name: 'Tag Eskalation intern bearbeiten' });
    await second.getByLabel('Sichtbarkeit').selectOption({ label: 'Kunde (im Portal sichtbar)' });
    await second.getByRole('button', { name: 'Speichern' }).click();
    await page.getByText('Tag Eskalation intern gespeichert.').waitFor();
    assert.equal(backend.state.tags.find((tag) => tag.name === 'Eskalation intern').visibility, 'customer');
    await finish(admin);
  });
});

// TASK-079: findings of the review of TASK-076 to TASK-078 (docs/REVIEW_TASK-076-078_A11.md).
describe('portal review findings of TASK-076 to TASK-078', () => {
  test('F3: a further page that arrives after the filter changed is dropped', async () => {
    const backend = createBackend();
    withLea(backend);
    for (let index = 0; index < 50; index += 1) {
      const ticket = backend.addTicket(`Anfrage ${index + 3}`, null, backend.anna);
      backend.state.helpdesk.ticketCustomers.set(ticket.id, { customerId: NORDWERK, contactId: null });
    }
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    let arrived;
    const moreArrived = new Promise((resolve) => { arrived = resolve; });
    let release;
    const held = new Promise((resolve) => { release = resolve; });
    await page.route('**/api/v1/portal/projects/*/tickets?*', async (route) => {
      if (new URL(route.request().url()).searchParams.has('before')) {
        arrived();
        await held;
      }
      await route.fallback();
    });
    const rows = page.getByTestId('portal-tickets').locator('tbody tr');
    await rows.first().waitFor();
    await page.getByTestId('portal-more').click();
    await moreArrived;
    await page.getByLabel('Offen oder erledigt').selectOption({ label: 'Erledigt' });
    await page.getByText('Noch keine Anfragen.').waitFor();
    release();
    // The late page of the open requests would show PLAT-1; give it the time to arrive and be dropped.
    await page.waitForTimeout(300);
    assert.equal(await page.getByTestId('portal-tickets').count(), 0, 'no request of the former filter');
    await page.getByText('Noch keine Anfragen.').waitFor();
    await finish(portal);
  });

  test('F5: the tag filter reaches every visible tag through its search', async () => {
    const backend = createBackend();
    const { first } = withLeaTags(backend);
    const many = [];
    for (let index = 1; index <= 21; index += 1) {
      const tag = newTag(`A11 Tag ${String(index).padStart(2, '0')}`, backend.project.id, backend.anna, { visibility: 'customer' });
      backend.state.tags.push(tag);
      many.push(tag);
    }
    backend.state.ticketTags.push({ ticket: first.id, tag: many.at(-1).id });
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    const rows = page.getByTestId('portal-tickets').locator('tbody tr');
    await rows.first().waitFor();
    const filter = page.getByLabel('Tag', { exact: true });
    await filter.locator('option').nth(20).waitFor({ state: 'attached' });
    assert.equal(await filter.locator('option').count(), 21, 'all tags and the first twenty suggestions');
    assert.equal((await filter.locator('option').allInnerTexts()).includes('A11 Tag 21'), false);
    await page.getByLabel('Tag suchen').fill('tag 21');
    await filter.locator('option', { hasText: 'A11 Tag 21' }).waitFor({ state: 'attached' });
    await filter.selectOption({ label: 'A11 Tag 21' });
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="portal-tickets"] tbody tr').length === 1);
    assert.match(await rows.first().innerText(), /Anmeldung prüfen/);
    // Another search keeps the chosen tag in the choice.
    await page.getByLabel('Tag suchen').fill('wartung');
    await filter.locator('option', { hasText: 'Wartung' }).waitFor({ state: 'attached' });
    assert.equal(await filter.inputValue(), many.at(-1).id);
    assert.ok((await filter.locator('option').allInnerTexts()).includes('A11 Tag 21'));
    await finish(portal);
  });

  test('F2: an answer that arrives while the conversation is shown stays new', async () => {
    const backend = createBackend();
    withLea(backend);
    const ticket = backend.state.tickets[0];
    const answer = (body, createdAt) => backend.addPortalAnswer(ticket, body, { createdAt });
    answer('Erste Antwort', '2026-11-02T09:00:00.000Z');
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    // The second answer arrives after the conversation was read and before it is marked as seen.
    let marked;
    const seen = new Promise((resolve) => { marked = resolve; });
    await page.route('**/api/v1/portal/projects/*/tickets/*/seen', async (route) => {
      answer('Zweite Antwort', '2026-11-02T09:05:00.000Z');
      marked(JSON.parse(route.request().postData() ?? '{}'));
      await route.fallback();
    });
    await page.getByRole('button', { name: 'Anmeldung prüfen' }).click();
    await page.getByTestId('portal-conversation').getByText('Erste Antwort').waitFor();
    const sent = await seen;
    assert.equal(sent.position, 1, 'the highest answer shown');
    await page.getByRole('button', { name: 'Zurück zur Übersicht' }).click();
    const row = page.getByTestId('portal-tickets').locator('tr', { hasText: 'Anmeldung prüfen' });
    await row.getByTestId('portal-unread').waitFor();
    await finish(portal);
  });

  test('H3: a refused new tag leaves nothing behind', async () => {
    const backend = createBackend();
    const { first } = withLeaTags(backend, { write: true });
    for (let index = backend.state.ticketTags.filter((entry) => entry.ticket === first.id).length; index < 30; index += 1) {
      const tag = newTag(`Voll ${index}`, backend.project.id, backend.anna, { visibility: 'internal' });
      backend.state.tags.push(tag);
      backend.state.ticketTags.push({ ticket: first.id, tag: tag.id });
    }
    const before = backend.state.tags.length;
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    await page.getByRole('button', { name: 'Anmeldung prüfen' }).click();
    const tags = page.getByTestId('portal-tags');
    const form = tags.getByTestId('portal-tag-form');
    await form.getByLabel('Tag hinzufügen').fill('Neuer Name');
    await form.getByRole('button', { name: '„Neuer Name“ anlegen' }).click();
    await tags.getByText('Die Anfrage hat bereits die höchste Zahl an Tags.').waitFor();
    assert.equal(backend.state.tags.length, before, 'no tag was created');
    await finish(portal);
  });

  test('F1: a file of a former customer is marked and released for the current one', async () => {
    const backend = createBackend();
    withLea(backend);
    const second = backend.state.tickets[1];
    backend.state.attachments.push({ id: '00000000-0000-4000-8000-0000000000f2', ticket: second.id, name: 'alt.pdf', size: 4, sha256: 'a'.repeat(64),
      uploadedAt: '2026-11-02T08:00:00Z', uploadedBy: backend.anna.id, content: Buffer.from('%PDF'), removed: false, visibility: 'customer', organizationId: NORDWERK });
    const admin = await session(backend, ANNA, `#/projects/${backend.project.id}/tickets/${second.number}`);
    const page = admin.page;
    await page.getByRole('tab', { name: 'Anhänge' }).click();
    await page.getByTestId('attachment-visibility').filter({ hasText: 'Nur für früheren Kunden sichtbar' }).waitFor();
    await page.getByRole('button', { name: 'alt.pdf für den aktuellen Kunden freigeben' }).click();
    await page.getByTestId('attachment-visibility').filter({ hasText: 'Für Kunden sichtbar' }).waitFor();
    assert.equal(backend.state.attachments.find((entry) => entry.name === 'alt.pdf').organizationId, SUEDTECHNIK);
    assert.equal(await page.getByTestId('attachment-release-current').count(), 0);
    await finish(admin);
  });

  test('F4: the tag care pages through tags of the same name', async () => {
    const backend = createBackend();
    withLeaTags(backend);
    backend.state.groups.push({ id: '00000000-0000-4000-8000-0000000000e5', name: 'Tagpflege', members: [backend.anna.id], actions: [{ action: 'tags.manage', projectId: null }], fields: [] });
    for (let index = 0; index < 52; index += 1) {
      backend.state.tags.push(newTag('Gleich', backend.project.id, backend.anna, { visibility: 'customer', organizationId: `00000000-0000-4000-8000-${String(index).padStart(12, '0')}` }));
    }
    const admin = await session(backend, ANNA, `#/projects/${backend.project.id}/tags`);
    const page = admin.page;
    const catalog = page.getByTestId('catalog-project');
    await catalog.waitFor();
    // 52 tags of the same name and the few of the setting; the first page of 50 ends inside the same name.
    const total = backend.state.tags.filter((tag) => tag.projectId === backend.project.id).length;
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="catalog-project"] > li').length === 50);
    await page.getByRole('button', { name: 'Weitere laden' }).click();
    await page.waitForFunction((count) => document.querySelectorAll('[data-testid="catalog-project"] > li').length === count, total);
    assert.equal(await catalog.locator('li', { hasText: 'Gleich' }).count(), 52, 'every tag of the same name once');
    await finish(admin);
  });
});

// TASK-080: findings of the review of TASK-079 (docs/REVIEW_TASK-079_PR-239.md).
describe('portal review findings of TASK-079', () => {
  test('F3: a late further page of the former filter is dropped while the new first page still loads', async () => {
    const backend = createBackend();
    withLea(backend);
    for (let index = 0; index < 50; index += 1) {
      const ticket = backend.addTicket(`Anfrage ${index + 3}`, null, backend.anna);
      backend.state.helpdesk.ticketCustomers.set(ticket.id, { customerId: NORDWERK, contactId: null });
    }
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    // Both answers are held: the further page of the open requests and the first page of the done ones.
    let moreArrived;
    const more = new Promise((resolve) => { moreArrived = resolve; });
    let doneArrived;
    const done = new Promise((resolve) => { doneArrived = resolve; });
    let releaseMore;
    const moreHeld = new Promise((resolve) => { releaseMore = resolve; });
    let releaseDone;
    const doneHeld = new Promise((resolve) => { releaseDone = resolve; });
    await page.route('**/api/v1/portal/projects/*/tickets?*', async (route) => {
      const params = new URL(route.request().url()).searchParams;
      if (params.has('before')) {
        moreArrived();
        await moreHeld;
      } else if (params.get('state') === 'done') {
        doneArrived();
        await doneHeld;
      }
      await route.fallback();
    });
    const rows = page.getByTestId('portal-tickets').locator('tbody tr');
    await rows.first().waitFor();
    assert.equal(await rows.count(), 50);
    await page.getByTestId('portal-more').click();
    await more;
    await page.getByLabel('Offen oder erledigt').selectOption({ label: 'Erledigt' });
    await done;
    // The late further page of the open requests arrives first and would add PLAT-1.
    releaseMore();
    await page.waitForTimeout(300);
    assert.equal(await rows.count(), 50, 'no row of the former filter is added');
    assert.equal(await rows.filter({ hasText: 'Anmeldung prüfen' }).count(), 0, 'the oldest open request is not appended');
    releaseDone();
    await page.getByText('Noch keine Anfragen.').waitFor();
    await finish(portal);
  });

  test('F2: an answer that was not shown stays new although its time is earlier', async () => {
    const backend = createBackend();
    withLea(backend);
    const ticket = backend.state.tickets[0];
    backend.addPortalAnswer(ticket, 'Erste Antwort', { createdAt: '2026-11-02T09:00:00.000Z' });
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    // An answer that was still being written when the conversation was read: an earlier time, the next position.
    let marked;
    const seen = new Promise((resolve) => { marked = resolve; });
    await page.route('**/api/v1/portal/projects/*/tickets/*/seen', async (route) => {
      backend.addPortalAnswer(ticket, 'Spätere Antwort mit früherer Zeit', { createdAt: '2026-11-02T08:30:00.000Z' });
      marked(JSON.parse(route.request().postData() ?? '{}'));
      await route.fallback();
    });
    await page.getByRole('button', { name: 'Anmeldung prüfen' }).click();
    await page.getByTestId('portal-conversation').getByText('Erste Antwort').waitFor();
    assert.deepEqual(await seen, { position: 1 }, 'the highest position shown, not a time');
    await page.getByRole('button', { name: 'Zurück zur Übersicht' }).click();
    const row = page.getByTestId('portal-tickets').locator('tr', { hasText: 'Anmeldung prüfen' });
    await row.getByTestId('portal-unread').waitFor();
    await finish(portal);
  });

  test('H3: a sent mail answer stays with the organization its contact had when it was written', async () => {
    const backend = createBackend();
    withLea(backend);
    const ticket = backend.state.tickets[0];
    const contact = backend.state.helpdesk.contacts.find((entry) => entry.name === 'Lea Lang');
    backend.state.helpdesk.ticketCustomers.set(ticket.id, { customerId: NORDWERK, contactId: contact.id });
    backend.addReply(ticket, { subject: 'Re: Für Nordwerk', state: 'sent', sentAt: '2026-11-02T09:00:00.000Z' });
    // The contact moves to Südtechnik; an answer written now belongs to Südtechnik.
    contact.customerId = SUEDTECHNIK;
    backend.addReply(ticket, { subject: 'Re: Für Südtechnik', state: 'sent', sentAt: '2026-11-02T10:00:00.000Z' });
    const portal = await session(backend, { username: 'lea.lang' }, '#/');
    const page = portal.page;
    await page.getByRole('button', { name: 'Anmeldung prüfen' }).click();
    const conversation = page.getByTestId('portal-conversation');
    await conversation.getByText('Re: Für Nordwerk').waitFor();
    assert.equal(await conversation.getByText('Re: Für Südtechnik').count(), 0, 'not written for Nordwerk');
    await finish(portal);
  });
});
