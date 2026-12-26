import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { ANNA, BEN, createBackend } from './backend.mjs';
import { launch, open, openAdmin, startServer } from './support.mjs';

// TASK-187 (DEC-204): wiki and requirements are reached from their project, the administration folds into subgroups, name,
// language, display and logout sit in the account menu, and on a phone the navigation waits behind a menu button.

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

async function withApp({ backend = createBackend(), as = ANNA, viewport, hash = '' }, body) {
  const session = await open(browser, `${base()}${hash}`, {
    ...(viewport ? { viewport } : {}),
    setup: (context, page) => backend.install(context, page, { as }),
  });
  try {
    await session.page.waitForSelector('.shell main h1');
    await body(session.page, backend);
    assert.deepEqual(session.problems.filter((text) => !/Failed to load resource/.test(text)), [], 'no console warnings, errors or page errors');
  } finally {
    await session.context.close();
  }
}

// Ben reads in the group "Lesen"; the actions given here replace what that group allows.
function reading(...actions) {
  const backend = createBackend();
  backend.group('Lesen').actions = actions.map((action) => ({ action, projectId: null }));
  return backend;
}

const areas = (page) => page.getByRole('navigation', { name: 'Bereiche des Projekts' }).getByRole('link');
const main = (page) => page.getByRole('navigation', { name: 'Hauptnavigation' });
const current = (page) => page.getByRole('navigation', { name: 'Bereiche des Projekts' }).locator('[aria-current=page]').innerText();
const focused = (page) => page.evaluate(() => document.activeElement?.textContent?.trim());

// The entries appear as the answers of the lists arrive.
async function areasBecome(page, expected) {
  await page.waitForFunction((names) => JSON.stringify([...document.querySelectorAll('main nav.tabs a')].map((a) => a.textContent)) === names,
    JSON.stringify(expected));
}

describe('project context', () => {
  test('the main navigation leaves wiki and requirements to the project, which offers them beside its own areas', async () => {
    const backend = reading('project.read', 'ticket.read', 'wiki.read', 'requirement.read');
    await withApp({ backend, as: BEN }, async (page) => {
      assert.deepEqual(await main(page).locator('.nav-main a').allInnerTexts(), ['Start', 'Projekte', 'Suche', 'Prüfwarteschlange', 'SLA Eskalationen', 'Zeiten']);
      assert.equal(await main(page).getByRole('link', { name: 'Wiki', exact: true }).count(), 0);
      assert.equal(await main(page).getByRole('link', { name: 'Anforderungen', exact: true }).count(), 0);

      await page.goto(`${base()}#/projects/${backend.project.id}`);
      const all = ['Tickets', 'Wiki', 'Anforderungen', 'Mitglieder', 'Tags', 'Git'];
      await areasBecome(page, all);
      assert.equal(await current(page), 'Tickets');

      await areas(page).filter({ hasText: 'Wiki' }).click();
      await page.getByRole('heading', { level: 1, name: 'Wiki' }).waitFor();
      assert.match(page.url(), new RegExp(`#/wiki/${backend.project.id}$`));
      await areasBecome(page, all);
      assert.equal(await current(page), 'Wiki');
      assert.equal(await main(page).getByRole('link', { name: 'Projekte', exact: true }).getAttribute('aria-current'), 'page');

      await areas(page).filter({ hasText: 'Anforderungen' }).click();
      await page.getByRole('heading', { level: 1, name: 'Anforderungen' }).waitFor();
      assert.match(page.url(), new RegExp(`#/requirements/${backend.project.id}$`));
      await areasBecome(page, all);
      assert.equal(await current(page), 'Anforderungen');
    });
  });

  test('without wiki and requirement rights neither is offered', async () => {
    await withApp({ as: BEN }, async (page, backend) => {
      await page.goto(`${base()}#/projects/${backend.project.id}`);
      await areasBecome(page, ['Tickets', 'Mitglieder', 'Tags', 'Git']);
      await page.waitForTimeout(300);
      await areasBecome(page, ['Tickets', 'Mitglieder', 'Tags', 'Git']);
    });
  });

  test('with access to the wiki but not to the project the lists of all projects still lead there', async () => {
    const backend = reading('wiki.read');
    await withApp({ backend, as: BEN, hash: '#/projects' }, async (page) => {
      await page.getByRole('link', { name: 'Wikis aller Projekte' }).click();
      await page.getByTestId('wiki-project').getByRole('link').click();
      await page.getByRole('heading', { level: 1, name: 'Wiki' }).waitFor();
      await areasBecome(page, ['Wiki']);
      await page.waitForTimeout(300);
      await areasBecome(page, ['Wiki']);
    });
  });
});

describe('administration and account menu', () => {
  test('the administration opens from the keyboard into subgroups and is open on its own pages', async () => {
    await withApp({}, async (page) => {
      const toggle = page.getByRole('button', { name: 'Verwaltung' });
      assert.equal(await toggle.getAttribute('aria-expanded'), 'false');
      assert.equal(await page.getByRole('link', { name: 'Konten' }).count(), 0);
      await toggle.focus();
      await page.keyboard.press('Enter');
      assert.equal(await toggle.getAttribute('aria-expanded'), 'true');
      assert.deepEqual(await page.getByRole('group', { name: 'Menschen' }).getByRole('link').allInnerTexts(), ['Konten', 'Gruppen und Rechte']);
      await page.keyboard.press('Tab');
      assert.equal(await focused(page), 'Konten');
      await page.keyboard.press('Enter');
      await page.waitForSelector('h1:has-text("Konten")');
      await page.goto(`${base()}#/appearance`);
      await page.reload();
      await page.waitForSelector('.shell main h1');
      assert.equal(await toggle.getAttribute('aria-expanded'), 'true');
      assert.equal(await page.getByRole('group', { name: 'System' }).getByRole('link', { name: 'Erscheinungsbild' }).getAttribute('aria-current'), 'page');
    });
  });

  test('the account menu carries name, language, display and logout and closes with Escape or elsewhere', async () => {
    await withApp({}, async (page) => {
      const trigger = page.getByRole('button', { name: 'Konto: Anna Admin' });
      const panel = page.getByRole('group', { name: 'Konto' });
      assert.equal(await panel.count(), 0);
      await trigger.focus();
      await page.keyboard.press('Enter');
      await panel.waitFor();
      assert.equal(await trigger.getAttribute('aria-expanded'), 'true');
      await page.keyboard.press('Tab');
      assert.equal(await page.evaluate(() => document.activeElement?.id), 'language');
      await page.keyboard.press('Escape');
      assert.equal(await panel.count(), 0);
      assert.equal(await page.evaluate(() => document.activeElement?.classList.contains('account-trigger')), true);

      await trigger.click();
      await panel.getByRole('button', { name: 'Abmelden' }).waitFor();
      await page.locator('main h1').click();
      assert.equal(await panel.count(), 0);
    });
  });
});

describe('phone', () => {
  test('at 360 pixels the navigation waits behind a menu button and no entry is cut off', async () => {
    await withApp({ viewport: { width: 360, height: 700 } }, async (page, backend) => {
      const button = page.getByRole('button', { name: 'Menü' });
      assert.equal(await page.getByRole('link', { name: 'Projekte', exact: true }).count(), 0);
      await button.focus();
      await page.keyboard.press('Enter');
      assert.equal(await button.getAttribute('aria-expanded'), 'true');
      await openAdmin(page);
      const cut = await page.evaluate(() => [...document.querySelectorAll('#main-nav a, #main-nav button')]
        .filter((entry) => {
          const box = entry.getBoundingClientRect();
          return box.width === 0 || box.left < 0 || box.right > window.innerWidth || entry.scrollWidth > entry.clientWidth + 1;
        }).map((entry) => entry.textContent));
      assert.deepEqual(cut, []);
      assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), 'no horizontal scrolling');

      // The last entry is reachable also when the open menu is taller than the window.
      await page.getByRole('link', { name: 'KI', exact: true }).or(page.getByRole('link', { name: 'Git', exact: true })).last().scrollIntoViewIfNeeded();

      await page.keyboard.press('Escape');
      assert.equal(await button.getAttribute('aria-expanded'), 'false');
      assert.equal(await page.evaluate(() => document.activeElement?.classList.contains('menu-button')), true);

      await button.click();
      await page.getByRole('link', { name: 'Projekte', exact: true }).click();
      await page.waitForSelector('h1:has-text("Projekte")');
      assert.equal(await button.getAttribute('aria-expanded'), 'false');

      await page.getByRole('button', { name: 'Konto: Anna Admin' }).click();
      const panel = await page.getByRole('group', { name: 'Konto' }).boundingBox();
      assert.ok(panel !== null && panel.x >= 0 && panel.x + panel.width <= 360, JSON.stringify(panel));
      await page.keyboard.press('Escape');

      // The areas of an opened project wrap, so none of them runs out of sight.
      await page.goto(`${base()}#/projects/${backend.project.id}`);
      await areas(page).filter({ hasText: 'Rechte' }).waitFor();
      const hidden = await page.evaluate(() => [...document.querySelectorAll('main nav.tabs a')]
        .filter((entry) => entry.getBoundingClientRect().left < 0 || entry.getBoundingClientRect().right > window.innerWidth)
        .map((entry) => entry.textContent));
      assert.deepEqual(hidden, []);
    });
  });
});
