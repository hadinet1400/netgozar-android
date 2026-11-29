// core/xray.js — اتصال + قطع + کانفیگ + watchdog + speed test
const fs = require('fs');
const path = require('path');
const cp = require('child_process');
const net = require('net');
const { session, net: enet } = require('electron');
const logger = require('./logger');
const store = require('./store');
const icons = require('./icons');
const fw = require('./firewall');
const network = require('./network');
const rules = require('./rules');
const license = require('./license');

let xray = null, connectedServer = null, startedAt = null;
let connecting = false, statTimer = null, wdTimer = null, wdFails = 0;
let liveStats = { up: 0, down: 0, upRate: 0, downRate: 0 };
let lastError = '';
let unhealthy = false;
const bus = new Map();
function on(ev, fn) { if (typeof fn !== 'function') return () => {}; if (!bus.has(ev)) bus.set(ev, new Set()); bus.get(ev).add(fn); return () => { try { bus.get(ev).delete(fn); } catch (e) {} }; }
function fire(ev, data) { const s = bus.get(ev); if (!s) return; s.forEach(fn => { try { fn(data); } catch (e) {} }); }
function status() {
  const c = store.load();
  return {
    connected: !!xray, server: connectedServer, startedAt, connecting,
    unhealthy: !!unhealthy, lastError: lastError || '',
    up: liveStats.up || 0, down: liveStats.down || 0,
    upRate: liveStats.upRate || 0, downRate: liveStats.downRate || 0,
    killSwitchActive: fw.isKsActive(), apiPort: c.apiPort,
    xrayPath: icons.coreExe(), xrayExists: icons.realExe(icons.coreExe()),
    gameMode: !!c.gameMode?.enabled, routingMode: c.routingMode || 'smart'
  };
}
function pushStatus(extra) {
  const st = Object.assign(status(), extra || {});
  fire('status', st);
  try { if (logger.pushStatus) logger.pushStatus(st); } catch (e) {}
  return st;
}
let usage = {};
let speedAllRunning = false, speedAllCancel = false;

try { usage = store.load().usage || {}; } catch {}

function killProc(p) {
  if (!p || p.exitCode != null) return;
  try { cp.execFileSync('taskkill', ['/pid', String(p.pid), '/T', '/F'], { windowsHide: true }); } catch {}
}

/* ---------------- Outbound builder ---------------- */
function outbound(s) {
  const nw = (s.network || 'tcp').toLowerCase();
  let sec = (s.security || 'none').toLowerCase();
  if (s.pbk || sec === 'reality') sec = 'reality';
  const st = { network: nw, security: sec };
  if (sec === 'tls') {
    st.tlsSettings = { serverName: s.sni || s.host || s.address, allowInsecure: !!s.allowInsecure, fingerprint: s.fp || 'chrome' };
    if (s.alpn) st.tlsSettings.alpn = String(s.alpn).split(',').filter(Boolean);
  }
  if (sec === 'reality') {
    if (!s.pbk) throw new Error('کلید Reality (pbk) نیست.');
    st.realitySettings = { serverName: s.sni || s.address, fingerprint: s.fp || 'chrome', publicKey: s.pbk, shortId: s.sid || '', spiderX: s.spx || '' };
  }
  if (nw === 'tcp' && s.headerType === 'http') st.tcpSettings = { header: { type: 'http', request: { path: [s.path || '/'], headers: s.host ? { Host: [s.host] } : {} } } };
  if (nw === 'ws') st.wsSettings = { path: s.path || '/', headers: s.host ? { Host: s.host } : {} };
  if (nw === 'grpc') st.grpcSettings = { serviceName: s.path || '', multiMode: s.mode === 'multi' };
  if (nw === 'httpupgrade') st.httpupgradeSettings = { path: s.path || '/', host: s.host || '' };
  if (nw === 'xhttp' || nw === 'splithttp') { st.network = 'xhttp'; st.xhttpSettings = { path: s.path || '/', host: s.host || '', mode: s.mode || 'auto' }; }
  if (nw === 'h2' || nw === 'http') { st.network = 'h2'; st.httpSettings = { path: s.path || '/', host: s.host ? [s.host] : [] }; }

  let o;
  if (s.type === 'vless') o = { protocol: 'vless', settings: { vnext: [{ address: s.address, port: +s.port, users: [{ id: s.uuid, encryption: s.encryption || 'none', flow: s.flow || '', email: 'user@ng' }] }] }, streamSettings: st };
  else if (s.type === 'vmess') o = { protocol: 'vmess', settings: { vnext: [{ address: s.address, port: +s.port, users: [{ id: s.uuid, alterId: +s.alterId || 0, security: 'auto', email: 'user@ng' }] }] }, streamSettings: st };
  else if (s.type === 'trojan') {
    if (sec === 'none') { st.security = 'tls'; st.tlsSettings = { serverName: s.sni || s.address, allowInsecure: !!s.allowInsecure, fingerprint: s.fp || 'chrome' }; }
    o = { protocol: 'trojan', settings: { servers: [{ address: s.address, port: +s.port, password: s.password || s.uuid, email: 'user@ng' }] }, streamSettings: st };
  } else if (s.type === 'ss') o = { protocol: 'shadowsocks', settings: { servers: [{ address: s.address, port: +s.port, method: s.method || 'aes-256-gcm', password: s.password }] } };
  else throw new Error('پروتکل نامعتبر: ' + s.type);
  o.tag = 'proxy';
  return o;
}

/* ---------------- Build Xray config ---------------- */
function buildConfig(s, c, opts = {}) {
  const hasGeo = fs.existsSync(path.join(icons.coreDir(), 'geoip.dat'));
  const rl = [];
  if (!opts.test) rl.push({ type: 'field', inboundTag: ['api'], outboundTag: 'api' });
  rl.push({ type: 'field', ip: ['127.0.0.0/8', '10.0.0.0/8', '172.16.0.0/12', '192.168.0.0/16', '169.254.0.0/16'], outboundTag: 'direct' });
  if (c.secureDns?.enabled) rl.push({ type: 'field', network: 'udp', port: 53, outboundTag: 'proxy' });
  if (c.secureDns?.blockQuic || c.gameMode?.enabled) rl.push({ type: 'field', network: 'udp', port: 443, outboundTag: 'block' });

  const blk = rules.splitRules(c.rules?.block);
  if (c.presets?.ads) blk.domain.push(...rules.PRESETS.ads.domain);
  if (blk.domain.length) rl.push({ type: 'field', domain: blk.domain, outboundTag: 'block' });
  if (blk.ip.length) rl.push({ type: 'field', ip: blk.ip, outboundTag: 'block' });

  const dir = rules.splitRules(c.rules?.direct), prx = rules.splitRules(c.rules?.proxy);
  if (dir.domain.length) rl.push({ type: 'field', domain: dir.domain, outboundTag: 'direct' });
  if (dir.ip.length) rl.push({ type: 'field', ip: dir.ip, outboundTag: 'direct' });
  if (prx.domain.length) rl.push({ type: 'field', domain: prx.domain, outboundTag: 'proxy' });
  if (prx.ip.length) rl.push({ type: 'field', ip: prx.ip, outboundTag: 'proxy' });

  // Game Mode: دامنه‌های بازی مستقیم بروند تا پینگ پایین بماند
  if (c.gameMode?.enabled && c.gameMode?.game && rules.GAME_PRESETS[c.gameMode.game]) {
    const gp = rules.GAME_PRESETS[c.gameMode.game];
    if (gp.domain?.length) rl.push({ type: 'field', domain: gp.domain, outboundTag: 'direct' });
    if (gp.ip?.length) rl.push({ type: 'field', ip: gp.ip, outboundTag: 'direct' });
  }

  if (c.routingMode === 'smart') {
    if (c.presets?.ir !== false) {
      rl.push({ type: 'field', domain: ['regexp:\\.ir$', 'domain:ir'], outboundTag: 'direct' });
      if (hasGeo) rl.push({ type: 'field', ip: ['geoip:ir'], outboundTag: 'direct' });
    }
    for (const k of ['telegram', 'youtube', 'instagram', 'gaming']) {
      if (c.presets?.[k]) {
        const p = rules.PRESETS[k];
        rl.push({ type: 'field', domain: p.domain, outboundTag: 'proxy' });
        if (p.ip) rl.push({ type: 'field', ip: p.ip, outboundTag: 'proxy' });
      }
    }
  }
  rl.push({ type: 'field', network: 'tcp,udp', outboundTag: 'proxy' });

  const DOH = {
    cloudflare: 'https://1.1.1.1/dns-query',
    google: 'https://dns.google/dns-query',
    adguard: 'https://dns.adguard-dns.com/dns-query',
    quad9: 'https://dns.quad9.net/dns-query'
  };
  const dnsServers = c.secureDns?.enabled
    ? [(c.secureDns.provider === 'custom' ? c.secureDns.custom : DOH[c.secureDns.provider]) || DOH.cloudflare]
    : (c.dns?.primary ? [c.dns.primary, c.dns.secondary].filter(Boolean) : ['1.1.1.1', '8.8.8.8']);

  const cfg = {
    log: { loglevel: opts.test ? 'error' : 'warning' },
    dns: { servers: dnsServers.filter(Boolean), queryStrategy: 'UseIPv4' },
    inbounds: [
      { tag: 'socks-in', listen: '127.0.0.1', port: +c.socksPort, protocol: 'socks', settings: { udp: true }, sniffing: { enabled: true, destOverride: ['http', 'tls', 'quic'], routeOnly: false } },
      { tag: 'http-in', listen: '127.0.0.1', port: +c.httpPort, protocol: 'http', sniffing: { enabled: true, destOverride: ['http', 'tls'], routeOnly: false } }
    ],
    outbounds: [outbound(s), { tag: 'direct', protocol: 'freedom', settings: { domainStrategy: 'UseIPv4' } }, { tag: 'block', protocol: 'blackhole' }],
    routing: { domainStrategy: 'IPIfNonMatch', rules: rl }
  };
  if (!opts.test) {
    cfg.stats = {};
    cfg.api = { tag: 'api', services: ['StatsService'] };
    // بدون این قانون، درخواست آمار به outbound پروکسی می‌رود و آمار همیشه صفر می‌ماند
    cfg.routing.rules.unshift({ type: 'field', inboundTag: ['api'], outboundTag: 'api' });
    cfg.policy = { levels: { 0: { statsUserUplink: true, statsUserDownlink: true } }, system: { statsInboundUplink: true, statsInboundDownlink: true } };
    cfg.inbounds.push({ tag: 'api', listen: '127.0.0.1', port: opts.apiPort, protocol: 'dokodemo-door', settings: { address: '127.0.0.1' }, sniffing: { enabled: false } });
  } else {
    cfg.inbounds = [{ tag: 'http-in', listen: '127.0.0.1', port: opts.httpPort, protocol: 'http' }];
    cfg.routing.rules = [{ type: 'field', network: 'tcp,udp', outboundTag: 'proxy' }];
  }
  return cfg;
}

/* ---------------- Stats polling ---------------- */
function startStats(sendFn) {
  stopStats();
  let lastUp = 0, lastDown = 0, lastT = Date.now();
  liveStats = { up: 0, down: 0, upRate: 0, downRate: 0 };
  statTimer = setInterval(async () => {
    if (!xray) return;
    const c = store.load();
    try {
      const s = await network.readStats(c.apiPort);
      const now = Date.now(), dt = Math.max(1, (now - lastT) / 1000);
      const dUp = Math.max(0, s.up - lastUp), dDown = Math.max(0, s.down - lastDown);
      liveStats = { up: s.up, down: s.down, upRate: dUp / dt, downRate: dDown / dt };
      lastUp = s.up; lastDown = s.down; lastT = now;
      if (connectedServer) {
        const u = usage[connectedServer.id] || { up: 0, down: 0 };
        u.up += dUp; u.down += dDown;
        usage[connectedServer.id] = u;
      }
      sendFn('stats:tick', { ...liveStats, total: usage[connectedServer?.id] || { up: 0, down: 0 } });
    } catch {}
  }, 2000);
}
function stopStats() { if (statTimer) { clearInterval(statTimer); statTimer = null; } }
function persistUsage() { try { const c = store.load(); c.usage = usage; store.save(c); } catch {} }

/* ---------------- Tunnel verify ---------------- */
async function tunnelSession(httpPort) {
  if (!global._tunnelSession) global._tunnelSession = session.fromPartition('ng-tunnel');
  await global._tunnelSession.setProxy({ proxyRules: `127.0.0.1:${httpPort}`, proxyBypassRules: '' });
  return global._tunnelSession;
}
async function verifyTunnel(httpPort) {
  const sess = await tunnelSession(httpPort);
  const fetchFn = typeof sess.fetch === 'function' ? sess.fetch.bind(sess) : enet.fetch;
  // چند مقصد مختلف: اگر یکی توسط شبکه بسته باشد، بقیه جواب می‌دهند
  const probes = [
    'https://www.gstatic.com/generate_204',
    'https://cp.cloudflare.com/generate_204',
    'https://www.google.com/generate_204',
    'https://connectivitycheck.gstatic.com/generate_204',
    'https://1.1.1.1/cdn-cgi/trace'
  ];
  for (const url of probes) {
    try {
      const ac = new AbortController(); const t = setTimeout(() => ac.abort(), 9000);
      const r = await fetchFn(url, { signal: ac.signal, cache: 'no-store', headers: { 'User-Agent': 'NetGozar' } });
      clearTimeout(t);
      if (r.ok || r.status === 204) return true;
    } catch {}
  }
  return false;
}

/* ---------------- Port wait ---------------- */
function waitPort(port, proc, timeout, getErr) {
  return new Promise((res, rej) => {
    const t0 = Date.now(); let dead = false;
    const onExit = () => { dead = true; };
    proc.once('exit', onExit);
    const clean = () => proc.removeListener('exit', onExit);
    const tail = () => String(getErr ? getErr() : '').trim().split('\n').slice(-3).join(' | ');
    const poll = () => {
      if (dead) { clean(); return rej(new Error('هسته بسته شد: ' + (tail() || 'کانفیگ نامعتبر'))); }
      const so = net.connect(+port, '127.0.0.1');
      so.once('connect', () => { so.destroy(); clean(); res(); });
      so.once('error', () => {
        so.destroy();
        if (Date.now() - t0 > timeout) { clean(); rej(new Error('هسته آماده نشد. ' + tail())); }
        else setTimeout(poll, 250);
      });
    };
    poll();
  });
}

/* ---------------- Connect / Disconnect ---------------- */
async function startXray(s, sendFn) {
  const send = sendFn || logger.send;
  if (connecting) throw new Error('اتصال دیگری در جریان است…');
  if (!s) throw new Error('سروری انتخاب نشده.');

  // بررسی لایسنس و حجم قبل از اتصال
  const c0 = store.load();
  if (c0.requireLicense) {
    const st = await license.getStatus();
    if (!st.active) throw new Error(st.reason || 'سریال فعال نیست — از صفحه فعال‌سازی وارد کن.');
    if (st.exhausted) throw new Error('حجم شما تمام شده است — از ربات بله خرید کنید.');
  }

  connecting = true;
  unhealthy = false; lastError = '';
  try {
    let exe = icons.coreExe();
    let v = await icons.verifyCore(exe);
    if (!v.ok) {
      logger.log('warn', 'مسیر هسته معتبر نیست (' + v.reason + ') — جستجوی مجدد…');
      const cc = store.load(); cc.corePath = ''; store.save(cc);
      exe = icons.coreExe(); v = await icons.verifyCore(exe);
      if (!v.ok) throw new Error('هسته Xray اجرا نشد: ' + v.reason);
    }
    await stopXray(send, true);
    const c = store.load();
    if (!(await network.portFree(c.socksPort))) throw new Error(`پورت ${c.socksPort} اشغال است.`);
    if (!(await network.portFree(c.httpPort))) throw new Error(`پورت ${c.httpPort} اشغال است.`);
    const apiPort = (await network.portFree(c.apiPort)) ? +c.apiPort : await network.freePort();
    // پورتی که واقعاً استفاده شد ذخیره می‌شود؛ وگرنه خواندن آمار روی پورت اشتباه می‌رود و مصرف صفر می‌ماند
    if (+c.apiPort !== +apiPort) { const cc0 = store.load(); cc0.apiPort = +apiPort; store.save(cc0); }
    const RUNTIME = path.join(store.UD(), 'xray-runtime.json');
    fs.writeFileSync(RUNTIME, JSON.stringify(buildConfig(s, c, { apiPort }), null, 2));

    const test = await fw.run(exe, ['run', '-test', '-c', RUNTIME], 15000);
    if (test.code !== 0) throw new Error('کانفیگ نامعتبر: ' + String(test.stderr || test.stdout).trim().split('\n').slice(-3).join(' '));

    const proc = cp.spawn(exe, ['run', '-c', RUNTIME], {
      windowsHide: true, cwd: path.dirname(exe),
      env: { ...process.env, XRAY_LOCATION_ASSET: path.dirname(exe) }
    });
    xray = proc; connectedServer = s; startedAt = Date.now(); wdFails = 0;
    let errBuf = '';
    proc.stdout.on('data', d => String(d).trim().split('\n').filter(Boolean).forEach(l => logger.log('info', l)));
    proc.stderr.on('data', d => { errBuf += d; String(d).trim().split('\n').filter(Boolean).forEach(l => logger.log('warn', l)); });
    proc.on('exit', code => onXrayExit(proc, code, send));

    await waitPort(c.socksPort, proc, 15000, () => errBuf);
    // تونل ممکن است چند ثانیه اول آماده نباشد؛ سه بار با فاصله تلاش می‌کنیم
    let tunnelOk = false;
    for (let i = 0; i < 3 && !tunnelOk; i++) {
      if (i) await new Promise(r => setTimeout(r, 1500));
      tunnelOk = await verifyTunnel(c.httpPort);
    }
    if (!tunnelOk && proc.exitCode != null) {
      throw new Error('هسته بسته شد: ' + (String(errBuf).trim().split('\n').slice(-3).join(' | ') || 'کانفیگ نامعتبر'));
    }
    if (!tunnelOk) { await stopXray(send, true); throw new Error('سرور جواب نداد — تونل برقرار نشد.'); }
    unhealthy = false; lastError = '';

    await fw.ksApply().catch(e => logger.log('warn', e.message));
    if (c.systemProxy) await fw.systemProxy(true, c.httpPort);

    startStats(send);
    license.resetReporterBaseline();
    license.startReporter(() => liveStats);
    startWatchdog(send);

    logger.log('success', 'اتصال برقرار شد: ' + s.name);
    logger.notify('NetGozar', 'متصل شدی به ' + s.name);
    send('connection:changed', { connected: true, server: s, startedAt });
    pushStatus();
    return true;
  } finally { connecting = false; }
}

async function stopXray(sendFn, silent = false) {
  const send = sendFn || logger.send;
  const p = xray;
  xray = null; connectedServer = null; startedAt = null;
  stopStats();
  stopWatchdog();
  license.stopReporter();
  persistUsage();
  killProc(p);
  await fw.systemProxy(false).catch(() => {});
  await fw.ksApply().catch(() => {});
  unhealthy = false;
  if (!silent) {
    logger.log('info', 'اتصال قطع شد.');
    send('connection:changed', { connected: false, server: null, startedAt: null });
  }
  pushStatus();
}

function onXrayExit(proc, code, send) {
  if (proc !== xray) return;
  const lost = connectedServer;
  xray = null; connectedServer = null; startedAt = null;
  stopStats(); stopWatchdog(); license.stopReporter(); persistUsage();
  unhealthy = false;
  lastError = 'هسته با کد ' + code + ' بسته شد';
  fw.systemProxy(false).catch(() => {});
  if (store.load().killSwitch) fw.ksEnable().catch(() => {});
  logger.log('error', `اتصال ناگهانی قطع شد (کد ${code}).`);
  logger.notify('NetGozar', 'اتصال قطع شد' + (lost ? ' — ' + lost.name : ''));
  send('connection:changed', { connected: false, server: null, startedAt: null, unexpected: true, lostServer: lost, reason: lastError });
  pushStatus({ reason: lastError });
  // تلاش دوباره: اول همان سرور، بعد بهترین سرور
  const c = store.load();
  if (c.autoSwitch !== false && lost) {
    setTimeout(async () => {
      try { await startXray(lost, send); }
      catch (e) {
        logger.log('warn', 'اتصال مجدد به همان سرور ناموفق: ' + e.message);
        try { await connectBest([lost.id], send); } catch (e2) { logger.log('error', 'اتصال مجدد ناموفق: ' + e2.message); }
      }
    }, 1800);
  }
}

/* ---------------- Watchdog ---------------- */
function startWatchdog(sendFn) {
  const send = sendFn || logger.send;
  stopWatchdog();
  const c = store.load();
  if (!c.watchdog?.enabled) return;
  const period = Math.max(15, +c.watchdog.intervalSec || 30) * 1000;
  const grace = Date.now() + 20000;   // ۲۰ ثانیه اول بعد از اتصال بررسی نمی‌کنیم
  wdTimer = setInterval(async () => {
    if (!xray || connecting || speedAllRunning) return;
    if (Date.now() < grace) return;
    // اگر خود فرآیند بسته شده، تصمیم با onXrayExit است
    if (xray.exitCode != null) return;
    const c2 = store.load();
    if (await verifyTunnel(c2.httpPort)) {
      if (unhealthy) { unhealthy = false; logger.log('success', 'تونل دوباره سالم شد.'); pushStatus(); }
      wdFails = 0; return;
    }
    wdFails++;
    logger.log('warn', `نگهبان: تونل پاسخ نداد (${wdFails}/3)`);
    if (wdFails >= 3) {
      wdFails = 0;
      const lost = connectedServer;
      unhealthy = true;
      // اتصال را قطع نمی‌کنیم؛ فقط اعلام وضعیت و اگر تعویض خودکار روشن است یک بار تلاش می‌کنیم
      send('connection:changed', { connected: true, server: connectedServer, startedAt, unhealthy: true });
      pushStatus();
      if (c2.autoSwitch) {
        logger.notify('NetGozar', 'تونل پاسخ نداد — تلاش برای سرور دیگر');
        try {
          await connectBest([lost?.id].filter(Boolean), send);
        } catch (e) { logger.log('error', 'تعویض سرور ناموفق: ' + e.message); }
      } else {
        logger.notify('NetGozar', 'تونل پاسخ نمی‌دهد — سرور دیگری امتحان کن');
      }
    }
  }, period);
}
function stopWatchdog() { if (wdTimer) { clearInterval(wdTimer); wdTimer = null; } }

/* ---------------- Speed measure ---------------- */
async function measure(sess, o = {}) {
  const { bytes = 3000000, upload = false, timeout = 25000 } = o;
  const fetchFn = typeof sess.fetch === 'function' ? sess.fetch.bind(sess) : enet.fetch;
  const r = { delay: null, download: null, upload: null, unit: 'Mbps' };
  const grab = async (url, opt = {}, to = timeout) => {
    const ac = new AbortController(); const t = setTimeout(() => ac.abort(), to);
    try { return await fetchFn(url, { ...opt, signal: ac.signal, cache: 'no-store', headers: { 'User-Agent': 'NetGozar', ...(opt.headers || {}) } }); }
    finally { clearTimeout(t); }
  };
  for (const p of ['https://www.gstatic.com/generate_204', 'https://cp.cloudflare.com/generate_204', 'https://www.google.com/generate_204']) {
    try { const t0 = Date.now(); const res = await grab(p, {}, 8000); if (res.ok || res.status === 204) { r.delay = Date.now() - t0; break; } } catch {}
  }
  if (r.delay == null) throw new Error('تونل پاسخ نداد.');
  const downUrls = [
    `https://speed.cloudflare.com/__down?bytes=${bytes}`,
    `https://speedtest.fra1.digitaloceanspaces.com/100mb.test`,
    `https://proof.ovh.net/files/1Mb.dat`
  ];
  for (const u of downUrls) {
    try {
      const t0 = Date.now();
      const res = await grab(u, {}, 15000);
      if (!res.ok) continue;
      const buf = Buffer.from(await res.arrayBuffer());
      const sec = (Date.now() - t0) / 1000;
      if (sec > 0.2 && buf.length > 10000) { r.download = Math.round(buf.length * 8 / sec / 1e5) / 10; break; }
    } catch (e) { logger.log('warn', 'تست دانلود (' + new URL(u).host + '): ' + e.message); }
  }
  if (upload) {
    try {
      const size = 1048576, t0 = Date.now();
      const res = await grab('https://speed.cloudflare.com/__up', { method: 'POST', headers: { 'Content-Type': 'application/octet-stream' }, body: Buffer.alloc(size, 'a') }, 20000);
      await res.arrayBuffer();
      const sec = (Date.now() - t0) / 1000;
      if (sec > 0) r.upload = Math.round(size * 8 / sec / 1e5) / 10;
    } catch {}
  }
  return r;
}

async function speedTestThroughTunnel() {
  if (!xray) throw new Error('اول وصل شو.');
  const c = store.load();
  const sess = await tunnelSession(c.httpPort);
  return measure(sess, { bytes: 10000000, upload: true, timeout: 35000 });
}

async function speedTestServer(s, opts = {}) {
  if (speedAllRunning && !opts.fromAll) throw new Error('تست دسته‌ای در حال اجراست.');
  let exe = icons.coreExe();
  const cv = await icons.verifyCore(exe);
  if (!cv.ok) throw new Error('هسته Xray آماده نیست: ' + cv.reason);
  const hp = await network.freePort();
  const file = path.join(store.UD(), `st-${Date.now()}-${Math.random().toString(16).slice(2, 6)}.json`);
  let proc = null, sess = null;
  try {
    fs.writeFileSync(file, JSON.stringify({
      log: { loglevel: 'error' },
      dns: { servers: ['1.1.1.1', '8.8.8.8'], queryStrategy: 'UseIPv4' },
      inbounds: [{ tag: 'http-in', listen: '127.0.0.1', port: hp, protocol: 'http' }],
      outbounds: [outbound(s), { tag: 'direct', protocol: 'freedom' }],
      routing: { domainStrategy: 'IPIfNonMatch', rules: [{ type: 'field', network: 'tcp,udp', outboundTag: 'proxy' }] }
    }, null, 2));
    const v = await fw.run(exe, ['run', '-test', '-c', file], 15000);
    if (v.code !== 0) throw new Error('کانفیگ نامعتبر: ' + String(v.stderr || v.stdout).trim().split('\n').slice(-2).join(' '));
    proc = cp.spawn(exe, ['run', '-c', file], { windowsHide: true, cwd: path.dirname(exe), env: { ...process.env, XRAY_LOCATION_ASSET: path.dirname(exe) } });
    let err = ''; proc.stderr.on('data', d => err += d);
    await waitPort(hp, proc, 10000, () => err);
    sess = session.fromPartition('ng-st-' + Date.now() + '-' + Math.random().toString(16).slice(2, 6));
    await sess.setProxy({ proxyRules: `127.0.0.1:${hp}`, proxyBypassRules: '' });
    return await measure(sess, { bytes: opts.bytes || 3000000, upload: !!opts.upload, timeout: 22000 });
  } finally {
    killProc(proc);
    try { if (sess?.close) await sess.close(); } catch {}
    try { fs.rmSync(file, { force: true }); } catch {}
  }
}

async function speedTestAll(ids, sendFn) {
  const send = sendFn || logger.send;
  if (speedAllRunning) throw new Error('تست دسته‌ای در حال اجراست.');
  const c = store.load();
  const list = ids?.length ? c.servers.filter(s => ids.includes(s.id)) : c.servers;
  if (!list.length) throw new Error('سروری نیست.');
  speedAllRunning = true; speedAllCancel = false;
  const results = [], queue = [...list];
  send('speed:progress', { type: 'start', total: list.length });
  let finished = 0;
  try {
    await Promise.all(Array.from({ length: Math.max(1, Math.min(5, +c.speedConcurrency || 3)) }, async () => {
      while (queue.length && !speedAllCancel) {
        const s = queue.shift();
        send('speed:progress', { type: 'progress', index: ++finished, total: list.length, id: s.id, name: s.name });
        try {
          const r = await speedTestServer(s, { fromAll: true, bytes: 2000000 });
          results.push({ id: s.id, result: r });
          send('speed:progress', { type: 'result', id: s.id, result: r });
        } catch (e) {
          results.push({ id: s.id, error: e.message });
          send('speed:progress', { type: 'error', id: s.id, message: e.message });
        }
      }
    }));
  } finally {
    speedAllRunning = false;
    send('speed:progress', { type: 'done', cancelled: speedAllCancel, results });
  }
  return results;
}
function cancelSpeedAll() { speedAllCancel = true; return true; }

/* ---------------- Connect best ---------------- */
async function connectBest(exclude = [], sendFn) {
  const send = sendFn || logger.send;
  const c = store.load();
  const list = c.servers.filter(s => !exclude.includes(s.id));
  if (!list.length) throw new Error('سرور جایگزینی نیست.');
  const fav = list.filter(s => s.favorite), pool = fav.length ? fav : list;
  logger.log('info', 'انتخاب بهترین سرور…');
  const tested = [];
  for (const s of pool.slice(0, 6)) {
    try {
      const r = await speedTestServer(s, { fromAll: true, bytes: 1000000 });
      tested.push({ s, r });
      send('speed:progress', { type: 'result', id: s.id, result: r });
    } catch {}
  }
  tested.sort((a, b) => (b.r.download ?? 0) - (a.r.download ?? 0));
  const order = tested.map(t => t.s).concat(pool.filter(s => !tested.find(t => t.s.id === s.id)));
  for (const s of order) {
    try { await startXray(s, send); return true; }
    catch (e) { logger.log('warn', `${s.name}: ${e.message}`); }
  }
  throw new Error('هیچ سروری وصل نشد.');
}

/* ---------------- Getters ---------------- */
function getStatus() { return status(); }
/** آمار زنده به شکل مورد انتظار main.js (up/down) */
function getStats() {
  return { up: liveStats.up || 0, down: liveStats.down || 0, upRate: liveStats.upRate || 0, downRate: liveStats.downRate || 0 };
}
function getLiveStats() { return { ...liveStats, total: usage[connectedServer?.id] || { up: 0, down: 0 } }; }
function getUsage() { return usage; }
function isConnected() { return !!xray; }
function getConnectedServer() { return connectedServer; }

module.exports = {
  startXray, stopXray, buildConfig, outbound,
  speedTestThroughTunnel, speedTestServer, speedTestAll, cancelSpeedAll,
  connectBest, getStatus, status, getStats, getLiveStats, getUsage, isConnected, getConnectedServer,
  verifyTunnel, startWatchdog, stopWatchdog, persistUsage,
  on, pushStatus, setUnhealthy: (v) => { unhealthy = !!v; return pushStatus(); }
};