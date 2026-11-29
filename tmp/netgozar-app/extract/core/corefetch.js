'use strict';
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const https = require('https');
const http = require('http');
const { app, ipcMain } = require('electron');

const DEFAULT_API = 'https://netgozar.top/api';
const CHECK_EVERY = 6 * 60 * 60 * 1000;
const MAX_BYTES = 200 * 1024 * 1024;

let store = null, logger = null, xray = null, icons = null;
try { const c = require('./index'); store = c.store; logger = c.logger; xray = c.xray; icons = c.icons; } catch (e) {}
if (!store) { try { store = require('./store'); } catch (e) {} }
if (!logger) { try { logger = require('./logger'); } catch (e) {} }
if (!xray) { try { xray = require('./xray'); } catch (e) {} }
if (!icons) { try { icons = require('./icons'); } catch (e) {} }

let busy = false, timer = null;
let last = { at: 0, ok: false, phase: 'idle', percent: 0, message: 'بررسی نشده' };

function log(l, m) { try { if (logger && logger.log) logger.log(l, String(m)); } catch (e) {} }
function send(type, data) {
  try { if (logger && logger.send) logger.send('core:remote', Object.assign({ type: type }, data || {})); } catch (e) {}
}
function cfg() { try { return (store && store.load ? store.load() : {}) || {}; } catch (e) { return {}; } }
function saveCfg(p) { try { const c = cfg(); Object.assign(c, p); store.save(c); } catch (e) {} }

function apiBase() {
  let b = String(DEFAULT_API);
  while (b.length && b.charAt(b.length - 1) === '/') b = b.slice(0, -1);
  return b;
}

function sha256File(p) {
  return new Promise(function (res, rej) {
    try {
      const h = crypto.createHash('sha256'), s = fs.createReadStream(p);
      s.on('data', function (d) { h.update(d); });
      s.on('end', function () { res(h.digest('hex')); });
      s.on('error', rej);
    } catch (e) { rej(e); }
  });
}

function localCorePath() {
  try { if (icons && typeof icons.coreExe === 'function') { const p = icons.coreExe(); if (p) return p; } } catch (e) {}
  const c = cfg();
  if (c.corePath) return c.corePath;
  let ud; try { ud = app.getPath('userData'); } catch (e) { ud = process.cwd(); }
  const cands = [
    path.join(ud, 'core', 'xray.exe'),
    path.join(ud, 'xray', 'xray.exe'),
    path.join(process.resourcesPath || '', 'xray', 'xray.exe'),
    path.join(process.resourcesPath || '', 'core', 'xray.exe'),
    path.join(path.dirname(process.execPath), 'xray.exe'),
    path.join(path.dirname(process.execPath), 'core', 'xray.exe')
  ];
  for (let i = 0; i < cands.length; i++) { try { if (fs.existsSync(cands[i])) return cands[i]; } catch (e) {} }
  return path.join(ud, 'core', 'xray.exe');
}

function reqGet(url, opts, cb) {
  let u;
  try { u = new URL(url); } catch (e) { return cb(new Error('آدرس نامعتبر')); }
  if (u.protocol !== 'https:') return cb(new Error('فقط https مجاز است'));
  if ((opts.hops || 0) > 4) return cb(new Error('ریدایرکت زیاد'));
  const mod = https;
  const r = mod.get(url, { headers: opts.headers || {}, timeout: opts.timeout || 20000 }, function (res) {
    if (res.statusCode >= 300 && res.statusCode < 400 && res.headers.location) {
      res.resume();
      let next;
      try { next = new URL(res.headers.location, url).toString(); } catch (e) { return cb(new Error('ریدایرکت نامعتبر')); }
      return reqGet(next, Object.assign({}, opts, { hops: (opts.hops || 0) + 1 }), cb);
    }
    cb(null, res);
  });
  r.on('timeout', function () { r.destroy(new Error('timeout')); });
  r.on('error', function (e) { cb(e); });
  return r;
}

function fetchJson(url) {
  return new Promise(function (res, rej) {
    reqGet(url, { headers: { 'User-Agent': 'NetGozar-CoreFetch', Accept: 'application/json' }, timeout: 20000 }, function (err, r) {
      if (err) return rej(err);
      if (r.statusCode !== 200) { r.resume(); return rej(new Error('HTTP ' + r.statusCode)); }
      let b = '', n = 0;
      r.setEncoding('utf8');
      r.on('data', function (d) { n += d.length; if (n > 4e6) { r.destroy(); return rej(new Error('پاسخ بزرگ')); } b += d; });
      r.on('end', function () { try { res(JSON.parse(b)); } catch (e) { rej(e); } });
      r.on('error', rej);
    });
  });
}

function download(url, dest, onProgress) {
  return new Promise(function (res, rej) {
    reqGet(url, { headers: { 'User-Agent': 'NetGozar-CoreFetch' }, timeout: 180000 }, function (err, r) {
      if (err) return rej(err);
      if (r.statusCode !== 200) { r.resume(); return rej(new Error('HTTP ' + r.statusCode)); }
      const total = Number(r.headers['content-length']) || 0;
      if (total > MAX_BYTES) { r.resume(); return rej(new Error('فایل بیش از حد بزرگ')); }
      let got = 0, failed = false;
      const out = fs.createWriteStream(dest);
      const fail = function (e) {
        if (failed) return; failed = true;
        try { out.destroy(); } catch (x) {}
        try { fs.unlinkSync(dest); } catch (x) {}
        rej(e);
      };
      r.on('data', function (d) {
        got += d.length;
        if (got > MAX_BYTES) { r.destroy(); return fail(new Error('فایل بیش از حد بزرگ')); }
        if (onProgress) onProgress(got, total);
      });
      r.on('error', fail);
      out.on('error', fail);
      out.on('finish', function () { out.close(function () { if (!failed) res(got); }); });
      r.pipe(out);
    });
  });
}

async function remoteManifest() {
  const d = await fetchJson(apiBase() + '/routes/app-config.php?_ts=' + Date.now());
  return d && d.core ? d.core : null;
}

async function install(m, target) {
  fs.mkdirSync(path.dirname(target), { recursive: true });
  const tmp = target + '.download';
  log('info', 'دانلود هسته ' + (m.version || ''));
  send('downloading', { percent: 0 });
  await download(m.url, tmp, function (got, total) {
    const pct = total > 0 ? Math.round(got / total * 100) : 0;
    last.percent = pct;
    send('downloading', { percent: pct, got: got, total: total });
  });
  send('verify', {});
  const sha = await sha256File(tmp);
  if (!/^[a-f0-9]{64}$/i.test(String(m.sha256 || '')) || sha.toLowerCase() !== String(m.sha256).toLowerCase()) {
    try { fs.unlinkSync(tmp); } catch (e) {}
    throw new Error('SHA256 نامعتبر یا مطابقت ندارد');
  }
  const fd = fs.openSync(tmp, 'r');
  const head = Buffer.alloc(2);
  fs.readSync(fd, head, 0, 2, 0);
  fs.closeSync(fd);
  if (head.toString('ascii') !== 'MZ') {
    try { fs.unlinkSync(tmp); } catch (e) {}
    throw new Error('فایل PE معتبر نیست');
  }
  let wasConnected = false, activeServer = null;
  try { if (xray && xray.getStatus) { const st = xray.getStatus(); wasConnected = !!st.connected; activeServer = st.server || null; } } catch (e) {}
  if (wasConnected && xray && xray.stopXray) { try { await xray.stopXray(logger && logger.send); } catch (e) {} }
  const bak = target + '.bak';
  try { if (fs.existsSync(target)) fs.copyFileSync(target, bak); } catch (e) {}
  try {
    try { fs.renameSync(tmp, target); }
    catch (e) { fs.copyFileSync(tmp, target); fs.unlinkSync(tmp); }
  } catch (e) {
    try { if (fs.existsSync(bak)) fs.copyFileSync(bak, target); } catch (x) {}
    throw new Error('جایگزینی ناموفق: ' + e.message);
  }
  saveCfg({ corePath: target, coreVersion: m.version || '', coreSha256: sha });
  log('success', 'هسته به‌روز شد: ' + (m.version || sha.slice(0, 12)));
  if (wasConnected && activeServer && xray && xray.startXray) {
    try { await xray.startXray(activeServer, logger && logger.send); } catch (e) {}
  }
}

async function check(force) {
  if (busy) return last;
  busy = true;
  last.phase = 'check';
  send('check', {});
  try {
    const m = await remoteManifest();
    if (m && m.url && !/^[a-f0-9]{64}$/i.test(String(m.sha256 || ''))) throw new Error('manifest بدون هش معتبر رد شد');
    if (!m || m.enabled === false || !m.url) {
      last = { at: Date.now(), ok: true, phase: 'idle', percent: 0, message: 'هسته‌ای روی سرور تعیین نشده' };
      send('idle', { last: last });
      return last;
    }
    const target = localCorePath();
    let need = true, localSha = '';
    if (fs.existsSync(target)) {
      try { localSha = await sha256File(target); need = m.sha256 ? localSha.toLowerCase() !== String(m.sha256).toLowerCase() : false; }
      catch (e) { need = true; }
    }
    if (!need) {
      last = { at: Date.now(), ok: true, phase: 'uptodate', percent: 100, message: 'هسته به‌روز است', version: m.version, sha256: localSha };
      send('uptodate', { last: last });
      return last;
    }
    if (!force && m.auto === false && fs.existsSync(target)) {
      last = { at: Date.now(), ok: true, phase: 'available', percent: 0, message: 'نسخهٔ جدید موجود است', available: m };
      send('available', { manifest: m });
      return last;
    }
    await install(m, target);
    last = { at: Date.now(), ok: true, phase: 'installed', percent: 100, message: 'هسته نصب شد', version: m.version, sha256: m.sha256 };
    send('installed', { last: last });
    return last;
  } catch (e) {
    last = { at: Date.now(), ok: false, phase: 'error', percent: 0, message: e.message };
    log('warn', 'بررسی هسته: ' + e.message);
    send('error', { message: e.message });
    return last;
  } finally { busy = false; }
}

function start() {
  try {
    ipcMain.handle('core:remoteStatus', function () { return last; });
    ipcMain.handle('core:remoteManifest', function () { return remoteManifest(); });
    ipcMain.handle('core:remoteCheck', function (_e, f) { return check(!!f); });
  } catch (e) {}
  const run = function () { setTimeout(function () { check(false).catch(function () {}); }, 2500); };
  try { if (app.isReady()) run(); else app.whenReady().then(run); } catch (e) { run(); }
  if (timer) clearInterval(timer);
  timer = setInterval(function () { check(false).catch(function () {}); }, CHECK_EVERY);
}
function stop() { if (timer) { clearInterval(timer); timer = null; } }
function state() { return last; }

module.exports = {
  start: start, stop: stop, state: state, check: check,
  remoteManifest: remoteManifest, localCorePath: localCorePath
};

if (require.main !== module) { try { start(); } catch (e) {} }