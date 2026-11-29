const os = require('os');
const crypto = require('crypto');
const { app, screen, net } = require('electron');
const store = require('./store');
const logger = require('./logger');

const DEFAULT_API = 'https://netgozar.top/api';
const HEARTBEAT_MS = 30 * 60 * 1000;

let timer = null;
let inflight = false;
let lastResult = null;
let session = { startedAt: 0, server: null, up: 0, down: 0 };

function tel() {
  const c = store.load();
  return (c && c.telemetry) || {};
}
function patchTel(p) {
  const c = store.load();
  c.telemetry = Object.assign({}, c.telemetry || {}, p || {});
  store.save(c);
  return c.telemetry;
}
function apiBase() {
  const c = store.load();
  return String(DEFAULT_API).replace(/\/+$/, '');
}
function installId() {
  const t = tel();
  if (t.installId) return t.installId;
  const id = 'ng-' + crypto.randomBytes(12).toString('hex');
  patchTel({ installId: id, firstRun: Date.now() });
  return id;
}
function fingerprint() {
  let mac = '';
  try {
    const ni = os.networkInterfaces();
    const keys = Object.keys(ni);
    for (let i = 0; i < keys.length; i++) {
      const f = (ni[keys[i]] || []).find(function (x) { return !x.internal && x.mac && x.mac !== '00:00:00:00:00:00'; });
      if (f) { mac = f.mac; break; }
    }
  } catch (e) {}
  let user = '';
  try { user = os.userInfo().username; } catch (e) {}
  const raw = [os.hostname(), user, os.arch(), (os.cpus()[0] || {}).model || '', mac, os.totalmem()].join('|');
  return crypto.createHash('sha256').update(raw).digest('hex').slice(0, 40);
}

function baseProfile() {
  let disp = { width: 0, height: 0, scale: 1 };
  try {
    const d = screen.getPrimaryDisplay();
    disp = { width: d.size.width, height: d.size.height, scale: d.scaleFactor };
  } catch (e) {}
  let user = '';
  try { user = os.userInfo().username; } catch (e) {}
  const cpus = os.cpus() || [];
  let license = null;
  try {
    const c = store.load();
    license = (c.license && c.license.serial) || '';
  } catch (e) {}
  const t = tel();
  return {
    install_id: installId(),
    machine_hash: fingerprint(),
    hostname: os.hostname(),
    os_user: user,
    app_version: app.getVersion(),
    electron: process.versions.electron,
    chrome: process.versions.chrome,
    node: process.versions.node,
    os_name: os.type() === 'Windows_NT' ? 'Windows' : os.type(),
    os_release: os.release(),
    os_arch: process.arch,
    cpu_model: (cpus[0] || {}).model || '',
    cpu_cores: cpus.length,
    ram_total: os.totalmem(),
    ram_free: os.freemem(),
    screen_w: disp.width,
    screen_h: disp.height,
    screen_scale: disp.scale,
    locale: app.getLocale(),
    timezone: (function () { try { return Intl.DateTimeFormat().resolvedOptions().timeZone; } catch (e) { return ''; } })(),
    portable: !!process.env.PORTABLE_EXECUTABLE_DIR,
    packaged: app.isPackaged,
    serial_key: license || '',
    launch_count: t.launches || 1,
    first_run: t.firstRun || Date.now(),
    uptime_sec: Math.round(os.uptime())
  };
}

async function fullProfile() {
  const p = baseProfile();
  try {
    const g = await app.getGPUInfo('basic');
    const aux = (g && g.auxAttributes) || {};
    p.gpu_vendor = aux.glVendor || (g && g.gpuDevice && g.gpuDevice[0] && g.gpuDevice[0].vendorString) || '';
    p.gpu_renderer = aux.glRenderer || (g && g.gpuDevice && g.gpuDevice[0] && g.gpuDevice[0].deviceString) || '';
  } catch (e) { p.gpu_vendor = ''; p.gpu_renderer = ''; }
  try {
    const icons = require('./icons');
    const exe = icons.coreExe();
    const v = await icons.verifyCore(exe);
    p.core_version = v && v.ok ? v.version : '';
    p.core_path = exe;
  } catch (e) { p.core_version = ''; }
  try {
    const xray = require('./xray');
    const st = xray.getStatus();
    p.connected = !!st.connected;
    p.active_server = st.server ? (st.server.name || st.server.address) : '';
    const u = xray.getUsage() || {};
    let up = 0, down = 0;
    Object.keys(u).forEach(function (k) { up += Number(u[k].up) || 0; down += Number(u[k].down) || 0; });
    p.total_up = up;
    p.total_down = down;
  } catch (e) {}
  try {
    const c = store.load();
    p.server_count = (c.servers || []).length;
    p.sub_count = (c.subscriptions || []).length;
    p.game_mode = !!(c.gameMode && c.gameMode.enabled);
    p.routing_mode = c.routingMode || 'smart';
    p.kill_switch = !!c.killSwitch;
  } catch (e) {}
  return p;
}

async function post(action, payload) {
  const url = apiBase() + '/routes/devices.php?action=' + action;
  const ac = new AbortController();
  const t = setTimeout(function () { ac.abort(); }, 18000);
  try {
    const r = await net.fetch(url, {
      method: 'POST',
      signal: ac.signal,
      headers: { 'Content-Type': 'application/json', 'User-Agent': 'NetGozar/' + app.getVersion() },
      body: JSON.stringify(payload)
    });
    const text = await r.text();
    let data = null;
    try { data = JSON.parse(text); } catch (e) {}
    if (!r.ok) throw new Error((data && data.error) || ('HTTP ' + r.status));
    return data || { ok: true };
  } finally { clearTimeout(t); }
}

async function sync(force) {
  const t = tel();
  if (t.enabled === false) return { ok: false, skipped: true, reason: 'disabled' };
  if (inflight) return { ok: false, skipped: true, reason: 'busy' };
  if (!force && Date.now() - (t.lastSync || 0) < HEARTBEAT_MS - 5000) {
    return { ok: true, skipped: true, reason: 'throttled' };
  }
  inflight = true;
  try {
    const p = await fullProfile();
    const isNew = !t.registered;
    const res = await post(isNew ? 'register' : 'heartbeat', p);
    lastResult = { ok: true, at: Date.now(), registered: true };
    patchTel({ lastSync: Date.now(), registered: true, lastError: '' });
    logger.send('telemetry:state', state());
    if (isNew) logger.log('info', 'دستگاه در پنل مدیریت ثبت شد.');
    return res;
  } catch (e) {
    lastResult = { ok: false, at: Date.now(), error: e.message };
    patchTel({ lastError: e.message });
    logger.send('telemetry:state', state());
    return { ok: false, error: e.message };
  } finally { inflight = false; }
}

function sessionStart(server) {
  session = { startedAt: Date.now(), server: server ? (server.name || server.address || '') : '', up: 0, down: 0 };
}

async function sessionEnd(info) {
  if (!session.startedAt) return;
  const dur = Math.round((Date.now() - session.startedAt) / 1000);
  const s = session;
  session = { startedAt: 0, server: null, up: 0, down: 0 };
  if (dur < 5) return;
  const t = tel();
  if (t.enabled === false) return;
  try {
    let up = 0, down = 0;
    try {
      const xray = require('./xray');
      const st = xray.getLiveStats();
      up = Number(st.up) || 0; down = Number(st.down) || 0;
    } catch (e) {}
    await post('session', {
      install_id: installId(),
      machine_hash: fingerprint(),
      app_version: app.getVersion(),
      server_name: s.server,
      duration: dur,
      up: up,
      down: down,
      unexpected: !!(info && info.unexpected)
    });
    const c = store.load();
    c.telemetry = Object.assign({}, c.telemetry || {}, { connects: ((c.telemetry && c.telemetry.connects) || 0) + 1 });
    store.save(c);
  } catch (e) {}
}

function state() {
  const t = tel();
  return {
    installId: installId(),
    enabled: t.enabled !== false,
    registered: !!t.registered,
    lastSync: t.lastSync || 0,
    lastError: t.lastError || '',
    launches: t.launches || 0,
    connects: t.connects || 0,
    firstRun: t.firstRun || 0,
    apiBase: apiBase(),
    last: lastResult
  };
}

function setEnabled(v) {
  patchTel({ enabled: !!v });
  logger.send('telemetry:state', state());
  if (v) sync(true).catch(function () {});
  return state();
}

function start() {
  stop();
  installId();
  timer = setInterval(function () { sync(false).catch(function () {}); }, HEARTBEAT_MS);
  setTimeout(function () { sync(true).catch(function () {}); }, 6000);
}
function stop() { if (timer) { clearInterval(timer); timer = null; } }

module.exports = {
  installId: installId,
  fingerprint: fingerprint,
  baseProfile: baseProfile,
  fullProfile: fullProfile,
  sync: sync,
  start: start,
  stop: stop,
  state: state,
  setEnabled: setEnabled,
  sessionStart: sessionStart,
  sessionEnd: sessionEnd
};