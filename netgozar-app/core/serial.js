// core/serial.js — سیستم لایسنس/سریال
const crypto = require('crypto');
const https = require('https');
const http = require('http');
const logger = require('./logger');
const store = require('./store');
const settings = require('./settings');

const API_BASE = settings.DEFAULT_API;

function getMachineId() {
  try {
    const os = require('os');
    const raw = `${os.hostname()}-${os.userInfo().username}-${os.arch()}-${os.platform()}`;
    return crypto.createHash('sha256').update(raw).digest('hex').slice(0, 32);
  } catch { return 'unknown-machine'; }
}

function httpRequest(url, options = {}) {
  return new Promise((res, rej) => {
    const mod = url.startsWith('https') ? https : http;
    const opts = { headers: { 'Content-Type': 'application/json', 'User-Agent': 'NetGozar/' + (store.load().serial?.key || 'no-key'), ...(options.headers || {}) }, timeout: 15000, ...options };
    const req = mod.get ? mod.get(url, opts, r => { let d = ''; r.on('data', c => d += c); r.on('end', () => { try { res({ status: r.statusCode, data: JSON.parse(d) }); } catch { res({ status: r.statusCode, data: d }); } }); }) : mod.request(url, opts, r => { let d = ''; r.on('data', c => d += c); r.on('end', () => { try { res({ status: r.statusCode, data: JSON.parse(d) }); } catch { res({ status: r.statusCode, data: d }); } }); });
    req.on('error', rej);
    req.on('timeout', () => { req.destroy(); rej(new Error('زمان درخواست تمام شد.')); });
    if (options.body) req.write(typeof options.body === 'string' ? options.body : JSON.stringify(options.body));
    req.end();
  });
}

async function activateSerial(key) {
  if (!key || !/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/.test(key)) throw new Error('فرمت سریال نامعتبر است. فرمت صحیح: NG-XXXX-XXXX-XXXX');
  const machineId = getMachineId();
  try {
    const r = await httpRequest(`${settings.api('serial.php')}?action=activate`, { method: 'POST', body: { serial: key, machine_id: machineId } });
    if (r.status !== 200) throw new Error(r.data?.error || 'سرور پاسخ نداد.');
    const c = store.load();
    c.serial = { key, status: 'active', machineId, activatedAt: Date.now(), expiresAt: r.data.expires_at || null, type: r.data.type || 'free' };
    store.save(c);
    logger.log('success', `سریال فعال شد: ${key} (${r.data.type || 'free'})`);
    return { success: true, type: r.data.type, expiresAt: r.data.expires_at };
  } catch (e) { throw new Error('فعال‌سازی ناموفق: ' + e.message); }
}

async function checkSerial() {
  const c = store.load();
  if (!c.serial?.key || c.serial.status !== 'active') return { active: false, reason: 'سریال فعال نشده' };
  try {
    const r = await httpRequest(`${settings.api('serial.php')}?action=status&key=${encodeURIComponent(c.serial.key)}&machine_id=${getMachineId()}`);
    if (r.status === 200 && r.data?.valid) return { active: true, type: r.data.type, expiresAt: r.data.expires_at };
    return { active: false, reason: r.data?.error || 'سریال نامعتبر' };
  } catch { return { active: true, reason: 'عدم دسترسی به سرور — استفاده آفلاین' }; }
}

async function getFreeSerialFromBot(userId) {
  try {
    const r = await httpRequest(`${settings.api('bale-bot.php')}?action=get-free-serial`, { method: 'POST', body: { user_id: userId } });
    if (r.status === 200 && r.data?.serial) return r.data.serial;
    throw new Error(r.data?.error || 'دریافت سریال ناموفق');
  } catch (e) { throw new Error('خطا در دریافت سریال رایگان: ' + e.message); }
}

module.exports = { getMachineId, activateSerial, checkSerial, getFreeSerialFromBot, API_BASE };