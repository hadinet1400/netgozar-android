'use strict';
const fs = require('fs');
const path = require('path');
const https = require('https');
const crypto = require('crypto');
const { app, ipcMain, BrowserWindow, Notification, safeStorage, net: enet } = require('electron');

const settings = require('./settings');
const DEFAULT_API = settings.DEFAULT_API;
const POLL_MIN = 60000;
let store = null, logger = null;
try { const c = require('./index'); store = c.store; logger = c.logger; } catch (e) {}
if (!store) { try { store = require('./store'); } catch (e) {} }
if (!logger) { try { logger = require('./logger'); } catch (e) {} }

let db = null, file = null, timer = null, busy = false, wired = false;
let mediaDir = null;

function cfg() { try { return (store && store.load ? store.load() : {}) || {}; } catch (e) { return {}; } }
function log(l, m) { try { if (logger && logger.log) logger.log(l, String(m)); } catch (e) {} }
function emit(ch, d) {
  try { BrowserWindow.getAllWindows().forEach(w => { try { if (w && !w.isDestroyed()) w.webContents.send(ch, d); } catch (e) {} }); } catch (e) {}
}
function apiBase() { return settings.apiBase(); }
function load() {
  if (db) return db;
  try { file = path.join(app.getPath('userData'), 'notices.json'); } catch (e) { file = path.join(process.cwd(), 'notices.json'); }
  try { db = JSON.parse(fs.readFileSync(file, 'utf8')); } catch (e) { db = null; }
  if (!db || typeof db !== 'object') db = { items: [], read: [], dismissed: [], lastSeen: 0, at: 0 };
  if (!Array.isArray(db.items)) db.items = [];
  if (!Array.isArray(db.read)) db.read = [];
  if (!Array.isArray(db.dismissed)) db.dismissed = [];
  if (typeof db.lastError !== 'string') db.lastError = '';
  return db;
}
function save() { try { fs.mkdirSync(path.dirname(file), { recursive: true }); fs.writeFileSync(file, JSON.stringify(db)); } catch (e) {} }
function mDir() {
  if (mediaDir) return mediaDir;
  try { mediaDir = path.join(app.getPath('userData'), 'notices-media'); } catch (e) { mediaDir = path.join(process.cwd(), 'notices-media'); }
  try { fs.mkdirSync(mediaDir, { recursive: true }); } catch (e) {}
  return mediaDir;
}
/** پیام خطای شبکه را برای کاربر خوانا می‌کند */
function friendlyErr(e) {
  const c = String((e && (e.code || e.message)) || '');
  if (/ENOTFOUND|EAI_AGAIN/.test(c)) return 'آدرس سایت پیدا نشد (DNS)';
  if (/ECONNREFUSED/.test(c)) return 'سرور اتصال را رد کرد';
  if (/ECONNRESET|socket hang up/.test(c)) return 'اتصال قطع شد';
  if (/ETIMEDOUT|timeout/i.test(c)) return 'زمان پاسخ سرور تمام شد';
  if (/CERT|SSL|TLS/i.test(c)) return 'خطای امنیتی گواهی سایت';
  return c || 'خطای شبکه';
}

function get(url, timeout, cb, hops) {
  hops = hops || 0;
  if (hops > 4) return cb(new Error('تعداد تغییر مسیر زیاد'));
  let u; try { u = new URL(url); } catch (e) { return cb(new Error('آدرس نامعتبر')); }
  if (u.protocol !== 'https:') return cb(new Error('فقط https مجاز است'));
  const req = https.get(url, { timeout: timeout || 20000, headers: { 'User-Agent': 'NetGozar-Notices', Accept: '*/*' } }, r => {
    if (r.statusCode >= 300 && r.statusCode < 400 && r.headers.location) {
      r.resume();
      let n; try { n = new URL(r.headers.location, url).toString(); } catch (e) { return cb(new Error('bad redirect')); }
      return get(n, timeout, cb, hops + 1);
    }
    cb(null, r);
  });
  req.on('timeout', () => req.destroy(new Error('زمان پاسخ سرور تمام شد')));
  req.on('error', e => cb(new Error(friendlyErr(e))));
}
let lastDiag = { at: 0, url: '', status: 0, error: '', source: '' };

function diag(url, status, error, source) {
  lastDiag = { at: Date.now(), url: String(url || ''), status: Number(status) || 0, error: String(error || ''), source: String(source || '') };
}

/** دریافت با net.fetch الکترون — پروکسی و TLS سیستم را رعایت می‌کند */
async function fetchJson(url, timeout) {
  const ac = new AbortController();
  const t = setTimeout(() => ac.abort(), timeout || 15000);
  try {
    const r = await enet.fetch(url, { signal: ac.signal, cache: 'no-store', headers: { Accept: 'application/json' } });
    const txt = await r.text();
    if (!r.ok) { diag(url, r.status, 'HTTP ' + r.status, 'net'); return null; }
    try { const j = JSON.parse(txt); diag(url, r.status, '', 'net'); return j; }
    catch (e) { diag(url, r.status, 'پاسخ JSON نیست', 'net'); return null; }
  } catch (e) {
    diag(url, 0, (e && e.name === 'AbortError') ? 'زمان تمام شد' : ((e && e.message) || 'خطای شبکه'), 'net');
    return null;
  } finally { clearTimeout(t); }
}

/** دریافت با https خالص — اگر net در دسترس نبود یا شکست خورد */
function fetchJsonHttps(url, timeout, legacyTls) {
  if (legacyTls) {
    return new Promise(res => {
      // بعضی شبکه‌ها زنجیرهٔ گواهی را کامل نمی‌دهند؛ مثل مسیری که «دریافت از سایت» جواب می‌دهد
      const req = https.get(url, { timeout: timeout || 15000, rejectUnauthorized: false, headers: { 'User-Agent': 'NetGozar-Notices', Accept: 'application/json' } }, r => {
        if (r.statusCode !== 200) { r.resume(); return res(null); }
        let b = ''; r.setEncoding('utf8');
        r.on('data', d => { b += d; if (b.length > 4e6) { r.destroy(); res(null); } });
        r.on('end', () => { try { res(JSON.parse(b)); } catch (x) { res(null); } });
      });
      req.on('timeout', () => { try { req.destroy(); } catch (e) {} res(null); });
      req.on('error', () => res(null));
    });
  }
  return new Promise(res => {
    get(url, timeout || 15000, (e, r) => {
      if (e || !r) { if (r) r.resume(); return res(null); }
      if (r.statusCode !== 200) { r.resume(); return res(null); }
      let b = '', n = 0; r.setEncoding('utf8');
      r.on('data', d => { n += d.length; if (n > 4e6) { r.destroy(); return res(null); } b += d; });
      r.on('end', () => { try { res(JSON.parse(b)); } catch (x) { res(null); } });
    });
  });
}

/** هر آرایه‌ای در پاسخ JSON که شکل اعلان دارد را پیدا می‌کند (هر عمقی) */
function deepNotices(node, depth) {
  depth = depth || 0;
  if (depth > 6 || !node || typeof node !== 'object') return null;
  if (Array.isArray(node)) {
    if (!node.length) return null;
    const ok = node.filter(function (x) {
      return x && typeof x === 'object' && x.title && (x.title.fa != null || x.title.en != null) && x.id != null;
    });
    if (ok.length && ok.length >= Math.ceil(node.length * 0.6)) return ok;
    for (let i = 0; i < node.length; i++) { const r = deepNotices(node[i], depth + 1); if (r) return r; }
    return null;
  }
  const keys = Object.keys(node);
  for (let i = 0; i < keys.length; i++) {
    const v = node[keys[i]];
    if (v && typeof v === 'object') { const r = deepNotices(v, depth + 1); if (r) return r; }
  }
  return null;
}

/** اعلان‌ها را از notices.php می‌خواند؛ اگر آن نبود، از app-config.php */
async function fetchList() {
  const base = apiBase();
  let reached = false;
  const urls = [
    base + '/routes/notices.php?action=list&_ts=' + Date.now(),
    base + '/routes/app-config.php?_ts=' + Date.now(),
    base + '/routes/site.php?action=catalog&_ts=' + Date.now()
  ];
  for (let i = 0; i < urls.length; i++) {
    const u = urls[i];
    let d = null;
    if (enet && typeof enet.fetch === 'function') d = await fetchJson(u, 15000);
    if (!d) d = await fetchJsonHttps(u, 15000);
    if (!d) d = await fetchJsonHttps(u, 15000, true);
    if (!d) continue;
    // پاسخ ok:false یعنی سرور خطا داده، نه «لیست خالی» — باید مسیر بعدی امتحان شود
    if (d.ok === false) { diag(u, 200, String(d.error || 'خطای سرور'), 'notices'); continue; }
    if (Array.isArray(d.notices)) { diag(u, 200, '', i === 0 ? 'notices' : 'config'); return d.notices; }
    // نسخه‌های قدیمی app-config فیلد notices ندارند ولی «landing»/«about» را برمی‌گردانند
    if (d.landing && Array.isArray(d.landing.notices)) { diag(u, 200, '', 'landing'); return d.landing.notices; }
    if (d.about && Array.isArray(d.about.notices)) { diag(u, 200, '', 'about'); return d.about.notices; }
    if (Array.isArray(d.items) && d.ok) { diag(u, 200, '', 'notices'); return d.items; }
    // جستجوی عمیق: اگر اعلان‌ها جای دیگری در پاسخ بودند
    const deep = deepNotices(d);
    if (deep) { diag(u, 200, '', 'config'); return deep; }
    // سرور پاسخ داد ولی هیچ‌جا خبری از اعلان نبود
    reached = true;
  }
  if (reached) diag(apiBase() + '/routes/app-config.php', 200, '', 'config');
  return null;
}

function audienceOk(n) {
  const a = String(n.audience || 'all');
  if (a === 'all') return true;
  const has = !!cfg().serial;
  return a === 'licensed' ? has : !has;
}
function visible() {
  load();
  const now = Math.floor(Date.now() / 1000);
  return db.items.filter(n =>
    db.dismissed.indexOf(n.id) < 0 &&
    (!n.startsAt || n.startsAt <= now) &&
    (!n.expiresAt || n.expiresAt > now) &&
    audienceOk(n)
  );
}
function unread() { load(); return visible().filter(n => db.read.indexOf(n.id) < 0).length; }
function state() {
  load();
  return {
    ok: true, items: visible(), read: db.read.slice(), unread: unread(), at: db.at || 0,
    error: db.lastError || '', source: lastDiag.source || '', url: lastDiag.url || '',
    status: lastDiag.status || 0
  };
}
async function refresh(manual) {
  if (busy) return state();
  busy = true;
  try {
    const list = await fetchList();
    if (!list) {
      load();
      // اگر قبلاً اعلانی داشتیم، پاکش نکن — فقط همگام‌سازی را به تعویق بینداز
      db.lastError = lastDiag.error || 'sync';
      db.lastTry = Date.now();
      save();
      emit('notices:state', state());
      return state();
    }
    load();
    const prev = db.items.map(x => x.id);
    const fresh = list.filter(n => prev.indexOf(n.id) < 0 && db.read.indexOf(n.id) < 0 && audienceOk(n));
    db.items = list;
    db.lastError = '';
    db.at = Date.now();
    const ids = db.items.map(x => x.id);
    db.read = db.read.filter(i => ids.indexOf(i) >= 0);
    db.dismissed = db.dismissed.filter(i => ids.indexOf(i) >= 0);
    save();
    emit('notices:state', state());
    if (fresh.length) {
      emit('notices:new', { count: fresh.length, items: fresh });
      const en = (() => { try { return String((cfg() || {}).language || 'fa') === 'en'; } catch (e) { return false; } })();
      if (cfg().notifications !== false) {
        try {
          if (Notification.isSupported()) {
            const t0 = fresh[0].title || {};
            const n = new Notification({
              title: en ? ('NetGozar — ' + fresh.length + ' new notification' + (fresh.length > 1 ? 's' : '')) : ('NetGozar — ' + fresh.length + ' اعلان جدید'),
              body: String((en ? (t0.en || t0.fa) : (t0.fa || t0.en)) || '').slice(0, 120)
            });
            n.on('click', () => { try { BrowserWindow.getAllWindows().forEach(w => { if (!w.isDestroyed()) { w.show(); w.focus(); } }); } catch (e) {} });
            n.show();
          }
        } catch (e) {}
      }
      log('info', en ? (fresh.length + ' new notices received') : (fresh.length + ' اعلان جدید دریافت شد'));
    }
    return state();
  } catch (e) { if (manual) log('warn', 'notices: ' + e.message); return state(); }
  finally { busy = false; }
}
function markRead(id) {
  load();
  id = Number(id) || 0;
  if (id && db.read.indexOf(id) < 0) { db.read.push(id); save(); emit('notices:state', state()); }
  return { ok: true, unread: unread() };
}
function markAll() { load(); visible().forEach(n => { if (db.read.indexOf(n.id) < 0) db.read.push(n.id); }); save(); emit('notices:state', state()); return { ok: true }; }
function dismiss(id) {
  load(); id = Number(id) || 0;
  if (id && db.dismissed.indexOf(id) < 0) { db.dismissed.push(id); if (db.read.indexOf(id) < 0) db.read.push(id); save(); emit('notices:state', state()); }
  return { ok: true };
}
function media(id) {
  load();
  const n = db.items.find(x => String(x.id) === String(id));
  if (!n || !n.media || !n.media.url) return Promise.resolve({ ok: false, error: 'رسانه ندارد' });
  if (n.media.kind === 'video') return Promise.resolve({ ok: true, kind: 'video', url: n.media.url });
  const sha = String(n.media.sha256 || '').toLowerCase();
  const em = String(n.media.url).split('?')[0].match(/\.(png|jpe?g|gif|webp)$/i);
  const ext = em ? em[1].toLowerCase().replace('jpeg', 'jpg') : 'png';
  const key = (sha || crypto.createHash('sha256').update(n.media.url).digest('hex')) + '.' + ext;
  if (!/^[a-f0-9]{64}\.(png|jpg|jpeg|gif|webp)$/i.test(key)) return Promise.resolve({ ok: false, error: 'نام رسانه نامعتبر' });
  const p = path.join(mDir(), key);
  const toUri = buf => {
    // نوع واقعی فایل از روی بایت‌های اول تشخیص می‌شود، نه از نام آدرس
    let m = 'image/png';
    if (buf.length > 3 && buf[0] === 0xff && buf[1] === 0xd8) m = 'image/jpeg';
    else if (buf.length > 3 && buf[0] === 0x89 && buf[1] === 0x50) m = 'image/png';
    else if (buf.length > 3 && buf.slice(0, 3).toString('ascii') === 'GIF') m = 'image/gif';
    else if (buf.length > 11 && buf.slice(0, 4).toString('ascii') === 'RIFF' && buf.slice(8, 12).toString('ascii') === 'WEBP') m = 'image/webp';
    return { ok: true, kind: 'image', dataUri: 'data:' + m + ';base64,' + buf.toString('base64') };
  };
  try {
    if (fs.existsSync(p)) {
      const buf = fs.readFileSync(p);
      if (!sha || crypto.createHash('sha256').update(buf).digest('hex') === sha) return Promise.resolve(toUri(buf));
      try { fs.unlinkSync(p); } catch (e) {}
    }
  } catch (e) {}
  return new Promise(res => {
    get(n.media.url, 30000, (e, r) => {
      if (e || !r || r.statusCode !== 200) { if (r) r.resume(); return res({ ok: false, error: 'دریافت ناموفق' }); }
      const chunks = []; let got = 0;
      r.on('data', d => { got += d.length; if (got > 12 * 1024 * 1024) { r.destroy(); return res({ ok: false, error: 'حجم زیاد' }); } chunks.push(d); });
      r.on('end', () => {
        const buf = Buffer.concat(chunks);
        if (sha && crypto.createHash('sha256').update(buf).digest('hex') !== sha) return res({ ok: false, error: 'هش مطابقت ندارد' });
        try { fs.writeFileSync(p, buf); } catch (x) {}
        res(toUri(buf));
      });
      r.on('error', () => res({ ok: false, error: 'خطای شبکه' }));
    });
  });
}
function handle(ch, fn) {
  try { ipcMain.removeHandler(ch); } catch (e) {}
  try { ipcMain.handle(ch, async (_e, ...a) => { try { return await fn(...a); } catch (err) { return { ok: false, error: String(err && err.message || err) }; } }); } catch (e) {}
}
function wire() {
  if (wired) return; wired = true;
  handle('notices:list', () => state());
  handle('notices:unread', () => ({ ok: true, count: unread() }));
  handle('notices:refresh', () => refresh(true));
  handle('notices:markRead', id => markRead(id));
  handle('notices:markAll', () => markAll());
  handle('notices:dismiss', id => dismiss(id));
  handle('notices:media', id => media(id));
}
function start() {
  wire(); load();
  const period = Math.max(POLL_MIN, (Number(cfg().noticesPollSec) || 60) * 1000);
  const run = () => setTimeout(() => { refresh(false).catch(() => {}); }, 2500);
  try { if (app.isReady()) run(); else app.whenReady().then(run); } catch (e) { run(); }
  if (timer) clearInterval(timer);
  timer = setInterval(() => { refresh(false).catch(() => {}); }, period);
  try {
    app.on('browser-window-focus', () => { if (Date.now() - (db.at || 0) > 60000) refresh(false).catch(() => {}); });
  } catch (e) {}
}
function stop() { if (timer) { clearInterval(timer); timer = null; } }

module.exports = { start, stop, refresh, state, markRead, markAll, dismiss, media };
if (require.main !== module) { try { start(); } catch (e) {} }