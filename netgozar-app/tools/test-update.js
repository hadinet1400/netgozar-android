'use strict';
/**
 * tools/test-update.js — آزمون مسیر به‌روزرسانی بدون Electron
 *
 * بررسی می‌کند core/update.js نسخه را از app-config.php می‌خواند،
 * نسخهٔ جدید را تشخیص می‌دهد و اگر روش اول شکست خورد با روش دوم (net) دوباره تلاش می‌کند.
 */
const fs = require('fs');
const os = require('os');
const path = require('path');
const Module = require('module');
const https = require('https');
const { EventEmitter } = require('events');

const ROOT = path.resolve(__dirname, '..');
const mode = process.argv[2] || 'primary';

const stubDir = path.join(os.tmpdir(), 'nz-update-stub');
fs.mkdirSync(stubDir, { recursive: true });
const electronPath = path.join(stubDir, 'electron.js');
const opts = mode === 'primary' ? 'async () => { throw new Error("net disabled"); }' : mode === 'netonly'
  ? `async () => ({ ok: true, status: 200, text: async () => JSON.stringify({ latest: { version: '9.9.9', url: 'https://netgozar.top/download/x.exe', sha256: 'a'.repeat(64), notes: 'notes' } }) })`
  : 'async () => { throw new Error("net disabled"); }';
fs.writeFileSync(electronPath, `
'use strict';
const dir = ${JSON.stringify(path.join(os.tmpdir(), 'nz-update-data-' + process.pid + '-' + Date.now()))};
module.exports = {
  app: { isReady: () => true, getPath: () => dir, on: () => {}, whenReady: () => Promise.resolve(), getVersion: () => '1.5.8' },
  ipcMain: { handle: () => {}, removeHandler: () => {} },
  BrowserWindow: { getAllWindows: () => [] },
  Notification: class { static isSupported() { return false; } },
  safeStorage: { isEncryptionAvailable: () => false },
  shell: { showItemInFolder: () => {}, openPath: () => {} },
  net: { fetch: ${opts} },
  dialog: { showSaveDialog: async () => ({ canceled: true }), showOpenDialog: async () => ({ canceled: true }) }
};
`);

const origResolve = Module._resolveFilename;
Module._resolveFilename = function (req, parent, ...rest) {
  if (req === 'electron') return electronPath;
  return origResolve.call(this, req, parent, ...rest);
};

// https تقلبی: در حالت httpsonly پاسخ می‌دهد، در حالت down نه
https.get = function (url, o, cb) {
  if (typeof o === 'function') cb = o;
  const res = new EventEmitter();
  res.headers = {}; res.resume = () => {}; res.setEncoding = () => {};
  const up = mode === 'primary' || mode === 'httpsonly';
  res.statusCode = up ? 200 : 500;
  const body = up ? JSON.stringify({ latest: { version: '9.9.9', url: 'https://netgozar.top/download/x.exe', sha256: 'b'.repeat(64), notes: 'notes' } }) : 'err';
  process.nextTick(() => { if (cb) cb(res); res.emit('data', body); res.emit('end'); });
  return { on: () => {}, destroy: () => {}, setTimeout: () => {} };
};

(async () => {
  const up = require(path.join(ROOT, 'core', 'update.js'));
  const st = await up.checkUpdate(null, true);
  let bad = 0;
  const say = (ok, msg) => { if (!ok) { fs.writeSync(2, 'FAIL: ' + msg + '\n'); bad++; } };

  if (mode === 'down') {
    say(st.phase === 'error', 'expected error phase, got ' + st.phase);
    say(!!st.error, 'expected an error message');
  } else {
    say(st.phase === 'available', 'expected available, got ' + st.phase + ' / ' + (st.error || ''));
    say(st.latest === '9.9.9', 'expected latest 9.9.9, got ' + st.latest);
    say(/^[a-f0-9]{64}$/i.test(st.sha256 || ''), 'expected sha256');
  }
  if (bad) process.exit(1);
  fs.writeSync(1, 'update ' + mode + ': OK\n');
  process.exit(0);
})().catch(e => { fs.writeSync(2, 'ERR ' + ((e && e.stack) || e) + '\n'); process.exit(1); });
