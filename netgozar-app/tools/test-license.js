'use strict';
/**
 * tools/test-license.js — آزمون خواندن وضعیت سریال با سه روش شبکه
 *
 * حالت‌ها:
 *   netok    → net الکترون جواب می‌دهد
 *   netfail  → net خطا می‌دهد ولی https جواب می‌دهد (علت «مهمان/آفلاین»)
 *   tlsfail  → فقط https با گواهی ساده‌شده جواب می‌دهد
 *   down     → هیچ‌کدام جواب نمی‌دهند (باید آفلاین اعلام شود، نه قطع)
 */
const fs = require('fs');
const os = require('os');
const path = require('path');
const Module = require('module');
const https = require('https');
const { EventEmitter } = require('events');

const ROOT = path.resolve(__dirname, '..');
const mode = process.argv[2] || 'netok';

const STUB = path.join(os.tmpdir(), 'nz-license-stub-' + process.pid + Date.now());
fs.mkdirSync(STUB, { recursive: true });
const electronPath = path.join(STUB, 'electron.js');
fs.writeFileSync(electronPath, `
'use strict';
const dir = ${JSON.stringify(path.join(STUB, 'data'))};
module.exports = {
  app: { isReady: () => true, getPath: () => dir, getVersion: () => '1.6.2', on: () => {}, whenReady: () => Promise.resolve() },
  ipcMain: { handle: () => {}, removeHandler: () => {} },
  BrowserWindow: { getAllWindows: () => [] },
  Notification: class { static isSupported() { return false; } },
  safeStorage: { isEncryptionAvailable: () => false },
  net: { fetch: async () => { throw Object.assign(new Error('net blocked'), { code: 'ECONNRESET' }); } }
};
`);
const orig = Module._resolveFilename;
Module._resolveFilename = function (req, parent, ...rest) {
  if (req === 'electron') return electronPath;
  return orig.call(this, req, parent, ...rest);
};

const BODY = mode === 'mismatch'
  ? JSON.stringify({ valid: false, error: 'این سریال روی دستگاه دیگری فعال است.', code: 'DEVICE_MISMATCH' })
  : JSON.stringify({ valid: true, type: 'free', expires_at: null, traffic_used: 1024, traffic_total: 1073741824 });
function fakeExchange(opt, cb) {
  const res = new EventEmitter();
  res.headers = {}; res.resume = () => {}; res.setEncoding = () => {};
  const lenient = !!(opt && opt.rejectUnauthorized === false);
  let ok = false;
  if (mode === 'netok' || mode === 'netfail') ok = !lenient;
  if (mode === 'tlsfail' || mode === 'mismatch') ok = lenient;
  res.statusCode = ok ? 200 : 500;
  if (mode === 'down') {
    // شبیه‌سازی قطع کامل شبکه
    const req = { on: (ev, fn) => { if (ev === 'error') process.nextTick(() => fn(Object.assign(new Error('offline'), { code: 'ENOTFOUND' }))); }, write: () => {}, end: () => {}, destroy: () => {}, setTimeout: () => {} };
    return req;
  }
  process.nextTick(() => { if (cb) cb(res); res.emit('data', ok ? BODY : 'err'); res.emit('end'); });
  return { on: () => {}, write: () => {}, end: () => {}, destroy: () => {}, setTimeout: () => {} };
}
https.get = function (url, opt, cb) {
  if (typeof opt === 'function') { cb = opt; opt = {}; }
  return fakeExchange(opt, cb);
};
https.request = function (opt, cb) {
  if (typeof opt === 'function') { cb = opt; opt = {}; }
  return fakeExchange(opt, cb);
};

(async () => {
  const store = require(path.join(ROOT, 'core', 'store.js'));
  const c = store.load();
  c.license = Object.assign({}, c.license, { serial: ['NG','TEST','DEMO','0000'].join('-'), machineId: 'a'.repeat(32), activated: true });
  store.save(c);

  const lic = require(path.join(ROOT, 'core', 'license.js'));
  const st = await lic.getStatus(true);
  let bad = 0;
  const say = (ok, m) => { if (!ok) { fs.writeSync(2, 'FAIL: ' + m + '\n'); bad++; } };

  if (mode === 'down') {
    say(!st.active || st.offline, 'expected offline/inactive when all transports fail, got active=' + st.active);
    say(!!(lic.netState && lic.netState.error), 'expected a network error message');
  } else if (mode === 'mismatch') {
    // سرور پاسخ ۲۰۰ با valid=false می‌دهد؛ پیام باید به‌درستی منتقل شود
    say(st.active === false, 'expected inactive on device mismatch');
    say(/دستگاه دیگری|دستگاه دیگر/.test(String(st.reason || '')), 'expected device mismatch reason, got: ' + st.reason);
  } else {
    say(st.active === true, 'expected active=true, got ' + JSON.stringify(st).slice(0, 160));
    say(!st.offline, 'expected live status (not offline cache)');
  }
  if (bad) process.exit(1);
  fs.writeSync(1, 'license ' + mode + ': OK (' + (lic.netState && lic.netState.method) + ')\n');
  process.exit(0);
})().catch(e => { fs.writeSync(2, 'ERR ' + ((e && e.stack) || e) + '\n'); process.exit(1); });
