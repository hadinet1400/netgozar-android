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

// متن‌های جاوااسکریپتی (دکمه‌ها، پیام‌ها، برچسب‌ها) هم سنجیده می‌شوند
const JS_FILES = ['renderer/app.js', 'renderer/extra.js', 'renderer/engine.js'];
const jsKeys = new Set();
for (const rel of JS_FILES) {
  let src = '';
  try { src = fs.readFileSync(path.join(ROOT, rel), 'utf8'); } catch (e) { continue; }
  const re = /(['"])((?:\\.|(?!\1)[^\\\n])*)\1/g;
  let m;
  while ((m = re.exec(src))) {
    const t = m[2].trim();
    if (!t || !FA.test(t)) continue;
    if (t.indexOf('<') >= 0 || t.indexOf('>') >= 0) continue;      // قطعهٔ HTML
    if (t.startsWith(' ') || t.endsWith(' ')) continue;            // تکهٔ جمله
    if (/[\u0000-\u001f]/.test(t)) continue;
    jsKeys.add(t);
  }
}
for (const k of jsKeys) keys.add(k);

/* ---- متن‌های فرایند اصلی (منوی تری، راست‌کلیک، اعلان‌ها) ---- */
let mainDict = '';
try { mainDict = fs.readFileSync(path.join(ROOT, 'core', 'i18n-main.js'), 'utf8'); } catch (e) {}
const mainKeys = new Set();
try {
  const mainSrc = fs.readFileSync(path.join(ROOT, 'main.js'), 'utf8');
  let m2;
  const reMt = /mt\((['"])((?:\\.|(?!\1)[^\\\n])*)\1\)/g;
  while ((m2 = reMt.exec(mainSrc))) mainKeys.add(m2[2]);
} catch (e) {}
for (const f of ['xray.js', 'license.js', 'logger.js']) {
  try {
    const src = fs.readFileSync(path.join(ROOT, 'core', f), 'utf8');
    const reN = /notify\(\s*[^,]+,\s*(['"])((?:\\.|(?!\1)[^\\\n])*)\1/g;
    let m3;
    while ((m3 = reN.exec(src))) { const t = m3[2]; if (t.trim() && FA.test(t)) mainKeys.add(t); }
  } catch (e) {}
}
const mainMissing = [...mainKeys].filter(k => mainDict.indexOf("'" + k + "'") < 0 && mainDict.indexOf('"' + k + '"') < 0);

const missing = [...keys].filter(k => !(k in dict));
const extra = Object.keys(dict).filter(k => !keys.has(k));

if (missing.length) {
  console.error('ترجمه‌های گمشده (' + missing.length + '):');
  missing.forEach(k => console.error('  - ' + k));
}
// کلیدهای اضافی متن‌های پویا (toast و رندر جاوااسکریپت) هستند — فقط گزارش می‌شوند
if (extra.length) console.log('کلیدهای پویا: ' + extra.length);
if (mainMissing.length) {
  console.error('ترجمه‌نشده در فرایند اصلی (' + mainMissing.length + '):');
  mainMissing.forEach(k => console.error('  - ' + k));
}
if (missing.length || mainMissing.length) process.exit(1);
console.log('i18n OK — ' + (keys.size + mainMissing.length + mainKeys.size) + ' رشته (HTML + JS + فرایند اصلی) پوشش داده شد.');
