'use strict';
/**
 * tools/test-notices.js — آزمون مسیر اعلان‌ها بدون Electron
 *
 * core/notices.js را با یک الکترون تقلبی و پاسخ‌های HTTP تقلبی اجرا می‌کند:
 *   ۱) خواندن از notices.php
 *   ۲) اگر notices.php نبود، خواندن از app-config.php (مسیر پشتیبان)
 *   ۳) اگر هیچ‌کدام نبود، خطای قابل نمایش در state
 */
const fs = require('fs');
const os = require('os');
const path = require('path');
const Module = require('module');
const https = require('https');
const { EventEmitter } = require('events');

const ROOT = path.resolve(__dirname, '..');
const mode = process.argv[2] || 'primary';

/* ---- الکترون تقلبی ---- */
const stubDir = path.join(os.tmpdir(), 'nz-notices-stub');
fs.mkdirSync(stubDir, { recursive: true });
const electronPath = path.join(stubDir, 'electron.js');
fs.writeFileSync(electronPath, `
'use strict';
const handlers = new Map();
const dir = ${JSON.stringify(path.join(os.tmpdir(), 'nz-notices-data-' + process.pid + '-' + Date.now()))};
module.exports = {
  app: { isReady: () => true, getPath: () => dir, on: () => {}, whenReady: () => Promise.resolve() },
  ipcMain: { handle: (c, f) => handlers.set(c, f), removeHandler: c => handlers.delete(c) },
  BrowserWindow: { getAllWindows: () => [] },
  Notification: class { static isSupported() { return false; } },
  safeStorage: { isEncryptionAvailable: () => false },
  net: { fetch: async () => { throw new Error('net disabled in test'); } },
  __handlers: handlers
};
`);

const origResolve = Module._resolveFilename;
Module._resolveFilename = function (req, parent, ...rest) {
  if (req === 'electron') return electronPath;
  return origResolve.call(this, req, parent, ...rest);
};

/* ---- https تقلبی ---- */
const NOTICE = {
  id: 42, kind: 'text', severity: 'info',
  title: { fa: 'اعلان آزمون', en: 'Test notice' },
  body: { fa: 'متن آزمون', en: 'body' },
  media: null, payload: {}, audience: 'all', pinned: false,
  startsAt: null, expiresAt: null, createdAt: 1
};

https.get = function (url, opts, cb) {
  if (typeof opts === 'function') { cb = opts; }
  const u = String(url);
  const hasNotices = u.indexOf('notices.php') >= 0;
  const hasConfig = u.indexOf('app-config.php') >= 0;
  const res = new EventEmitter();
  res.headers = {};
  res.setEncoding = () => {};
  res.resume = () => {};
  let body = '', status = 404;
  if (hasNotices && mode !== 'config' && mode !== 'landing' && mode !== 'about' && mode !== 'down') { status = 200; body = JSON.stringify({ ok: true, notices: [NOTICE], at: 1 }); }
  else if (hasConfig && mode === 'landing') { status = 200; body = JSON.stringify({ plans: [], landing: { notices: [NOTICE] }, serverTime: 1 }); }
  else if (hasConfig && mode === 'about') { status = 200; body = JSON.stringify({ plans: [], about: { notices: [NOTICE] }, serverTime: 1 }); }
  else if (hasConfig && mode !== 'down') { status = 200; body = JSON.stringify({ plans: [], notices: [NOTICE], serverTime: 1 }); }
  res.statusCode = status;
  process.nextTick(() => { if (typeof cb === 'function') cb(res); res.emit('data', body || 'Not Found'); res.emit('end'); });
  return { on: () => {}, destroy: () => {} };
};

(async () => {
  const notices = require(path.join(ROOT, 'core', 'notices.js'));
  // در حالت «central» فقط تابع مرکزی جواب می‌دهد (شبیه شبکهٔ واقعی برنامه)
  if (typeof notices.setFetcher === 'function') {
    notices.setFetcher(async function (url) {
      if (mode !== 'central') return null;
      const u = String(url);
      if (u.indexOf('notices.php') >= 0) return { ok: true, notices: [NOTICE], at: 1 };
      return { plans: [], notices: [NOTICE] };
    });
  }
  const st = await notices.refresh(true);
  const n = (st.items || []).length;
  let bad = 0;

  if (mode === 'down') {
    if (n !== 0) { fs.writeSync(2, ('FAIL: expected no notices when server is down').replace(/\n$/, '') + '\n'); bad++; }
    if (!st.error) { fs.writeSync(2, ('FAIL: expected an error message in state').replace(/\n$/, '') + '\n'); bad++; }
  } else {
    if (n !== 1) { fs.writeSync(2, ('FAIL: expected 1 notice, got ' + n).replace(/\n$/, '') + '\n'); bad++; }
    const want = mode === 'config' ? 'config' : mode === 'landing' ? 'landing' : mode === 'about' ? 'about' : 'notices';
    if (st.source !== want) { fs.writeSync(2, ('FAIL: expected source ' + want + ', got ' + st.source).replace(/\n$/, '') + '\n'); bad++; }
    const handlers = require(electronPath).__handlers;
    const list = handlers.get('notices:list') ? await handlers.get('notices:list')() : null;
    if (!list || !list.items || list.items.length !== 1) { fs.writeSync(2, ('FAIL: IPC notices:list empty').replace(/\n$/, '') + '\n'); bad++; }
  }
  if (bad) { fs.writeSync(2, 'notices ' + mode + ': FAIL\n'); process.exit(1); }
  fs.writeSync(1, 'notices ' + mode + ': OK\n');
  process.exit(0);
})().catch(e => { fs.writeSync(2, 'ERR ' + ((e && e.stack) || e) + '\n'); process.exit(1); });
