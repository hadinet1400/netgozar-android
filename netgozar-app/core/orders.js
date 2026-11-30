'use strict';
/**
 * core/orders.js — خرید و ارسال رسید از داخل خود برنامه
 *
 * همهٔ درخواست‌ها با سریال + شناسهٔ دستگاه همین رایانه امضا می‌شوند تا
 * سفارش و رسید فقط روی حساب خود کاربر ثبت شود. عکس رسید از رابط کاربری
 * به شکل data URL می‌آید (برنامه به فایل کاربر دسترسی مستقیم نمی‌گیرد).
 */
const { net: enet, app } = require('electron');

const settings = require('./settings');
const store = require('./store');
let license = null;
try { license = require('./license'); } catch (e) { license = null; }
let logger = null;
try { logger = require('./logger'); } catch (e) { logger = null; }

const MAX_RECEIPT = 8 * 1024 * 1024;

function log(l, m) { try { if (logger && logger.log) logger.log(l, String(m)); } catch (e) {} }

function serial() {
  try {
    if (license && license.currentSerial) return license.currentSerial();
    return String((store.load().license || {}).serial || '').trim().toUpperCase();
  } catch (e) { return ''; }
}
function machineId() {
  try { if (license && license.getMachineId) return license.getMachineId(); } catch (e) {}
  return String((store.load().license || {}).machineId || '');
}
function auth() { return { serial: serial(), machine_id: machineId() }; }
function hasAuth() {
  const a = auth();
  return /^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/.test(a.serial) && /^[a-f0-9]{16,64}$/i.test(a.machine_id);
}

async function req(path, opts = {}, timeout = 20000) {
  const ac = new AbortController();
  const t = setTimeout(() => ac.abort(), timeout);
  try {
    const r = await enet.fetch(settings.api(path), {
      ...opts, signal: ac.signal,
      headers: { 'Content-Type': 'application/json', 'User-Agent': 'NetGozar/' + app.getVersion(), ...(opts.headers || {}) }
    });
    const text = await r.text();
    let data; try { data = JSON.parse(text); } catch (e) { data = { ok: false, error: 'پاسخ نامعتبر از سرور' }; }
    if (data && typeof data === 'object' && data.ok === undefined) data.ok = r.ok && !data.error;
    return data;
  } catch (e) {
    return { ok: false, error: e && e.name === 'AbortError' ? 'سرور پاسخ نداد؛ اتصال اینترنت را بررسی کنید.' : 'ارتباط با سرور برقرار نشد.' };
  } finally { clearTimeout(t); }
}

const ROUTE = 'app-order.php';

function catalog() {
  return req(ROUTE + '?action=catalog', { method: 'GET' }, 12000);
}

function create(p) {
  if (!hasAuth()) return Promise.resolve({ ok: false, error: 'برای خرید، اول سریال را در «اشتراک من» فعال کنید.', code: 'NO_SERIAL' });
  const body = Object.assign(auth(), {
    plan_id: p && p.plan_id ? Number(p.plan_id) || 0 : 0,
    gb: p && p.gb ? Number(p.gb) || 0 : 0
  });
  if (!body.plan_id && !body.gb) return Promise.resolve({ ok: false, error: 'پلن یا حجم را انتخاب کنید.' });
  return req(ROUTE + '?action=create', { method: 'POST', body: JSON.stringify(body) });
}

function receipt(p) {
  if (!hasAuth()) return Promise.resolve({ ok: false, error: 'برای ارسال رسید، اول سریال را فعال کنید.', code: 'NO_SERIAL' });
  const data = String((p && p.data) || '');
  const orderId = Number(p && p.order_id) || 0;
  if (!orderId) return Promise.resolve({ ok: false, error: 'سفارش مشخص نیست.' });
  if (!/^data:image\/(png|jpe?g|webp);base64,/i.test(data)) return Promise.resolve({ ok: false, error: 'فقط تصویر JPG، PNG یا WEBP پذیرفته می‌شود.' });
  const b64 = data.slice(data.indexOf('base64,') + 7);
  const bytes = Math.floor(b64.length * 3 / 4);
  if (bytes > MAX_RECEIPT) return Promise.resolve({ ok: false, error: 'حجم تصویر بیش از ۸ مگابایت است.' });
  return req(ROUTE + '?action=receipt', {
    method: 'POST',
    body: JSON.stringify(Object.assign(auth(), { order_id: orderId, data: data, note: String((p && p.note) || '').slice(0, 250) }))
  }, 45000);
}

function list() {
  if (!hasAuth()) return Promise.resolve({ ok: false, orders: [], error: 'سریال فعال نیست.', code: 'NO_SERIAL' });
  return req(ROUTE + '?action=list', { method: 'POST', body: JSON.stringify(auth()) }, 12000);
}

function wire(handleVal) {
  if (!handleVal) return;
  handleVal('orders:catalog', () => catalog(), null);
  handleVal('orders:create', p => create(p || {}), null);
  handleVal('orders:receipt', p => receipt(p || {}), null);
  handleVal('orders:list', () => list(), null);
}

module.exports = { catalog, create, receipt, list, hasAuth, wire };
if (require.main !== module) { try { log('info', 'orders ready'); } catch (e) {} }
