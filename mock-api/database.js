// Kompletně vygenerováno s pomocí AI. Viz README.md.
import { DatabaseSync } from 'node:sqlite';
import { existsSync, mkdirSync, readFileSync } from 'node:fs';
import { dirname } from 'node:path';

const entryColumns = ['id', 'user_id', 'project_id', 'title', 'note', 'started_at', 'ended_at',
  'duration_minutes', 'is_billable', 'is_running'];
const entryRow = row => ({ ...row, is_billable: Boolean(row.is_billable), is_running: Boolean(row.is_running) });

export function openDatabase({ databaseFile = ':memory:', legacyDataFile = null, users, projects, seedEntries }) {
  if (databaseFile !== ':memory:') mkdirSync(dirname(databaseFile), { recursive: true });
  const db = new DatabaseSync(databaseFile);
  db.exec('PRAGMA foreign_keys = ON; PRAGMA busy_timeout = 5000;');
  try {
    const version = db.prepare('PRAGMA user_version').get().user_version;
    if (version > 1) throw new Error(`Nepodporovaná verze databáze: ${version}`);
    if (version === 0) {
      const legacy = legacyDataFile && existsSync(legacyDataFile)
        ? JSON.parse(readFileSync(legacyDataFile, 'utf8')) : null;
      if (legacy && (!Array.isArray(legacy.entries) || !Number.isInteger(legacy.nextId))) {
        throw new Error('Neplatný původní JSON soubor; data nebyla importována.');
      }
      db.exec(`BEGIN IMMEDIATE;
        CREATE TABLE users (
          id INTEGER PRIMARY KEY, email TEXT NOT NULL UNIQUE, name TEXT, surname TEXT,
          role TEXT NOT NULL, active INTEGER NOT NULL CHECK(active IN (0,1)), created_at TEXT NOT NULL
        );
        CREATE TABLE projects (
          id INTEGER PRIMARY KEY, name TEXT NOT NULL,
          is_active INTEGER NOT NULL CHECK(is_active IN (0,1)),
          is_billable_default INTEGER NOT NULL CHECK(is_billable_default IN (0,1))
        );
        CREATE TABLE time_entries (
          id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER NOT NULL REFERENCES users(id),
          project_id INTEGER REFERENCES projects(id), title TEXT NOT NULL, note TEXT,
          started_at TEXT NOT NULL, ended_at TEXT,
          duration_minutes INTEGER NOT NULL CHECK(duration_minutes >= 0),
          is_billable INTEGER NOT NULL CHECK(is_billable IN (0,1)),
          is_running INTEGER NOT NULL CHECK(is_running IN (0,1))
        );
        CREATE UNIQUE INDEX one_running_timer_per_user ON time_entries(user_id) WHERE is_running = 1;
        CREATE INDEX entries_by_user_date ON time_entries(user_id, started_at);
        CREATE TABLE sessions (
          sid TEXT PRIMARY KEY, user_id INTEGER NOT NULL REFERENCES users(id), accessed INTEGER NOT NULL
        );`);
      const addUser = db.prepare('INSERT INTO users VALUES (?, ?, ?, ?, ?, ?, ?)');
      for (const u of users) addUser.run(u.id, u.email, u.name, u.surname, u.role, Number(u.active), u.created_at);
      const addProject = db.prepare('INSERT INTO projects VALUES (?, ?, ?, ?)');
      for (const p of projects) addProject.run(p.id, p.name, Number(p.is_active), Number(p.is_billable_default));
      const addEntry = db.prepare(`INSERT INTO time_entries (${entryColumns}) VALUES (${entryColumns.map(() => '?')})`);
      for (const e of legacy?.entries ?? seedEntries()) addEntry.run(...entryColumns.map(k => {
        return k === 'is_billable' || k === 'is_running' ? Number(e[k]) : e[k] ?? null;
      }));
      if (legacy) {
        db.prepare("INSERT INTO sqlite_sequence(name, seq) SELECT 'time_entries', 0 WHERE NOT EXISTS (SELECT 1 FROM sqlite_sequence WHERE name = 'time_entries')").run();
        db.prepare("UPDATE sqlite_sequence SET seq = MAX(seq, ?) WHERE name = 'time_entries'").run(legacy.nextId - 1);
      }
      db.exec('PRAGMA user_version = 1; COMMIT;');
    }
  } catch (error) {
    try { db.exec('ROLLBACK'); } catch { /* Inicializace ještě nezačala transakci. */ }
    db.close();
    throw error;
  }
  return {
    users: () => db.prepare('SELECT * FROM users').all().map(u => ({ ...u, active: Boolean(u.active) })),
    projects: () => db.prepare('SELECT * FROM projects').all().map(p => ({ ...p,
      is_active: Boolean(p.is_active), is_billable_default: Boolean(p.is_billable_default), members: [], tasks: [], activities: [] })),
    entries: () => db.prepare('SELECT * FROM time_entries').all().map(entryRow),
    summary(userId, today, weekFrom, monthFrom, toExclusive) {
      return db.prepare(`
        SELECT COALESCE(SUM(CASE WHEN started_at >= ? THEN duration_minutes ELSE 0 END), 0) AS day_minutes,
               COALESCE(SUM(CASE WHEN started_at >= ? THEN duration_minutes ELSE 0 END), 0) AS week_minutes,
               COALESCE(SUM(CASE WHEN started_at >= ? THEN duration_minutes ELSE 0 END), 0) AS month_minutes
        FROM time_entries
        WHERE user_id = ? AND is_running = 0 AND started_at >= ? AND started_at < ?
      `).get(today, weekFrom, monthFrom, userId, weekFrom < monthFrom ? weekFrom : monthFrom, toExclusive);
    },
    nextId: () => Number(db.prepare("SELECT seq FROM sqlite_sequence WHERE name = 'time_entries'").get()?.seq ?? 0) + 1,
    saveEntry(e) {
      db.prepare(`INSERT INTO time_entries (${entryColumns}) VALUES (${entryColumns.map(() => '?')})
        ON CONFLICT(id) DO UPDATE SET ${entryColumns.slice(1).map(k => `${k}=excluded.${k}`)}`)
        .run(...entryColumns.map(k => k === 'is_billable' || k === 'is_running' ? Number(e[k]) : e[k] ?? null));
    },
    deleteEntry: id => db.prepare('DELETE FROM time_entries WHERE id = ?').run(id),
    getSession(sid) {
      const row = db.prepare('SELECT * FROM sessions WHERE sid = ?').get(sid ?? '');
      if (!row) return null;
      const user = db.prepare('SELECT * FROM users WHERE id = ? AND active = 1').get(row.user_id);
      return user ? { user: { ...user, active: Boolean(user.active) }, accessed: row.accessed } : null;
    },
    saveSession: (sid, userId, accessed) => db.prepare('INSERT INTO sessions VALUES (?, ?, ?)').run(sid, userId, accessed),
    touchSession: (sid, accessed) => db.prepare('UPDATE sessions SET accessed = ? WHERE sid = ?').run(accessed, sid),
    deleteSession: sid => db.prepare('DELETE FROM sessions WHERE sid = ?').run(sid ?? ''),
    close: () => db.close(),
  };
}
