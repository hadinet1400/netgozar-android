// core/license.js — فعال‌سازی سریال + وضعیت اشتراک + گزارش مصرف
const os = require('os');
const crypto = require('crypto');
const { net: enet, app } = require('electron');
const logger = require('./logger');
const store = require('./store');
const settings = require('./settings');

const API_BASE = settings.DEFAULT_API;
const SERIAL_RE = /^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/;
const GB = 1073741824;

let machineIdCache = null;
let reportTimer = null;
let lastSent = { up: 0, down: 0 };
let cachedStatus = null;
let statusAt = 0;
let onExhaustedCb = null;

/* ---------------- Machine ID ---------------- */
function getMachineId() {
  if (machineIdCache) return machineIdCache;
  const c = store.load();
  if (c.license?.machineId) { machineIdCache = c.license.machineId; return machineIdCache; }
  let raw;
  try {
    const ni = os.networkInterfaces();
    let mac = '';
    for (const k of Object.keys(ni)) {
      const f = (ni[k] || []).find(x => !x.internal && x.mac && x.mac !== '00:00:00:00:00:00');
      if (f) { mac = f.mac; break; }
    }
    raw = [os.hostname(), os.userInfo().username, os.arch(), os.cpus()[0]?.model || '', mac].join('|');
  } catch { raw = os.hostname() + '|' + Date.now(); }
  machineIdCache = crypto.createHash('sha256').update(raw).digest('hex').slice(0, 32);
  try { const cc = store.load(); cc.license = { ...(cc.license || {}), machineId: machineIdCache }; store.save(cc); } catch {}
  return machineIdCache;
}

/* ---------------- HTTP ---------------- */
const http = require('http');
const https = require('https');

function friendly(code) {
  const c = String(code || '');
  if (/ENOTFOUND|EAI_AGAIN/.test(c)) return 'آدرس سایت پیدا نشد';
  if (/ECONNREFUSED/.test(c)) return 'سرور اتصال را رد کرد';
  if (/ECONNRESET|socket hang up/.test(c)) return 'اتصال قطع شد';
  if (/ETIMEDOUT|timeout/i.test(c)) return 'زمان پاسخ سرور تمام شد';
  if (/CERT|SSL|TLS|self.signed/i.test(c)) return 'خطای گواهی امنیتی سایت';
  return c || 'خطای شبکه';
}

/** درخواست خام با https/http — روش پشتیبان وقتی net کار نمی‌کند */
function rawReq(url, opts, timeout, lenient) {
  return new Promise((resolve, reject) => {
    let u; try { u = new URL(url); } catch (e) { return reject(new Error('آدرس نامعتبر')); }
    const mod = u.protocol === 'https:' ? https : http;
    const body = opts && opts.body ? String(opts.body) : '';
    const headers = Object.assign({ 'Content-Type': 'application/json', 'User-Agent': 'NetGozar/' + app.getVersion(), 'Content-Length': Buffer.byteLength(body) }, (opts && opts.headers) || {});
    const ro = {
      method: (opts && opts.method) || (body ? 'POST' : 'GET'),
      hostname: u.hostname, port: u.port || (u.protocol === 'https:' ? 443 : 80),
      path: u.pathname + u.search, headers, timeout
    };
    // فقط برای دامنهٔ خودمان و فقط در تلاش آخر (برخی آنتی‌ویروس‌ها زنجیرهٔ گواهی را ناقص می‌دهند)
    if (lenient && u.protocol === 'https:') {
      try { if (settings.isOwnHost(url)) { ro.rejectUnauthorized = false; ro.agent = new https.Agent({ rejectUnauthorized: false }); } } catch (e) {}
    }
    const req = mod.request(ro, res => {
      let b = ''; res.setEncoding('utf8');
      res.on('data', d => { b += d; });
      res.on('end', () => resolve({ status: res.statusCode, text: b }));
    });
    req.on('timeout', () => req.destroy(new Error('timeout')));
    req.on('error', e => reject(e));
    if (body) req.write(body);
    req.end();
  });
}

/** وضعیت آخرین ارتباط — برای عیب‌یابی */
const netState = { ok: 0, error: '', method: '', at: 0 };

let centralFetcher = null;   // تابع شبکهٔ مرکزی main (نشست مستقیم + سه روش) — تزریق می‌شود
function setFetcher(fn) { centralFetcher = typeof fn === 'function' ? fn : null; }

async function req(path, opts = {}, timeout = 15000) {
  const url = settings.api(path.replace(/^\/routes\//, ''));
  // ۰) تابع مرکزی برنامه: مستقل از پروکسی سیستم
  if (centralFetcher) {
    try {
      const r = await centralFetcher(url, opts, timeout);
      if (r && typeof r.status === 'number') {
        let data; try { data = JSON.parse(r.text); } catch { data = { raw: r.text }; }
        netState.ok = r.status >= 200 && r.status < 300 ? Date.now() : 0;
        netState.error = r.status >= 400 ? ('HTTP ' + r.status) : '';
        netState.method = 'central'; netState.at = Date.now();
        if (r.status < 500) return { ok: r.status >= 200 && r.status < 300, status: r.status, data };
      }
    } catch (e) { /* مسیرهای بعدی امتحان شوند */ }
  }
  let lastErr = '';
  // ۱) net الکترون (پروکسی و گواهی سیستم)
  try {
    const ac = new AbortController();
    const t = setTimeout(() => ac.abort(), timeout);
    try {
      const r = await enet.fetch(url, {
        ...opts, signal: ac.signal,
        headers: { 'Content-Type': 'application/json', 'User-Agent': 'NetGozar/' + app.getVersion(), ...(opts.headers || {}) }
      });
      const text = await r.text();
      let data; try { data = JSON.parse(text); } catch { data = { raw: text }; }
      netState.ok = Date.now(); netState.error = ''; netState.method = 'net'; netState.at = Date.now();
      return { ok: r.ok, status: r.status, data };
    } finally { clearTimeout(t); }
  } catch (e) { lastErr = (e && e.name === 'AbortError') ? 'زمان پاسخ سرور تمام شد' : friendly(e && (e.code || e.message)); }
  // ۲ و ۳) https خالص؛ در تلاش آخر زنجیرهٔ گواهی ساده می‌شود
  for (let i = 0; i < 2; i++) {
    try {
      const r = await rawReq(url, opts, timeout, i === 1);
      // خطای ۵xx یعنی مسیر شکست خورد؛ مسیر بعدی امتحان شود
      if (r.status >= 500) { lastErr = 'خطای سرور (HTTP ' + r.status + ')'; continue; }
      let data; try { data = JSON.parse(r.text); } catch { data = { raw: r.text }; }
      netState.ok = Date.now(); netState.error = ''; netState.method = i ? 'https-lenient' : 'https'; netState.at = Date.now();
      return { ok: r.status >= 200 && r.status < 300, status: r.status, data };
    } catch (e) { lastErr = friendly(e && (e.code || e.message)); }
  }
  netState.ok = 0; netState.error = lastErr; netState.method = ''; netState.at = Date.now();
  throw new Error(lastErr || 'ارتباط با سرور برقرار نشد');
}

/* ---------------- Serial ---------------- */
function currentSerial() { return String(store.load().license?.serial || '').trim().toUpperCase(); }
function hasSerial() { return SERIAL_RE.test(currentSerial()); }

async function activate(serialRaw) {
  const serial = String(serialRaw || '').trim().toUpperCase().replace(/\s+/g, '');
  if (!SERIAL_RE.test(serial)) throw new Error('فرمت سریال نامعتبر است. نمونه: NG-A1B2-C3D4-E5F6');
  const mid = getMachineId();
  const r = await req('serial.php?action=activate', { method: 'POST', body: JSON.stringify({ serial, machine_id: mid }) });
  if (!r.ok || r.data?.error) throw new Error(r.data?.error || 'فعال‌سازی ناموفق بود.');
  const c = store.load();
  c.license = {
    ...(c.license || {}), serial, machineId: mid, activated: true,
    activatedAt: Date.now(), type: r.data.type || 'free', expiresAt: r.data.expires_at || null
  };
  store.save(c);
  cachedStatus = null;
  logger.log('success', 'سریال فعال شد: ' + serial);
  logger.send('license:changed', await getStatus(true));
  return { success: true, serial, type: c.license.type, expiresAt: c.license.expiresAt };
}

async function deactivate() {
  const c = store.load();
  c.license = { ...(c.license || {}), serial: '', activated: false, type: null, expiresAt: null };
  store.save(c);
  cachedStatus = null;
  stopReporter();
  logger.log('warn', 'سریال از این دستگاه حذف شد.');
  logger.send('license:changed', { active: false, reason: 'سریال وارد نشده' });
  return true;
}

/* ---------------- Status ---------------- */
async function getStatus(force = false) {
  const serial = currentSerial();
  if (!SERIAL_RE.test(serial)) return { active: false, reason: 'سریال وارد نشده', needsActivation: true };
  if (!force && cachedStatus && Date.now() - statusAt < 30000) return cachedStatus;
  try {
    const mid = getMachineId();
    const r = await req(`serial.php?action=status&key=${encodeURIComponent(serial)}&machine_id=${mid}`);
    if (r.ok && r.data?.valid) {
      const used = Number(r.data.traffic_used || 0), total = Number(r.data.traffic_total || 0);
      cachedStatus = {
        active: true, serial, type: r.data.type || 'free', source: 'server',
        expiresAt: r.data.expires_at || null,
        daysLeft: r.data.expires_at ? Math.max(0, Math.ceil((new Date(String(r.data.expires_at).replace(' ', 'T')).getTime() - Date.now()) / 86400000)) : null,
        used, total, remain: Math.max(0, total - used),
        percent: total > 0 ? Math.min(100, Math.round(used / total * 100)) : 0,
        exhausted: total > 0 && used >= total
      };
    } else {
      cachedStatus = { active: false, serial, reason: r.data?.error || 'سریال نامعتبر است', needsActivation: true };
    }
  } catch (e) {
    // آفلاین: اگر قبلاً فعال بوده، مهلت ۷ روزه بده
    const c = store.load();
    const last = c.license?.lastOkAt || 0;
    if (c.license?.activated && last && Date.now() - last < 7 * 86400000) {
      const lastUsed = Number(c.license?.lastUsed || 0), lastTotal = Number(c.license?.lastTotal || 0);
      cachedStatus = { active: true, serial, offline: true, source: 'cache', reason: 'حالت آفلاین — آخرین عدد ثبت‌شده', used: lastUsed, total: lastTotal, remain: Math.max(0, lastTotal - lastUsed), percent: lastTotal > 0 ? Math.min(100, Math.round(lastUsed / lastTotal * 100)) : 0 };
    } else {
      cachedStatus = { active: false, serial, reason: 'ارتباط با سرور برقرار نشد', needsActivation: false, networkError: true };
    }
  }
  if (cachedStatus.active && !cachedStatus.offline) {
    try {
      const c = store.load();
      c.license = { ...(c.license || {}), lastOkAt: Date.now(), lastUsed: cachedStatus.used || 0, lastTotal: cachedStatus.total || 0 };
      store.save(c);
    } catch {}
  }
  statusAt = Date.now();
  return cachedStatus;
}

/* ---------------- Cloud subscription ---------------- */
function subUrl() {
  const s = currentSerial();
  return s ? `${settings.api('subscription.php')}?serial=${encodeURIComponent(s)}&machine_id=${getMachineId()}` : null;
}
async function fetchCloudSubscription() {
  const url = subUrl();
  if (!url) throw new Error('اول سریال را فعال کن.');
  // اول از مسیر شبکهٔ مرکزی (مستقل از پروکسی سیستم)، بعد net
  let text = '', ui = '';
  if (centralFetcher) {
    try {
      const r = await centralFetcher(url, { method: 'GET' }, 20000);
      if (r && typeof r.status === 'number') {
        const body = String(r.text || '').trim();
        if (r.status >= 400) {
          let msg = '';
          try { const j = JSON.parse(body); msg = String(j.error || j.message || ''); } catch (e) {}
          throw new Error(msg || ('سرور لینک اشتراک را نپذیرفت (HTTP ' + r.status + ')'));
        }
        text = body;
      }
    } catch (e) { if (e && e.message && !/central/i.test(e.message)) throw e; }
  }
  const ac = new AbortController(); const t = setTimeout(() => ac.abort(), 25000);
  try {
    if (!text) {
      const r = await enet.fetch(url, { signal: ac.signal, headers: { 'User-Agent': 'v2rayN/6.0 NetGozar' } });
      ui = r.headers.get('subscription-userinfo') || '';
      text = (await r.text()).trim();
    }
    const info = {};
    ui.split(';').forEach(p => { const [k, v] = p.split('='); if (k && v) info[k.trim()] = Number(v.trim()) || 0; });
    const links = [...new Set(text.split(/\r?\n/).map(x => x.trim()).filter(x => /^(vmess|vless|trojan|ss):\/\//i.test(x)))];
    const blocked = links.length === 0;
    const note = blocked ? (text.split('\n').find(l => l.startsWith('#') && !l.includes('NetGozar')) || '# حجم تمام شده یا سروری موجود نیست').replace(/^#\s*/, '') : null;
    return { links, info, blocked, note };
  } finally { clearTimeout(t); }
}

/* ---------------- Usage reporter ---------------- */
function onExhausted(cb) { onExhaustedCb = cb; }

function startReporter(getStats) {
  stopReporter();
  const c = store.load();
  const interval = Math.max(60, Number(c.usageReportInterval || 120)) * 1000;
  lastSent = { up: 0, down: 0 };
  const tick = async () => {
    try {
      const serial = currentSerial();
      if (!SERIAL_RE.test(serial)) return;
      const s = getStats() || { up: 0, down: 0 };
      // فقط وقتی شمارنده عقب رفته (اتصال دوباره) بیس‌لاین را صفر کن
      if (s.up < lastSent.up || s.down < lastSent.down) lastSent = { up: 0, down: 0 };
      const dUp = Math.max(0, Math.floor(s.up - lastSent.up));
      const dDown = Math.max(0, Math.floor(s.down - lastSent.down));
      if (dUp + dDown < 65536) return; // کمتر از ۶۴ کیلوبایت → در نوبت بعد فرستاده می‌شود
      const r = await req('usage.php', { method: 'POST', body: JSON.stringify({ serial, machine_id: getMachineId(), upload: dUp, download: dDown }) }, 12000);
      if (!r.ok) return;
      // فقط مقدارِ ارسال‌شده را جلو ببر تا باقی‌مانده گم نشود
      lastSent = { up: lastSent.up + dUp, down: lastSent.down + dDown };
      const j = r.data || {};
      cachedStatus = null;
      statusAt = 0;
      logger.send('license:usage', {
        used: Number(j.used || 0), total: Number(j.total || 0),
        remain: Number(j.remain || 0), exhausted: !!j.exhausted,
        percent: Number(j.total) > 0 ? Math.min(100, Math.round(Number(j.used) / Number(j.total) * 100)) : 0
      });
      if (j.exhausted) {
        logger.log('error', 'حجم شما تمام شد — اتصال قطع می‌شود.');
        logger.notify('NetGozar', 'حجم تمام شد — برای خرید به ربات بله مراجعه کنید.');
        if (onExhaustedCb) { try { await onExhaustedCb(); } catch {} }
      }
    } catch {}
  };
  reportTimer = setInterval(tick, interval);
  // یک گزارش زودهنگام تا مصرف در رابط کاربری سریع دیده شود
  setTimeout(() => { tick().catch(() => {}); }, 8000);
}
function stopReporter() { if (reportTimer) { clearInterval(reportTimer); reportTimer = null; } lastSent = { up: 0, down: 0 }; }
function resetReporterBaseline() { lastSent = { up: 0, down: 0 }; }

module.exports = {
  API_BASE, GB, getMachineId, currentSerial, hasSerial, netState, setFetcher,
  activate, deactivate, getStatus, subUrl, fetchCloudSubscription,
  startReporter, stopReporter, resetReporterBaseline, onExhausted
};