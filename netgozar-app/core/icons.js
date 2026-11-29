// core/icons.js — آیکون‌ها + جستجو و اعتبارسنجی هسته Xray
const path = require('path');
const fs = require('fs');
const os = require('os');
const cp = require('child_process');
const { app, nativeImage } = require('electron');
const logger = require('./logger');
const store = require('./store');

/* ================= مسیرهای پایه ================= */
const PORTABLE_ENV = process.env.PORTABLE_EXECUTABLE_DIR || null;
const EXE_DIR = PORTABLE_ENV || path.dirname(process.execPath);
const RES_DIR = process.resourcesPath || path.join(EXE_DIR, 'resources');
const APP_DIR = app.getAppPath();
const IS_PACKAGED = app.isPackaged;

/* ================= آیکون‌ها ================= */
let iconsEnsured = false;
const iconCache = new Map();

const ICON_DIRS = () => [
  path.join(__dirname, '..', 'assets'),
  path.join(__dirname, '..', 'renderer', 'assets'),
  path.join(__dirname, '..', 'build'),
  path.join(__dirname, '..', 'tools'),
  path.join(store.UD(), 'icons')
];

function ensureIcons() {
  if (iconsEnsured) return;
  iconsEnsured = true;
  const need = ['icon.png', 'icon.ico', 'logo.png', 'tray.png', 'tray16.png'];
  const missing = need.filter(n => !ICON_DIRS().some(d => fs.existsSync(path.join(d, n))));
  if (!missing.length) return;
  try {
    const gen = require('../tools/make-icons');
    if (gen && typeof gen.generateIcons === 'function') {
      gen.generateIcons(path.join(store.UD(), 'icons'));
      iconCache.clear();
      logger.log('info', 'آیکون‌های پیش‌فرض ساخته شد.');
    }
  } catch (e) {
    logger.log('warn', 'ساخت آیکون پیش‌فرض ناموفق: ' + e.message);
  }
}

function iconFile(name) {
  if (iconCache.has(name)) return iconCache.get(name);
  const search = () => {
    for (const d of ICON_DIRS()) {
      try { const p = path.join(d, name); if (fs.existsSync(p)) return p; } catch {}
    }
    return null;
  };
  let f = search();
  if (!f) { ensureIcons(); f = search(); }
  iconCache.set(name, f);
  return f;
}

function trayImage() {
  const p = iconFile('tray16.png') || iconFile('tray.png') || iconFile('icon.png');
  if (p) {
    try {
      const i = nativeImage.createFromPath(p);
      if (!i.isEmpty()) return i.resize({ width: 16, height: 16 });
    } catch {}
  }
  return nativeImage.createFromDataURL(
    'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg=='
  ).resize({ width: 16, height: 16 });
}

function windowIcon() { return iconFile('icon.ico') || iconFile('icon.png') || undefined; }
function logoUrl() {
  const p = iconFile('logo.png') || iconFile('icon.png');
  if (!p) return null;
  try { return require('url').pathToFileURL(p).href; } catch { return null; }
}
function clearIconCache() { iconCache.clear(); iconsEnsured = false; }

/* ================= هسته Xray ================= */
const CORE_NAME = 'xray.exe';
const CORE_MARKERS = ['geoip.dat', 'geosite.dat'];
const MIN_CORE_SIZE = 1000000; // بایت — xray واقعی چند مگابایت است

let coreSearchBusy = false;
let coreSearchCancel = false;
let coreLastFound = null;
let coreVersionCache = null;
let coreVersionAt = 0;

/* ---- helpers ---- */
function inAsar(p) { return /\.asar([\\/]|$)/i.test(String(p || '')); }

function isTempPath(p) {
  const s = String(p || '').toLowerCase();
  if (/[\\/](temp|tmp)([\\/]|$)/.test(s)) return true;
  try { return s.startsWith(String(os.tmpdir()).toLowerCase()); } catch { return false; }
}

function realExe(p) {
  try {
    if (!p) return false;
    if (!/xray\.exe$/i.test(String(p))) return false;
    if (inAsar(p)) return false;
    const st = fs.statSync(p);
    return st.isFile() && st.size > MIN_CORE_SIZE;
  } catch { return false; }
}

function coreAssets(dir) {
  try { return CORE_MARKERS.filter(f => fs.existsSync(path.join(dir, f))); } catch { return []; }
}

function runCmd(cmd, args, timeout = 12000) {
  return new Promise(res => {
    let out = '', err = '', child;
    try { child = cp.spawn(cmd, args, { windowsHide: true, shell: false }); }
    catch (e) { return res({ code: -1, stdout: '', stderr: e.message }); }
    const t = setTimeout(() => { try { child.kill(); } catch {} }, timeout);
    child.stdout?.on('data', d => out += d);
    child.stderr?.on('data', d => err += d);
    child.on('close', code => { clearTimeout(t); res({ code, stdout: out, stderr: err }); });
    child.on('error', e => { clearTimeout(t); res({ code: -1, stdout: out, stderr: e.message }); });
  });
}

/* ---- candidate paths ---- */
function coreCandidates() {
  const c = store.load();
  const home = os.homedir();
  const list = [
    c.corePath,
    c.coreDir ? path.join(c.coreDir, CORE_NAME) : null,
    path.join(store.UD(), 'core', CORE_NAME),
    path.join(EXE_DIR, 'xray', CORE_NAME),
    path.join(EXE_DIR, CORE_NAME),
    path.join(EXE_DIR, 'core', CORE_NAME),
    path.join(RES_DIR, 'xray', CORE_NAME),
    path.join(RES_DIR, 'core', CORE_NAME),
    path.join(RES_DIR, CORE_NAME),
    IS_PACKAGED ? null : path.join(APP_DIR, 'vendor', 'xray', CORE_NAME),
    IS_PACKAGED ? null : path.join(APP_DIR, 'xray', CORE_NAME),
    IS_PACKAGED ? null : path.join(APP_DIR, 'core', CORE_NAME),
    path.join(process.env.ProgramFiles || 'C:\\Program Files', 'NetGozar', 'xray', CORE_NAME),
    path.join(process.env['ProgramFiles(x86)'] || 'C:\\Program Files (x86)', 'NetGozar', 'xray', CORE_NAME),
    path.join(process.env.LOCALAPPDATA || '', 'Programs', 'NetGozar', 'xray', CORE_NAME),
    path.join(process.env.LOCALAPPDATA || '', 'NetGozar', 'core', CORE_NAME),
    'C:\\xray\\xray.exe',
    'C:\\NetGozar\\xray\\xray.exe'
  ];
  const seen = new Set(), out = [];
  for (const p of list) {
    if (!p) continue;
    let full;
    try { full = path.resolve(String(p)); } catch { continue; }
    const key = full.toLowerCase();
    if (seen.has(key)) continue;
    seen.add(key);
    if (realExe(full)) out.push(full);
  }
  return out;
}

function scoreCore(p) {
  let s = 0;
  const dir = path.dirname(p), low = String(p).toLowerCase();
  const a = coreAssets(dir).length;
  if (a === 2) s += 60; else if (a === 1) s += 25;
  try { if (low.startsWith(store.UD().toLowerCase())) s += 40; } catch {}
  if (low.startsWith(EXE_DIR.toLowerCase()) && !isTempPath(p)) s += 35;
  if (low.includes('netgozar')) s += 15;
  if (isTempPath(p)) s -= 50;
  try { s += Math.min(15, Math.round(fs.statSync(p).size / 1e6)); } catch {}
  return s;
}

/* ---- verify by running ---- */
async function verifyCore(p) {
  if (!p) return { ok: false, reason: 'مسیر خالی است' };
  if (inAsar(p)) return { ok: false, reason: 'داخل app.asar است و قابل اجرا نیست' };
  if (!realExe(p)) return { ok: false, reason: 'فایل xray.exe معتبر نیست' };
  const r = await runCmd(p, ['version'], 10000);
  const combined = String(r.stdout || '') + String(r.stderr || '');
  if (r.code !== 0 || !/xray/i.test(combined)) {
    return { ok: false, reason: 'اجرا نشد یا خروجی نسخه نداد' };
  }
  return { ok: true, version: combined.trim().split('\n')[0].trim() };
}

/* ---- resolve current core ---- */
function coreDir() {
  const c = store.load();
  if (c.corePath && realExe(c.corePath)) return path.dirname(c.corePath);
  const found = coreCandidates();
  if (found.length) return path.dirname(found.sort((a, b) => scoreCore(b) - scoreCore(a))[0]);
  return path.join(store.UD(), 'core');
}

function coreExe() {
  const c = store.load();
  if (c.corePath && realExe(c.corePath)) return c.corePath;
  const found = coreCandidates();
  if (found.length) {
    const best = found.sort((a, b) => scoreCore(b) - scoreCore(a))[0];
    try {
      c.corePath = best;
      c.coreDir = path.dirname(best);
      store.save(c);
      coreVersionCache = null;
    } catch {}
    return best;
  }
  return path.join(store.UD(), 'core', CORE_NAME);
}

async function setCorePath(p, silent = false) {
  const full = path.resolve(String(p || '').trim().replace(/^"|"$/g, ''));
  if (!full) throw new Error('مسیر خالی است.');
  if (inAsar(full)) throw new Error('این مسیر داخل app.asar است و ویندوز نمی‌تواند آن را اجرا کند. یک فایل واقعی روی دیسک انتخاب کن.');
  if (!fs.existsSync(full)) throw new Error('فایل وجود ندارد: ' + full);
  if (fs.statSync(full).isDirectory()) throw new Error('پوشه انتخاب شده؛ خود فایل xray.exe را انتخاب کن.');
  const v = await verifyCore(full);
  if (!v.ok) throw new Error('این فایل Xray معتبر نیست — ' + v.reason);
  const c = store.load();
  c.corePath = full;
  c.coreDir = path.dirname(full);
  store.save(c);
  coreVersionCache = null;
  const miss = CORE_MARKERS.filter(f => !fs.existsSync(path.join(path.dirname(full), f)));
  if (miss.length) logger.log('warn', 'فایل‌های همراه پیدا نشد: ' + miss.join(', ') + ' — مسیریابی هوشمند محدود می‌شود.');
  if (!silent) logger.log('success', 'مسیر هسته تنظیم شد: ' + full + ' (' + v.version + ')');
  logger.send('connection:changed', { coreReady: true });
  return { path: full, version: v.version, assets: coreAssets(path.dirname(full)) };
}

async function coreVersion() {
  if (coreVersionCache && Date.now() - coreVersionAt < 60000) return coreVersionCache;
  const p = coreExe();
  if (!realExe(p)) return null;
  const v = await verifyCore(p);
  coreVersionCache = v.ok ? v.version : null;
  coreVersionAt = Date.now();
  return coreVersionCache;
}

/* ================= جستجوی کل سیستم ================= */
const SKIP_BASE = new Set([
  'windows', '$recycle.bin', 'system volume information', 'node_modules', '.git',
  'winsxs', 'assembly', 'installer', 'softwaredistribution', 'packages',
  'cache', 'caches', 'pip', 'npm-cache', 'yarn', 'pnpm-store', 'msocache',
  'perflogs', 'recovery', 'config.msi', 'microsoft.net', 'windowsapps'
]);

function isSkipPath(low) {
  const base = path.basename(low);
  if (base.startsWith('$')) return true;
  if (SKIP_BASE.has(base)) return true;
  if (/[\\/](temp|tmp)([\\/]|$)/.test(low)) return true;
  if (/[\\/]appdata[\\/]local[\\/](temp|packages)([\\/]|$)/.test(low)) return true;
  return false;
}

function driveRoots() {
  const out = [];
  for (let i = 65; i <= 90; i++) {
    const r = String.fromCharCode(i) + ':\\';
    try { if (fs.existsSync(r)) out.push(r); } catch {}
  }
  return out.length ? out : ['C:\\'];
}

async function walkCoreAsync(root, hits, skip, onTick) {
  const stack = [{ d: root, depth: 0 }];
  let steps = 0;
  while (stack.length && !coreSearchCancel && hits.length < 60) {
    const { d, depth } = stack.pop();
    if (depth > 8) continue;
    const low = d.toLowerCase();
    if (inAsar(d) || skip.has(low) || isSkipPath(low)) continue;
    let entries;
    try { entries = fs.readdirSync(d, { withFileTypes: true }); } catch { continue; }
    for (const e of entries) {
      if (coreSearchCancel) break;
      const p = path.join(d, e.name);
      try {
        if (e.isFile()) {
          if (/^xray\.exe$/i.test(e.name) && realExe(p) && !hits.includes(p)) hits.push(p);
        } else if (e.isDirectory() && !e.isSymbolicLink()) {
          stack.push({ d: p, depth: depth + 1 });
        }
      } catch {}
    }
    if (++steps % 120 === 0) {
      if (onTick) onTick(d, hits.length);
      await new Promise(r => setImmediate(r));
    }
  }
}

async function searchCore(sendFn) {
  const send = typeof sendFn === 'function' ? sendFn : logger.send;
  if (coreSearchBusy) throw new Error('جستجو در حال اجراست.');
  coreSearchBusy = true;
  coreSearchCancel = false;
  const skip = new Set((store.load().coreSkipDirs || []).map(p => String(p).toLowerCase()));
  const hits = [];
  send('core:search', { type: 'start' });
  logger.log('info', 'جستجوی خودکار هسته Xray روی کل سیستم…');
  try {
    // ۱) مسیرهای شناخته‌شده
    for (const p of coreCandidates()) if (!hits.includes(p)) hits.push(p);
    send('core:search', { type: 'phase', text: 'بررسی مسیرهای شناخته‌شده…', found: hits.length });

    // ۲) پوشه‌های مهم کاربر
    const home = os.homedir();
    const priority = [
      store.UD(), EXE_DIR,
        path.join(process.env.LOCALAPPDATA || '', 'Programs'),
      process.env.ProgramFiles || '', process.env['ProgramFiles(x86)'] || ''
    ].filter(Boolean);
    for (const d of priority) {
      if (coreSearchCancel) break;
      await walkCoreAsync(d, hits, skip, (cur, n) =>
        send('core:search', { type: 'phase', text: 'جستجو در ' + cur, found: n }));
    }

    // ۳) همه درایوها
    if (!coreSearchCancel) {
      for (const root of driveRoots()) {
        if (coreSearchCancel) break;
        send('core:search', { type: 'phase', text: 'جستجو در درایو ' + root, found: hits.length });
        await walkCoreAsync(root, hits, skip, (cur, n) =>
          send('core:search', { type: 'phase', text: 'جستجو در ' + cur, found: n }));
      }
    }

    // اعتبارسنجی + رتبه‌بندی
    const uniq = [...new Set(hits.map(p => path.resolve(p)))];
    const valid = [];
    for (let i = 0; i < uniq.length; i++) {
      if (coreSearchCancel) break;
      send('core:search', { type: 'verify', index: i + 1, total: uniq.length, path: uniq[i] });
      const v = await verifyCore(uniq[i]);
      if (v.ok) valid.push({
        path: uniq[i], version: v.version,
        assets: coreAssets(path.dirname(uniq[i])),
        score: scoreCore(uniq[i]), temp: isTempPath(uniq[i])
      });
    }
    valid.sort((a, b) => b.score - a.score);
    coreLastFound = valid;

    if (valid.length) {
      await setCorePath(valid[0].path, true);
      logger.log('success', `هسته پیدا و تنظیم شد: ${valid[0].path} (${valid[0].version})`);
    } else {
      logger.log('warn', 'هیچ فایل xray.exe معتبری روی سیستم پیدا نشد.');
    }
    send('core:search', { type: 'done', cancelled: coreSearchCancel, results: valid, selected: valid[0]?.path || null });
    return { results: valid, selected: valid[0]?.path || null };
  } finally {
    coreSearchBusy = false;
    send('core:search', { type: 'idle' });
  }
}

function cancelCoreSearch() { coreSearchCancel = true; return true; }
function lastResults() { return coreLastFound || []; }
function isSearching() { return coreSearchBusy; }

module.exports = {
  /* icons */
  ensureIcons, iconFile, trayImage, windowIcon, logoUrl, clearIconCache, ICON_DIRS,
  /* core */
  CORE_NAME, CORE_MARKERS, EXE_DIR, RES_DIR, IS_PACKAGED,
  inAsar, isTempPath, realExe, coreAssets, coreCandidates, scoreCore,
  verifyCore, coreDir, coreExe, setCorePath, coreVersion,
  searchCore, cancelCoreSearch, coreSearchCancel: cancelCoreSearch,
  lastResults, isSearching, driveRoots
};