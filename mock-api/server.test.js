import { test } from 'node:test';
import assert from 'node:assert/strict';
import { once } from 'node:events';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { createMockServer } from './server.js';

async function fixture(t, options = {}) {
  const server = createMockServer(options).listen(0, '127.0.0.1');
  await once(server, 'listening');
  t.after(() => { if (!server.listening) return; server.closeAllConnections(); return new Promise(resolve => server.close(resolve)); });
  const base = `http://127.0.0.1:${server.address().port}/api`;
  function client(initialCookie = '') {
    let cookie = initialCookie;
    return async (method, path, body) => {
      const response = await fetch(base + path, { method, headers: {
        'Content-Type': 'application/json', Cookie: cookie,
      }, body: body === undefined ? undefined : JSON.stringify(body) });
      const set = response.headers.get('set-cookie');
      if (set) cookie = set.split(';')[0];
      return { status: response.status, data: await response.json(), cookie: set };
    };
  }
  return { client, server };
}
const login = (c, email = 'demo@example.test') => c('POST', '/session', { email, password: 'demo1234' });

test('session cookie, wrong password, restoration, logout and idle expiry', async t => {
  let now = Date.now();
  const { client } = await fixture(t, { now: () => now });
  const c = client();
  assert.equal((await c('GET', '/session')).status, 404);
  assert.equal((await c('GET', '/crm/time-tracking/meta')).status, 401);
  assert.equal((await c('POST', '/session', { email: 'demo@example.test', password: 'bad' })).status, 401);
  const signedIn = await login(c);
  assert.match(signedIn.cookie, /HttpOnly; SameSite=Strict/);
  assert.equal((await c('GET', '/session')).data.user.id, 1);
  assert.equal((await c('DELETE', '/session')).data, null);
  assert.equal((await c('GET', '/session')).status, 404);
  await login(c);
  now += 30 * 86400000;
  assert.equal((await c('GET', '/session')).status, 404);
});

test('timer lifecycle, duplicate start, metadata and ownership', async t => {
  const { client } = await fixture(t);
  const c = client(), other = client();
  await login(c); await login(other, 'other@example.test');
  const started = await c('POST', '/crm/time-entries/start', { title: 'Test', project_id: 1, started_at: '2026-10-20T10:00:00' });
  assert.equal(started.status, 200);
  const id = started.data.id;
  assert.equal((await c('GET', '/crm/time-tracking/meta')).data.active_timer.id, id);
  assert.equal((await c('POST', '/crm/time-entries/start', { title: 'Duplicitní' })).data.code, 'timer_already_running');
  assert.equal((await other('POST', `/crm/time-entries/${id}/stop`, {})).status, 403);
  assert.equal((await other('DELETE', `/crm/time-entries/${id}`)).status, 403);
  assert.equal((await c('POST', `/crm/time-entries/${id}/stop`, { ended_at: '2026-10-20T09:00:00' })).status, 400);
  const stopped = await c('POST', `/crm/time-entries/${id}/stop`, { ended_at: '2026-10-20T10:42:00' });
  assert.equal(stopped.data.duration_minutes, 42);
  assert.equal(stopped.data.is_running, false);
  assert.equal((await c('POST', `/crm/time-entries/${id}/stop`, {})).data.code, 'timer_not_running');
  assert.equal((await c('GET', '/crm/time-tracking/meta')).data.active_timer, null);
});

test('manual entries, project/date filters, sorting, update and deletion', async t => {
  const { client } = await fixture(t);
  const c = client(), other = client(); await login(c); await login(other, 'other@example.test');
  const created = await c('POST', '/crm/time-entries', { title: 'Ruční test', project_id: 2,
    started_at: '2025-02-03T09:00', duration_minutes: 75, note: 'Poznámka' });
  assert.equal(created.status, 200);
  assert.equal(created.data.ended_at, '2025-02-03T10:15:00');
  const id = created.data.id;
  const query = '/crm/time-entries?from=2025-02-03&to=2025-02-03&project_id=2';
  assert.deepEqual((await c('GET', query)).data.map(e => e.id), [id]);
  assert.deepEqual((await c('GET', query.replace('project_id=2', 'project_id=1'))).data, []);
  assert.deepEqual((await other('GET', query)).data, []);
  const updated = await c('POST', `/crm/time-entries/${id}`, { title: 'Upraveno',
    started_at: '2025-02-03T08:00', ended_at: '2025-02-03T09:30' });
  assert.equal(updated.data.duration_minutes, 90);
  assert.equal((await c('GET', '/crm/time-entries?from=2025-02-03&to=2025-02-03&project_id=without-project')).data.length, 1);
  assert.equal((await c('DELETE', `/crm/time-entries/${id}`)).data.ok, true);
  assert.equal((await c('GET', query)).data.length, 0);
});

test('history pagination preserves ordering, filters, ownership and unpaginated responses', async t => {
  const { client } = await fixture(t);
  const c = client(), other = client();
  await login(c); await login(other, 'other@example.test');
  const ids = [];
  for (const [index, projectId] of [1, 2, null, 1, 1].entries()) {
    const created = await c('POST', '/crm/time-entries', {
      title: `Stránkování ${index}`, project_id: projectId,
      started_at: `2025-06-03T${index < 2 ? '09' : '10'}:00`,
      duration_minutes: 30, is_billable: index % 2 === 0,
    });
    assert.equal(created.status, 200);
    ids.push(created.data.id);
  }
  const foreign = await other('POST', '/crm/time-entries', {
    title: 'Cizí záznam', project_id: 1, started_at: '2025-06-03T11:00', duration_minutes: 30,
  });
  assert.equal(foreign.status, 200);

  const query = '/crm/time-entries?from=2025-06-03&to=2025-06-03';
  const original = await c('GET', query);
  assert.ok(Array.isArray(original.data));
  assert.deepEqual(original.data.map(e => e.id), ids.toReversed());

  const received = [];
  for (const page of [1, 2, 3]) {
    const result = await c('GET', `${query}&page=${page}&limit=2`);
    assert.equal(result.status, 200);
    assert.equal(result.data.page, page);
    assert.equal(result.data.limit, 2);
    assert.equal(result.data.total, 5);
    assert.equal(result.data.total_pages, 3);
    assert.equal(result.data.has_next, page < 3);
    received.push(...result.data.items);
  }
  assert.deepEqual(received, original.data);

  const filtered = await c('GET', `${query}&project_id=1&is_billable=true&page=1&limit=1`);
  assert.equal(filtered.data.total, 2);
  assert.equal(filtered.data.total_pages, 2);
  assert.equal(filtered.data.has_next, true);
  assert.deepEqual(filtered.data.items.map(e => e.id), [ids[4]]);
  const lastFiltered = await c('GET', `${query}&project_id=1&is_billable=true&page=2&limit=1`);
  assert.deepEqual(lastFiltered.data.items.map(e => e.id), [ids[0]]);
  assert.equal(lastFiltered.data.has_next, false);

  const withoutProject = await c('GET', `${query}&project_id=without-project&page=1`);
  assert.equal(withoutProject.data.total, 1);
  assert.deepEqual(withoutProject.data.items.map(e => e.id), [ids[2]]);

  const ownOnly = await other('GET', `${query}&user_id=1&page=1`);
  assert.equal(ownOnly.data.total, 1);
  assert.deepEqual(ownOnly.data.items.map(e => e.id), [foreign.data.id]);
});

test('pagination defaults, empty results, out-of-range pages and required session', async t => {
  const { client } = await fixture(t);
  const c = client();
  assert.equal((await c('GET', '/crm/time-entries?page=1')).status, 401);
  await login(c);
  const query = '/crm/time-entries?from=2025-06-03&to=2025-06-03';
  const empty = await c('GET', `${query}&page=1`);
  assert.deepEqual(empty.data, { items: [], page: 1, limit: 20, total: 0, total_pages: 0, has_next: false });

  await c('POST', '/crm/time-entries', {
    title: 'Jediný', started_at: '2025-06-03T10:00', duration_minutes: 30,
  });
  const limitOnly = await c('GET', `${query}&limit=100`);
  assert.equal(limitOnly.data.page, 1);
  assert.equal(limitOnly.data.limit, 100);
  assert.equal(limitOnly.data.items.length, 1);
  assert.equal(limitOnly.data.has_next, false);

  const beyond = await c('GET', `${query}&page=2&limit=1`);
  assert.deepEqual(beyond.data, { items: [], page: 2, limit: 1, total: 1, total_pages: 1, has_next: false });
});

test('pagination rejects invalid or duplicate parameters', async t => {
  const { client } = await fixture(t);
  const c = client(); await login(c);
  for (const query of [
    'page=0', 'page=-1', 'page=1.5', 'page=abc', 'page=', 'page=1e2', 'page=01',
    'limit=0', 'limit=-1', 'limit=1.5', 'limit=abc', 'limit=', 'limit=101',
    'page=9007199254740992', 'page=9007199254740991&limit=100',
    'page=1&page=2', 'limit=20&limit=30',
  ]) {
    const response = await c('GET', `/crm/time-entries?${query}`);
    assert.equal(response.status, 400, query);
    assert.equal(response.data.code, 'invalid_pagination', query);
  }
});

test('summary requires session, isolates users and updates after timer stop and deletion', async t => {
  const { client } = await fixture(t, { now: () => Date.parse('2027-01-03T12:00:00Z') });
  const c = client(), other = client();
  const endpoint = '/crm/time-tracking/summary';
  assert.equal((await c('GET', endpoint)).status, 401);
  await login(c, 'other@example.test'); await login(other);
  for (const [date, duration, projectId] of [
    ['2027-01-03', 60, 1], ['2027-01-01', 30, 2], ['2026-12-29', 45, null],
    ['2026-12-27', 500, 1], ['2027-01-04', 500, 1],
  ]) {
    assert.equal((await c('POST', '/crm/time-entries', {
      title: 'Souhrn', project_id: projectId, started_at: `${date}T10:00:00`, duration_minutes: duration,
    })).status, 200);
  }
  await other('POST', '/crm/time-entries', {
    title: 'Cizí práce', started_at: '2027-01-03T10:00:00', duration_minutes: 2000,
  });
  const timer = await c('POST', '/crm/time-entries/start', { title: 'Timer', started_at: '2027-01-03T12:00:00' });
  assert.equal(timer.status, 200);
  const expected = { date: '2027-01-03', timezone: 'Europe/Prague', day_minutes: 60, week_minutes: 135, month_minutes: 90 };
  assert.deepEqual((await c('GET', endpoint)).data, expected);
  assert.deepEqual((await c('GET', `${endpoint}?user_id=1&project_id=2&from=2000-01-01`)).data, expected);

  await c('POST', `/crm/time-entries/${timer.data.id}/stop`, { ended_at: '2027-01-03T12:20:00' });
  assert.deepEqual((await c('GET', endpoint)).data, { ...expected, day_minutes: 80, week_minutes: 155, month_minutes: 110 });
  await c('DELETE', `/crm/time-entries/${timer.data.id}`);
  assert.deepEqual((await c('GET', endpoint)).data, expected);
});

test('summary handles Prague midnight, month boundary and new calendar week', async t => {
  let now = Date.parse('2026-11-30T22:30:00Z');
  const { client } = await fixture(t, { now: () => now });
  const c = client(); await login(c, 'other@example.test');
  for (const [date, duration] of [['2026-11-01', 30], ['2026-11-29', 20], ['2026-11-30', 10], ['2026-12-01', 50]]) {
    await c('POST', '/crm/time-entries', { title: 'Práce', started_at: `${date}T10:00:00`, duration_minutes: duration });
  }
  const endpoint = '/crm/time-tracking/summary';
  assert.deepEqual((await c('GET', endpoint)).data, {
    date: '2026-11-30', timezone: 'Europe/Prague', day_minutes: 10, week_minutes: 10, month_minutes: 60,
  });
  now += 60 * 60_000;
  assert.deepEqual((await c('GET', endpoint)).data, {
    date: '2026-12-01', timezone: 'Europe/Prague', day_minutes: 50, week_minutes: 60, month_minutes: 50,
  });
  now = Date.parse('2026-12-07T12:00:00Z');
  assert.deepEqual((await c('GET', endpoint)).data, {
    date: '2026-12-07', timezone: 'Europe/Prague', day_minutes: 0, week_minutes: 0, month_minutes: 50,
  });
});

test('summary returns zeros for empty data and respects Prague daylight saving time', async t => {
  const { client } = await fixture(t, { now: () => Date.parse('2026-03-29T22:30:00Z') });
  const c = client(); await login(c, 'other@example.test');
  const endpoint = '/crm/time-tracking/summary';
  assert.deepEqual((await c('GET', endpoint)).data, {
    date: '2026-03-30', timezone: 'Europe/Prague', day_minutes: 0, week_minutes: 0, month_minutes: 0,
  });
  for (const [date, duration] of [['2026-03-29', 80], ['2026-03-30', 10]]) {
    await c('POST', '/crm/time-entries', { title: 'Práce', started_at: `${date}T10:00:00`, duration_minutes: duration });
  }
  assert.deepEqual((await c('GET', endpoint)).data, {
    date: '2026-03-30', timezone: 'Europe/Prague', day_minutes: 10, week_minutes: 10, month_minutes: 90,
  });
});

test('invalid input does not mutate data', async t => {
  const { client } = await fixture(t); const c = client(); await login(c);
  for (const body of [
    { title: '', started_at: '2025-01-01T10:00', duration_minutes: 1 },
    { title: 'a', started_at: '2025-02-30T10:00', duration_minutes: 1 },
    { title: 'a', started_at: '2025-01-01T10:00', duration_minutes: -1 },
    { title: 'a', started_at: '2025-01-01T10:00', duration_minutes: 1.5 },
    { title: 'a', started_at: '2025-01-01T10:00' },
    { title: 'a', started_at: '2025-01-01T10:00', duration_minutes: 1, task_id: 123 },
  ]) assert.equal((await c('POST', '/crm/time-entries', body)).status, 400);
  assert.equal((await c('GET', '/crm/time-entries?from=2025-02-30')).status, 400);
  assert.equal((await c('GET', '/crm/time-entries?from=2025-02-03&to=2025-01-01')).status, 400);
  assert.equal((await c('GET', '/crm/time-entries?project_id=bad')).status, 400);
  assert.equal((await c('GET', '/crm/time-entries?from=2025-01-01&to=2025-12-31')).data.length, 0);
});

test('SQLite persists entries, sessions and timer across a real server restart', async t => {
  const folder = mkdtempSync(join(tmpdir(), 'crm-mock-test-'));
  t.after(() => rmSync(folder, { recursive: true, force: true }));
  const databaseFile = join(folder, 'mock.sqlite');
  const first = await fixture(t, { databaseFile }); const c = first.client();
  const signedIn = await login(c);
  const item = await c('POST', '/crm/time-entries/start', { title: 'Trvalý timer', project_id: 2 });
  first.server.closeAllConnections();
  await new Promise(resolve => first.server.close(resolve));
  const second = await fixture(t, { databaseFile });
  const restored = second.client(signedIn.cookie.split(';')[0]);
  assert.equal((await restored('GET', '/session')).data.user.id, 1);
  assert.equal((await restored('GET', '/crm/time-tracking/meta')).data.active_timer.id, item.data.id);
  assert.equal((await restored('POST', '/crm/time-entries/start', { title: 'Druhý' })).data.code, 'timer_already_running');
});

test('legacy JSON is imported once without modifying the source or resetting SQLite data', async t => {
  const folder = mkdtempSync(join(tmpdir(), 'crm-mock-migration-'));
  t.after(() => rmSync(folder, { recursive: true, force: true }));
  const databaseFile = join(folder, 'mock.sqlite'), legacyDataFile = join(folder, 'state.json');
  writeFileSync(legacyDataFile, JSON.stringify({ nextId: 100, entries: [{ id: 42, user_id: 1,
    project_id: 1, title: 'Původní záznam', note: null, started_at: '2025-03-01T09:00:00',
    ended_at: '2025-03-01T10:00:00', duration_minutes: 60, is_running: false, is_billable: true }] }));
  const first = await fixture(t, { databaseFile, legacyDataFile }); const c = first.client(); await login(c);
  const query = '/crm/time-entries?from=2025-03-01&to=2025-03-01';
  assert.equal((await c('GET', query)).data[0].id, 42);
  const added = await c('POST', '/crm/time-entries', { title: 'Nový', started_at: '2025-03-01T11:00', duration_minutes: 30 });
  assert.equal(added.data.id, 100);
  first.server.closeAllConnections(); await new Promise(resolve => first.server.close(resolve));
  writeFileSync(legacyDataFile, 'invalid JSON ignored after migration');
  const second = await fixture(t, { databaseFile, legacyDataFile }); const restored = second.client(); await login(restored);
  assert.deepEqual((await restored('GET', query)).data.map(e => e.id), [100, 42]);
});

test('concurrent writes keep distinct IDs and allow only one running timer', async t => {
  const { client } = await fixture(t); const c = client(); await login(c);
  const results = await Promise.all([1, 2].map(i => c('POST', '/crm/time-entries', {
    title: `Souběžný ${i}`, started_at: '2025-04-01T10:00', duration_minutes: 30,
  })));
  assert.ok(results.every(r => r.status === 200));
  assert.notEqual(results[0].data.id, results[1].data.id);
  const timers = await Promise.all([1, 2].map(i => c('POST', '/crm/time-entries/start', { title: `Timer ${i}` })));
  assert.deepEqual(timers.map(r => r.status).sort(), [200, 400]);
  assert.equal((await c('GET', '/crm/time-entries?from=2025-04-01&to=2025-04-01')).data.length, 2);
});
