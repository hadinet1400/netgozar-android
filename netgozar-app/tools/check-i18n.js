'use strict';
/**
 * tools/check-i18n.js — بررسی پوشش ترجمه
 *
 * هر متن برچسب‌خوردهٔ data-i18n باید در renderer/i18n-en.json ترجمه داشته باشد.
 * خروج ۱ اگر ترجمه‌ای کم باشد.
 */
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const HTML = path.join(ROOT, 'renderer', 'index.html');
const DICT = path.join(ROOT, 'renderer', 'i18n-en.json');

const html = fs.readFileSync(HTML, 'utf8');
const dict = JSON.parse(fs.readFileSync(DICT, 'utf8'));

const FA = /[؀-ۿ]/;

function collect(re) {
  const out = new Set();
  let m;
  while ((m = re.exec(html))) {
    const v = m[1].trim();
    if (FA.test(v)) out.add(v);
  }
  return out;
}

const keys = new Set([
  ...collect(/data-i18n(?:\s[^>]*)?>([^<]+)</g),
  ...collect(/placeholder="([^"]+)"/g),
  ...collect(/title="([^"]+)"/g)
]);

const missing = [...keys].filter(k => !(k in dict));
const extra = Object.keys(dict).filter(k => !keys.has(k));

if (missing.length) {
  console.error('ترجمه‌های گمشده (' + missing.length + '):');
  missing.forEach(k => console.error('  - ' + k));
}
// کلیدهای اضافی متن‌های پویا (toast و رندر جاوااسکریپت) هستند — فقط گزارش می‌شوند
if (extra.length) console.log('کلیدهای پویا: ' + extra.length);
if (missing.length) process.exit(1);
console.log('i18n OK — ' + keys.size + ' رشته پوشش داده شد.');
