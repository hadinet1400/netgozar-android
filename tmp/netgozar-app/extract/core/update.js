// core/update.js — به‌روزرسانی درون‌برنامه‌ای
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const https = require('https');
const http = require('http');
const cp = require('child_process');
const { shell } = require('electron');
const logger = require('./logger');
const store = require('./store');

const UPDATE_BASE = 'https://s300.movieq.top/soft/';
const DEFAULT_MANIFEST = UPDATE_BASE + 'latest.json';
const APP_VERSION = (() => { try { return require('../package.json').version; } catch { return '1.3.0'; } })();
const IS_PORTABLE = !!process.env.PORTABLE_EXECUTABLE_DIR || process.argv.includes('--portable') || fs.existsSync(path.join(process.env.PORTABLE_EXECUTABLE_DIR || path.dirname(process.execPath), 'portable.txt'));

let updateAbort = false;
const state = { phase: 'idle', checking: false, downloading: false, available: false, current: APP_VERSION, latest: null, url: null, notes: '', size: null, sha256: null, silent: true, percent: 0, received: 0, total: 0, speed: 0, downloadedPath: null, error: null, skipped: false };

function pushState(sendFn) { sendFn('update:state', { ...state }); }
function cmpVer(a, b) { const pa = String(a || 0).split('.').map(Number), pb = String(b || 0).split('.').map(Number); for (let i = 0; i < Math.max(pa.length, pb.length); i++) { const d = (pa[i] || 0) - (pb[i] || 0); if (d) return d > 0 ? 1 : -1; } return 0; }

async function fetchText(url, timeout = 15000) {
  const { net: enet } = require('electron');
  const ac = new AbortController(); const t = setTimeout(() => ac.abort(), timeout);
  try { const r = await enet.fetch(url, { signal: ac.signal, headers: { 'User-Agent': 'NetGozar/' + APP_VERSION, 'Cache-Control': 'no-cache' } }); if (!r.ok) throw new Error('HTTP ' + r.status); return (await r.text()).trim(); } finally { clearTimeout(t); }
}

async function checkUpdate(sendFn, silent = false) {
  if (state.checking) return { ...state };
  state.checking = true; state.error = null; state.phase = 'checking'; pushState(sendFn);
  try {
    const c = store.load(); let man = null;
    for (const u of [DEFAULT_MANIFEST]) {
      try { const j = JSON.parse(await fetchText(u + (u.includes('?') ? '&' : '?') + 't=' + Date.now())); if (j?.version) { man = j; break; } } catch {}
    }
    
    if (!man) throw new Error('اطلاعات به‌روزرسانی در دسترس نیست.');
    if (!/^https:\/\//i.test(String(man.url || DEFAULT_MANIFEST)) || !/^[a-f0-9]{64}$/i.test(String(man.sha256 || ''))) throw new Error('manifest بدون https/هش معتبر رد شد');
    state.latest = man.version; state.url = man.url || `${UPDATE_BASE}netgozar${man.version}.exe`;
    state.notes = man.notes || ''; state.size = man.size || null; state.sha256 = String(man.sha256 || '').toLowerCase(); state.silent = man.silent !== false;
    state.available = cmpVer(man.version, APP_VERSION) > 0;
    state.skipped = c.skippedVersion === man.version;
    state.phase = state.available ? 'available' : 'uptodate';
    if (state.available && !state.skipped) {
      logger.log('success', 'نسخه جدید: ' + man.version);
      if (c.updateAutoDownload && !state.downloadedPath) setTimeout(() => downloadUpdate(sendFn, true).catch(() => {}), 2000);
    }
  } catch (e) { state.error = e.message; state.phase = 'error'; if (!silent) logger.log('error', e.message); }
  finally { state.checking = false; pushState(sendFn); }
  return { ...state };
}

function httpDownload(url, dest, onProgress, redirects = 0) {
  return new Promise((res, rej) => {
    if (redirects > 5) return rej(new Error('ریدایرکت زیاد'));
    if (!url.startsWith('https://')) return rej(new Error('فقط https مجاز است'));
    const mod = https;
    let done = false, out = null;
    const fail = e => { if (done) return; done = true; try { out?.destroy(); } catch {} rej(e); };
    const req = mod.get(url, { headers: { 'User-Agent': 'NetGozar/' + APP_VERSION } }, r => {
      if ([301, 302, 303, 307, 308].includes(r.statusCode) && r.headers.location) { r.resume(); return httpDownload(new URL(r.headers.location, url).toString(), dest, onProgress, redirects + 1).then(v => { if (!done) { done = true; res(v); } }, fail); }
      if (r.statusCode !== 200) { r.resume(); return fail(new Error('HTTP ' + r.statusCode)); }
      const total = parseInt(r.headers['content-length'] || '0', 10) || 0;
      out = fs.createWriteStream(dest); const hash = crypto.createHash('sha256'); let received = 0; const t0 = Date.now();
      r.on('data', ch => { if (updateAbort) { try { req.destroy(); } catch {} return fail(new Error('دانلود لغو شد.')); } received += ch.length; hash.update(ch); const s = (Date.now() - t0) / 1000; onProgress({ received, total, percent: total ? Math.min(100, received / total * 100) : 0, speed: s > 0 ? received / s : 0 }); });
      r.on('error', fail); out.on('error', fail);
      out.on('finish', () => out.close(() => { if (!done) { done = true; res({ size: received, sha256: hash.digest('hex') }); } }));
      r.pipe(out);
    });
    req.setTimeout(120000, () => { try { req.destroy(); } catch {} fail(new Error('زمان دانلود تمام شد.')); });
    req.on('error', fail);
  });
}

async function downloadUpdate(sendFn, background = false) {
  if (state.downloading) throw new Error('دانلود در جریان است.');
  if (!state.url) await checkUpdate(sendFn, true);
  if (!state.url) throw new Error('لینک دانلود مشخص نیست.');
  state.downloading = true; state.phase = 'downloading'; state.error = null; state.percent = 0; updateAbort = false; pushState(sendFn);
  const dir = path.join(store.UD(), 'updates'); fs.mkdirSync(dir, { recursive: true });
  const dest = path.join(dir, `netgozar-${state.latest || 'new'}${IS_PORTABLE ? '-portable' : ''}.exe`);
  try {
    try { fs.rmSync(dest, { force: true }); } catch {}
    logger.log('info', background ? 'دانلود خودکار آپدیت…' : 'دانلود آپدیت…');
    const r = await httpDownload(state.url, dest, p => { state.received = p.received; state.total = p.total; state.percent = Math.round(p.percent * 10) / 10; state.speed = p.speed; pushState(sendFn); });
    if (r.size < 1e6) { try { fs.rmSync(dest, { force: true }); } catch {} throw new Error('فایل معتبر نیست.'); }
    if (!state.sha256 || r.sha256 !== state.sha256) { try { fs.rmSync(dest, { force: true }); } catch {} throw new Error('هش فایل مطابقت ندارد.'); }
    state.downloadedPath = dest; state.phase = 'ready'; state.percent = 100;
    logger.log('success', 'آپدیت آماده نصب است.');
    return { ...state };
  } catch (e) { state.phase = 'error'; state.error = e.message; logger.log('error', 'دانلود آپدیت: ' + e.message); throw e; }
  finally { state.downloading = false; pushState(sendFn); }
}

async function installUpdate() {
  const f = state.downloadedPath;
  if (!f || !fs.existsSync(f)) throw new Error('اول دانلود کن.');
  if (IS_PORTABLE) { shell.showItemInFolder(f); throw new Error('نسخه پرتابل: فایل دانلودشده را دستی جایگزین کن.'); }
  require('electron').app.isQuiting = true;
  // Stop xray and cleanup handled by main.js before-quit
  try { cp.spawn(f, state.silent ? ['/S', '--force-run'] : [], { detached: true, stdio: 'ignore' }).unref(); }
  catch (e) { shell.showItemInFolder(f); throw new Error('اجرای نصب‌کننده ناموفق: ' + e.message); }
  setTimeout(() => require('electron').app.quit(), 700);
  return true;
}

function getState() { return { ...state }; }
function cancelDownload() { updateAbort = true; }
function skipVersion(sendFn) { const c = store.load(); c.skippedVersion = state.latest || ''; store.save(c); state.skipped = true; pushState(sendFn); }
function openFolder() { if (state.downloadedPath && fs.existsSync(state.downloadedPath)) shell.showItemInFolder(state.downloadedPath); else { const d = path.join(store.UD(), 'updates'); fs.mkdirSync(d, { recursive: true }); shell.openPath(d); } }

module.exports = { checkUpdate, downloadUpdate, installUpdate, getState, cancelDownload, skipVersion, openFolder, APP_VERSION, IS_PORTABLE };