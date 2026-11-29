const { net } = require('electron');
const logger = require('./logger');
const store = require('./store');

const UA_LIST = ['v2rayN/6.45', 'NekoBox/1.3', 'Shadowrocket/2.2', 'NetGozar/1.3.0'];
const LINK_RE = /^(vmess|vless|trojan|ss|ssr|hy2|hysteria2|tuic):\/\//i;

function uid() {
  return 'srv-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 8);
}

function b64decode(s) {
  let t = String(s || '').trim().replace(/-/g, '+').replace(/_/g, '/').replace(/\s+/g, '');
  while (t.length % 4) t += '=';
  return Buffer.from(t, 'base64').toString('utf8');
}

function safeDecode(s) {
  try { return decodeURIComponent(s); } catch (e) { return String(s || ''); }
}

function parseQuery(qs) {
  const out = {};
  String(qs || '').replace(/^\?/, '').split('&').forEach(function (kv) {
    if (!kv) return;
    const i = kv.indexOf('=');
    const k = i < 0 ? kv : kv.slice(0, i);
    const v = i < 0 ? '' : kv.slice(i + 1);
    try { out[decodeURIComponent(k)] = safeDecode(v.replace(/\+/g, ' ')); } catch (e) {}
  });
  return out;
}

function extractLinks(text) {
  const raw = String(text || '').replace(/\r/g, '');
  let lines = raw.split('\n').map(function (x) { return x.trim(); }).filter(Boolean);
  let links = lines.filter(function (l) { return LINK_RE.test(l); });
  if (links.length) return links;

  const compact = raw.replace(/\s+/g, '');
  if (compact.length > 16 && /^[A-Za-z0-9+/_=-]+$/.test(compact)) {
    try {
      const dec = b64decode(compact);
      links = dec.split('\n').map(function (x) { return x.trim(); }).filter(function (l) { return LINK_RE.test(l); });
      if (links.length) return links;
    } catch (e) {}
  }
  const found = raw.match(/(?:vmess|vless|trojan|ss|hy2|hysteria2|tuic):\/\/[^\s"'<>]+/gi);
  return found || [];
}

function parseUserInfo(header) {
  const info = {};
  String(header || '').split(';').forEach(function (p) {
    const i = p.indexOf('=');
    if (i < 0) return;
    const k = p.slice(0, i).trim();
    const v = Number(p.slice(i + 1).trim());
    if (k && !isNaN(v)) info[k] = v;
  });
  return info;
}

function parseLink(link) {
  const raw = String(link || '').trim();
  if (!raw) throw new Error('لینک خالی است');
  const lower = raw.toLowerCase();

  if (lower.startsWith('vmess://')) {
    let j;
    try { j = JSON.parse(b64decode(raw.slice(8))); }
    catch (e) { throw new Error('VMess نامعتبر: base64/JSON خراب'); }
    if (!j.add || !j.port) throw new Error('VMess نامعتبر: add/port ندارد');
    const tls = String(j.tls || '').toLowerCase();
    return {
      id: uid(), raw: raw, type: 'vmess',
      name: String(j.ps || j.add).trim() || 'VMess',
      address: String(j.add).trim(), port: parseInt(j.port) || 443,
      uuid: String(j.id || '').trim(), alterId: parseInt(j.aid) || 0,
      network: String(j.net || 'tcp').toLowerCase(),
      security: tls === 'tls' ? 'tls' : 'none',
      sni: j.sni || j.host || '', host: j.host || '', path: j.path || '',
      fp: j.fp || 'chrome', alpn: j.alpn || '',
      headerType: j.type || '', allowInsecure: false, favorite: false
    };
  }

  if (lower.startsWith('vless://') || lower.startsWith('trojan://')) {
    const isTrojan = lower.startsWith('trojan://');
    const body = raw.slice(raw.indexOf('://') + 3);
    const hashAt = body.indexOf('#');
    const name = hashAt >= 0 ? safeDecode(body.slice(hashAt + 1)) : '';
    const noHash = hashAt >= 0 ? body.slice(0, hashAt) : body;
    const qAt = noHash.indexOf('?');
    const authority = qAt >= 0 ? noHash.slice(0, qAt) : noHash;
    const q = parseQuery(qAt >= 0 ? noHash.slice(qAt + 1) : '');
    const at = authority.lastIndexOf('@');
    if (at < 0) throw new Error('لینک نامعتبر: user@host ندارد');
    const user = authority.slice(0, at);
    let hostPort = authority.slice(at + 1);
    let host, port;
    if (hostPort.startsWith('[')) {
      const close = hostPort.indexOf(']');
      host = hostPort.slice(1, close);
      port = hostPort.slice(close + 2);
    } else {
      const colon = hostPort.lastIndexOf(':');
      host = colon >= 0 ? hostPort.slice(0, colon) : hostPort;
      port = colon >= 0 ? hostPort.slice(colon + 1) : '443';
    }
    if (!host) throw new Error('لینک نامعتبر: آدرس ندارد');
    const sec = String(q.security || (isTrojan ? 'tls' : 'none')).toLowerCase();
    const o = {
      id: uid(), raw: raw, type: isTrojan ? 'trojan' : 'vless',
      name: name || host, address: host, port: parseInt(port) || 443,
      network: String(q.type || 'tcp').toLowerCase(),
      security: sec === 'reality' ? 'reality' : sec,
      sni: q.sni || q.peer || '', host: q.host || '', path: q.path || '',
      fp: q.fp || 'chrome', alpn: q.alpn || '',
      headerType: q.headerType || '', mode: q.mode || '',
      allowInsecure: q.allowInsecure === '1' || q.insecure === '1',
      favorite: false
    };
    if (isTrojan) o.password = safeDecode(user);
    else {
      o.uuid = safeDecode(user);
      o.encryption = q.encryption || 'none';
      o.flow = q.flow || '';
    }
    if (q.pbk) { o.pbk = q.pbk; o.security = 'reality'; }
    if (q.sid) o.sid = q.sid;
    if (q.spx) o.spx = q.spx;
    if (o.network === 'grpc' && q.serviceName) o.path = q.serviceName;
    return o;
  }

  if (lower.startsWith('ss://')) {
    const body = raw.slice(5);
    const hashAt = body.indexOf('#');
    const name = hashAt >= 0 ? safeDecode(body.slice(hashAt + 1)) : '';
    let rest = hashAt >= 0 ? body.slice(0, hashAt) : body;
    const qAt = rest.indexOf('?');
    if (qAt >= 0) rest = rest.slice(0, qAt);
    let method = 'aes-256-gcm', password = '', host = '', port = 8388;
    const at = rest.lastIndexOf('@');
    if (at >= 0) {
      let ui = rest.slice(0, at);
      const hp = rest.slice(at + 1);
      if (!ui.includes(':')) { try { ui = b64decode(ui); } catch (e) {} }
      const c = ui.indexOf(':');
      method = c >= 0 ? ui.slice(0, c) : method;
      password = c >= 0 ? ui.slice(c + 1) : ui;
      const colon = hp.lastIndexOf(':');
      host = colon >= 0 ? hp.slice(0, colon) : hp;
      port = colon >= 0 ? parseInt(hp.slice(colon + 1)) : 8388;
    } else {
      let dec;
      try { dec = b64decode(rest); } catch (e) { throw new Error('SS نامعتبر'); }
      const a = dec.lastIndexOf('@');
      if (a < 0) throw new Error('SS نامعتبر');
      const ui = dec.slice(0, a), hp = dec.slice(a + 1);
      const c = ui.indexOf(':');
      method = ui.slice(0, c); password = ui.slice(c + 1);
      const colon = hp.lastIndexOf(':');
      host = hp.slice(0, colon); port = parseInt(hp.slice(colon + 1));
    }
    host = host.replace(/^\[|\]$/g, '');
    if (!host) throw new Error('SS نامعتبر: آدرس ندارد');
    return {
      id: uid(), raw: raw, type: 'ss', name: name || host,
      address: host, port: port || 8388, method: method, password: password,
      network: 'tcp', security: 'none', favorite: false
    };
  }

  throw new Error('پروتکل پشتیبانی نمی‌شود: ' + raw.slice(0, 12));
}

async function fetchSubFull(url) {
  const u = String(url || '').trim();
  if (!/^https?:\/\//i.test(u)) throw new Error('آدرس اشتراک باید http/https باشد');
  let lastErr = null;

  for (let i = 0; i < UA_LIST.length; i++) {
    try {
      const ac = new AbortController();
      const timer = setTimeout(function () { ac.abort(); }, 25000);
      let res;
      try {
        res = await net.fetch(u, {
          signal: ac.signal,
          headers: { 'User-Agent': UA_LIST[i], 'Accept': '*/*', 'Cache-Control': 'no-cache' }
        });
      } finally { clearTimeout(timer); }

      if (!res.ok) { lastErr = new Error('HTTP ' + res.status); continue; }
      const text = await res.text();
      const links = extractLinks(text);
      const info = parseUserInfo(res.headers.get('subscription-userinfo'));
      let title = '';
      const pd = res.headers.get('profile-title') || '';
      if (pd.startsWith('base64:')) { try { title = b64decode(pd.slice(7)); } catch (e) {} }
      else title = pd;

      if (!links.length) { lastErr = new Error('هیچ لینکی در پاسخ نبود'); continue; }
      return { links: links, info: info, title: title, count: links.length };
    } catch (e) { lastErr = e; }
  }
  throw new Error(lastErr ? lastErr.message : 'دریافت اشتراک ناموفق');
}

async function fetchSubscriptionLinks(url) {
  const r = await fetchSubFull(url);
  const out = [];
  r.links.forEach(function (l) { try { out.push(parseLink(l)); } catch (e) {} });
  if (!out.length) throw new Error('هیچ کانفیگ معتبری در اشتراک نبود');
  return out;
}

async function updateSubscription(id) {
  const c = store.load();
  const sub = (c.subscriptions || []).find(function (s) { return s.id === id; });
  if (!sub) throw new Error('اشتراک یافت نشد');

  const r = await fetchSubFull(sub.url);
  const old = (c.servers || []).filter(function (s) { return s.subId === id; });
  const byRaw = {};
  old.forEach(function (s) { if (s.raw) byRaw[s.raw] = s; });

  const fresh = [];
  r.links.forEach(function (l) {
    try {
      const s = parseLink(l);
      s.subId = id;
      const prev = byRaw[l];
      if (prev) {
        s.id = prev.id;
        s.favorite = prev.favorite;
        s.group = prev.group;
        if (prev.customName) s.name = prev.name;
      }
      fresh.push(s);
    } catch (e) {}
  });

  if (!fresh.length) throw new Error('کانفیگ معتبری دریافت نشد');

  c.servers = (c.servers || []).filter(function (s) { return s.subId !== id; }).concat(fresh);
  sub.lastUpdate = Date.now();
  sub.count = fresh.length;
  sub.info = r.info;
  if (r.title && !sub.customName) sub.name = r.title;
  if (!c.activeServerId || !c.servers.find(function (s) { return s.id === c.activeServerId; })) {
    c.activeServerId = fresh[0].id;
  }
  store.save(c);
  logger.log('success', 'اشتراک «' + sub.name + '» بروز شد: ' + fresh.length + ' سرور');
  return { count: fresh.length, info: r.info };
}

async function updateAllSubs(silent) {
  const c = store.load();
  let ok = 0, fail = 0;
  for (const sub of (c.subscriptions || [])) {
    if (sub.cloud) continue;
    try { await updateSubscription(sub.id); ok++; }
    catch (e) { fail++; if (!silent) logger.log('warn', sub.name + ': ' + e.message); }
  }
  logger.log('info', 'بروزرسانی اشتراک‌ها: ' + ok + ' موفق، ' + fail + ' ناموفق');
  return { ok: ok, fail: fail };
}

let subTimer = null;
function startSubTimer() {
  if (subTimer) clearInterval(subTimer);
  subTimer = setInterval(async function () {
    let c;
    try { c = store.load(); } catch (e) { return; }
    const now = Date.now();
    for (const sub of (c.subscriptions || [])) {
      if (sub.cloud || !sub.auto || !sub.intervalHours) continue;
      if (now - (sub.lastUpdate || 0) > sub.intervalHours * 3600000) {
        try { await updateSubscription(sub.id); } catch (e) {}
      }
    }
  }, 300000);
}

module.exports = {
  parseLink: parseLink,
  fetchSubFull: fetchSubFull,
  fetchSubscriptionLinks: fetchSubscriptionLinks,
  updateSubscription: updateSubscription,
  updateAllSubs: updateAllSubs,
  startSubTimer: startSubTimer,
  extractLinks: extractLinks
};