const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const SKIP = new Set(['node_modules', 'dist', '.git', 'reports', 'NetGozarData', '.cache', '.vscode', '.idea']);
const EXT = /\.(js|json|css|html|php|sql|nsh|txt|md|yml|yaml)$/i;

let scanned = 0;
const fixed = [];
const failed = [];

function walk(rel) {
  const dir = path.join(ROOT, rel);
  let ents;
  try { ents = fs.readdirSync(dir, { withFileTypes: true }); } catch (e) { return; }
  for (const e of ents) {
    const r = rel ? rel + '/' + e.name : e.name;
    if (e.isDirectory()) {
      if (!SKIP.has(e.name)) walk(r);
      continue;
    }
    if (!EXT.test(e.name)) continue;
    scanned++;
    const p = path.join(ROOT, r);
    let b;
    try { b = fs.readFileSync(p); } catch (err) { continue; }
    if (b.length >= 3 && b[0] === 0xEF && b[1] === 0xBB && b[2] === 0xBF) {
      try {
        fs.writeFileSync(p, b.slice(3));
        fixed.push(r);
      } catch (err) {
        failed.push(r + ' — ' + err.message);
      }
    }
  }
}

walk('');

console.log('فایل‌های بررسی‌شده: ' + scanned);
if (fixed.length) {
  console.log('BOM حذف شد از ' + fixed.length + ' فایل:');
  fixed.forEach(function (f) { console.log('  - ' + f); });
} else {
  console.log('هیچ فایلی BOM نداشت.');
}
if (failed.length) {
  console.log('ناموفق:');
  failed.forEach(function (f) { console.log('  ! ' + f); });
  process.exit(1);
}