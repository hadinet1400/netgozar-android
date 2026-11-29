// قبل از بیلد: پروسه‌های قفل‌کننده را می‌بندد و dist را پاک می‌کند
const fs = require('fs'), path = require('path'), cp = require('child_process');
const root = path.join(__dirname, '..');
const dist = path.join(root, 'dist');
const sleep = ms => new Promise(r => setTimeout(r, ms));
const q = s => String(s).replace(/'/g, "''");

function killImage(name) {
  try { cp.execFileSync('taskkill', ['/F', '/T', '/IM', name], { stdio: 'ignore', windowsHide: true }); console.log('بسته شد:', name); } catch {}
}
function killByPath() {
  // فقط electron/xray مربوط به همین پروژه یا داده‌های NetGozar (به بقیه برنامه‌ها کاری ندارد)
  const ps = `Get-Process electron,xray -ErrorAction SilentlyContinue | Where-Object { $_.Path -like '${q(root)}*' -or $_.Path -like '*\\netgozar\\*' } | ForEach-Object { try { Stop-Process -Id $_.Id -Force -ErrorAction SilentlyContinue } catch {} }`;
  try { cp.execFileSync('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command', ps], { stdio: 'ignore', windowsHide: true }); } catch {}
}
async function rmrf(p, tries = 6) {
  for (let i = 0; i < tries; i++) {
    try { fs.rmSync(p, { recursive: true, force: true, maxRetries: 5, retryDelay: 400 }); } catch {}
    if (!fs.existsSync(p)) return true;
    await sleep(800);
  }
  return !fs.existsSync(p);
}
(async () => {
  killImage('NetGozar.exe');
  killImage('app-builder.exe');
  killByPath();
  await sleep(1000);
  if (!fs.existsSync(dist)) { console.log('پوشه dist وجود نداشت.'); console.log('✅ آماده ساخت.'); return; }
  const ok = await rmrf(dist);
  if (ok) console.log('پوشه dist پاک شد.');
  else {
    console.log('⚠️ dist کامل پاک نشد — تلاش برای پاک کردن win-unpacked…');
    const ok2 = await rmrf(path.join(dist, 'win-unpacked'));
    console.log(ok2 ? 'win-unpacked پاک شد.' : '❌ هنوز قفل است. پوشه dist را در Explorer ببند، آنتی‌ویروس را موقتاً خاموش کن یا با --config.directories.output=dist2 بساز.');
  }
  console.log('✅ آماده ساخت.');
})();