import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { ANNA, createBackend } from './backend.mjs';
import { launch, open, startServer } from './support.mjs';

// TASK-044: the configuration editor with draft and publication, custom fields in the ticket, the required fields of a step
// and the assignment of tickets whose status goes away. Against the in-memory backend that follows the contracts; the rules
// themselves are tested against the real backend in ProjectConfigurationApiTest.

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

async function withApp(hash, body, options = {}) {
  const backend = createBackend();
  const session = await open(browser, `${base()}${hash(backend)}`, {
    ...options, locale: 'de-DE', setup: (context, page) => backend.install(context, page, { as: ANNA }),
  });
  try {
    await session.page.waitForSelector('.shell main h1');
    await body(session.page, backend);
    assert.deepEqual(session.problems.filter((text) => !/Failed to load resource/.test(text)), [], 'no console warnings, errors or page errors');
  } finally {
    await session.context.close();
  }
}

const settings = (backend) => `#/projects/${backend.project.id}/settings`;
const tab = (page, name) => page.getByRole('tab', { name, exact: true }).click();

describe('configuration editor', () => {
  test('a custom field is drafted, kept over a reload, published and then required for a step', async () => {
    await withApp(settings, async (page, backend) => {
      const fields = page.getByTestId('custom-fields');
      await tab(page, 'Felder');
      await fields.getByLabel('Neues Feld').fill('Interne Ursache');
      await fields.getByRole('button', { name: 'Hinzufügen' }).click();
      await tab(page, 'Status und Abläufe');
      const steps = page.getByTestId('transitions').first();
      await steps.locator('li', { hasText: 'In Arbeit nach Erledigt' }).getByLabel('Interne Ursache').check();
      await page.getByRole('button', { name: 'Entwurf speichern' }).click();
      await page.getByText('Entwurf gespeichert.').waitFor();
      assert.ok(backend.state.drafts.get(backend.project.id), 'the draft is on the server');
      assert.equal(backend.state.configurations.get(backend.project.id).version, 1, 'and not in force');

      await page.reload();
      await tab(page, 'Felder');
      await page.getByText('Entwurf auf Grundlage der veröffentlichten Version 1.').waitFor();
      assert.equal(await page.getByTestId('custom-field-interne_ursache').count(), 1, 'the draft is back after a reload');

      await page.getByRole('button', { name: 'Veröffentlichen' }).click();
      await page.getByText('Version 2 ist veröffentlicht und gilt jetzt für alle Tickets.').waitFor();
      assert.equal(backend.state.drafts.size, 0, 'publishing consumes the draft');
      // The type of a published field can no longer be changed.
      await page.getByText('Typ: Kurztext').waitFor();

      await page.goto(`${base()}#/projects/${backend.project.id}/tickets/1`);
      await page.waitForSelector('[data-field="custom.interne_ursache"]');
      const status = page.getByLabel('Status', { exact: true });
      await status.selectOption({ label: 'In Arbeit' });
      await page.getByRole('button', { name: 'Änderungen speichern' }).click();
      await page.getByText('Gespeichert.').waitFor();
      await status.selectOption({ label: 'Erledigt' });
      await page.getByTestId('transition-requires').getByText('Für diesen Statuswechsel nötig: Interne Ursache').waitFor();
      await page.getByRole('button', { name: 'Änderungen speichern' }).click();
      await page.getByText('Interne Ursache: wird für diesen Statuswechsel benötigt.').waitFor();
      assert.equal(backend.state.tickets[0].values.status, 'in_progress', 'the refused step changed nothing');

      await page.getByLabel('Interne Ursache', { exact: true }).fill('Treiber veraltet');
      await page.getByRole('button', { name: 'Änderungen speichern' }).click();
      await page.getByText('Gespeichert.').waitFor();
      assert.equal(backend.state.tickets[0].values.status, 'done');
      assert.equal(backend.state.tickets[0].custom.interne_ursache, 'Treiber veraltet');
      await page.getByTestId('history').getByText('Interne Ursache: Leer wird Treiber veraltet').waitFor();
    });
  });

  for (const viewport of [{ width: 360, height: 640 }, { width: 1100, height: 500 }]) {
    test(`the bar of the settings never covers the focused control at ${viewport.width} by ${viewport.height} (review of wave 4, F2)`, async () => {
      await withApp(settings, async (page) => {
        await tab(page, 'Status und Abläufe');
        await page.getByRole('button', { name: 'Veröffentlichen' }).waitFor();
        await page.getByRole('tab', { name: 'Status und Abläufe' }).focus();
        const covered = [];
        for (let stop = 0; stop < 60; stop++) {
          await page.keyboard.press('Tab');
          const hidden = await page.evaluate(() => {
            const control = document.activeElement;
            const bar = document.querySelector('.config-bar');
            if (control === null || bar === null || bar.contains(control) || control === document.body) return null;
            const a = control.getBoundingClientRect();
            const b = bar.getBoundingClientRect();
            const under = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top);
            const hit = under > 0 && Math.min(a.right, b.right) - Math.max(a.left, b.left) > 0 && (a.top >= b.top || under > a.height / 2);
            return hit ? `${control.tagName} ${control.getAttribute('aria-label') ?? control.textContent?.slice(0, 20)}` : null;
          });
          if (hidden !== null) covered.push(hidden);
        }
        assert.deepEqual(covered, [], 'no focus stop lies under the bar');
      }, { viewport });
    });
  }

  test('saving, publishing and discarding in the bar do not drop the focus to the page body (review of wave 4, H3)', async () => {
    await withApp(settings, async (page) => {
      const focused = () => page.evaluate(() => (document.activeElement === document.body ? 'BODY' : document.activeElement?.textContent?.trim()));
      const lands = (text) => page.waitForFunction((expected) => document.activeElement?.textContent === expected, text, { timeout: 5000 });
      await tab(page, 'Tickettypen');
      await page.getByRole('group', { name: 'Aufgabe' }).getByLabel('Name').fill('Arbeit');
      await page.getByRole('button', { name: 'Entwurf speichern' }).press('Enter');
      await lands('Entwurf gespeichert.');
      await page.getByRole('button', { name: 'Veröffentlichen' }).press('Enter');
      await lands('Version 2 ist veröffentlicht und gilt jetzt für alle Tickets.');

      await page.getByRole('group', { name: 'Arbeit' }).getByLabel('Name').fill('Aufgabe');
      await page.getByRole('button', { name: 'Entwurf speichern' }).press('Enter');
      await lands('Entwurf gespeichert.');
      await page.getByRole('button', { name: 'Verwerfen' }).press('Enter');
      await page.getByRole('group', { name: 'Arbeit' }).waitFor();
      await page.waitForFunction(() => document.activeElement?.getAttribute('role') === 'tab', null, { timeout: 5000 });
      assert.notEqual(await focused(), 'BODY');
    });
  });

  test('custom fields of requirements are drafted and published with the configuration and offered to the rights (TASK-098)', async () => {
    await withApp(settings, async (page, backend) => {
      const fields = page.getByTestId('requirement-fields');
      await tab(page, 'Anforderungen');
      await fields.getByText('Noch keine eigenen Felder für Anforderungen.').waitFor();
      await fields.getByLabel('Neues Feld').fill('Bereich');
      await fields.getByLabel('Typ').last().selectOption({ label: 'Einfachauswahl' });
      await fields.getByRole('button', { name: 'Hinzufügen' }).last().click();
      const area = fields.getByTestId('requirement-field-bereich');
      await area.getByLabel('Pflicht für „Zur Prüfung“').check();
      assert.equal(await page.getByTestId('custom-fields').getByTestId('custom-field-bereich').count(), 0, 'not a field of tickets');
      await page.getByRole('button', { name: 'Veröffentlichen' }).click();
      await page.getByText('Version 2 ist veröffentlicht und gilt jetzt für alle Tickets.').waitFor();
      const published = backend.state.configurations.get(backend.project.id).configuration;
      assert.deepEqual(published.requirementFields.map(({ key, type, required, active }) => ({ key, type, required, active })),
        [{ key: 'bereich', type: 'select', required: true, active: true }]);
      assert.deepEqual(published.customFields ?? [], [], 'the custom fields of tickets stay as they were');
      await fields.getByText('Typ: Einfachauswahl').waitFor();
      assert.equal(await fields.getByRole('button', { name: 'Bereich entfernen' }).count(), 0, 'a published field is only deactivated');
    });
  });

  test('a stored person who left the project stays shown in a custom person field of a ticket and can be removed (TASK-101)', async () => {
    let ticket;
    const prepare = (backend) => {
      backend.state.configurations.get(backend.project.id).configuration.customFields = [
        { key: 'tester', name: 'Tester', type: 'user', required: false, active: true, options: [] }];
      ticket = backend.state.tickets.find((entry) => entry.projectId === backend.project.id && entry.number === 1);
      ticket.custom = { tester: backend.nora.id };
      backend.state.members.set(backend.project.id, backend.state.members.get(backend.project.id).filter((member) => member.accountId !== backend.nora.id));
      return `#/projects/${backend.project.id}/tickets/1`;
    };
    await withApp(prepare, async (page, backend) => {
      const tester = page.getByLabel('Tester', { exact: true });
      await tester.locator('option', { hasText: 'Nora Neu (nicht mehr wählbar)' }).waitFor({ state: 'attached' });
      assert.equal(await tester.inputValue(), backend.nora.id, 'the stored person is selected, not "Niemand"');
      await tester.selectOption({ label: 'Niemand' });
      await page.getByRole('button', { name: 'Änderungen speichern' }).click();
      await page.getByText('Gespeichert.').waitFor();
      assert.equal(ticket.custom.tester ?? null, null);
    });
  });

  test('a status that tickets use goes only with an assignment, which moves them', async () => {
    await withApp(settings, async (page, backend) => {
      await tab(page, 'Status und Abläufe');
      const statuses = page.locator('fieldset', { has: page.locator('legend', { hasText: /^Status$/ }) });
      await statuses.getByRole('button', { name: 'Neu entfernen' }).click();
      await page.getByRole('button', { name: 'Veröffentlichen' }).click();
      const panel = page.getByTestId('mapping-panel');
      await panel.waitFor();
      assert.equal(backend.state.configurations.get(backend.project.id).version, 1, 'nothing is published without the assignment');
      await panel.getByLabel('Status Neu (2 Tickets) wechselt zu').selectOption({ label: 'Erledigt' });
      await panel.getByRole('button', { name: 'Zuordnung bestätigen und veröffentlichen' }).click();
      await page.getByText('Version 2 ist veröffentlicht und gilt jetzt für alle Tickets.').waitFor();
      assert.deepEqual(backend.state.tickets.map((ticket) => ticket.values.status), ['done', 'done']);
      assert.ok(backend.state.history.some((entry) => entry.changes.some((change) => change.field === 'status' && change.from === 'new' && change.to === 'done')));
    });
  });

  // Review N2 of TASK-052: a dropped type and a dropped status that another type shares are assigned in the dialog alone.
  test('tickets of a dropped type get their own status choice from the workflow of their new type', async () => {
    await withApp(settings, async (page, backend) => {
      const published = backend.state.configurations.get(backend.project.id).configuration;
      Object.assign(published, {
        ticketTypes: [{ key: 'task', name: 'Aufgabe' }, { key: 'bug', name: 'Fehler' }, { key: 'question', name: 'Frage' }],
        statuses: [{ key: 'new', name: 'Neu', category: 'open' }, { key: 'a1', name: 'Angenommen', category: 'in_progress' }, { key: 'b1', name: 'Beantwortet', category: 'done' }],
        initialStatus: 'new',
        transitions: [{ from: 'new', to: 'a1' }],
        workflows: [{ type: 'question', initialStatus: 'b1', transitions: [] }],
      });
      backend.state.tickets[1].values.type = 'bug';
      backend.state.drafts.set(backend.project.id, { baseVersion: 1, revision: 1, configuration: {
        ...structuredClone(published),
        ticketTypes: [{ key: 'task', name: 'Aufgabe' }, { key: 'question', name: 'Frage' }],
        statuses: [{ key: 'a1', name: 'Angenommen', category: 'in_progress' }, { key: 'b1', name: 'Beantwortet', category: 'done' }],
        initialStatus: 'a1',
        transitions: [],
        workflows: [{ type: 'question', initialStatus: 'b1', transitions: [] }],
      } });
      await page.reload();
      await tab(page, 'Tickettypen');
      await page.getByRole('button', { name: 'Veröffentlichen' }).click();
      const panel = page.getByTestId('mapping-panel');
      await panel.waitFor();
      await panel.getByLabel('Tickettyp Fehler (1 Tickets) wechselt zu').selectOption({ label: 'Frage' });
      const own = panel.getByLabel('Status Neu bei Typ Fehler (1 Tickets) wechselt zu');
      assert.deepEqual(await own.locator('option').allTextContents(), ['Beantwortet'], 'the targets of the workflow of Frage');
      assert.deepEqual(await panel.getByLabel('Status Neu bei Typ Aufgabe (1 Tickets) wechselt zu').locator('option').allTextContents(), ['Angenommen', 'Beantwortet']);
      await panel.getByRole('button', { name: 'Zuordnung bestätigen und veröffentlichen' }).click();
      await page.getByText('Version 2 ist veröffentlicht und gilt jetzt für alle Tickets.').waitFor();
      assert.deepEqual(backend.state.tickets.map((ticket) => [ticket.values.type, ticket.values.status]), [['task', 'a1'], ['question', 'b1']]);
    });
  });

  test('the settings are tabs that keep every input, with the bar to save and publish in view (TASK-189)', async () => {
    await withApp(settings, async (page) => {
      const tabs = page.getByRole('tablist', { name: 'Bereiche der Einstellungen' }).getByRole('tab');
      assert.deepEqual(await tabs.allInnerTexts(), ['Allgemein', 'Tickettypen', 'Status und Abläufe', 'Felder', 'Anforderungen']);
      const publish = page.getByRole('button', { name: 'Veröffentlichen' });
      assert.equal(await publish.count(), 0, 'no bar on "Allgemein" while the configuration is unchanged');
      await page.getByRole('tabpanel', { name: 'Allgemein' }).getByLabel(/^Name/).fill('Neuer Projektname');
      await tab(page, 'Tickettypen');
      await publish.waitFor();
      assert.ok(await publish.isVisible());
      assert.doesNotMatch(await page.getByTestId('configuration-editor').innerText(), /Name \(/, 'no keys in labels');
      await page.getByRole('group', { name: 'Aufgabe' }).getByLabel('Name').fill('Arbeit');
      await page.getByText('Technische Schlüssel').first().click();
      await page.getByText('task', { exact: true }).waitFor();
      await tab(page, 'Allgemein');
      assert.ok(await publish.isVisible(), 'unsaved configuration keeps the bar');
      assert.equal(await page.getByRole('tabpanel', { name: 'Allgemein' }).getByLabel(/^Name/).inputValue(), 'Neuer Projektname');
      await tab(page, 'Tickettypen');
      assert.equal(await page.getByRole('group', { name: 'Arbeit' }).getByLabel('Name').inputValue(), 'Arbeit');
    });
  });

  test('a refusal about a hidden tab is marked at that tab and listed above the tabs (TASK-189)', async () => {
    await withApp(settings, async (page) => {
      // The server answers like ProjectConfiguration.violations(); the stand in does not check a draft itself.
      await page.route('**/configuration/draft', (route) => (route.request().method() !== 'PUT' ? route.fallback() : route.fulfill({
        status: 400, contentType: 'application/problem+json',
        body: JSON.stringify({ code: 'request.invalid', status: 400, correlationId: '0f8b7c1e-1111-4222-8333-444455556666', violations: ['statuses.name_invalid', 'customFields.name_invalid'] }),
      })));
      await tab(page, 'Status und Abläufe');
      const statuses = page.locator('fieldset', { has: page.locator('legend', { hasText: /^Status$/ }) });
      await statuses.getByRole('group', { name: 'Neu', exact: true }).getByLabel('Name').fill('');
      await tab(page, 'Tickettypen');
      await page.getByRole('button', { name: 'Entwurf speichern' }).click();
      await page.getByTestId('config-reasons').locator('li').first().waitFor();
      await page.getByRole('tab', { name: 'Status und Abläufe (1 Fehler)' }).waitFor();
      await page.getByRole('tab', { name: 'Felder (1 Fehler)' }).waitFor();
      assert.equal(await page.getByRole('tab', { name: 'Tickettypen', exact: true }).getAttribute('aria-selected'), 'true', 'the person stays');
    });
  });

  test('a draft that starts from an older version cannot be saved over a newer one', async () => {
    await withApp(settings, async (page, backend) => {
      // Someone else published meanwhile.
      backend.state.configurations.get(backend.project.id).version = 2;
      await tab(page, 'Tickettypen');
      await page.getByTestId('configuration-editor').getByLabel('Neuer Tickettyp').fill('Epos');
      await page.getByTestId('configuration-editor').getByRole('button', { name: 'Hinzufügen' }).first().click();
      await page.getByRole('button', { name: 'Entwurf speichern' }).click();
      await page.getByText('Seit diesem Entwurf wurde eine neuere Version veröffentlicht.', { exact: false }).waitFor();
      assert.equal(backend.state.drafts.size, 0);
    });
  });
});
