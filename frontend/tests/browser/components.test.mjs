import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { ANNA, createBackend } from './backend.mjs';
import { launch, open, rowAction, startServer } from './support.mjs';

// TASK-180: the shared parts of wave 2 of the interface rework, tried on the pages "Konten" and "Erscheinungsbild": the levels
// of actions, the menu of a row, the question before a step, the sortable table and the dialog for a new account.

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

async function withPage(hash, prepare, body, options = {}) {
  const backend = createBackend();
  prepare?.(backend);
  const session = await open(browser, `${base()}${hash}`, { locale: 'de-DE', ...options, setup: (context, page) => backend.install(context, page, { as: ANNA }) });
  try {
    await session.page.waitForSelector('.shell main h1');
    await body(session.page, backend);
    assert.deepEqual(session.problems.filter((text) => !/Failed to load resource/.test(text)), [], 'no console warnings, errors or page errors');
  } finally {
    await session.context.close();
  }
}

const directory = (backend) => {
  backend.state.accounts.push({ id: '00000000-0000-4000-8000-0000000000bb', username: 'emil', displayName: 'Emil Verzeichnis', password: 'unbekannt', active: true,
    passwordChangeRequired: false, createdAt: '2026-10-22T08:00:00Z', authKind: 'ldap', loginDelayedUntil: null });
  backend.ben.delayedUntil = '2026-10-23T20:00:00Z';
};

// The enabled buttons of the page that look like the main action.
const primaries = (page) => page.locator('main').evaluate((main) => [...main.ownerDocument.querySelectorAll('main button, dialog button')]
  .filter((button) => !button.disabled && button.checkVisibility() && !button.matches(
    '.secondary, .tertiary, .destructive, .link-button, .swatch-button, .sort, .menu-trigger, [role="menuitem"], .segmented button'))
  .map((button) => button.textContent.trim()));

const focused = (page) => page.evaluate(() => (document.activeElement?.getAttribute('aria-label') ?? document.activeElement?.textContent ?? '').trim());
const accountTable = (page) => page.getByTestId('account-table');
const names = (page) => accountTable(page).locator('tbody tr td:first-child').allInnerTexts();

describe('action levels', () => {
  test('the accounts page has exactly one main action, also with its panels open', async () => {
    await withPage('#/accounts', directory, async (page) => {
      await accountTable(page).waitFor();
      assert.deepEqual(await primaries(page), ['Neues Konto anlegen']);
      await page.getByTestId('ldap-panel').locator('summary').click();
      await page.getByLabel('Adresse des Verzeichnisses').waitFor();
      assert.deepEqual(await primaries(page), ['Neues Konto anlegen']);
    });
  });

  test('the appearance page offers no main action until something changed', async () => {
    await withPage('#/appearance', null, async (page) => {
      await page.getByTestId('mail-template').getByTestId('mail-part-greeting').waitFor();
      assert.deepEqual(await primaries(page), []);
      await page.getByRole('button', { name: 'Grün' }).click();
      assert.deepEqual(await primaries(page), ['Für alle speichern']);
    });
  });
});

describe('the account table', () => {
  test('every account is one line with its actions in a menu', async () => {
    await withPage('#/accounts', directory, async (page) => {
      await accountTable(page).waitFor();
      const heights = await accountTable(page).locator('tbody tr').evaluateAll((rows) => rows.map((row) => row.getBoundingClientRect().height));
      assert.ok(heights.length >= 3);
      for (const height of heights) assert.ok(height <= 56, `row height ${height}`);
      // Two state marks in one row stay side by side when the room gets narrow; the table scrolls instead (TASK-190).
      const size = page.viewportSize();
      await page.setViewportSize({ width: 820, height: size.height });
      const narrow = await accountTable(page).locator('tbody tr').evaluateAll((rows) => rows.map((row) => row.getBoundingClientRect().height));
      for (const height of narrow) assert.ok(height <= 56, `row height at 820px ${height}`);
      await page.setViewportSize(size);
      assert.equal(await accountTable(page).locator('tbody button').count(), heights.length, 'one button per row');
      assert.equal(await accountTable(page).locator('thead th').first().evaluate((head) => getComputedStyle(head).position), 'sticky');
    });
  });

  test('login name, display name and state sort, and the direction is named', async () => {
    await withPage('#/accounts', directory, async (page) => {
      await accountTable(page).waitFor();
      const loaded = await names(page);
      const head = (label) => accountTable(page).locator('thead th', { hasText: label });
      const collate = (list) => [...list].sort((a, b) => a.localeCompare(b, 'de', { sensitivity: 'base', numeric: true }));
      assert.equal(await head('Anmeldename').getAttribute('aria-sort'), null);
      await head('Anmeldename').getByRole('button').click();
      assert.equal(await head('Anmeldename').getAttribute('aria-sort'), 'ascending');
      assert.deepEqual(await names(page), collate(loaded));
      await head('Anmeldename').getByRole('button').click();
      assert.equal(await head('Anmeldename').getAttribute('aria-sort'), 'descending');
      assert.deepEqual(await names(page), collate(loaded).reverse());

      for (const [label, column] of [['Anzeigename', 2], ['Mailadresse', 3], ['Zustand', 4]]) {
        await head(label).getByRole('button').click();
        assert.equal(await head(label).getAttribute('aria-sort'), 'ascending');
        assert.equal(await head('Anmeldename').getAttribute('aria-sort'), null, 'only one column is sorted');
        const values = await accountTable(page).locator(`tbody tr td:nth-child(${column})`).allInnerTexts();
        assert.deepEqual(values, collate(values), label);
      }
    });
  });
});

test('the display name can be changed on a narrow screen', async () => {
  await withPage('#/accounts', directory, async (page, backend) => {
    await (await rowAction(page, 'ben', 'Anzeigename von ben ändern')).click();
    await page.getByLabel('Anzeigename von ben').fill('Benedikt');
    await page.getByRole('button', { name: 'Speichern', exact: true }).click();
    await page.getByText('Der Anzeigename von ben ist geändert.').waitFor();
    assert.equal(backend.ben.displayName, 'Benedikt');
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), 'the page itself does not scroll sideways');
  }, { viewport: { width: 360, height: 640 } });
});

describe('the menu of a row', () => {
  test('is used with the keyboard alone and returns to its button', async () => {
    await withPage('#/accounts', directory, async (page) => {
      const trigger = page.getByRole('button', { name: 'Aktionen für ben', exact: true });
      await trigger.focus();
      await page.keyboard.press('Enter');
      const menu = page.getByRole('menu', { name: 'Aktionen für ben' });
      await menu.waitFor();
      assert.equal(await trigger.getAttribute('aria-expanded'), 'true');
      const entries = await menu.getByRole('menuitem').allInnerTexts();
      assert.ok(entries.length >= 3, entries.join(', '));
      for (const entry of entries) assert.match(entry, /ben/, 'every entry names the account');
      assert.equal(await focused(page), entries[0]);
      await page.keyboard.press('ArrowDown');
      assert.equal(await focused(page), entries[1]);
      await page.keyboard.press('End');
      assert.equal(await focused(page), entries.at(-1));
      await page.keyboard.press('ArrowDown');
      assert.equal(await focused(page), entries[0], 'it goes round');
      await page.keyboard.press('ArrowUp');
      assert.equal(await focused(page), entries.at(-1));
      await page.keyboard.press('Home');
      assert.equal(await focused(page), entries[0]);
      await page.keyboard.press('Escape');
      assert.equal(await menu.count(), 0);
      assert.equal(await focused(page), 'Aktionen für ben');

      await page.keyboard.press('ArrowUp');
      assert.equal(await focused(page), entries.at(-1), 'the arrow up opens at the end');
      await page.keyboard.press('Tab');
      assert.equal(await page.getByRole('menu').count(), 0, 'Tab closes it');
      assert.notEqual(await focused(page), entries.at(-1));
    });
  });

  test('closes on a click elsewhere, and only one is open', async () => {
    await withPage('#/accounts', directory, async (page) => {
      await page.getByRole('button', { name: 'Aktionen für ben', exact: true }).click();
      await page.getByRole('button', { name: 'Aktionen für anna', exact: true }).click();
      assert.equal(await page.getByRole('menu').count(), 1);
      await page.getByRole('heading', { name: 'Konten', exact: true }).click();
      assert.equal(await page.getByRole('menu').count(), 0);
    });
  });

  test('lies above the table, also at the last row and on a narrow screen', async () => {
    await withPage('#/accounts', directory, async (page) => {
      await page.getByRole('button', { name: 'Aktionen für emil', exact: true }).click();
      const box = await page.getByRole('menu').boundingBox();
      assert.ok(box.x >= 0 && box.x + box.width <= 360 && box.y >= 0 && box.y + box.height <= 640, JSON.stringify(box));
      const covered = await page.getByRole('menu').evaluate((menu) => [...menu.querySelectorAll('[role="menuitem"]')].filter((entry) => {
        const rect = entry.getBoundingClientRect();
        return !entry.contains(document.elementFromPoint(rect.left + rect.width / 2, rect.top + rect.height / 2));
      }).length);
      assert.equal(covered, 0);
    }, { viewport: { width: 360, height: 640 } });
  });
});

describe('the question before a step', () => {
  test('starts on the harmless button, is cancelled by Escape and returns to where it was opened', async () => {
    await withPage('#/accounts', directory, async (page, backend) => {
      await (await rowAction(page, 'emil', 'emil auf lokales Konto umstellen')).click();
      const dialog = page.getByRole('dialog', { name: 'Umstellung von emil bestätigen' });
      await dialog.waitFor();
      assert.equal(await focused(page), 'Abbrechen');
      await page.keyboard.press('Escape');
      assert.equal(await dialog.count(), 0);
      assert.equal(await focused(page), 'Aktionen für emil');
      assert.equal(backend.state.accounts.find((item) => item.username === 'emil').authKind, 'ldap');
    });
  });

  test('asks before the appearance and the mail template are reset, and Escape changes nothing', async () => {
    await withPage('#/appearance', (backend) => { backend.state.appearance.name = 'Nordlicht'; backend.state.mailTemplate.de = { greeting: 'Hallo {{contact.name}},', signature: 'Gruß', footer: '' }; }, async (page, backend) => {
      for (const [button, title] of [['Alles zurücksetzen', 'Alles zurücksetzen'], ['Eingebaute Vorlage verwenden', 'Eingebaute Vorlage verwenden']]) {
        const trigger = page.getByRole('button', { name: button, exact: true });
        await trigger.focus();
        await page.keyboard.press('Enter');
        const dialog = page.getByRole('dialog', { name: title });
        await dialog.waitFor();
        assert.equal(await focused(page), 'Abbrechen');
        await page.keyboard.press('Escape');
        assert.equal(await dialog.count(), 0);
        assert.equal(await focused(page), button);
      }
      assert.equal(backend.state.requests.filter((item) => item.method === 'DELETE').length, 0);
    });
  });
});

describe('the dialog for a new account', () => {
  test('a late refusal of a cancelled dialog is not shown in the next one, a late success keeps its password', async () => {
    await withPage('#/accounts', null, async (page) => {
      for (const [name, late] of [['ben', null], ['dora', 'success']]) {
        let release;
        const held = new Promise((resolve) => { release = resolve; });
        const accounts = (url) => url.pathname === '/api/v1/accounts';
        const hold = async (route) => {
          if (route.request().method() === 'POST') await held;
          await route.fallback();
        };
        await page.route(accounts, hold);
        await page.getByRole('button', { name: 'Neues Konto anlegen' }).click();
        const dialog = page.getByRole('dialog', { name: 'Neues Konto anlegen' });
        await dialog.getByLabel(/^Anmeldename/).fill(name);
        await dialog.getByRole('button', { name: 'Konto anlegen', exact: true }).click();
        await page.keyboard.press('Escape');
        await page.getByRole('button', { name: 'Neues Konto anlegen' }).click();
        await dialog.getByLabel(/^Anmeldename/).fill('zweite');
        const answered = page.waitForResponse((response) => response.request().method() === 'POST');
        release();
        await answered;
        if (late === 'success') await page.getByTestId('one-time').waitFor();
        else await page.waitForTimeout(300);
        assert.equal(await dialog.getByLabel(/^Anmeldename/).inputValue(), 'zweite', `${name}: the open dialog keeps its input`);
        assert.equal(await dialog.getByText('Diesen Anmeldenamen gibt es schon.').count(), 0, name);
        await page.keyboard.press('Escape');
        await page.unroute(accounts, hold);
      }
    });
  });

  test('names a refused name at the field, puts the focus there and forgets the input when cancelled', async () => {
    await withPage('#/accounts', null, async (page, backend) => {
      const start = page.getByRole('button', { name: 'Neues Konto anlegen' });
      await start.click();
      const dialog = page.getByRole('dialog', { name: 'Neues Konto anlegen' });
      const field = dialog.getByLabel(/^Anmeldename/);
      await field.fill('BEN');
      await dialog.getByRole('button', { name: 'Konto anlegen', exact: true }).click();
      await dialog.getByText('Diesen Anmeldenamen gibt es schon.').waitFor();
      assert.equal(await field.getAttribute('aria-invalid'), 'true');
      assert.equal(await field.evaluate((input) => input === document.activeElement), true);
      await page.keyboard.press('Escape');
      assert.equal(await dialog.count(), 0);
      assert.equal(await focused(page), 'Neues Konto anlegen');
      await page.keyboard.press('Enter');
      assert.equal(await field.inputValue(), '');
      assert.equal(await dialog.getByText('Diesen Anmeldenamen gibt es schon.').count(), 0);
      assert.equal(backend.state.requests.filter((item) => item.method === 'POST' && item.path === '/api/v1/accounts').length, 1);
    });
  });
});
