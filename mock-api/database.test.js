import { test } from 'node:test';
import assert from 'node:assert/strict';
import { DatabaseSync } from 'node:sqlite';
import { mkdtempSync, rmSync, writeFileSync, readFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { openDatabase } from './database.js';

const users = [{ id: 1, email: 'demo@example.test', name: 'Demo', surname: 'Test',
  role: 'USER', active: true, created_at: '2026-01-01T00:00:00Z' }];
const projects = [{ id: 1, name: 'Test', is_active: true, is_billable_default: true }];
const entry = { id: 1, user_id: 1, project_id: 1, title: 'Timer', note: null,
  started_at: '2026-10-31T10:00', ended_at: null, duration_minutes: 0, is_running: true, is_billable: true };

test('SQLite enforces project references and a single running timer per user', t => {
  const folder = mkdtempSync(join(tmpdir(), 'crm-db-'));
  t.after(() => rmSync(folder, { recursive: true, force: true }));
  const databaseFile = join(folder, 'mock.sqlite');
  const store = openDatabase({ databaseFile, users, projects, seedEntries: () => [] });
  try {
    store.saveEntry(entry);
    assert.throws(() => store.saveEntry({ ...entry, id: 2 }), /UNIQUE constraint/);
    assert.throws(() => store.saveEntry({ ...entry, id: 3, is_running: false, project_id: 999 }), /FOREIGN KEY/);
    assert.equal(store.entries().length, 1);
    assert.equal(readFileSync(databaseFile).subarray(0, 16).toString(), 'SQLite format 3\0');
  } finally { store.close(); }
});

test('failed legacy import rolls back schema and can be retried without losing IDs', t => {
  const folder = mkdtempSync(join(tmpdir(), 'crm-db-import-'));
  t.after(() => rmSync(folder, { recursive: true, force: true }));
  const databaseFile = join(folder, 'mock.sqlite'), legacyDataFile = join(folder, 'state.json');
  const invalid = JSON.stringify({ nextId: 250, entries: [{ ...entry, project_id: 999 }] });
  writeFileSync(legacyDataFile, invalid);
  const options = { databaseFile, legacyDataFile, users, projects, seedEntries: () => [] };
  assert.throws(() => openDatabase(options), /FOREIGN KEY/);
  assert.equal(readFileSync(legacyDataFile, 'utf8'), invalid);
  const check = new DatabaseSync(databaseFile);
  try { assert.equal(check.prepare('PRAGMA user_version').get().user_version, 0); }
  finally { check.close(); }
  writeFileSync(legacyDataFile, JSON.stringify({ nextId: 250, entries: [] }));
  const store = openDatabase(options);
  try { assert.equal(store.nextId(), 250); assert.equal(store.entries().length, 0); }
  finally { store.close(); }
});
