'use strict';
const fs = require('fs');
const path = require('path');
const https = require('https');
const http = require('http');
const crypto = require('crypto');
const { app, shell } = require('electron');

const settings = require('./settings');
let base = settings.DEFAULT_API;
let emit = () => {};
let log = () => {};
let st = { phase: 'idle', current: '', latest: '', percent: 0, speed: 0, downloading: false, error: '', notes: '', url: '', file: '', sha256: '' };
let cancel = false, busy = false, timer = null;

function setBase(b) { if (b) base = String(b).replace(/\/+$/, ''); }
function setEmitter(f) { if (typeof f === 'function') emit = f; }
function setLogger(f) { if (typeof f === 'function') log = f; }
function push() { try { emit('update:state', state()); } catch (e) {} }
function state() { return Object.assign({}, st, { current: st.current || app.getVersion() }); }

function cmp(a, b) {
  const pa = String(a || '0').replace(/^v/, '').split('.').map(n => parseInt(n) || 0);
  const pb = String(b || '0').replace(/^v/, '').split('.').map(n => parseInt(n) || 0);
  for (let i = 0; i < Math.max(pa.length, pb.length); i++) {
    const x = pa[i] || 0, y = pb[i] || 0;
    if (x > y) return 1; if (x < y) return -1;
  }
  return 0;
}
function get(url, opts, cb, hops) {
  if (!/^https:\/\//i.test(String(url))) return cb(new Error('فقط https مجاز است'));
  if ((hops || 0) > 4) return cb(new Error('ریدایرکت زیاد'));
  hops = hops || 0;
  if (hops > 5) return cb(new Error('ریدایرکت زیاد'));
  let u; try { u = new URL(url); } catch (e) { return cb(new Error('آدرس نامعتبر')); }
  const mod = u.protocol === 'https:' ? https : http;
  const req = mod.get(url, { headers: opts.headers || { 'User-Agent': 'NetGozar-Updater' }, timeout: opts.timeout || 20000 }, res => {
    if (res.statusCode >= 300 && res.statusCode < 400 && res.headers.location) {
      res.resume();
      let n; try { n = new URL(res.headers.location, url).toString(); } catch (e) { return cb(new Error('ریدایرکت نامعتبر')); }
      return get(n, opts, cb, hops + 1);
    }
    cb(null, res, req);
  });
  req.on('timeout', () => req.destroy(new Error('timeout')));
  req.on('error', e => cb(e));
  return req;
}
function json(url) {
  return new Promise(res => {
    get(url, { headers: { 'User-Agent': 'NetGozar-Updater', Accept: 'application/json' }, timeout: 15000 }, (e, r) => {
      if (e || !r || r.statusCode !== 200) { if (r) r.resume(); return res(null); }
      let b = '', n = 0; r.setEncoding('utf8');
      r.on('data', d => { n += d.length; if (n > 4e6) { r.destroy(); return res(null); } b += d; });
      r.on('end', () => { try { res(JSON.parse(b)); } catch (x) { res(null); } });
    });
  });
}
async function manifest() {
  let d = await json(settings.api('app-config.php') + '?_ts=' + Date.now());
  let l = d && d.latest ? d.latest : null;
  if (!l || !l.version) {
    const root = base.replace(/\/api$/, '');
    d = await json(root + '/latest.json?_ts=' + Date.now());
    if (d && (d.version || d.latest)) l = d.latest || d;
  }
  if (!l || !l.version) return null;
  return {
    version: String(l.version).replace(/^v/, ''),
    url: l.url || l.download || l.win || '',
    notes: l.notes || l.changelog || '',
    sha256: l.sha256 || '',
    size: Number(l.size) || 0,
    mandatory: !!l.mandatory
  };
}
async function check() {
  if (busy) return state();
  st.phase = 'checking'; st.error = ''; st.current = app.getVersion(); push();
  const m = await manifest();
  if (!m) { st.phase = 'error'; st.error = 'اطلاعات نسخه از سایت دریافت نشد'; push(); return state(); }
  st.latest = m.version; st.notes = m.notes; st.url = m.url; st.sha256 = m.sha256;
  if (cmp(m.version, app.getVersion()) > 0 && m.url) {
    st.phase = 'available';
    log('info', 'نسخهٔ جدید موجود است: ' + m.version);
  } else {
    st.phase = 'uptodate';
  }
  push();
  return state();
}
function dir() {
  const d = path.join(app.getPath('userData'), 'updates');
  try { fs.mkdirSync(d, { recursive: true }); } catch (e) {}
  return d;
}
async function download() {
  if (busy) return state();
  if (!st.url) { await check(); if (!st.url) { st.phase = 'error'; st.error = 'لینک دانلود موجود نیست'; push(); return state(); } }
  busy = true; cancel = false;
  st.phase = 'downloading'; st.downloading = true; st.percent = 0; st.speed = 0; st.error = ''; push();
  const name = require('path').basename((st.url.split('/').pop() || 'NetGozar-Setup.exe').split('?')[0]).replace(/[^A-Za-z0-9._-]/g, '_') || 'NetGozar-Setup.exe';
  const dest = path.join(dir(), name);
  const tmp = dest + '.part';
  try {
    await new Promise((res, rej) => {
      get(st.url, { headers: { 'User-Agent': 'NetGozar-Updater' }, timeout: 300000 }, (e, r, req) => {
        if (e) return rej(e);
        if (r.statusCode !== 200) { r.resume(); return rej(new Error('HTTP ' + r.statusCode)); }
        const total = Number(r.headers['content-length']) || st.size || 0;
        let got = 0, lastGot = 0, lastT = Date.now();
        const out = fs.createWriteStream(tmp);
        const fail = err => { try { out.destroy(); } catch (x) {} try { fs.unlinkSync(tmp); } catch (x) {} rej(err); };
        r.on('data', d => {
          if (cancel) { try { req.destroy(); } catch (x) {} return fail(new Error('لغو شد')); }
          got += d.length;
          if (got > 400 * 1024 * 1024) { try { req.destroy(); } catch (x) {} return fail(new Error('فایل بزرگ‌تر از حد مجاز')); }
          const now = Date.now();
          if (now - lastT >= 500) {
            st.speed = Math.round((got - lastGot) / ((now - lastT) / 1000));
            lastGot = got; lastT = now;
            st.percent = total ? Math.round(got / total * 100) : 0;
            push();
          }
        });
        r.on('error', fail);
        out.on('error', fail);
        out.on('finish', () => out.close(() => { st.percent = 100; push(); res(); }));
        r.pipe(out);
      });
    });
    if (!/^[a-f0-9]{64}$/i.test(String(st.sha256 || ''))) { try { fs.unlinkSync(tmp); } catch (e) {} throw new Error('هش معتبر در manifest نیست'); }
    {
      const h = crypto.createHash('sha256');
      await new Promise((res, rej) => {
        const s = fs.createReadStream(tmp);
        s.on('data', d => h.update(d)); s.on('end', res); s.on('error', rej);
      });
      if (h.digest('hex').toLowerCase() !== String(st.sha256).toLowerCase()) {
        try { fs.unlinkSync(tmp); } catch (e) {}
        throw new Error('SHA256 مطابقت ندارد');
      }
    }
    const head = Buffer.alloc(2);
    const fd = fs.openSync(tmp, 'r'); fs.readSync(fd, head, 0, 2, 0); fs.closeSync(fd);
    if (head.toString('ascii') !== 'MZ') { try { fs.unlinkSync(tmp); } catch (e) {} throw new Error('فایل نصبی معتبر نیست'); }
    try { if (fs.existsSync(dest)) fs.unlinkSync(dest); } catch (e) {}
    fs.renameSync(tmp, dest);
    st.file = dest; st.downloading = false; st.phase = 'ready'; st.speed = 0;
    log('success', 'نسخهٔ ' + st.latest + ' دانلود شد');
    push();
  } catch (e) {
    st.downloading = false;
    st.phase = cancel ? 'available' : 'error';
    st.error = cancel ? '' : String(e.message || e);
    if (!cancel) log('warn', 'دانلود نسخه: ' + st.error);
    push();
  } finally { busy = false; cancel = false; }
  return state();
}
function install() {
  if (!st.file || !fs.existsSync(st.file)) return { ok: false, error: 'فایل نصبی موجود نیست' };
  try {
    const { spawn } = require('child_process');
    spawn(st.file, ['/S'], { detached: true, stdio: 'ignore', windowsHide: false }).unref();
    log('info', 'نصب نسخهٔ جدید آغاز شد');
    return { ok: true };
  } catch (e) {
    try { shell.openPath(st.file); return { ok: true }; } catch (x) { return { ok: false, error: e.message }; }
  }
}
function cancelDownload() { cancel = true; return { ok: true }; }
function skip() { st.phase = 'idle'; st.error = ''; push(); return { ok: true }; }
function openFolder() { try { shell.openPath(dir()); } catch (e) {} return { ok: true }; }
function start(autoCheck, everyMs) {
  if (timer) clearInterval(timer);
  const run = () => { if (autoCheck !== false) check().catch(() => {}); };
  setTimeout(run, 12000);
  timer = setInterval(run, everyMs || 6 * 60 * 60 * 1000);
}
function stop() { if (timer) { clearInterval(timer); timer = null; } }

module.exports = { setBase, setEmitter, setLogger, state, check, download, install, cancelDownload, skip, openFolder, start, stop, manifest };