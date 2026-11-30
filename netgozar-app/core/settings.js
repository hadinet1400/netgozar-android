'use strict';
/**
 * core/settings.js — تنظیمات مشترک برنامه
 *
 * تنها منبع آدرس API و پشتیبانی. همهٔ ماژول‌ها از همین‌جا می‌خوانند تا
 * برنامه و سایت و ربات یک آدرس و یک آیدی پشتیبانی داشته باشند.
 */
const DEFAULT_SITE = 'https://netgozar.top';
const DEFAULT_API = DEFAULT_SITE + '/netgozar-api';

let store = null;
try { store = require('./store'); } catch (e) { store = null; }

function cfg() {
  try { return (store && store.load ? store.load() : {}) || {}; } catch (e) { return {}; }
}

/**
 * آدرس پایهٔ API — از تنظیمات کاربر یا پیش‌فرض.
 * آدرس‌های قدیمی (`/api`) روی هاست حذف شده‌اند؛ خودکار به مسیر درست منتقل می‌شوند
 * تا برنامه به نسخهٔ مرده وصل نشود.
 */
function normalizeBase(raw) {
  let b = String(raw || '').trim();
  if (!/^https?:\/\//i.test(b)) return DEFAULT_API;
  b = b.replace(/\/+$/, '');
  try {
    const u = new URL(b);
    const p = u.pathname.replace(/\/+$/, '');
    if (p === '/api' || p === '') {
      u.pathname = '/netgozar-api';
      return u.toString().replace(/\/+$/, '');
    }
  } catch (e) { return DEFAULT_API; }
  return b;
}
function apiBase() {
  const c = cfg();
  return normalizeBase(c.apiBase || c.api || DEFAULT_API);
}

function siteBase() {
  const c = cfg();
  let s = String(c.siteUrl || DEFAULT_SITE).trim();
  if (!/^https?:\/\//i.test(s)) s = DEFAULT_SITE;
  return s.replace(/\/+$/, '');
}

/** آدرس یک route از API */
function api(route) {
  return apiBase() + '/routes/' + String(route || '').replace(/^\/+/, '');
}

/** آیا آدرس از دامنهٔ خودمان است؟ (برای جلوگیری از نشت اطلاعات به دامنهٔ دیگر) */
function isOwnHost(url) {
  try {
    const u = new URL(String(url));
    const own = new URL(apiBase()).hostname;
    return u.hostname === own || u.hostname.endsWith('.' + own);
  } catch (e) { return false; }
}

/** آیدی/لینک چت پشتیبانی — همان مقداری که در پنل سایت ثبت می‌شود */
function supportChat() {
  const c = cfg();
  const raw = String(c.supportChat || c.supportTelegram || '').trim();
  if (raw === '') return '';
  if (/^https?:\/\//i.test(raw)) return raw;
  if (/^@?[A-Za-z][A-Za-z0-9_.]{2,63}$/.test(raw)) return 'https://ble.ir/' + raw.replace(/^@/, '');
  return '';
}

module.exports = { DEFAULT_SITE, DEFAULT_API, apiBase, normalizeBase, siteBase, api, isOwnHost, supportChat };
