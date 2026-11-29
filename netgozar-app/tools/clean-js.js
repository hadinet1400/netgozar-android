// tools/clean-js.js — حذف متن markdown از داخل فایل JS
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const target = process.argv[2] || 'renderer/app.js';
const APPLY = process.argv.includes('--apply');
const abs = path.join(ROOT, target);

const C = { r:'\x1b[0m', red:'\x1b[31m', grn:'\x1b[32m', yel:'\x1b[33m', cyn:'\x1b[36m', gry:'\x1b[90m', b:'\x1b[1m' };

let src = fs.readFileSync(abs, 'utf8');
if (src.charCodeAt(0) === 0xFEFF) src = src.slice(1);
const lines = src.split(/\r?\n/);

console.log(C.b + C.cyn + '\n══ پاک‌سازی ' + target + ' ══' + C.r);
console.log(C.gry + '  خطوط: ' + lines.length + ' · حالت: ' + (APPLY ? 'APPLY' : 'DRY-RUN') + C.r + '\n');

const removed = [];
const out = [];

for (let i = 0; i < lines.length; i++) {
  const l = lines[i];
  const t = l.trim();
  let kill = null;

  // عنوان markdown
  if (/^#{1,6}\s/.test(t)) kill = 'عنوان markdown';
  // fence کد
  else if (/^```/.test(t)) kill = 'fence کد';
  // خط جدول markdown
  else if (/^\|.*\|$/.test(t) && t.split('|').length > 2) kill = 'جدول markdown';
  // جداکننده markdown
  else if (/^(-{3,}|\*{3,}|_{3,})$/.test(t)) kill = 'جداکننده';
  // نقل قول بلاک
  else if (/^>\s/.test(t)) kill = 'blockquote';
  // لیست markdown فارسی خارج از رشته (مثل «• فایل»)
  else if (/^[•✅❌⚠️🔴🟡📦📁]\s/.test(t)) kill = 'لیست گزارش';
  // خط آلوده ترکیبی مثل: const p## `renderer/app.js`
  else if (/\b(const|let|var|function)\s+\w*#{1,6}\s/.test(l)) kill = 'کد + عنوان چسبیده';
  // بولت فارسی markdown
  else if (/^\s*[-*]\s+\*\*/.test(l)) kill = 'بولد markdown';

  if (kill) {
    removed.push({ line: i + 1, why: kill, text: t.slice(0, 110) });
    console.log(C.red + '  ✂ خط ' + (i + 1) + ' (' + kill + ')' + C.r);
    console.log(C.gry + '     ' + t.slice(0, 110) + C.r);
    continue;
  }
  out.push(l);
}

if (!removed.length) {
  console.log(C.grn + '  ✅ هیچ آلودگی markdown پیدا نشد' + C.r);
} else {
  console.log('\n' + C.yel + C.b + '  مجموع حذف: ' + removed.length + ' خط' + C.r);
}

/* تست سینتکس نتیجه */
const cleaned = out.join('\n');
const tmp = path.join(ROOT, '.clean-tmp.js');
fs.writeFileSync(tmp, cleaned, 'utf8');
const cp = require('child_process');
const res = cp.spawnSync(process.execPath, ['--check', tmp], { encoding: 'utf8' });
fs.unlinkSync(tmp);

console.log('\n' + C.b + '── سینتکس بعد از پاک‌سازی ──' + C.r);
if (res.status === 0) {
  console.log(C.grn + '  ✅ سالم می‌شود!' + C.r);
} else {
  const clean = String(res.stderr || '').replace(/\x1b\[[0-9;]*m/g, '');
  const loc = clean.split('\n').find(l => /\.js:\d+/.test(l)) || '';
  const syn = clean.split('\n').find(l => /^SyntaxError/.test(l)) || '';
  console.log(C.red + '  ❌ هنوز خطا دارد' + C.r);
  if (loc) console.log(C.gry + '  ' + loc.trim() + C.r);
  if (syn) console.log(C.yel + '  ' + syn + C.r);
  console.log(C.yel + '\n  ⚠️ یعنی فایل ناقص هم هست — بهتر است کل app.js را از نو جایگزین کنی.' + C.r);
}

if (APPLY && removed.length) {
  fs.copyFileSync(abs, abs + '.bak');
  fs.writeFileSync(abs, cleaned, 'utf8');
  console.log('\n' + C.grn + '  💾 ذخیره شد · نسخه قبلی: ' + path.basename(abs) + '.bak' + C.r);
} else if (removed.length) {
  console.log('\n' + C.cyn + '  💡 برای اعمال: node tools/clean-js.js ' + target + ' --apply' + C.r);
}
console.log('');