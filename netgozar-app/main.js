'use strict';
const path = require('path');
const fs = require('fs');
const os = require('os');
const net = require('net');
const dgram = require('dgram');
const dnsMod = require('dns');
const https = require('https');
const http = require('http');
const crypto = require('crypto');
const { app, BrowserWindow, ipcMain, shell, Tray, Menu, MenuItem, nativeImage, globalShortcut, session, dialog, safeStorage } = require('electron');

app.commandLine.appendSwitch('disable-background-timer-throttling');
app.commandLine.appendSwitch('disable-renderer-backgrounding');
app.commandLine.appendSwitch('disable-backgrounding-occluded-windows');
app.commandLine.appendSwitch('disable-features', 'CalculateNativeWinOcclusion,SpareRendererForSitePerProcess');
if (process.platform === 'win32') app.setAppUserModelId('top.netgozar.app');

const ROOT = __dirname;
const RENDERER = path.join(ROOT, 'renderer', 'index.html');
const ICON = (() => {
  for (const p of [path.join(ROOT, 'assets', 'icon.ico'), path.join(ROOT, 'assets', 'icon.png'), path.join(ROOT, 'build', 'icon.ico')]) {
    try { if (fs.existsSync(p)) return p; } catch (e) {}
  }
  return undefined;
})();
if (!app.requestSingleInstanceLock()) { app.quit(); process.exit(0); }

let win = null, tray = null, quitting = false, shown = false;
const pending = [], loadErrors = [];
const registered = new Set();
const ALLOWED_HOSTS = ['netgozar.top', 'www.netgozar.top', 'ble.ir', 't.me', 'telegram.me', 'github.com',
  'objects.githubusercontent.com', 'release-assets.githubusercontent.com', 'ip-api.com',
  'cloudflare-dns.com', 'dns.google', 'dns.quad9.net', 'dns.adguard.com', 'doh.opendns.com', 'doh.cleanbrowsing.org'];


/* ===== SECURITY: config whitelist / sender check / lock gate ===== */
const PROTECTED_KEYS = new Set(['corePath', 'coreDir', 'apiBase', 'api', 'updateManifestUrl', 'appLock', 'license', 'serial',
  'requireLicense', 'coreSha256', 'coreVersion', 'telemetry', 'dnsProviders', 'lockFails', 'lockUntil', 'lockAuto', 'lockIdleMs']);
function sanitizeCfg(p) {
  const out = {};
  if (!p || typeof p !== 'object') return out;
  Object.keys(p).forEach(k => { if (!PROTECTED_KEYS.has(k) && k !== '__proto__' && k !== 'constructor' && k !== 'prototype') out[k] = p[k]; });
  return out;
}
function isAppSender(e) {
  try {
    const f = e && e.senderFrame; if (!f) return false;
    return win && !win.isDestroyed() && e.sender === win.webContents && new URL(f.url).protocol === 'file:';
  } catch (x) { return false; }
}
const LOCK_OPEN = /^(lock:|app:info$|app:assets$|app:quit$|app:ipcReport$|config:get$|settings:get$)/;
function isLocked() { try { const l = M.lock && M.lock.status && M.lock.status(); return !!(l && l.enabled && !l.unlocked); } catch (e) { return true; } }
const IP_RE = /^(\d{1,3}\.){3}\d{1,3}$/;
const HOST_RE = /^[A-Za-z0-9]([A-Za-z0-9.\-]{0,251}[A-Za-z0-9])?$/;
function okIp(s) { return IP_RE.test(String(s || '')) && String(s).split('.').every(n => Number(n) <= 255); }
function okHost(s) { return okIp(s) || HOST_RE.test(String(s || '')); }
function isPrivateHost(h) {
  h = String(h || '').toLowerCase();
  if (h === 'localhost' || h.endsWith('.local') || h.endsWith('.internal') || h === '::1' || h === '[::1]') return true;
  if (okIp(h)) { const [a, b] = h.split('.').map(Number);
    return a === 10 || a === 127 || a === 0 || (a === 169 && b === 254) || (a === 172 && b >= 16 && b <= 31) || (a === 192 && b === 168); }
  return false;
}

const origHandle = ipcMain.handle.bind(ipcMain);
ipcMain.handle = function (ch, fn) {
  try { if (registered.has(ch)) ipcMain.removeHandler(ch); } catch (e) {}
  registered.add(ch);
  return origHandle(ch, function (e, ...a) {
    if (!isAppSender(e)) return { ok: false, error: 'denied' };
    if (!LOCK_OPEN.test(ch) && isLocked()) return { ok: false, error: 'locked' };
    return fn.call(this, e, ...a);
  });
};
function handle(ch, fn) {
  try {
    ipcMain.handle(ch, async (_e, ...a) => {
      try { return await fn(...a); }
      catch (err) {
        const raw = (err && err.message) || String(err);
        try { log('warn', ch + ': ' + raw); } catch (e) {}
        return { ok: false, error: mt(raw) || mt('عملیات ناموفق بود') };
      }
    });
  } catch (e) { loadErrors.push({ module: 'ipc:' + ch, error: e.message }); }
}
function handleVal(ch, fn, errVal) {
  try {
    ipcMain.handle(ch, async (_e, ...a) => {
      try { const r = await fn(...a); return r === undefined ? errVal : r; }
      catch (e) { return errVal; }
    });
  } catch (e) { loadErrors.push({ module: 'ipc:' + ch, error: e.message }); }
}
function load(rel) { try { return require(rel); } catch (e) { loadErrors.push({ module: rel, error: String((e && e.message) || e) }); return null; } }
const core = load('./core') || {};
let mt = (x) => x;
try { const im = require('./core/i18n-main'); mt = im.t; } catch (e) {}
const M = {};
['logger', 'store', 'icons', 'firewall', 'dns', 'network', 'rules', 'serial', 'gaming', 'xray',
 'subscriptions', 'doctor', 'update', 'license', 'cloudsub', 'brand', 'extras', 'telemetry',
 'corefetch', 'lock', 'usage', 'settings', 'notices', 'orders'].forEach(n => { M[n] = core[n] || load('./core/' + n); });

function log(l, m) { try { if (M.logger && M.logger.log) M.logger.log(l, String(m)); } catch (e) {} }
function cfg() { try { return (M.store && M.store.load ? M.store.load() : {}) || {}; } catch (e) { return {}; } }
function saveCfg(p) { try { const c = cfg(); Object.assign(c, p); M.store.save(c); return true; } catch (e) { return false; } }
function saveCfgUser(p) { return saveCfg(sanitizeCfg(p)); }
function emit(ch, payload) {
  try {
    if (win && !win.isDestroyed() && win.webContents) {
      if (!shown) { pending.push([ch, payload]); return; }
      win.webContents.send(ch, payload);
    }
  } catch (e) {}
}
function flush() { while (pending.length) { const [c, p] = pending.shift(); try { if (win && !win.isDestroyed()) win.webContents.send(c, p); } catch (e) {} } }
function runCmd(file, args, timeout) {
  return new Promise(res => {
    try {
      const { execFile } = require('child_process');
      execFile(file, args, { windowsHide: true, timeout: timeout || 15000, encoding: 'utf8' },
        (err, so, se) => res({ ok: !err, out: String(so || ''), err: String(se || (err && err.message) || '') }));
    } catch (e) { res({ ok: false, out: '', err: e.message }); }
  });
}
function fbVal(f) { return typeof f === 'function' ? f() : f; }
function callMod(name, methods, args, fallback) {
  const mod = M[name];
  if (mod) for (const m of methods) if (typeof mod[m] === 'function') {
    try { return Promise.resolve(mod[m].apply(mod, args || [])).catch(() => fbVal(fallback)); }
    catch (e) { return Promise.resolve(fbVal(fallback)); }
  }
  return Promise.resolve(fbVal(fallback));
}
function isEncrypted() {
  try {
    if (M.store) {
      if (typeof M.store.isEncrypted === 'function') return !!M.store.isEncrypted();
      if (M.store.encrypted === true || M.store.useEncryption === true) return true;
    }
  } catch (e) {}
  try { if (safeStorage && safeStorage.isEncryptionAvailable()) return true; } catch (e) {}
  return false;
}

/* ================= پینگ سرور — همیشه عدد ================= */
function tcpPing(host, port, timeout) {
  return new Promise(resolve => {
    if (!host) return resolve(null);
    port = parseInt(port) || 443;
    const t0 = process.hrtime.bigint();
    let done = false;
    const sock = new net.Socket();
    const fin = v => { if (!done) { done = true; clearTimeout(tm); try { sock.destroy(); } catch (e) {} resolve(v); } };
    const tm = setTimeout(() => fin(null), timeout || 3000);
    sock.once('connect', () => fin(Math.round(Number(process.hrtime.bigint() - t0) / 1e6)));
    sock.once('timeout', () => fin(null));
    sock.once('error', () => fin(null));
    try { sock.setNoDelay(true); sock.connect(port, host); } catch (e) { fin(null); }
  });
}
function httpPing(host, port, timeout) {
  return new Promise(resolve => {
    if (!host) return resolve(null);
    const mod = Number(port) === 443 ? https : http;
    const t0 = process.hrtime.bigint();
    let done = false;
    const fin = v => { if (!done) { done = true; clearTimeout(tm); resolve(v); } };
    const tm = setTimeout(() => fin(null), timeout || 3000);
    try {
      const req = mod.request({ host, port: Number(port) || 80, path: '/', method: 'HEAD',
        timeout: timeout || 3000, rejectUnauthorized: false, headers: { 'User-Agent': 'NetGozar' } }, res => {
        res.resume(); fin(Math.round(Number(process.hrtime.bigint() - t0) / 1e6));
      });
      req.on('timeout', () => { req.destroy(); fin(null); });
      req.on('error', () => fin(null));
      req.end();
    } catch (e) { fin(null); }
  });
}
function parseLinkHP(link) {
  try {
    link = String(link || '').trim();
    if (link.indexOf('vmess://') === 0) {
      const j = JSON.parse(Buffer.from(link.slice(8), 'base64').toString('utf8'));
      return { host: j.add || '', port: Number(j.port) || 443 };
    }
    if (/^(vless|trojan|ss):\/\//.test(link)) { const u = new URL(link); return { host: u.hostname, port: Number(u.port) || 443 }; }
    const m = link.match(/^([A-Za-z0-9.\-]+)(?::(\d+))?/);
    if (m) return { host: m[1], port: Number(m[2]) || 443 };
  } catch (e) {}
  return { host: '', port: 443 };
}
function hostPort(s) {
  if (!s) return { host: '', port: 443 };
  if (typeof s === 'string') return parseLinkHP(s);
  const h = s.address || s.host || s.server || s.ip || '';
  const p = Number(s.port) || 443;
  if (h) return { host: h, port: p };
  if (s.raw) { const t = parseLinkHP(s.raw); if (t.host) return t; }
  if (s.link) { const t = parseLinkHP(s.link); if (t.host) return t; }
  return { host: '', port: 443 };
}
const ipCache = new Map();
function resolveHost(host) {
  return new Promise(res => {
    if (!host) return res('');
    if (/^\d{1,3}(\.\d{1,3}){3}$/.test(host)) return res(host);
    const c = ipCache.get(host);
    if (c && Date.now() - c.at < 300000) return res(c.ip);
    try {
      dnsMod.lookup(host, { all: false }, (e, a) => {
        if (!e && a && a.address) { ipCache.set(host, { ip: a.address, at: Date.now() }); res(a.address); }
        else res('');
      });
    } catch (e) { res(''); }
  });
}
function warmResolve(h) { if (h) resolveHost(h).catch(() => {}); }
function minOf(a) { const v = a.filter(x => x != null && Number.isFinite(x)); return v.length ? Math.min.apply(null, v) : null; }
async function multiPing(srv) {
  const hp = hostPort(srv);
  if (!hp.host || !okHost(hp.host) || hp.port < 1 || hp.port > 65535) return null;
  const ip = await resolveHost(hp.host);
  const target = ip || hp.host;
  const s = [];
  s.push(await tcpPing(target, hp.port, 2600));
  s.push(await tcpPing(target, hp.port, 2600));
  let best = minOf(s);
  if (best != null) return best;
  if (ip && ip !== hp.host) { best = minOf([await tcpPing(hp.host, hp.port, 2600)]); if (best != null) return best; }
  best = minOf([await httpPing(target, hp.port, 3000)]);
  if (best != null) return best;
  for (const p of [443, 80, 2053, 2083, 2087, 2096, 8080, 8443]) {
    if (p === hp.port) continue;
    const r = await tcpPing(target, p, 1500);
    if (r != null) return r;
  }
  best = minOf([await httpPing(target, 80, 2500)]);
  return best != null ? best : null;
}
async function pingMany(list, conc, onEach) {
  const q = (list || []).slice(), out = {};
  await Promise.all(Array.from({ length: Math.max(1, conc || 8) }, async () => {
    while (q.length) {
      const s = q.shift(); if (!s) continue;
      const ms = await multiPing(s);
      out[s.id] = ms;
      if (onEach) { try { onEach(s, ms); } catch (e) {} }
    }
  }));
  return out;
}

/* ================= پینگ DNS — {latency, method} ================= */
async function _noop() {}
function dnsQueryBuf(domain) {
  const parts = String(domain || 'example.com').split('.');
  let qn = Buffer.alloc(0);
  parts.forEach(p => { if (p) qn = Buffer.concat([qn, Buffer.from([p.length]), Buffer.from(p, 'ascii')]); });
  qn = Buffer.concat([qn, Buffer.from([0])]);
  const head = Buffer.from([0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00]);
  return Buffer.concat([head, qn, Buffer.from([0x00, 0x01, 0x00, 0x01])]);
}
function udpDns(ip, timeout, domain) {
  return new Promise(resolve => {
    let sock; try { sock = dgram.createSocket('udp4'); } catch (e) { return resolve(null); }
    const t0 = process.hrtime.bigint();
    let done = false;
    const fin = v => { if (!done) { done = true; clearTimeout(tm); try { sock.close(); } catch (e) {} resolve(v); } };
    const tm = setTimeout(() => fin(null), timeout || 1800);
    sock.once('message', () => fin(Math.round(Number(process.hrtime.bigint() - t0) / 1e6)));
    sock.once('error', () => fin(null));
    const q = dnsQueryBuf(domain || 'example.com');
    try { sock.send(q, 0, q.length, 53, ip, err => { if (err) fin(null); }); } catch (e) { fin(null); }
  });
}
const DOH = {
  '1.1.1.1': 'cloudflare-dns.com', '1.0.0.1': 'cloudflare-dns.com', '1.1.1.2': 'cloudflare-dns.com',
  '1.0.0.2': 'cloudflare-dns.com', '1.1.1.3': 'cloudflare-dns.com', '1.0.0.3': 'cloudflare-dns.com',
  '8.8.8.8': 'dns.google', '8.8.4.4': 'dns.google', '9.9.9.9': 'dns.quad9.net', '149.112.112.112': 'dns.quad9.net',
  '94.140.14.14': 'dns.adguard.com', '94.140.15.15': 'dns.adguard.com', '94.140.14.15': 'dns.adguard.com',
  '94.140.15.16': 'dns.adguard.com', '208.67.222.222': 'doh.opendns.com', '208.67.220.220': 'doh.opendns.com',
  '185.228.168.9': 'doh.cleanbrowsing.org', '185.228.169.9': 'doh.cleanbrowsing.org'
};
function dohPing(ip, timeout) {
  const host = DOH[String(ip).trim()];
  if (!host) return Promise.resolve(null);
  return new Promise(resolve => {
    const t0 = process.hrtime.bigint();
    let done = false;
    const fin = v => { if (!done) { done = true; clearTimeout(tm); resolve(v); } };
    const tm = setTimeout(() => fin(null), timeout || 2500);
    const req = https.get('https://' + host + '/dns-query?name=example.com&type=A',
      { headers: { accept: 'application/dns-json', 'User-Agent': 'NetGozar' }, timeout: timeout || 2500 }, res => {
        res.resume(); fin(Math.round(Number(process.hrtime.bigint() - t0) / 1e6));
      });
    req.on('timeout', () => { req.destroy(); fin(null); });
    req.on('error', () => fin(null));
  });
}
const DNS_FAIL = { latency: null, method: null, jitter: null, loss: 100 };
async function multiDnsPing(ip) {
  ip = String(ip || '').trim();
  if (!ip) return Object.assign({}, DNS_FAIL);
  const s = [];
  const a = await udpDns(ip, 2000, 'example.com'); if (a != null) s.push(a);
  const b = await udpDns(ip, 1800, 'google.com'); if (b != null) s.push(b);
  if (s.length) {
    let j = 0; if (s.length > 1) j = Math.abs(s[0] - s[1]);
    return { latency: Math.round(s.reduce((x, y) => x + y, 0) / s.length), method: 'udp', jitter: j, loss: 0 };
  }
  let ms = await tcpPing(ip, 53, 1800);
  if (ms != null) return { latency: ms, method: 'tcp', jitter: 0, loss: 0 };
  ms = await dohPing(ip, 3000);
  if (ms != null) return { latency: ms, method: 'doh', jitter: 0, loss: 0 };
  ms = await tcpPing(ip, 443, 1800);
  if (ms != null) return { latency: ms, method: 'https', jitter: 0, loss: 0 };
  ms = await tcpPing(ip, 853, 1800);
  if (ms != null) return { latency: ms, method: 'dot', jitter: 0, loss: 0 };
  return Object.assign({}, DNS_FAIL);
}

/* ================= کارت شبکه + DNS ================= */
let adapterCache = { at: 0, list: [] };
async function listAdapters(force) {
  if (!force && adapterCache.list.length && Date.now() - adapterCache.at < 30000) return adapterCache.list;
  let out = [];
  try { if (M.network && typeof M.network.adapters === 'function') { const r = await M.network.adapters(); if (Array.isArray(r) && r.length) out = r; } } catch (e) {}
  if (!out.length) {
    const ps = await runCmd('powershell', ['-NoProfile', '-NonInteractive', '-Command',
      'Get-NetAdapter | Select-Object Name,Status,InterfaceDescription,ifIndex | ConvertTo-Json -Compress'], 9000);
    if (ps.ok && ps.out.trim()) {
      try {
        let arr = JSON.parse(ps.out.trim());
        if (!Array.isArray(arr)) arr = [arr];
        out = arr.filter(a => a && a.Name && !/loopback/i.test(a.Name))
          .map(a => ({ Name: a.Name, Status: a.Status === 'Up' ? 'Connected' : (a.Status || 'Disconnected'), Type: a.InterfaceDescription || '', Index: a.ifIndex }));
      } catch (e) {}
    }
  }
  if (!out.length) {
    const r = await runCmd('netsh', ['interface', 'show', 'interface'], 8000);
    String(r.out || '').split(/\r?\n/).forEach(line => {
      const p = line.split(/\s{2,}/).map(x => x.trim()).filter(Boolean);
      if (p.length >= 4 && !/Admin State|Interface Name/i.test(p[0])) out.push({ Name: p.slice(3).join(' '), Status: p[1], Type: p[2] });
    });
  }
  if (!out.length) {
    try { const ifs = os.networkInterfaces(); out = Object.keys(ifs).filter(k => !/loopback/i.test(k)).map(k => ({ Name: k, Status: 'Connected', Type: '' })); } catch (e) {}
  }
  adapterCache = { at: Date.now(), list: out };
  return out;
}
function targetAdapters(all, sel) {
  if (sel) return all.filter(a => a.Name === sel);
  const up = all.filter(a => /connected|up|متصل/i.test(String(a.Status || '')));
  return up.length ? up : all;
}
async function applyDns(primary, secondary, sel) {
  if (!primary) return { ok: false, error: 'DNS اصلی مشخص نیست' };
  if (!okIp(primary) || (secondary && !okIp(secondary))) return { ok: false, error: 'آدرس DNS نامعتبر است' };
  if (sel && !/^[^\r\n"&|<>^%]{1,80}$/.test(sel)) return { ok: false, error: 'نام کارت شبکه نامعتبر است' };
  const targets = targetAdapters(await listAdapters(true), sel);
  if (!targets.length) return { ok: false, error: 'کارت شبکه‌ای پیدا نشد' };
  let ok = 0; const done = [];
  for (const a of targets) {
    let r = await runCmd('netsh', ['interface', 'ipv4', 'set', 'dnsservers', 'name=' + a.Name, 'static', primary, 'primary', 'validate=no']);
    if (!r.ok) r = await runCmd('netsh', ['interface', 'ip', 'set', 'dns', 'name=' + a.Name, 'static', primary, 'primary']);
    if (r.ok) {
      ok++; done.push(a.Name);
      if (secondary) {
        const s1 = await runCmd('netsh', ['interface', 'ipv4', 'add', 'dnsservers', 'name=' + a.Name, secondary, 'index=2', 'validate=no']);
        if (!s1.ok) await runCmd('netsh', ['interface', 'ip', 'add', 'dns', 'name=' + a.Name, secondary, 'index=2']);
      }
    }
  }
  if (ok) await runCmd('ipconfig', ['/flushdns'], 8000);
  return { ok: ok > 0, applied: ok, total: targets.length, adapters: done, error: ok ? '' : 'اعمال نشد — دسترسی مدیر لازم است' };
}
async function resetDns(sel) {
  const targets = targetAdapters(await listAdapters(true), sel);
  let ok = 0;
  for (const a of targets) {
    let r = await runCmd('netsh', ['interface', 'ipv4', 'set', 'dnsservers', 'name=' + a.Name, 'source=dhcp']);
    if (!r.ok) r = await runCmd('netsh', ['interface', 'ip', 'set', 'dns', 'name=' + a.Name, 'dhcp']);
    if (r.ok) ok++;
  }
  await runCmd('ipconfig', ['/flushdns'], 8000);
  return { ok: ok > 0, applied: ok };
}

/* ================= مصرف داده ================= */
const UFILE = path.join(app.getPath('userData'), 'usage.json');
let UDB = null, uDirty = false, uSaveT = null;
let uPrev = { up: 0, down: 0, t: 0 };
let uSession = { up: 0, down: 0, t: 0 };
let uApps = { at: 0, list: [] };
let uIface = { at: 0, rx: 0, tx: 0, has: false };
function uDay(ts) {
  const d = new Date(ts || Date.now()), p = n => String(n).padStart(2, '0');
  return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate());
}
function uLoad() {
  if (UDB) return UDB;
  try { UDB = JSON.parse(fs.readFileSync(UFILE, 'utf8')); } catch (e) { UDB = null; }
  if (!UDB || typeof UDB !== 'object') UDB = { v: 1, days: {}, totals: { up: 0, down: 0, since: Date.now() } };
  if (!UDB.days) UDB.days = {};
  if (!UDB.totals) UDB.totals = { up: 0, down: 0, since: Date.now() };
  return UDB;
}
function uMark() { uDirty = true; if (!uSaveT) uSaveT = setTimeout(() => { uSaveT = null; uFlush(); }, 5000); }
function uFlush() {
  if (!uDirty) return;
  try {
    const ks = Object.keys(UDB.days).sort();
    while (ks.length > 420) delete UDB.days[ks.shift()];
    fs.mkdirSync(path.dirname(UFILE), { recursive: true });
    fs.writeFileSync(UFILE, JSON.stringify(UDB));
    uDirty = false;
  } catch (e) {}
}
function uBucket(k) { uLoad(); if (!UDB.days[k]) UDB.days[k] = { up: 0, down: 0, servers: {}, apps: {}, iface: { rx: 0, tx: 0 }, seconds: 0, sessions: 0 }; return UDB.days[k]; }
async function uAppList() {
  if (Date.now() - uApps.at < 10000) return uApps.list;
  const c = cfg(), sp = Number(c.socksPort) || 10808, hp = Number(c.httpPort) || 10809;
  const cmd = "$ErrorActionPreference='SilentlyContinue';Get-NetTCPConnection -State Established -RemotePort " + sp + "," + hp +
    " | Group-Object OwningProcess | ForEach-Object { $n=(Get-Process -Id $_.Name -ErrorAction SilentlyContinue).ProcessName; if($n){[PSCustomObject]@{name=$n;conns=$_.Count}} } | ConvertTo-Json -Compress";
  const out = await runCmd('powershell', ['-NoProfile', '-NonInteractive', '-Command', cmd], 9000);
  let list = [];
  if (out.ok && out.out.trim()) {
    try { let a = JSON.parse(out.out.trim()); if (!Array.isArray(a)) a = [a]; list = a.filter(x => x && x.name).map(x => ({ name: String(x.name), conns: Number(x.conns) || 1 })); } catch (e) {}
  }
  uApps = { at: Date.now(), list };
  return list;
}
async function uIfaceSample(d) {
  if (Date.now() - uIface.at < 12000) return;
  const out = await runCmd('powershell', ['-NoProfile', '-NonInteractive', '-Command',
    "$ErrorActionPreference='SilentlyContinue';Get-NetAdapterStatistics | Select-Object Name,ReceivedBytes,SentBytes | ConvertTo-Json -Compress"], 9000);
  let rx = 0, tx = 0, ok = false;
  if (out.ok && out.out.trim()) {
    try {
      let a = JSON.parse(out.out.trim()); if (!Array.isArray(a)) a = [a];
      a.forEach(x => { if (!x || /loopback|isatap|teredo/i.test(String(x.Name || ''))) return; rx += Number(x.ReceivedBytes) || 0; tx += Number(x.SentBytes) || 0; ok = true; });
    } catch (e) {}
  }
  if (!ok) { uIface.at = Date.now(); return; }
  if (uIface.has) {
    let dr = rx - uIface.rx, dt = tx - uIface.tx;
    if (dr < 0 || dr > 5e10) dr = 0;
    if (dt < 0 || dt > 5e10) dt = 0;
    if (dr || dt) { d.iface.rx += dr; d.iface.tx += dt; uMark(); }
  }
  uIface = { at: Date.now(), rx, tx, has: true };
}
async function uTick(st) {
  uLoad();
  const now = Date.now(), connected = !!(st && st.connected);
  const up = Number(st && st.up) || 0, down = Number(st && st.down) || 0;
  const srv = (st && st.server) || null;
  const d = uBucket(uDay(now));
  if (connected) {
    if (!uPrev.t) { d.sessions++; uSession = { up: 0, down: 0, t: now }; uMark(); }
    else if (up >= uPrev.up && down >= uPrev.down) {
      const du = up - uPrev.up, dd = down - uPrev.down;
      if (du > 0 || dd > 0) {
        d.up += du; d.down += dd;
        UDB.totals.up += du; UDB.totals.down += dd;
        uSession.up += du; uSession.down += dd;
        const sid = String((srv && (srv.id || srv.address)) || 'unknown');
        const sname = String((srv && (srv.name || srv.address)) || 'نامشخص');
        if (!d.servers[sid]) d.servers[sid] = { name: sname, up: 0, down: 0 };
        d.servers[sid].name = sname; d.servers[sid].up += du; d.servers[sid].down += dd;
        const list = await uAppList();
        if (!list.length) {
          const k = 'نامشخص';
          if (!d.apps[k]) d.apps[k] = { up: 0, down: 0, conns: 0 };
          d.apps[k].up += du; d.apps[k].down += dd;
        } else {
          const tot = list.reduce((a, b) => a + (b.conns || 1), 0) || 1;
          list.forEach(a => {
            const w = (a.conns || 1) / tot, k = a.name;
            if (!d.apps[k]) d.apps[k] = { up: 0, down: 0, conns: 0 };
            d.apps[k].up += Math.round(du * w); d.apps[k].down += Math.round(dd * w);
            d.apps[k].conns = Math.max(d.apps[k].conns || 0, a.conns || 1);
          });
        }
        uMark();
      }
      d.seconds += Math.max(0, Math.round((now - uPrev.t) / 1000));
    }
    uPrev = { up, down, t: now };
  } else if (uPrev.t) { uPrev = { up: 0, down: 0, t: 0 }; uSession = { up: 0, down: 0, t: 0 }; }
  await uIfaceSample(d);
}
function uSummary(n) {
  uLoad();
  const days = Math.max(1, Math.min(400, Number(n) || 1)), keys = [], now = new Date();
  for (let i = days - 1; i >= 0; i--) keys.push(uDay(new Date(now.getFullYear(), now.getMonth(), now.getDate() - i).getTime()));
  const agg = { days, up: 0, down: 0, ifaceRx: 0, ifaceTx: 0, seconds: 0, sessions: 0, servers: {}, apps: {}, series: [] };
  keys.forEach(k => {
    const d = UDB.days[k];
    if (!d) { agg.series.push({ day: k, up: 0, down: 0 }); return; }
    agg.up += d.up || 0; agg.down += d.down || 0;
    agg.ifaceRx += (d.iface && d.iface.rx) || 0; agg.ifaceTx += (d.iface && d.iface.tx) || 0;
    agg.seconds += d.seconds || 0; agg.sessions += d.sessions || 0;
    Object.keys(d.servers || {}).forEach(id => {
      const s = d.servers[id], t = agg.servers[id] || (agg.servers[id] = { name: s.name, up: 0, down: 0 });
      t.up += s.up || 0; t.down += s.down || 0; if (s.name) t.name = s.name;
    });
    Object.keys(d.apps || {}).forEach(a => {
      const s = d.apps[a], t = agg.apps[a] || (agg.apps[a] = { up: 0, down: 0, conns: 0 });
      t.up += s.up || 0; t.down += s.down || 0; t.conns = Math.max(t.conns, s.conns || 0);
    });
    agg.series.push({ day: k, up: d.up || 0, down: d.down || 0 });
  });
  agg.servers = Object.keys(agg.servers).map(id => Object.assign({ id }, agg.servers[id])).sort((a, b) => (b.up + b.down) - (a.up + a.down));
  agg.apps = Object.keys(agg.apps).map(name => Object.assign({ name }, agg.apps[name])).sort((a, b) => (b.up + b.down) - (a.up + a.down));
  agg.allTime = { up: UDB.totals.up || 0, down: UDB.totals.down || 0, since: UDB.totals.since };
  agg.session = { up: uSession.up, down: uSession.down, seconds: uSession.t ? Math.round((Date.now() - uSession.t) / 1000) : 0 };
  return agg;
}

/* ================= گیمینگ — سرورهای پاک و ادغام‌شده ================= */
const CLEAN_CORE = [
  { name: 'Cloudflare ۱', host: '1.1.1.1', port: 443, region: 'anycast' },
  { name: 'Cloudflare ۲', host: '1.0.0.1', port: 443, region: 'anycast' },
  { name: 'Google ۱', host: '8.8.8.8', port: 443, region: 'anycast' },
  { name: 'Google ۲', host: '8.8.4.4', port: 443, region: 'anycast' },
  { name: 'Quad9', host: '9.9.9.9', port: 443, region: 'anycast' },
  { name: 'AdGuard', host: '94.140.14.14', port: 443, region: 'anycast' }
];
const REG = {
  bh: ['بحرین', 'dynamodb.me-south-1.amazonaws.com'],
  ae: ['امارات', 'dynamodb.me-central-1.amazonaws.com'],
  il: ['تل‌آویو', 'dynamodb.il-central-1.amazonaws.com'],
  in: ['مومبای', 'dynamodb.ap-south-1.amazonaws.com'],
  sg: ['سنگاپور', 'dynamodb.ap-southeast-1.amazonaws.com'],
  au: ['سیدنی', 'dynamodb.ap-southeast-2.amazonaws.com'],
  jp: ['توکیو', 'dynamodb.ap-northeast-1.amazonaws.com'],
  kr: ['سئول', 'dynamodb.ap-northeast-2.amazonaws.com'],
  de: ['فرانکفورت', 'dynamodb.eu-central-1.amazonaws.com'],
  ie: ['ایرلند', 'dynamodb.eu-west-1.amazonaws.com'],
  uk: ['لندن', 'dynamodb.eu-west-2.amazonaws.com'],
  fr: ['پاریس', 'dynamodb.eu-west-3.amazonaws.com'],
  us: ['ویرجینیا', 'dynamodb.us-east-1.amazonaws.com'],
  uw: ['اورگان', 'dynamodb.us-west-2.amazonaws.com'],
  br: ['سائوپائولو', 'dynamodb.sa-east-1.amazonaws.com']
};
function reg(keys) { return keys.map(k => ({ name: 'AWS ' + REG[k][0], host: REG[k][1], port: 443, region: k })); }
function pub(name, host) { return { name, host, port: 443, region: 'publisher' }; }
function dedup(list) {
  const seen = {}, out = [];
  list.forEach(s => { const k = s.host + ':' + s.port; if (!seen[k]) { seen[k] = 1; out.push(s); } });
  return out;
}
const GAME_CATALOG = {
  pubg: { n: 'PUBG Mobile', e: '🪂', s: dedup([].concat(CLEAN_CORE.slice(0, 4), reg(['bh', 'ae', 'in', 'sg', 'jp', 'kr', 'de']))) },
  cod: { n: 'Call of Duty Mobile', e: '🎯', s: dedup([].concat(CLEAN_CORE.slice(0, 4), reg(['bh', 'ae', 'sg', 'jp', 'de', 'ie']), [pub('Activision', 'callofduty.com')])) },
  valorant: { n: 'Valorant', e: '🔫', s: dedup([].concat(CLEAN_CORE.slice(0, 3), reg(['de', 'ie', 'uk', 'fr', 'us', 'jp', 'kr', 'sg', 'bh']), [pub('Riot', 'riotgames.com')])) },
  cs2: { n: 'Counter-Strike 2', e: '💣', s: dedup([].concat(CLEAN_CORE.slice(0, 3), reg(['de', 'ie', 'uk', 'fr', 'us', 'uw', 'sg', 'au']), [pub('Steam', 'steamcommunity.com')])) },
  fortnite: { n: 'Fortnite', e: '🏗', s: dedup([].concat(CLEAN_CORE.slice(0, 3), reg(['bh', 'de', 'ie', 'us', 'uw', 'jp', 'sg']), [pub('Epic', 'epicgames.com')])) },
  dota2: { n: 'Dota 2', e: '🛡', s: dedup([].concat(CLEAN_CORE.slice(0, 3), reg(['de', 'ie', 'sg', 'au', 'us', 'uw', 'br']), [pub('Steam', 'steamcommunity.com')])) },
  lol: { n: 'League of Legends', e: '⚔️', s: dedup([].concat(CLEAN_CORE.slice(0, 3), reg(['de', 'ie', 'uk', 'fr', 'us', 'kr', 'jp', 'sg']), [pub('Riot', 'riotgames.com')])) },
  apex: { n: 'Apex Legends', e: '🚀', s: dedup([].concat(CLEAN_CORE.slice(0, 3), reg(['bh', 'sg', 'jp', 'kr', 'de', 'ie', 'us']), [pub('EA', 'ea.com')])) },
  warzone: { n: 'Warzone', e: '🎖', s: dedup([].concat(CLEAN_CORE.slice(0, 3), reg(['bh', 'de', 'ie', 'us', 'uw', 'jp']), [pub('Activision', 'callofduty.com')])) },
  fifa: { n: 'EA FC / FIFA', e: '⚽', s: dedup([].concat(CLEAN_CORE.slice(0, 3), reg(['bh', 'de', 'ie', 'uk', 'us', 'jp']), [pub('EA', 'ea.com')])) },
  genshin: { n: 'Genshin Impact', e: '🌸', s: dedup([].concat(CLEAN_CORE.slice(0, 3), reg(['sg', 'jp', 'kr', 'de', 'us']))) },
  roblox: { n: 'Roblox', e: '🧱', s: dedup([].concat(CLEAN_CORE.slice(0, 3), reg(['us', 'uw', 'de', 'ie', 'sg', 'jp']))) },
  minecraft: { n: 'Minecraft', e: '⛏', s: dedup([].concat(CLEAN_CORE.slice(0, 3), reg(['de', 'ie', 'us', 'uw', 'sg', 'au']))) },
  iran: { n: 'مرجع ایران', e: '🇮🇷', s: [
    { name: 'رادار', host: '10.202.10.10', port: 53, region: 'iran' },
    { name: 'شکن', host: '178.22.122.100', port: 53, region: 'iran' },
    { name: 'شاتل', host: '85.15.1.14', port: 53, region: 'iran' },
    { name: 'الکترو', host: '78.157.42.100', port: 53, region: 'iran' }] }
};
let gameMon = null;
function gameCatalog() { return Object.keys(GAME_CATALOG).map(k => ({ id: k, n: GAME_CATALOG[k].n, e: GAME_CATALOG[k].e, count: GAME_CATALOG[k].s.length })); }
function gameServers(key) {
  const g = GAME_CATALOG[key];
  const base = g ? g.s.slice() : [];
  const c = cfg();
  const extra = (c.gameServers || {})[key];
  if (Array.isArray(extra) && extra.length) return dedup(base.concat(extra));
  const cg = (c.customGames || []).find(x => x && x.id === key);
  if (cg && Array.isArray(cg.servers) && cg.servers.length) return dedup(cg.servers);
  return base.length ? base : CLEAN_CORE.slice(0, 3);
}
async function gameHealth(key, onEach, conc) {
  const list = gameServers(key).map((s, i) => Object.assign({ id: key + '-' + i }, s));
  const q = list.slice(), out = [];
  await Promise.all(Array.from({ length: Math.max(1, conc || 8) }, async () => {
    while (q.length) {
      const s = q.shift(); if (!s) continue;
      const a = await multiPing(s), b = await multiPing(s);
      const arr = [a, b].filter(x => x != null);
      const ms = arr.length ? Math.round(arr.reduce((x, y) => x + y, 0) / arr.length) : null;
      let j = 0; if (arr.length > 1) j = Math.abs(arr[0] - arr[1]);
      const row = Object.assign({}, s, { ms, ok: ms != null, jitter: j, loss: Math.round((2 - arr.length) / 2 * 100), score: ms == null ? null : Math.round(ms + j * 2) });
      out.push(row);
      if (onEach) { try { onEach(row); } catch (e) {} }
    }
  }));
  out.sort((a, b) => (a.score == null ? 1e9 : a.score) - (b.score == null ? 1e9 : b.score));
  return out;
}
/**
 * حالت بازی: DNS بازی همیشه اعمال می‌شود (نه فقط هنگام خطا).
 * سه حالت پشتیبانی می‌شود: اختصاصی کاربر، پیشنهادی برنامه، یا بدون تغییر.
 */
async function gameActivate(key) {
  const r = await callMod('gaming', ['activate', 'enable', 'start'], [key], null);
  const c = cfg();
  const prev = c.dnsGamePrev || null;
  const mode = (c.gameDns && c.gameDns.mode) || 'auto';
  const gm = Object.assign({}, c.gameMode || {}, { enabled: true, game: key || 'pubg' });
  let dnsApplied = null;
  try {
    if (mode !== 'off') {
      // DNS قبلی را نگه می‌داریم تا هنگام خاموش‌کردن برگردانیم
      if (!prev) {
        const cur = c.dns || {};
        saveCfg({ dnsGamePrev: { mode: cur.mode || 'default', name: cur.name || '', primary: cur.primary || '', secondary: cur.secondary || '' } });
      }
      let p1 = '', p2 = '', nm = '';
      if (mode === 'custom') {
        p1 = String((c.gameDns && c.gameDns.primary) || '').trim();
        p2 = String((c.gameDns && c.gameDns.secondary) || '').trim();
        nm = (c.gameDns && c.gameDns.name) || 'DNS بازی (اختصاصی)';
      }
      if (!p1) {
        const g = (c.dnsProviders || []).find(p => ['gaming', 'game'].indexOf(String(p.category || '').toLowerCase()) >= 0);
        if (g && g.primary) { p1 = g.primary; p2 = g.secondary || ''; nm = g.name || 'DNS بازی'; }
      }
      if (p1) { await applyDns(p1, p2, c.selectedAdapter || ''); dnsApplied = { primary: p1, secondary: p2, name: nm, mode }; }
    }
  } catch (e) { log('warn', 'DNS بازی اعمال نشد: ' + (e && e.message)); }
  saveCfg({ gameMode: gm, gameDnsApplied: dnsApplied || { mode: 'off' } });
  emit('config:changed', cfg());
  return Object.assign({ ok: true, game: gm.game, dns: dnsApplied }, (r && r.ok !== false) ? r : {});
}
async function gameDeactivate() {
  const r = await callMod('gaming', ['deactivate', 'disable', 'stop'], [], null);
  const c = cfg();
  // DNS قبلی را برگردان تا کاربر روی تنظیم بازی گیر نکند
  try {
    const prev = c.dnsGamePrev;
    if (prev) {
      if (prev.primary) await applyDns(prev.primary, prev.secondary || '', c.selectedAdapter || '');
      else if (M.dns && M.dns.resetDns) await M.dns.resetDns(c.selectedAdapter || '');
    }
  } catch (e) { log('warn', 'بازگردانی DNS ناموفق: ' + (e && e.message)); }
  saveCfg({ gameMode: Object.assign({}, c.gameMode || {}, { enabled: false }), dnsGamePrev: null, gameDnsApplied: null });
  stopGameMon();
  emit('config:changed', cfg());
  return Object.assign({ ok: true }, (r && r.ok !== false) ? r : {});
}
async function gamePing(key, idx) {
  const list = gameServers(key);
  const s = list[Math.max(0, Math.min(list.length - 1, Number(idx) || 0))] || list[0];
  if (!s) return { latency: null, jitter: null, score: null };
  const ms = await multiPing({ address: s.host, port: s.port || 443 });
  return { server: s.name || s.host, latency: ms, jitter: 0, score: ms == null ? null : ms };
}
function startGameMon(key, idx) {
  stopGameMon();
  const hist = [];
  gameMon = setInterval(async () => {
    try {
      const r = await gamePing(key, idx);
      hist.push(r.latency); if (hist.length > 20) hist.shift();
      const v = hist.filter(x => x != null);
      let j = 0;
      if (v.length > 1) { let s = 0; for (let i = 1; i < v.length; i++) s += Math.abs(v[i] - v[i - 1]); j = Math.round(s / (v.length - 1)); }
      emit('gaming:ping', { server: r.server, latency: r.latency, jitter: j, score: r.latency == null ? null : Math.round(r.latency + j * 2) });
    } catch (e) {}
  }, 2000);
  return { ok: true };
}
function stopGameMon() { if (gameMon) { clearInterval(gameMon); gameMon = null; } return { ok: true }; }

/* ================= هویت / هسته / برند ================= */
function machineId() {
  // یک منبع واحد با ماژول لایسنس تا شناسهٔ نمایش‌داده‌شده و شناسهٔ ارسالی یکی باشد
  try { if (M.license && typeof M.license.getMachineId === 'function') return M.license.getMachineId(); } catch (e) {}
  try {
    const seed = [os.hostname(), ((os.userInfo && os.userInfo()) || {}).username || '', String(os.cpus() ? os.cpus().length : 0), os.platform()].join('|');
    return crypto.createHash('sha256').update(seed).digest('hex').slice(0, 32);
  } catch (e) { return 'machine'; }
}
function apiBase() { try { return M.settings ? M.settings.apiBase() : 'https://netgozar.top/netgozar-api'; } catch (e) { return 'https://netgozar.top/netgozar-api'; } }
function subUrl(serial) {
  if (!serial) return '';
  // سرور شناسهٔ دستگاه را اجباری می‌خواهد؛ بدون آن لینک رد می‌شد
  let mid = '';
  try { mid = (M.license && M.license.getMachineId) ? M.license.getMachineId() : machineId(); } catch (e) { mid = ''; }
  return apiBase() + '/routes/subscription.php?serial=' + encodeURIComponent(serial) + (mid ? '&machine_id=' + encodeURIComponent(mid) : '');
}
let adminCache = null;
function isAdmin() {
  if (adminCache !== null) return adminCache;
  try {
    if (process.platform === 'win32') {
      // «net session» فقط با دسترسی مدیر موفق می‌شود؛ برای اجراهای تکراری کش می‌کنیم
      require('child_process').execSync('net session', { windowsHide: true, timeout: 4000, stdio: 'ignore' });
      adminCache = true;
    } else {
      adminCache = !!(process.getuid && process.getuid() === 0);
    }
  } catch (e) { adminCache = false; }
  return adminCache;
}

/**
 * اگر برنامه بدون دسترسی مدیر بالا آمده (مثلاً نسخهٔ پرتابل)، یک بار خودکار
 * با UAC دوباره اجرا می‌شود. اگر کاربر رد کرد، دیگر پرسیده نمی‌شود.
 */
function ensureAdminStartup() {
  try {
    if (process.platform !== 'win32') return;
    if (!app.isPackaged) return;
    if (isAdmin()) return;
    if (process.argv.includes('--no-elevate') || process.argv.includes('--elevated')) return;
    const c = cfg();
    if (c.skipElevate) return;
    // اگر همین چند دقیقه پیش تلاش شده و نتیجه نداده، حلقه نساز
    const last = Number(c.elevateTriedAt || 0);
    if (last && Date.now() - last < 10 * 60 * 1000) return;
    saveCfg({ elevateTriedAt: Date.now() });
    const target = process.env.PORTABLE_EXECUTABLE_FILE || process.execPath;
    const r = relaunchAdmin(target);
    if (r && r.ok) { setTimeout(() => { try { quitting = true; app.exit(0); } catch (e) {} }, 500); }
  } catch (e) {}
}
/**
 * نشست اختصاصی API — عمداً direct است تا پروکسی سیستم (که هنگام اتصال تونل
 * روی 127.0.0.1 ست می‌شود) درخواست‌های خود برنامه را قطع نکند.
 */
let apiSession = null;
function getApiSession() {
  if (apiSession) return apiSession;
  try { apiSession = session.fromPartition('ng-api'); apiSession.setProxy({ mode: 'direct' }).catch(() => {}); } catch (e) { apiSession = null; }
  return apiSession;
}

/** درخواست JSON سه‌مرحله‌ای: شبکهٔ مستقیم برنامه ← net ← https ← https با گواهی ساده‌شده */
let netDiag = { ok: 0, error: '', method: '' };
function rawJson(url, timeout, lenient) {
  return new Promise(res => {
    try {
      const u = new URL(url);
      const mod = u.protocol === 'https:' ? https : http;
      const opt = { timeout: timeout || 12000, headers: { 'User-Agent': 'NetGozar', Accept: 'application/json' } };
      if (lenient && u.protocol === 'https:') {
        try { if (M.settings && M.settings.isOwnHost && M.settings.isOwnHost(url)) opt.rejectUnauthorized = false; } catch (e) {}
      }
      const req = mod.get(url, opt, r => {
        if (r.statusCode !== 200) { r.resume(); return res(null); }
        let b = '', n = 0; r.setEncoding('utf8');
        r.on('data', d => { n += d.length; if (n > 4e6) { r.destroy(); return res(null); } b += d; });
        r.on('end', () => { try { res(JSON.parse(b)); } catch (e) { res(null); } });
      });
      req.on('timeout', () => { try { req.destroy(); } catch (e) {} res(null); });
      req.on('error', () => res(null));
    } catch (e) { res(null); }
  });
}
async function fetchJson(url, timeout) {
  const hdrs = { 'User-Agent': 'NetGozar', Accept: 'application/json' };
  // ۰) نشست مستقیم API — مستقل از پروکسی سیستم
  try {
    const s0 = getApiSession();
    if (s0 && typeof s0.fetch === 'function') {
      const ac = new AbortController(); const t0 = setTimeout(() => ac.abort(), timeout || 12000);
      try {
        const r = await s0.fetch(url, { signal: ac.signal, cache: 'no-store', headers: hdrs });
        if (r.ok) {
          const j = JSON.parse(await r.text());
          netDiag = { ok: Date.now(), error: '', method: 'direct' };
          return j && typeof j === 'object' ? j : null;
        }
        netDiag = { ok: 0, error: 'HTTP ' + r.status, method: '' };
      } finally { clearTimeout(t0); }
    }
  } catch (e) {
    netDiag = { ok: 0, error: (e && e.name === 'AbortError') ? 'زمان پاسخ سرور تمام شد' : String((e && (e.code || e.message)) || 'خطای شبکه'), method: '' };
  }
  // ۱) net الکترون: پروکسی و گواهی سیستم را رعایت می‌کند
  try {
    const { net: enet } = require('electron');
    if (enet && typeof enet.fetch === 'function') {
      const ac = new AbortController(); const t = setTimeout(() => ac.abort(), timeout || 12000);
      try {
        const r = await enet.fetch(url, { signal: ac.signal, cache: 'no-store', headers: { 'User-Agent': 'NetGozar', Accept: 'application/json' } });
        if (r.ok) {
          const j = JSON.parse(await r.text());
          netDiag = { ok: Date.now(), error: '', method: 'net' };
          return j && typeof j === 'object' ? j : null;
        }
        netDiag = { ok: 0, error: 'HTTP ' + r.status, method: '' };
      } finally { clearTimeout(t); }
    }
  } catch (e) {
    netDiag = { ok: 0, error: (e && e.name === 'AbortError') ? 'زمان پاسخ سرور تمام شد' : String((e && (e.code || e.message)) || 'خطای شبکه'), method: '' };
  }
  // ۲) https خالص
  let j = await rawJson(url, timeout, false);
  if (j) { netDiag = { ok: Date.now(), error: '', method: 'https' }; return j; }
  // ۳) https با گواهی ساده‌شده — فقط برای دامنهٔ خودمان
  j = await rawJson(url, timeout, true);
  if (j) { netDiag = { ok: Date.now(), error: '', method: 'https-lenient' }; return j; }
  return null;
}
function netDiagState() { return { ...netDiag }; }

/**
 * آدرس API را «کشف» می‌کند: اگر آدرس ذخیره‌شده جواب ندهد، مسیرهای رایج
 * (netgozar-api و api) روی همان دامنه امتحان می‌شوند و آدرس سالم ذخیره می‌شود.
 * این کار جلوی «وصل نمی‌شود» را وقتی فایل‌ها جای دیگری هستند می‌گیرد.
 */
async function resolveApiBase() {
  let cur = '';
  try { cur = apiBase(); } catch (e) { cur = ''; }
  const candidates = [];
  const push = u => { u = String(u || '').replace(/\/+$/, ''); if (u && candidates.indexOf(u) < 0) candidates.push(u); };
  push(cur);
  let site = 'https://netgozar.top';
  try { site = (require('./core/settings').siteBase && require('./core/settings').siteBase()) || site; } catch (e) {}
  push(site + '/netgozar-api');
  push('https://netgozar.top/netgozar-api');
  push(site + '/api');
  push('https://netgozar.top/api');
  // اگر فایل‌ها روی ریشهٔ دامنه نصب شده باشند
  push(site);
  push('https://netgozar.top');

  for (const base of candidates) {
    try {
      const j = await fetchJson(base + '/?check=' + Date.now(), 9000);
      if (j && (j.app || (j.status === 'ok') || j.version)) {
        if (base !== cur) { try { saveCfg({ apiBase: base }); } catch (e) {} log('info', 'آدرس API اصلاح شد: ' + base); }
        return { base, changed: base !== cur, tried: candidates.length };
      }
    } catch (e) {}
  }
  return { base: cur, changed: false, tried: candidates.length, failed: true };
}

/** نسخهٔ چندمنظورهٔ fetchJson برای لایسنس: status و بدنه را هم برمی‌گرداند */
async function fetchJsonRaw(url, opts, timeout) {
  const method = String((opts && opts.method) || 'GET').toUpperCase();
  const body = (opts && opts.body) ? String(opts.body) : '';
  const hdrs = { 'Content-Type': 'application/json', 'User-Agent': 'NetGozar', Accept: 'application/json' };
  let lastErr = '';
  const attempt = async (fn, name) => {
    const ac = new AbortController(); const t = setTimeout(() => ac.abort(), timeout || 15000);
    try {
      const r = await fn(url, { method, body: body || undefined, headers: hdrs, signal: ac.signal, cache: 'no-store' });
      const text = await r.text();
      netDiag = { ok: r.ok ? Date.now() : 0, error: r.ok ? '' : ('HTTP ' + r.status), method: name };
      return { status: r.status, text };
    } finally { clearTimeout(t); }
  };
  try {
    const s0 = getApiSession();
    if (s0 && typeof s0.fetch === 'function') return await attempt((u, o) => s0.fetch(u, o), 'direct');
  } catch (e) { lastErr = (e && e.name === 'AbortError') ? 'زمان پاسخ سرور تمام شد' : String((e && (e.code || e.message)) || 'خطای شبکه'); }
  try {
    const { net: enet } = require('electron');
    if (enet && typeof enet.fetch === 'function') return await attempt((u, o) => enet.fetch(u, o), 'net');
  } catch (e) { lastErr = (e && e.name === 'AbortError') ? 'زمان پاسخ سرور تمام شد' : String((e && (e.code || e.message)) || 'خطای شبکه'); }
  // https خالص با دو سطح سخت‌گیری گواهی
  for (let i = 0; i < 2; i++) {
    try {
      const r = await rawRequest(url, method, body, timeout, i === 1);
      if (r.status >= 500) { lastErr = 'خطای سرور (HTTP ' + r.status + ')'; continue; }
      netDiag = { ok: r.status >= 200 && r.status < 300 ? Date.now() : 0, error: '', method: i ? 'https-lenient' : 'https' };
      return r;
    } catch (e) { lastErr = String((e && (e.code || e.message)) || 'خطای شبکه'); }
  }
  netDiag = { ok: 0, error: lastErr, method: '' };
  throw new Error(lastErr || 'ارتباط با سرور برقرار نشد');
}

function rawRequest(url, method, body, timeout, lenient) {
  return new Promise((res, rej) => {
    let u; try { u = new URL(url); } catch (e) { return rej(new Error('آدرس نامعتبر')); }
    const mod = u.protocol === 'https:' ? https : http;
    const opt = { method, hostname: u.hostname, port: u.port || (u.protocol === 'https:' ? 443 : 80), path: u.pathname + u.search, timeout: timeout || 15000,
      headers: { 'Content-Type': 'application/json', 'User-Agent': 'NetGozar', Accept: 'application/json', 'Content-Length': Buffer.byteLength(body || '') } };
    if (lenient && u.protocol === 'https:') { try { if (M.settings && M.settings.isOwnHost && M.settings.isOwnHost(url)) opt.rejectUnauthorized = false; } catch (e) {} }
    const rq = mod.request(opt, r => {
      let b = ''; r.setEncoding('utf8');
      r.on('data', d => { b += d; });
      r.on('end', () => res({ status: r.statusCode, text: b }));
    });
    rq.on('timeout', () => rq.destroy(new Error('زمان پاسخ سرور تمام شد')));
    rq.on('error', e => rej(e));
    if (body) rq.write(body);
    rq.end();
  });
}
function httpText(url, timeout, hops) {
  hops = hops || 0;
  return new Promise((resolve, reject) => {
    let u; try { u = new URL(url); } catch (e) { return reject(new Error('آدرس نامعتبر')); }
    if (u.protocol !== 'https:') return reject(new Error('فقط https مجاز است'));
    if (isPrivateHost(u.hostname) || hops > 4) return reject(new Error('آدرس مجاز نیست'));
    const mod = https;
    const req = mod.get(url, { timeout: timeout || 18000, headers: { 'User-Agent': 'NetGozar' } }, res => {
      if (res.statusCode >= 300 && res.statusCode < 400 && res.headers.location) { res.resume(); return httpText(new URL(res.headers.location, url).toString(), timeout, hops + 1).then(resolve, reject); }
      if (res.statusCode !== 200) { res.resume(); return reject(new Error('HTTP ' + res.statusCode)); }
      let b = '', n = 0; res.setEncoding('utf8');
      res.on('data', d => { n += d.length; if (n > 8e6) { res.destroy(); return reject(new Error('پاسخ بزرگ')); } b += d; });
      res.on('end', () => resolve(b));
    });
    req.on('timeout', () => req.destroy(new Error('timeout')));
    req.on('error', reject);
  });
}
let coreValidCache = { at: 0, valid: false };
function corePath() {
  try { if (M.corefetch && M.corefetch.localCorePath) { const p = M.corefetch.localCorePath(); if (p) return p; } } catch (e) {}
  try { if (M.icons && M.icons.coreExe) { const p = M.icons.coreExe(); if (p) return p; } } catch (e) {}
  const c = cfg();
  if (c.corePath) return c.corePath;
  return path.join(app.getPath('userData'), 'core', 'xray.exe');
}
function scanCores() {
  const out = [], seen = {};
  try {
    const ud = app.getPath('userData');
    [path.join(ud, 'core', 'xray.exe'), path.join(ud, 'xray', 'xray.exe'),
     path.join(process.resourcesPath || '', 'xray', 'xray.exe'), path.join(process.resourcesPath || '', 'core', 'xray.exe'),
     path.join(path.dirname(process.execPath), 'xray.exe'), path.join(path.dirname(process.execPath), 'core', 'xray.exe')].forEach(p => {
      try { if (p && fs.existsSync(p) && !seen[p]) { seen[p] = 1; out.push({ path: p, version: '', temp: false }); } } catch (e) {}
    });
  } catch (e) {}
  return out;
}
function coreInfo() {
  const info = { valid: false, exists: false, version: '', path: '', assets: [], reason: '', results: scanCores() };
  try {
    const p = corePath();
    info.path = p || '';
    if (p && fs.existsSync(p)) {
      info.exists = true;
      try { const fd = fs.openSync(p, 'r'); const b = Buffer.alloc(2); fs.readSync(fd, b, 0, 2, 0); fs.closeSync(fd); info.valid = b.toString('ascii') === 'MZ'; } catch (e) {}
      info.version = cfg().coreVersion || '';
      const dir = path.dirname(p);
      ['geoip.dat', 'geosite.dat', 'wintun.dll'].forEach(f => { try { if (fs.existsSync(path.join(dir, f))) info.assets.push(f); } catch (e) {} });
      if (!info.valid) info.reason = 'فایل هسته معتبر نیست';
    } else info.reason = 'هسته پیدا نشد — دریافت خودکار از سایت';
  } catch (e) { info.reason = e.message; }
  coreValidCache = { at: Date.now(), valid: info.valid };
  return info;
}
async function ensureCore(force) {
  try {
    const ci = coreInfo();
    if (ci.valid && !force) return { ok: true, message: 'هسته آماده است' };
    if (M.corefetch && M.corefetch.check) {
      emit('core:search', { type: 'phase', text: 'در حال دریافت موتور اتصال…' });
      const r = await M.corefetch.check(true);
      emit('core:search', { type: 'phase', text: (r && r.ok) ? 'موتور اتصال آماده است' : 'دریافت ناموفق' });
      coreInfo();
      return r;
    }
  } catch (e) { log('warn', 'ensureCore: ' + e.message); }
  return { ok: false };
}
function brand() {
  try { if (M.brand && M.brand.get) return M.brand.get(); } catch (e) {}
  try { if (M.brand && M.brand.data) return M.brand.data; } catch (e) {}
  return { name: 'NetGozar', tagline: '', version: app.getVersion(), website: 'https://netgozar.top', bot: 'netgozar_bot', botLink: 'https://ble.ir/netgozar_bot', telegram: '', email: '', cloudId: 'cloud-netgozar' };
}
function updState() {
  try { if (M.update && M.update.getState) return M.update.getState(); } catch (e) {}
  try { if (M.update && M.update.status) return M.update.status(); } catch (e) {}
  return { phase: 'idle', percent: 0, available: false, current: app.getVersion() };
}
let remoteCache = { at: 0, data: null };
async function appConfig(force) {
  let r = remoteCache.data;
  if (force || !r || Date.now() - remoteCache.at > 120000) {
    let d = await fetchJson(apiBase() + '/routes/app-config.php?_ts=' + Date.now(), 12000);
    if (!d) {
      // آدرس جواب نداد: مسیر درست را پیدا کن و یک بار دیگر تلاش کن
      try {
        const res = await resolveApiBase();
        if (res && res.base && res.base !== apiBase()) d = await fetchJson(res.base + '/routes/app-config.php?_ts=' + Date.now(), 12000);
      } catch (e) {}
    }
    if (d && typeof d === 'object') { d.remote = true; r = d; remoteCache = { at: Date.now(), data: d }; }
  }
  if (!r) r = { remote: false };
  let lic = {};
  try { lic = await callMod('license', ['status', 'getStatus'], [false], {}); } catch (e) {}
  lic = (lic && typeof lic === 'object') ? lic : {};
  const serial = lic.serial || cfg().serial || '';
  const mid = lic.machineId || machineId();
  const su = lic.subUrl || subUrl(serial);
  return Object.assign({
    ok: true, brand: Object.assign(brand(), r.brand || {}),
    plans: r.plans || [], payment: r.payment || {}, buySteps: r.buySteps || [],
    sanctionSites: r.sanctionSites || [], about: r.about || {}, support: r.support || {},
    latest: r.latest || {}, core: r.core || {},
    licenseSubUrl: su, licenseMachineId: mid, serial, coreInfo: coreInfo(),
    updateState: updState(), version: app.getVersion(), apiBase: apiBase(), encrypted: isEncrypted()
  }, r);
}
function assetUri(name) {
  try {
    for (const base of [path.join(ROOT, 'assets'), path.join(process.resourcesPath || '', 'assets')]) {
      const p = path.join(base, name);
      if (fs.existsSync(p)) {
        const ext = path.extname(p).toLowerCase();
        const mime = ext === '.svg' ? 'image/svg+xml' : ext === '.ico' ? 'image/x-icon' : 'image/png';
        return 'data:' + mime + ';base64,' + fs.readFileSync(p).toString('base64');
      }
    }
  } catch (e) {}
  return '';
}

/* ================= آمار زنده — بدون صفر شدن ================= */
let statPrev = null, emaDown = 0, emaUp = 0;
let lastTick = { downRate: 0, upRate: 0, up: 0, down: 0, hold: false };
function pickNum(s, keys) {
  if (!s || typeof s !== 'object') return 0;
  for (const k of keys) {
    if (s[k] != null && Number.isFinite(Number(s[k]))) return Number(s[k]);
    if (s.traffic && s.traffic[k] != null) return Number(s.traffic[k]);
    if (s.stats && s.stats[k] != null) return Number(s.stats[k]);
  }
  return 0;
}
async function connStats() {
  try {
    if (M.xray) {
      if (M.xray.getStats) return await M.xray.getStats();
      if (M.xray.stats) return await M.xray.stats();
      if (M.xray.traffic) return await M.xray.traffic();
      if (M.xray.getStatus) return await M.xray.getStatus();
    }
  } catch (e) {}
  return null;
}
function startStats() {
  setInterval(async () => {
    let st = null;
    try { st = M.xray && M.xray.getStatus ? await M.xray.getStatus() : null; } catch (e) {}
    const connected = !!(st && st.connected);
    const s = connected ? await connStats() : null;
    const up = pickNum(s, ['up', 'uptotal', 'upload', 'tx']);
    const down = pickNum(s, ['down', 'downtotal', 'download', 'rx']);
    try { await uTick({ connected, up, down, server: st && st.server }); } catch (e) {}
    if (!connected) {
      if (lastTick.downRate || lastTick.upRate || lastTick.up || lastTick.down) {
        lastTick = { downRate: 0, upRate: 0, up: 0, down: 0, hold: false };
        emit('stats:tick', lastTick);
      }
      statPrev = null; emaDown = 0; emaUp = 0;
      return;
    }
    if (!s) { emit('stats:tick', Object.assign({}, lastTick, { hold: true })); return; }
    const now = Date.now();
    if (!statPrev) {
      statPrev = { up, down, t: now };
      lastTick = { downRate: Math.round(emaDown), upRate: Math.round(emaUp), up, down, hold: false };
      emit('stats:tick', lastTick);
      return;
    }
    const dt = (now - statPrev.t) / 1000;
    if (dt < 0.4) { emit('stats:tick', Object.assign({}, lastTick, { hold: true })); return; }
    let ur = (up - statPrev.up) / dt, dr = (down - statPrev.down) / dt;
    if (!Number.isFinite(ur) || ur < 0 || ur > 1e9) ur = emaUp;
    if (!Number.isFinite(dr) || dr < 0 || dr > 1e9) dr = emaDown;
    emaUp += 0.35 * (ur - emaUp);
    emaDown += 0.35 * (dr - emaDown);
    statPrev = { up, down, t: now };
    lastTick = { downRate: Math.round(emaDown), upRate: Math.round(emaUp), up, down, hold: false };
    emit('stats:tick', lastTick);
  }, 1200);
}

/* ================= ثبت کانال‌ها ================= */
function registerAll() {
  handleVal('config:get', () => cfg(), {});
  handleVal('config:save', c => { saveCfgUser(c); emit('config:changed', cfg()); afterCfgChange(); return cfg(); }, {});
  handleVal('config:exportXray', () => callMod('xray', ['exportConfig', 'buildConfig', 'export'], [], ''), '');
  handleVal('settings:get', () => cfg(), {});
  handleVal('settings:set', p => { saveCfgUser(p); emit('config:changed', cfg()); afterCfgChange(); return cfg(); }, {});
  handle('settings:export', () => callMod('store', ['export', 'exportBackup'], [], { ok: false }));
  handle('settings:import', d => callMod('store', ['import', 'importBackup'], [d], { ok: false }));

  try { if (M.orders && M.orders.wire) M.orders.wire(handleVal); } catch (e) {}
  // اعلان‌ها و لایسنس از همان تابع شبکهٔ مرکزی استفاده کنند (سه‌مرحله‌ای + نشست مستقیم)
  try { if (M.notices && M.notices.setFetcher) M.notices.setFetcher(url => fetchJson(url, 15000)); } catch (e) {}
  try { if (M.license && M.license.setFetcher) M.license.setFetcher((url, opts, timeout) => fetchJsonRaw(url, opts, timeout)); } catch (e) {}
  handleVal('usage:today', () => uSummary(1), null);
  handleVal('usage:week', () => uSummary(7), null);
  handleVal('usage:month', () => uSummary(30), null);
  handleVal('usage:summary', n => uSummary(n), null);
  handleVal('usage:apps', () => uAppList(), []);
  handle('usage:reset', () => { UDB = { v: 1, days: {}, totals: { up: 0, down: 0, since: Date.now() } }; uPrev = { up: 0, down: 0, t: 0 }; uSession = { up: 0, down: 0, t: 0 }; uIface = { at: 0, rx: 0, tx: 0, has: false }; uDirty = true; uFlush(); return { ok: true }; });
  handleVal('usage:export', () => { uLoad(); uFlush(); return JSON.parse(JSON.stringify(UDB)); }, null);
  handleVal('usage:file', () => UFILE, '');

  handleVal('net:adapters', () => listAdapters(false), []);
  handleVal('dns:list', () => (cfg().dnsProviders || []), []);
  handleVal('dns:get', () => (cfg().dns || {}), {});
  handleVal('dns:current', () => { const d = cfg().dns || {}; return { ok: true, primary: d.primary || '', secondary: d.secondary || '', name: d.name || '', adapter: cfg().selectedAdapter || '' }; }, {});
  handle('dns:set', async p => {
    p = p || {};
    const c = cfg();
    let primary = p.primary, secondary = p.secondary, name = p.name;
    if (!primary && p.id) { const prov = (c.dnsProviders || []).find(x => x.id === p.id); if (prov) { primary = prov.primary; secondary = prov.secondary; name = prov.name; } }
    const sel = p.adapter || c.selectedAdapter || '';
    const r = await applyDns(primary, secondary, sel);
    if (r.ok) { saveCfg({ dns: { mode: p.mode || 'custom', name: name || 'سفارشی', primary, secondary: secondary || '' } }); emit('config:changed', cfg()); }
    return r;
  });
  handle('dns:apply', p => applyDns(p && p.primary, p && p.secondary, (p && p.adapter) || cfg().selectedAdapter || ''));
  handle('dns:reset', async () => {
    const r = await resetDns(cfg().selectedAdapter || '');
    if (r.ok) { saveCfg({ dns: { mode: 'dhcp', name: '', primary: '', secondary: '' } }); emit('config:changed', cfg()); }
    return r;
  });
  handle('dns:restore', () => resetDns(cfg().selectedAdapter || ''));
  handleVal('dns:flush', async () => ({ ok: (await runCmd('ipconfig', ['/flushdns'], 8000)).ok }), { ok: false });
  handleVal('dns:test', async arg => {
    const ip = (arg && typeof arg === 'object') ? (arg.primary || arg.ip || arg.host || '') : String(arg || '');
    const r = await multiDnsPing(ip);
    emit('dns:progress', { type: 'result', id: (arg && arg.id) || ip, latency: r.latency, method: r.method });
    return r;
  }, Object.assign({}, DNS_FAIL));
  handleVal('dns:testAll', async () => {
    const list = cfg().dnsProviders || [];
    const out = [], q = list.slice();
    await Promise.all(Array.from({ length: 6 }, async () => {
      while (q.length) {
        const p = q.shift(); if (!p) continue;
        const r = await multiDnsPing(p.primary || '');
        out.push({ id: p.id, name: p.name, latency: r.latency, method: r.method, jitter: r.jitter || 0, loss: r.loss });
        emit('dns:progress', { type: 'result', id: p.id, latency: r.latency, method: r.method, done: out.length, total: list.length });
      }
    }));
    return out;
  }, []);

  handleVal('server:ping', s => multiPing(s), null);
  handleVal('srv:ping', s => multiPing(s), null);
  handleVal('server:pingAll', () => pingMany(cfg().servers || [], 8, (s, ms) => emit('srv:progress', { id: s.id, ms })), {});
  handleVal('srv:pingAll', () => pingMany(cfg().servers || [], 8, (s, ms) => emit('srv:progress', { id: s.id, ms })), {});
  handleVal('server:parse', l => parseLinkObj(l), null);
  handleVal('srv:list', () => (cfg().servers || []), []);
  handleVal('srv:best', async () => {
    const list = cfg().servers || [];
    const res = await pingMany(list, 10);
    let best = null, bv = 1e9;
    list.forEach(s => { const v = res[s.id]; if (v != null && v < bv) { bv = v; best = s; } });
    return best;
  }, null);

  handle('subscription:fetch', u => fetchSub(u).catch(() => ({ count: 0, links: [], title: '', info: {} })));
  handle('subs:info', u => callMod('subscriptions', ['info', 'getInfo', 'fetch'], [u], () => fetchSub(u).catch(() => ({ count: 0, links: [], title: '', info: {} }))));
  handle('subs:update', id => callMod('subscriptions', ['update', 'refresh'], [id], { ok: false }));
  handle('subs:updateAll', () => callMod('subscriptions', ['updateAll', 'refreshAll'], [], { ok: false }));
  handleVal('sub:list', () => (cfg().subscriptions || []), []);
  handle('sub:add', d => { const c = cfg(); saveCfg({ subscriptions: (c.subscriptions || []).concat([Object.assign({ id: 'sub-' + Date.now().toString(36) }, d || {})]) }); return { ok: true }; });
  handle('sub:remove', id => { const c = cfg(); saveCfg({ subscriptions: (c.subscriptions || []).filter(x => String(x.id) !== String(id)) }); return { ok: true }; });

  handle('xray:connect', async s => {
    if (!coreValidCache.valid || Date.now() - coreValidCache.at > 60000) {
      if (!coreInfo().valid) { await ensureCore(true); if (!coreInfo().valid) return { ok: false, error: 'موتور اتصال در دسترس نیست' }; }
    }
    if (s) warmResolve(hostPort(s).host);
    const r = await callMod('xray', ['connect', 'start', 'startXray'], [s, M.logger && M.logger.send], { ok: false, error: 'ماژول اتصال نیست' });
    if (s && s.id) saveCfg({ activeServerId: s.id });
    setTimeout(() => { try { emit('connection:changed', M.xray && M.xray.getStatus ? M.xray.getStatus() : { connected: true, server: s }); } catch (e) {} }, 400);
    return r;
  });
  handle('xray:connectBest', async ex => {
    const list = (cfg().servers || []).filter(s => !ex || ex.indexOf(s.id) < 0);
    if (!list.length) return { ok: false, error: 'سروری نیست' };
    const res = await pingMany(list, 10, (s, ms) => emit('srv:progress', { id: s.id, ms }));
    let best = null, bv = 1e9;
    list.forEach(s => { const v = res[s.id]; if (v != null && v < bv) { bv = v; best = s; } });
    if (!best) best = list[0];
    if (!coreInfo().valid) { await ensureCore(true); if (!coreInfo().valid) return { ok: false, error: 'موتور اتصال در دسترس نیست' }; }
    warmResolve(hostPort(best).host);
    const r = await callMod('xray', ['connect', 'startXray'], [best, M.logger && M.logger.send], { ok: false });
    saveCfg({ activeServerId: best.id });
    return r;
  });
  handle('xray:disconnect', () => callMod('xray', ['disconnect', 'stop', 'stopXray'], [M.logger && M.logger.send], { ok: true }));
  handle('quality:test', async () => {
    try {
      if (M.xray && typeof M.xray.speedTestThroughTunnel === 'function') return await M.xray.speedTestThroughTunnel();
    } catch (e) { return { error: e.message }; }
    return { error: 'هسته در دسترس نیست' };
  });
  handleVal('xray:status', () => callMod('xray', ['status', 'getStatus'], [], { connected: false }), { connected: false });
  handleVal('xray:stats', () => callMod('xray', ['getStats', 'stats'], [], {}), {});

  handleVal('ip:info', async via => {
    const mod = await callMod('network', ['ipInfo', 'getIPInfo', 'locate'], [!!via], null);
    if (mod && (mod.ip || mod.query)) return mod;
    const j = await fetchJson('http://ip-api.com/json/?fields=status,country,countryCode,city,isp,org,as,query', 8000);
    if (j && j.status === 'success') return { ip: j.query, country: j.country, country_code: j.countryCode, countryCode: j.countryCode, city: j.city, isp: j.isp || j.org || j.as };
    return null;
  }, null);
  handle('speed:test', async () => {
    // تست واقعی از داخل تونل (نه پینگ ساده)
    try {
      if (M.xray && typeof M.xray.speedTestThroughTunnel === 'function') {
        const r = await M.xray.speedTestThroughTunnel();
        emit('speed:result', r);
        return r;
      }
    } catch (e) {
      emit('speed:result', { error: e.message, delay: null, download: null, upload: null });
      return { error: e.message, delay: null, download: null, upload: null };
    }
    return { error: 'هسته در دسترس نیست', delay: null, download: null, upload: null };
  });
  handle('speed:server', async s => {
    try {
      if (M.xray && typeof M.xray.speedTestServer === 'function') return await M.xray.speedTestServer(s, { upload: false, bytes: 3000000 });
    } catch (e) {}
    return { delay: await multiPing(s), download: null, upload: null };
  });
  handle('speed:all', async ids => {
    try {
      if (M.xray && typeof M.xray.speedTestAll === 'function') {
        await M.xray.speedTestAll(Array.isArray(ids) ? ids : [], (ch, d) => emit(ch, d));
        return { ok: true };
      }
    } catch (e) {
      emit('speed:progress', { type: 'done', cancelled: false, error: e.message });
      return { ok: false, error: e.message };
    }
    return { ok: false, error: 'هسته در دسترس نیست' };
  });
  handle('speed:cancelAll', () => { try { if (M.xray && M.xray.cancelSpeedAll) M.xray.cancelSpeedAll(); } catch (e) {} return true; });
  handleVal('stats:get', () => callMod('telemetry', ['stats', 'getStats'], [], {}), {});
  handleVal('stats:usage', () => uSummary(1), {});

  handleVal('gaming:catalog', () => gameCatalog(), []);
  handleVal('gaming:servers', k => gameServers(k), []);
  handleVal('gaming:health', async k => gameHealth(k, row => emit('gaming:health', row), 8), []);
  handleVal('gaming:best', async k => { const h = await gameHealth(k, null, 10); return h.find(x => x.ok) || null; }, null);
  handleVal('gaming:list', () => gameCatalog(), []);
  handle('gaming:testDns', async p => {
    const host = String((p && p.primary) || '').trim();
    if (!/^\d{1,3}(\.\d{1,3}){3}$/.test(host)) return { ok: false, error: 'آدرس DNS نامعتبر است' };
    try {
      if (M.dns && M.dns.probeDns) {
        const r = await M.dns.probeDns(host);
        return { ok: r && r.latency != null, latency: r ? r.latency : null, method: r ? r.method : null };
      }
    } catch (e) { return { ok: false, error: e.message }; }
    return { ok: false, error: 'ماژول DNS نیست' };
  });
  handle('gaming:setDns', p => {
    const cur = cfg();
    const src = p && typeof p === 'object' ? p : {};
    const mode = ['auto', 'custom', 'off'].indexOf(String(src.mode)) >= 0 ? src.mode : 'auto';
    saveCfg({ gameDns: { mode, primary: String(src.primary || '').trim(), secondary: String(src.secondary || '').trim(), name: String(src.name || '').trim() } });
    emit('config:changed', cfg());
    return { ok: true, gameDns: cfg().gameDns };
  });
  handle('gaming:activate', k => gameActivate(k));
  handle('gaming:deactivate', () => gameDeactivate());
  handleVal('gaming:pingTest', (g, i) => gamePing(typeof g === 'string' ? g : (g && g.game), i), { latency: null });
  handle('gaming:startMonitor', (g, i) => startGameMon(typeof g === 'string' ? g : (g && g.game), i));
  handle('gaming:stopMonitor', () => stopGameMon());
  handleVal('game:list', () => gameCatalog(), []);
  handleVal('game:ping', g => gamePing(g && g.game, g && g.index), { latency: null });

  handleVal('core:info', () => coreInfo(), {});
  handle('core:ensure', () => ensureCore(false));
  handle('core:download', () => ensureCore(true));
  handleVal('core:version', async () => { if (!coreInfo().valid) await ensureCore(true); return coreInfo().version || ''; }, '');
  handleVal('core:manifest', () => (M.corefetch && M.corefetch.remoteManifest ? M.corefetch.remoteManifest() : null), null);
  handleVal('core:pick', async () => {
    try {
      const r = await dialog.showOpenDialog(win, { title: mt('انتخاب هسته'), filters: [{ name: 'Executable', extensions: ['exe'] }], properties: ['openFile'] });
      if (r && !r.canceled && r.filePaths[0]) { await M.icons.setCorePath(r.filePaths[0], true); coreInfo(); return r.filePaths[0]; }
    } catch (e) {}
    return '';
  }, '');
  handle('core:setPath', async p => { try { const r = await M.icons.setCorePath(String(p || ''), true); coreInfo(); return { ok: true, path: r.path }; } catch (e) { return { ok: false, error: 'مسیر هسته معتبر نیست' }; } });
  handleVal('core:search', async () => {
    emit('core:search', { type: 'phase', text: 'جستجوی هسته…' });
    const results = scanCores();
    emit('core:search', { type: 'done', results, selected: corePath() });
    return results;
  }, []);
  handle('core:searchCancel', () => { emit('core:search', { type: 'idle' }); return true; });
  handle('core:openFolder', () => { try { const p = corePath(); shell.openPath(p ? path.dirname(p) : app.getPath('userData')); } catch (e) {} return true; });
  handleVal('core:remoteStatus', () => (M.corefetch && M.corefetch.state ? M.corefetch.state() : { at: 0, ok: false }), {});
  handle('core:remoteCheck', f => (M.corefetch && M.corefetch.check ? M.corefetch.check(!!f) : ensureCore(!!f)));
  handleVal('core:remoteManifest', () => (M.corefetch && M.corefetch.remoteManifest ? M.corefetch.remoteManifest() : null), null);

  handleVal('license:status', f => callMod('license', ['status', 'getStatus', 'current'], [!!f], () => ({ active: !!cfg().serial, serial: cfg().serial || '', type: 'free', used: 0, total: 0, expiresAt: null, daysLeft: null, exhausted: false, offline: false })), {});
  handle('license:activate', async s => {
    // خطای واقعی (سریال نامعتبر، دستگاه دیگر، قطع ارتباط) باید به رابط برسد
    try {
      if (!M.license || typeof M.license.activate !== 'function') return { ok: false, error: 'ماژول لایسنس بارگذاری نشد.' };
      const r = await M.license.activate(s);
      return Object.assign({ ok: true }, r || {});
    } catch (e) { return { ok: false, error: (e && e.message) || 'فعال‌سازی ناموفق بود.' }; }
  });
  handle('license:deactivate', () => callMod('license', ['deactivate', 'remove'], [], { ok: true }));
  handleVal('license:machineId', () => machineId(), '');
  handleVal('license:subUrl', () => subUrl(cfg().serial || ''), '');
  handle('license:openBot', () => openExt('https://ble.ir/netgozar_bot'));
  handleVal('license:quota', () => callMod('license', ['quota', 'usage'], [], {}), {});
  handle('license:reset', () => callMod('license', ['reset', 'resetMachine'], [], { ok: true }));
  handle('serial:activate', s => callMod('serial', ['activate'], [s], { ok: false }));
  handleVal('serial:status', () => callMod('serial', ['status'], [], {}), {});
  handle('cloud:sync', () => callMod('cloudsub', ['sync'], [], { ok: false }));
  handle('cloud:remove', () => callMod('cloudsub', ['remove', 'delete'], [], { ok: true }));

  handleVal('rules:get', () => Object.assign({ direct: [], proxy: [], block: [] }, cfg().rules || {}), {});
  handle('rules:save', d => { saveCfg({ rules: sanitizeRules(d) }); return { ok: true }; });
  handle('rules:import', () => callMod('rules', ['import'], [], { ok: false }));
  handleVal('rules:export', () => callMod('rules', ['export'], [], ''), '');
  handleVal('doctor:run', () => callMod('doctor', ['run', 'scan', 'check'], [], []), []);
  // تست مرحله‌به‌مرحلهٔ ارتباط با سایت (برای دکمهٔ «بررسی اتصال»)
  handleVal('net:resolve', () => resolveApiBase(), { ok: false });
  handleVal('net:check', async () => {
    try {
      const nc = require('./core/netcheck');
      const rep = await nc.run();
      // فقط مراحل قابل‌نمایش به رابط می‌رود؛ جزئیات فنی (IP/گواهی/آدرس) نگه داشته نمی‌شود
      return { ok: !!rep.ok, summary: nc.summary(rep), steps: nc.uiSteps(rep) };
    } catch (e) { return { ok: false, summary: 'بررسی ناموفق', steps: [] }; }
  }, { ok: false, steps: [] });
  handle('doctor:fix', id => callMod('doctor', ['fix', 'repair'], [id], { ok: false }));
  handle('doctor:fixAll', () => callMod('doctor', ['fixAll'], [], { ok: false }));
  handleVal('logs:get', () => callMod('logger', ['list', 'getLogs', 'read'], [], []), []);
  handle('logs:clear', () => callMod('logger', ['clear'], [], { ok: true }));

  handleVal('app:info', () => ({
    ok: true, name: 'NetGozar', version: app.getVersion(), platform: process.platform, arch: process.arch,
    electron: process.versions.electron, chrome: process.versions.chrome, node: process.versions.node,
    packaged: app.isPackaged, portable: !!process.env.PORTABLE_EXECUTABLE_DIR,
    isAdmin: isAdmin(), machineId: machineId(), encrypted: isEncrypted()
  }), {});
  handleVal('app:config', f => appConfig(!!f), {});
  handleVal('app:assets', () => ({ logo: assetUri('logo.png') || assetUri('icon.png'), icon: assetUri('icon.png'), tray: assetUri('tray.png') }), {});
  handleVal('app:brand', () => brand(), {});
  handleVal('brand:get', () => brand(), {});
  handleVal('app:isAdmin', () => isAdmin(), false);
  handleVal('app:openExternal', u => openExt(u), false);
  handle('app:openDataFolder', () => { try { shell.openPath(app.getPath('userData')); } catch (e) {} return true; });
  handle('app:openDataDir', () => { try { shell.openPath(app.getPath('userData')); } catch (e) {} return true; });
  handleVal('app:pickExe', async () => {
    try {
      const r = await dialog.showOpenDialog(win, { title: mt('انتخاب برنامه'), filters: [{ name: 'Executable', extensions: ['exe'] }], properties: ['openFile'] });
      if (r && !r.canceled && r.filePaths[0]) return r.filePaths[0];
    } catch (e) {}
    return '';
  }, '');
  handle('app:relaunchAdmin', () => relaunchAdmin());
  handle('app:setHotkeys', () => { bindShortcuts(); return { ok: true }; });
  handle('app:trayState', s => { refreshTray(s); return { ok: true }; });
  handle('app:quit', () => { reallyQuit(); return { ok: true }; });
  handleVal('app:ipcReport', () => ({ ok: true, registered: Array.from(registered).sort(), loadErrors, encrypted: isEncrypted() }), {});

  handleVal('support:diagnostics', () => callMod('doctor', ['diagnostics', 'collect', 'report'], [], () => ({
    machineId: machineId(), version: app.getVersion(), admin: isAdmin(), encrypted: isEncrypted(), core: coreInfo(), usage: uSummary(1)
  })), {});
  handle('support:saveLogs', () => callMod('logger', ['save', 'saveToFile', 'export'], [], { ok: false }));
  handle('backup:export', () => callMod('store', ['exportBackup', 'backupExport', 'export'], [], { ok: false }));
  handle('backup:import', d => callMod('store', ['importBackup', 'backupImport', 'import'], [d], { ok: false }));
  handleVal('device:profile', () => callMod('extras', ['deviceProfile', 'profile'], [], () => ({ machineId: machineId(), hostname: os.hostname(), platform: process.platform })), {});

  handle('update:check', async () => {
    try {
      if (M.update && typeof M.update.checkUpdate === 'function') return await M.update.checkUpdate((ch, d) => emit(ch, d), false);
      if (M.update && typeof M.update.check === 'function') return await M.update.check();
    } catch (e) { return { ok: false, error: e.message, phase: 'error' }; }
    return { ok: false, error: 'ماژول بروزرسانی در دسترس نیست', phase: 'error' };
  });
  handleVal('update:state', () => updState(), {});
  handle('update:download', async () => {
    try {
      if (M.update && typeof M.update.downloadUpdate === 'function') return await M.update.downloadUpdate((ch, d) => emit(ch, d), false);
    } catch (e) { return { ok: false, error: e.message, phase: 'error' }; }
    return { ok: false, error: 'ماژول بروزرسانی در دسترس نیست' };
  });
  handle('update:install', async () => {
    try { if (M.update && typeof M.update.installUpdate === 'function') return await M.update.installUpdate(); }
    catch (e) { return { ok: false, error: e.message }; }
    return { ok: false, error: 'ماژول بروزرسانی در دسترس نیست' };
  });
  handle('update:cancel', () => { try { if (M.update && M.update.cancelDownload) M.update.cancelDownload(); } catch (e) {} return true; });
  handle('update:skip', () => { try { if (M.update && M.update.skipVersion) M.update.skipVersion((ch, d) => emit(ch, d)); } catch (e) {} return true; });
  handle('update:openFolder', () => { try { shell.openPath(path.join(app.getPath('userData'), 'updates')); } catch (e) {} return true; });
  handleVal('telemetry:state', () => callMod('telemetry', ['state', 'getState', 'status'], [], { enabled: false }), {});
  handle('telemetry:setEnabled', v => callMod('telemetry', ['setEnabled', 'enable'], [!!v], { ok: true }));
  handle('telemetry:sync', f => callMod('telemetry', ['sync'], [!!f], { ok: false }));
  handleVal('lock:status', () => callMod('lock', ['status', 'getState'], [], { locked: false, hasPass: false }), {});
  handle('lock:unlock', p => callMod('lock', ['unlock', 'verify'], [p], { ok: false }));
  handle('lock:set', (p, c) => callMod('lock', ['set', 'setPass'], [p, c], { ok: false }));
  handle('lock:remove', c => callMod('lock', ['remove'], [c], { ok: false }));
  handle('lock:lock', () => callMod('lock', ['lock', 'lockNow'], [], { ok: true }));
  handle('lock:config', (a, m) => callMod('lock', ['config', 'setConfig'], [a, m], { ok: true }));
}
function sanitizeRules(d) {
  const o = { direct: [], proxy: [], block: [] };
  ['direct', 'proxy', 'block'].forEach(k => { if (d && Array.isArray(d[k])) o[k] = d[k].map(x => String(x).slice(0, 253)).slice(0, 20000); });
  return o;
}
function parseLinkObj(link) {
  link = String(link || '').trim();
  const id = 'sv-' + Date.now().toString(36) + Math.random().toString(36).slice(2, 6);
  try {
    if (link.indexOf('vmess://') === 0) {
      const j = JSON.parse(Buffer.from(link.slice(8), 'base64').toString('utf8'));
      return { id, name: j.ps || j.add, type: 'vmess', address: j.add, port: Number(j.port) || 443, uuid: j.id, alterId: Number(j.aid) || 0, network: j.net || 'tcp', country: '', raw: link };
    }
    if (/^(vless|trojan|ss):\/\//.test(link)) {
      const u = new URL(link);
      const params = {}; u.searchParams.forEach((v, k) => { params[k] = v; });
      return { id, name: decodeURIComponent((u.hash || '').replace(/^#/, '')) || u.hostname, type: u.protocol.replace(':', ''), address: u.hostname, port: Number(u.port) || 443, uuid: decodeURIComponent(u.username || ''), network: params.type || 'tcp', sni: params.sni || '', security: params.security || '', country: '', raw: link };
    }
  } catch (e) {}
  return null;
}
async function fetchSub(url) {
  const body = await httpText(url, 20000);
  let text = body;
  try { const dec = Buffer.from(body.trim(), 'base64').toString('utf8'); if (dec.indexOf('://') > 0) text = dec; } catch (e) {}
  const links = text.split(/\r?\n/).map(s => s.trim()).filter(s => /^(vless|vmess|trojan|ss):\/\//.test(s));
  return { count: links.length, links, title: '', info: {} };
}
/** آیا این آدرس برای دانلود آپدیت قابل اعتماد است؟ (https + دامنهٔ خودمان یا گیت‌هاب) */
function trustedDownload(url) {
  try {
    const u = new URL(String(url));
    if (u.protocol !== 'https:') return false;
    const h = u.hostname;
    return h === 'netgozar.top' || h.endsWith('.netgozar.top') || h === 'github.com' || h.endsWith('.githubusercontent.com');
  } catch (e) { return false; }
}

function openExt(url) {
  try {
    const u = new URL(String(url));
    if (['https:', 'http:', 'mailto:'].indexOf(u.protocol) < 0) return false;
    if (u.protocol !== 'mailto:' && !ALLOWED_HOSTS.some(h => u.hostname === h || u.hostname.endsWith('.' + h))) return false;
    shell.openExternal(u.toString()); return true;
  } catch (e) { return false; }
}
function relaunchAdmin(targetExe) {
  try {
    const { spawn } = require('child_process');
    const exe = targetExe || process.env.PORTABLE_EXECUTABLE_FILE || process.execPath;
    // مسیر داخل کوتیشن می‌رود تا فاصله در نام پوشه مشکلی نسازد
    const cmd = 'Start-Process -FilePath \'' + String(exe).replace(/'/g, "''") + '\' -ArgumentList \'--elevated\' -Verb RunAs';
    spawn('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command', cmd], { detached: true, stdio: 'ignore', windowsHide: true }).unref();
    setTimeout(() => { quitting = true; app.exit(0); }, 400);
    return { ok: true };
  } catch (e) { return { ok: false, error: e.message }; }
}
function wireEvents() {
  try {
    if (M.logger) {
      M.logger.send = function (ch, data) {
        try {
          if (ch === 'log' || ch === 'logger') emit('app:log', data); else emit(ch, data);
          if (ch === 'core:remote' && data) {
            const t = data.type;
            if (t === 'downloading') emit('core:search', { type: 'phase', text: 'در حال دانلود هسته… ' + (data.percent || 0) + '%' });
            else if (t === 'check') emit('core:search', { type: 'phase', text: 'بررسی هسته…' });
            else if (t === 'verify') emit('core:search', { type: 'phase', text: 'اعتبارسنجی هسته…' });
            else if (t === 'installed' || t === 'uptodate') { emit('core:search', { type: 'phase', text: 'موتور اتصال آماده است' }); coreInfo(); }
            else if (t === 'error') emit('core:search', { type: 'phase', text: 'خطا: ' + (data.message || '') });
          }
        } catch (e) {}
      };
      if (typeof M.logger.on === 'function') M.logger.on('log', l => emit('app:log', l));
    }
    if (M.xray && typeof M.xray.on === 'function') {
      M.xray.on('status', s => { refreshTray(s); emit('connection:changed', s); pushTrayStats(s); });
      M.xray.on('stats', s => emit('xray:stats', s));
    }
    if (M.update && typeof M.update.on === 'function') M.update.on('state', s => emit('update:state', s));
    if (M.license && typeof M.license.on === 'function') {
      M.license.on('changed', l => emit('license:changed', l));
      M.license.on('usage', u => emit('license:usage', u));
    }
    if (M.cloudsub && typeof M.cloudsub.on === 'function') M.cloudsub.on('sync', r => emit('cloud:sync', r));
    if (M.network && typeof M.network.on === 'function') M.network.on('speed', p => emit('speed:progress', p));
  } catch (e) {}
}

/* ================= راست‌کلیک + منوی ویرایش ================= */
function buildAppMenu() {
  try {
    Menu.setApplicationMenu(Menu.buildFromTemplate([
      { label: mt('ویرایش'), submenu: [
        { role: 'undo', label: mt('بازگردانی') }, { role: 'redo', label: mt('انجام دوباره') },
        { type: 'separator' },
        { role: 'cut', label: mt('بریدن') }, { role: 'copy', label: mt('کپی') },
        { role: 'paste', label: mt('چسباندن') }, { role: 'pasteAndMatchStyle', label: mt('چسباندن بدون قالب') },
        { role: 'delete', label: mt('حذف') }, { type: 'separator' },
        { role: 'selectAll', label: mt('انتخاب همه') }
      ] },
      { label: mt('نمایش'), submenu: [
        { role: 'reload', label: mt('بارگذاری مجدد') },
        { type: 'separator' },
        { role: 'resetZoom', label: mt('اندازهٔ واقعی') },
        { role: 'zoomIn', label: mt('بزرگ‌نمایی') },
        { role: 'zoomOut', label: mt('کوچک‌نمایی') },
        { type: 'separator' },
        { role: 'togglefullscreen', label: mt('تمام‌صفحه') }
      ] }
    ]));
  } catch (e) {}
}
function buildContextMenu() {
  if (!win || win.isDestroyed()) return;
  win.webContents.on('context-menu', (_e, params) => {
    const menu = new Menu();
    if (params.isEditable) {
      menu.append(new MenuItem({ role: 'undo', label: mt('بازگردانی') }));
      menu.append(new MenuItem({ role: 'redo', label: mt('انجام دوباره') }));
      menu.append(new MenuItem({ type: 'separator' }));
      menu.append(new MenuItem({ role: 'cut', label: mt('بریدن'), enabled: params.editFlags.canCut }));
      menu.append(new MenuItem({ role: 'copy', label: mt('کپی'), enabled: params.editFlags.canCopy }));
      menu.append(new MenuItem({ role: 'paste', label: mt('چسباندن'), enabled: params.editFlags.canPaste }));
      menu.append(new MenuItem({ role: 'delete', label: mt('حذف') }));
      menu.append(new MenuItem({ type: 'separator' }));
      menu.append(new MenuItem({ role: 'selectAll', label: mt('انتخاب همه') }));
    } else if (params.selectionText && params.selectionText.trim()) {
      menu.append(new MenuItem({ role: 'copy', label: mt('کپی متن') }));
      menu.append(new MenuItem({ type: 'separator' }));
      menu.append(new MenuItem({ label: mt('جستجو در سرورها'), click: () => emit('ui:search', String(params.selectionText).trim()) }));
    } else if (params.linkURL) {
      menu.append(new MenuItem({ label: mt('باز کردن لینک'), click: () => openExt(params.linkURL) }));
      menu.append(new MenuItem({ label: mt('کپی آدرس لینک'), click: () => { try { require('electron').clipboard.writeText(params.linkURL); } catch (e) {} } }));
    } else {
      menu.append(new MenuItem({ role: 'reload', label: mt('بارگذاری مجدد') }));
      menu.append(new MenuItem({ role: 'selectAll', label: mt('انتخاب همه') }));
    }
    if (menu.items.length) menu.popup({ window: win, x: params.x, y: params.y });
  });
}

/* ================= پنجره / سینی ================= */
function createWindow() {
  const b = cfg().winBounds || {};
  win = new BrowserWindow({
    width: Math.max(940, Number(b.width) || 1180), height: Math.max(620, Number(b.height) || 780),
    x: Number.isFinite(b.x) ? b.x : undefined, y: Number.isFinite(b.y) ? b.y : undefined,
    minWidth: 880, minHeight: 600, show: false, backgroundColor: '#04080f',
    title: 'NetGozar', icon: ICON, autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(ROOT, 'preload.js'), contextIsolation: true, nodeIntegration: false,
      sandbox: true, webSecurity: true, allowRunningInsecureContent: false, spellcheck: false,
      devTools: !app.isPackaged
    }
  });
  win.setMenuBarVisibility(false);
  buildContextMenu();
  win.webContents.setWindowOpenHandler(({ url }) => { openExt(url); return { action: 'deny' }; });
  win.webContents.on('will-navigate', (e, url) => { try { if (new URL(url).protocol !== 'file:') { e.preventDefault(); openExt(url); } } catch (x) { e.preventDefault(); } });
  win.webContents.on('will-attach-webview', e => e.preventDefault());
  // CSP سخت‌گیرانه به‌صورت هدر هم اعمال شود (علاوه بر متای صفحه)
  try {
    win.webContents.session.webRequest.onHeadersReceived((d, cb) => {
      cb({ responseHeaders: Object.assign({}, d.responseHeaders, {
        'Content-Security-Policy': ["default-src 'self'; img-src 'self' data: blob:; style-src 'self' 'unsafe-inline'; script-src 'self'; connect-src 'self' https:; font-src 'self' data:; object-src 'none'; base-uri 'none'; frame-ancestors 'none'"]
      }) });
    });
  } catch (e) {}
  win.webContents.on('render-process-gone', (_e, d) => {
    log('error', 'رندرر بسته شد: ' + (d && d.reason));
    if (!quitting && win && !win.isDestroyed()) setTimeout(() => { try { win.reload(); } catch (e) {} }, 700);
  });
  win.once('ready-to-show', () => { shown = true; if (!cfg().startMinimized) win.show(); flush(); });
  win.on('close', e => {
    if (quitting) return;
    if (cfg().closeToTray !== false) { e.preventDefault(); win.hide(); emit('lock:auto', 'minimize'); }
    else reallyQuit();
  });
  win.on('resize', debounce(saveBounds, 500));
  win.on('move', debounce(saveBounds, 500));
  win.on('closed', () => { win = null; });
  win.loadFile(RENDERER).catch(e => log('error', 'بارگذاری رابط: ' + e.message));
}
function saveBounds() { try { if (win && !win.isDestroyed() && !win.isMinimized()) saveCfg({ winBounds: win.getBounds() }); } catch (e) {} }
function debounce(fn, ms) { let t; return () => { clearTimeout(t); t = setTimeout(fn, ms); }; }
function showWindow() { if (!win || win.isDestroyed()) return createWindow(); if (win.isMinimized()) win.restore(); win.show(); win.focus(); }
function buildTray() {
  if (tray) return;
  try {
    let img = null;
    for (const p of [path.join(ROOT, 'assets', 'tray.png'), ICON]) { try { if (p && fs.existsSync(p)) { img = nativeImage.createFromPath(p); break; } } catch (e) {} }
    if (!img || img.isEmpty()) img = nativeImage.createEmpty();
    tray = new Tray(img);
    tray.setToolTip('NetGozar');
    refreshTray();
    tray.on('double-click', showWindow);
    tray.on('click', () => { if (win && win.isVisible() && win.isFocused()) win.hide(); else showWindow(); });
  } catch (e) {}
}
function fmtBytes(b) {
  b = Number(b) || 0;
  if (b < 1024) return b + ' B';
  if (b < 1048576) return (b / 1024).toFixed(1) + ' KB';
  if (b < 1073741824) return (b / 1048576).toFixed(1) + ' MB';
  return (b / 1073741824).toFixed(2) + ' GB';
}

/** آخرین وضعیت شناخته‌شده برای منوی تری */
let trayState = { connected: false, server: null, unhealthy: false, up: 0, down: 0 };

/** بعد از تغییر تنظیمات: منوی تری و عنوان‌ها با زبان تازه بازسازی شوند */
function afterCfgChange() {
  try { buildAppMenu(); } catch (e) {}
  try { refreshTray(); } catch (e) {}
  try { if (win && !win.isDestroyed()) win.setTitle('NetGozar'); } catch (e) {}
}

function trayStatusLine() {
  const st = trayState;
  if (st.connecting) return mt('در حال اتصال…');
  if (!st.connected) return mt('قطع — برای اتصال کلیک کن');
  const name = st.server && (st.server.name || st.server.address) ? String(st.server.name || st.server.address).slice(0, 40) : mt('سرور');
  return (st.unhealthy ? mt('متصل (ناپایدار) · ') : mt('متصل · ')) + name;
}

/** منوی تری: وضعیت زنده، اتصال/قطع، سریع‌ترین، تست سرعت، حالت هوشمند، مصرف و گزینه‌های بیشتر */
function refreshTray(st) {
  if (!tray) return;
  if (st && typeof st === 'object') {
    trayState.connected = !!st.connected;
    trayState.server = st.server || trayState.server;
    trayState.unhealthy = !!st.unhealthy;
    trayState.connecting = !!st.connecting;
    if (st.up != null) trayState.up = Number(st.up) || 0;
    if (st.down != null) trayState.down = Number(st.down) || 0;
  } else {
    try {
      const s = M.xray && M.xray.getStatus ? M.xray.getStatus() : null;
      if (s) {
        trayState.connected = !!s.connected;
        trayState.server = s.server || null;
        trayState.unhealthy = !!s.unhealthy;
        trayState.connecting = !!s.connecting;
        trayState.up = s.up || 0;
        trayState.down = s.down || 0;
      }
    } catch (e) {}
  }
  const on = trayState.connected;
  const smart = (cfg().routingMode || 'smart') === 'smart';
  const usage = uSummary(1);
  const items = [
    { label: trayStatusLine(), enabled: false },
    { type: 'separator' },
    on ? { label: mt('قطع اتصال'), click: () => trayDisconnect() }
       : { label: mt('اتصال'), click: () => trayConnect() },
    { label: mt('اتصال به سریع‌ترین سرور'), enabled: !on, click: () => trayBest() },
    { label: mt('تست سرعت'), enabled: on, click: () => traySpeed() },
    { type: 'separator' },
    { label: mt('حالت هوشمند'), type: 'checkbox', checked: smart, click: () => trayToggleRouting() },
    { label: mt('Kill Switch'), type: 'checkbox', checked: !!cfg().killSwitch, click: () => trayToggleKillSwitch() },
    { label: mt('پروکسی سیستم'), type: 'checkbox', checked: cfg().systemProxy !== false, click: () => trayToggleSysProxy() },
    { type: 'separator' },
    { label: mt('مصرف امروز: ') + (usage ? fmtBytes((usage.up || 0) + (usage.down || 0)) : '—'), enabled: false },
    { label: mt('نمایش برنامه'), click: showWindow },
    { label: mt('بررسی بروزرسانی'), click: () => trayUpdateCheck() },
    { type: 'separator' },
    { label: mt('خروج'), click: reallyQuit }
  ];
  try {
    tray.setContextMenu(Menu.buildFromTemplate(items));
    tray.setToolTip('NetGozar — ' + trayStatusLine() + (on ? '\n↑ ' + fmtBytes(trayState.up) + '  ↓ ' + fmtBytes(trayState.down) : ''));
  } catch (e) {}
}
/* ================= فرمان‌های تری (با رندرر همگام) ================= */
async function trayConnectToggle() { emit('tray:toggle'); }
async function trayConnect() {
  try {
    const c = cfg();
    const s = (c.servers || []).find(x => x.id === c.activeServerId) || (c.servers || [])[0];
    if (!s) { showWindow(); emit('ui:goto', 'servers'); return; }
    await M.xray.startXray(s, (ch, d) => emit(ch, d));
    refreshTray();
  } catch (e) { log('error', 'اتصال از تری: ' + e.message); refreshTray(); }
}
async function trayDisconnect() {
  try { await M.xray.stopXray((ch, d) => emit(ch, d)); refreshTray(); } catch (e) {}
}
async function trayBest() {
  try { await M.xray.connectBest([], (ch, d) => emit(ch, d)); refreshTray(); } catch (e) { log('warn', 'سریع‌ترین: ' + e.message); }
}
async function traySpeed() {
  try {
    const r = await M.xray.speedTestThroughTunnel();
    emit('speed:result', r);
    log('success', 'تست سرعت از تری: ' + (r.download != null ? r.download + ' Mbps' : 'ناموفق'));
    if (win && !win.isDestroyed()) { showWindow(); emit('ui:goto', 'home'); }
  } catch (e) { log('warn', 'تست سرعت از تری: ' + e.message); }
}
function trayToggleRouting() {
  const c = cfg();
  const next = (c.routingMode === 'smart') ? 'global' : 'smart';
  saveCfg({ routingMode: next });
  emit('config:changed', cfg());
  if (M.xray && M.xray.isConnected && M.xray.isConnected()) {
    emit('ui:reconnectNeeded');
    log('info', 'حالت مسیریابی: ' + (next === 'smart' ? 'هوشمند' : 'سراسری') + ' — برای اعمال دوباره وصل شو');
  }
  refreshTray();
}
function trayToggleKillSwitch() {
  const c = cfg();
  saveCfg({ killSwitch: !c.killSwitch });
  emit('config:changed', cfg());
  refreshTray();
}
function trayToggleSysProxy() {
  const c = cfg();
  saveCfg({ systemProxy: c.systemProxy === false });
  emit('config:changed', cfg());
  if (M.firewall && M.firewall.systemProxy) M.firewall.systemProxy(cfg().systemProxy !== false, cfg().httpPort).catch(() => {});
  refreshTray();
}
function trayUpdateCheck() {
  if (M.update && M.update.checkUpdate) M.update.checkUpdate((ch, d) => { emit(ch, d); refreshTray(); }, false);
}

function pushTrayStats(s) {
  // به رندرر هم بفرست تا حلقه و آمار همیشه یکسان با تری باشد
  if (s && (s.up != null || s.down != null)) emit('stats:total', { up: s.up || 0, down: s.down || 0 });
}

function bindShortcuts() {
  try { globalShortcut.unregisterAll(); } catch (e) {}
  const c = cfg(), hk = c.hotkeys || {};
  [[hk.window || c.hotkeyToggleWindow || 'CommandOrControl+Shift+N', () => { if (win && win.isVisible() && win.isFocused()) win.hide(); else showWindow(); }],
   [hk.connect || c.hotkeyToggleConnection || 'CommandOrControl+Shift+C', () => emit('tray:toggle')]]
    .forEach(([k, fn]) => { try { if (k) globalShortcut.register(k, fn); } catch (e) {} });
}
function harden() {
  try {
    const s = session.defaultSession;
    s.setPermissionRequestHandler((w, perm, cb) => cb(perm === 'clipboard-read' || perm === 'clipboard-sanitized-write'));
    s.setPermissionCheckHandler((_w, perm) => perm === 'clipboard-read' || perm === 'clipboard-sanitized-write');
  } catch (e) {}
}
async function reallyQuit() {
  if (quitting) return;
  quitting = true;
  stopGameMon();
  try { globalShortcut.unregisterAll(); } catch (e) {}
  try { uFlush(); } catch (e) {}
  const jobs = [];
  try { if (M.corefetch && M.corefetch.stop) M.corefetch.stop(); } catch (e) {}
  try { if (M.xray && M.xray.stopXray) jobs.push(Promise.resolve(M.xray.stopXray()).catch(() => {})); } catch (e) {}
  try { if (M.firewall && M.firewall.disable) jobs.push(Promise.resolve(M.firewall.disable()).catch(() => {})); } catch (e) {}
  try { await Promise.race([Promise.all(jobs), new Promise(r => setTimeout(r, 2500))]); } catch (e) {}
  try { if (tray) { tray.destroy(); tray = null; } } catch (e) {}
  app.exit(0);
}

app.whenReady().then(() => {
  // قبل از هر کار شبکه‌ای: اگر دسترسی مدیر نیست، یک بار با UAC دوباره بالا بیا
  try { ensureAdminStartup(); } catch (e) {}
  harden();
  try { if (M.firewall) { if (M.firewall.ksRemove) M.firewall.ksRemove().catch(() => {}); if (M.firewall.cleanupStaleProxy) M.firewall.cleanupStaleProxy().catch(() => {}); } } catch (e) {}
  buildAppMenu();
  wireEvents();
  /* ۱) اول ماژول‌ها ثبت کنند */
  try { if (core && typeof core.registerIpc === 'function') core.registerIpc({ ipcMain, handle, send: emit, log, cfg, saveCfg }); } catch (e) {}
  try { if (M.extras && typeof M.extras.register === 'function') M.extras.register({ ipcMain, handle, send: emit }); } catch (e) {}
  Object.keys(M).forEach(n => {
    const m = M[n]; if (!m) return;
    ['registerIpc', 'register', 'ipc', 'bindIpc', 'attach'].forEach(k => {
      if (typeof m[k] === 'function') { try { m[k]({ ipcMain, handle, send: emit, log, cfg, saveCfg }); } catch (e) { try { m[k](); } catch (x) {} } }
    });
  });
  /* ۲) بعد کانال‌های اصلی بازنویسی کنند — این ترتیب باگ [object Object] را رفع می‌کند */
  registerAll();
  // آدرس API را قبل از هر درخواست رابط کاربری بررسی و در صورت نیاز اصلاح کن
  try { resolveApiBase().then(r => { if (r && r.failed) log('warn', 'هیچ آدرسی برای سرویس پاسخ نداد — بررسی اتصال لازم است'); }).catch(() => {}); } catch (e) {}
  loadErrors.forEach(e => log('warn', 'ماژول: ' + e.module + ' — ' + e.error));
  log('info', 'هندلرها: ' + registered.size);
  createWindow();
  buildTray();
  setInterval(() => { try { refreshTray(); } catch (e) {} }, 5000);
  setInterval(() => { try { refreshTray(); } catch (e) {} }, 30000);
  bindShortcuts();
  startStats();
  listAdapters(true).catch(() => {});
  [M.lock, M.corefetch].forEach(m => { try { if (m && m.start) m.start(); } catch (e) {} });
  try { if (M.telemetry && M.telemetry.start) M.telemetry.start(); } catch (e) {}
  setTimeout(() => { if (!coreInfo().valid) ensureCore(true); }, 1800);
  setTimeout(() => { (cfg().servers || []).slice(0, 12).forEach(s => warmResolve(hostPort(s).host)); }, 2500);
  log('success', 'برنامه آماده است · نسخه ' + app.getVersion());
});

app.on('second-instance', showWindow);
app.on('activate', showWindow);
app.on('window-all-closed', () => { if (cfg().closeToTray === false) reallyQuit(); });
app.on('before-quit', () => { quitting = true; });
app.on('web-contents-created', (_e, wc) => {
  wc.on('will-navigate', (e, url) => { try { if (new URL(url).protocol !== 'file:') { e.preventDefault(); openExt(url); } } catch (x) { e.preventDefault(); } });
  wc.setWindowOpenHandler(({ url }) => { openExt(url); return { action: 'deny' }; });
});
process.on('uncaughtException', e => log('error', 'uncaught: ' + (e && e.message)));
process.on('unhandledRejection', e => log('warn', 'unhandled: ' + ((e && e.message) || e)));