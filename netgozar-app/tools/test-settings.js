'use strict';
/**
 * tools/test-settings.js — آزمون یکسان‌سازی آدرس API
 * مطمئن می‌شود آدرس‌های قدیمی (`/api`) خودکار به مسیر درست برگردند.
 */
const fs = require('fs');
const os = require('os');
const path = require('path');
const Module = require('module');
const ROOT = path.resolve(__dirname, '..');
const STUB = path.join(os.tmpdir(), 'nz-settings-stub-' + process.pid + Date.now());
fs.mkdirSync(STUB, { recursive: true });
const ep = path.join(STUB, 'electron.js');
fs.writeFileSync(ep, `module.exports = { app:{ getPath:()=>${JSON.stringify(STUB)}, getVersion:()=>'1.6.3', isReady:()=>true, on:()=>{}, whenReady:()=>Promise.resolve() }, safeStorage:{isEncryptionAvailable:()=>false}, dialog:{} };`);
const orig = Module._resolveFilename;
Module._resolveFilename = function (req, parent, ...rest) { if (req === 'electron') return ep; return orig.call(this, req, parent, ...rest); };
const st = require(path.join(ROOT, 'core', 'settings.js'));
const cases = [
  ['https://netgozar.top/api', 'https://netgozar.top/netgozar-api'],
  ['https://netgozar.top/api/', 'https://netgozar.top/netgozar-api'],
  ['https://netgozar.top/netgozar-api', 'https://netgozar.top/netgozar-api'],
  ['https://netgozar.top', 'https://netgozar.top/netgozar-api'],
  ['https://example.com/netgozar-api', 'https://example.com/netgozar-api'],
  ['', st.DEFAULT_API],
  ['not a url', st.DEFAULT_API]
];
let bad = 0;
for (const [inp, want] of cases) {
  const got = st.normalizeBase(inp);
  if (got !== want) { fs.writeSync(2, 'FAIL: ' + JSON.stringify(inp) + ' → ' + got + ' (expected ' + want + ')\n'); bad++; }
}
if (bad) process.exit(1);
fs.writeSync(1, 'settings normalizeBase: OK (' + cases.length + ' cases)\n');
