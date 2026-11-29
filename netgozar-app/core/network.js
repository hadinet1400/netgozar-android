// core/network.js — IP + Speed + Stats gRPC
const net = require('net');
const http2 = require('http2');
const logger = require('./logger');
const store = require('./store');

async function getPublicIP(sess) {
  const { session, net: enet } = require('electron');
  const fetchFn = sess ? (typeof sess.fetch === 'function' ? sess.fetch.bind(sess) : enet.fetch) : enet.fetch;
  for (const url of ['https://api.ipify.org', 'https://ifconfig.me/ip', 'https://icanhazip.com']) {
    try { const ac = new AbortController(); const t = setTimeout(() => ac.abort(), 9000); const r = await fetchFn(url, { signal: ac.signal, headers: { 'User-Agent': 'NetGozar' } }); clearTimeout(t); const text = (await r.text()).trim(); if (/^\d{1,3}(\.\d{1,3}){3}$/.test(text)) return text; } catch {}
  }
  return null;
}

async function getIPInfo(viaTunnel = false) {
  const { session, net: enet } = require('electron');
  let sess;
  if (viaTunnel) {
    const c = store.load();
    if (!global._tunnelSession) { global._tunnelSession = session.fromPartition('ng-tunnel'); }
    await global._tunnelSession.setProxy({ proxyRules: `127.0.0.1:${c.httpPort}`, proxyBypassRules: '' });
    sess = global._tunnelSession;
  } else {
    if (!global._directSession) { global._directSession = session.fromPartition('ng-direct'); await global._directSession.setProxy({ mode: 'direct' }); }
    sess = global._directSession;
  }
  const ip = await getPublicIP(sess);
  if (!ip) return { ip: null, country: null, countryCode: null };
  try {
    const fetchFn = typeof sess.fetch === 'function' ? sess.fetch.bind(sess) : enet.fetch;
    const ac = new AbortController(); const t = setTimeout(() => ac.abort(), 9000);
    const r = await fetchFn(`http://ip-api.com/json/${ip}?fields=status,country,countryCode,query`, { signal: ac.signal, headers: { 'User-Agent': 'NetGozar' } });
    clearTimeout(t); const j = await r.json();
    if (j?.status === 'success') return { ip: j.query || ip, country: j.country, countryCode: j.countryCode };
  } catch {}
  return { ip, country: null, countryCode: null };
}

function tcpPing(host, port) {
  return new Promise(res => {
    const t = Date.now(), s = new net.Socket(); s.setTimeout(2500);
    s.once('connect', () => { s.destroy(); res(Date.now() - t); });
    s.once('timeout', () => { s.destroy(); res(null); });
    s.once('error', () => { s.destroy(); res(null); });
    s.connect(+port, host);
  });
}

function freePort() {
  return new Promise((res, rej) => { const s = net.createServer(); s.once('error', rej); s.listen(0, '127.0.0.1', () => { const p = s.address().port; s.close(() => res(p)); }); });
}

function portFree(port) {
  return new Promise(res => { const s = net.createServer(); s.once('error', () => res(false)); s.listen(+port, '127.0.0.1', () => s.close(() => res(true))); });
}

/* ---- gRPC Stats ---- */
const pbV = n => { const b = []; let v = BigInt(n); while (v > 127n) { b.push(Number(v & 127n) | 128); v >>= 7n; } b.push(Number(v)); return Buffer.from(b); };
const pbS = (f, s) => { const v = Buffer.from(s, 'utf8'); return Buffer.concat([Buffer.from([(f << 3) | 2]), pbV(v.length), v]); };
const pbB = (f, b) => Buffer.concat([Buffer.from([(f << 3) | 0]), pbV(b ? 1 : 0)]);
function pbParse(buf) {
  const out = []; let i = 0;
  while (i < buf.length) { const key = buf[i++], f = key >> 3, wt = key & 7; if (wt === 0) { let v = 0n, sh = 0n; while (i < buf.length) { const b = buf[i++]; v |= BigInt(b & 127) << sh; if (!(b & 128)) break; sh += 7n; } out.push({ f, t: 0, v: Number(v) }); } else if (wt === 2) { let len = 0, sh = 0; while (i < buf.length) { const b = buf[i++]; len |= (b & 127) << sh; if (!(b & 128)) break; sh += 7; } out.push({ f, t: 2, v: buf.slice(i, i + len) }); i += len; } else if (wt === 5) i += 4; else if (wt === 1) i += 8; else break; }
  return out;
}
function grpcQuery(port, method, payload, timeout = 4000) {
  return new Promise((res, rej) => {
    let done = false, client, timer = null;
    const fin = (e, v) => { if (done) return; done = true; if (timer) clearTimeout(timer); try { client.close(); } catch {} e ? rej(e) : res(v); };
    try { client = http2.connect(`http://127.0.0.1:${port}`); } catch (e) { return rej(e); }
    timer = setTimeout(() => fin(new Error('timeout')), timeout);
    client.on('error', e => fin(e));
    const req = client.request({ ':method': 'POST', ':path': `/xray.app.stats.command.StatsService/${method}`, 'content-type': 'application/grpc', te: 'trailers' });
    let buf = Buffer.alloc(0);
    req.on('data', d => buf = Buffer.concat([buf, d]));
    req.on('error', e => fin(e));
    req.on('end', () => { const msgs = []; let i = 0; while (i + 5 <= buf.length) { const len = buf.readUInt32BE(i + 1); if (i + 5 + len > buf.length) break; msgs.push(buf.slice(i + 5, i + 5 + len)); i += 5 + len; } fin(null, msgs); });
    req.end(Buffer.concat([Buffer.from([0, 0, 0, 0, payload.length]), payload]));
  });
}
async function readStats(port) {
  const msgs = await grpcQuery(port, 'QueryStats', Buffer.concat([pbS(1, 'inbound>>>'), pbB(2, false)]));
  let up = 0, down = 0;
  for (const m of msgs) for (const f of pbParse(m)) if (f.f === 1 && f.t === 2) { const st = pbParse(f.v); const name = (st.find(x => x.f === 1)?.v || Buffer.alloc(0)).toString('utf8'); const val = st.find(x => x.f === 2)?.v || 0; if (name.includes('>>>uplink')) up += val; else if (name.includes('>>>downlink')) down += val; }
  return { up, down };
}

module.exports = { getPublicIP, getIPInfo, tcpPing, freePort, portFree, readStats };