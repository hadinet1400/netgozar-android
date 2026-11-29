// tools/check-js.js — نمایش دقیق خطای سینتکس + اسکن ساختاری
const fs = require('fs');
const path = require('path');
const cp = require('child_process');

const ROOT = path.resolve(__dirname, '..');
const target = process.argv[2] || 'renderer/app.js';
const abs = path.join(ROOT, target);

const C = { r: '\x1b[0m', red: '\x1b[31m', grn: '\x1b[32m', yel: '\x1b[33m', cyn: '\x1b[36m', gry: '\x1b[90m', b: '\x1b[1m' };

if (!fs.existsSync(abs)) { console.log(C.red + 'فایل نیست: ' + target + C.r); process.exit(1); }

let src = fs.readFileSync(abs, 'utf8');
const hadBOM = src.charCodeAt(0) === 0xFEFF;
if (hadBOM) src = src.slice(1);
const lines = src.split(/\r?\n/);

console.log(C.b + C.cyn + '\n══ بررسی ' + target + ' ══' + C.r);
console.log(C.gry + '  حجم: ' + Buffer.byteLength(src) + ' بایت · خطوط: ' + lines.length + ' · BOM: ' + (hadBOM ? 'دارد ⚠️' : 'ندارد') + C.r);

/* ---------- ۱. خطای واقعی Node ---------- */
console.log(C.b + '\n── خطای Node ──' + C.r);
const res = cp.spawnSync(process.execPath, ['--check', abs], { encoding: 'utf8', maxBuffer: 10 * 1024 * 1024 });
let errLine = null;
if (res.status === 0) {
  console.log(C.grn + '  ✅ سینتکس سالم است' + C.r);
} else {
  const raw = String(res.stderr || res.stdout || '');
  // پاک‌سازی رنگ‌های ANSI
  const clean = raw.replace(/\x1b\[[0-9;]*m/g, '');
  const ls = clean.split('\n');
  // پیدا کردن خط فایل + شماره خط
  for (let i = 0; i < ls.length; i++) {
    if (ls[i].includes(target.replace(/\//g, path.sep)) || /app\.js:\d+/.test(ls[i])) {
      const m = ls[i].match(/:(\d+)\s*$/);
      if (m) errLine = parseInt(m[1]);
      console.log(C.red + '  ' + ls[i] + C.r);
      for (let j = i + 1; j < Math.min(i + 6, ls.length); j++) {
        if (/^SyntaxError/.test(ls[j])) { console.log(C.yel + '  ' + ls[j] + C.r); break; }
        if (ls[j].trim() && !ls[j].startsWith('at ')) console.log(C.gry + '  ' + ls[j] + C.r);
      }
      break;
    }
  }
  const se = ls.find(l => l.startsWith('SyntaxError'));
  if (se && !errLine) console.log(C.yel + '  ' + se + C.r);
  if (!errLine) {
    const m2 = clean.match(/(\w+\.js):(\d+)/);
    if (m2) errLine = parseInt(m2[2]);
  }
  if (errLine) {
    console.log(C.b + '\n── کد اطراف خط ' + errLine + ' ──' + C.r);
    for (let n = Math.max(1, errLine - 6); n <= Math.min(lines.length, errLine + 5); n++) {
      const mark = n === errLine ? C.red + '▶ ' : C.gry + '  ';
      console.log(mark + String(n).padStart(5) + ' │ ' + (lines[n - 1] || '') + C.r);
    }
  }
}

/* ---------- ۲. اسکن ساختاری (نادیده گرفتن رشته/کامنت/regex) ---------- */
console.log(C.b + '\n── توازن براکت‌ها ──' + C.r);
const stack = [];
const pairs = { ')': '(', ']': '[', '}': '{' };
let line = 1, col = 0, prevSig = '';
let i = 0, problems = [];
const N = src.length;

function push(ch, ln, cl) { stack.push({ ch, ln, cl }); }

while (i < N) {
  const c = src[i];
  col++;
  if (c === '\n') { line++; col = 0; i++; continue; }

  // کامنت خطی
  if (c === '/' && src[i + 1] === '/') { while (i < N && src[i] !== '\n') i++; continue; }
  // کامنت بلوکی
  if (c === '/' && src[i + 1] === '*') {
    const start = line;
    i += 2;
    while (i < N && !(src[i] === '*' && src[i + 1] === '/')) { if (src[i] === '\n') { line++; col = 0; } i++; }
    if (i >= N) problems.push('کامنت بلوکی بسته نشده از خط ' + start);
    i += 2; continue;
  }
  // رشته‌ها
  if (c === '"' || c === "'" || c === '`') {
    const q = c, start = line; let closed = false;
    i++;
    while (i < N) {
      if (src[i] === '\\') { i += 2; continue; }
      if (src[i] === '\n') { line++; col = 0; if (q !== '`') { problems.push('رشته ' + q + ' در خط ' + start + ' بسته نشده (newline)'); break; } }
      if (src[i] === q) { closed = true; i++; break; }
      i++;
    }
    if (!closed && q === '`') problems.push('template literal بسته نشده از خط ' + start);
    prevSig = 'S'; continue;
  }
  // regex literal (تشخیص تقریبی)
  if (c === '/' && '(,=:[!&|?{;+'.includes(prevSig)) {
    i++; let cls = false, closed = false;
    while (i < N) {
      if (src[i] === '\\') { i += 2; continue; }
      if (src[i] === '[') cls = true;
      else if (src[i] === ']') cls = false;
      else if (src[i] === '/' && !cls) { i++; closed = true; break; }
      else if (src[i] === '\n') break;
      i++;
    }
    while (i < N && /[a-z]/.test(src[i])) i++;
    if (closed) { prevSig = 'R'; continue; }
  }

  if (c === '(' || c === '[' || c === '{') push(c, line, col);
  else if (c === ')' || c === ']' || c === '}') {
    if (!stack.length) problems.push('بستن اضافی «' + c + '» در خط ' + line + ' ستون ' + col);
    else if (stack[stack.length - 1].ch !== pairs[c]) {
      const o = stack.pop();
      problems.push('عدم تطابق: «' + o.ch + '» خط ' + o.ln + ' با «' + c + '» خط ' + line);
    } else stack.pop();
  }
  if (!/\s/.test(c)) prevSig = c;
  i++;
}
for (const s of stack) problems.push('باز مانده: «' + s.ch + '» از خط ' + s.ln + ' ستون ' + s.cl);

if (!problems.length) console.log(C.grn + '  ✅ همه براکت‌ها متوازن هستند' + C.r);
else {
  problems.slice(0, 25).forEach(p => console.log(C.red + '  ❌ ' + p + C.r));
  if (problems.length > 25) console.log(C.gry + '  … و ' + (problems.length - 25) + ' مورد دیگر' + C.r);
  // نمایش اولین مشکل بازمانده
  const first = stack[0];
  if (first) {
    console.log(C.b + '\n── محل باز شدن اولین براکت بسته‌نشده (خط ' + first.ln + ') ──' + C.r);
    for (let n = Math.max(1, first.ln - 3); n <= Math.min(lines.length, first.ln + 8); n++) {
      const mark = n === first.ln ? C.yel + '▶ ' : C.gry + '  ';
      console.log(mark + String(n).padStart(5) + ' │ ' + (lines[n - 1] || '') + C.r);
    }
  }
}

/* ---------- ۳. الگوهای مشکوک ---------- */
console.log(C.b + '\n── الگوهای مشکوک ──' + C.r);
const suspects = [
  [/^\s*(?:const|let|var|function)\s*$/g, 'تعریف ناقص'],
  [/[\u200B-\u200F\u202A-\u202E\uFEFF]/g, 'کاراکتر نامرئی یونیکد'],
  [/[\u0600-\u06FF]+\s*\(/g, 'نام تابع فارسی'],
  [/؛|،/g, 'نقطه‌ویرگول/کامای فارسی'],
  [/\.\.\.\s*$/g, 'سه‌نقطه پایانی (کد ناقص)'],
  [/^\s*\}\s*\}\s*\}\s*\}/g, 'براکت‌های پشت‌سرهم مشکوک']
];
let found = 0;
lines.forEach((l, idx) => {
  for (const [re, label] of suspects) {
    re.lastIndex = 0;
    if (re.test(l)) {
      console.log(C.yel + '  ⚠️  خط ' + (idx + 1) + ' — ' + label + C.r);
      console.log(C.gry + '      ' + l.trim().slice(0, 140) + C.r);
      found++;
      break;
    }
  }
});
if (!found) console.log(C.grn + '  ✅ مورد مشکوکی نیست' + C.r);

/* ---------- ۴. توابع تکراری ---------- */
console.log(C.b + '\n── توابع تکراری ──' + C.r);
const seen = {};
lines.forEach((l, idx) => {
  const m = l.match(/^\s*(?:async\s+)?function\s+([A-Za-z_$][\w$]*)\s*\(/);
  if (m) (seen[m[1]] = seen[m[1]] || []).push(idx + 1);
});
const dup = Object.entries(seen).filter(([, v]) => v.length > 1);
if (!dup.length) console.log(C.grn + '  ✅ تابع تکراری نیست' + C.r);
else dup.forEach(([n, v]) => console.log(C.yel + '  ⚠️  ' + n + ' در خطوط: ' + v.join(', ') + C.r));

console.log('');
process.exit(res.status === 0 && !problems.length ? 0 : 1);