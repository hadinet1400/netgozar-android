// tools/organize.js — مرتب‌سازی فایل‌ها + گزارش کامل
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const args = process.argv.slice(2);
const APPLY = args.includes('--apply');
const QUIET = args.includes('--quiet');

/* ---------- رنگ ترمینال ---------- */
const C = {
  reset: '\x1b[0m', dim: '\x1b[2m', bold: '\x1b[1m',
  red: '\x1b[31m', green: '\x1b[32m', yellow: '\x1b[33m',
  blue: '\x1b[34m', magenta: '\x1b[35m', cyan: '\x1b[36m', gray: '\x1b[90m'
};
const p = (s = '') => { if (!QUIET) console.log(s); };
const ok = s => p(C.green + '  ✅ ' + s + C.reset);
const bad = s => p(C.red + '  ❌ ' + s + C.reset);
const warn = s => p(C.yellow + '  ⚠️  ' + s + C.reset);
const info = s => p(C.cyan + '  ℹ️  ' + s + C.reset);
const move = s => p(C.magenta + '  📦 ' + s + C.reset);
const head = s => p('\n' + C.bold + C.blue + '══ ' + s + ' ══' + C.reset);

/* ---------- ساختار مورد انتظار ---------- */
const EXPECTED = {
  '': ['main.js', 'preload.js', 'package.json'],
  'core': [
    'index.js', 'logger.js', 'store.js', 'icons.js', 'firewall.js', 'dns.js',
    'network.js', 'rules.js', 'serial.js', 'gaming.js', 'xray.js',
    'subscriptions.js', 'doctor.js', 'update.js', 'license.js', 'cloudsub.js'
  ],
  'renderer': ['index.html', 'app.js', 'styles.css'],
  'tools': ['make-icons.js', 'png-to-ico.js', 'clean-dist.js', 'make-manifest.js', 'organize.js'],
  'api': ['index.php', 'config.php', 'database.sql', '.htaccess', 'upgrade.sql'],
  'api/middleware': ['auth.php', 'serial-check.php'],
  'api/routes': ['admin.php', 'serial.php', 'subscription.php', 'rules.php', 'bale-bot.php', 'usage.php'],
  'api/services': ['SerialService.php', 'SubscriptionService.php', 'BaleBotService.php', 'PaymentService.php', 'UserService.php', 'ServerService.php'],
  'api/panel': ['index.html']
};

/* ---------- فایل‌های حیاتی (نبودشان = برنامه کار نمی‌کند) ---------- */
const CRITICAL = new Set([
  'main.js', 'preload.js', 'package.json',
  'core/index.js', 'core/logger.js', 'core/store.js', 'core/icons.js',
  'core/firewall.js', 'core/dns.js', 'core/network.js', 'core/rules.js',
  'core/gaming.js', 'core/xray.js', 'core/subscriptions.js', 'core/doctor.js',
  'core/update.js', 'core/license.js', 'core/cloudsub.js',
  'renderer/index.html', 'renderer/app.js', 'renderer/styles.css'
]);

/* ---------- نگاشت جابجایی: نام فایل → پوشه مقصد ---------- */
const MOVE_MAP = {
  // core
  'logger.js': 'core', 'store.js': 'core', 'icons.js': 'core', 'firewall.js': 'core',
  'dns.js': 'core', 'network.js': 'core', 'rules.js': 'core', 'serial.js': 'core',
  'gaming.js': 'core', 'xray.js': 'core', 'subscriptions.js': 'core',
  'doctor.js': 'core', 'update.js': 'core', 'license.js': 'core', 'cloudsub.js': 'core',
  // renderer
  'app.js': 'renderer', 'styles.css': 'renderer',
  // tools
  'make-icons.js': 'tools', 'png-to-ico.js': 'tools',
  'clean-dist.js': 'tools', 'make-manifest.js': 'tools',
  // api services
  'SerialService.php': 'api/services', 'SubscriptionService.php': 'api/services',
  'BaleBotService.php': 'api/services', 'PaymentService.php': 'api/services',
  'UserService.php': 'api/services', 'ServerService.php': 'api/services',
  // api middleware
  'auth.php': 'api/middleware', 'serial-check.php': 'api/middleware',
  // api routes
  'admin.php': 'api/routes', 'serial.php': 'api/routes',
  'subscription.php': 'api/routes', 'usage.php': 'api/routes', 'bale-bot.php': 'api/routes',
  // api root
  'config.php': 'api', 'database.sql': 'api', 'upgrade.sql': 'api'
};

/* فایل‌هایی که هم‌نام هستند و باید دستی تصمیم گرفت */
const AMBIGUOUS = {
  'index.js': ['core/index.js', 'api/index.php'],
  'index.html': ['renderer/index.html', 'api/panel/index.html'],
  'rules.php': ['api/routes/rules.php']
};

const SKIP_DIRS = new Set(['node_modules', '.git', 'dist', 'build', '.idea', '.vscode', 'NetGozarData']);

/* ---------- ابزار ---------- */
function exists(rel) { try { return fs.existsSync(path.join(ROOT, rel)); } catch { return false; } }
function isFile(rel) { try { return fs.statSync(path.join(ROOT, rel)).isFile(); } catch { return false; } }
function size(rel) { try { return fs.statSync(path.join(ROOT, rel)).size; } catch { return 0; } }
function human(n) {
  if (n < 1024) return n + ' B';
  if (n < 1048576) return (n / 1024).toFixed(1) + ' KB';
  return (n / 1048576).toFixed(2) + ' MB';
}
function mkdirp(rel) {
  const abs = path.join(ROOT, rel);
  if (!fs.existsSync(abs)) { fs.mkdirSync(abs, { recursive: true }); return true; }
  return false;
}
function walk(dir, base = '', out = []) {
  let entries;
  try { entries = fs.readdirSync(path.join(ROOT, dir), { withFileTypes: true }); } catch { return out; }
  for (const e of entries) {
    const rel = base ? base + '/' + e.name : e.name;
    if (e.isDirectory()) { if (!SKIP_DIRS.has(e.name)) walk(path.join(dir, e.name), rel, out); }
    else out.push(rel);
  }
  return out;
}

/* ---------- شروع ---------- */
const report = { moved: [], created: [], missingCritical: [], missingOptional: [], ambiguous: [], syntax: [], empty: [], dupes: [] };

p(C.bold + C.cyan + '\n╔══════════════════════════════════════════╗');
p('║   NetGozar — Organize & Audit Tool       ║');
p('╚══════════════════════════════════════════╝' + C.reset);
p(C.gray + '  Root: ' + ROOT + C.reset);
p(C.gray + '  Mode: ' + (APPLY ? C.yellow + 'APPLY (تغییرات اعمال می‌شود)' : C.green + 'DRY-RUN (فقط گزارش)') + C.reset);

/* ===== ۱. ساخت پوشه‌ها ===== */
head('۱. بررسی پوشه‌ها');
for (const dir of Object.keys(EXPECTED)) {
  if (!dir) continue;
  if (exists(dir)) ok(dir + '/');
  else {
    if (APPLY) { mkdirp(dir); report.created.push(dir); move('ساخته شد: ' + dir + '/'); }
    else warn('نیست: ' + dir + '/  (با --apply ساخته می‌شود)');
  }
}

/* ===== ۲. جابجایی فایل‌های پراکنده ===== */
head('۲. جابجایی فایل‌های پراکنده');
const rootFiles = (() => { try { return fs.readdirSync(ROOT, { withFileTypes: true }).filter(e => e.isFile()).map(e => e.name); } catch { return []; } })();
let moveCount = 0;
for (const f of rootFiles) {
  const dest = MOVE_MAP[f];
  if (!dest) continue;
  const target = dest + '/' + f;
  if (exists(target)) { warn(f + ' هم در ریشه هست هم در ' + dest + '/ — نسخه ریشه اضافی است'); report.dupes.push(f); continue; }
  if (APPLY) {
    mkdirp(dest);
    fs.renameSync(path.join(ROOT, f), path.join(ROOT, target));
    report.moved.push(f + ' → ' + target);
    move(f + '  →  ' + target);
  } else {
    move('(پیشنهاد) ' + f + '  →  ' + target);
  }
  moveCount++;
}
// index.html و index.js در ریشه — مبهم
for (const f of ['index.html', 'index.js']) {
  if (rootFiles.includes(f)) {
    warn(f + ' در ریشه پیدا شد — مقصد مبهم است (' + (AMBIGUOUS[f] || []).join(' یا ') + ')');
    report.ambiguous.push(f);
  }
}
if (!moveCount && !report.ambiguous.length) ok('فایل پراکنده‌ای در ریشه نیست');

/* ===== ۳. موجودی فایل‌های مورد انتظار ===== */
head('۳. موجودی فایل‌ها');
for (const [dir, files] of Object.entries(EXPECTED)) {
  p(C.dim + '\n  📁 ' + (dir || '.') + '/' + C.reset);
  for (const f of files) {
    const rel = dir ? dir + '/' + f : f;
    if (isFile(rel)) {
      const sz = size(rel);
      if (sz === 0) { bad(rel + '  (خالی! 0 بایت)'); report.empty.push(rel); }
      else ok(rel + C.gray + '  ' + human(sz) + C.reset);
    } else {
      if (CRITICAL.has(rel)) { bad(rel + '  ← حیاتی! برنامه بدون این کار نمی‌کند'); report.missingCritical.push(rel); }
      else { warn(rel + '  (اختیاری / هنوز ساخته نشده)'); report.missingOptional.push(rel); }
    }
  }
}

/* ===== ۴. تست سینتکس JS ===== */
head('۴. تست سینتکس فایل‌های JS');
const cp = require('child_process');
const jsFiles = walk('.').filter(f => /\.js$/i.test(f) && !f.startsWith('dist/') && !f.startsWith('node_modules/'));
for (const f of jsFiles) {
  const r = cp.spawnSync(process.execPath, ['--check', path.join(ROOT, f)], { encoding: 'utf8' });
  if (r.status === 0) ok(f);
  else {
    const err = String(r.stderr || '').split('\n').filter(l => l.trim()).slice(-3).join(' | ');
    bad(f + '\n      ' + C.yellow + err + C.reset);
    report.syntax.push({ file: f, error: err });
  }
}

/* ===== ۵. تست سینتکس PHP (اگر php موجود بود) ===== */
head('۵. تست سینتکس فایل‌های PHP');
const phpCheck = cp.spawnSync(process.platform === 'win32' ? 'where' : 'which', ['php'], { encoding: 'utf8' });
if (phpCheck.status === 0) {
  const phpFiles = walk('.').filter(f => /\.php$/i.test(f));
  for (const f of phpFiles) {
    const r = cp.spawnSync('php', ['-l', path.join(ROOT, f)], { encoding: 'utf8' });
    if (r.status === 0) ok(f);
    else { bad(f + ' — ' + String(r.stdout || r.stderr).trim().split('\n')[0]); report.syntax.push({ file: f, error: 'PHP syntax' }); }
  }
} else {
  info('PHP CLI روی سیستم نیست — تست سینتکس PHP رد شد (روی هاست تست کن)');
}

/* ===== ۶. بررسی package.json ===== */
head('۶. بررسی package.json');
if (isFile('package.json')) {
  try {
    const pkg = JSON.parse(fs.readFileSync(path.join(ROOT, 'package.json'), 'utf8'));
    ok('name: ' + pkg.name + '  version: ' + pkg.version);
    ok('main: ' + (pkg.main || 'main.js'));
    const needScripts = ['start', 'dist'];
    for (const s of needScripts) {
      if (pkg.scripts?.[s]) ok('script "' + s + '": ' + pkg.scripts[s]);
      else warn('script "' + s + '" تعریف نشده');
    }
    if (pkg.devDependencies?.electron) ok('electron: ' + pkg.devDependencies.electron);
    else if (pkg.dependencies?.electron) ok('electron: ' + pkg.dependencies.electron);
    else bad('electron در dependencies نیست!');
    if (pkg.build) ok('بخش build موجود است'); else warn('بخش build نیست — بیلد نصبی کار نمی‌کند');
  } catch (e) { bad('package.json خراب است: ' + e.message); report.syntax.push({ file: 'package.json', error: e.message }); }
} else bad('package.json نیست!');

/* ===== ۷. بررسی node_modules ===== */
head('۷. وابستگی‌ها');
if (exists('node_modules')) {
  ok('node_modules نصب شده');
  if (exists('node_modules/electron')) ok('electron نصب شده');
  else bad('electron نصب نیست → npm install');
} else {
  bad('node_modules نیست → دستور: npm install');
}

/* ===== ۸. assets ===== */
head('۸. آیکون‌ها و منابع');
const assets = ['assets/icon.png', 'assets/icon.ico', 'assets/logo.png', 'assets/tray.png', 'assets/tray16.png', 'build/icon.ico'];
for (const a of assets) {
  if (isFile(a)) ok(a + C.gray + '  ' + human(size(a)) + C.reset);
  else warn(a + '  (نیست — موقع اجرا خودکار ساخته می‌شود)');
}

/* ===== ۹. فایل‌های تست خطرناک ===== */
head('۹. فایل‌های موقت / خطرناک');
const DANGER = ['test-db.php', 'test-all.php', 'reset-admin.php', 'ping.php', 'api/test-db.php', 'api/test-all.php', 'api/reset-admin.php', 'api/ping.php', 'api/routes/test-route.php', 'api/routes/test-admin.php'];
let dangerFound = 0;
for (const d of DANGER) {
  if (isFile(d)) { bad(d + '  ← امنیتی! قبل از آپلود حذف کن'); dangerFound++; }
}
if (!dangerFound) ok('فایل تست خطرناکی نیست');

/* ===== خلاصه ===== */
head('📊 خلاصه گزارش');
const totalExpected = Object.values(EXPECTED).flat().length;
const totalPresent = Object.entries(EXPECTED).flatMap(([d, fs2]) => fs2.map(f => d ? d + '/' + f : f)).filter(isFile).length;

p('');
p(C.bold + '  فایل‌های موجود:      ' + C.green + totalPresent + '/' + totalExpected + C.reset);
p(C.bold + '  جابجا شده:           ' + C.magenta + report.moved.length + C.reset);
p(C.bold + '  پوشه ساخته شده:      ' + C.magenta + report.created.length + C.reset);
p(C.bold + '  حیاتی غایب:          ' + (report.missingCritical.length ? C.red : C.green) + report.missingCritical.length + C.reset);
p(C.bold + '  اختیاری غایب:        ' + C.yellow + report.missingOptional.length + C.reset);
p(C.bold + '  خطای سینتکس:         ' + (report.syntax.length ? C.red : C.green) + report.syntax.length + C.reset);
p(C.bold + '  فایل خالی:           ' + (report.empty.length ? C.red : C.green) + report.empty.length + C.reset);
p(C.bold + '  مبهم / تکراری:       ' + C.yellow + (report.ambiguous.length + report.dupes.length) + C.reset);

if (report.missingCritical.length) {
  p('\n' + C.red + C.bold + '  🔴 فایل‌های حیاتی که باید بسازی:' + C.reset);
  report.missingCritical.forEach(f => p(C.red + '     • ' + f + C.reset));
}
if (report.empty.length) {
  p('\n' + C.red + C.bold + '  🔴 فایل‌های خالی (محتوا کپی نشده):' + C.reset);
  report.empty.forEach(f => p(C.red + '     • ' + f + C.reset));
}
if (report.syntax.length) {
  p('\n' + C.red + C.bold + '  🔴 خطاهای سینتکس:' + C.reset);
  report.syntax.forEach(s => p(C.red + '     • ' + s.file + C.reset + C.gray + ' → ' + s.error + C.reset));
}
if (report.missingOptional.length) {
  p('\n' + C.yellow + '  🟡 اختیاری / آینده:' + C.reset);
  report.missingOptional.forEach(f => p(C.yellow + '     • ' + f + C.reset));
}

/* ذخیره گزارش JSON */
const outDir = path.join(ROOT, 'reports');
if (APPLY || args.includes('--report')) {
  try {
    fs.mkdirSync(outDir, { recursive: true });
    const stamp = new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-');
    const file = path.join(outDir, 'audit-' + stamp + '.json');
    fs.writeFileSync(file, JSON.stringify({
      root: ROOT, mode: APPLY ? 'apply' : 'dry-run', at: new Date().toISOString(),
      present: totalPresent, expected: totalExpected, ...report
    }, null, 2), 'utf8');
    p('\n' + C.gray + '  📄 گزارش ذخیره شد: reports/audit-' + stamp + '.json' + C.reset);
  } catch (e) { warn('ذخیره گزارش ناموفق: ' + e.message); }
}

p('');
if (!APPLY) {
  p(C.cyan + C.bold + '  💡 برای اعمال تغییرات (ساخت پوشه + جابجایی):' + C.reset);
  p(C.bold + '     node tools/organize.js --apply' + C.reset);
} else if (!report.missingCritical.length && !report.syntax.length && !report.empty.length) {
  p(C.green + C.bold + '  🎉 همه چیز سالم است! دستور بعدی: npm start' + C.reset);
} else {
  p(C.yellow + C.bold + '  ⚠️  موارد بالا را رفع کن، بعد دوباره اجرا کن.' + C.reset);
}
p('');

process.exit(report.missingCritical.length || report.syntax.length || report.empty.length ? 1 : 0);