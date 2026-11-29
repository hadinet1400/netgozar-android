// از PNGهای خودت در assets، فایل icon.ico و اندازه‌های کمبود را می‌سازد
// اجرا: node tools/png-to-ico.js
const fs = require('fs'), path = require('path');
const { generateIcons, decodePNG, resizeRGBA, encodePNG, buildIco, readPngSize } = require('./make-icons');

const root = path.join(__dirname, '..');
const DIRS = ['assets', 'build', path.join('renderer', 'assets'), 'tools', path.join('tools', 'assets')].map(d => path.join(root, d));
const ICO_SIZES = [16, 24, 32, 48, 64, 128, 256];

// اسکن همه PNGها و شناسایی اندازه واقعی (اسم فایل مهم نیست)
const bySize = new Map();
for (const dir of DIRS) {
  if (!fs.existsSync(dir)) continue;
  for (const f of fs.readdirSync(dir)) {
    if (!/\.png$/i.test(f)) continue;
    const file = path.join(dir, f);
    let s; try { s = readPngSize(file); } catch { continue; }
    if (!s || s.width !== s.height) continue;
    if (!bySize.has(s.width)) bySize.set(s.width, file);
  }
}
if (!bySize.size) {
  console.log('هیچ PNG مربعی پیدا نشد — آیکون پیش‌فرض ساخته می‌شود.');
  generateIcons(path.join(root, 'assets'));
  for (const [s, f] of [[512, 'icon.png'], [256, 'logo.png'], [32, 'tray.png'], [16, 'tray16.png']]) bySize.set(s, path.join(root, 'assets', f));
}
// بزرگ‌ترین تصویر = منبع اصلی
const baseSize = Math.max(...bySize.keys());
const baseFile = bySize.get(baseSize);
const base = decodePNG(fs.readFileSync(baseFile));
console.log('منبع اصلی:', path.relative(root, baseFile), `(${baseSize}×${baseSize})`);

const pngOfSize = n => {
  if (bySize.has(n)) return fs.readFileSync(bySize.get(n));
  return encodePNG(n, n, resizeRGBA(base.data, base.width, base.height, n, n));
};
// ساخت ICO چنداندازه
const ico = buildIco(ICO_SIZES.map(s => ({ size: s, buf: pngOfSize(s) })));
for (const d of [path.join(root, 'build'), path.join(root, 'assets')]) {
  fs.mkdirSync(d, { recursive: true });
  fs.writeFileSync(path.join(d, 'icon.ico'), ico);
  console.log('ساخته شد:', path.relative(root, path.join(d, 'icon.ico')));
}
// پر کردن اندازه‌های کمبود از آیکون خودت (فایل موجود بازنویسی نمی‌شود)
for (const [name, size] of [['icon.png', 512], ['logo.png', 256], ['tray.png', 32], ['tray16.png', 16]]) {
  const p = path.join(root, 'assets', name);
  if (fs.existsSync(p)) { console.log('موجود بود:', 'assets/' + name); continue; }
  fs.writeFileSync(p, pngOfSize(size));
  console.log('ساخته شد از آیکون خودت:', 'assets/' + name);
}
console.log('\n✅ آماده. حالا npm run dist را بزن.');