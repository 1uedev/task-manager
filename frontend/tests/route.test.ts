import assert from 'node:assert/strict';
import { test } from 'node:test';
import { hrefFor, routeFromHash, routes, section } from '../src/app/route.ts';

const ID = '0f8b7c1e-1111-4222-8333-444455556666';

test('known hashes select their page, anything else falls back to the start page', () => {
  for (const route of routes) assert.deepEqual(routeFromHash(hrefFor(route)), { name: route });
  assert.deepEqual(routeFromHash(''), { name: 'start' });
  assert.deepEqual(routeFromHash('#/unknown'), { name: 'start' });
  assert.deepEqual(routeFromHash('#/__proto__'), { name: 'start' });
});

test('detail pages carry checked identifiers only', () => {
  assert.deepEqual(routeFromHash(`#/projects/${ID}`), { name: 'project', id: ID, tab: 'tickets' });
  assert.deepEqual(routeFromHash(`#/projects/${ID}/members`), { name: 'project', id: ID, tab: 'members' });
  assert.deepEqual(routeFromHash(`#/projects/${ID}/tickets/12`), { name: 'ticket', projectId: ID, number: 12 });
  assert.deepEqual(routeFromHash(`#/groups/${ID}`), { name: 'group', id: ID });
  for (const bad of ['#/projects/x', `#/projects/${ID}/tickets/0`, `#/projects/${ID}/tickets/1e3`, `#/projects/${ID}/other`,
    `#/groups/${ID}/x`, `#/projects/${ID.toUpperCase()}`]) {
    assert.deepEqual(routeFromHash(bad), { name: 'start' }, bad);
  }
  for (const route of [{ name: 'project', id: ID, tab: 'tags' }, { name: 'ticket', projectId: ID, number: 3 }, { name: 'group', id: ID }] as const) {
    assert.deepEqual(routeFromHash(hrefFor(route)), route);
  }
  assert.equal(section({ name: 'ticket', projectId: ID, number: 3 }), 'projects');
  assert.equal(section({ name: 'group', id: ID }), 'groups');
});

test('the wiki of a project and its pages carry checked identifiers only (TASK-093)', () => {
  const PAGE = '1a2b3c4d-5555-4666-8777-888899990000';
  assert.deepEqual(routeFromHash(`#/wiki/${ID}`), { name: 'wikiPage', projectId: ID, pageId: null });
  assert.deepEqual(routeFromHash(`#/wiki/${ID}/${PAGE}`), { name: 'wikiPage', projectId: ID, pageId: PAGE });
  for (const route of [{ name: 'wikiPage', projectId: ID, pageId: null }, { name: 'wikiPage', projectId: ID, pageId: PAGE }] as const) {
    assert.deepEqual(routeFromHash(hrefFor(route)), route);
  }
  for (const bad of ['#/wiki/x', `#/wiki/${ID}/x`, `#/wiki/${ID}/${PAGE}/more`, `#/wiki/${ID}/${PAGE}/de/more`, `#/wiki/${ID.toUpperCase()}`]) {
    assert.deepEqual(routeFromHash(bad), { name: 'start' }, bad);
  }
  // Wiki and requirements are areas of the projects in the navigation (TASK-187), also their lists of all projects.
  assert.equal(section({ name: 'wikiPage', projectId: ID, pageId: PAGE }), 'projects');
  assert.equal(section({ name: 'wiki' }), 'projects');
});

test('a search hit opens the wiki page in the language version and stage it found (TASK-102, F5)', () => {
  const PAGE = '1a2b3c4d-5555-4666-8777-888899990000';
  for (const route of [{ name: 'wikiPage', projectId: ID, pageId: PAGE, language: 'en', published: true },
    { name: 'wikiPage', projectId: ID, pageId: PAGE, language: 'de', published: false }] as const) {
    assert.deepEqual(routeFromHash(hrefFor(route)), route);
  }
  assert.equal(hrefFor({ name: 'wikiPage', projectId: ID, pageId: PAGE, language: 'en', published: true }), `#/wiki/${ID}/${PAGE}/en/published`);
  for (const bad of [`#/wiki/${ID}/${PAGE}/fr`, `#/wiki/${ID}/${PAGE}/en/draft`, `#/wiki/${ID}/${PAGE}/en/published/more`]) {
    assert.deepEqual(routeFromHash(bad), { name: 'start' }, bad);
  }
});

test('the requirements of a project and one requirement carry checked identifiers only (TASK-096)', () => {
  const REQ = '2b3c4d5e-6666-4777-8888-999900001111';
  assert.deepEqual(routeFromHash('#/requirements'), { name: 'requirements' });
  assert.deepEqual(routeFromHash(`#/requirements/${ID}`), { name: 'requirementPage', projectId: ID, requirementId: null });
  assert.deepEqual(routeFromHash(`#/requirements/${ID}/${REQ}`), { name: 'requirementPage', projectId: ID, requirementId: REQ });
  for (const route of [{ name: 'requirementPage', projectId: ID, requirementId: null }, { name: 'requirementPage', projectId: ID, requirementId: REQ }] as const) {
    assert.deepEqual(routeFromHash(hrefFor(route)), route);
  }
  for (const bad of ['#/requirements/x', `#/requirements/${ID}/x`, `#/requirements/${ID}/${REQ}/more`]) {
    assert.deepEqual(routeFromHash(bad), { name: 'start' }, bad);
  }
  assert.equal(section({ name: 'requirementPage', projectId: ID, requirementId: REQ }), 'projects');
  assert.equal(section({ name: 'requirements' }), 'projects');
});

test('the areas of the search carry their text, an unknown area falls back to the start page (TASK-104)', () => {
  assert.deepEqual(routeFromHash('#/search/all?q=HELP-12'), { name: 'searchArea', area: 'all', q: 'HELP-12' });
  assert.deepEqual(routeFromHash('#/search?q=drucker'), { name: 'searchArea', area: 'all', q: 'drucker' });
  assert.deepEqual(routeFromHash('#/search/wiki'), { name: 'searchArea', area: 'wiki', q: '' });
  assert.deepEqual(routeFromHash('#/search/other'), { name: 'start' });
  for (const route of [{ name: 'searchArea', area: 'tickets', q: 'a&b c/d?' }, { name: 'searchArea', area: 'requirements', q: '' }] as const) {
    assert.deepEqual(routeFromHash(hrefFor(route)), route);
  }
  assert.equal(section({ name: 'searchArea', area: 'all', q: 'x' }), 'search');
});
