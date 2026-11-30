// core/doctor.js — عیب‌یابی خودکار + رفع
const fs = require('fs');
const logger = require('./logger');
const store = require('./store');
const icons = require('./icons');
const fw = require('./firewall');
const dns = require('./dns');
const network = require('./network');

async function runDiagnostics(xrayIsConnected, verifyTunnelFn) {
  const c = store.load(), out = [];
  const add = (id, title, status, detail, fix) => out.push({ id, title, status, detail, fix: fix || null });

  add('admin', 'دسترسی Administrator', (await fw.run('net', ['session'])).code === 0 ? 'ok' : 'fail', 'برای DNS و Kill Switch لازم است.', null);

  const exe = icons.coreExe(), cv = await icons.verifyCore(exe);
  add('core', 'هسته Xray', cv.ok ? 'ok' : 'fail', cv.ok ? `${cv.version} — ${exe}` : (cv.reason + ' — ' + exe), cv.ok ? null : 'core');

  const geo = fs.existsSync(require('path').join(icons.coreDir(), 'geoip.dat'));
  add('geo', 'فایل‌های مسیریابی', geo ? 'ok' : 'warn', geo ? 'موجود' : 'نیست — مسیریابی هوشمند محدود', geo ? null : 'core');

  const sp = await network.portFree(c.socksPort), hp = await network.portFree(c.httpPort);
  add('ports', 'پورت‌های محلی', (sp && hp) || xrayIsConnected ? 'ok' : 'fail', `SOCKS ${c.socksPort} ${sp ? 'آزاد' : 'اشغال'} / HTTP ${c.httpPort} ${hp ? 'آزاد' : 'اشغال'}`, (sp && hp) || xrayIsConnected ? null : 'ports');

  const dl = await dns.probeDns(c.dns?.primary || '1.1.1.1');
  add('dns', 'پاسخ‌گویی DNS', dl.latency != null ? 'ok' : 'warn', dl.latency != null ? `${dl.latency} ms (${dl.method})` : 'پاسخ نداد', dl.latency != null ? null : 'dns');

  let direct = false;
  try { const { session } = require('electron'); if (!global._directSession) { global._directSession = session.fromPartition('ng-direct'); await global._directSession.setProxy({ mode: 'direct' }); } const { net: enet } = require('electron'); const fn = typeof global._directSession.fetch === 'function' ? global._directSession.fetch.bind(global._directSession) : enet.fetch; const ac = new AbortController(); const t = setTimeout(() => ac.abort(), 8000); const r = await fn('https://www.gstatic.com/generate_204', { signal: ac.signal, headers: { 'User-Agent': 'NetGozar' } }); clearTimeout(t); direct = r.ok || r.status === 204; } catch {}
  add('net', 'اینترنت مستقیم', direct ? 'ok' : (c.killSwitch ? 'warn' : 'fail'), direct ? 'برقرار' : 'در دسترس نیست', direct ? null : 'proxy');

  if (xrayIsConnected && verifyTunnelFn) {
    const t = await verifyTunnelFn(c.httpPort);
    add('tunnel', 'سلامت تونل', t ? 'ok' : 'fail', t ? 'ترافیک عبور می‌کند' : 'پاسخ نمی‌دهد', t ? null : 'reconnect');
  } else add('tunnel', 'سلامت تونل', 'warn', 'متصل نیستی', 'reconnect');

  const st = await (async () => { const r = await fw.run('reg', ['query', 'HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings', '/v', 'ProxyServer']); const e = await fw.run('reg', ['query', 'HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings', '/v', 'ProxyEnable']); const m = (r.stdout || '').match(/ProxyServer\s+REG_SZ\s+(\S+)/); return { enabled: /0x1\b/.test(e.stdout || ''), server: m ? m[1] : '' }; })();
  const proxyOk = xrayIsConnected ? (c.systemProxy ? st.enabled : true) : !st.server.match(/127\.0\.0\.1:(10808|10809)/) || !st.enabled;
  add('proxy', 'پروکسی ویندوز', proxyOk ? 'ok' : 'warn', st.enabled ? st.server : 'غیرفعال', proxyOk ? null : 'proxy');

  const ksLeft = (await fw.run('netsh', ['advfirewall', 'firewall', 'show', 'rule', 'name=NetGozar-KS-Block'])).code === 0;
  add('fw', 'قوانین فایروال', (ksLeft && !c.killSwitch) ? 'warn' : 'ok', ksLeft ? 'قوانین NetGozar نصب است' : 'پاک', (ksLeft && !c.killSwitch) ? 'firewall' : null);

  /* تست مرحله‌به‌مرحلهٔ سایت — فقط مرحله‌های قابل‌نمایش به کاربر */
  try {
    const nc = require('./netcheck');
    const rep = await nc.run();
    // جزئیات فنی (آدرس سرویس، IP، مشخصات گواهی) فقط در فایل لاگ می‌ماند
    try { logger.log('info', 'تست اتصال — ' + nc.diagLines(rep).join(' | ')); } catch (e) {}
    for (const st of nc.uiSteps(rep)) {
      add('nc-' + st.id, st.title, st.status, st.detail, st.status === 'fail' ? 'servernet' : null);
    }
    if (rep.ok) add('nc-ok', 'ارتباط با سایت', 'ok', 'همهٔ مراحل سالم است', null);
  } catch (e) {
    add('nc-ok', 'ارتباط با سایت', 'warn', 'بررسی ناموفق', 'servernet');
  }

  /* سریال و ارتباط با سرور — علت «مهمان/آفلاین» همین‌جا معلوم می‌شود */
  try {
    const lic = require('./license');
    const serial = lic.currentSerial ? lic.currentSerial() : '';
    let stt = null;
    try { stt = await lic.getStatus(true); } catch (e) { stt = null; }
    const ns = lic.netState || {};
    const netOk = !!ns.ok && Date.now() - ns.ok < 60000;
    const methodFa = ns.method === 'net' ? 'شبکهٔ برنامه' : ns.method === 'https' ? 'اتصال مستقیم' : ns.method === 'https-lenient' ? 'اتصال با گواهی ساده‌شده' : '—';
    if (!serial) add('serial', 'سریال', 'warn', 'سریال وارد نشده — برنامه به‌صورت مهمان کار می‌کند.', null);
    else if (stt && stt.active && !stt.offline) add('serial', 'سریال', 'ok', 'فعال · ' + (stt.type || '') + (stt.expiresAt ? ' · تا ' + stt.expiresAt : ''), null);
    else if (stt && stt.active && stt.offline) add('serial', 'سریال', 'warn', 'فعال ولی آفلاین — آخرین عدد ذخیره‌شده نمایش داده می‌شود.', null);
    else add('serial', 'سریال', 'fail', (stt && stt.reason) ? stt.reason : 'وضعیت سریال خوانده نشد.', stt && stt.networkError ? 'servernet' : null);
    add('servernet', 'ارتباط با سرور', netOk ? 'ok' : 'fail',
      netOk ? ('برقرار · ' + methodFa + (ns.at ? '' : '')) : ('برقرار نشد' + (ns.error ? ' — ' + ns.error : '')),
      netOk ? null : 'servernet');
  } catch (e) {
    add('servernet', 'ارتباط با سرور', 'fail', 'بررسی نشد', 'servernet');
  }

  const now = Date.now() / 1000;
  for (const s of c.subscriptions) {
    const i = s.info; if (!i) continue;
    if (i.expire && i.expire < now) add('sub-' + s.id, `اشتراک ${s.name}`, 'fail', 'منقضی شده', null);
    else if (i.total && (i.upload + i.download) >= i.total) add('sub-' + s.id, `اشتراک ${s.name}`, 'fail', 'حجم تمام شده', null);
    else if (i.expire && i.expire - now < 3 * 86400) add('sub-' + s.id, `اشتراک ${s.name}`, 'warn', 'کمتر از ۳ روز مانده', null);
  }
  return out;
}

async function fixIssue(id, xrayModule) {
  const c = store.load();
  if (id === 'core') { /* ensureCore handled externally */ return true; }
  if (id === 'proxy') { await fw.systemProxy(xrayModule?.isConnected() ? !!c.systemProxy : false, c.httpPort); return true; }
  if (id === 'firewall') { await fw.ksDisable(); return true; }
  if (id === 'dns') { await dns.resetDns(c.selectedAdapter); await dns.flushDns(); return true; }
  if (id === 'ports') { c.socksPort = await network.freePort(); c.httpPort = await network.freePort(); store.save(c); return true; }
  if (id === 'servernet') {
    // گواهی/پروکسی/فایروال مزاحم را کنار می‌زند و اتصال را دوباره امتحان می‌کند
    try { await fw.systemProxy(false, c.httpPort); } catch (e) {}
    try { await dns.flushDns(); } catch (e) {}
    try { const lic = require('./license'); await lic.getStatus(true); } catch (e) {}
    return true;
  }
  if (id === 'reconnect') { if (xrayModule) { await xrayModule.stopXray(logger.send, true); const s = c.servers.find(x => x.id === c.activeServerId) || c.servers[0]; if (s) await xrayModule.startXray(s, logger.send); } return true; }
  return false;
}

/**
 * نام‌های سازگار با main.js (قبلاً main این‌ها را صدا می‌زد ولی وجود نداشتند
 * و عیب‌یابی همیشه خالی برمی‌گشت).
 */
async function run() {
  let connected = false;
  let verify = null;
  try {
    const xray = require('./xray');
    connected = !!(xray.isConnected && xray.isConnected());
    if (xray.verifyTunnel) verify = xray.verifyTunnel;
  } catch (e) {}
  return runDiagnostics(connected, verify);
}
async function fix(id) {
  let xray = null;
  try { xray = require('./xray'); } catch (e) {}
  return { ok: await fixIssue(id, xray) };
}
async function fixAll(xrayModule) {
  let list = [];
  try { list = await run(); } catch (e) { return { ok: false, error: e.message, fixed: 0 }; }
  let fixed = 0;
  for (const c of list) {
    if (c.status === 'fail' && c.fix) {
      try { if (await fixIssue(c.fix, xrayModule)) fixed++; } catch (e) {}
    }
  }
  return { ok: true, fixed: fixed, total: list.length };
}

module.exports = { runDiagnostics, fixIssue, run, scan: run, check: run, fix, repair: fix, fixAll, diagnostics: run };