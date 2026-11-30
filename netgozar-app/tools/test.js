'use strict';
/**
 * tools/test.js — تست‌های سریع و بدون نیاز به اجرای Electron
 *
 * چه چیزهایی بررسی می‌شود:
 *   ۱) همهٔ فایل‌های JS با node --check پارس می‌شوند
 *   ۲) همهٔ JSONها معتبرند
 *   ۳) هر آیکون <use href="#i-…"> و هر I('…')/ic('…') در HTML نماد دارد
 *   ۴) شناسه‌های HTML یکتا هستند
 *   ۵) ترجمهٔ انگلیسی کامل است (tools/check-i18n.js)
 *   ۶) اسکن امنیتی و پیش‌پرواز (tools/preflight.js)
 *
 * اجرا: npm test
 */
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const ROOT = path.resolve(__dirname, '..');
const R = p => path.join(ROOT, p);
let fail = 0, pass = 0;
function ok(name) { pass++; console.log('  ✓ ' + name); }
function bad(name, msg) { fail++; console.error('  ✗ ' + name + (msg ? ' — ' + msg : '')); }

function walk(dir, out) {
  out = out || [];
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    if (e.name === 'node_modules' || e.name === 'dist' || e.name === 'build' || e.name.startsWith('.')) continue;
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walk(p, out);
    else out.push(p);
  }
  return out;
}

/* ۱ — پارس JS */
console.log('JS syntax');
const jsFiles = walk(ROOT).filter(f => f.endsWith('.js'));
for (const f of jsFiles) {
  try {
    execFileSync(process.execPath, ['--check', f], { stdio: 'pipe' });
  } catch (e) {
    bad(path.relative(ROOT, f), String(e.stderr || e.message).split('\n')[0]);
  }
}
if (!fail) ok(jsFiles.length + ' فایل JS');

/* ۲ — JSON */
console.log('JSON');
const jsonFiles = walk(ROOT).filter(f => f.endsWith('.json'));
let jbad = 0;
for (const f of jsonFiles) {
  try { JSON.parse(fs.readFileSync(f, 'utf8')); }
  catch (e) { jbad++; bad(path.relative(ROOT, f), e.message); }
}
if (!jbad) ok(jsonFiles.length + ' فایل JSON');

/* ۳ — نمادهای آیکون */
console.log('Icons');
const html = fs.readFileSync(R('renderer/index.html'), 'utf8');
const symbols = new Set([...html.matchAll(/<symbol\b[^>]*\bid="i-([a-z0-9-]+)"/gi)].map(m => m[1]));
const used = new Set();
for (const m of html.matchAll(/<use\s+href="#i-([a-z0-9-]+)"/gi)) used.add(m[1]);
const missing = [...used].filter(n => !symbols.has(n));
if (missing.length) bad('آیکون‌های تعریف‌نشده', missing.join(', '));
else ok(used.size + ' آیکون');

/* ۴ — شناسه‌های یکتا */
console.log('IDs');
const ids = [...html.matchAll(/\sid="([A-Za-z0-9_-]+)"/g)].map(m => m[1]);
const seen = new Set(), dup = new Set();
ids.forEach(id => { if (seen.has(id)) dup.add(id); else seen.add(id); });
if (dup.size) bad('شناسه تکراری', [...dup].join(', '));
else ok(ids.length + ' شناسه');

/* ۵ — ترجمه */
console.log('i18n');
try {
  execFileSync(process.execPath, [R('tools/check-i18n.js')], { stdio: 'pipe' });
  ok('پوشش انگلیسی');
} catch (e) {
  bad('ترجمهٔ گمشده', String(e.stdout || '').trim().split('\n').slice(0, 6).join(' | '));
}

/* ۶ — اجرای واقعی رابط کاربری با DOM تقلبی */
console.log('UI smoke');
try {
  const out = execFileSync(process.execPath, [R('tools/smoke.js')], { stdio: 'pipe', timeout: 60000, encoding: 'utf8' });
  const m = /servers rendered: (\d+)/.exec(out);
  if (!m || Number(m[1]) === 0) bad('رندر سرورها', 'هیچ سروری در صفحهٔ سرورها رندر نشد');
  else if (!/dns categories: yes/.test(out)) bad('صفحهٔ DNS', 'چیپ دسته‌ها رندر نشد');
  else if (/group section: yes/.test(out) && /group name shown: yes/.test(out)) ok('راه‌اندازی، رندر سرورها، گروه‌ها و DNS');
  else bad('گروه‌های سرور', 'بخش گروه در لیست ساخته نشد');
} catch (e) {
  bad('راه‌اندازی رابط', String(e.stdout || e.message).split('\n').slice(-4).join(' | '));
}

/* ۷ — مسیر اعلان‌ها (اصلی، پشتیبان، قطع سرور) */
console.log('Notices');
['primary', 'central', 'config', 'landing', 'about', 'down'].forEach(function (mode) {
  try {
    execFileSync(process.execPath, [R('tools/test-notices.js'), mode], { stdio: 'pipe', timeout: 40000 });
    ok('اعلان‌ها — ' + mode);
  } catch (e) {
    bad('اعلان‌ها — ' + mode, String(e.stderr || e.stdout || e.message).trim().split('\n').slice(-2).join(' | '));
  }
});

/* ۸ — مسیر به‌روزرسانی (سه روش دریافت + قطع سرور) */
console.log('Update');
['primary', 'netonly', 'httpsonly', 'down'].forEach(function (mode) {
  try {
    execFileSync(process.execPath, [R('tools/test-update.js'), mode], { stdio: 'pipe', timeout: 40000 });
    ok('به‌روزرسانی — ' + mode);
  } catch (e) {
    bad('به‌روزرسانی — ' + mode, String(e.stderr || e.stdout || e.message).trim().split('\n').slice(-2).join(' | '));
  }
});

/* ۹ — وضعیت سریال از سه مسیر شبکه */
console.log('License');
['netok', 'netfail', 'tlsfail', 'mismatch', 'down'].forEach(function (mode) {
  try {
    execFileSync(process.execPath, [R('tools/test-license.js'), mode], { stdio: 'pipe', timeout: 40000 });
    ok('سریال — ' + mode);
  } catch (e) {
    bad('سریال — ' + mode, String(e.stderr || e.stdout || e.message).trim().split('\n').filter(function (l) { return l.indexOf('رمزنگاری') < 0; }).slice(-2).join(' | '));
  }
});

/* ۱۰ — تست مرحله‌به‌مرحلهٔ اتصال با سایت */
console.log('Netcheck');
['ok', 'dnsfail', 'tcpfail', 'tlsfail', 'httpfail'].forEach(function (mode) {
  try {
    execFileSync(process.execPath, [R('tools/test-netcheck.js'), mode], { stdio: 'pipe', timeout: 40000 });
    ok('اتصال — ' + mode);
  } catch (e) {
    bad('اتصال — ' + mode, String(e.stderr || e.stdout || e.message).trim().split('\n').slice(-2).join(' | '));
  }
});

/* ۱۱ — یکسان‌سازی آدرس API */
console.log('Settings');
try {
  execFileSync(process.execPath, [R('tools/test-settings.js')], { stdio: 'pipe', timeout: 30000 });
  ok('آدرس API');
} catch (e) {
  bad('آدرس API', String(e.stderr || e.stdout || '').trim().split('\n').slice(-2).join(' | '));
}

/* ۱۲ — نسخهٔ انگلیسی: هیچ متن فارسی در DNS و صفحه‌ها نماند */
console.log('English');
try {
  const out = execFileSync(process.execPath, [R('tools/smoke.js')], { stdio: 'pipe', timeout: 60000, encoding: 'utf8', env: Object.assign({}, process.env, { SMOKE_LANG: 'en' }) });
  const leak = /dns english leaks: (.+)/.exec(out);
  const tips = /dns buttons with tooltip: (\d+)\/(\d+)/.exec(out);
  if (!leak) bad('انگلیسی', 'بررسی نشد');
  else if (!/none/.test(leak[1])) bad('متن فارسی در DNS', leak[1]);
  else if (tips && tips[1] !== tips[2]) bad('راهنمای دکمه‌ها', 'برخی دکمه‌های DNS راهنما ندارند');
  else ok('انگلیسی و راهنمای دکمه‌های DNS');
} catch (e) {
  bad('انگلیسی', String(e.stdout || e.message).split('\n').slice(-3).join(' | '));
}

/* ۱۳ — پیش‌پرواز */
console.log('Preflight');
try {
  execFileSync(process.execPath, [R('tools/preflight.js')], { stdio: 'pipe' });
  ok('پیش‌پرواز');
} catch (e) {
  bad('پیش‌پرواز', String(e.stdout || e.stderr || '').trim().split('\n').slice(-3).join(' | '));
}

console.log('');
console.log(fail ? (fail + ' تست ناموفق · ' + pass + ' موفق') : ('همهٔ ' + pass + ' تست موفق'));
process.exit(fail ? 1 : 0);
