/* ====== Қонақүй: ортақ дерекқор қабаты (SQLite, sql.js) ======
   index.html (қызметкерлер) мен site.html (қонақтарға арналған сайт) бір базаны пайдаланады:
   екеуі де localStorage-тағы бір кілтті оқиды және жазады. Бір беттегі өзгеріс
   екінші ашық бетке 'storage' оқиғасы арқылы бірден жетеді.
   CLOUD бапталса, база бұлтта да сақталады (Supabase): GitHub Pages-тегі сайт, әкімші беті және
   Android қосымшасы бір ортақ базамен жұмыс істейді. */
'use strict';
const KEY = 'hotel.db.v3';
const CATEGORIES = ['Стандарт', 'Жартылай люкс', 'Люкс', 'Отбасылық', 'Бизнес'];
const STATUS_NAME = { booked: 'брондалған', in: 'орналасқан', out: 'шыққан', cancelled: 'бас тартылған' };
const METHODS = { cash: 'қолма-қол', card: 'карта', kaspi: 'Kaspi' };
const HOLDS = "status IN ('booked','in')";
let db = null, SQL = null;
const ROOMS = [
  ['101','Стандарт',1,1,18000,18,2021],['102','Стандарт',1,2,24000,22,2021],['103','Стандарт',1,2,24000,22,2018],
  ['104','Бизнес',1,1,32000,26,2023],['201','Стандарт',2,2,25000,23,2022],['202','Жартылай люкс',2,2,38000,32,2023],
  ['203','Жартылай люкс',2,2,38000,30,2019],['204','Отбасылық',2,4,52000,44,2024],['301','Бизнес',3,2,41000,34,2024],
  ['302','Люкс',3,2,65000,48,2025],['303','Люкс',3,3,78000,56,2025],['304','Отбасылық',3,4,56000,46,2020],
  ['401','Люкс',4,2,72000,52,2024],['402','Бизнес',4,1,35000,28,2017],['403','Стандарт',4,2,23000,21,2016],['404','Отбасылық',4,5,64000,58,2022]];
const NAMES = ['Ахметов Д.','Сәрсенова А.','Жұмабек Н.','Кім С.','Оспанов Е.','Нұрлан Б.','Иванов П.','Сәкен Ж.','Әлиев Р.','Тоқтар М.','Бейсенова Г.','Serikov A.','Мұратова Л.','Қасым Т.'];

/* ====== Күндер (Dates.java баламасы): ISO жолдары ====== */
const iso = d => d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');
const today = () => iso(new Date());
const addDays = (s, n) => { const [y, m, d] = s.split('-').map(Number); return iso(new Date(y, m - 1, d + n)); };
const daysBetween = (a, b) => { const p = s => { const [y, m, d] = s.split('-').map(Number); return Date.UTC(y, m - 1, d); }; return Math.round((p(b) - p(a)) / 86400000); };
const pretty = s => { const [, m, d] = s.split('-'); return d + '.' + m; };
const WD = ['жс', 'дс', 'сс', 'ср', 'бс', 'жм', 'сн'];
const wday = s => WD[new Date(s + 'T12:00:00').getDay()];
const weekend = s => [0, 6].includes(new Date(s + 'T12:00:00').getDay());

/* Құпиясөз: SHA-256, Android-тағыдай хэш(логин:құпиясөз) */
async function sha(user, pass) {
  const d = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(user + ':' + pass));
  return [...new Uint8Array(d)].map(b => b.toString(16).padStart(2, '0')).join('');
}

function createSchema() {
  db.run(`CREATE TABLE rooms (_id INTEGER PRIMARY KEY AUTOINCREMENT, number TEXT NOT NULL UNIQUE, category TEXT NOT NULL,
    floor INTEGER NOT NULL, beds INTEGER NOT NULL, price INTEGER NOT NULL, area INTEGER NOT NULL, year_repair INTEGER NOT NULL,
    hk TEXT NOT NULL DEFAULT 'clean')`);
  db.run(`CREATE TABLE bookings (_id INTEGER PRIMARY KEY AUTOINCREMENT, room_id INTEGER NOT NULL, guest TEXT NOT NULL,
    phone TEXT NOT NULL DEFAULT '', nights INTEGER NOT NULL, persons INTEGER NOT NULL, cost INTEGER NOT NULL, date TEXT NOT NULL,
    user_id INTEGER NOT NULL DEFAULT 0, checkin TEXT NOT NULL, checkout TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'booked',
    paid INTEGER NOT NULL DEFAULT 0, pay TEXT NOT NULL DEFAULT '', breakfast INTEGER NOT NULL DEFAULT 0, transfer INTEGER NOT NULL DEFAULT 0,
    note TEXT NOT NULL DEFAULT '', FOREIGN KEY(room_id) REFERENCES rooms(_id))`);
  db.run(`CREATE TABLE users (_id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT NOT NULL UNIQUE, pass TEXT NOT NULL,
    role TEXT NOT NULL, full_name TEXT NOT NULL)`);
  db.run(`CREATE TABLE payments (_id INTEGER PRIMARY KEY AUTOINCREMENT, booking_id INTEGER NOT NULL, amount INTEGER NOT NULL,
    method TEXT NOT NULL, date TEXT NOT NULL)`);
  db.run(`CREATE TABLE expenses (_id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, category TEXT NOT NULL,
    amount INTEGER NOT NULL, date TEXT NOT NULL)`);
  db.run('CREATE INDEX idx_b_room ON bookings(room_id, checkin, checkout)');
}
/* Демо-мәлімет бүгінгі күнге қатысты құрылады: кез келген күні қонақтар, келу және шығу бар */
async function seed() {
  ROOMS.forEach(r => db.run('INSERT INTO rooms (number,category,floor,beds,price,area,year_repair) VALUES (?,?,?,?,?,?,?)', r));
  let seedN = 7; const rnd = () => (seedN = (seedN * 16807) % 2147483647) / 2147483647;
  const t = today(), methods = Object.keys(METHODS);
  const addStay = (i, r, ci, nights) => {
    const co = addDays(ci, nights), status = co < t ? 'out' : co === t ? 'in' : ci < t ? 'in' : 'booked', cost = nights * r[4];
    const paid = status === 'out' ? cost : status === 'in' ? (rnd() < 0.5 ? cost : Math.round(cost * 0.5)) : (rnd() < 0.4 ? Math.round(cost * 0.3) : 0);
    const g = NAMES[Math.floor(rnd() * NAMES.length)], m = methods[Math.floor(rnd() * 3)];
    db.run('INSERT INTO bookings (room_id,guest,phone,nights,persons,cost,date,checkin,checkout,status,paid,pay,breakfast,transfer) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)',
      [i + 1, g, '+7 700 ' + String(100 + Math.floor(rnd() * 899)) + ' ' + String(10 + Math.floor(rnd() * 89)) + ' ' + String(10 + Math.floor(rnd() * 89)), nights, 1 + Math.floor(rnd() * r[3]), cost, addDays(ci, -3), ci, co, status, paid, m, rnd() < 0.5 ? 1 : 0, rnd() < 0.25 ? 1 : 0]);
    if (paid > 0) db.run('INSERT INTO payments (booking_id,amount,method,date) VALUES (last_insert_rowid(),?,?,?)', [paid, m, ci < t ? ci : t]);
  };
  ROOMS.forEach((r, i) => {
    /* әр төртінші нөмірге бүгін келу, келесісіне бүгін шығу беріледі: «Бүгін» экраны бос қалмайды */
    const special = i % 4 === 0 ? 0 : i % 4 === 1 ? -2 : null;
    let day = -40 + (i % 5), done = special === null;
    while (day < 26) {
      if (!done && day >= special - 1) { addStay(i, r, addDays(t, special), 2); day = special + 2 + Math.floor(rnd() * 3); done = true; continue; }
      let nights = 1 + Math.floor(rnd() * 4);
      if (!done) nights = Math.min(nights, special - day);
      if (nights < 1) { day++; continue; }
      if (rnd() < 0.72) addStay(i, r, addDays(t, day), nights);
      day += nights + Math.floor(rnd() * 3);
    }
  });
  db.run("UPDATE rooms SET hk = 'dirty' WHERE _id IN (SELECT room_id FROM bookings WHERE status = 'out' AND checkout >= ?)", [addDays(t, -1)]);
  db.run("UPDATE rooms SET hk = 'repair' WHERE number = '402'");
  const cats = ['Электр және су', 'Жалақы', 'Жинау құралдары', 'Жөндеу', 'Маркетинг'];
  for (let d = -40, k = 0; d <= 0; d += 3, k++) db.run('INSERT INTO expenses (title,category,amount,date) VALUES (?,?,?,?)', [cats[k % 5] + ' төлемі', cats[k % 5], 12000 + Math.floor(rnd() * 90000), addDays(t, d)]);
  for (const [u, p, role, name] of [['admin', 'admin123', 'admin', 'Әкімші'], ['reception', 'reception123', 'reception', 'Ресепшн Айгүл'], ['maid', 'maid123', 'maid', 'Жинаушы Гүлнар'], ['client', 'client123', 'client', 'Қонақ Клиентов']])
    db.run('INSERT INTO users (username,pass,role,full_name) VALUES (?,?,?,?)', [u, await sha(u, p), role, name]);
}
/* Сәтті кірген соң: соңғы кіру уақытын жазу */
const nowStamp = () => today() + ' ' + new Date().toTimeString().slice(0, 5);
function addEvent(kind, bookingId, text, amount = 0) { run('INSERT INTO events (kind,booking_id,text,amount,at) VALUES (?,?,?,?,?)', [kind, bookingId || 0, text, amount || 0, nowStamp()]); }
function touchLogin(id) { run('UPDATE users SET last_login = ? WHERE _id = ?', [nowStamp(), id]); }
const toB64 = u8 => { let s = ''; for (let i = 0; i < u8.length; i += 0x8000) s += String.fromCharCode.apply(null, u8.subarray(i, i + 0x8000)); return btoa(s); };
const fromB64 = b => Uint8Array.from(atob(b), c => c.charCodeAt(0));
function saveLocal() {
  const b64 = toB64(db.export());
  try { localStorage.setItem(KEY, b64); localStorage.setItem(SYNC_KEY, JSON.stringify({ ver: SYNC.ver, pending: SYNC.pending, dirty: SYNC.dirty })); }
  catch (e) { /* жад толса, сессия ішінде жұмыс істей береді */ }
  /* Android қосымшасында: база databases/site.db файлына да жазылады (Database Inspector көреді) */
  if (window.AndroidApp && AndroidApp.saveDb) { try { AndroidApp.saveDb(b64); } catch (e) { console.warn('site.db жазылмады', e); } }
}
function save() { saveLocal(); if (CLOUD && (SYNC.pending.length || SYNC.dirty)) schedulePush(); }

/* ====== Бұлттағы ортақ база (Supabase, PostgREST) ======
   Кесте hotel_db: бір жол (id = 1), онда бүкіл SQLite базасы (base64) және нұсқа нөмірі.
   Әр жазу (INSERT, UPDATE, DELETE...) SYNC.pending тізіміне түседі. Жіберу «нұсқа өзгермесе ғана жаз»
   шартымен жасалады. Басқа біреу ертерек жазса, жаңа нұсқа жүктеліп, өз әрекеттеріміз үстінен
   қайта орындалады: ешкімнің брондауы жоғалмайды. */
const SYNC_KEY = KEY + '.sync';
/* Supabase: Project URL және publishable кілті. Кілт ашық (сайтқа арналған): ол тек hotel_db кестесін оқып,
   жаңарта алады; өшіру мен нұсқалар тарихы жабық (web/supabase.sql). */
const CLOUD_CFG = { url: 'https://ddlyaqdcmvblwiawmrtn.supabase.co', key: 'sb_publishable_EX6YWXItSLB21mnFqhuspw_ZGxCDF84' };
const CLOUD = (() => {
  let c = CLOUD_CFG;
  try { const o = JSON.parse(localStorage.getItem('hotel.cloud') || 'null'); if (o && o.url) c = o; } catch (e) { /* баптау жоқ */ }
  return c.url && c.key ? { url: c.url.replace(/\/+$/, ''), key: c.key } : null;
})();
const SYNC = { ver: 0, pending: [], dirty: false, rec: false, chain: Promise.resolve(), timer: 0, state: CLOUD ? 'wait' : 'off', at: '' };
const WRITE_SQL = /^\s*(INSERT|UPDATE|DELETE|REPLACE|CREATE|ALTER|DROP)\b/i;
const WHO = (window.AndroidApp ? 'android:' : 'web:') + (location.pathname.split('/').pop() || 'index.html');
/* Базадағы әр жазу әрекетін есте сақтау (тек пайдаланушы әрекеттері: ашу мен көшіру кезінде өшірулі) */
function track(d) {
  const orig = d.run.bind(d);
  d.run = (sql, p) => { const r = orig(sql, p); if (SYNC.rec && WRITE_SQL.test(sql)) SYNC.pending.push([sql, p === undefined ? [] : p]); return r; };
  return d;
}
function api(path, opt = {}) {
  const h = { apikey: CLOUD.key, 'Content-Type': 'application/json', ...(opt.headers || {}) };
  if (CLOUD.key.startsWith('eyJ')) h.Authorization = 'Bearer ' + CLOUD.key;   /* ескі anon JWT кілті */
  return fetch(CLOUD.url + '/rest/v1/' + path, { ...opt, headers: h, cache: 'no-store' }).then(async r => {
    if (!r.ok && r.status !== 409) throw new Error('Бұлт: ' + r.status + ' ' + (await r.text()).slice(0, 200));
    return r;
  });
}
const remoteVer = () => api('hotel_db?id=eq.1&select=version').then(r => r.json()).then(a => a.length ? +a[0].version : 0);
const remoteRow = () => api('hotel_db?id=eq.1&select=version,data').then(r => r.json()).then(a => a[0] || null);
/* Бұлттағы нұсқаны алу: өз әлі жіберілмеген әрекеттеріміз үстінен қайта орындалады */
function adopt(row) {
  const next = track(new SQL.Database(fromB64(row.data)));
  const old = db; db = next; if (old) old.close();
  SYNC.rec = false;
  if (SYNC.ver === 0) SYNC.dirty = false;   /* әлі бұлтпен байланыспаған жергілікті база: ортақ база басым */
  const schema = () => one("SELECT IFNULL(group_concat(sql, ';'), '') FROM sqlite_master");
  const before = schema(); migrate();
  if (schema() !== before || one('SELECT total_changes()')) SYNC.dirty = true;
  const keep = [];
  for (const [sql, p] of SYNC.pending) { try { db.run(sql, p); keep.push([sql, p]); } catch (e) { console.warn('[CLOUD] Әрекет қайталанбады:', sql, e.message); } }
  SYNC.pending = keep; SYNC.ver = +row.version; SYNC.rec = true;
  db.run('PRAGMA foreign_keys = ON');
  saveLocal();
  if (typeof window.onDbSync === 'function') window.onDbSync();
}
function queue(task) { SYNC.chain = SYNC.chain.then(task).catch(e => { SYNC.state = 'error'; console.warn('[CLOUD]', e.message || e); }); return SYNC.chain; }
function schedulePush() { clearTimeout(SYNC.timer); SYNC.timer = setTimeout(() => queue(push), 250); }
async function pull() {
  const v = await remoteVer();
  if (v > SYNC.ver) { const row = await remoteRow(); if (row) { adopt(row); console.log('[CLOUD] Жаңа нұсқа алынды: v' + row.version); } }
  if (SYNC.pending.length || SYNC.dirty) await push();
  SYNC.state = 'ok'; SYNC.at = nowStamp();
}
async function push() {
  for (let attempt = 0; attempt < 6 && (SYNC.pending.length || SYNC.dirty); attempt++) {
    const n = SYNC.pending.length, data = toB64(db.export()), body = { version: SYNC.ver + 1, data, updated_by: WHO, updated_at: new Date().toISOString() };
    const r = SYNC.ver === 0
      ? await api('hotel_db', { method: 'POST', headers: { Prefer: 'return=representation' }, body: JSON.stringify({ id: 1, ...body }) })
      : await api('hotel_db?id=eq.' + 1 + '&version=eq.' + SYNC.ver, { method: 'PATCH', headers: { Prefer: 'return=representation' }, body: JSON.stringify(body) });
    const rows = r.status === 409 ? [] : await r.json();
    if (rows.length) {
      SYNC.ver = body.version; SYNC.pending.splice(0, n); SYNC.dirty = false; SYNC.state = 'ok'; SYNC.at = nowStamp();
      saveLocal(); console.log('[CLOUD] Жіберілді: v' + SYNC.ver + ', ' + n + ' әрекет'); return;
    }
    /* Біреу бізден бұрын жазды: жаңа нұсқаны алып, әрекеттерді қайталап, қайта жібереміз */
    const row = await remoteRow();
    if (row) adopt(row); else SYNC.ver = 0;
  }
}
function startCloud() {
  if (!CLOUD) return;
  SYNC.rec = true;
  const tick = () => queue(pull);
  tick(); setInterval(() => { if (!document.hidden) tick(); }, 4000);
  addEventListener('online', tick); document.addEventListener('visibilitychange', () => { if (!document.hidden) tick(); });
}
function q(sql, params = []) { const st = db.prepare(sql); st.bind(params); const out = []; while (st.step()) out.push(st.getAsObject()); st.free(); return out; }
const one = (sql, p) => { const r = q(sql, p)[0]; return r ? Object.values(r)[0] : 0; };
function run(sql, p = []) { db.run(sql, p); save(); }
const lit = (sql, p) => { let i = 0; return sql.replace(/\?/g, () => { const v = p[i++]; return typeof v === 'number' ? v : "'" + v + "'"; }); };

const allRooms = () => q('SELECT * FROM rooms ORDER BY number ASC');
const roomById = id => q('SELECT * FROM rooms WHERE _id = ?', [id])[0];
const bookingById = id => q('SELECT b.*, r.number AS number, r.price AS price FROM bookings b JOIN rooms r ON r._id = b.room_id WHERE b._id = ?', [id])[0];
const bookingsOf = id => q('SELECT * FROM bookings WHERE room_id = ? ORDER BY checkin DESC, _id DESC', [id]);
const bookingsOfUser = uid => q('SELECT b.*, r.number AS number FROM bookings b JOIN rooms r ON r._id = b.room_id WHERE b.user_id = ? ORDER BY b.checkin DESC', [uid]);
const withRoom = where => q('SELECT b.*, r.number AS number FROM bookings b JOIN rooms r ON r._id = b.room_id WHERE ' + where + ' ORDER BY b.checkin, r.number');
/* ---- Брондау ережелері (DbHelper.conflicts, isFree, nextFreeDate) ---- */
const conflicts = (roomId, ci, co, exclude = -1) =>
  q(`SELECT * FROM bookings WHERE room_id = ? AND ${HOLDS} AND checkin < ? AND checkout > ? AND _id <> ? ORDER BY checkin`, [roomId, co, ci, exclude]);
function nextFreeDate(roomId, from, nights) {
  let day = from;
  for (let i = 0; i < 180; i++) {
    const c = conflicts(roomId, day, addDays(day, nights));
    if (!c.length) return day;
    let jump = day; c.forEach(b => { if (b.checkout > jump) jump = b.checkout; });
    day = jump === day ? addDays(day, 1) : jump;
  }
  return null;
}
const availableRooms = (ci, co, persons) => q(`SELECT * FROM rooms WHERE beds >= ? AND hk <> 'repair' AND NOT EXISTS
  (SELECT 1 FROM bookings b WHERE b.room_id = rooms._id AND b.${HOLDS} AND b.checkin < ? AND b.checkout > ?) ORDER BY price ASC`, [persons, co, ci]);
const balance = b => b.status === 'cancelled' ? 0 : Math.max(0, b.cost - b.paid);
function checkIn(id) { run("UPDATE bookings SET status = 'in' WHERE _id = ? AND status = 'booked'", [id]); }
function checkOut(id) {
  const b = bookingById(id); if (!b) return;
  run("UPDATE bookings SET status = 'out' WHERE _id = ? AND status = 'in'", [id]);
  run("UPDATE rooms SET hk = 'dirty' WHERE _id = ?", [b.room_id]);
}
const cancelBooking = id => run("UPDATE bookings SET status = 'cancelled' WHERE _id = ? AND status = 'booked'", [id]);
function addPayment(id, amount, method) {
  const b = bookingById(id); const a = Math.min(amount, balance(b)); if (a <= 0) return 0;
  run('INSERT INTO payments (booking_id,amount,method,date) VALUES (?,?,?,?)', [id, a, method, today()]);
  run('UPDATE bookings SET paid = paid + ? WHERE _id = ?', [a, id]); return a;
}

/* ---- KPI (occupancy, ADR, RevPAR) ---- */
function soldNights(from, to) {
  return q(`SELECT checkin, checkout FROM bookings WHERE status <> 'cancelled' AND checkin < ? AND checkout > ?`, [to, from])
    .reduce((a, b) => a + Math.max(0, daysBetween(b.checkin > from ? b.checkin : from, b.checkout < to ? b.checkout : to)), 0);
}
function kpi(from, to) {
  const rooms = one('SELECT COUNT(*) FROM rooms'), days = daysBetween(from, to);
  const rev = one("SELECT IFNULL(SUM(cost),0) FROM bookings WHERE status <> 'cancelled' AND checkin >= ? AND checkin < ?", [from, to]);
  const nights = one("SELECT IFNULL(SUM(nights),0) FROM bookings WHERE status <> 'cancelled' AND checkin >= ? AND checkin < ?", [from, to]);
  return { occ: rooms && days ? Math.round(soldNights(from, to) * 100 / (rooms * days)) : 0, adr: nights ? Math.round(rev / nights) : 0, revpar: rooms && days ? Math.round(rev / (rooms * days)) : 0, rev, nights };
}
const forecast = n => Array.from({ length: n }, (_, i) => { const d = addDays(today(), i); return one(`SELECT COUNT(*) FROM bookings WHERE ${HOLDS} AND checkin <= ? AND checkout > ?`, [d, d]); });

const money = n => String(Math.round(n)).replace(/\B(?=(\d{3})+(?!\d))/g, ' ');
const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

/* ---- Сайттың кестесі: пікірлер мен хабарламалар. Ескі базаға да IF NOT EXISTS арқылы қосылады ---- */
const FEEDBACK_KIND = { review: 'пікір', message: 'хабарлама' };
function migrate() {
  db.run(`CREATE TABLE IF NOT EXISTS feedback (_id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL DEFAULT 'message',
    name TEXT NOT NULL, contact TEXT NOT NULL DEFAULT '', rating INTEGER NOT NULL DEFAULT 0, text TEXT NOT NULL,
    date TEXT NOT NULL, booking_id INTEGER NOT NULL DEFAULT 0, done INTEGER NOT NULL DEFAULT 0)`);
  /* Сайттағы қонақ аккаунттары: телефон немесе e-mail арқылы кіру */
  const ucols = q('PRAGMA table_info(users)').map(c => c.name);
  if (!ucols.includes('phone')) db.run("ALTER TABLE users ADD COLUMN phone TEXT NOT NULL DEFAULT ''");
  if (!ucols.includes('email')) db.run("ALTER TABLE users ADD COLUMN email TEXT NOT NULL DEFAULT ''");
  /* Қызметкерлерді басқару: бұғаттау және соңғы кіру уақыты */
  if (!ucols.includes('active')) db.run('ALTER TABLE users ADD COLUMN active INTEGER NOT NULL DEFAULT 1');
  /* Шот-түбіртек үшін брондау құрамы (JSON): тұру, қызметтер, жеңілдік, бөлмеге тапсырыс */
  if (!q('PRAGMA table_info(bookings)').some(c => c.name === 'items')) db.run("ALTER TABLE bookings ADD COLUMN items TEXT NOT NULL DEFAULT ''");
  if (!ucols.includes('last_login')) db.run("ALTER TABLE users ADD COLUMN last_login TEXT NOT NULL DEFAULT ''");
  /* Қызметкерлерге хабарламалар: сайттағы әр оқиға (брондау, төлем, бас тарту, тапсырыс, пікір) осында жазылады */
  db.run(`CREATE TABLE IF NOT EXISTS events (_id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, booking_id INTEGER NOT NULL DEFAULT 0,
    text TEXT NOT NULL, amount INTEGER NOT NULL DEFAULT 0, at TEXT NOT NULL)`);
  if (!ucols.includes('seen_event')) db.run('ALTER TABLE users ADD COLUMN seen_event INTEGER NOT NULL DEFAULT 0');
  if (one('SELECT COUNT(*) FROM feedback')) return;
  /* Демо-пікірлер: оқу жобасындағы үлгі деректер, бетті бос қалдырмау үшін */
  const t = today();
  [['Айгерім С.', 5, 'Нөмір өте таза, төсек жайлы. Таңғы ас дәмді, қызметкерлер мейірімді. Тағы келеміз!', -6],
   ['Дмитрий К.', 5, 'Останавливался в люксе на три ночи: вид на город, ванна, халаты, тишина. Трансфер из аэропорта приехал вовремя.', -11],
   ['Нұрлан Б.', 4, 'Іссапарға ыңғайлы: жұмыс үстелі, жылдам Wi-Fi, кофе. Сауна кешке керемет болды.', -17],
   ['Елена М.', 5, 'Приехали семьёй с двумя детьми, в семейном номере всем хватило места. Бассейн и детские халаты — приятный сюрприз.', -23],
   ['Ерлан Т.', 5, 'Ресепшн 24 сағат жұмыс істейді, кеш келсек те бірден орналастырды. Мейрамхананың бешбармағы ерекше.', -30],
   ['Madina A.', 4, 'Удобное бронирование на сайте, на почту пришёл номер брони. Спа-массаж рекомендую.', -38]]
    .forEach(([name, rating, text, d]) => db.run("INSERT INTO feedback (kind,name,rating,text,date,done) VALUES ('review',?,?,?,?,1)", [name, rating, text, addDays(t, d)]));
}

/* ---- Базаны ашу: бар болса localStorage-тан, болмаса жаңасын жасап демо-мәлімет толтырады ---- */
async function openDb() {
  SQL = await initSqlJs({ locateFile: f => 'https://cdnjs.cloudflare.com/ajax/libs/sql.js/1.10.3/' + f });
  let saved = null; try { saved = localStorage.getItem(KEY); Object.assign(SYNC, JSON.parse(localStorage.getItem(SYNC_KEY) || '{}')); } catch (e) { /* жеке режим */ }
  SYNC.rec = false;
  if (saved) { try { db = track(new SQL.Database(fromB64(saved))); one('SELECT COUNT(*) FROM payments'); } catch (e) { db = null; } }
  /* Бірінші рет ашылса: алдымен бұлттағы ортақ базаны алуға тырысамыз */
  if (!db && CLOUD) {
    try {
      const row = await Promise.race([remoteRow(), new Promise((_, no) => setTimeout(() => no(new Error('timeout')), 6000))]);
      if (row) { db = track(new SQL.Database(fromB64(row.data))); SYNC.ver = +row.version; SYNC.pending = []; }
    } catch (e) { console.warn('[CLOUD] Бұлт қолжетімсіз, база жергілікті жасалады', e.message); }
  }
  if (!db) { db = track(new SQL.Database()); createSchema(); await seed(); SYNC.ver = 0; SYNC.pending = []; SYNC.dirty = true; }
  if (CLOUD && SYNC.ver === 0) SYNC.dirty = true;   /* бұлт бос болса, осы база бірінші нұсқа болады */
  const schema = () => one("SELECT IFNULL(group_concat(sql, ';'), '') FROM sqlite_master"), before = schema(), ch = one('SELECT total_changes()');
  migrate();
  if (schema() !== before || one('SELECT total_changes()') !== ch) SYNC.dirty = true;
  saveLocal();
  db.run('PRAGMA foreign_keys = ON');
  startCloud(); if (!CLOUD) SYNC.rec = true;
  /* Басқа қойындыдағы өзгеріс (мысалы, сайттан жаңа брондау) осы бетке бірден келеді */
  addEventListener('storage', e => {
    if (e.key !== KEY || !e.newValue || SYNC.pending.length) return;   /* өз жіберілмеген әрекеттеріміз болса, бұлт арқылы біріктіріледі */
    try {
      const next = track(new SQL.Database(fromB64(e.newValue))); next.run('PRAGMA foreign_keys = ON');
      const old = db; db = next; old.close();
      try { const m = JSON.parse(localStorage.getItem(SYNC_KEY) || '{}'); if (m.ver > SYNC.ver) SYNC.ver = m.ver; } catch (err) { /* */ }
      if (typeof window.onDbSync === 'function') window.onDbSync();
    } catch (err) { console.warn('Синхрондау сәтсіз', err); }
  });
}
