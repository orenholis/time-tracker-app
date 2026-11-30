// Kompletně vygenerováno s pomocí AI podle rozhraní původního CRM. Viz README.md.
import http from 'node:http';
import { openDatabase } from './database.js';
import { randomBytes } from 'node:crypto';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

process.env.TZ ||= 'Europe/Prague';
const DAY = 86_400_000;
const users = [1, 2].map(id => ({ id, email: id === 1 ? 'demo@example.test' : 'other@example.test',
  name: id === 1 ? 'Demo' : 'Druhý', surname: 'Uživatel', role: 'USER', active: true,
  created_at: '2026-01-01T00:00:00.000Z' }));
const projects = [
  { id: 1, name: 'Ukázkový web', is_active: true, is_billable_default: true },
  { id: 2, name: 'Mobilní aplikace', is_active: true, is_billable_default: false },
].map(p => ({ ...p, members: [], tasks: [], activities: [] }));
const fail = (status, error, code) => { throw Object.assign(new Error(error), { status, code }); };
const localTime = date => {
  const d = new Date(date);
  return new Date(d.getTime() - d.getTimezoneOffset() * 60_000).toISOString().slice(0, 19);
};
const dateOnly = date => localTime(date).slice(0, 10);
function datetime(value) {
  if (typeof value !== 'string' || !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(:\d{2})?$/.test(value)
    || !Number.isFinite(Date.parse(value)) || localTime(value).slice(0, value.length) !== value) {
    fail(400, 'Neplatný místní čas', 'invalid_datetime');
  }
  return value;
}
function isoDate(value) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value) || !Number.isFinite(Date.parse(value))
    || new Date(value).toISOString().slice(0, 10) !== value) fail(400, 'Neplatné datum', 'invalid_date');
  return value;
}
const summaryDateFormat = new Intl.DateTimeFormat('en', {
  timeZone: 'Europe/Prague', year: 'numeric', month: '2-digit', day: '2-digit',
});
function summaryPeriod(now) {
  const parts = Object.fromEntries(summaryDateFormat.formatToParts(now).map(p => [p.type, p.value]));
  const today = `${parts.year}-${parts.month}-${parts.day}`;
  const date = new Date(`${today}T00:00:00Z`);
  date.setUTCDate(date.getUTCDate() - ((date.getUTCDay() + 6) % 7));
  const weekFrom = date.toISOString().slice(0, 10);
  const nextDay = new Date(`${today}T00:00:00Z`);
  nextDay.setUTCDate(nextDay.getUTCDate() + 1);
  return { today, weekFrom, monthFrom: `${today.slice(0, 7)}-01`, toExclusive: nextDay.toISOString().slice(0, 10) };
}
function seed() {
  const entries = [];
  for (let i = 0; i < 12; i++) {
    const d = new Date(); d.setDate(d.getDate() - i); d.setHours(9, 0, 0, 0);
    const minutes = 45 + (i % 4) * 15;
    entries.push({ id: i + 1, user_id: 1, project_id: i % 2 + 1, title: 'Ukázková práce',
      note: 'Smyšlená demonstrační data', started_at: localTime(d),
      ended_at: localTime(d.getTime() + minutes * 60_000), duration_minutes: minutes,
      is_running: false, is_billable: i % 2 === 0 });
  }
  return { nextId: 13, entries };
}

export function createMockServer({ databaseFile = ':memory:', legacyDataFile = null, now = () => Date.now() } = {}) {
  const store = openDatabase({ databaseFile, legacyDataFile, users, projects, seedEntries: () => seed().entries });
  const storedProjects = store.projects(), storedUsers = store.users();
  const decorate = e => ({ ...e, project_name: storedProjects.find(p => p.id === e.project_id)?.name ?? null,
    user_name: storedUsers.find(u => u.id === e.user_id)?.name, started_at_input: e.started_at,
    ended_at_input: e.ended_at ?? null });
  const server = http.createServer(async (req, res) => {
    res.setHeader('Content-Type', 'application/json; charset=utf-8');
    res.setHeader('Cache-Control', 'no-store');
    const send = value => res.end(JSON.stringify(value ?? null));
    try {
      const users = store.users(), projects = store.projects();
      const url = new URL(req.url, 'http://localhost');
      const path = url.pathname, method = req.method;
      if (method === 'GET' && path === '/health') return send({ ok: true, mock: true });
      let body = {};
      if (method === 'POST') {
        let raw = '';
        for await (const chunk of req) {
          raw += chunk;
          if (Buffer.byteLength(raw) > 16_384) fail(413, 'Příliš velký požadavek', 'body_too_large');
        }
        try { body = raw ? JSON.parse(raw) : {}; } catch { fail(400, 'Neplatný JSON', 'invalid_json'); }
        if (!body || Array.isArray(body) || typeof body !== 'object') fail(400, 'Očekáván JSON objekt', 'invalid_body');
      }
      const sid = /(?:^|;\s*)sid=([^;]+)/.exec(req.headers.cookie || '')?.[1];
      let session = store.getSession(sid);
      if (session && now() - session.accessed >= 30 * DAY) { store.deleteSession(sid); session = null; }
      if (method === 'POST' && path === '/api/session') {
        const user = users.find(u => u.email === String(body.email || '').trim().toLowerCase());
        if (!user || body.password !== 'demo1234') fail(401, 'Wrong credentials', 'wrong_password');
        const token = randomBytes(24).toString('hex');
        store.saveSession(token, user.id, now());
        res.setHeader('Set-Cookie', `sid=${token}; Path=/api; HttpOnly; SameSite=Strict`);
        return send({ user });
      }
      if (method === 'DELETE' && path === '/api/session') {
        store.deleteSession(sid);
        res.setHeader('Set-Cookie', 'sid=; Path=/api; HttpOnly; SameSite=Strict; Max-Age=0');
        return send(null);
      }
      if (!session) fail(path === '/api/session' && method === 'GET' ? 404 : 401,
        'Pro provedení této operace musíte být přihlášeni', 'unauthorized');
      store.touchSession(sid, now());
      const userId = session.user.id;
      if (method === 'GET' && path === '/api/session') return send({ user: session.user });
      if (method === 'GET' && path === '/api/crm/time-tracking/summary') {
        const period = summaryPeriod(now());
        return send({ date: period.today, timezone: 'Europe/Prague',
          ...store.summary(userId, period.today, period.weekFrom, period.monthFrom, period.toExclusive) });
      }
      const state = { entries: store.entries(), nextId: store.nextId() };
      if (method === 'GET' && path === '/api/crm/time-tracking/meta') return send({
        projects, team: users.map(u => ({ id: u.id, full_name: `${u.name} ${u.surname}`, email: u.email })),
        active_timer: decorateOrNull(state.entries.find(e => e.user_id === userId && e.is_running)),
        leads: [], user_rates: [], project_rates: [], settings: { default_hourly_rate: 0 },
        active_timers: [], calendar_events: [], gitlab_connections: [],
      });
      function decorateOrNull(e) { return e ? decorate(e) : null; }
      if (method === 'GET' && path === '/api/crm/time-entries') {
        const q = url.searchParams;
        const from = isoDate(q.get('from') || `${dateOnly(now()).slice(0, 7)}-01`);
        const end = new Date(`${from}T12:00:00`); end.setMonth(end.getMonth() + 1, 0);
        const to = isoDate(q.get('to') || dateOnly(end));
        if (to < from) fail(400, 'Neplatné období', 'invalid_period');
        const project = q.get('project_id');
        if (project && project !== 'without-project' && !/^[1-9]\d*$/.test(project)) fail(400, 'Neplatné ID', 'invalid_id');
        const paginated = q.has('page') || q.has('limit');
        let page = 1, limit = 20, offset = 0;
        if (paginated) {
          for (const key of ['page', 'limit']) {
            if (q.has(key) && (q.getAll(key).length !== 1 || !/^[1-9]\d*$/.test(q.get(key)))) {
              fail(400, 'Stránka a limit musí být kladná celá čísla', 'invalid_pagination');
            }
          }
          page = Number(q.get('page') ?? 1);
          limit = Number(q.get('limit') ?? 20);
          offset = (page - 1) * limit;
          if (!Number.isSafeInteger(page) || !Number.isSafeInteger(limit) || limit > 100 || !Number.isSafeInteger(offset)) {
            fail(400, 'Neplatné stránkování; nejvyšší limit je 100', 'invalid_pagination');
          }
        }
        const entries = state.entries.filter(e => e.user_id === userId && e.started_at.slice(0, 10) >= from
          && e.started_at.slice(0, 10) <= to && (!project || (project === 'without-project' ? e.project_id === null : e.project_id === Number(project)))
          && (!q.has('is_billable') || q.get('is_billable') === '' || e.is_billable === (q.get('is_billable') === 'true')))
          .sort((a, b) => b.started_at.localeCompare(a.started_at) || b.id - a.id);
        if (!paginated) return send(entries.map(decorate));
        return send({
          items: entries.slice(offset, offset + limit).map(decorate),
          page, limit, total: entries.length,
          total_pages: Math.ceil(entries.length / limit),
          has_next: offset + limit < entries.length,
        });
      }
      const match = /^\/api\/crm\/time-entries\/(\d+)(\/stop)?$/.exec(path);
      const existing = match ? state.entries.find(e => e.id === Number(match[1])) : null;
      if (match) {
        if (!existing) fail(404, 'Záznam nebyl nalezen', 'not_found');
        if (existing.user_id !== userId) fail(403, 'Nemáte oprávnění k tomuto záznamu', 'forbidden');
      }
      if (match && !match[2] && method === 'DELETE') {
        store.deleteEntry(existing.id);
        return send({ ok: true });
      }
      if (match?.[2] && method === 'POST') {
        if (!existing.is_running) fail(400, 'Timer už je zastavený', 'timer_not_running');
        if (Object.keys(body).some(k => k !== 'ended_at')) fail(400, 'Neznámá položka', 'invalid_body');
        const ended_at = datetime(body.ended_at || localTime(now()));
        const duration_minutes = Math.round((Date.parse(ended_at) - Date.parse(existing.started_at)) / 60_000);
        if (duration_minutes < 0) fail(400, 'Konec musí být po začátku', 'invalid_time_range');
        const updated = { ...existing, ended_at, duration_minutes, is_running: false };
        store.saveEntry(updated);
        return send(decorate(updated));
      }
      const start = path === '/api/crm/time-entries/start';
      if (method === 'POST' && (start || path === '/api/crm/time-entries' || (match && !match[2]))) {
        if (existing?.is_running) fail(400, 'Běžící timer nejdřív zastavte', 'running_timer_update_forbidden');
        const allowed = ['project_id', 'title', 'note', 'started_at', 'is_billable', ...(!start ? ['ended_at', 'duration_minutes'] : [])];
        if (Object.keys(body).some(k => !allowed.includes(k))) fail(400, 'Nepodporovaná položka', 'invalid_body');
        if (typeof body.title !== 'string' || !body.title.trim() || body.title.length > 255
          || (body.note != null && typeof body.note !== 'string')
          || (body.is_billable !== undefined && typeof body.is_billable !== 'boolean')) fail(400, 'Neplatný záznam', 'invalid_body');
        const project = body.project_id == null ? null : projects.find(p => p.id === body.project_id);
        if (body.project_id != null && !project) fail(404, 'Projekt nebyl nalezen', 'not_found');
        if (start && state.entries.some(e => e.user_id === userId && e.is_running)) fail(400, 'Uživatel už má spuštěný jiný timer', 'timer_already_running');
        const started_at = datetime(start ? body.started_at || localTime(now()) : body.started_at);
        let ended_at = null, duration_minutes = 0;
        if (!start) {
          const duration = body.duration_minutes;
          if (duration != null && (!Number.isInteger(duration) || duration < 0 || duration > 5256000)) fail(400, 'Neplatná délka', 'invalid_body');
          ended_at = body.ended_at ? datetime(body.ended_at) : duration != null ? localTime(Date.parse(started_at) + duration * 60_000) : null;
          if (!ended_at) fail(400, 'Ruční záznam musí mít konec nebo délku', 'time_entry_end_required');
          if (Date.parse(ended_at) < Date.parse(started_at)) fail(400, 'Konec musí být po začátku', 'invalid_time_range');
          duration_minutes = duration ?? Math.round((Date.parse(ended_at) - Date.parse(started_at)) / 60_000);
        }
        const item = { id: existing?.id ?? state.nextId, user_id: userId, project_id: project?.id ?? null,
          title: body.title.trim(), note: body.note ?? null, started_at, ended_at, duration_minutes,
          is_billable: body.is_billable ?? project?.is_billable_default ?? false, is_running: start };
        store.saveEntry(item);
        return send(decorate(item));
      }
      fail(404, 'Endpoint není součástí mock API', 'not_found');
    } catch (err) {
      if (!err.status) console.error(err);
      res.statusCode = err.status || 500;
      send({ error: err.status ? err.message : 'Interní chyba serveru', code: err.code || 'internal_error' });
    }
  });
  server.once('close', () => store.close());
  return server;
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const databaseFile = process.env.DATABASE_FILE || fileURLToPath(new URL('./data/mock.sqlite', import.meta.url));
  const legacyDataFile = process.env.LEGACY_DATA_FILE || fileURLToPath(new URL('./data/state.json', import.meta.url));
  const host = process.env.HOST || '127.0.0.1', port = Number(process.env.PORT || 8080);
  createMockServer({ databaseFile, legacyDataFile }).listen(port, host, () => console.log(`Mock API: http://${host}:${port}/api/`));
}
