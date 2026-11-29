const net = require('net');
const logger = require('./logger');
const store = require('./store');

const GAME_SERVERS = {
  pubg: [
    { name: 'PUBG · خاورمیانه (AWS Bahrain)', host: 'dynamodb.me-south-1.amazonaws.com', port: 443 },
    { name: 'PUBG · اروپا (AWS Frankfurt)', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 },
    { name: 'PUBG · آسیا (AWS Singapore)', host: 'dynamodb.ap-southeast-1.amazonaws.com', port: 443 },
    { name: 'PUBG · کره (AWS Seoul)', host: 'dynamodb.ap-northeast-2.amazonaws.com', port: 443 }
  ],
  cod: [
    { name: 'CoD · اروپا (AWS Frankfurt)', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 },
    { name: 'CoD · آمریکا (AWS Virginia)', host: 'dynamodb.us-east-1.amazonaws.com', port: 443 },
    { name: 'CoD · آسیا (AWS Tokyo)', host: 'dynamodb.ap-northeast-1.amazonaws.com', port: 443 },
    { name: 'CoD · خاورمیانه (AWS Bahrain)', host: 'dynamodb.me-south-1.amazonaws.com', port: 443 }
  ],
  valorant: [
    { name: 'Valorant · اروپا (Riot)', host: '104.160.141.3', port: 443 },
    { name: 'Valorant · آمریکا (Riot)', host: '104.160.131.3', port: 443 },
    { name: 'Valorant · آسیا (AWS Tokyo)', host: 'dynamodb.ap-northeast-1.amazonaws.com', port: 443 }
  ],
  cs2: [
    { name: 'CS2 · اروپا (Valve)', host: '146.66.155.65', port: 27015 },
    { name: 'CS2 · آمریکا (Valve)', host: '162.254.193.74', port: 27015 },
    { name: 'CS2 · آسیا (Valve)', host: '103.28.54.100', port: 27015 }
  ],
  fortnite: [
    { name: 'Fortnite · اروپا (AWS Ireland)', host: 'dynamodb.eu-west-1.amazonaws.com', port: 443 },
    { name: 'Fortnite · آمریکا (AWS Virginia)', host: 'dynamodb.us-east-1.amazonaws.com', port: 443 },
    { name: 'Fortnite · خاورمیانه (AWS Bahrain)', host: 'dynamodb.me-south-1.amazonaws.com', port: 443 }
  ],
  dota2: [
    { name: 'Dota2 · اروپا (Valve)', host: '146.66.152.2', port: 27015 },
    { name: 'Dota2 · آمریکا (Valve)', host: '162.254.192.74', port: 27015 },
    { name: 'Dota2 · آسیا (Valve)', host: '103.10.124.1', port: 27015 }
  ],
  lol: [
    { name: 'LoL · اروپا (Riot)', host: '104.160.141.3', port: 443 },
    { name: 'LoL · آمریکا (Riot)', host: '104.160.131.3', port: 443 },
    { name: 'LoL · آسیا (AWS Seoul)', host: 'dynamodb.ap-northeast-2.amazonaws.com', port: 443 }
  ],
  apex: [
    { name: 'Apex · اروپا (AWS Frankfurt)', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 },
    { name: 'Apex · آمریکا (AWS Oregon)', host: 'dynamodb.us-west-2.amazonaws.com', port: 443 },
    { name: 'Apex · آسیا (AWS Tokyo)', host: 'dynamodb.ap-northeast-1.amazonaws.com', port: 443 }
  ]
};

const GAME_LABELS = {
  pubg: 'PUBG Mobile', cod: 'Call of Duty', valorant: 'Valorant', cs2: 'Counter-Strike 2',
  fortnite: 'Fortnite', dota2: 'Dota 2', lol: 'League of Legends', apex: 'Apex Legends'
};

function customGames() {
  try { return store.load().customGames || []; } catch (e) { return []; }
}

function serversFor(key) {
  if (GAME_SERVERS[key]) return GAME_SERVERS[key];
  const cg = customGames().find(function (g) { return g.key === key; });
  if (cg) return cg.servers || [];
  return [];
}

function listGames() {
  const out = Object.keys(GAME_SERVERS).map(function (k) {
    return { key: k, name: GAME_LABELS[k] || k, custom: false, count: GAME_SERVERS[k].length };
  });
  customGames().forEach(function (g) {
    out.push({ key: g.key, name: g.name, custom: true, count: (g.servers || []).length });
  });
  return out;
}

function addCustomGame(name, hosts) {
  const nm = String(name || '').trim();
  if (!nm) throw new Error('نام بازی لازم است');
  const list = [];
  String(hosts || '').split(/[\n,;]+/).forEach(function (line) {
    const t = line.trim();
    if (!t) return;
    let host = t, port = 443, label = t;
    const m = t.match(/^(.+?)\s*:\s*(\d{1,5})$/);
    if (m) { host = m[1].trim(); port = parseInt(m[2]) || 443; }
    if (!host) return;
    list.push({ name: nm + ' · ' + label, host: host, port: port });
  });
  if (!list.length) throw new Error('حداقل یک سرور معتبر وارد کنید (host:port)');
  const cfg = store.load();
  cfg.customGames = cfg.customGames || [];
  const key = 'cg-' + Date.now().toString(36);
  cfg.customGames.push({ key: key, name: nm, servers: list, createdAt: Date.now() });
  store.save(cfg);
  logger.log('success', 'بازی سفارشی «' + nm + '» با ' + list.length + ' سرور اضافه شد');
  return { key: key, name: nm, count: list.length };
}

function removeCustomGame(key) {
  const cfg = store.load();
  cfg.customGames = (cfg.customGames || []).filter(function (g) { return g.key !== key; });
  if (cfg.gameMode && cfg.gameMode.game === key) cfg.gameMode = { enabled: false, game: '', activatedAt: 0 };
  store.save(cfg);
  return true;
}

function addServerToGame(key, host, port, name) {
  const cfg = store.load();
  const g = (cfg.customGames || []).find(function (x) { return x.key === key; });
  if (!g) throw new Error('فقط به بازی سفارشی می‌توان سرور اضافه کرد');
  const h = String(host || '').trim();
  if (!h) throw new Error('آدرس سرور لازم است');
  const p = parseInt(port) || 443;
  g.servers = g.servers || [];
  g.servers.push({ name: name || (g.name + ' · ' + h), host: h, port: p });
  store.save(cfg);
  return true;
}

function tcpPing(host, port, timeout) {
  return new Promise(function (resolve) {
    const t0 = Date.now();
    const sock = new net.Socket();
    let done = false;
    function finish(v) {
      if (done) return;
      done = true;
      try { sock.destroy(); } catch (e) {}
      resolve(v);
    }
    sock.setTimeout(timeout || 3000);
    sock.once('connect', function () { finish(Date.now() - t0); });
    sock.once('timeout', function () { finish(null); });
    sock.once('error', function () { finish(null); });
    try { sock.connect(port, host); } catch (e) { finish(null); }
  });
}

async function pingGameServer(host, port, count) {
  const n = Math.max(1, Math.min(10, Number(count) || 5));
  const samples = [];
  for (let i = 0; i < n; i++) {
    samples.push(await tcpPing(host, port, 3000));
    if (i < n - 1) await new Promise(function (r) { setTimeout(r, 180); });
  }
  const valid = samples.filter(function (x) { return x != null; });
  if (!valid.length) return { host: host, port: port, latency: null, jitter: null, score: null, loss: 100, samples: samples };
  const avg = valid.reduce(function (a, b) { return a + b; }, 0) / valid.length;
  let jit = 0;
  if (valid.length > 1) {
    let s = 0;
    for (let i = 1; i < valid.length; i++) s += Math.abs(valid[i] - valid[i - 1]);
    jit = s / (valid.length - 1);
  }
  const loss = Math.round((n - valid.length) / n * 100);
  const score = Math.round(avg + jit * 2.5 + loss * 1.5);
  return {
    host: host, port: port, latency: Math.round(avg), jitter: Math.round(jit),
    score: score, loss: loss, samples: samples,
    min: Math.min.apply(null, valid), max: Math.max.apply(null, valid)
  };
}

async function pingAllServers(key) {
  const list = serversFor(key);
  if (!list.length) throw new Error('سروری برای این بازی ثبت نشده');
  const out = [];
  for (const s of list) {
    const r = await pingGameServer(s.host, s.port, 3);
    out.push({ name: s.name, host: s.host, port: s.port, latency: r.latency, jitter: r.jitter, score: r.score, loss: r.loss });
  }
  out.sort(function (a, b) { return (a.score == null ? 9999 : a.score) - (b.score == null ? 9999 : b.score); });
  return out;
}

function activateGameMode(game) {
  const cfg = store.load();
  const key = game || 'pubg';
  cfg.gameMode = { enabled: true, game: key, activatedAt: Date.now() };
  store.save(cfg);
  logger.log('success', 'حالت بازی فعال شد: ' + (GAME_LABELS[key] || key));
  return cfg;
}

function deactivateGameMode() {
  const cfg = store.load();
  cfg.gameMode = { enabled: false, game: '', activatedAt: 0 };
  store.save(cfg);
  stopPingMonitor();
  logger.log('info', 'حالت بازی خاموش شد');
  return cfg;
}

let monitorTimer = null;
let monitorHistory = [];

function stopPingMonitor() {
  if (monitorTimer) { clearInterval(monitorTimer); monitorTimer = null; }
  monitorHistory = [];
}

function startPingMonitor(game, sendFn) {
  stopPingMonitor();
  const send = typeof sendFn === 'function' ? sendFn : logger.send;
  const list = serversFor(game);
  if (!list.length) { logger.log('warn', 'سروری برای پایش نیست'); return false; }
  let idx = 0;
  async function tick() {
    const s = list[idx % list.length];
    idx++;
    const r = await pingGameServer(s.host, s.port, 2);
    monitorHistory.push({ latency: r.latency, at: Date.now() });
    if (monitorHistory.length > 40) monitorHistory.shift();
    send('gaming:ping', {
      server: s.name, host: s.host, port: s.port,
      latency: r.latency, jitter: r.jitter, score: r.score, loss: r.loss,
      history: monitorHistory.slice()
    });
  }
  tick();
  monitorTimer = setInterval(tick, 3000);
  logger.log('info', 'پایش پینگ شروع شد');
  return true;
}

module.exports = {
  GAME_SERVERS: GAME_SERVERS,
  GAME_LABELS: GAME_LABELS,
  listGames: listGames,
  serversFor: serversFor,
  addCustomGame: addCustomGame,
  removeCustomGame: removeCustomGame,
  addServerToGame: addServerToGame,
  pingGameServer: pingGameServer,
  pingAllServers: pingAllServers,
  activateGameMode: activateGameMode,
  deactivateGameMode: deactivateGameMode,
  startPingMonitor: startPingMonitor,
  stopPingMonitor: stopPingMonitor
};