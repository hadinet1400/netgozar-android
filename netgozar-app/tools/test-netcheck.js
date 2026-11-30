'use strict';
/**
 * tools/test-netcheck.js — آزمون تست مرحله‌به‌مرحلهٔ اتصال
 *
 * حالت‌ها:
 *   ok       → همهٔ مراحل سالم
 *   dnsfail  → DNS جواب نمی‌دهد (اولین شکست باید DNS باشد)
 *   tcpfail  → DNS سالم، پورت ۴۴۳ بسته
 *   tlsfail  → گواهی خراب، ولی مسیر جایگزین کار می‌کند
 *   httpfail → همه سالم، سرویس خطا می‌دهد
 */
const fs = require('fs');
const os = require('os');
const path = require('path');
const Module = require('module');
const dns = require('dns');
const net = require('net');
const tls = require('tls');
const https = require('https');
const { EventEmitter } = require('events');

const ROOT = path.resolve(__dirname, '..');
const mode = process.argv[2] || 'ok';

const STUB = path.join(os.tmpdir(), 'nz-netcheck-stub-' + process.pid + Date.now());
fs.mkdirSync(STUB, { recursive: true });
const electronPath = path.join(STUB, 'electron.js');
fs.writeFileSync(electronPath, `module.exports = { app:{ getPath:()=>${JSON.stringify(STUB)}, getVersion:()=>'1.6.3', isReady:()=>true, on:()=>{}, whenReady:()=>Promise.resolve() }, safeStorage:{isEncryptionAvailable:()=>false}, ipcMain:{handle:()=>{}}, BrowserWindow:{getAllWindows:()=>[]}, Notification:class{static isSupported(){return false}} };`);
const orig = Module._resolveFilename;
Module._resolveFilename = function (req, parent, ...rest) {
  if (req === 'electron') return electronPath;
  return orig.call(this, req, parent, ...rest);
};

// dns
dns.lookup = function (host, opt, cb) {
  if (typeof opt === 'function') { cb = opt; }
  if (mode === 'dnsfail') return process.nextTick(() => cb(Object.assign(new Error('nx'), { code: 'ENOTFOUND' })));
  process.nextTick(() => cb(null, [{ address: '203.0.113.10', family: 4 }]));
};
// tcp
const realConnect = net.connect;
net.connect = function (o, cb) {
  if (mode === 'tcpfail') {
    const s = new EventEmitter();
    s.setTimeout = (ms, fn) => process.nextTick(fn);
    s.destroy = () => {}; s.end = () => {};
    return s;
  }
  const s = new EventEmitter();
  s.setTimeout = () => {}; s.destroy = () => {}; s.end = () => {};
  process.nextTick(() => cb && cb());
  return s;
};
// tls
tls.connect = function (o, cb) {
  const s = new EventEmitter();
  s.getPeerCertificate = () => ({ subject: { CN: 'netgozar.top' }, issuer: { CN: 'Test CA' }, valid_to: new Date(Date.now() + 86400000 * 60).toUTCString() });
  s.end = () => {}; s.destroy = () => {};
  if (mode === 'tlsfail') { process.nextTick(() => s.emit('error', Object.assign(new Error('unable to verify'), { code: 'UNABLE_TO_VERIFY_LEAF_SIGNATURE' }))); return s; }
  process.nextTick(() => cb && cb());
  return s;
};
// https.get
https.get = function (url, opt, cb) {
  if (typeof opt === 'function') { cb = opt; opt = {}; }
  const res = new EventEmitter();
  res.setEncoding = () => {};
  const lenient = opt && opt.rejectUnauthorized === false;
  let status = 200, body = JSON.stringify({ app: 'NetGozar', status: 'ok' });
  if (mode === 'httpfail') { status = 503; body = 'down'; }
  if (mode === 'tlsfail' && !lenient) { /* نباید به اینجا برسد */ status = 200; }
  res.statusCode = status;
  process.nextTick(() => { if (cb) cb(res); res.emit('data', body); res.emit('end'); });
  return { on: () => {}, destroy: () => {} };
};

(async () => {
  const nc = require(path.join(ROOT, 'core', 'netcheck.js'));
  const rep = await nc.run('https://netgozar.top/netgozar-api');
  const ids = rep.steps.map(s => s.id + ':' + s.status);
  let bad = 0;
  const say = (ok, m) => { if (!ok) { fs.writeSync(2, 'FAIL: ' + m + '\n'); bad++; } };

  if (mode === 'ok') {
    say(rep.ok === true, 'expected ok report');
    say(/dns:ok/.test(ids.join(' ')) && /tls:ok/.test(ids.join(' ')) && /http:ok/.test(ids.join(' ')), 'expected dns/tls/http ok — got ' + ids.join(','));
  } else if (mode === 'dnsfail') {
    say(!rep.ok, 'expected not ok');
    say(/dns:fail/.test(ids.join(' ')), 'expected dns fail — got ' + ids.join(','));
    say(/پیدا کردن آدرس سایت/.test(rep.firstFail), 'firstFail should be DNS — got ' + rep.firstFail);
  } else if (mode === 'tcpfail') {
    say(/dns:ok/.test(ids.join(' ')) && /tcp:fail/.test(ids.join(' ')), 'expected tcp fail after dns ok — got ' + ids.join(','));
  } else if (mode === 'tlsfail') {
    say(/tls:fail/.test(ids.join(' ')), 'expected tls fail — got ' + ids.join(','));
    say(/tls-lenient:ok/.test(ids.join(' ')), 'expected lenient fallback ok — got ' + ids.join(','));
    say(rep.ok === true, 'expected final ok through fallback');
  } else if (mode === 'httpfail') {
    say(!rep.ok, 'expected not ok');
    say(/http:fail/.test(ids.join(' ')), 'expected http fail — got ' + ids.join(','));
  }
  // چیزی که کاربر می‌بیند نباید آدرس سرویس، IP یا مشخصات گواهی داشته باشد
  const uiJson = JSON.stringify(nc.uiSteps(rep));
  const leaks = [];
  if (/\b(?:\d{1,3}\.){3}\d{1,3}\b/.test(uiJson)) leaks.push('IP');
  if (/https?:\/\//.test(uiJson)) leaks.push('URL');
  if (/[A-Z]{2,}-?\d|CA\b|صادرکننده/.test(uiJson)) leaks.push('issuer');
  if (leaks.length) { fs.writeSync(2, 'FAIL: technical detail leaked to UI: ' + leaks.join(', ') + '\n' + uiJson + '\n'); bad++; }
  if (bad) process.exit(1);
  fs.writeSync(1, 'netcheck ' + mode + ': OK [' + ids.join(' ') + ']\n');
  process.exit(0);
})().catch(e => { fs.writeSync(2, 'ERR ' + ((e && e.stack) || e) + '\n'); process.exit(1); });
