import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { ANNA, BEN, createBackend } from './backend.mjs';
import { launch, open, openAdmin, rowAction, startServer } from './support.mjs';

// TASK-194: the mail notifications of stage 1 and the mail address of an account, against the in-memory backend that follows
// the contract. Only a holder of notifications.manage sees the entry and the page; the switches need a chosen mailbox.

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

// Anna administers the company; the right comes from its own group, as the administration would grant it.
function withRight(backend) {
  backend.state.groups.push({ id: '00000000-0000-4000-8000-0000000eeeee', name: 'Benachrichtigungen', members: [backend.anna.id],
    actions: [{ action: 'notifications.manage', projectId: null }], fields: [] });
}

function withMailbox(backend, extra = {}) {
  const mailbox = { id: '00000000-0000-4000-8000-0000000ddddd', name: 'Support', enabled: true, address: 'support@firma.example', smtpHost: 'smtp.firma.example', ...extra };
  backend.state.helpdesk.mailboxes.push(mailbox);
  return mailbox;
}

async function withApp({ prepare = withRight, as = ANNA, locale = 'de-DE', hash = '#/notifications', ready = 'main h1' } = {}, body) {
  const backend = createBackend();
  prepare?.(backend);
  const session = await open(browser, `${base()}${hash}`, { locale, setup: (context, page) => backend.install(context, page, { as }) });
  try {
    await session.page.waitForSelector(ready);
    await body(session.page, backend);
    assert.deepEqual(session.problems.filter((text) => !/Failed to load resource/.test(text)), [], 'no console warnings, errors or page errors');
  } finally {
    await session.context.close();
  }
}

describe('mail notifications', () => {
  test('without notifications.manage there is no entry and the page asks nothing', async () => {
    await withApp({ prepare: null }, async (page, backend) => {
      await openAdmin(page);
      assert.equal(await page.getByRole('navigation').getByRole('link', { name: 'Benachrichtigungen' }).count(), 0);
      await page.getByText('Sie haben für diese Aktion keine Berechtigung.').first().waitFor();
      assert.equal(backend.state.requests.filter((request) => request.path.startsWith('/api/v1/notifications')).length, 0);
    });
    await withApp({ prepare: null, as: BEN, hash: '#/start' }, async (page) => {
      await openAdmin(page);
      assert.equal(await page.getByRole('navigation').getByRole('link', { name: 'Benachrichtigungen' }).count(), 0);
    });
  });

  test('the switches need a mailbox, and the settings are saved with their version', async () => {
    await withApp({ prepare: (backend) => { withRight(backend); withMailbox(backend); withMailbox(backend, { id: '00000000-0000-4000-8000-0000000ccccc', name: 'Kein SMTP', smtpHost: null }); } }, async (page, backend) => {
      const form = page.getByTestId('notification-settings');
      await form.waitFor();
      for (const kind of ['assignment', 'answer', 'escalation']) assert.equal(await form.locator(`input[data-kind="${kind}"]`).isDisabled(), true, `${kind} is off without a mailbox`);
      assert.equal(await form.getByRole('option', { name: /Kein SMTP/ }).count(), 0, 'a mailbox that cannot send is not offered');
      await form.getByLabel('Absender').selectOption({ label: 'Support (support@firma.example)' });
      await form.locator('input[data-kind="assignment"]').check();
      await form.locator('input[data-kind="escalation"]').check();
      await form.getByLabel('Sprache der Mails').selectOption('en');
      await form.getByRole('button', { name: 'Speichern' }).click();
      await page.waitForFunction(() => document.querySelector('[data-testid="notification-settings"] button[type="submit"]')?.disabled === true);
      const stored = backend.state.notifications;
      assert.deepEqual([stored.mailboxId, stored.language, stored.assignment, stored.answer, stored.escalation, stored.version],
        ['00000000-0000-4000-8000-0000000ddddd', 'en', true, false, true, 1]);
      // Taking the mailbox away switches every occasion off with it.
      await form.getByLabel('Absender').selectOption({ label: 'Kein Postfach gewählt' });
      assert.equal(await form.locator('input[data-kind="assignment"]').isChecked(), false);
      await form.getByRole('button', { name: 'Speichern' }).click();
      await page.waitForFunction(() => document.querySelector('[data-testid="notification-settings"] button[type="submit"]')?.disabled === true);
      assert.deepEqual([backend.state.notifications.mailboxId, backend.state.notifications.assignment, backend.state.notifications.version], [null, false, 2]);
    });
  });

  test('a concurrent change reloads the settings and says so', async () => {
    await withApp({ prepare: (backend) => { withRight(backend); withMailbox(backend); } }, async (page, backend) => {
      const form = page.getByTestId('notification-settings');
      await form.waitFor();
      await form.getByLabel('Sprache der Mails').selectOption('en');
      Object.assign(backend.state.notifications, { language: 'de', version: 5 });
      await form.getByRole('button', { name: 'Speichern' }).click();
      // The notice must still be there once the current settings have replaced the draft (TASK-198).
      await page.waitForFunction(() => [...document.querySelectorAll('[data-testid="notification-settings"] select')].some((select) => select.value === 'de'));
      await page.getByText('Die Einstellungen wurden inzwischen geändert.').waitFor({ timeout: 5000 });
      assert.equal(backend.state.notifications.version, 5, 'nothing was stored');
    });
  });

  test('the list shows state and reason per person and never an address', async () => {
    await withApp({ prepare: (backend) => {
      withRight(backend);
      const items = [
        ['sent', null, 'anna', 'assignment'], ['skipped', 'no_read_right', 'ben', 'escalation'], ['uncertain', 'notifications.send_interrupted', 'nora', 'answer'],
        ['failed', 'helpdesk.connection_failed', null, 'answer'],
      ];
      items.forEach(([state, reason, recipient, kind], index) => backend.state.notifications.items.push({ id: `00000000-0000-4000-8000-00000000a00${index}`, position: index + 1,
        kind, state, reason, recipient, attempts: 1, createdAt: '2026-12-29T10:00:00Z', sentAt: null }));
    } }, async (page) => {
      const table = page.getByTestId('notification-table');
      await table.waitFor();
      assert.equal(await table.locator('tbody tr').count(), 4);
      assert.match(await table.locator('tbody tr').first().innerText(), /Kundenantwort[\s\S]*Fehlgeschlagen[\s\S]*Keine Verbindung zum Mailserver/);
      assert.match(await table.locator('tr[data-state="skipped"]').innerText(), /SLA Eskalation[\s\S]*Nicht gesendet[\s\S]*darf das Ticket nicht lesen/);
      assert.match(await table.locator('tr[data-state="uncertain"]').innerText(), /Unsicher[\s\S]*unklar/);
      assert.match(await table.locator('tr[data-state="failed"]').innerText(), /Unbekannt/);
      assert.doesNotMatch(await table.innerText(), /@/);
    });
  });

  test('older notifications are loaded page by page', async () => {
    await withApp({ prepare: (backend) => {
      withRight(backend);
      for (let index = 1; index <= 55; index += 1) backend.state.notifications.items.push({ id: `00000000-0000-4000-8000-0000000b${String(index).padStart(4, '0')}`, position: index,
        kind: 'assignment', state: 'sent', reason: null, recipient: 'anna', attempts: 1, createdAt: '2026-12-29T10:00:00Z', sentAt: '2026-12-29T10:00:01Z' });
    } }, async (page) => {
      const table = page.getByTestId('notification-table');
      await table.waitFor();
      assert.equal(await table.locator('tbody tr').count(), 50);
      await page.getByRole('button', { name: 'Ältere laden' }).click();
      await page.waitForFunction(() => document.querySelectorAll('[data-testid="notification-table"] tbody tr').length === 55);
      await page.getByText('Keine älteren Benachrichtigungen.').waitFor();
    });
  });
});

describe('mail address of an account', () => {
  test('the address is changed in the row, normalised by the server and removed when left empty', async () => {
    await withApp({ hash: '#/accounts', ready: '[data-testid="account-table"]' }, async (page, backend) => {
      const ben = backend.state.accounts.find((account) => account.username === 'ben');
      await (await rowAction(page, 'ben', 'Mailadresse von ben ändern')).click();
      assert.equal(await page.getByLabel('Mailadresse von ben').evaluate((input) => input === document.activeElement), true, 'the field has the focus');
      await page.getByLabel('Mailadresse von ben').fill('Ben.Leser@Firma.Example');
      await page.getByRole('button', { name: 'Speichern' }).click();
      await page.getByText('Mailadresse von ben gespeichert.').waitFor();
      assert.equal(ben.email, 'ben.leser@firma.example');
      await page.locator('tr', { hasText: 'ben' }).getByText('ben.leser@firma.example').waitFor();
      await page.getByTestId('accounts-audit').getByText('Mailadresse von ben geändert').waitFor();

      await (await rowAction(page, 'ben', 'Mailadresse von ben ändern')).click();
      await page.getByLabel('Mailadresse von ben').fill('');
      await page.getByRole('button', { name: 'Speichern' }).click();
      await page.getByText('Mailadresse von ben gespeichert.').waitFor();
      assert.equal(ben.email, null);
      await page.getByTestId('accounts-audit').getByText('Mailadresse von ben entfernt').waitFor();
    });
  });

  test('a malformed address is refused with the field and the focus kept', async () => {
    await withApp({ hash: '#/accounts', ready: '[data-testid="account-table"]' }, async (page, backend) => {
      await (await rowAction(page, 'ben', 'Mailadresse von ben ändern')).click();
      await page.getByLabel('Mailadresse von ben').fill('keine adresse');
      await page.getByRole('button', { name: 'Speichern' }).click();
      await page.getByText('Das ist keine einfache Mailadresse').waitFor();
      assert.equal(await page.getByLabel('Mailadresse von ben').inputValue(), 'keine adresse', 'the input is kept');
      assert.equal(await page.getByLabel('Mailadresse von ben').evaluate((input) => input === document.activeElement), true);
      assert.equal(backend.state.accounts.find((account) => account.username === 'ben').email, undefined);
    });
  });
});
