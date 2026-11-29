'use strict';
/**
 * NetGozar — local App Lock.
 * Password never leaves the device. scrypt + timingSafeEqual, progressive delay,
 * auto-lock on idle / minimize, optional safeStorage (DPAPI) sealing.
 */
const crypto = require('crypto');
const { app, ipcMain, BrowserWindow } = require('electron');

let store = null, logger = null, safeStorage = null;
try { const m = require('./index'); store = m.store; logger = m.logger; } catch (e) {}
if (!store) { try { store = require('./store'); } catch (e) {} }
if (!logger) { try { logger = require('./logger'); } catch (e) {} }
try { safeStorage = require('electron').safeStorage; } catch (e) {}

const N = 16384, R = 8, P = 1, KEYLEN = 32, SALTLEN = 16;
const IDLE_MS = 10 * 60 * 1000;
let fails = 0, lockedUntil = 0, unlocked = false, lastActive = Date.now(), wired = false, idleTimer = null;

function cfg() { try { return (store && store.load ? store.load() : {}) || {}; } catch (e) { return {}; } }
function save(patch) {
  try { const c = cfg(); Object.assign(c, patch); store.save(c); return true; } catch (e) { return false; }
}
function log(level, msg) { try { if (logger && logger.log) logger.log(level, msg); } catch (e) {} }
function emit(extra) {
  const p = Object.assign(status(), extra || {});
  try { BrowserWindow.getAllWindows().forEach(w => { if (w && !w.isDestroyed()) w.webContents.send('lock:state', p); }); } catch (e) {}
}
function seal(obj) {
  const raw = Buffer.from(JSON.stringify(obj), 'utf8');
  try {
    if (safeStorage && safeStorage.isEncryptionAvailable()) {
      return { enc: true, v: safeStorage.encryptString(raw.toString('utf8')).toString('base64') };
    }
  } catch (e) {}
  return { enc: false, v: raw.toString('base64') };
}
function unseal(blob) {
  if (!blob || !blob.v) return null;
  try {
    if (blob.enc) {
      if (!safeStorage || !safeStorage.isEncryptionAvailable()) return null;
      const s = safeStorage.decryptString(Buffer.from(blob.v, 'base64'));
      return JSON.parse(s);
    }
    return JSON.parse(Buffer.from(blob.v, 'base64').toString('utf8'));
  } catch (e) { return null; }
}
function rec() { return unseal(cfg().appLock) || null; }
function enabled() { const r = rec(); return !!(r && r.salt && r.hash); }
function derive(pass, salt) {
  return new Promise((res, rej) => {
    crypto.scrypt(Buffer.from(String(pass), 'utf8'), salt, KEYLEN, { N, r: R, p: P, maxmem: 64 * 1024 * 1024 }, (e, k) => e ? rej(e) : res(k));
  });
}
function eq(a, b) {
  if (!Buffer.isBuffer(a) || !Buffer.isBuffer(b) || a.length !== b.length) return false;
  try { return crypto.timingSafeEqual(a, b); } catch (e) { return false; }
}
function delayMs() {
  if (fails < 3) return 0;
  return Math.min(60000, Math.pow(2, Math.min(fails - 2, 6)) * 1000);
}
function status() {
  return {
    enabled: enabled(),
    unlocked: !enabled() || unlocked,
    fails,
    waitMs: Math.max(0, lockedUntil - Date.now()),
    autoLock: cfg().lockAuto !== false,
    idleMinutes: Math.round((cfg().lockIdleMs || IDLE_MS) / 60000),
    at: Date.now()
  };
}
function lockNow(reason) {
  if (!enabled() || unlocked === false) return;
  unlocked = false;
  log('info', 'برنامه قفل شد' + (reason ? ' (' + reason + ')' : ''));
  emit({ reason: reason || 'manual' });
}
async function setPass(newPass, current) {
  const r = rec();
  if (r && r.hash) {
    const ok = await verify(current || '');
    if (!ok) throw new Error('رمز فعلی نادرست است');
  }
  const s = String(newPass || '');
  if (s.length < 6) throw new Error('رمز باید حداقل ۶ نویسه باشد');
  if (s.length > 256) throw new Error('رمز بیش از حد بلند است');
  const salt = crypto.randomBytes(SALTLEN);
  const hash = await derive(s, salt);
  save({ appLock: seal({ salt: salt.toString('base64'), hash: hash.toString('base64'), N, r: R, p: P, v: 1, createdAt: Date.now() }) });
  fails = 0; lockedUntil = 0; unlocked = true;
  log('success', 'قفل برنامه فعال شد');
  emit({});
  return true;
}
async function removePass(current) {
  if (!enabled()) return true;
  const ok = await verify(current || '');
  if (!ok) throw new Error('رمز نادرست است');
  save({ appLock: null });
  fails = 0; lockedUntil = 0; unlocked = true;
  log('info', 'قفل برنامه غیرفعال شد');
  emit({});
  return true;
}
async function verify(pass) {
  const r = rec();
  if (!r || !r.salt || !r.hash) return true;
  if (Date.now() < lockedUntil) return false;
  let k;
  try { k = await derive(String(pass || ''), Buffer.from(r.salt, 'base64')); }
  catch (e) { return false; }
  const ok = eq(k, Buffer.from(r.hash, 'base64'));
  if (ok) { fails = 0; lockedUntil = 0; save({ lockFails: 0, lockUntil: 0 }); unlocked = true; lastActive = Date.now(); emit({}); }
  else {
    fails++;
    const d = delayMs();
    if (d) lockedUntil = Date.now() + d;
    save({ lockFails: fails, lockUntil: lockedUntil });
    log('warn', 'تلاش ناموفق برای باز کردن قفل');
    emit({});
  }
  return ok;
}
function touch() { lastActive = Date.now(); }
function handle(ch, fn) { try { ipcMain.handle(ch, fn); } catch (e) {} }
function wire() {
  if (wired) return; wired = true;
  handle('lock:status', () => status());
  handle('lock:unlock', (_e, pass) => verify(String(pass || '')));
  handle('lock:set', (_e, pass, current) => setPass(pass, current));
  handle('lock:remove', (_e, current) => removePass(current));
  handle('lock:lock', () => { lockNow('manual'); return status(); });
  handle('lock:touch', () => { touch(); return true; });
  handle('lock:config', (_e, auto, idleMinutes) => {
    const ms = Math.max(60000, Math.min(120 * 60000, (Number(idleMinutes) || 10) * 60000));
    save({ lockAuto: !!auto, lockIdleMs: ms });
    emit({});
    return status();
  });
}
function start() {
  wire();
  try { const c0 = cfg(); fails = Number(c0.lockFails) || 0; lockedUntil = Number(c0.lockUntil) || 0; } catch (e) {}
  unlocked = !enabled();
  const boot = () => {
    if (enabled()) { unlocked = false; emit({ reason: 'launch' }); }
    try {
      BrowserWindow.getAllWindows().forEach(w => {
        w.on('minimize', () => { if (cfg().lockAuto !== false) lockNow('minimize'); });
        w.on('hide', () => { if (cfg().lockAuto !== false) lockNow('hide'); });
        w.webContents.on('did-finish-load', () => emit({}));
      });
    } catch (e) {}
  };
  try { if (app.isReady()) boot(); else app.whenReady().then(boot); } catch (e) { boot(); }
  if (idleTimer) clearInterval(idleTimer);
  idleTimer = setInterval(() => {
    if (!enabled() || unlocked) return;
    if (cfg().lockAuto === false) return;
    const ms = cfg().lockIdleMs || IDLE_MS;
    if (Date.now() - lastActive > ms) lockNow('idle');
  }, 30000);
  emit({});
}

module.exports = { start, status, verify, setPass, removePass, lockNow, touch, enabled };

if (require.main !== module) { try { start(); } catch (e) {} }