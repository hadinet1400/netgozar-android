// core/dns.js — DNS مدیریت + تست UDP/TCP
const dgram = require('dgram');
const net = require('net');
const crypto = require('crypto');
const logger = require('./logger');
const store = require('./store');
const fw = require('./firewall');

const normIp = ip => String(ip || '').replace(/\s+/g, '');
const isIPv4 = ip => /^(\d{1,3}\.){3}\d{1,3}$/.test(ip) && ip.split('.').every(x => +x >= 0 && +x <= 255);

async function getInterfaces() {
  const r = await fw.ps('Get-NetAdapter | Where-Object {$_.Status -eq "Up"} | Select-Object -ExpandProperty Name | ConvertTo-Json -Compress');
  try { const j = JSON.parse(r.stdout || '[]'); return Array.isArray(j) ? j : [j]; } catch { return []; }
}

async function setDns(p1, p2, adapter = null) {
  p1 = normIp(p1); p2 = normIp(p2);
  if (!isIPv4(p1)) throw new Error('IP اول معتبر نیست: ' + p1);
  if (p2 && !isIPv4(p2)) throw new Error('IP دوم معتبر نیست: ' + p2);
  let list = await getInterfaces();
  if (adapter) list = list.filter(n => n === adapter);
  if (!list.length) throw new Error('کارت شبکه فعال پیدا نشد.');
  for (const n of list) {
    const a = await fw.run('netsh', ['interface', 'ip', 'set', 'dns', `name=${n}`, 'static', p1, 'primary', 'validate=no']);
    if (a.code !== 0) throw new Error(a.stderr || 'تنظیم DNS ناموفق');
    if (p2) await fw.run('netsh', ['interface', 'ip', 'add', 'dns', `name=${n}`, p2, 'index=2', 'validate=no']);
  }
  await flushDns();
}

async function resetDns(adapter = null) {
  let list = await getInterfaces();
  if (adapter) list = list.filter(n => n === adapter);
  for (const n of list) await fw.run('netsh', ['interface', 'ip', 'set', 'dns', `name=${n}`, 'source=dhcp']);
  await flushDns();
}

async function flushDns() { await fw.run('ipconfig', ['/flushdns']); }

function dnsPacket(host, id) {
  const h = Buffer.alloc(12);
  h.writeUInt16BE(id, 0); h.writeUInt16BE(0x0100, 2); h.writeUInt16BE(1, 4);
  const labels = host.split('.').map(p => { const b = Buffer.alloc(1 + p.length); b.writeUInt8(p.length, 0); b.write(p, 1); return b; });
  return Buffer.concat([h, ...labels, Buffer.from([0, 0, 1, 0, 1])]);
}

function udpProbe(ip, timeout) {
  return new Promise(res => {
    const id = crypto.randomInt(0, 65536), pkt = dnsPacket('google.com', id), t0 = Date.now();
    let sock, timer = null, done = false;
    const fin = v => { if (done) return; done = true; if (timer) clearTimeout(timer); try { sock.close(); } catch {} res(v); };
    try { sock = dgram.createSocket({ type: 'udp4', reuseAddr: true }); } catch { return res(null); }
    timer = setTimeout(() => fin(null), timeout);
    sock.on('message', m => { if (m.length >= 12 && m.readUInt16BE(0) === id) fin(Date.now() - t0); });
    sock.on('error', () => fin(null));
    try { sock.send(pkt, 53, ip, e => { if (e) fin(null); }); } catch { fin(null); }
  });
}

function tcpProbe(ip, timeout) {
  return new Promise(res => {
    const id = crypto.randomInt(0, 65536), q = dnsPacket('google.com', id), t0 = Date.now();
    const payload = Buffer.concat([Buffer.from([0, q.length]), q]);
    const s = new net.Socket(); let timer = null, done = false, acc = Buffer.alloc(0);
    const fin = v => { if (done) return; done = true; if (timer) clearTimeout(timer); try { s.destroy(); } catch {} res(v); };
    timer = setTimeout(() => fin(null), timeout);
    s.once('connect', () => { try { s.write(payload); } catch { fin(null); } });
    s.on('data', d => { acc = Buffer.concat([acc, d]); if (acc.length >= 2) { const len = acc.readUInt16BE(0); if (acc.length >= 2 + len) { const m = acc.slice(2, 2 + len); if (m.length >= 12 && m.readUInt16BE(0) === id) fin(Date.now() - t0); } } });
    s.once('error', () => fin(null)); s.once('close', () => fin(null));
    try { s.connect(53, ip); } catch { fin(null); }
  });
}

async function dnsTestAllow(on) {
  const n = 'NetGozar-DNSTest';
  if (on) await fw.run('netsh', ['advfirewall', 'firewall', 'add', 'rule', `name=${n}`, 'dir=out', 'action=allow', `program=${process.execPath}`, 'enable=yes', 'profile=any']);
  else await fw.run('netsh', ['advfirewall', 'firewall', 'delete', 'rule', `name=${n}`]);
}

async function probeDns(server) {
  const ip = normIp(server);
  if (!isIPv4(ip)) return { latency: null, method: null, error: 'IP نامعتبر' };
  let t = await udpProbe(ip, 2000); if (t != null) return { latency: t, method: 'udp' };
  t = await udpProbe(ip, 2000); if (t != null) return { latency: t, method: 'udp' };
  t = await tcpProbe(ip, 2500); if (t != null) return { latency: t, method: 'tcp' };
  return { latency: null, method: null, error: 'پاسخ نداد' };
}

async function testDnsLatency(server) {
  const ks = fw.isKsActive();
  if (ks) await dnsTestAllow(true).catch(() => {});
  try { return await probeDns(server); } finally { if (ks) await dnsTestAllow(false).catch(() => {}); }
}

let dnsBusy = false;
async function testAllDns(sendFn) {
  if (dnsBusy) throw new Error('تست DNS در حال اجراست.');
  dnsBusy = true;
  const c = store.load(), out = [], q = [...c.dnsProviders], total = q.length;
  const ks = fw.isKsActive();
  if (ks) await dnsTestAllow(true).catch(() => {});
  sendFn('dns:progress', { type: 'start', total });
  let done = 0;
  try {
    await Promise.all(Array.from({ length: 8 }, async () => {
      while (q.length) {
        const p = q.shift();
        const r = await probeDns(p.primary);
        out.push({ id: p.id, name: p.name, primary: p.primary, secondary: p.secondary, tag: p.tag, category: p.category, ...r });
        sendFn('dns:progress', { type: 'result', id: p.id, done: ++done, total, latency: r.latency, method: r.method, error: r.error });
      }
    }));
  } finally {
    if (ks) await dnsTestAllow(false).catch(() => {});
    dnsBusy = false;
    sendFn('dns:progress', { type: 'done' });
  }
  out.sort((a, b) => (a.latency ?? 99999) - (b.latency ?? 99999));
  logger.log('success', `تست DNS: ${out.filter(x => x.latency != null).length}/${total} موفق`);
  return out;
}

module.exports = { normIp, isIPv4, setDns, resetDns, flushDns, testDnsLatency, testAllDns, probeDns, getInterfaces };