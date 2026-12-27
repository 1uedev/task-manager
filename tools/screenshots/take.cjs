// Screenshots of the current interface with the demonstration data (TASK-152). Needs a running application with
// `demo seed --profile demo`, tools/demo/git-examples.sql and tools/screenshots/prepare.py, and Playwright with Chromium.
// Usage: TASK_MANAGER_URL=http://localhost:8080 TASK_MANAGER_DEMO_PASSWORD=... node tools/screenshots/take.cjs OUTPUT_DIR
// The pictures are taken at 1280 x 860 pixels (mobile 320 pixels wide); reduce.py shrinks them to 256 colors afterwards.
const { chromium } = require('playwright');
const base = (process.env.TASK_MANAGER_URL || 'http://localhost:8080').replace(/\/$/, '');
const password = process.env.TASK_MANAGER_DEMO_PASSWORD;
const out = process.argv[2];
if (!password || !out) {
  console.error('usage: TASK_MANAGER_DEMO_PASSWORD=... node take.cjs OUTPUT_DIR');
  process.exit(2);
}

async function person(browser, username, options = {}) {
  const context = await browser.newContext({
    viewport: options.viewport || { width: 1280, height: 860 }, deviceScaleFactor: 1, locale: 'de-DE',
    colorScheme: options.dark ? 'dark' : 'light',
  });
  if (options.language) {
    await context.addInitScript((language) => localStorage.setItem('taskmanager.language', language), options.language);
  }
  const state = { context, page: await context.newPage() };
  await state.page.goto(base + '/');
  if (!username) {
    // The login page loads the public appearance after the first paint; without this wait the picture shows the
    // placeholder letter instead of the example logo (TASK-154). No logo within 10 seconds ends the run with an error.
    await waitForLogo(state.page);
  }
  if (username) {
    await state.page.getByLabel(/^(Anmeldename|User name)/).fill(username);
    await state.page.getByLabel(/^(Passwort|Password)/).fill(password);
    await state.page.getByRole('button', { name: /^(Anmelden|Sign in)$/ }).click();
    await state.page.getByLabel(/^(Passwort|Password)/).waitFor({ state: 'detached' });
    await state.page.waitForLoadState('networkidle');
  }
  return state;
}

async function waitForLogo(page) {
  const logo = page.locator('.brand img.brand-logo');
  await logo.waitFor({ state: 'visible', timeout: 10000 });
  await page.waitForFunction((image) => image.complete && image.naturalWidth > 0, await logo.elementHandle(),
    { timeout: 10000 });
  await page.waitForLoadState('networkidle');
}

// Every picture opens its address in a fresh tab of the same session, so unsaved input of the previous picture never
// holds the next one back.
async function shot(state, name, hash, action, fullPage = false) {
  if (hash !== null) {
    const fresh = await state.context.newPage();
    fresh.on('dialog', (dialog) => dialog.accept());
    await state.page.close();
    state.page = fresh;
    await state.page.goto(`${base}/#/${hash}`);
    await state.page.waitForLoadState('networkidle');
    await state.page.waitForTimeout(800);
  }
  if (action) {
    await action(state.page);
    await state.page.waitForLoadState('networkidle');
    await state.page.waitForTimeout(800);
  }
  await state.page.screenshot({ path: `${out}/${name}.png`, fullPage });
  console.log(name);
}

// Reads through the page, because the session cookie carries `Secure` and only the browser sends it to http://localhost.
async function get(state, path) {
  return state.page.evaluate(async (target) => {
    const answer = await fetch(target, { headers: { Accept: 'application/json' } });
    if (!answer.ok) throw new Error(`${target}: ${answer.status}`);
    return answer.json();
  }, `/api/v1${path}`);
}

(async () => {
  const browser = await chromium.launch();
  const visitor = await person(browser, null);
  await shot(visitor, '01-anmeldung', null);
  const visitorEnglish = await person(browser, null, { language: 'en' });
  await shot(visitorEnglish, '36-anmeldung-englisch', null);
  await visitorEnglish.context.close();

  const admin = await person(browser, 'admin');
  const projects = Object.fromEntries((await get(admin, '/projects')).map((p) => [p.key, p.id]));
  const { HELP, WEB } = projects;
  const wiki = (await get(admin, `/wiki/projects/${HELP}/pages`)).pages.find((p) => p.parentId === null).id;
  const requirement = (await get(admin, `/requirements/projects/${HELP}/requirements`)).items.find((r) => r.key === 'ANF-1').id;

  await shot(admin, '02-start', '');
  await shot(admin, '03-projekte', 'projects');
  await shot(admin, '04-ticketliste', `projects/${HELP}`);
  await shot(admin, '05-ticket', `projects/${HELP}/tickets/1`, null, true);
  await shot(admin, '06-ki-zusammenfassung', `projects/${HELP}/tickets/1`, async (page) => {
    await page.getByRole('button', { name: 'Zusammenfassen' }).click();
    await page.getByRole('heading', { name: 'Sachstand' }).waitFor();
  });
  await shot(admin, '07-portalantwort-ki-entwurf', `projects/${HELP}/tickets/1`, async (page) => {
    await page.getByRole('button', { name: 'Im Portal antworten' }).click();
    await page.getByRole('button', { name: 'Entwurf mit KI' }).click();
    await page.getByText('Der Entwurf steht im Textfeld.', { exact: false }).waitFor();
  }, true);
  await shot(admin, '08-projekt-konfiguration', `projects/${HELP}/settings`, async (page) => {
    await page.getByRole('tab', { name: 'Status und Abläufe' }).click();
  }, true);
  await shot(admin, '09-projekt-rechte', `projects/${HELP}/rights`, async (page) => {
    await page.getByLabel('Gruppe').selectOption({ label: 'Projektleitung' });
  }, true);
  await shot(admin, '10-projekt-git', `projects/${WEB}/git`);
  await shot(admin, '11-suche', 'search/all?q=Drucker');
  await shot(admin, '12-board', 'board');
  await shot(admin, '13-zeiten', 'time', null, true);
  await shot(admin, '14-wiki', `wiki/${HELP}/${wiki}`);
  await shot(admin, '15-wiki-ki-ueberarbeitung', `wiki/${HELP}/${wiki}`, async (page) => {
    await page.getByRole('button', { name: 'Bearbeiten', exact: true }).click();
    await page.getByRole('button', { name: 'Mit KI überarbeiten' }).click();
    await page.getByRole('button', { name: 'In den Editor übernehmen' }).waitFor();
  }, true);
  await shot(admin, '16-anforderungen', `requirements/${HELP}`);
  await shot(admin, '17-anforderung', `requirements/${HELP}/${requirement}`, null, true);
  await shot(admin, '18-anforderung-ki-pruefung', `requirements/${HELP}/${requirement}`, async (page) => {
    await page.getByRole('button', { name: 'Mit KI prüfen' }).click();
    await page.getByText('Nicht messbar', { exact: false }).first().waitFor();
  }, true);
  await shot(admin, '19-konten', 'accounts', null, true);
  await shot(admin, '20-gruppen', 'groups');
  await shot(admin, '21-helpdesk', 'helpdesk', null, true);
  await shot(admin, '22-pruefwarteschlange', 'inbox');
  await shot(admin, '23-servicefristen', 'sla', null, true);
  await shot(admin, '24-sla-eskalationen', 'escalations');
  await shot(admin, '25-hintergrundauftraege', 'jobs', null, true);
  await shot(admin, '26-tags', 'tags', null, true);
  await shot(admin, '27-erscheinungsbild', 'appearance', null, true);
  await shot(admin, '28-git', 'git', null, true);
  await shot(admin, '29-ki', 'ai', null, true);

  await shot(await person(browser, 'anna', { language: 'en' }), '30-englisch-ticket', `projects/${HELP}/tickets/1`);
  await shot(await person(browser, 'anna', { dark: true }), '31-dunkel-projekt', `projects/${WEB}`);
  await shot(await person(browser, 'ben', { viewport: { width: 320, height: 720 } }), '32-mobil-ticket', `projects/${WEB}/tickets/2`);
  const lea = await person(browser, 'lea.nordwerk');
  await shot(lea, '33-portal-liste', '', null, true);
  await shot(lea, '34-portal-anfrage', '', async (page) => {
    await page.getByText('Drucker im zweiten Stock').first().click();
  }, true);
  await shot(await person(browser, 'tom.suedtechnik', { language: 'en' }), '35-portal-englisch', '');
  await browser.close();
})().catch((error) => {
  console.error(error);
  process.exit(1);
});
