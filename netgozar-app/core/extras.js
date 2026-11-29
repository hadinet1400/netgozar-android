const fs = require('fs');
const path = require('path');
const { app, net, shell } = require('electron');
const store = require('./store');
const logger = require('./logger');
const icons = require('./icons');
const telemetry = require('./telemetry');

const settings = require('./settings');
const DEFAULT_API = settings.DEFAULT_API;
const CACHE_MS = 10 * 60 * 1000;

let cfgCache = null;
let cfgAt = 0;
let assetCache = null;

function apiBase() {
  const c = store.load();
  return settings.apiBase();
}

function mimeOf(p) {
  const e = path.extname(p).toLowerCase();
  if (e === '.png') return 'image/png';
  if (e === '.ico') return 'image/x-icon';
  if (e === '.svg') return 'image/svg+xml';
  if (e === '.jpg' || e === '.jpeg') return 'image/jpeg';
  if (e === '.webp') return 'image/webp';
  return 'application/octet-stream';
}

function dataUri(p) {
  try {
    if (!p || !fs.existsSync(p)) return null;
    if (icons.inAsar && icons.inAsar(p)) {
      const b = fs.readFileSync(p);
      return 'data:' + mimeOf(p) + ';base64,' + b.toString('base64');
    }
    const b = fs.readFileSync(p);
    if (b.length > 3 * 1024 * 1024) return null;
    return 'data:' + mimeOf(p) + ';base64,' + b.toString('base64');
  } catch (e) { return null; }
}

function candidateDirs() {
  const out = [];
  try { out.push(path.join(process.resourcesPath || '', 'assets')); } catch (e) {}
  try { out.push(path.join(__dirname, '..', 'assets')); } catch (e) {}
  try { out.push(path.join(app.getAppPath(), 'assets')); } catch (e) {}
  try { out.push(path.join(path.dirname(process.execPath), 'assets')); } catch (e) {}
  try { out.push(path.join(store.UD(), 'icons')); } catch (e) {}
  try { out.push(path.join(__dirname, '..', 'build')); } catch (e) {}
  return out.filter(Boolean);
}

function findAsset(names) {
  const dirs = candidateDirs();
  for (let i = 0; i < names.length; i++) {
    for (let j = 0; j < dirs.length; j++) {
      const p = path.join(dirs[j], names[i]);
      try { if (fs.existsSync(p)) return p; } catch (e) {}
    }
  }
  return null;
}

function assets() {
  if (assetCache) return assetCache;
  const logoPath = findAsset(['logo.png', 'icon.png', 'logo.svg', 'icon.svg']);
  const iconPath = findAsset(['icon.png', 'icon.ico', 'logo.png']);
  const trayPath = findAsset(['tray.png', 'tray16.png', 'icon.png']);
  assetCache = {
    logo: dataUri(logoPath),
    icon: dataUri(iconPath),
    tray: dataUri(trayPath),
    logoPath: logoPath || '',
    iconPath: iconPath || ''
  };
  if (!assetCache.logo && !assetCache.icon) assetCache = null;
  return assetCache || { logo: null, icon: null, tray: null, logoPath: '', iconPath: '' };
}

const FALLBACK = {
  brand: {
    name: 'NetGozar',
    tagline: 'تحریم‌شکن امن، DNS هوشمند و بهینه‌ساز بازی',
    website: '',
    bot: '',
    botLink: '',
    telegram: '',
    email: '',
    cloudId: 'cloud-netgozar'
  },
  support: { hours: '', note: '' },
  about: {
    title: 'NetGozar',
    subtitle: 'کلاینت امن تحریم‌شکن برای ویندوز',
    body: 'NetGozar یک کلاینت سبک و امن بر پایه هسته Xray است که مسیریابی هوشمند، DNS رمزنگاری‌شده، Kill Switch و حالت گیمینگ را در یک رابط فارسی ارائه می‌کند.',
    features: [
      'مسیریابی هوشمند با عبور خودکار سایت‌های ایرانی',
      'DNS رمزنگاری‌شده (DoH) و جلوگیری از نشت',
      'Kill Switch پیشرفته با لیست برنامه‌های مجاز',
      'حالت گیمینگ با پایش زنده پینگ و Jitter',
      'مدیریت اشتراک و سرور با تست سرعت موازی',
      'عیب‌یابی خودکار و رفع مشکلات رایج'
    ],
    changelog: [],
    links: []
  },
  plans: [],
  payment: { card: '', holder: '', note: '' },
  buySteps: [
    { title: 'ربات بله را باز کنید', text: 'با دکمه «باز کردن ربات بله» وارد ربات شوید.' },
    { title: 'دستور /start را بزنید', text: 'یک سریال رایگان با حجم مشخص دریافت می‌کنید.' },
    { title: 'پلن بخرید (اختیاری)', text: 'از بخش فروشگاه پلن انتخاب کنید، کارت‌به‌کارت کنید و عکس رسید را بفرستید.' },
    { title: 'سریال را اینجا وارد کنید', text: 'سریال NG-XXXX-XXXX-XXXX را در کادر بالا وارد و فعال کنید تا سرورها اضافه شوند.' }
  ],
  latest: null,
  remote: false
};

function normalize(d) {
  const out = JSON.parse(JSON.stringify(FALLBACK));
  if (!d || typeof d !== 'object') return out;
  const b = d.brand || {};
  out.brand.name = b.name || d.name || out.brand.name;
  out.brand.tagline = b.tagline || d.tagline || out.brand.tagline;
  out.brand.website = b.website || d.website || d.site_url || '';
  out.brand.bot = b.bot || d.bot_username || d.bot || '';
  out.brand.botLink = b.botLink || d.bot_link || (out.brand.bot ? 'https://ble.ir/' + String(out.brand.bot).replace(/^@/, '') : '');
  out.brand.telegram = b.telegram || d.telegram || d.support_telegram || '';
  out.brand.email = b.email || d.email || d.support_email || '';
  out.brand.cloudId = b.cloudId || d.cloud_sub_id || 'cloud-netgozar';
  if (d.support && typeof d.support === 'object') out.support = Object.assign(out.support, d.support);
  if (d.about && typeof d.about === 'object') {
    out.about = Object.assign(out.about, d.about);
    if (!Array.isArray(out.about.features)) out.about.features = FALLBACK.about.features;
    if (!Array.isArray(out.about.changelog)) out.about.changelog = [];
    if (!Array.isArray(out.about.links)) out.about.links = [];
  }
  if (Array.isArray(d.plans)) out.plans = d.plans;
  if (d.payment && typeof d.payment === 'object') out.payment = Object.assign(out.payment, d.payment);
  if (Array.isArray(d.buySteps) && d.buySteps.length) out.buySteps = d.buySteps;
  if (d.latest) out.latest = d.latest;
  out.remote = true;
  return out;
}

async function appConfig(force) {
  if (!force && cfgCache && Date.now() - cfgAt < CACHE_MS) return cfgCache;
  const url = apiBase() + '/routes/app-config.php';
  try {
    const ac = new AbortController();
    const t = setTimeout(function () { ac.abort(); }, 15000);
    let r;
    try {
      r = await net.fetch(url, {
        signal: ac.signal,
        cache: 'no-store',
        headers: { 'User-Agent': 'NetGozar/' + app.getVersion(), 'Accept': 'application/json' }
      });
    } finally { clearTimeout(t); }
    if (!r.ok) throw new Error('HTTP ' + r.status);
    const txt = await r.text();
    const d = JSON.parse(txt);
    cfgCache = normalize(d);
    cfgCache.apiBase = apiBase();
    cfgAt = Date.now();
    logger.send('app:config', cfgCache);
    return cfgCache;
  } catch (e) {
    const f = cfgCache || JSON.parse(JSON.stringify(FALLBACK));
    f.apiBase = apiBase();
    f.remote = false;
    f.error = e.message;
    return f;
  }
}

function register(ipcMain, win, helpers) {
  ipcMain.handle('app:assets', function () { return assets(); });
  ipcMain.handle('app:config', function (_e, force) { return appConfig(!!force); });
  ipcMain.handle('app:isAdmin', function () { return helpers && helpers.isAdmin ? !!helpers.isAdmin() : true; });
  ipcMain.handle('app:relaunchAdmin', function () {
    if (!helpers || !helpers.relaunchAsAdmin) return false;
    const ok = helpers.relaunchAsAdmin();
    if (ok) setTimeout(function () { app.exit(0); }, 600);
    return ok;
  });
  ipcMain.handle('device:profile', function () { return telemetry.fullProfile(); });
  ipcMain.handle('telemetry:state', function () { return telemetry.state(); });
  ipcMain.handle('telemetry:setEnabled', function (_e, v) { return telemetry.setEnabled(!!v); });
  ipcMain.handle('telemetry:sync', function (_e, f) { return telemetry.sync(!!f); });

  ipcMain.handle('app:openBot', function () {
    const c = cfgCache || FALLBACK;
    let u = c.brand.botLink || '';
    if (!u) {
      const b = store.load().botUsername || c.brand.bot;
      if (b) u = /^https?:/i.test(b) ? b : 'https://ble.ir/' + String(b).replace(/^@/, '');
    }
    if (!u) throw new Error('لینک ربات از سرور دریافت نشده است.');
    return shell.openExternal(u);
  });

  setTimeout(function () { appConfig(true).catch(function () {}); }, 1500);
}

module.exports = {
  register: register,
  assets: assets,
  appConfig: appConfig,
  invalidateAssets: function () { assetCache = null; },
  invalidateConfig: function () { cfgCache = null; cfgAt = 0; }
};