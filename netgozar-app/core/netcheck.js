'use strict';
/**
 * core/netcheck.js — تست مرحله‌به‌مرحلهٔ ارتباط با سایت
 *
 * به‌جای یک پیام مبهم، دقیقاً می‌گوید کدام مرحله شکست خورده:
 *   DNS ← TCP:443 ← TLS ← پاسخ HTTP
 */
const dns = require('dns');
const net = require('net');
const tls = require('tls');
const https = require('https');
const http = require('http');

const settings = require('./settings');

function timed(promiseFn, ms) {
  return new Promise(resolve => {
    const t = setTimeout(() => resolve({ ok: false, error: 'زمان تمام شد' }), ms || 6000);
    Promise.resolve().then(promiseFn).then(
      v => { clearTimeout(t); resolve(v); },
      e => { clearTimeout(t); resolve({ ok: false, error: String((e && (e.code || e.message)) || e) }); }
    );
  });
}

function lookupHost(host) {
  return timed(() => new Promise((res, rej) => {
    dns.lookup(host, { family: 4, all: true }, (e, addrs) => {
      if (e) return rej(e);
      res({ ok: true, addrs: (addrs || []).map(a => a.address) });
    });
  }), 5000);
}

function tcpConnect(host, port, timeout) {
  return timed(() => new Promise((res, rej) => {
    const s = net.connect({ host, port: port || 443 }, () => { s.end(); res({ ok: true }); });
    s.setTimeout(timeout || 5000, () => { s.destroy(); rej(Object.assign(new Error('timeout'), { code: 'ETIMEDOUT' })); });
    s.on('error', e => rej(e));
  }), (timeout || 5000) + 500);
}

function tlsHandshake(host, ip, timeout) {
  return timed(() => new Promise((res, rej) => {
    const s = tls.connect({ host, servername: host, port: 443, rejectUnauthorized: true, timeout: timeout || 7000 }, () => {
      const c = s.getPeerCertificate() || {};
      s.end();
      res({ ok: true, subject: c.subject && c.subject.CN, issuer: c.issuer && c.issuer.CN, days: c.valid_to ? Math.round((new Date(c.valid_to) - Date.now()) / 86400000) : null });
    });
    s.on('timeout', () => { s.destroy(); rej(Object.assign(new Error('timeout'), { code: 'ETIMEDOUT' })); });
    s.on('error', e => rej(e));
  }), (timeout || 7000) + 500);
}

function httpHead(url, timeout, lenient) {
  return timed(() => new Promise((res, rej) => {
    let u; try { u = new URL(url); } catch (e) { return rej(e); }
    const mod = u.protocol === 'https:' ? https : http;
    const opt = { timeout: timeout || 8000, headers: { 'User-Agent': 'NetGozar', Accept: 'application/json' } };
    if (lenient && u.protocol === 'https:') opt.rejectUnauthorized = false;
    const rq = mod.get(url, opt, r => {
      let b = ''; r.setEncoding('utf8');
      r.on('data', d => { b += d; if (b.length > 200000) r.destroy(); });
      r.on('end', () => {
        let name = '';
        try { const j = JSON.parse(b); name = String(j.app || j.status || ''); } catch (e) {}
        res({ ok: r.statusCode >= 200 && r.statusCode < 400, status: r.statusCode, app: name, sample: b.slice(0, 120) });
      });
    });
    rq.on('timeout', () => rq.destroy(Object.assign(new Error('timeout'), { code: 'ETIMEDOUT' })));
    rq.on('error', e => rej(e));
  }), (timeout || 8000) + 500);
}

/**
 * گزارش کامل: هر مرحله با وضعیت ok/fail و پیام کوتاه.
 * base = آدرس API (مثلاً https://netgozar.top/netgozar-api)
 */
async function run(base) {
  base = String(base || settings.apiBase() || '').replace(/\/+$/, '');
  let host = '';
  try { host = new URL(base).hostname; } catch (e) {}
  const out = { base, host, steps: [], ok: false, firstFail: '' };

  /**
   * مرحله‌ها دو سطح دارند:
   *   ui  = چیزی که کاربر می‌بیند (بدون آدرس سرویس، IP یا مشخصات گواهی)
   *   raw = متن کامل برای گزارش پشتیبانی
   */
  const add = (id, title, ok, detail, raw, ui) => {
    out.steps.push({ id, title, status: ok ? 'ok' : 'fail', detail: detail || '', raw: raw || detail || '', ui: ui === false ? false : true });
    if (!ok && !out.firstFail) out.firstFail = title;
  };

  if (!host) { add('base', 'آدرس سرویس', false, 'تنظیم نشده', 'آدرس سرویس تنظیم نشده', false); return out; }
  add('base', 'آدرس سرویس', true, base, 'آدرس سرویس: ' + base, false);

  const lk = await lookupHost(host);
  add('dns', 'پیدا کردن آدرس سایت (DNS)', lk.ok, lk.ok ? 'پیدا شد' : (lk.error || ''),
      lk.ok ? ('DNS: ' + (lk.addrs || []).join(', ')) : ('DNS: ' + (lk.error || '')));
  if (!lk.ok) return out;

  const tc = await tcpConnect(host, 443, 6000);
  add('tcp', 'اتصال امن به سایت', tc.ok, tc.ok ? 'برقرار' : (tc.error || ''));
  if (!tc.ok) return out;

  const ts = await tlsHandshake(host, null, 8000);
  add('tls', 'اعتبار امنیتی سایت', ts.ok,
      ts.ok ? 'معتبر' : 'گواهی معتبر نیست',
      ts.ok ? ('گواهی: ' + (ts.issuer || '—') + (ts.days != null ? ' · ' + ts.days + ' روز اعتبار' : '')) : ('گواهی: ' + (ts.error || '')));
  let lenientOk = false;
  if (!ts.ok) {
    const lt = await httpHead(base + '/?check=1', 9000, true);
    lenientOk = !!lt.ok;
    add('tls-lenient', 'اتصال جایگزین', lenientOk,
        lenientOk ? 'برقرار — برنامه از همین مسیر استفاده می‌کند' : (lt.error || 'HTTP ' + (lt.status || '—')),
        lenientOk ? 'مسیر جایگزین: برقرار' : ('مسیر جایگزین: ' + (lt.error || 'HTTP ' + (lt.status || '—'))));
  }

  const hp = await httpHead(base + '/?check=1', 9000, !ts.ok && lenientOk);
  add('http', 'پاسخ سرویس', hp.ok,
      hp.ok ? 'دریافت شد' : 'پاسخ نداد',
      hp.ok ? ('سرویس: HTTP ' + hp.status + (hp.app ? ' · ' + hp.app : '')) : ('سرویس: HTTP ' + (hp.status || '—') + (hp.error ? ' · ' + hp.error : '')));
  out.ok = hp.ok;
  return out;
}

/** یک خط خلاصه برای نمایش در عیب‌یابی — بدون جزئیات فنی */
function summary(rep) {
  if (!rep) return 'بررسی نشد';
  if (rep.ok) return 'ارتباط با سایت برقرار است';
  const step = (rep.steps || []).find(s => s.status === 'fail' && s.ui !== false);
  return step ? (step.title + ' — ' + (step.detail || 'ناموفق')) : 'ارتباط برقرار نشد';
}

/**
 * فقط مرحله‌هایی که کاربر باید ببیند — سه فیلد قابل‌نمایش.
 * جزئیات فنی (`raw`) عمداً حذف می‌شود تا هیچ‌وقت به رابط کاربری نرسد.
 */
function uiSteps(rep) {
  return ((rep && rep.steps) || [])
    .filter(s => s.ui !== false)
    .map(s => ({ id: s.id, title: s.title, status: s.status, detail: s.detail || '' }));
}

/** جزئیات کامل برای گزارش پشتیبانی (فقط داخل خودِ گزارش) */
function diagLines(rep) {
  return ((rep && rep.steps) || []).map(s => (s.raw || s.detail || '') + ' [' + s.status + ']');
}

module.exports = { run, summary, uiSteps, diagLines };
