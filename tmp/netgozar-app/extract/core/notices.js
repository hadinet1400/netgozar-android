'use strict';
const fs = require('fs');
const path = require('path');
const https = require('https');
const crypto = require('crypto');
const { app, ipcMain, BrowserWindow, Notification, safeStorage } = require('electron');

const DEFAULT_API = 'https://netgozar.top/api';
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
function apiBase() { let b = String(cfg().apiBase || DEFAULT_API); while (b.endsWith('/')) b = b.slice(0, -1); return b; }
function load() {
  if (db) return db;
  try { file = path.join(app.getPath('userData'), 'notices.json'); } catch (e) { file = path.join(process.cwd(), 'notices.json'); }
  try { db = JSON.parse(fs.readFileSync(file, 'utf8')); } catch (e) { db = null; }
  if (!db || typeof db !== 'object') db = { items: [], read: [], dismissed: [], lastSeen: 0, at: 0 };
  if (!Array.isArray(db.items)) db.items = [];
  if (!Array.isArray(db.read)) db.read = [];
  if (!Array.isArray(db.dismissed)) db.dismissed = [];
  return db;
}
function save() { try { fs.mkdirSync(path.dirname(file), { recursive: true }); fs.writeFileSync(file, JSON.stringify(db)); } catch (e) {} }
function mDir() {
  if (mediaDir) return mediaDir;
  try { mediaDir = path.join(app.getPath('userData'), 'notices-media'); } catch (e) { mediaDir = path.join(process.cwd(), 'notices-media'); }
  try { fs.mkdirSync(mediaDir, { recursive: true }); } catch (e) {}
  return mediaDir;
}
function get(url, timeout, cb, hops) {
  hops = hops || 0;
  if (hops > 4) return cb(new Error('redirect'));
  let u; try { u = new URL(url); } catch (e) { return cb(new Error('bad url')); }
  if (u.protocol !== 'https:') return cb(new Error('https only'));
  const req = https.get(url, { timeout: timeout || 20000, headers: { 'User-Agent': 'NetGozar-Notices', Accept: '*/*' } }, r => {
    if (r.statusCode >= 300 && r.statusCode < 400 && r.headers.location) {
      r.resume();
      let n; try { n = new URL(r.headers.location, url).toString(); } catch (e) { return cb(new Error('bad redirect')); }
      return get(n, timeout, cb, hops + 1);
    }
    cb(null, r);
  });
  req.on('timeout', () => req.destroy(new Error('timeout')));
  req.on('error', e => cb(e));
}
function fetchList() {
  return new Promise(res => {
    get(apiBase() + '/routes/notices.php?action=list&_ts=' + Date.now(), 15000, (e, r) => {
      if (e || !r || r.statusCode !== 200) { if (r) r.resume(); return res(null); }
      let b = '', n = 0; r.setEncoding('utf8');
      r.on('data', d => { n += d.length; if (n > 4e6) { r.destroy(); return res(null); } b += d; });
      r.on('end', () => { try { res(JSON.parse(b)); } catch (x) { res(null); } });
    });
  });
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
  return { ok: true, items: visible(), read: db.read.slice(), unread: unread(), at: db.at || 0 };
}
async function refresh(manual) {
  if (busy) return state();
  busy = true;
  try {
    const d = await fetchList();
    if (!d || !Array.isArray(d.notices)) { emit('notices:state', state()); return state(); }
    load();
    const prev = db.items.map(x => x.id);
    const fresh = d.notices.filter(n => prev.indexOf(n.id) < 0 && db.read.indexOf(n.id) < 0 && audienceOk(n));
    db.items = d.notices;
    db.at = Date.now();
    const ids = db.items.map(x => x.id);
    db.read = db.read.filter(i => ids.indexOf(i) >= 0);
    db.dismissed = db.dismissed.filter(i => ids.indexOf(i) >= 0);
    save();
    emit('notices:state', state());
    if (fresh.length) {
      emit('notices:new', { count: fresh.length, items: fresh });
      if (cfg().notifications !== false) {
        try {
          if (Notification.isSupported()) {
            const n = new Notification({ title: 'NetGozar — ' + fresh.length + ' اعلان جدید', body: String(fresh[0].title.fa || '').slice(0, 120) });
            n.on('click', () => { try { BrowserWindow.getAllWindows().forEach(w => { if (!w.isDestroyed()) { w.show(); w.focus(); } }); } catch (e) {} });
            n.show();
          }
        } catch (e) {}
      }
      log('info', fresh.length + ' اعلان جدید دریافت شد');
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
  const ext = (n.media.url.split('.').pop() || 'png').split('?')[0].replace(/[^a-z0-9]/gi, '').slice(0, 5) || 'png';
  const key = (sha || crypto.createHash('sha256').update(n.media.url).digest('hex')) + '.' + ext;
  if (!/^[a-f0-9]{64}\.(png|jpg|jpeg|gif|webp)$/i.test(key)) return Promise.resolve({ ok: false, error: 'نام رسانه نامعتبر' });
  const p = path.join(mDir(), key);
  const toUri = buf => {
    const m = ext === 'jpg' || ext === 'jpeg' ? 'image/jpeg' : ext === 'gif' ? 'image/gif' : ext === 'webp' ? 'image/webp' : 'image/png';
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
  const period = Math.max(POLL_MIN, (Number(cfg().noticesPollSec) || 300) * 1000);
  const run = () => setTimeout(() => { refresh(false).catch(() => {}); }, 6000);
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