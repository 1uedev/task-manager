import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { ANNA, BEN, createBackend } from './backend.mjs';
import { launch, open, openAccount, startServer } from './support.mjs';

// TASK-093: the wiki of a project with tree, shared draft, explicit publication, history, conflict, archive, images and
// the paste filter, after the actions wiki.read, wiki.edit and wiki.publish, against the in-memory backend that follows
// the contract.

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

function grant(backend, accounts, actions) {
  backend.state.groups.push({ id: `00000000-0000-4000-8000-0000000093${String(backend.state.groups.length).padStart(2, '0')}`, name: `Wiki ${actions.join(' ')}`,
    members: accounts.map((account) => account.id), actions: actions.map((action) => ({ action, projectId: null })), fields: [] });
}

const doc = (...texts) => ({ type: 'doc', content: texts.map((text) => (text === '' ? { type: 'paragraph' } : { type: 'paragraph', content: [{ type: 'text', text }] })) });

async function withApp({ prepare, as = ANNA, hash, locale = 'de-DE' }, body) {
  const backend = createBackend();
  prepare?.(backend);
  const session = await open(browser, `${base()}${typeof hash === 'function' ? hash(backend) : hash ?? '#/wiki'}`,
    { locale, setup: (context, page) => backend.install(context, page, { as }) });
  try {
    await session.page.waitForSelector('.shell main h1');
    await body(session.page, backend);
    assert.deepEqual(session.problems.filter((text) => !/Failed to load resource/.test(text)), [], 'no console warnings, errors or page errors');
  } finally {
    await session.context.close();
  }
}

const wikiHash = (backend, page = null) => `#/wiki/${backend.project.id}${page === null ? '' : `/${page.id}`}`;

describe('wiki', () => {
  test('readers see published pages only, and a link to a page they may not read shows no title', async () => {
    let hidden;
    let shown;
    await withApp({
      as: BEN,
      prepare: (backend) => {
        grant(backend, [backend.ben], ['wiki.read']);
        hidden = backend.addWikiPage(backend.anna, 'Geheimer Entwurf', doc('Noch nicht fertig'));
        shown = backend.addWikiPage(backend.anna, 'Handbuch', {
          type: 'doc', content: [
            { type: 'heading', attrs: { level: 2 }, content: [{ type: 'text', text: 'Einstieg' }] },
            { type: 'paragraph', content: [{ type: 'text', text: 'Siehe ' }, { type: 'text', text: 'Geheimer Entwurf', marks: [{ type: 'link', attrs: { href: `wiki:${hidden.id}` } }] }] },
          ],
        }, { publish: true });
      },
      hash: '#/wiki',
    }, async (page, backend) => {
      await page.getByTestId('wiki-project').getByRole('link').click();
      const tree = page.getByTestId('wiki-tree');
      await tree.getByRole('link', { name: 'Handbuch' }).click();
      const content = page.getByTestId('wiki-content');
      await content.getByRole('heading', { name: 'Einstieg' }).waitFor();
      assert.equal(await content.locator('[data-wiki-unavailable]').textContent(), 'Seite nicht verfügbar');
      assert.equal(await content.getByText('Geheimer Entwurf').count(), 0, 'the title of an unreadable page stays hidden');
      assert.equal(await tree.getByText('Geheimer Entwurf').count(), 0, 'drafts are not in the tree of readers');
      assert.equal(await page.getByTestId('wiki-edit-open').count(), 0);
      assert.equal(await page.getByTestId('wiki-history-open').count(), 0);
      await page.goto(`${base()}${wikiHash(backend, hidden)}`);
      await page.getByText('Der Eintrag wurde nicht gefunden oder ist für Sie nicht sichtbar.').waitFor();
      assert.equal(await page.getByTestId('wiki-page').count(), 0);
      assert.ok(shown);
    });
  });

  // TASK-190: without a chosen page the wiki shows what changed last, and "Neue Seite" opens a dialog that keeps typed input.
  test('the start of a wiki lists the recently changed pages and creates a page or sub page in a dialog', async () => {
    let parent;
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit']);
        parent = backend.addWikiPage(backend.anna, 'Betrieb', doc('a'));
      },
      hash: wikiHash,
    }, async (page, backend) => {
      await page.getByTestId('wiki-start').getByRole('link', { name: 'Betrieb' }).waitFor();
      await page.getByTestId('wiki-start').getByRole('heading', { name: 'Zuletzt geändert' }).waitFor();
      assert.equal(await page.getByTestId('wiki-create').count(), 0, 'no form before the button');

      await page.getByRole('button', { name: 'Neue Seite' }).click();
      const create = page.getByTestId('wiki-create');
      await create.getByLabel('Titel').fill('Verworfen');
      await page.keyboard.press('Escape');
      await page.getByTestId('confirm-dialog').getByRole('button', { name: 'Verwerfen' }).click();
      await create.waitFor({ state: 'detached' });
      assert.equal(backend.writes().length, 0);

      await page.getByTestId('wiki-start').getByRole('link', { name: 'Betrieb' }).click();
      await page.getByTestId('wiki-child').click();
      await create.getByLabel('Titel').fill('Neustart');
      await create.getByRole('button', { name: 'Seite anlegen' }).click();
      await page.getByTestId('wiki-title').getByText('Neustart').waitFor();
      await create.waitFor({ state: 'detached' });
      const sent = JSON.parse(backend.writes().at(-1).body.toString('utf8'));
      assert.equal(sent.parentId, parent.id);
    });
  });

  test('a page is created, saved as draft and published with exactly the revision shown', async () => {
    await withApp({ prepare: (backend) => grant(backend, [backend.anna], ['wiki.edit', 'wiki.publish']), hash: wikiHash }, async (page, backend) => {
      await page.getByRole('button', { name: 'Neue Seite' }).click();
      const create = page.getByTestId('wiki-create');
      await create.getByRole('button', { name: 'Seite anlegen' }).click();
      await create.getByText('Bitte einen Titel angeben.').waitFor();
      await create.getByLabel('Titel').fill('Betriebshandbuch');
      await create.getByRole('button', { name: 'Seite anlegen' }).click();
      await page.getByTestId('wiki-title').getByText('Betriebshandbuch').waitFor();
      await page.getByTestId('wiki-tree').getByTestId('wiki-tree-draft').waitFor();

      await page.getByTestId('wiki-edit-open').click();
      const editor = page.getByTestId('wiki-editor');
      await editor.click();
      await page.keyboard.type('Neustart des Dienstes');
      await page.getByTestId('wiki-save-state').getByText('Ungespeicherte Änderungen').waitFor();
      await page.getByRole('button', { name: 'Überschrift 2' }).click();
      assert.equal(await editor.locator('h2').textContent(), 'Neustart des Dienstes');
      await page.keyboard.press('End');
      await page.keyboard.press('Enter');
      await page.getByRole('button', { name: 'Fett' }).click();
      await page.keyboard.type('Wichtig');
      await page.getByTestId('wiki-save').click();
      await page.getByText('Entwurf als Revision 2 gespeichert.').waitFor();
      const save = backend.state.requests.findLast((item) => item.method === 'PUT' && item.path.endsWith('/draft'));
      assert.equal(save.ifMatch, '"1"');
      const sent = JSON.parse(save.body.toString('utf8'));
      assert.deepEqual(sent.content.content.map((block) => block.type), ['heading', 'paragraph']);
      assert.deepEqual(sent.content.content[1].content[0].marks, [{ type: 'bold' }]);

      await page.getByRole('button', { name: 'Bearbeiten beenden' }).click();
      await page.getByTestId('wiki-publish').click();
      const dialog = page.getByTestId('wiki-publish-dialog');
      await dialog.getByText('Revision 2, gespeichert von Anna Admin', { exact: false }).waitFor();
      await dialog.getByText('Alle mit dem Recht „Wiki lesen“ im Projekt PLAT · Plattform').waitFor();
      await dialog.getByRole('button', { name: 'Revision 2 veröffentlichen' }).click();
      await page.getByText('Revision 2 ist veröffentlicht.').waitFor();
      const publish = backend.state.requests.findLast((item) => item.path.endsWith('/publish'));
      assert.equal(publish.ifMatch, '"2"');
      assert.deepEqual(JSON.parse(publish.body.toString('utf8')), { revision: 2 });
      await page.getByTestId('wiki-status').getByText('Veröffentlicht: Revision 2', { exact: false }).waitFor();
      assert.equal(await page.getByTestId('wiki-content').locator('h2').textContent(), 'Neustart des Dienstes');
    });
  });

  // TASK-164: the wiki is not held to the page width of 64 rem, and the open editor has the whole width of the workspace.
  test('the wiki uses the width of the workspace and the open editor stands alone in it', async () => {
    let wikiPage;
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit']);
        wikiPage = backend.addWikiPage(backend.anna, 'Breite', doc('Inhalt'));
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page) => {
      await page.setViewportSize({ width: 1800, height: 900 });
      const box = async (testId) => page.getByTestId(testId).boundingBox();
      const main = () => page.locator('main').boundingBox();
      const tree = page.getByTestId('wiki-tree');
      await tree.waitFor();
      const reading = await main();
      assert.ok(reading.width > 1100, `the page is wider than 64 rem, was ${reading.width}`);
      const treeBox = await box('wiki-tree');
      const pageBox = await box('wiki-page');
      assert.ok(treeBox.x + treeBox.width <= pageBox.x, 'reading: the tree stands beside the page');

      await page.getByTestId('wiki-edit-open').click();
      const editor = page.getByTestId('wiki-editor');
      await editor.waitFor();
      assert.equal(await tree.isVisible(), false, 'editing: the tree does not stand beside the editor');
      const inner = await page.locator('main').evaluate((element) => {
        const style = getComputedStyle(element);
        return element.getBoundingClientRect().width - parseFloat(style.paddingLeft) - parseFloat(style.paddingRight);
      });
      const form = await page.locator('form.wiki-editor').boundingBox();
      assert.ok(Math.abs(form.width - inner) < 2, `the editor has the whole width of the workspace: ${form.width} of ${inner}`);
      assert.ok((await editor.boundingBox()).width > 1000, 'the writing surface is wide');

      await page.getByRole('button', { name: 'Bearbeiten beenden' }).click();
      await tree.waitFor();
      assert.equal(await tree.isVisible(), true, 'the tree is back when the editor is closed');
    });
  });

  test('a newer draft of someone else keeps the own input and shows the differences', async () => {
    let wikiPage;
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit']);
        wikiPage = backend.addWikiPage(backend.anna, 'Rufbereitschaft', doc('Montag Anna', 'Dienstag Ben'));
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page, backend) => {
      await page.getByTestId('wiki-edit-open').click();
      const editor = page.getByTestId('wiki-editor');
      await editor.getByText('Dienstag Ben').click();
      await page.keyboard.press('End');
      await page.keyboard.type(' und Nora');
      backend.state.wikiConflict = { title: 'Rufbereitschaft', content: doc('Montag Anna', 'Mittwoch Lea'), by: backend.ben.id };
      await page.getByTestId('wiki-save').click();
      const conflict = page.getByTestId('wiki-conflict');
      await conflict.getByText('Revision 2 von Ben Leser', { exact: false }).waitFor();
      const changed = conflict.getByTestId('wiki-conflict-diff').locator('[data-op="changed"]');
      assert.equal(await changed.locator('del').textContent(), 'Dienstag Ben und Nora');
      assert.equal(await changed.locator('ins').textContent(), 'Mittwoch Lea');
      await editor.getByText('Dienstag Ben und Nora').waitFor();
      assert.equal(await page.getByTestId('wiki-save').isDisabled(), true, 'no save before a choice');

      await conflict.getByRole('button', { name: 'Meine Eingabe behalten und auf neuer Grundlage speichern' }).click();
      await page.getByTestId('wiki-save').click();
      await page.getByText('Entwurf als Revision 3 gespeichert.').waitFor();
      const save = backend.state.requests.findLast((item) => item.method === 'PUT' && item.path.endsWith('/draft'));
      assert.equal(save.ifMatch, '"2"');
      assert.equal(backend.state.wiki.revisions.find((item) => item.pageId === wikiPage.id && item.revision === 3).content.content[1].content[0].text,
        'Dienstag Ben und Nora');

      // Unsaved input asks before leaving.
      await editor.getByText('Dienstag Ben und Nora').click();
      await page.keyboard.type('!');
      await page.getByTestId('wiki-save-state').getByText('Ungespeicherte Änderungen').waitFor();
      let asked = null;
      page.once('dialog', (dialog) => {
        asked = dialog.message();
        void dialog.dismiss();
      });
      await page.getByRole('link', { name: 'Suche' }).click();
      await page.waitForTimeout(300);
      assert.equal(asked, 'Es gibt ungespeicherte Eingaben. Seite trotzdem verlassen?');
      await editor.waitFor();
    });
  });

  test('pasting keeps allowed elements, drops foreign images and embedded content and says so', async () => {
    let wikiPage;
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit']);
        wikiPage = backend.addWikiPage(backend.anna, 'Einfügen', doc(''));
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page) => {
      await page.getByTestId('wiki-edit-open').click();
      const editor = page.getByTestId('wiki-editor');
      await editor.click();
      await page.evaluate(() => {
        const data = new DataTransfer();
        data.setData('text/html', '<h2>Übernommen</h2><p><s>durch</s> <u>unter</u> <strong>fett</strong></p><img src="https://fremd.example/bild.png" alt="x">'
          + '<iframe src="https://fremd.example/"></iframe><table><tr><th>Kopf</th></tr><tr><td>Zelle</td></tr></table>');
        document.querySelector('[data-testid="wiki-editor"]').dispatchEvent(new ClipboardEvent('paste', { clipboardData: data, bubbles: true, cancelable: true }));
      });
      await page.getByTestId('wiki-paste-notice').getByText('(Anzahl: 2)', { exact: false }).waitFor();
      await editor.locator('h2', { hasText: 'Übernommen' }).waitFor();
      assert.equal(await editor.locator('img').count(), 0);
      assert.equal(await editor.locator('s, u, iframe').count(), 0, 'unknown formatting becomes text');
      assert.equal(await editor.locator('strong').textContent(), 'fett');
      assert.ok((await editor.textContent()).includes('durch unter'));
      await editor.locator('th', { hasText: 'Kopf' }).waitFor();
    });
  });

  test('history shows revisions, compares them by blocks and takes an old one over as new draft', async () => {
    let wikiPage;
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit', 'wiki.publish']);
        wikiPage = backend.addWikiPage(backend.anna, 'Abläufe', doc('Schritt eins', 'Schritt zwei'), { publish: true });
        backend.state.wiki.revisions.push({ pageId: wikiPage.id, revision: 2, title: 'Abläufe', content: doc('Schritt eins', 'Schritt drei'), savedAt: '2026-10-21T09:00:00Z',
          savedBy: backend.ben.id, basedOn: 1, restoredFrom: null });
        wikiPage.draftRevision = 2;
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page, backend) => {
      await page.getByTestId('wiki-status').getByText('Der Entwurf (Revision 2) ist neuer.', { exact: false }).waitFor();
      await page.getByTestId('wiki-history-open').click();
      const history = page.getByTestId('wiki-history');
      await history.locator('[data-revision="1"][data-published="true"]').waitFor();
      const compare = history.getByTestId('wiki-compare');
      await compare.getByLabel('Von').selectOption('1');
      await compare.getByLabel('Bis').selectOption('2');
      await compare.getByRole('button', { name: 'Vergleichen' }).click();
      const changed = compare.getByTestId('wiki-compare-diff').locator('[data-op="changed"]');
      assert.equal(await changed.locator('del').textContent(), 'Schritt zwei');
      assert.equal(await changed.locator('ins').textContent(), 'Schritt drei');

      page.once('dialog', (dialog) => void dialog.accept());
      await history.locator('[data-revision="1"]').getByTestId('wiki-restore').click();
      await page.getByText('Revision 1 ist als Revision 3 der neue Entwurf.').waitFor();
      const restore = backend.state.requests.findLast((item) => item.path.endsWith('/restore'));
      assert.equal(restore.ifMatch, '"2"');
      await history.locator('[data-revision="3"]').getByText('(aus Revision 1 übernommen)').waitFor();
      assert.equal(wikiPage.publishedRevision, 1, 'taking over does not publish');
    });
  });

  test('archiving hides a page and moves its subpages up; restoring brings it back', async () => {
    let parent;
    let child;
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit', 'wiki.publish']);
        parent = backend.addWikiPage(backend.anna, 'Server', doc('Übersicht'), { publish: true });
        child = backend.addWikiPage(backend.anna, 'Datenbank', doc('Sicherung'), { publish: true, parentId: parent.id });
      },
      hash: (backend) => wikiHash(backend, parent),
    }, async (page) => {
      const tree = page.getByTestId('wiki-tree');
      await tree.locator(`[data-page="${parent.id}"] [data-page="${child.id}"]`).waitFor();
      page.once('dialog', (dialog) => void dialog.accept());
      await page.getByTestId('wiki-archive').click();
      await page.getByText('Die Seite ist archiviert.').waitFor();
      await page.getByTestId('wiki-archived').waitFor();
      await tree.locator(`.wiki-tree-level > [data-page="${child.id}"]`).waitFor();
      assert.equal(await tree.locator(`[data-testid="wiki-tree-item"][data-page="${parent.id}"]`).count(), 0);
      await page.getByTestId('wiki-show-archived').check();
      await page.getByTestId('wiki-archived-item').getByRole('link', { name: 'Server' }).waitFor();
      await page.getByTestId('wiki-unarchive').click();
      await page.getByText('Die Seite ist wiederhergestellt.').waitFor();
      await tree.locator(`[data-testid="wiki-tree-item"][data-page="${parent.id}"]`).waitFor();
    });
  });

  test('an uploaded image needs an alternative text and lands in the draft', async () => {
    let wikiPage;
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit']);
        wikiPage = backend.addWikiPage(backend.anna, 'Bilder', doc('Vorher'));
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page, backend) => {
      await page.getByTestId('wiki-edit-open').click();
      await page.getByTestId('wiki-editor').getByText('Vorher').click();
      await page.getByRole('button', { name: 'Bild', exact: true }).click();
      const form = page.getByTestId('wiki-image-form');
      const png = Buffer.from('89504e470d0a1a0a0000000d4948445200000001000000010806000000' + '1f15c4890000000d49444154789c6360f8cfc0f01f0005000201'
        + 'e2d1b0a50000000049454e44ae426082', 'hex');
      await form.getByLabel('Bilddatei').setInputFiles({ name: 'plan.png', mimeType: 'image/png', buffer: png });
      await form.getByRole('button', { name: 'Bild einfügen' }).click();
      await form.getByText('Bitte einen Alternativtext angeben.').waitFor();
      await form.getByLabel('Alternativtext').fill('Netzplan');
      await form.getByRole('button', { name: 'Bild einfügen' }).click();
      await page.getByTestId('wiki-editor').locator('img[alt="Netzplan"]').waitFor();
      await page.getByTestId('wiki-save').click();
      await page.getByText('Entwurf als Revision 2 gespeichert.').waitFor();
      const image = backend.state.wiki.images[0];
      const saved = backend.state.wiki.revisions.find((item) => item.pageId === wikiPage.id && item.revision === 2).content;
      assert.ok(JSON.stringify(saved).includes(`/api/v1/wiki/images/${image.id}`));
    });
  });
  test('an unchanged draft is saved; input typed while a save runs stays and remains unsaved (F1, F3)', async () => {
    let wikiPage;
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit']);
        wikiPage = backend.addWikiPage(backend.anna, 'Speichern', doc('Start'));
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page, backend) => {
      await page.getByTestId('wiki-edit-open').click();
      const state = page.getByTestId('wiki-save-state');
      await state.getByText('Revision 1', { exact: false }).waitFor();
      assert.equal(await state.getAttribute('data-dirty'), 'false', 'opening without input is clean');
      assert.equal(await page.getByTestId('wiki-save').isDisabled(), true);

      const editor = page.getByTestId('wiki-editor');
      await editor.getByText('Start').click();
      await page.keyboard.press('End');
      await page.keyboard.type(' gesendet');
      let release;
      backend.state.hold = { [`/api/v1/wiki/pages/${wikiPage.id}/draft`]: new Promise((resolve) => { release = resolve; }) };
      await page.getByTestId('wiki-save').click();
      await page.waitForFunction(() => document.querySelector('[data-testid="wiki-save"]')?.disabled === true);
      await editor.getByText('Start gesendet').click();
      await page.keyboard.press('End');
      await page.keyboard.type(' SPAETER');
      await editor.getByText('Start gesendet SPAETER').waitFor();
      release();
      await page.getByText('Entwurf als Revision 2 gespeichert.').waitFor();
      backend.state.hold = null;
      await editor.getByText('Start gesendet SPAETER').waitFor();
      assert.equal(await state.getAttribute('data-dirty'), 'true', 'the later input is still unsaved');
      assert.equal(backend.state.wiki.revisions.find((item) => item.pageId === wikiPage.id && item.revision === 2).content.content[0].content[0].text, 'Start gesendet');
      await page.getByTestId('wiki-save').click();
      await page.getByText('Entwurf als Revision 3 gespeichert.').waitFor();
      assert.equal(backend.state.wiki.revisions.find((item) => item.pageId === wikiPage.id && item.revision === 3).content.content[0].content[0].text, 'Start gesendet SPAETER');
      assert.equal(await state.getAttribute('data-dirty'), 'false');
    });
  });

  test('the comparison names a changed link target; lists keep a large start (F2, F4)', async () => {
    let wikiPage;
    const linked = (href) => ({ type: 'doc', content: [
      { type: 'paragraph', content: [{ type: 'text', text: 'Anleitung', marks: [{ type: 'link', attrs: { href } }] }] },
      { type: 'orderedList', attrs: { start: 10000 }, content: [{ type: 'listItem', content: [{ type: 'paragraph', content: [{ type: 'text', text: 'Fortsetzung' }] }] }] },
    ] });
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit', 'wiki.publish']);
        wikiPage = backend.addWikiPage(backend.anna, 'Verweise', linked('https://one.example'), { publish: true });
        backend.state.wiki.revisions.push({ pageId: wikiPage.id, revision: 2, title: 'Verweise', content: linked('https://two.example'), savedAt: '2026-10-21T09:00:00Z',
          savedBy: backend.ben.id, basedOn: 1, restoredFrom: null });
        wikiPage.draftRevision = 2;
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page) => {
      const list = page.getByTestId('wiki-content').locator('ol');
      await list.waitFor();
      assert.equal(await list.evaluate((element) => element.start), 10000);
      await page.getByTestId('wiki-history-open').click();
      const compare = page.getByTestId('wiki-history').getByTestId('wiki-compare');
      await compare.getByLabel('Von').selectOption('1');
      await compare.getByLabel('Bis').selectOption('2');
      await compare.getByRole('button', { name: 'Vergleichen' }).click();
      const changed = compare.getByTestId('wiki-compare-diff').locator('[data-op="changed"]');
      await changed.first().waitFor();
      assert.equal(await changed.count(), 1);
      assert.equal(await changed.locator('del').textContent(), 'AnleitungVerweise und Bilder: https://one.example');
      assert.equal(await changed.locator('ins').textContent(), 'AnleitungVerweise und Bilder: https://two.example');
    });
  });

  test('like the server: readers get no draft ETag and no image that only the draft shows', async () => {
    let wikiPage;
    let draftImage;
    await withApp({
      as: BEN,
      prepare: (backend) => {
        grant(backend, [backend.ben], ['wiki.read']);
        wikiPage = backend.addWikiPage(backend.anna, 'Bildseite', doc('Text'), { publish: true });
        draftImage = { id: '00000000-0000-4000-8000-000000009301', pageId: wikiPage.id, size: 3, content: Buffer.from([0xff, 0xd8, 0xff]), mediaType: 'image/jpeg' };
        backend.state.wiki.images.push(draftImage);
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page) => {
      await page.getByTestId('wiki-content').getByText('Text').waitFor();
      const answers = await page.evaluate(async ({ pageId, imageId }) => {
        const read = await fetch(`/api/v1/wiki/pages/${pageId}`);
        const image = await fetch(`/api/v1/wiki/images/${imageId}`);
        return { etag: read.headers.get('etag'), image: image.status };
      }, { pageId: wikiPage.id, imageId: draftImage.id });
      assert.deepEqual(answers, { etag: null, image: 404 });
    });
  });

  // TASK-094: language versions German and English.
  test('a reader in English gets the published German version with a notice, never an English draft', async () => {
    let wikiPage;
    await withApp({
      as: BEN,
      locale: 'en-US',
      prepare: (backend) => {
        grant(backend, [backend.ben], ['wiki.read']);
        wikiPage = backend.addWikiPage(backend.anna, 'Serviceanfrage ergänzen', doc('Kunde und Kontakt prüfen'), { publish: true });
        backend.addWikiLanguage(wikiPage, 'en', backend.anna, { title: 'Complete a service request', content: doc('Not finished yet') });
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page, backend) => {
      await page.getByTestId('wiki-content').getByText('Kunde und Kontakt prüfen').waitFor();
      assert.equal(await page.getByTestId('wiki-fallback').textContent(), 'You asked for English. Showing the German version.');
      assert.equal(await page.getByTestId('wiki-title').getAttribute('lang'), 'de');
      assert.equal(await page.getByText('Not finished yet').count(), 0, 'the English draft stays hidden');
      assert.equal(await page.getByTestId('wiki-languages').count(), 0, 'one readable version needs no choice');
      assert.equal(await page.getByTestId('wiki-tree').getByRole('link', { name: 'Serviceanfrage ergänzen' }).count(), 1);
      const read = backend.state.requests.findLast((item) => item.method === 'GET' && item.path.endsWith(`/wiki/pages/${wikiPage.id}`));
      assert.equal(read.query, '?language=en', 'the page is asked for in the language of the interface');
    });
  });

  test('a reader sees the published English version and learns that the German source changed since', async () => {
    let wikiPage;
    await withApp({
      as: BEN,
      locale: 'en-US',
      prepare: (backend) => {
        grant(backend, [backend.ben], ['wiki.read']);
        wikiPage = backend.addWikiPage(backend.anna, 'Rufbereitschaft', doc('Montag Anna'), { publish: true });
        backend.addWikiLanguage(wikiPage, 'en', backend.anna, { title: 'On call', content: doc('Monday Anna'), publish: true });
        backend.state.wiki.revisions.push({ pageId: wikiPage.id, language: 'de', revision: 2, title: 'Rufbereitschaft', content: doc('Montag Ben'),
          savedAt: '2026-11-09T09:00:00Z', savedBy: backend.anna.id, basedOn: 1, restoredFrom: null, sourceRevision: null });
        Object.assign(wikiPage, { draftRevision: 2, publishedRevision: 2 });
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page) => {
      await page.getByTestId('wiki-content').getByText('Monday Anna').waitFor();
      assert.equal(await page.getByTestId('wiki-fallback').count(), 0);
      assert.equal(await page.getByTestId('wiki-outdated').textContent(), 'The source version (German) has changed since this translation.');
      assert.equal(await page.getByTestId('wiki-tree').getByRole('link', { name: 'On call' }).count(), 1, 'the tree shows the English title');
      const languages = page.getByTestId('wiki-languages');
      await languages.locator('[data-language="de"]').click();
      await page.getByTestId('wiki-content').getByText('Montag Ben').waitFor();
      assert.equal(await languages.locator('[data-language="de"]').getAttribute('aria-pressed'), 'true');
      assert.equal(await page.getByTestId('wiki-outdated').count(), 0);
      assert.equal(await page.getByTestId('wiki-fallback').count(), 0, 'a chosen version is no fallback');
    });
  });

  test('an editor adds the English version as a draft that starts with the published German content', async () => {
    let wikiPage;
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit', 'wiki.publish']);
        wikiPage = backend.addWikiPage(backend.anna, 'Serviceanfrage ergänzen', doc('Kunde und Kontakt prüfen'), { publish: true });
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page, backend) => {
      const languages = page.getByTestId('wiki-languages');
      await languages.getByRole('button', { name: 'Fassung Englisch hinzufügen' }).click();
      await page.getByText('Die Fassung Englisch ist als Entwurf angelegt. Sie beginnt mit dem Inhalt der Ausgangsfassung.').waitFor();
      const added = backend.state.requests.findLast((item) => item.method === 'POST' && item.path.endsWith('/languages'));
      assert.deepEqual(JSON.parse(added.body.toString('utf8')), { language: 'en' });
      assert.equal(await languages.locator('[data-language="en"]').getAttribute('aria-pressed'), 'true');
      assert.equal((await languages.locator('[data-language="en"]').textContent()).trim(), 'Englisch · Entwurf');
      assert.equal((await languages.locator('[data-language="de"]').textContent()).trim(), 'Deutsch · Ausgangsfassung');
      assert.equal(await page.getByTestId('wiki-languages').getByTestId('wiki-language-add').count(), 0);

      await page.getByTestId('wiki-edit-open').click();
      const editor = page.getByTestId('wiki-editor');
      assert.equal(await editor.textContent(), 'Kunde und Kontakt prüfen');
      await page.getByLabel('Titel').fill('Complete a service request');
      await editor.click();
      await page.keyboard.press('Control+A');
      await page.keyboard.type('Check customer and contact');
      await page.getByTestId('wiki-save').click();
      await page.getByText('Entwurf als Revision 2 gespeichert.').waitFor();
      const save = backend.state.requests.findLast((item) => item.method === 'PUT' && item.path.endsWith('/draft'));
      assert.equal(save.query, '?language=en');
      assert.equal(save.ifMatch, '"1"', 'the English draft has its own revisions');
      assert.equal(backend.state.wiki.revisions.find((item) => item.pageId === wikiPage.id && item.language === 'en' && item.revision === 2).sourceRevision, 1,
        'the translated source revision stays');
      assert.equal(wikiPage.draftRevision, 1, 'the German draft is untouched');

      await page.getByRole('button', { name: 'Bearbeiten beenden' }).click();
      await page.getByTestId('wiki-publish').click();
      const dialog = page.getByTestId('wiki-publish-dialog');
      await dialog.getByTestId('wiki-publish-language').getByText('Englisch').waitFor();
      await dialog.getByRole('button', { name: 'Revision 2 veröffentlichen' }).click();
      await page.getByText('Revision 2 ist veröffentlicht.').waitFor();
      assert.equal(wikiPage.variants.en.publishedRevision, 2);
      assert.equal(wikiPage.publishedRevision, 1);
    });
  });

  test('a changed source shows its changes to editors, and the aligned translation names the new source revision', async () => {
    let wikiPage;
    await withApp({
      locale: 'en-US',
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit', 'wiki.publish']);
        wikiPage = backend.addWikiPage(backend.anna, 'Rufbereitschaft', doc('Montag Anna', 'Dienstag Ben'), { publish: true });
        backend.addWikiLanguage(wikiPage, 'en', backend.anna, { title: 'On call', content: doc('Monday Anna', 'Tuesday Ben'), publish: true });
        backend.state.wiki.revisions.push({ pageId: wikiPage.id, language: 'de', revision: 2, title: 'Rufbereitschaft', content: doc('Montag Anna', 'Dienstag Lea'),
          savedAt: '2026-11-09T09:00:00Z', savedBy: backend.anna.id, basedOn: 1, restoredFrom: null, sourceRevision: null });
        Object.assign(wikiPage, { draftRevision: 2, publishedRevision: 2 });
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page, backend) => {
      const changed = page.getByTestId('wiki-source-changed');
      await changed.getByText('This translation is based on revision 1 of the German version; revision 2 is published now.').waitFor();
      await changed.getByRole('button', { name: 'Show changes of the source version' }).click();
      const diff = page.getByTestId('wiki-source-diff');
      await diff.getByText('Dienstag Lea').waitFor();
      await diff.getByText('Dienstag Ben').waitFor();

      await page.getByTestId('wiki-edit-open').click();
      const editor = page.getByTestId('wiki-editor');
      await editor.getByText('Tuesday Ben').click();
      await page.keyboard.press('End');
      for (let index = 0; index < 3; index++) await page.keyboard.press('Backspace');
      await page.keyboard.type('Lea');
      await page.getByTestId('wiki-align').getByText('Translation matches revision 2 of the source version').click();
      await page.getByTestId('wiki-save').click();
      await page.getByText('Draft saved as revision 2.').waitFor();
      const save = backend.state.requests.findLast((item) => item.method === 'PUT' && item.path.endsWith('/draft'));
      assert.equal(JSON.parse(save.body.toString('utf8')).sourceRevision, 2);
      assert.equal(await page.getByTestId('wiki-align').count(), 0, 'the draft no longer lags behind the source');
    });
  });

  // Fixes of the Codex review of TASK-094.
  test('F1: an English source that was never published is not named to readers of the German version', async () => {
    let wikiPage;
    await withApp({
      as: BEN,
      locale: 'en-US',
      prepare: (backend) => {
        grant(backend, [backend.ben], ['wiki.read']);
        wikiPage = backend.addWikiPage(backend.anna, 'Guide', doc('English draft'), { language: 'en' });
        backend.addWikiLanguage(wikiPage, 'de', backend.anna, { title: 'Anleitung', content: doc('Deutsch veröffentlicht'), publish: true });
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page, backend) => {
      await page.getByTestId('wiki-content').getByText('Deutsch veröffentlicht').waitFor();
      assert.equal(await page.getByTestId('wiki-fallback').textContent(), 'You asked for English. Showing the German version.');
      assert.equal(await page.getByTestId('wiki-outdated').count(), 0);
      assert.equal(await page.getByTestId('wiki-languages').count(), 0);
      const answer = backend.wikiCall(backend.ben, 'GET', `/wiki/pages/${wikiPage.id}`, {}, { query: 'language=de' }).body;
      assert.equal(answer.sourceLanguage, null);
      assert.equal(answer.translation, null);
      assert.equal(answer.fallback, false);
    });
  });

  test('F2: the open page follows a change of the interface language, an open editor keeps its version and input', async () => {
    let wikiPage;
    await withApp({
      locale: 'en-US',
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit', 'wiki.publish']);
        wikiPage = backend.addWikiPage(backend.anna, 'Rufbereitschaft', doc('Montag Anna'), { publish: true });
        backend.addWikiLanguage(wikiPage, 'en', backend.anna, { title: 'On call', content: doc('Monday Anna'), publish: true });
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page, backend) => {
      const content = page.getByTestId('wiki-content');
      await content.getByText('Monday Anna').waitFor();
      await openAccount(page);
      await page.locator('#language').selectOption('de');
      await content.getByText('Montag Anna').waitFor();
      assert.equal(await page.getByTestId('wiki-title').getAttribute('lang'), 'de');
      assert.equal(await page.getByTestId('wiki-fallback').count(), 0);
      await openAccount(page);
      await page.locator('#language').selectOption('en');
      await content.getByText('Monday Anna').waitFor();

      await page.getByTestId('wiki-edit-open').click();
      const editor = page.getByTestId('wiki-editor');
      await editor.getByText('Monday Anna').click();
      await page.keyboard.press('End');
      await page.keyboard.type(' and Ben');
      await openAccount(page);
      await page.locator('#language').selectOption('de');
      await page.getByTestId('wiki-save-state').getByText('Ungespeicherte Änderungen').waitFor();
      assert.equal(await editor.textContent(), 'Monday Anna and Ben', 'the English input stays in the editor');
      await page.getByTestId('wiki-save').click();
      await page.getByText('Entwurf als Revision 2 gespeichert.').waitFor();
      const save = backend.state.requests.findLast((item) => item.method === 'PUT' && item.path.endsWith('/draft'));
      assert.equal(save.query, '?language=en', 'saved into the version that was open');
      await page.getByRole('button', { name: 'Bearbeiten beenden' }).click();
      await content.getByText('Montag Anna').waitFor();
    });
  });

  test('F3, F4: the source comparison names a changed title and is dropped when the source is published again', async () => {
    let wikiPage;
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit', 'wiki.publish']);
        wikiPage = backend.addWikiPage(backend.anna, 'Alter Titel', doc('Gleicher Inhalt'), { publish: true });
        backend.addWikiLanguage(wikiPage, 'en', backend.anna, { title: 'Old title', content: doc('Same content'), publish: true });
        backend.state.wiki.revisions.push({ pageId: wikiPage.id, language: 'en', revision: 2, title: 'Old title', content: doc('Same content again'),
          savedAt: '2026-11-09T09:00:00Z', savedBy: backend.anna.id, basedOn: 1, restoredFrom: null, sourceRevision: 1 });
        wikiPage.variants.en.draftRevision = 2;
        backend.state.wiki.revisions.push({ pageId: wikiPage.id, language: 'de', revision: 2, title: 'Neuer Titel', content: doc('Gleicher Inhalt'),
          savedAt: '2026-11-09T09:00:00Z', savedBy: backend.anna.id, basedOn: 1, restoredFrom: null, sourceRevision: null });
        Object.assign(wikiPage, { draftRevision: 2, publishedRevision: 2 });
      },
      hash: (backend) => `${wikiHash(backend, wikiPage)}`,
    }, async (page, backend) => {
      await page.getByTestId('wiki-languages').locator('[data-language="en"]').click();
      const changed = page.getByTestId('wiki-source-changed');
      await changed.getByText('Diese Übersetzung beruht auf Revision 1 der Fassung Deutsch; veröffentlicht ist inzwischen Revision 2.').waitFor();
      await changed.getByRole('button', { name: 'Änderungen der Ausgangsfassung zeigen' }).click();
      const title = page.getByTestId('wiki-source-title');
      await title.getByText('Alter Titel').waitFor();
      await title.getByText('Neuer Titel').waitFor();
      assert.equal(await title.locator('dd').first().getAttribute('lang'), 'de');
      assert.equal(await page.getByTestId('wiki-source-diff-none').textContent(), 'Der Inhalt ist unverändert, nur der Titel wurde geändert.');
      assert.equal(await page.evaluate(() => document.activeElement?.getAttribute('data-testid')), 'wiki-source-result', 'H2: the focus moves to the result');

      // Meanwhile the source is published a third time; publishing the English draft brings the new pair.
      backend.state.wiki.revisions.push({ pageId: wikiPage.id, language: 'de', revision: 3, title: 'Neuer Titel', content: doc('Gleicher Inhalt', 'Neuer Absatz'),
        savedAt: '2026-11-09T10:00:00Z', savedBy: backend.ben.id, basedOn: 2, restoredFrom: null, sourceRevision: null });
      Object.assign(wikiPage, { draftRevision: 3, publishedRevision: 3 });
      await page.getByTestId('wiki-publish').click();
      await page.getByTestId('wiki-publish-dialog').getByRole('button', { name: 'Revision 2 veröffentlichen' }).click();
      await changed.getByText('Diese Übersetzung beruht auf Revision 1 der Fassung Deutsch; veröffentlicht ist inzwischen Revision 3.').waitFor();
      assert.equal(await page.getByTestId('wiki-source-result').count(), 0, 'the comparison of revisions 1 and 2 is dropped');
      await changed.getByRole('button', { name: 'Änderungen der Ausgangsfassung zeigen' }).click();
      await page.getByTestId('wiki-source-diff').getByText('Neuer Absatz').waitFor();
      assert.equal(await page.getByTestId('wiki-source-diff').locator('ins').first().getAttribute('lang'), 'de');
    });
  });

  test('H2: after adding a version the focus is on its button', async () => {
    let wikiPage;
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit']);
        wikiPage = backend.addWikiPage(backend.anna, 'Fokus', doc('Text'), { publish: true });
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page) => {
      await page.getByTestId('wiki-language-add').click();
      await page.getByText('Die Fassung Englisch ist als Entwurf angelegt.', { exact: false }).waitFor();
      await page.waitForFunction(() => document.activeElement?.getAttribute('data-language') === 'en');
    });
  });

  test('R1: the history belongs to one version; a shown revision and a comparison go with a change of the interface language', async () => {
    let wikiPage;
    await withApp({
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit', 'wiki.publish']);
        wikiPage = backend.addWikiPage(backend.anna, 'Abläufe', doc('Schritt eins'), { publish: true });
        backend.state.wiki.revisions.push({ pageId: wikiPage.id, language: 'de', revision: 2, title: 'Abläufe', content: doc('Schritt zwei'),
          savedAt: '2026-11-10T09:00:00Z', savedBy: backend.anna.id, basedOn: 1, restoredFrom: null, sourceRevision: null });
        wikiPage.draftRevision = 2;
        backend.addWikiLanguage(wikiPage, 'en', backend.anna, { title: 'Procedures', content: doc('Step one'), publish: true });
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page) => {
      await page.getByTestId('wiki-history-open').click();
      const history = page.getByTestId('wiki-history');
      await history.locator('[data-revision="1"]').getByRole('button', { name: 'Ansehen' }).click();
      await history.getByTestId('wiki-revision-content').getByText('Schritt eins').waitFor();
      assert.equal(await history.getByTestId('wiki-revision-content').evaluate((element) => element.parentElement?.closest('[lang]')?.getAttribute('lang')), 'de');
      const compare = history.getByTestId('wiki-compare');
      await compare.getByLabel('Von').selectOption('1');
      await compare.getByLabel('Bis').selectOption('2');
      await compare.getByRole('button', { name: 'Vergleichen' }).click();
      await compare.getByTestId('wiki-compare-diff').getByText('Schritt zwei').waitFor();
      assert.equal(await compare.getByTestId('wiki-compare-diff').locator('ins').first().getAttribute('lang'), 'de');

      // The interface language changes while the history is open: the page follows with its English version.
      await openAccount(page);
      await page.locator('#language').selectOption('en');
      await history.locator('[data-revision="1"]').getByText('Procedures').waitFor();
      assert.equal(await history.getByTestId('wiki-revision-view').count(), 0, 'the German revision is no longer shown');
      assert.equal(await history.getByTestId('wiki-compare-diff').count(), 0, 'the German comparison is dropped');
      await history.locator('[data-revision="1"]').getByRole('button', { name: 'View' }).click();
      await history.getByTestId('wiki-revision-content').getByText('Step one').waitFor();
      assert.equal(await history.getByTestId('wiki-revision-content').evaluate((element) => element.parentElement?.closest('[lang]')?.getAttribute('lang')), 'en');
    });
  });

  test('R1: a late answer of the history is dropped, after a change of the interface language and after a later choice', async () => {
    let wikiPage;
    await withApp({
      locale: 'en-US',
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.edit', 'wiki.publish']);
        wikiPage = backend.addWikiPage(backend.anna, 'Abläufe', doc('Schritt eins'), { publish: true });
        backend.state.wiki.revisions.push({ pageId: wikiPage.id, language: 'de', revision: 2, title: 'Abläufe', content: doc('Schritt zwei'),
          savedAt: '2026-11-10T09:00:00Z', savedBy: backend.anna.id, basedOn: 1, restoredFrom: null, sourceRevision: null });
        wikiPage.draftRevision = 2;
        backend.addWikiLanguage(wikiPage, 'en', backend.anna, { title: 'Procedures', content: doc('Step one'), publish: true });
      },
      hash: (backend) => wikiHash(backend, wikiPage),
    }, async (page) => {
      let held = 0;
      const arrivals = [];
      const releases = [];
      await page.route((url) => /\/wiki\/pages\/[^/]+\/revisions\/1$/.test(url.pathname), async (route) => {
        if (held < 2) {
          held += 1;
          await new Promise((resolve) => { releases.push(resolve); arrivals.shift()?.(); });
        }
        await route.fallback();
      });
      const arrived = () => new Promise((resolve) => { arrivals.push(resolve); });

      await page.getByTestId('wiki-title').getByText('Procedures').waitFor();
      await openAccount(page);
      await page.locator('#language').selectOption('de');
      await page.getByTestId('wiki-title').getByText('Abläufe').waitFor();
      await page.getByTestId('wiki-history-open').click();
      const history = page.getByTestId('wiki-history');
      await history.locator('[data-revision="2"]').waitFor();

      // A later choice wins: revision 1 is held, revision 2 is shown, the late revision 1 changes nothing.
      let first = arrived();
      await history.locator('[data-revision="1"]').getByRole('button', { name: 'Ansehen' }).click();
      await first;
      await history.locator('[data-revision="2"]').getByRole('button', { name: 'Ansehen' }).click();
      await history.getByTestId('wiki-revision-content').getByText('Schritt zwei').waitFor();
      releases.shift()();
      await page.waitForTimeout(300);
      assert.equal(await history.getByTestId('wiki-revision-content').textContent(), 'Schritt zwei', 'the late revision 1 is dropped');

      // A change of the interface language drops the held German answer.
      first = arrived();
      await history.locator('[data-revision="1"]').getByRole('button', { name: 'Ansehen' }).click();
      await first;
      await openAccount(page);
      await page.locator('#language').selectOption('en');
      await history.locator('[data-revision="1"]').getByText('Procedures').waitFor();
      releases.shift()();
      await page.waitForTimeout(300);
      assert.equal(await history.getByTestId('wiki-revision-view').count(), 0, 'the late German revision is not shown in the English history');
    });
  });

  test('H1, N1: the stand in answers like the server for a missing language, also of an unknown page, and a withdrawal of an archived page', () => {
    const backend = createBackend();
    grant(backend, [backend.ben], ['wiki.read']);
    grant(backend, [backend.anna], ['wiki.edit', 'wiki.publish']);
    const wikiPage = backend.addWikiPage(backend.anna, 'Archiv', doc('Text'), { publish: true });
    const path = `/wiki/pages/${wikiPage.id}`;
    const missing = backend.wikiCall(backend.ben, 'POST', `${path}/languages`, {});
    assert.equal(missing.status, 400);
    assert.deepEqual(missing.body.violations, ['language.required']);
    assert.equal(backend.wikiCall(backend.ben, 'POST', `${path}/languages`, { language: 'en' }).status, 403);
    // N1 of the follow up review: as the server, the language is checked before the page, also for an unpublished or unknown page.
    const draftOnly = backend.addWikiPage(backend.anna, 'Entwurf', doc('Nur Entwurf'));
    for (const who of [backend.anna, backend.ben]) {
      for (const id of [draftOnly.id, '00000000-0000-4000-8000-000000000999']) {
        const none = backend.wikiCall(who, 'POST', `/wiki/pages/${id}/languages`, {});
        assert.equal(none.status, 400, id);
        assert.deepEqual(none.body.violations, ['language.required'], id);
        const unknown = backend.wikiCall(who, 'POST', `/wiki/pages/${id}/languages`, { language: 'fr' });
        assert.equal(unknown.status, 400, id);
        assert.deepEqual(unknown.body.violations, ['language.invalid'], id);
      }
    }
    backend.addWikiLanguage(wikiPage, 'en', backend.anna, { publish: true });
    wikiPage.archived = true;
    for (const query of ['language=de', 'language=en']) {
      const answer = backend.wikiCall(backend.anna, 'POST', `${path}/withdraw`, {}, { query });
      assert.equal(answer.status, 409, query);
      assert.equal(answer.body.code, 'wiki.page_archived', query);
    }
  });

  test('the search finds published pages with path and marked snippet, and drafts only on request (TASK-102)', async () => {
    await withApp({
      as: ANNA,
      hash: '#/search',
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.read', 'wiki.edit']);
        const parent = backend.addWikiPage(backend.anna, 'Betrieb', doc('Allgemeines'), { publish: true });
        backend.addWikiPage(backend.anna, 'Sicherung', doc('Die Datensicherung läuft nachts um zwei Uhr.'), { parentId: parent.id, publish: true });
        backend.addWikiPage(backend.anna, 'Plan Datensicherung', doc('Noch offen'));
      },
    }, async (page) => {
      await page.getByRole('tab', { name: 'Wiki', exact: true }).click();
      const form = page.getByRole('search', { name: 'Wiki durchsuchen' });
      await form.getByLabel('Suchtext').fill('datensich');
      await form.getByRole('button', { name: 'Suchen' }).click();
      const hits = page.getByTestId('wiki-hits');
      await hits.waitFor();
      assert.equal(await hits.locator('li').count(), 1, 'the draft only page is not found without the drafts filter');
      const hit = hits.locator('li').first();
      assert.match(await hit.innerText(), /Sicherung/);
      assert.match(await hit.innerText(), /^Betrieb · Deutsch/m, "the path of the parent page");
      assert.equal(await hit.locator('.search-snippet mark').first().innerText(), 'Datensicherung');

      await form.getByLabel('Entwürfe durchsuchen').check();
      await form.getByRole('button', { name: 'Suchen' }).click();
      await page.waitForFunction(() => document.querySelectorAll('[data-testid=wiki-hits] li').length === 2);
      assert.match(await hits.innerText(), /Entwurf, Revision 1/);
    });
  });

  test('a hit opens the language version and the published revision it found, and a hidden parent shows as not available (TASK-102 F2, F5)', async () => {
    let page;
    await withApp({
      as: ANNA,
      hash: '#/search',
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.read', 'wiki.edit']);
        const hidden = backend.addWikiPage(backend.anna, 'Verborgene Mitte', doc('Mitte'));
        page = backend.addWikiPage(backend.anna, 'Leitfaden', doc('Deutscher Text'), { parentId: hidden.id, publish: true });
        backend.addWikiLanguage(page, 'en', backend.anna, { title: 'Guide', content: doc('English handbook text'), publish: true });
        // A newer English draft that does not contain the word found.
        backend.wikiCall(backend.anna, 'PUT', `/wiki/pages/${page.id}/draft`, { title: 'Guide rewritten', content: doc('Rewritten') },
          { headers: { 'if-match': '"1"' }, query: 'language=en' });
      },
    }, async (app) => {
      await app.getByRole('tab', { name: 'Wiki', exact: true }).click();
      const form = app.getByRole('search', { name: 'Wiki durchsuchen' });
      await form.getByLabel('Suchtext').fill('handbook');
      await form.getByRole('button', { name: 'Suchen' }).click();
      const hit = app.getByTestId('wiki-hits').locator('li').first();
      await hit.waitFor();
      assert.match(await hit.innerText(), /^Seite nicht verfügbar · Englisch/m, 'the hidden parent keeps its level without its title');
      assert.equal(await hit.locator('.item-title').getAttribute('lang'), 'en');
      await hit.getByRole('link').click();
      await app.getByTestId('wiki-content').waitFor();
      assert.equal(await app.getByTestId('wiki-title').innerText(), 'Guide');
      assert.match(await app.getByTestId('wiki-content').innerText(), /English handbook text/, 'the published revision the search found');
      assert.match(await app.getByTestId('wiki-published-shown').innerText(), /veröffentlichte Revision 1/);
      await app.getByRole('button', { name: 'Entwurf zeigen' }).click();
      assert.match(await app.getByTestId('wiki-content').innerText(), /Rewritten/);
      assert.equal(await app.getByTestId('wiki-title').innerText(), 'Guide rewritten', 'title and text of the draft together (R1)');
    });
  });

  test('a published hit withdrawn before the click says so and shows the draft only on request (TASK-105 R1)', async () => {
    let page;
    await withApp({
      as: ANNA,
      hash: '#/search',
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.read', 'wiki.edit', 'wiki.publish']);
        page = backend.addWikiPage(backend.anna, 'Alte Ueberschrift', doc('Alte Fassung'), { publish: true });
        backend.wikiCall(backend.anna, 'PUT', `/wiki/pages/${page.id}/draft`, { title: 'Neuer Entwurfstitel', content: doc('Neuer Text') },
          { headers: { 'if-match': '"1"' }, query: 'language=de' });
      },
    }, async (app, backend) => {
      await app.getByRole('tab', { name: 'Wiki', exact: true }).click();
      const form = app.getByRole('search', { name: 'Wiki durchsuchen' });
      await form.getByLabel('Suchtext').fill('ueberschrift');
      await form.getByRole('button', { name: 'Suchen' }).click();
      const hit = app.getByTestId('wiki-hits').locator('li').first();
      await hit.waitFor();
      const withdrawn = backend.wikiCall(backend.anna, 'POST', `/wiki/pages/${page.id}/withdraw`, {}, { query: 'language=de' });
      assert.equal(withdrawn.status, 200);
      await hit.getByRole('link').click();
      await app.getByTestId('wiki-published-gone').waitFor();
      assert.equal(await app.getByTestId('wiki-title').innerText(), 'Nicht mehr veröffentlicht');
      assert.equal(await app.getByTestId('wiki-content').count(), 0, 'no draft without the explicit action');
      assert.doesNotMatch(await app.getByTestId('wiki-page').innerText(), /Neuer Entwurfstitel|Neuer Text/);
      await app.getByTestId('wiki-published-gone').getByRole('button', { name: 'Entwurf zeigen' }).click();
      assert.equal(await app.getByTestId('wiki-title').innerText(), 'Neuer Entwurfstitel');
      assert.match(await app.getByTestId('wiki-content').innerText(), /Neuer Text/);
    });
  });

  for (const [label, english] of [['only version', false], ['German version while the English one stays published', true]]) {
    test(`a reader whose found ${label} was withdrawn before the click is told so (F1 of the Codex review of TASK-105)`, async () => {
      let page;
      await withApp({
        as: BEN,
        hash: '#/search',
        prepare: (backend) => {
          grant(backend, [backend.anna], ['wiki.read', 'wiki.edit', 'wiki.publish']);
          grant(backend, [backend.ben], ['wiki.read']);
          page = backend.addWikiPage(backend.anna, 'Rueckzugsseite', doc('Deutscher Text'), { publish: true });
          if (english) backend.addWikiLanguage(page, 'en', backend.anna, { title: 'Withdrawal page', content: doc('English text'), publish: true });
        },
      }, async (app, backend) => {
        await app.getByRole('tab', { name: 'Wiki', exact: true }).click();
        const form = app.getByRole('search', { name: 'Wiki durchsuchen' });
        await form.getByLabel('Suchtext').fill('rueckzug');
        await form.getByLabel('Sprache').selectOption('de');
        await form.getByRole('button', { name: 'Suchen' }).click();
        const hit = app.getByTestId('wiki-hits').locator('li').first();
        await hit.waitFor();
        const withdrawn = backend.wikiCall(backend.anna, 'POST', `/wiki/pages/${page.id}/withdraw`, {}, { query: 'language=de' });
        assert.equal(withdrawn.status, 200);
        await hit.getByRole('link').click();
        await app.getByTestId('wiki-published-gone').waitFor();
        assert.equal(await app.getByTestId('wiki-title').innerText(), 'Nicht mehr veröffentlicht');
        assert.equal(await app.getByTestId('wiki-content').count(), 0);
        assert.equal(await app.getByTestId('wiki-fallback').count(), 0, 'no fallback notice while the found version is gone');
        if (!english) {
          assert.match(await app.getByTestId('wiki-published-gone').innerText(), /nicht mehr zur Verfügung/);
          return;
        }
        assert.equal(await app.getByTestId('wiki-status').count(), 0, 'no status of the English version beside the notice (H1 of the review of TASK-106)');
        await app.getByTestId('wiki-published-gone').getByRole('button', { name: 'Fassung Englisch zeigen' }).click();
        assert.equal(await app.getByTestId('wiki-title').innerText(), 'Withdrawal page');
        assert.match(await app.getByTestId('wiki-content').innerText(), /English text/);
        await app.getByTestId('wiki-fallback').waitFor();
        assert.match(await app.getByTestId('wiki-status').innerText(), /^Fassung Englisch veröffentlicht: Revision 1/);
      });
    });
  }

  test('after a withdrawn published hit, choosing another language shows its published version, its draft only on request (F1 of the Codex review of TASK-106)', async () => {
    let page;
    await withApp({
      as: ANNA,
      hash: '#/search',
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.read', 'wiki.edit', 'wiki.publish']);
        page = backend.addWikiPage(backend.anna, 'Rueckzugsseite', doc('Deutscher Text'), { publish: true });
        backend.addWikiLanguage(page, 'en', backend.anna, { title: 'English published', content: doc('Published English text'), publish: true });
        const saved = backend.wikiCall(backend.anna, 'PUT', `/wiki/pages/${page.id}/draft`, { title: 'English draft', content: doc('Draft English text') },
          { headers: { 'if-match': '"1"' }, query: 'language=en' });
        assert.equal(saved.status, 200);
      },
    }, async (app, backend) => {
      await app.getByRole('tab', { name: 'Wiki', exact: true }).click();
      const form = app.getByRole('search', { name: 'Wiki durchsuchen' });
      await form.getByLabel('Suchtext').fill('rueckzug');
      await form.getByLabel('Sprache').selectOption('de');
      await form.getByRole('button', { name: 'Suchen' }).click();
      const hit = app.getByTestId('wiki-hits').locator('li').first();
      await hit.waitFor();
      assert.equal(backend.wikiCall(backend.anna, 'POST', `/wiki/pages/${page.id}/withdraw`, {}, { query: 'language=de' }).status, 200);
      await hit.getByRole('link').click();
      await app.getByTestId('wiki-published-gone').waitFor();
      assert.equal(await app.getByTestId('wiki-status').count(), 0);
      await app.getByTestId('wiki-languages').getByRole('button', { name: /^Englisch/ }).click();
      await app.waitForFunction(() => document.querySelector('[data-testid=wiki-title]')?.textContent === 'English published');
      assert.equal(await app.getByTestId('wiki-title').getAttribute('data-stage'), 'published');
      assert.match(await app.getByTestId('wiki-content').innerText(), /Published English text/);
      assert.doesNotMatch(await app.getByTestId('wiki-page').innerText(), /English draft|Draft English text/);
      await app.getByTestId('wiki-published-shown').getByRole('button', { name: 'Entwurf zeigen' }).click();
      assert.equal(await app.getByTestId('wiki-title').innerText(), 'English draft');
      assert.match(await app.getByTestId('wiki-content').innerText(), /Draft English text/);
    });
  });

  for (const [label, choose, englishPublished] of [['the found language again', /^Deutsch/, true], ['a language with a draft only', /^Englisch/, false]]) {
    test(`after a withdrawn published hit, choosing ${label} says it is not published and shows the draft only on request (F1 of the Codex review of TASK-107)`, async () => {
      let page;
      await withApp({
        as: ANNA,
        hash: '#/search',
        prepare: (backend) => {
          grant(backend, [backend.anna], ['wiki.read', 'wiki.edit', 'wiki.publish']);
          page = backend.addWikiPage(backend.anna, 'Rueckzugsseite', doc('Deutscher Text'), { publish: true });
          backend.addWikiLanguage(page, 'en', backend.anna, { title: 'English draft', content: doc('Draft English text'), publish: englishPublished });
          const saved = backend.wikiCall(backend.anna, 'PUT', `/wiki/pages/${page.id}/draft`, { title: 'Deutscher Entwurf', content: doc('Entwurfstext') },
            { headers: { 'if-match': '"1"' }, query: 'language=de' });
          assert.equal(saved.status, 200);
        },
      }, async (app, backend) => {
        await app.getByRole('tab', { name: 'Wiki', exact: true }).click();
        const form = app.getByRole('search', { name: 'Wiki durchsuchen' });
        await form.getByLabel('Suchtext').fill('rueckzug');
        await form.getByLabel('Sprache').selectOption('de');
        await form.getByRole('button', { name: 'Suchen' }).click();
        const hit = app.getByTestId('wiki-hits').locator('li').first();
        await hit.waitFor();
        assert.equal(backend.wikiCall(backend.anna, 'POST', `/wiki/pages/${page.id}/withdraw`, {}, { query: 'language=de' }).status, 200);
        await hit.getByRole('link').click();
        await app.getByTestId('wiki-published-gone').waitFor();
        await app.getByTestId('wiki-languages').getByRole('button', { name: choose }).click();
        await app.getByTestId('wiki-unpublished').waitFor();
        assert.equal(await app.getByTestId('wiki-title').innerText(), 'Nicht veröffentlicht');
        assert.equal(await app.getByTestId('wiki-title').getAttribute('data-stage'), 'unpublished');
        assert.equal(await app.getByTestId('wiki-content').count(), 0, 'no draft without the explicit action');
        assert.equal(await app.getByTestId('wiki-status').count(), 0);
        assert.doesNotMatch(await app.getByTestId('wiki-page').innerText(), /Deutscher Entwurf|Entwurfstext|English draft|Draft English text/);
        await app.getByTestId('wiki-unpublished').getByRole('button', { name: 'Entwurf zeigen' }).click();
        const [title, text] = choose.source.includes('Deutsch') ? ['Deutscher Entwurf', /Entwurfstext/] : ['English draft', /Draft English text/];
        await app.waitForFunction((wanted) => document.querySelector('[data-testid=wiki-title]')?.textContent === wanted, title);
        assert.match(await app.getByTestId('wiki-content').innerText(), text);
      });
    });
  }

  test('a draft shown after a published hit counts only for its language; another language opens published (F1 of the Codex review of TASK-107)', async () => {
    await withApp({
      as: ANNA,
      hash: '#/search',
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.read', 'wiki.edit', 'wiki.publish']);
        const page = backend.addWikiPage(backend.anna, 'Sprachseite', doc('Deutscher Text'), { publish: true });
        backend.addWikiLanguage(page, 'en', backend.anna, { title: 'English published', content: doc('Published English text'), publish: true });
        for (const [language, title, text] of [['de', 'Deutscher Entwurf', 'Entwurfstext'], ['en', 'English draft', 'Draft English text']]) {
          const saved = backend.wikiCall(backend.anna, 'PUT', `/wiki/pages/${page.id}/draft`, { title, content: doc(text) },
            { headers: { 'if-match': '"1"' }, query: `language=${language}` });
          assert.equal(saved.status, 200);
        }
      },
    }, async (app) => {
      await app.getByRole('tab', { name: 'Wiki', exact: true }).click();
      const form = app.getByRole('search', { name: 'Wiki durchsuchen' });
      await form.getByLabel('Suchtext').fill('sprachseite');
      await form.getByLabel('Sprache').selectOption('de');
      await form.getByRole('button', { name: 'Suchen' }).click();
      const hit = app.getByTestId('wiki-hits').locator('li').first();
      await hit.waitFor();
      await hit.getByRole('link').click();
      await app.getByTestId('wiki-published-shown').waitFor();
      assert.equal(await app.getByTestId('wiki-title').innerText(), 'Sprachseite');
      await app.getByTestId('wiki-published-shown').getByRole('button', { name: 'Entwurf zeigen' }).click();
      assert.equal(await app.getByTestId('wiki-title').innerText(), 'Deutscher Entwurf');
      await app.getByTestId('wiki-languages').getByRole('button', { name: /^Englisch/ }).click();
      await app.waitForFunction(() => document.querySelector('[data-testid=wiki-title]')?.textContent === 'English published');
      assert.equal(await app.getByTestId('wiki-title').getAttribute('data-stage'), 'published');
      assert.match(await app.getByTestId('wiki-content').innerText(), /Published English text/);
      assert.doesNotMatch(await app.getByTestId('wiki-page').innerText(), /English draft|Draft English text/);
      await app.getByTestId('wiki-languages').getByRole('button', { name: /^Deutsch/ }).click();
      await app.waitForFunction(() => document.querySelector('[data-testid=wiki-title]')?.textContent === 'Sprachseite');
      assert.equal(await app.getByTestId('wiki-title').getAttribute('data-stage'), 'published', 'choosing again is a new choice of the published version');
    });
  });

  test('moving, archiving and restoring after a published hit keep the published entry in every language (F1 of the Codex review of TASK-108)', async () => {
    await withApp({
      as: ANNA,
      hash: '#/search',
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.read', 'wiki.edit', 'wiki.publish']);
        backend.addWikiPage(backend.anna, 'Oberseite', doc('Oben'), { publish: true });
        const page = backend.addWikiPage(backend.anna, 'Sprachseite', doc('Deutscher Text'), { publish: true });
        backend.addWikiLanguage(page, 'en', backend.anna, { title: 'English published', content: doc('Published English text'), publish: true });
        for (const [language, title, text] of [['de', 'Deutscher Entwurf', 'Entwurfstext'], ['en', 'English draft', 'Draft English text']]) {
          const saved = backend.wikiCall(backend.anna, 'PUT', `/wiki/pages/${page.id}/draft`, { title, content: doc(text) },
            { headers: { 'if-match': '"1"' }, query: `language=${language}` });
          assert.equal(saved.status, 200);
        }
      },
    }, async (app) => {
      await app.getByRole('tab', { name: 'Wiki', exact: true }).click();
      const form = app.getByRole('search', { name: 'Wiki durchsuchen' });
      await form.getByLabel('Suchtext').fill('sprachseite');
      await form.getByLabel('Sprache').selectOption('de');
      await form.getByRole('button', { name: 'Suchen' }).click();
      const hit = app.getByTestId('wiki-hits').locator('li').first();
      await hit.waitFor();
      await hit.getByRole('link').click();
      await app.getByTestId('wiki-published-shown').waitFor();
      const published = async (title, text) => {
        assert.equal(await app.getByTestId('wiki-title').innerText(), title);
        assert.equal(await app.getByTestId('wiki-title').getAttribute('data-stage'), 'published');
        assert.match(await app.getByTestId('wiki-content').innerText(), text);
        assert.doesNotMatch(await app.getByTestId('wiki-page').innerText(), /Deutscher Entwurf|Entwurfstext|English draft|Draft English text/);
      };

      await app.getByTestId('wiki-move-open').click();
      await app.getByTestId('wiki-move').getByLabel('Elternseite').selectOption({ label: 'Oberseite' });
      await app.getByTestId('wiki-move').getByRole('button', { name: 'Verschieben' }).click();
      await app.getByText('Die Seite ist verschoben.').waitFor();
      await published('Sprachseite', /Deutscher Text/);

      app.once('dialog', (dialog) => void dialog.accept());
      await app.getByTestId('wiki-archive').click();
      await app.getByText('Die Seite ist archiviert.').waitFor();
      await published('Sprachseite', /Deutscher Text/);
      await app.getByTestId('wiki-unarchive').click();
      await app.getByText('Die Seite ist wiederhergestellt.').waitFor();
      await published('Sprachseite', /Deutscher Text/);

      await app.getByTestId('wiki-languages').getByRole('button', { name: /^Englisch/ }).click();
      await app.waitForFunction(() => document.querySelector('[data-testid=wiki-title]')?.textContent === 'English published');
      await published('English published', /Published English text/);
      await app.getByTestId('wiki-published-shown').getByRole('button', { name: 'Entwurf zeigen' }).click();
      assert.equal(await app.getByTestId('wiki-title').innerText(), 'English draft', 'the draft still opens by its own action');
    });
  });

  test('a published hit shows the published title above the published text, also when the draft has another title (TASK-105 R1)', async () => {
    await withApp({
      as: ANNA,
      hash: '#/search',
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.read', 'wiki.edit']);
        const page = backend.addWikiPage(backend.anna, 'Alte Ueberschrift', doc('Alte Fassung'), { publish: true });
        backend.wikiCall(backend.anna, 'PUT', `/wiki/pages/${page.id}/draft`, { title: 'Neuer Entwurfstitel', content: doc('Neuer Text') },
          { headers: { 'if-match': '"1"' }, query: 'language=de' });
      },
    }, async (app) => {
      await app.getByRole('tab', { name: 'Wiki', exact: true }).click();
      const form = app.getByRole('search', { name: 'Wiki durchsuchen' });
      await form.getByLabel('Suchtext').fill('ueberschrift');
      await form.getByRole('button', { name: 'Suchen' }).click();
      const hit = app.getByTestId('wiki-hits').locator('li').first();
      await hit.waitFor();
      await hit.getByRole('link').click();
      await app.getByTestId('wiki-content').waitFor();
      assert.equal(await app.getByTestId('wiki-title').innerText(), 'Alte Ueberschrift', 'the title the search found');
      assert.match(await app.getByTestId('wiki-content').innerText(), /Alte Fassung/);
    });
  });

  test('the draft and archive filters follow the project chosen and a failed next page is retried with its own offset (TASK-102 H4)', async () => {
    await withApp({
      as: ANNA,
      hash: '#/search',
      prepare: (backend) => {
        grant(backend, [backend.anna], ['wiki.read', 'wiki.edit']);
        for (let n = 1; n <= 25; n += 1) backend.addWikiPage(backend.anna, `Seite ${String(n).padStart(2, '0')}`, doc('Gemeinsam'), { publish: true });
      },
    }, async (app) => {
      await app.getByRole('tab', { name: 'Wiki', exact: true }).click();
      const form = app.getByRole('search', { name: 'Wiki durchsuchen' });
      await form.getByLabel('Entwürfe durchsuchen').check();
      assert.equal(await form.getByLabel('Archivierte einbeziehen').count(), 0, 'no archive filter without wiki.publish');
      await form.getByLabel('Entwürfe durchsuchen').uncheck();
      await form.getByLabel('Suchtext').fill('gemeinsam');
      await form.getByRole('button', { name: 'Suchen' }).click();
      await app.getByTestId('wiki-hits').waitFor();
      assert.equal(await app.getByTestId('wiki-hits').locator('li').count(), 20);
      let failing = true;
      await app.route('**/api/v1/search/wiki?*', async (route) => {
        if (failing) {
          failing = false;
          return route.fulfill({ status: 500, contentType: 'application/problem+json', body: JSON.stringify({ title: 'Fehler', status: 500, code: 'server.error' }) });
        }
        return route.fallback();
      });
      await app.getByRole('button', { name: 'Weitere Treffer' }).click();
      await app.getByRole('button', { name: 'Erneut versuchen' }).click();
      await app.waitForFunction(() => document.querySelectorAll('[data-testid=wiki-hits] li').length === 5);
      assert.match(await app.getByTestId('wiki-hits').innerText(), /Seite 21/);
      assert.equal(await app.evaluate(() => document.activeElement?.id), 'wiki-hits', 'after paging the focus is on the heading of the result');
    });
  });

  test('filters switched on in a project with wiki.publish are hidden and not sent after the change to a project to read only (TASK-105 N2)', async () => {
    let reading;
    await withApp({
      as: ANNA,
      hash: '#/search',
      prepare: (backend) => {
        reading = { id: '00000000-0000-4000-8000-000000105002', key: 'LESE', name: 'Nur lesen', description: null, version: 1, configurationVersion: 1,
          createdAt: backend.project.createdAt, updatedAt: backend.project.updatedAt };
        backend.state.projects.push(reading);
        backend.state.members.set(reading.id, [{ accountId: backend.anna.id, addedAt: reading.createdAt }]);
        backend.state.configurations.set(reading.id, structuredClone(backend.state.configurations.get(backend.project.id)));
        backend.state.groups.push({ id: '00000000-0000-4000-8000-000000105001', name: 'Wiki je Projekt', members: [backend.anna.id], fields: [],
          actions: [...['wiki.read', 'wiki.edit', 'wiki.publish'].map((action) => ({ action, projectId: backend.project.id })),
            { action: 'wiki.read', projectId: reading.id }] });
        backend.addWikiPage(backend.anna, 'Gelesen', doc('Gemeinsam'), { publish: true, projectId: reading.id });
      },
    }, async (app, backend) => {
      await app.getByRole('tab', { name: 'Wiki', exact: true }).click();
      const form = app.getByRole('search', { name: 'Wiki durchsuchen' });
      await form.getByLabel('Projekt').selectOption(backend.project.id);
      await form.getByLabel('Entwürfe durchsuchen').check();
      await form.getByLabel('Archivierte einbeziehen').check();
      await form.getByLabel('Projekt').selectOption(reading.id);
      assert.equal(await form.getByLabel('Entwürfe durchsuchen').count(), 0, 'no draft filter in a project to read only');
      assert.equal(await form.getByLabel('Archivierte einbeziehen').count(), 0, 'no archive filter in a project to read only');
      const sent = [];
      app.on('request', (request) => { if (request.url().includes('/api/v1/search/wiki?')) sent.push(new URL(request.url()).searchParams); });
      await form.getByLabel('Suchtext').fill('gemeinsam');
      await form.getByRole('button', { name: 'Suchen' }).click();
      await app.getByTestId('wiki-hits').waitFor();
      assert.match(await app.getByTestId('wiki-hits').innerText(), /Gelesen/);
      assert.equal(sent.length, 1);
      assert.equal(sent[0].get('project'), reading.id);
      assert.notEqual(sent[0].get('drafts'), 'true', 'the hidden draft filter is not sent');
      assert.notEqual(sent[0].get('archived'), 'true', 'the hidden archive filter is not sent');
      // Back in the first project the filters are offered again, cleared.
      await form.getByLabel('Projekt').selectOption(backend.project.id);
      assert.equal(await form.getByLabel('Entwürfe durchsuchen').isChecked(), false);
      assert.equal(await form.getByLabel('Archivierte einbeziehen').isChecked(), false);
    });
  });
});

// TASK-105 N1: the stand in answers the cases of WikiSearchApiTest like the server, so that the browser tests see the same
// hits, order, marks and refusals.
describe('the wiki search of the stand in answers like the server (TASK-105 N1)', () => {
  const setup = (actions = ['wiki.read', 'wiki.edit', 'wiki.publish']) => {
    const backend = createBackend();
    grant(backend, [backend.anna], actions);
    return backend;
  };
  const search = (backend, query) => backend.wikiSearchCall(backend.anna, query);
  const archive = (backend, page) => {
    const answer = backend.wikiCall(backend.anna, 'POST', `/wiki/pages/${page.id}/archive`, { version: page.version }, { query: 'language=de' });
    assert.equal(answer.status, 200);
  };

  test('words spread over title and text rank above the text alone', () => {
    const backend = setup();
    backend.addWikiPage(backend.anna, 'Nur Text', doc('verteilta verteiltb'), { publish: true });
    backend.addWikiPage(backend.anna, 'Titel verteilta', doc('verteiltb'), { publish: true });
    const found = search(backend, `q=${encodeURIComponent('verteilta verteiltb')}`);
    assert.deepEqual(found.body.items.map((hit) => hit.title), ['Titel verteilta', 'Nur Text']);
  });

  test('an archived parent is a placeholder and the path goes on to the root', () => {
    const backend = setup();
    const root = backend.addWikiPage(backend.anna, 'Wurzel', doc('Oben'), { publish: true });
    const parent = backend.addWikiPage(backend.anna, 'Eltern', doc('Mitte'), { parentId: root.id, publish: true });
    const child = backend.addWikiPage(backend.anna, 'Kind', doc('archivpfad'), { parentId: parent.id, publish: true });
    archive(backend, child);
    archive(backend, parent);
    for (const query of ['q=archivpfad&archived=true', 'q=archivpfad&archived=true&drafts=true']) {
      const found = search(backend, query);
      assert.equal(found.body.total, 1);
      assert.deepEqual(found.body.items[0].path, [{ id: root.id, title: 'Wurzel', available: true }, { id: null, title: null, available: false }]);
    }
  });

  test('a compatibility symbol at the start of a word is marked in title and excerpt', () => {
    const backend = setup();
    backend.addWikiPage(backend.anna, 'Titel Ⓐlpha', doc(`${'Vorwort '.repeat(40)}Ⓐlpha Ende`), { publish: true });
    const hit = search(backend, 'q=alpha').body.items[0];
    assert.deepEqual(hit.titleMarks, [{ start: 6, end: 11 }]);
    assert.equal(hit.snippet.cutStart, true);
    const [mark] = hit.snippet.marks;
    assert.equal(hit.snippet.text.slice(mark.start, mark.end), 'Ⓐlpha');
  });

  test('composed jamo and a final sigma are marked like the index, and U+FEFF alone finds nothing (F2, F3 of the Codex review of TASK-105)', () => {
    const backend = setup();
    backend.addWikiPage(backend.anna, 'İ ΟΣ', doc('Vorwort \u3131\u314F Ende'), { publish: true });
    const jamo = search(backend, `q=${encodeURIComponent('\uAC00')}`).body;
    assert.equal(jamo.total, 1);
    const [mark] = jamo.items[0].snippet.marks;
    assert.equal(jamo.items[0].snippet.text.slice(mark.start, mark.end), '\u3131\u314F');
    const sigma = search(backend, `q=${encodeURIComponent('ος')}`).body;
    assert.equal(sigma.total, 1);
    assert.deepEqual(sigma.items[0].titleMarks, [{ start: 2, end: 4 }]);
    assert.deepEqual(search(backend, `q=${encodeURIComponent('\uFEFF')}`).body, { total: 0, items: [] });
  });

  test('a mark covers only the characters of its word, and the sigma is lowered as in Java (F3, F4 of the Codex review of TASK-106)', () => {
    const backend = setup();
    backend.addWikiPage(backend.anna, '\u30AB\u3099\u3099\uFF9E\u0334\uFF9E\u0334 end', doc('Text'), { publish: true });
    assert.deepEqual(search(backend, `q=${encodeURIComponent('\u30AC')}`).body.items[0].titleMarks, [{ start: 0, end: 2 }]);
    assert.deepEqual(search(backend, 'q=end').body.items[0].titleMarks, [{ start: 8, end: 11 }]);
    // Java 21 lowers these sigmas to σ inside one word of its word break rules, and the index holds them so (SearchText.terms).
    // F4 of the Codex review of TASK-107: a colon and a middle dot end the word, as do a comma between a letter and a number;
    // a quotation mark between letters, a comma between numbers and a format character beside a hyphen do not.
    for (const [title, word] of [['A\u03A31A', 'a\u03C31a'], ['A\u03A3-A', 'a\u03C3'], ['A\u03A3_A', 'a\u03C3'], ['A\u03A3 A', 'a\u03C2'], ['A1\u03A3', 'a1\u03C2'],
      ['A\u03A3:A', 'a\u03C2'], ['A\u03A3\u00B7A', 'a\u03C2'], ['A\u03A3"A', 'a\u03C3'], ['A1\u03A3,1', 'a1\u03C2'], ['A\u03A31,1A', 'a\u03C31'],
      ['A\u03A3\u2060-A', 'a\u03C3'], ['A\u03A3\u1ACFA', 'a\u03C2'], ['A\u03A3\uA7F1A', 'a\u03C2'], ['A\u03A3\u0334\u1ACFA', 'a\u03C2']]) {
      const own = setup();
      own.addWikiPage(own.anna, title, doc('Text'), { publish: true });
      const found = search(own, `q=${encodeURIComponent(word)}`).body;
      assert.equal(found.total, 1, `${title} ${word}`);
      assert.equal(found.items[0].titleMarks[0].start, 0, title);
      const other = word.replace(/[\u03C2\u03C3]/, (ch) => (ch === '\u03C2' ? '\u03C3' : '\u03C2'));
      assert.equal(search(own, `q=${encodeURIComponent(other)}`).body.total, 0, `${title} ${other}`);
    }
    // F4 of the Codex review of TASK-108: U+1ACF and U+A7F1 are unassigned in Java 21 but known to newer JavaScript engines;
    // the stand in treats them as Java does. The limit of the stand in: compared with Java 21 for every character of the BMP in
    // eight contexts (507,648 texts) and for 100,000 random texts with such characters without a difference; a character outside
    // the BMP beside a sigma can still differ, the server alone is the measure.
  });

  test('several words of one character and its marks keep their own places (F3 of the Codex review of TASK-107)', () => {
    for (const [title, query, marks] of [['\u00BD\u1161', '1', [{ start: 0, end: 1 }]], ['\u00BD\u1161', '2\u1161', [{ start: 0, end: 2 }]],
      ['\u0E01\u0E33', '\u0E01', [{ start: 0, end: 1 }]], ['\u0E01\u0E33', '\u0E32', [{ start: 1, end: 2 }]],
      ['\u{10400}\u0334\u1161', '\u1161', [{ start: 3, end: 4 }]], [`A${'\u0334'.repeat(20)}\u0301 x`, '\u00E1', [{ start: 0, end: 22 }]]]) {
      const backend = setup();
      backend.addWikiPage(backend.anna, title, doc('Text'), { publish: true });
      const found = search(backend, `q=${encodeURIComponent(query)}`).body;
      assert.equal(found.total, 1, `${title} ${query}`);
      assert.deepEqual(found.items[0].titleMarks, marks, `${title} ${query}`);
    }
  });

  test('a long word and a long run of marks are searched and marked without exceeding the call stack (F3 of the Codex review of TASK-108)', () => {
    for (const [text, query, marked] of [[`wort ${'x'.repeat(150_000)}`, 'wort', 'wort'],
      [`wort A${'\u0334'.repeat(150_000)}\u0301`, '\u00E1', `A${'\u0334'.repeat(150_000)}\u0301`]]) {
      const backend = setup();
      backend.addWikiPage(backend.anna, 'Langtext', doc(text), { publish: true });
      const found = search(backend, `q=${encodeURIComponent(query)}`);
      assert.equal(found.status, 200);
      assert.equal(found.body.total, 1, query);
      const { snippet } = found.body.items[0];
      assert.equal(snippet.marks.length, 1, query);
      assert.equal(snippet.text.slice(snippet.marks[0].start, snippet.marks[0].end), marked.slice(0, snippet.marks[0].end - snippet.marks[0].start));
    }
  });

  test('the limits count code points after NFKC and a word after the limit of the index is not found', () => {
    const backend = setup();
    assert.equal(search(backend, `q=${encodeURIComponent('ﬁ'.repeat(26))}`).status, 400);
    const emoji = search(backend, `q=${encodeURIComponent('\u{1F600}'.repeat(150))}`);
    assert.equal(emoji.status, 200);
    assert.equal(emoji.body.total, 0);
    backend.addWikiPage(backend.anna, 'Lang', doc(`anfang ${'fueller '.repeat(30_000)}spaet`), { publish: true });
    assert.equal(search(backend, 'q=anfang').body.total, 1);
    assert.equal(search(backend, 'q=spaet').body.total, 0);
  });
});
