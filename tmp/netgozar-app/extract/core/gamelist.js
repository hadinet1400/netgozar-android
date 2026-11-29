'use strict';
const net = require('net');
const dns = require('dns');

/* نقاط پایانی واقعی و پاسخ‌گو — به‌جای IPهای مرده AWS */
const REGIONS = {
  bh: { n: 'بحرین', host: 'dynamodb.me-south-1.amazonaws.com' },
  ae: { n: 'امارات', host: 'dynamodb.me-central-1.amazonaws.com' },
  il: { n: 'تل‌آویو', host: 'dynamodb.il-central-1.amazonaws.com' },
  in: { n: 'مومبای', host: 'dynamodb.ap-south-1.amazonaws.com' },
  sg: { n: 'سنگاپور', host: 'dynamodb.ap-southeast-1.amazonaws.com' },
  au: { n: 'سیدنی', host: 'dynamodb.ap-southeast-2.amazonaws.com' },
  jp: { n: 'توکیو', host: 'dynamodb.ap-northeast-1.amazonaws.com' },
  kr: { n: 'سئول', host: 'dynamodb.ap-northeast-2.amazonaws.com' },
  de: { n: 'فرانکفورت', host: 'dynamodb.eu-central-1.amazonaws.com' },
  ie: { n: 'ایرلند', host: 'dynamodb.eu-west-1.amazonaws.com' },
  uk: { n: 'لندن', host: 'dynamodb.eu-west-2.amazonaws.com' },
  fr: { n: 'پاریس', host: 'dynamodb.eu-west-3.amazonaws.com' },
  us: { n: 'ویرجینیا', host: 'dynamodb.us-east-1.amazonaws.com' },
  uw: { n: 'اورگان', host: 'dynamodb.us-west-2.amazonaws.com' },
  ca: { n: 'کانادا', host: 'dynamodb.ca-central-1.amazonaws.com' },
  br: { n: 'سائوپائولو', host: 'dynamodb.sa-east-1.amazonaws.com' },
  za: { n: 'کیپ‌تاون', host: 'dynamodb.af-south-1.amazonaws.com' }
};
const ANYCAST = [
  { n: 'Cloudflare ۱', host: '1.1.1.1', port: 443, tag: 'anycast' },
  { n: 'Cloudflare ۲', host: '1.0.0.1', port: 443, tag: 'anycast' },
  { n: 'Google ۱', host: '8.8.8.8', port: 443, tag: 'anycast' },
  { n: 'Google ۲', host: '8.8.4.4', port: 443, tag: 'anycast' },
  { n: 'Quad9', host: '9.9.9.9', port: 443, tag: 'anycast' },
  { n: 'OpenDNS', host: '208.67.222.222', port: 443, tag: 'anycast' },
  { n: 'AdGuard', host: '94.140.14.14', port: 443, tag: 'anycast' },
  { n: 'Cloudflare WARP', host: '162.159.192.1', port: 443, tag: 'anycast' }
];
const IRAN = [
  { n: 'رادار', host: '10.202.10.10', port: 53, tag: 'iran' },
  { n: 'شکن', host: '178.22.122.100', port: 53, tag: 'iran' },
  { n: 'شاتل', host: '85.15.1.14', port: 53, tag: 'iran' },
  { n: 'الکترو', host: '78.157.42.100', port: 53, tag: 'iran' },
  { n: 'بگذر', host: '185.55.226.26', port: 53, tag: 'iran' }
];
function reg(keys) {
  return keys.map(k => ({ n: REGIONS[k].n, host: REGIONS[k].host, port: 443, tag: 'aws-' + k }));
}
const CATALOG = {
  pubg: { n: 'PUBG Mobile', e: '🪂', servers: [].concat(ANYCAST.slice(0, 4), reg(['bh', 'ae', 'in', 'sg', 'jp', 'kr', 'de', 'us']), IRAN.slice(0, 2)) },
  cod: { n: 'Call of Duty Mobile', e: '🎯', servers: [].concat(ANYCAST.slice(0, 4), reg(['bh', 'ae', 'sg', 'jp', 'de', 'us', 'ie']), IRAN.slice(0, 2)) },
  valorant: { n: 'Valorant', e: '🔫', servers: [].concat(ANYCAST.slice(0, 3), reg(['de', 'ie', 'uk', 'fr', 'us', 'uw', 'jp', 'kr', 'sg', 'bh']), [{ n: 'Riot', host: 'riotgames.com', port: 443, tag: 'pub' }]) },
  cs2: { n: 'Counter-Strike 2', e: '💣', servers: [].concat(ANYCAST.slice(0, 3), reg(['de', 'ie', 'uk', 'fr', 'us', 'uw', 'sg', 'au', 'br']), [{ n: 'Steam', host: 'steamcommunity.com', port: 443, tag: 'pub' }, { n: 'Steam Store', host: 'store.steampowered.com', port: 443, tag: 'pub' }]) },
  fortnite: { n: 'Fortnite', e: '🏗', servers: [].concat(ANYCAST.slice(0, 3), reg(['bh', 'de', 'ie', 'us', 'uw', 'jp', 'sg', 'au', 'br']), [{ n: 'Epic', host: 'epicgames.com', port: 443, tag: 'pub' }]) },
  dota2: { n: 'Dota 2', e: '🛡', servers: [].concat(ANYCAST.slice(0, 3), reg(['de', 'ie', 'uk', 'sg', 'au', 'us', 'uw', 'br', 'za']), [{ n: 'Steam', host: 'steamcommunity.com', port: 443, tag: 'pub' }]) },
  lol: { n: 'League of Legends', e: '⚔️', servers: [].concat(ANYCAST.slice(0, 3), reg(['de', 'ie', 'uk', 'fr', 'us', 'uw', 'kr', 'jp', 'sg', 'br']), [{ n: 'Riot', host: 'riotgames.com', port: 443, tag: 'pub' }]) },
  apex: { n: 'Apex Legends', e: '🚀', servers: [].concat(ANYCAST.slice(0, 3), reg(['bh', 'sg', 'jp', 'kr', 'de', 'ie', 'us', 'uw', 'au']), [{ n: 'EA', host: 'ea.com', port: 443, tag: 'pub' }]) },
  warzone: { n: 'Warzone', e: '🎖', servers: [].concat(ANYCAST.slice(0, 3), reg(['bh', 'de', 'ie', 'us', 'uw', 'jp', 'sg']), [{ n: 'Activision', host: 'callofduty.com', port: 443, tag: 'pub' }]) },
  fifa: { n: 'EA FC / FIFA', e: '⚽', servers: [].concat(ANYCAST.slice(0, 3), reg(['bh', 'de', 'ie', 'uk', 'us', 'uw', 'jp', 'sg']), [{ n: 'EA', host: 'ea.com', port: 443, tag: 'pub' }]) },
  genshin: { n: 'Genshin Impact', e: '🌸', servers: [].concat(ANYCAST.slice(0, 3), reg(['sg', 'jp', 'kr', 'de', 'us', 'uw'])) },
  roblox: { n: 'Roblox', e: '🧱', servers: [].concat(ANYCAST.slice(0, 3), reg(['us', 'uw', 'de', 'ie', 'sg', 'jp', 'au'])) },
  minecraft: { n: 'Minecraft', e: '⛏', servers: [].concat(ANYCAST.slice(0, 3), reg(['de', 'ie', 'us', 'uw', 'sg', 'au', 'br'])) },
  iran: { n: 'مرجع ایران', e: '🇮🇷', servers: IRAN.slice() }
};

const ipCache = new Map();
function resolve(host) {
  return new Promise(res => {
    if (/^\d{1,3}(\.\d{1,3}){3}$/.test(host)) return res(host);
    const c = ipCache.get(host);
    if (c && Date.now() - c.at < 600000) return res(c.ip);
    dns.lookup(host, { all: false }, (e, a) => {
      if (!e && a && a.address) { ipCache.set(host, { ip: a.address, at: Date.now() }); res(a.address); }
      else res('');
    });
  });
}
function tcp(host, port, timeout) {
  return new Promise(res => {
    if (!host) return res(null);
    const t0 = process.hrtime.bigint();
    let done = false;
    const s = new net.Socket();
    const fin = v => { if (!done) { done = true; clearTimeout(tm); try { s.destroy(); } catch (e) {} res(v); } };
    const tm = setTimeout(() => fin(null), timeout || 2500);
    s.once('connect', () => fin(Math.round(Number(process.hrtime.bigint() - t0) / 1e6)));
    s.once('timeout', () => fin(null));
    s.once('error', () => fin(null));
    try { s.setNoDelay(true); s.connect(Number(port) || 443, host); } catch (e) { fin(null); }
  });
}
async function probe(srv, samples) {
  const ip = await resolve(srv.host);
  if (!ip) return { ok: false, ms: null, jitter: null, loss: 100 };
  const out = [];
  for (let i = 0; i < (samples || 2); i++) {
    const ms = await tcp(ip, srv.port, 2500);
    if (ms != null) out.push(ms);
  }
  if (!out.length) return { ok: false, ms: null, jitter: null, loss: 100 };
  const avg = Math.round(out.reduce((a, b) => a + b, 0) / out.length);
  let j = 0;
  if (out.length > 1) { let s = 0; for (let i = 1; i < out.length; i++) s += Math.abs(out[i] - out[i - 1]); j = Math.round(s / (out.length - 1)); }
  return { ok: true, ms: avg, jitter: j, loss: Math.round((samples - out.length) / samples * 100), ip };
}
function list(key) {
  const g = CATALOG[key];
  if (!g) return [];
  return g.servers.map((s, i) => Object.assign({ id: key + '-' + i }, s));
}
function games() {
  return Object.keys(CATALOG).map(k => ({ id: k, n: CATALOG[k].n, e: CATALOG[k].e, count: CATALOG[k].servers.length }));
}
async function health(key, onEach, conc) {
  const l = list(key);
  const q = l.slice(), out = [];
  await Promise.all(Array.from({ length: Math.max(1, conc || 8) }, async () => {
    while (q.length) {
      const s = q.shift(); if (!s) continue;
      const r = await probe(s, 2);
      const row = Object.assign({}, s, r, { score: r.ok ? Math.round(r.ms + (r.jitter || 0) * 2) : null });
      out.push(row);
      if (onEach) { try { onEach(row); } catch (e) {} }
    }
  }));
  out.sort((a, b) => (a.score == null ? 1e9 : a.score) - (b.score == null ? 1e9 : b.score));
  return out;
}
async function best(key) {
  const l = await health(key, null, 10);
  return l.find(x => x.ok) || null;
}

module.exports = { games, list, health, best, probe, regions: REGIONS };