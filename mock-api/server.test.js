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
