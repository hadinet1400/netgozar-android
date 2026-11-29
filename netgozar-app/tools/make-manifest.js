// بعد از npm run dist اجرا کن: node tools/make-manifest.js
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const root = path.join(__dirname, '..');
const pkg = JSON.parse(fs.readFileSync(path.join(root, 'package.json'), 'utf8'));
const BASE = process.env.NG_RELEASE_BASE || 'https://netgozar.top/download/';
const exe = path.join(root, 'dist', `netgozar${pkg.version}.exe`);

if (!fs.existsSync(exe)) {
  console.error('فایل نصب پیدا نشد. اول npm run dist را اجرا کن:', exe);
  process.exit(1);
}
const buf = fs.readFileSync(exe);
const notes = process.argv.slice(2).join('\n') || `نسخه ${pkg.version}\n• بهبود پایداری اتصال\n• رفع باگ‌ها`;
const manifest = {
  version: pkg.version,
  url: BASE + `netgozar${pkg.version}.exe`,
  sha256: crypto.createHash('sha256').update(buf).digest('hex'),
  size: buf.length,
  mandatory: false,
  silent: true,
  publishedAt: new Date().toISOString(),
  notes
};
const out = path.join(root, 'dist', 'latest.json');
fs.writeFileSync(out, JSON.stringify(manifest, null, 2), 'utf8');
fs.writeFileSync(path.join(root, 'dist', 'version.txt'), pkg.version, 'utf8');
console.log('✅ ساخته شد:', out);
console.log(JSON.stringify(manifest, null, 2));
console.log('\nحالا این دو فایل را در ' + BASE + ' آپلود کن.');