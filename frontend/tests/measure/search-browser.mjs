// Browser measurement of the search (TASK-104, DEC-134, rule 7): from the trigger (the click on "Suchen" or Enter in the
// quick search) until the first page of the answer is visible, 200 repetitions per class against a running installation
// with the reference data set. Each repetition opens its area anew, so that no earlier answer can count as the new one.
// The time is taken in this process around the click and the wait for the visible result; it includes the protocol of the
// browser automation and is an upper bound of what a person sees. Only synthetic reference accounts are used. A class meets
// its target only with valid repetitions (TASK-110, H4): an answer without a hit where hits must be is no valid value, and the
// run ends with status 1 when a class does not meet its target, has no value or a page error happened (TASK-168, F1; the rule
// is tests/measure/rules.ts). --commit and --build name the measured build (H5).
//
//   TASK_MANAGER_URL=http://localhost:8080 TASK_MANAGER_DEMO_PASSWORD=... TASKMANAGER_BROWSER=/path/to/chromium \
//     npm run measure:search -- --repetitions 200 --user ref001 --out ../demo-results --commit 0123abc --build "./mvnw -Djava.version=21 package"
import { mkdir, writeFile } from 'node:fs/promises';
import { join } from 'node:path';
import { performance } from 'node:perf_hooks';
import { parseArgs } from 'node:util';
import { chromium } from 'playwright-core';
import { BROWSER_CLASSES, conclude, emptyShareOf, round } from './rules.ts';
import { runClass } from './runner.ts';

const { values: options } = parseArgs({
  options: {
    repetitions: { type: 'string', default: '200' },
    user: { type: 'string', default: 'ref001' },
    out: { type: 'string', default: process.env.TASK_MANAGER_RESULTS ?? 'results' },
    warmup: { type: 'string', default: '10' },
    commit: { type: 'string', default: process.env.TASK_MANAGER_COMMIT ?? '' },
    build: { type: 'string', default: process.env.TASK_MANAGER_BUILD ?? '' },
    // What lies between browser and server, named in the result (TASK-134): "loopback" or the emulated LAN link.
    network: { type: 'string', default: process.env.TASK_MANAGER_NETWORK ?? '' },
    // The share of the attempts that may fail or show no hit. The reference stock has 2,000 wiki pages and finds something nearly
    // always; the small stocks of the short profiles of the workflow need a larger share (never a larger target).
    'max-empty-share': { type: 'string', default: '0.05' },
  },
});
const base = (process.env.TASK_MANAGER_URL ?? 'http://localhost:8080').replace(/\/$/, '');
const password = process.env.TASK_MANAGER_DEMO_PASSWORD ?? '';
if (password.length < 12) throw new Error('TASK_MANAGER_DEMO_PASSWORD must hold the password of the reference accounts');
// A value that is no share stops the run before anything is measured (TASK-169, F5).
const emptyLimit = emptyShareOf(options['max-empty-share']);
const repetitions = Number(options.repetitions);
const warmup = Number(options.warmup);
const TARGET_MS = 1000;

// The vocabulary of tools/demo/demo.py: frequent topic words, so that most searches find something like real ones.
const TOPIC = ['abrechnung', 'anmeldung', 'archiv', 'auftrag', 'auswertung', 'bericht', 'bestellung', 'datenbank', 'dokument', 'drucker',
  'export', 'filter', 'formular', 'freigabe', 'import', 'kalender', 'kasse', 'katalog', 'konto', 'lager'];

let seed = 104;
const random = () => {
  seed = (seed * 1103515245 + 12345) % 2147483648;
  return seed / 2147483648;
};
const pick = (list) => list[Math.floor(random() * list.length)];

const visibleResult = 'main [aria-live=polite] :is(ul.item-list li, p.empty)';
// Where a hit shows: the first list of a search area, the lists of the areas of the overview.
const hitSelector = 'main [aria-live=polite] ul.item-list li';

/** Opens an address and waits until the application shows it, so no earlier page or answer is still on the screen (H3). */
async function openPage(page, hash) {
  await page.goto(`${base}/${hash}`);
  await page.waitForFunction((target) => location.hash === target && document.querySelector('.shell main h1') !== null, hash);
}

/** The classes: where the search starts, how it is triggered and what shows its first page. */
function classes(tickets) {
  const area = (name, hash, form) => ({
    name,
    // The class is about finding something: an answer of "Keine Treffer" shows no hit and is no valid value.
    needsHit: true,
    async prepare(page) {
      await openPage(page, '#/start');
      await openPage(page, hash);
      const search = page.getByRole('search', { name: form });
      await search.waitFor();
      // The area is opened anew: no result of an earlier repetition may be visible before the trigger.
      await page.waitForFunction((selector) => document.querySelector(selector) === null, `${visibleResult}, [data-testid=overview]`);
      await search.getByLabel('Suchtext').fill(pick(TOPIC));
    },
    trigger: (page) => page.getByRole('search', { name: form }).getByRole('button', { name: 'Suchen' }).click(),
    // The answer of this request: the overview after its loading state, an area with its first hit or "Keine Treffer".
    visible: (page) => page.waitForSelector(hash === '#/search/all' ? '[data-testid=overview]' : visibleResult),
  });
  return [
    area('Tickets ein Wort', '#/search/tickets', 'Tickets durchsuchen'),
    area('Wiki ein Wort', '#/search/wiki', 'Wiki durchsuchen'),
    area('Anforderung ein Wort', '#/search/requirements', 'Anforderungen durchsuchen'),
    area('Übersicht Alle', '#/search/all', 'Alles durchsuchen'),
    {
      name: 'Schnellsuche mit Kennung',
      // The page of the ticket itself is the hit.
      needsHit: false,
      ticket: null,
      async prepare(page) {
        await openPage(page, '#/start');
        this.ticket = pick(tickets);
        await page.getByRole('searchbox', { name: 'Schnellsuche' }).fill(this.ticket.key);
      },
      trigger: (page) => page.getByRole('searchbox', { name: 'Schnellsuche' }).press('Enter'),
      // Exactly the page of that ticket with its key as the start of the heading, never PLAT-10 for PLAT-1 (H3).
      visible(page) {
        return page.waitForFunction(({ key, path }) => {
          const heading = document.querySelector('main h1')?.textContent ?? '';
          return location.hash === path && (heading === key || heading.startsWith(`${key} · `));
        }, { key: this.ticket.key, path: `#/projects/${this.ticket.projectId}/tickets/${this.ticket.number}` });
      },
    },
  ];
}

const executablePath = process.env.TASKMANAGER_BROWSER;
const browser = await chromium.launch(executablePath ? { executablePath } : { channel: 'chrome' });
const context = await browser.newContext({ locale: 'de-DE', viewport: { width: 1280, height: 900 } });
const page = await context.newPage();
const problems = [];
page.on('pageerror', (error) => problems.push(error.message));
try {
  await page.goto(`${base}/`);
  await page.getByLabel(/^Anmeldename/).fill(options.user);
  await page.getByLabel(/^Passwort/).fill(password);
  await page.getByRole('button', { name: 'Anmelden' }).click();
  await page.waitForSelector('.shell main h1');

  // Keys of tickets the person reads, from the first page of a search through the session of the page.
  const tickets = await page.evaluate(async () => {
    const found = await fetch('/api/v1/search/tickets?limit=50', { credentials: 'include' }).then((response) => response.json());
    return found.items.map((item) => ({ key: item.key, projectId: item.projectId, number: item.number }));
  });
  if (tickets.length === 0) throw new Error('the person reads no ticket, the quick search cannot be measured');
  // The transport the browser sees (TASK-134): the time of a plain request to the health endpoint from inside the page, on
  // the connection the page keeps, so that a link with a fixed delay shows up in the same process that times the classes.
  const transport = await page.evaluate(async () => {
    const times = [];
    for (let index = 0; index < 60; index += 1) {
      const started = performance.now();
      await fetch(`/actuator/health/liveness?probe=${index}`, { cache: 'no-store' }).then((response) => response.text());
      if (index >= 10) times.push(performance.now() - started);
    }
    times.sort((a, b) => a - b);
    return { samples: times.length, p50_ms: times[Math.floor(times.length / 2)], max_ms: times[times.length - 1] };
  });
  console.log(`transport: ${transport.samples} requests of the page, p50 ${round(transport.p50_ms)} ms, max ${round(transport.max_ms)} ms`);
  const rows = [];
  for (const measured of classes(tickets)) {
    const row = await runClass(measured, page, { warmup, repetitions, target: TARGET_MS, hitSelector, log: console, emptyLimit });
    rows.push(row);
  }
  // The end of the run (TASK-168, F1): a class that misses its target, has too few values or no hit, and a page error make the
  // run fail, after its files are written, so that the script of the job stops with the evidence in place.
  const concluded = conclude(rows, problems, BROWSER_CLASSES, console);
  const result = { started: new Date().toISOString(), server: base, user: options.user, repetitions, warmup,
    commit: options.commit || null, build: options.build || null, network: options.network || null, browser: browser.version(), pageErrors: problems, problems: concluded.problems, passed: concluded.passed,
    transport: { samples: transport.samples, p50_ms: round(transport.p50_ms), max_ms: round(transport.max_ms) }, classes: rows };
  await mkdir(options.out, { recursive: true });
  const stamp = result.started.replace(/[-:]/g, '').replace('T', '-').slice(0, 15);
  await writeFile(join(options.out, `browser-${stamp}.json`), `${JSON.stringify(result, null, 2)}\n`);
  const table = ['| Messklasse | Messwerte | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | erfüllt |', '|---|---:|---:|---:|---:|---:|---:|---|',
    ...rows.map((row) => `| ${row.class} | ${row.samples} | ${row.failures} | ${row.p50_ms} | ${row.p95_ms} | ${row.p99_ms} | ${row.target_p95_ms} | ${row.met === null ? '' : row.met ? 'ja' : 'nein'} |`)];
  await writeFile(join(options.out, `browser-${stamp}.md`), `Browsermessung ${result.started}: ${options.user}, ${repetitions} Wiederholungen je Klasse nach ${warmup} zum Aufwärmen, ${result.browser}\n`
    + `Gemessener Stand: Commit ${result.commit ?? 'nicht angegeben'}, Build ${result.build ?? 'nicht angegeben'}, Netz ${result.network ?? 'nicht angegeben'}\nTransport der Seite: ${transport.samples} einfache Anfragen, p50 ${round(transport.p50_ms)} ms, Maximum ${round(transport.max_ms)} ms\n\n${table.join('\n')}\n`);
  console.log(table.join('\n'));
  process.exitCode = concluded.exitCode;
} finally {
  await browser.close();
}
