// ساختار پروژه را به حالت استاندارد برمی‌گرداند
// ابتدا گزارش:  node tools/fix-layout.js
// سپس اجرا:    node tools/fix-layout.js --apply
const fs = require('fs'), path = require('path');
const root = path.join(__dirname, '..');
const APPLY = process.argv.includes('--apply');
const SKIP = /\\(node_modules|dist|dist2|out|\.git|win-unpacked|build-logs)(\\|$)/i;

const TARGETS = {
  'package.json': 'package.json',
  'main.js': 'main.js',
  'preload.js': 'preload.js',
  'index.html': path.join('renderer', 'index.html'),
  'app.js': path.join('renderer', 'app.js'),
  'styles.css': path.join('renderer', 'styles.css')
};

function walk(d, out = []) {
  for (const e of fs.readdirSync(d, { withFileTypes: true })) {
    const p = path.join(d, e.name);
    if (SKIP.test(p.slice(root.length))) continue;
    if (e.isDirectory()) walk(p, out); else out.push(p);
  }
  return out;
}
const all = walk(root);
const plan = [];
for (const [name, dest] of Object.entries(TARGETS)) {
  const destAbs = path.join(root, dest);
  if (fs.existsSync(destAbs)) { console.log('✔ موجود است:', dest); continue; }
  const found = all.filter(f => path.basename(f).toLowerCase() === name).sort((a, b) => a.length - b.length);
  if (!found.length) { console.log('✖ پیدا نشد:', name, '→ باید دستی ساخته/کپی شود'); continue; }
  if (found.length > 1) console.log('   چند نمونه پیدا شد:', found.map(f => path.relative(root, f)).join(' | '));
  plan.push([found[0], destAbs]);
  console.log('↔ انتقال:', path.relative(root, found[0]), '→', dest);
}
if (!APPLY) { console.log('\nبرای اجرای انتقال‌ها:  node tools/fix-layout.js --apply'); process.exit(0); }
for (const [s, d] of plan) { fs.mkdirSync(path.dirname(d), { recursive: true }); fs.renameSync(s, d); console.log('انجام شد:', path.relative(root, d)); }
try {
  const p = JSON.parse(fs.readFileSync(path.join(root, 'package.json'), 'utf8'));
  console.log('\nmain =', p.main, '| files =', JSON.stringify(p.build?.files));
  if (p.main !== 'main.js') console.log('⚠️ مقدار main باید "main.js" باشد.');
} catch { console.log('\n⚠️ package.json هنوز در ریشه نیست — از فایل زیر بسازش.'); }
console.log('\n✅ ساختار بررسی شد.');