// core/store.js — تنظیمات + رمزنگاری DPAPI + backup
const path = require('path');
const fs = require('fs');
const { app, safeStorage, dialog } = require('electron');
const logger = require('./logger');

let _win = null;
function setWindow(w) { _win = w; }

const UD = () => app.getPath('userData');
const CFG = () => path.join(UD(), 'config.json');
const CFG_ENC = () => path.join(UD(), 'config.enc');

const DEFAULTS = {
  activeServerId: null,
  routingMode: 'smart',
  systemProxy: true,
  killSwitch: false,
  autoConnect: false,
  autoSwitch: false,
  autoBest: false,
  socksPort: 10808,
  httpPort: 10809,
  apiPort: 10810,
  selectedAdapter: null,
  speedConcurrency: 3,
  corePath: '',
  coreDir: '',
  coreSkipDirs: [],
  updateManifestUrl: '',
  updateAutoCheck: true,
  updateAutoDownload: false,
  installOnExit: false,
  skippedVersion: '',
  autoStart: false,
  startMinimized: false,
  notifications: true,
  hotkeys: { window: 'CommandOrControl+Alt+N', connect: 'CommandOrControl+Alt+C' },
  watchdog: { enabled: true, intervalSec: 30 },
  secureDns: { enabled: true, provider: 'cloudflare', custom: '', blockQuic: false },
  ks: { allowLan: true, strict: false, allowedApps: [] },
  rules: { direct: [], proxy: [], block: [] },
  presets: { ir: true, telegram: false, youtube: false, instagram: false, gaming: false, ads: false },
  links: { website: 'https://netgozar.top', email: 'support@netgozar.top' },
  apiBase: 'https://netgozar.top/netgozar-api',
  supportChat: '',
  language: 'fa',
  botUsername: 'netgozar_bot',
  serial: { key: '', status: 'inactive', machineId: '' },
  license: { serial: '', machineId: '', activated: false, activatedAt: 0, lastOkAt: 0, type: null, expiresAt: null },
  usageReportInterval: 120,
  requireLicense: true,
  gameMode: { enabled: false, profile: 'default', game: '', activatedAt: 0 },
  gameDns: { mode: 'auto', primary: '', secondary: '', name: '' },
  dnsOwn: [],
  dnsPinned: [],
  dnsCache: {},
  dns: { mode: 'default', name: 'پیش‌فرض شبکه', primary: '', secondary: '' },
  subscriptions: [],
  servers: [],
  serverGroups: [],
  groupCollapsed: {},
  usage: {},
  dnsProviders: [
    { id: 'radar', name: 'رادار گیم', primary: '10.202.10.10', secondary: '10.202.10.11', tag: 'بازی و تحریم', category: 'gaming' },
    { id: 'radar2', name: 'رادار گیم ۲', primary: '10.202.10.11', secondary: '10.202.10.10', tag: 'بازی', category: 'gaming' },
    { id: 'electro-game', name: 'الکترو گیم', primary: '78.157.42.100', secondary: '78.157.42.101', tag: 'بازی و تحریم', category: 'gaming' },
    { id: '403-game', name: '۴۰۳ گیم', primary: '10.202.10.202', secondary: '10.202.10.102', tag: 'بازی', category: 'gaming' },
    { id: 'shecan', name: 'شکن', primary: '178.22.122.100', secondary: '185.51.200.2', tag: 'ضدتحریم', category: 'sanction' },
    { id: 'electro', name: 'الکترو', primary: '78.157.42.100', secondary: '78.157.42.101', tag: 'ضدتحریم', category: 'sanction' },
    { id: 'begzar', name: 'بگذر', primary: '185.55.226.26', secondary: '185.55.225.25', tag: 'ضدتحریم', category: 'sanction' },
    { id: '403', name: '۴۰۳', primary: '10.202.10.202', secondary: '10.202.10.102', tag: 'ضدتحریم', category: 'sanction' },
    { id: 'shelter', name: 'شِلتر', primary: '94.103.125.157', secondary: '94.103.125.158', tag: 'ضدتحریم', category: 'sanction' },
    { id: 'shelter2', name: 'شِلتر ۲', primary: '94.103.125.159', secondary: '94.103.125.160', tag: 'ضدتحریم', category: 'sanction' },
    { id: 'hostiran', name: 'هاست ایران', primary: '172.29.0.100', secondary: '172.29.2.100', tag: 'ضدتحریم', category: 'sanction' },
    { id: 'pishgaman', name: 'پیشگامان', primary: '5.202.100.100', secondary: '5.202.100.101', tag: 'ضدتحریم', category: 'sanction' },
    { id: 'shatel', name: 'شاتل', primary: '85.15.1.14', secondary: '85.15.1.15', tag: 'ISP', category: 'isp' },
    { id: 'asiatech', name: 'آسیاتک', primary: '185.161.112.112', secondary: '185.161.113.113', tag: 'ISP', category: 'isp' },
    { id: 'cloudflare', name: 'Cloudflare', primary: '1.1.1.1', secondary: '1.0.0.1', tag: 'عمومی', category: 'public' },
    { id: 'google', name: 'Google', primary: '8.8.8.8', secondary: '8.8.4.4', tag: 'عمومی', category: 'public' },
    { id: 'opendns', name: 'OpenDNS', primary: '208.67.222.222', secondary: '208.67.220.220', tag: 'عمومی', category: 'public' },
    { id: 'control-d', name: 'Control D', primary: '76.76.2.0', secondary: '76.76.10.0', tag: 'عمومی', category: 'public' },
    { id: 'verisign', name: 'Verisign', primary: '64.6.64.6', secondary: '64.6.65.6', tag: 'عمومی', category: 'public' },
    { id: 'yandex', name: 'Yandex', primary: '77.88.8.8', secondary: '77.88.8.1', tag: 'عمومی', category: 'public' },
    { id: 'level3', name: 'Level3', primary: '209.244.0.3', secondary: '209.244.0.4', tag: 'عمومی', category: 'public' },
    { id: 'alternate', name: 'Alternate DNS', primary: '76.76.19.19', secondary: '76.223.122.150', tag: 'عمومی', category: 'public' },
    { id: 'quad9', name: 'Quad9', primary: '9.9.9.9', secondary: '149.112.112.112', tag: 'امن', category: 'secure' },
    { id: 'adguard', name: 'AdGuard', primary: '94.140.14.14', secondary: '94.140.15.15', tag: 'ضدتبلیغ', category: 'secure' },
    { id: 'nextdns', name: 'NextDNS', primary: '45.90.28.0', secondary: '45.90.30.0', tag: 'امن', category: 'secure' },
    { id: 'comodo', name: 'Comodo', primary: '8.26.56.26', secondary: '8.20.247.20', tag: 'امن', category: 'secure' },
    { id: 'norton', name: 'Norton', primary: '199.85.126.10', secondary: '199.85.127.10', tag: 'امن', category: 'secure' },
    { id: 'cloudflare-family', name: 'Cloudflare Family', primary: '1.1.1.3', secondary: '1.0.0.3', tag: 'خانوادگی', category: 'family' },
    { id: 'opendns-family', name: 'OpenDNS Family', primary: '208.67.222.123', secondary: '208.67.220.123', tag: 'خانوادگی', category: 'family' },
    { id: 'adguard-family', name: 'AdGuard Family', primary: '94.140.14.15', secondary: '94.140.15.16', tag: 'خانوادگی', category: 'family' },
    { id: 'cleanbrowsing', name: 'CleanBrowsing', primary: '185.228.168.9', secondary: '185.228.169.9', tag: 'خانوادگی', category: 'family' }
  ]
};

const DNS_CATEGORIES = {
  gaming: { label: 'گیمینگ', icon: '🎮', order: 1 },
  sanction: { label: 'ضدتحریم', icon: '🛡', order: 2 },
  isp: { label: 'اپراتور', icon: '📡', order: 3 },
  public: { label: 'عمومی', icon: '🌐', order: 4 },
  secure: { label: 'امن', icon: '🔒', order: 5 },
  family: { label: 'خانوادگی', icon: '👨‍👩‍👧', order: 6 }
};

function defaults() { return JSON.parse(JSON.stringify(DEFAULTS)); }

function load() {
  const base = defaults();
  try {
    let raw = null;
    if (fs.existsSync(CFG_ENC()) && safeStorage.isEncryptionAvailable()) {
      raw = safeStorage.decryptString(fs.readFileSync(CFG_ENC()));
    } else if (fs.existsSync(CFG())) {
      raw = fs.readFileSync(CFG(), 'utf8');
    }
    const saved = raw ? JSON.parse(raw) : {};
    const c = { ...base, ...saved, dnsProviders: base.dnsProviders };
    c.links = { ...base.links, ...(saved.links || {}) };
    c.ks = { ...base.ks, ...(saved.ks || {}) };
    c.rules = { ...base.rules, ...(saved.rules || {}) };
    c.presets = { ...base.presets, ...(saved.presets || {}) };
    c.secureDns = { ...base.secureDns, ...(saved.secureDns || {}) };
    c.watchdog = { ...base.watchdog, ...(saved.watchdog || {}) };
    c.hotkeys = { ...base.hotkeys, ...(saved.hotkeys || {}) };
    c.serial = { ...base.serial, ...(saved.serial || {}) };
    c.license = { ...base.license, ...(saved.license || {}) };
    c.gameMode = { ...base.gameMode, ...(saved.gameMode || {}) };
    c.dns = { ...base.dns, ...(saved.dns || {}) };
    // آدرس API قدیمی (`/api`) را خودکار به مسیر درست برگردان
    try {
      const nb = require('./settings').normalizeBase(c.apiBase || c.api || '');
      if (nb && nb !== c.apiBase) { c.apiBase = nb; try { save(c); } catch (e) {} }
    } catch (e) {}
    if (!Array.isArray(c.servers)) c.servers = [];
    if (!Array.isArray(c.subscriptions)) c.subscriptions = [];
    if (typeof c.usage !== 'object' || !c.usage) c.usage = {};
    return c;
  } catch (e) {
    try { logger.log('warn', 'خواندن کانفیگ ناموفق — پیش‌فرض بارگذاری شد: ' + e.message); } catch {}
    const d = defaults();
    return d; // never overwrite an unreadable config
  }
}

function save(c) {
  fs.mkdirSync(UD(), { recursive: true });
  const txt = JSON.stringify(c, null, 2);
  try {
    if (safeStorage.isEncryptionAvailable()) {
      fs.writeFileSync(CFG_ENC(), safeStorage.encryptString(txt));
      if (fs.existsSync(CFG())) fs.rmSync(CFG(), { force: true });
      return;
    }
  } catch {}
  logger.log('warn', 'رمزنگاری سیستم در دسترس نیست؛ تنظیمات به‌صورت ساده ذخیره شد.');
  fs.writeFileSync(CFG(), txt, { encoding: 'utf8', mode: 0o600 });
}

function patch(partial) {
  const c = load();
  Object.assign(c, partial);
  save(c);
  return c;
}

async function backupExport(win) {
  const c = load();
  const { dnsProviders, license, serial, appLock, telemetry, ...rest } = c;
  const r = await dialog.showSaveDialog(win || _win, {
    title: 'ذخیره پشتیبان',
    defaultPath: 'netgozar-backup.json',
    filters: [{ name: 'JSON', extensions: ['json'] }]
  });
  if (r.canceled || !r.filePath) return null;
  fs.writeFileSync(r.filePath, JSON.stringify({
    app: 'NetGozar', exportedAt: new Date().toISOString(), data: rest
  }, null, 2), 'utf8');
  logger.log('success', 'پشتیبان ذخیره شد.');
  return r.filePath;
}

async function backupImport(win) {
  const r = await dialog.showOpenDialog(win || _win, {
    title: 'بازیابی پشتیبان', properties: ['openFile'],
    filters: [{ name: 'JSON', extensions: ['json'] }]
  });
  if (r.canceled || !r.filePaths[0]) return null;
  const j = JSON.parse(fs.readFileSync(r.filePaths[0], 'utf8'));
  const data = j.data || j;
  if (!Array.isArray(data.servers)) throw new Error('فایل پشتیبان معتبر نیست.');
  const base = defaults();
  const SAFE = ['servers', 'subscriptions', 'rules', 'presets', 'routingMode', 'secureDns', 'ks', 'watchdog', 'hotkeys', 'dns', 'socksPort', 'httpPort', 'apiPort',
    'autoConnect', 'autoSwitch', 'autoBest', 'killSwitch', 'systemProxy', 'notifications', 'startMinimized', 'autoStart', 'gameMode', 'customGames', 'gameServers'];
  const cur = load(), pick = {};
  SAFE.forEach(k => { if (data[k] !== undefined) pick[k] = data[k]; });
  const c = { ...cur, ...pick, dnsProviders: base.dnsProviders };
  save(c);
  logger.log('success', 'پشتیبان بازیابی شد.');
  return c;
}

module.exports = {
  UD, CFG, CFG_ENC, defaults, load, save, patch,
  backupExport, backupImport, setWindow, DEFAULTS, DNS_CATEGORIES
};