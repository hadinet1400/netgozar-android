'use strict';
const fs = require('fs');
const path = require('path');
const { app } = require('electron');
const { execFile } = require('child_process');

const KEEP_DAYS = 420;
let file = null, db = null, dirty = false, saveT = null;
let prev = { up: 0, down: 0, t: 0 };
let appsCache = { at: 0, list: [] };
let ifaceCache = { at: 0, rx: 0, tx: 0, has: false };
let session = { up: 0, down: 0, t: 0 };
let ports = { socks: 10808, http: 10809 };

function ps(cmd, timeout) {
  return new Promise(res => {
    try {
      execFile('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command', cmd],
        { windowsHide: true, timeout: timeout || 9000, encoding: 'utf8' },
        (e, so) => res(e ? '' : String(so || '')));
    } catch (e) { res(''); }
  });
}
function dayKey(ts) {
  const d = new Date(ts || Date.now());
  const p = n => String(n).padStart(2, '0');
  return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate());
}
function blank() { return { up: 0, down: 0, servers: {}, apps: {}, iface: { rx: 0, tx: 0 }, seconds: 0, sessions: 0 }; }

function load() {
  if (db) return db;
  try { file = path.join(app.getPath('userData'), 'usage.json'); }
  catch (e) { file = path.join(process.cwd(), 'usage.json'); }
  try { db = JSON.parse(fs.readFileSync(file, 'utf8')); } catch (e) { db = null; }
  if (!db || typeof db !== 'object') db = { v: 1, days: {}, totals: { up: 0, down: 0, since: Date.now() } };
  if (!db.days) db.days = {};
  if (!db.totals) db.totals = { up: 0, down: 0, since: Date.now() };
  return db;
}
function mark() {
  dirty = true;
  if (saveT) return;
  saveT = setTimeout(() => { saveT = null; flush(); }, 4000);
}
function flush() {
  if (!dirty || !file) return;
  try {
    prune();
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, JSON.stringify(db));
    dirty = false;
  } catch (e) {}
}
function prune() {
  const ks = Object.keys(db.days).sort();
  while (ks.length > KEEP_DAYS) delete db.days[ks.shift()];
}
function day(k) { load(); if (!db.days[k]) db.days[k] = blank(); return db.days[k]; }

function setPorts(p) {
  if (!p) return;
  ports.socks = Number(p.socks) || ports.socks;
  ports.http = Number(p.http) || ports.http;
}

async function appList() {
  if (Date.now() - appsCache.at < 5000) return appsCache.list;
  const cmd = "$ErrorActionPreference='SilentlyContinue';" +
    "Get-NetTCPConnection -State Established -RemotePort " + ports.socks + "," + ports.http +
    " | Group-Object OwningProcess | ForEach-Object {" +
    "$n=(Get-Process -Id $_.Name -ErrorAction SilentlyContinue).ProcessName;" +
    "if($n){[PSCustomObject]@{name=$n;conns=$_.Count}} } | ConvertTo-Json -Compress";
  const out = await ps(cmd, 9000);
  let list = [];
  if (out && out.trim()) {
    try {
      let a = JSON.parse(out.trim());
      if (!Array.isArray(a)) a = [a];
      list = a.filter(x => x && x.name).map(x => ({ name: String(x.name), conns: Number(x.conns) || 1 }));
    } catch (e) {}
  }
  appsCache = { at: Date.now(), list };
  return list;
}

async function sampleIface(d) {
  if (Date.now() - ifaceCache.at < 10000) return;
  const cmd = "$ErrorActionPreference='SilentlyContinue';" +
    "Get-NetAdapterStatistics | Where-Object {$_.ReceivedBytes -gt 0 -or $_.SentBytes -gt 0}" +
    " | Select-Object Name,ReceivedBytes,SentBytes | ConvertTo-Json -Compress";
  const out = await ps(cmd, 9000);
  let rx = 0, tx = 0, ok = false;
  if (out && out.trim()) {
    try {
      let a = JSON.parse(out.trim());
      if (!Array.isArray(a)) a = [a];
      a.forEach(x => {
        if (!x) return;
        if (/loopback|isatap|teredo/i.test(String(x.Name || ''))) return;
        rx += Number(x.ReceivedBytes) || 0;
        tx += Number(x.SentBytes) || 0;
        ok = true;
      });
    } catch (e) {}
  }
  if (!ok) { ifaceCache.at = Date.now(); return; }
  if (ifaceCache.has) {
    let dr = rx - ifaceCache.rx, dt = tx - ifaceCache.tx;
    if (dr < 0 || dr > 5e10) dr = 0;
    if (dt < 0 || dt > 5e10) dt = 0;
    if (dr || dt) { d.iface.rx += dr; d.iface.tx += dt; mark(); }
  }
  ifaceCache = { at: Date.now(), rx, tx, has: true };
}

function attribute(du, dd, d, list) {
  if (!list.length) {
    const k = 'نامشخص';
    if (!d.apps[k]) d.apps[k] = { up: 0, down: 0, conns: 0 };
    d.apps[k].up += du; d.apps[k].down += dd;
    return;
  }
  const total = list.reduce((a, b) => a + (b.conns || 1), 0) || 1;
  list.forEach(a => {
    const w = (a.conns || 1) / total;
    const k = a.name;
    if (!d.apps[k]) d.apps[k] = { up: 0, down: 0, conns: 0 };
    d.apps[k].up += Math.round(du * w);
    d.apps[k].down += Math.round(dd * w);
    d.apps[k].conns = Math.max(d.apps[k].conns || 0, a.conns || 1);
  });
}

async function tick(st) {
  load();
  const now = Date.now();
  const connected = !!(st && st.connected);
  const up = Number(st && st.up) || 0;
  const down = Number(st && st.down) || 0;
  const srv = (st && st.server) || null;
  const d = day(dayKey(now));

  if (connected) {
    if (!prev.t) { d.sessions++; session = { up: 0, down: 0, t: now }; mark(); }
    else if (up >= prev.up && down >= prev.down) {
      const du = up - prev.up, dd = down - prev.down;
      if (du > 0 || dd > 0) {
        d.up += du; d.down += dd;
        db.totals.up += du; db.totals.down += dd;
        session.up += du; session.down += dd;
        const sid = String((srv && (srv.id || srv.address)) || 'unknown');
        const sname = String((srv && (srv.name || srv.address)) || 'نامشخص');
        if (!d.servers[sid]) d.servers[sid] = { name: sname, up: 0, down: 0 };
        d.servers[sid].name = sname;
        d.servers[sid].up += du;
        d.servers[sid].down += dd;
        attribute(du, dd, d, await appList());
        mark();
      }
      d.seconds += Math.max(0, Math.round((now - prev.t) / 1000));
    }
    prev = { up, down, t: now };
  } else if (prev.t) {
    prev = { up: 0, down: 0, t: 0 };
    session = { up: 0, down: 0, t: 0 };
  }
  await sampleIface(d);
  return { up: session.up, down: session.down, seconds: d.seconds };
}

function rangeKeys(n) {
  const out = [], now = new Date();
  for (let i = n - 1; i >= 0; i--) {
    out.push(dayKey(new Date(now.getFullYear(), now.getMonth(), now.getDate() - i).getTime()));
  }
  return out;
}
function summary(n) {
  load();
  const keys = rangeKeys(Math.max(1, Math.min(400, Number(n) || 1)));
  const agg = {
    days: keys.length, up: 0, down: 0, ifaceRx: 0, ifaceTx: 0,
    seconds: 0, sessions: 0, servers: {}, apps: {}, series: []
  };
  keys.forEach(k => {
    const d = db.days[k];
    if (!d) { agg.series.push({ day: k, up: 0, down: 0, ifaceRx: 0, ifaceTx: 0 }); return; }
    agg.up += d.up || 0; agg.down += d.down || 0;
    agg.ifaceRx += (d.iface && d.iface.rx) || 0;
    agg.ifaceTx += (d.iface && d.iface.tx) || 0;
    agg.seconds += d.seconds || 0; agg.sessions += d.sessions || 0;
    Object.keys(d.servers || {}).forEach(id => {
      const s = d.servers[id];
      const t = agg.servers[id] || (agg.servers[id] = { name: s.name, up: 0, down: 0 });
      t.up += s.up || 0; t.down += s.down || 0; if (s.name) t.name = s.name;
    });
    Object.keys(d.apps || {}).forEach(a => {
      const s = d.apps[a];
      const t = agg.apps[a] || (agg.apps[a] = { up: 0, down: 0, conns: 0 });
      t.up += s.up || 0; t.down += s.down || 0; t.conns = Math.max(t.conns, s.conns || 0);
    });
    agg.series.push({ day: k, up: d.up || 0, down: d.down || 0, ifaceRx: (d.iface && d.iface.rx) || 0, ifaceTx: (d.iface && d.iface.tx) || 0 });
  });
  agg.servers = Object.keys(agg.servers).map(id => Object.assign({ id }, agg.servers[id]))
    .sort((a, b) => (b.up + b.down) - (a.up + a.down));
  agg.apps = Object.keys(agg.apps).map(name => Object.assign({ name }, agg.apps[name]))
    .sort((a, b) => (b.up + b.down) - (a.up + a.down));
  agg.allTime = { up: db.totals.up || 0, down: db.totals.down || 0, since: db.totals.since };
  agg.session = { up: session.up, down: session.down, seconds: session.t ? Math.round((Date.now() - session.t) / 1000) : 0 };
  return agg;
}
function today() { return summary(1); }
function week() { return summary(7); }
function month() { return summary(30); }
function liveApps() { return appList(); }
function reset() {
  load();
  db = { v: 1, days: {}, totals: { up: 0, down: 0, since: Date.now() } };
  prev = { up: 0, down: 0, t: 0 };
  session = { up: 0, down: 0, t: 0 };
  ifaceCache = { at: 0, rx: 0, tx: 0, has: false };
  dirty = true; flush();
  return { ok: true };
}
function exportAll() { load(); flush(); return JSON.parse(JSON.stringify(db)); }

module.exports = {
  tick, summary, today, week, month, liveApps, reset, exportAll, setPorts, flush,
  file: () => file
};