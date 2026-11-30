'use strict';

const NG = window.NetGozar;
const $ = function (i) { return document.getElementById(i); };
const $$ = function (s) { return Array.prototype.slice.call(document.querySelectorAll(s)); };
const on = function (i, e, f) { const el = $(i); if (el) el.addEventListener(e, f); };
const ck = function (i, f) { on(i, 'click', f); };
const V = function (i) { const e = $(i); return e ? e.value : ''; };
const SV = function (i, v) { const e = $(i); if (e) e.value = (v == null ? '' : v); };
const CH = function (i) { const e = $(i); return e ? !!e.checked : false; };
const SC = function (i, v) { const e = $(i); if (e) e.checked = !!v; };
function hasApi(name) { try { return typeof NG[name] === 'function'; } catch (e) { return false; } }
/** ترجمهٔ فوری یک رشته در لحظهٔ ساخت DOM (مستقل از sweep) */
function TL(x) {
  try { return (window.NGI18N && NGI18N.lang === 'en') ? NGI18N.txt(String(x == null ? '' : x)) : String(x == null ? '' : x); } catch (e) { return String(x == null ? '' : x); }
}
function O(fa, en) { try { return (window.NGI18N && NGI18N.lang === 'en') ? en : fa; } catch (e) { return fa; } }
function L(x) { try { return window.NGI18N ? NGI18N.tp(x) : String(x == null ? '' : x); } catch (e) { return String(x == null ? '' : x); } }
const T = function (i, v) { const e = $(i); if (!e) return; if (window.NGI18N) NGI18N.setText(e, v == null ? '—' : v); else e.textContent = (v == null ? '—' : String(v)); };
const SH = function (i, v) { const e = $(i); if (e) e.hidden = !v; };
const E = function (s) {
  return String(s == null ? '' : s).replace(/&/g, '&amp;').replace(/</g, '&lt;')
    .replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;');
};
const ic = function (n, c) { return '<svg class="ic' + (c ? ' ' + c : '') + '" aria-hidden="true"><use href="#i-' + n + '"/></svg>'; };
const GB = 1073741824;

const S = {
  cfg: null, st: { connected: false }, lic: null, info: null, remote: null, assets: null, admin: true,
  logs: [], ping: {}, spd: {}, dns: {}, page: 'home', ut: null,
  gk: 'pubg', gsel: 0, eid: null, busy: false, dnsBusy: false,
  mon: null, pingHist: [], ipDirect: null, ipTunnel: null, ipBusy: false,
  san: [], sanQ: '', sanCap: 200
};

/* ---------- sanctioned-site packs ---------- */
const SAN_PACKS = [
  { id: 'ai', name: 'هوش مصنوعی', icon: 'sparkle', sites: ['openai.com','chatgpt.com','anthropic.com','claude.ai','gemini.google.com','copilot.microsoft.com','perplexity.ai','huggingface.co','midjourney.com','stability.ai','poe.com','character.ai','deepseek.com','x.ai','grok.com','mistral.ai','cohere.com','replicate.com'] },
  { id: 'dev', name: 'توسعه‌دهنده', icon: 'terminal', sites: ['docker.io','docker.com','registry-1.docker.io','gcr.io','ghcr.io','quay.io','npmjs.com','npmjs.org','pypi.org','pythonhosted.org','maven.org','gradle.org','nuget.org','packagist.org','gitlab.com','bitbucket.org','sourceforge.net','jetbrains.com','visualstudio.com','azure.com','aws.amazon.com','cloud.google.com','developers.google.com','tensorflow.org','pytorch.org','kaggle.com','colab.research.google.com','stackoverflow.com','readthedocs.io','rubygems.org','crates.io','pkg.go.dev'] },
  { id: 'media', name: 'رسانه', icon: 'play', sites: ['youtube.com','youtu.be','googlevideo.com','ytimg.com','netflix.com','spotify.com','soundcloud.com','twitch.tv','vimeo.com','dailymotion.com','bbc.com','cnn.com','reuters.com','apnews.com','theguardian.com','nytimes.com','medium.com','substack.com'] },
  { id: 'social', name: 'شبکه اجتماعی', icon: 'support', sites: ['instagram.com','facebook.com','fbcdn.net','twitter.com','x.com','t.co','threads.net','tiktok.com','linkedin.com','reddit.com','discord.com','discordapp.com','telegram.org','whatsapp.com','snapchat.com','pinterest.com','tumblr.com','quora.com'] },
  { id: 'game', name: 'بازی', icon: 'game', sites: ['steampowered.com','steamcommunity.com','epicgames.com','unrealengine.com','riotgames.com','leagueoflegends.com','playvalorant.com','ea.com','origin.com','ubisoft.com','battle.net','blizzard.com','activision.com','callofduty.com','pubgmobile.com','krafton.com','rockstargames.com','nvidia.com','geforce.com','xbox.com','playstation.com','nintendo.com'] },
  { id: 'tools', name: 'ابزار و ابری', icon: 'cloud', sites: ['notion.so','figma.com','canva.com','dropbox.com','mega.nz','mediafire.com','zoho.com','slack.com','atlassian.com','trello.com','asana.com','zoom.us','meet.google.com','teams.microsoft.com','grammarly.com','deepl.com','archive.org','wikipedia.org'] }
];

const BUILTIN_GAMES = {
pubg: { n: 'PUBG Mobile', e: '🪂', servers: [
{ name: 'Cloudflare ۱', host: '1.1.1.1', port: 443 },
{ name: 'Cloudflare ۲', host: '1.0.0.1', port: 443 },
{ name: 'Google ۱', host: '8.8.8.8', port: 443 },
{ name: 'AWS بحرین', host: 'dynamodb.me-south-1.amazonaws.com', port: 443 },
{ name: 'AWS امارات', host: 'dynamodb.me-central-1.amazonaws.com', port: 443 },
{ name: 'AWS مومبای', host: 'dynamodb.ap-south-1.amazonaws.com', port: 443 },
{ name: 'AWS سنگاپور', host: 'dynamodb.ap-southeast-1.amazonaws.com', port: 443 },
{ name: 'AWS توکیو', host: 'dynamodb.ap-northeast-1.amazonaws.com', port: 443 },
{ name: 'AWS سئول', host: 'dynamodb.ap-northeast-2.amazonaws.com', port: 443 },
{ name: 'AWS فرانکفورت', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 }] },
cod: { n: 'Call of Duty Mobile', e: '🎯', servers: [
{ name: 'Cloudflare ۱', host: '1.1.1.1', port: 443 },
{ name: 'Google ۱', host: '8.8.8.8', port: 443 },
{ name: 'AWS بحرین', host: 'dynamodb.me-south-1.amazonaws.com', port: 443 },
{ name: 'AWS امارات', host: 'dynamodb.me-central-1.amazonaws.com', port: 443 },
{ name: 'AWS سنگاپور', host: 'dynamodb.ap-southeast-1.amazonaws.com', port: 443 },
{ name: 'AWS توکیو', host: 'dynamodb.ap-northeast-1.amazonaws.com', port: 443 },
{ name: 'AWS فرانکفورت', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 },
{ name: 'Activision', host: 'callofduty.com', port: 443 }] },
valorant: { n: 'Valorant', e: '🔫', servers: [
{ name: 'Cloudflare ۱', host: '1.1.1.1', port: 443 },
{ name: 'Riot', host: 'riotgames.com', port: 443 },
{ name: 'AWS فرانکفورت', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 },
{ name: 'AWS ایرلند', host: 'dynamodb.eu-west-1.amazonaws.com', port: 443 },
{ name: 'AWS لندن', host: 'dynamodb.eu-west-2.amazonaws.com', port: 443 },
{ name: 'AWS پاریس', host: 'dynamodb.eu-west-3.amazonaws.com', port: 443 },
{ name: 'AWS ویرجینیا', host: 'dynamodb.us-east-1.amazonaws.com', port: 443 },
{ name: 'AWS توکیو', host: 'dynamodb.ap-northeast-1.amazonaws.com', port: 443 },
{ name: 'AWS سئول', host: 'dynamodb.ap-northeast-2.amazonaws.com', port: 443 },
{ name: 'AWS سنگاپور', host: 'dynamodb.ap-southeast-1.amazonaws.com', port: 443 }] },
cs2: { n: 'Counter-Strike 2', e: '💣', servers: [
{ name: 'Cloudflare ۱', host: '1.1.1.1', port: 443 },
{ name: 'Steam', host: 'steamcommunity.com', port: 443 },
{ name: 'AWS فرانکفورت', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 },
{ name: 'AWS ایرلند', host: 'dynamodb.eu-west-1.amazonaws.com', port: 443 },
{ name: 'AWS لندن', host: 'dynamodb.eu-west-2.amazonaws.com', port: 443 },
{ name: 'AWS ویرجینیا', host: 'dynamodb.us-east-1.amazonaws.com', port: 443 },
{ name: 'AWS اورگان', host: 'dynamodb.us-west-2.amazonaws.com', port: 443 },
{ name: 'AWS سیدنی', host: 'dynamodb.ap-southeast-2.amazonaws.com', port: 443 }] },
fortnite: { n: 'Fortnite', e: '🏗', servers: [
{ name: 'Cloudflare ۱', host: '1.1.1.1', port: 443 },
{ name: 'Epic', host: 'epicgames.com', port: 443 },
{ name: 'AWS بحرین', host: 'dynamodb.me-south-1.amazonaws.com', port: 443 },
{ name: 'AWS فرانکفورت', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 },
{ name: 'AWS ویرجینیا', host: 'dynamodb.us-east-1.amazonaws.com', port: 443 },
{ name: 'AWS اورگان', host: 'dynamodb.us-west-2.amazonaws.com', port: 443 },
{ name: 'AWS توکیو', host: 'dynamodb.ap-northeast-1.amazonaws.com', port: 443 }] },
dota2: { n: 'Dota 2', e: '🛡', servers: [
{ name: 'Cloudflare ۱', host: '1.1.1.1', port: 443 },
{ name: 'Steam', host: 'steamcommunity.com', port: 443 },
{ name: 'AWS فرانکفورت', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 },
{ name: 'AWS سنگاپور', host: 'dynamodb.ap-southeast-1.amazonaws.com', port: 443 },
{ name: 'AWS سیدنی', host: 'dynamodb.ap-southeast-2.amazonaws.com', port: 443 },
{ name: 'AWS ویرجینیا', host: 'dynamodb.us-east-1.amazonaws.com', port: 443 }] },
lol: { n: 'League of Legends', e: '⚔️', servers: [
{ name: 'Cloudflare ۱', host: '1.1.1.1', port: 443 },
{ name: 'Riot', host: 'riotgames.com', port: 443 },
{ name: 'AWS فرانکفورت', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 },
{ name: 'AWS ایرلند', host: 'dynamodb.eu-west-1.amazonaws.com', port: 443 },
{ name: 'AWS لندن', host: 'dynamodb.eu-west-2.amazonaws.com', port: 443 },
{ name: 'AWS ویرجینیا', host: 'dynamodb.us-east-1.amazonaws.com', port: 443 },
{ name: 'AWS سئول', host: 'dynamodb.ap-northeast-2.amazonaws.com', port: 443 },
{ name: 'AWS توکیو', host: 'dynamodb.ap-northeast-1.amazonaws.com', port: 443 }] },
apex: { n: 'Apex Legends', e: '🚀', servers: [
{ name: 'Cloudflare ۱', host: '1.1.1.1', port: 443 },
{ name: 'EA', host: 'ea.com', port: 443 },
{ name: 'AWS بحرین', host: 'dynamodb.me-south-1.amazonaws.com', port: 443 },
{ name: 'AWS سنگاپور', host: 'dynamodb.ap-southeast-1.amazonaws.com', port: 443 },
{ name: 'AWS توکیو', host: 'dynamodb.ap-northeast-1.amazonaws.com', port: 443 },
{ name: 'AWS فرانکفورت', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 }] },
warzone: { n: 'Warzone', e: '🎖', servers: [
{ name: 'Cloudflare ۱', host: '1.1.1.1', port: 443 },
{ name: 'Activision', host: 'callofduty.com', port: 443 },
{ name: 'AWS بحرین', host: 'dynamodb.me-south-1.amazonaws.com', port: 443 },
{ name: 'AWS فرانکفورت', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 },
{ name: 'AWS ویرجینیا', host: 'dynamodb.us-east-1.amazonaws.com', port: 443 }] },
fifa: { n: 'EA FC / FIFA', e: '⚽', servers: [
{ name: 'Cloudflare ۱', host: '1.1.1.1', port: 443 },
{ name: 'EA', host: 'ea.com', port: 443 },
{ name: 'AWS بحرین', host: 'dynamodb.me-south-1.amazonaws.com', port: 443 },
{ name: 'AWS فرانکفورت', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 },
{ name: 'AWS لندن', host: 'dynamodb.eu-west-2.amazonaws.com', port: 443 }] },
genshin: { n: 'Genshin Impact', e: '🌸', servers: [
{ name: 'Cloudflare ۱', host: '1.1.1.1', port: 443 },
{ name: 'AWS سنگاپور', host: 'dynamodb.ap-southeast-1.amazonaws.com', port: 443 },
{ name: 'AWS توکیو', host: 'dynamodb.ap-northeast-1.amazonaws.com', port: 443 },
{ name: 'AWS سئول', host: 'dynamodb.ap-northeast-2.amazonaws.com', port: 443 }] },
roblox: { n: 'Roblox', e: '🧱', servers: [
{ name: 'Cloudflare ۱', host: '1.1.1.1', port: 443 },
{ name: 'AWS ویرجینیا', host: 'dynamodb.us-east-1.amazonaws.com', port: 443 },
{ name: 'AWS فرانکفورت', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 },
{ name: 'AWS سنگاپور', host: 'dynamodb.ap-southeast-1.amazonaws.com', port: 443 }] },
minecraft: { n: 'Minecraft', e: '⛏', servers: [
{ name: 'Cloudflare ۱', host: '1.1.1.1', port: 443 },
{ name: 'AWS فرانکفورت', host: 'dynamodb.eu-central-1.amazonaws.com', port: 443 },
{ name: 'AWS ایرلند', host: 'dynamodb.eu-west-1.amazonaws.com', port: 443 },
{ name: 'AWS ویرجینیا', host: 'dynamodb.us-east-1.amazonaws.com', port: 443 }] },
iran: { n: 'مرجع ایران', e: '🇮🇷', servers: [
{ name: 'رادار', host: '10.202.10.10', port: 53 },
{ name: 'شکن', host: '178.22.122.100', port: 53 },
{ name: 'شاتل', host: '85.15.1.14', port: 53 },
{ name: 'الکترو', host: '78.157.42.100', port: 53 }] }
};

/* ---------- utils ---------- */
function fb(b) { b = Number(b) || 0; if (b < 1024) return Math.round(b) + ' B'; if (b < 1048576) return Math.round(b / 1024) + ' KB'; if (b < GB) return Math.round(b / 1048576) + ' MB'; var g = b / GB; return (g >= 10 ? Math.round(g) : Math.round(g * 10) / 10) + ' GB'; }
function fr(b) { return fb(b) + '/s'; }
function fdur(ms) { if (!ms || ms < 0) return '—'; const s = Math.floor(ms / 1000), h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60); return (h ? h + ':' : '') + String(m).padStart(2, '0') + ':' + String(s % 60).padStart(2, '0'); }
function fdate(d) { if (!d) return '—'; try { return new Date(typeof d === 'number' ? d : String(d).replace(' ', 'T')).toLocaleDateString('fa-IR'); } catch (e) { return String(d); } }
function ftime(d) { try { return new Date(d).toLocaleTimeString('fa-IR', { hour12: false }); } catch (e) { return ''; } }
function money(n) { return (Number(n) || 0).toLocaleString('en-US'); }
function flag(c) { c = String(c || '').trim().toUpperCase(); if (!/^[A-Z]{2}$/.test(c)) return '🌐'; try { return String.fromCodePoint.apply(null, c.split('').map(function (x) { return 127462 + x.charCodeAt(0) - 65; })); } catch (e) { return '🌐'; } }
function lc(ms) { if (ms == null) return 'none'; return ms < 60 ? 'good' : ms < 120 ? 'ok' : ms < 250 ? 'warn' : 'bad'; }
function lp(ms) { return ms == null ? 0 : Math.max(4, Math.min(100, 100 - ms / 4)); }
function lcol(c) { return c === 'good' ? 'var(--ok)' : c === 'ok' ? 'var(--acid)' : c === 'warn' ? 'var(--warn)' : 'var(--danger)'; }
function toast(m, t) {
  const b = $('toasts'); if (!b) return;
  const kind = t || 'info';
  const glyph = kind === 'success' ? 'check' : kind === 'error' ? 'warn' : kind === 'warn' ? 'warn' : 'about';
  const e = document.createElement('div');
  e.className = 'toast ' + kind;
  e.innerHTML = ic(glyph) + '<span style="flex:1;min-width:0">' + E(L(m)) + '</span>';
  b.appendChild(e);
  setTimeout(function () { e.classList.add('out'); setTimeout(function () { e.remove(); }, 320); }, 4200);
}
async function G(fn, ok) { try { const r = await fn(); if (ok) toast(ok, 'success'); return r; } catch (e) { toast((e && e.message) || String(e), 'error'); return null; } }
async function cp(t, m) { try { await navigator.clipboard.writeText(String(t)); toast(m || 'کپی شد', 'success'); } catch (e) { toast('کپی ناموفق', 'error'); } }
function dbz(f, ms) { let t; return function () { clearTimeout(t); t = setTimeout(f, ms); }; }
function bar(el, p) { if (!el) return; p = Math.max(0, Math.min(100, Number(p) || 0)); const i = el.querySelector('i') || el; i.style.width = p + '%'; el.classList.toggle('warn', p >= 80 && p < 95); el.classList.toggle('bad', p >= 95); }
/** پنجرهٔ ورود متن (Electron تابع prompt ندارد) */
function askDlg(o) {
  return new Promise(function (res) {
    o = o || {};
    const wrap = document.createElement('div');
    wrap.className = 'modal show';
    wrap.id = 'ngAsk';
    wrap.innerHTML = '<div class="modal-box"><div class="modal-head"><h3>' + E(o.title || 'ورود متن') + '</h3>' +
      '<button class="icon-btn" type="button" data-x><svg class="ic"><use href="#i-x"/></svg></button></div>' +
      (o.text ? '<p class="muted">' + E(o.text) + '</p>' : '') +
      '<label class="f all"><span>' + E(o.label || '') + '</span><input id="ngAskIn" type="text" maxlength="' + (o.max || 60) + '" value="' + E(o.value || '') + '"></label>' +
      '<div class="btn-row"><button class="ghost-btn" type="button" data-no>' + E(o.cancel || 'انصراف') + '</button>' +
      '<button class="primary-btn" type="button" data-yes>' + E(o.ok || 'تأیید') + '</button></div></div>';
    document.body.appendChild(wrap);
    const inp = wrap.querySelector('#ngAskIn');
    function close(v) { try { wrap.remove(); } catch (e) {} res(v); }
    wrap.querySelector('[data-x]').onclick = function () { close(null); };
    wrap.querySelector('[data-no]').onclick = function () { close(null); };
    wrap.querySelector('[data-yes]').onclick = function () { const v = inp ? String(inp.value || '').trim() : ''; close(v || null); };
    wrap.addEventListener('click', function (e) { if (e.target === wrap) close(null); });
    setTimeout(function () { try { if (inp) { inp.focus(); inp.select(); inp.onkeydown = function (e) { if (e.key === 'Enter') wrap.querySelector('[data-yes]').click(); if (e.key === 'Escape') close(null); }; } } catch (e) {} }, 40);
  });
}
function om(i) { const e = $(i); if (e) e.classList.add('show'); }
function cm(i) { const e = $(i); if (e) e.classList.remove('show'); }
function uniq(a) { const seen = {}, out = []; (a || []).forEach(function (x) { const k = String(x || '').trim(); if (!k || seen[k]) return; seen[k] = 1; out.push(k); }); return out; }
function pickFile(accept, cb) {
  const i = document.createElement('input');
  i.type = 'file'; i.accept = accept;
  i.onchange = function () { const f = i.files && i.files[0]; if (!f) return; f.text().then(cb).catch(function (e) { toast('خواندن فایل ناموفق: ' + e.message, 'error'); }); };
  i.click();
}
function download(name, text, mime) {
  const b = new Blob([text], { type: (mime || 'text/plain') + ';charset=utf-8' });
  const a = document.createElement('a');
  a.href = URL.createObjectURL(b); a.download = name; a.click();
  setTimeout(function () { URL.revokeObjectURL(a.href); }, 3000);
  toast('فایل ذخیره شد', 'success');
}

function brand() {
  const r = (S.remote && S.remote.brand) || {};
  return {
    name: r.name || 'NetGozar', tagline: r.tagline || '',
    website: r.website || '', bot: r.bot || '',
    botLink: r.botLink || (r.bot ? 'https://ble.ir/' + String(r.bot).replace(/^@/, '') : ''),
    chat: r.supportChatLink || '', email: r.email || '',
    cloudId: r.cloudId || 'cloud-netgozar'
  };
}
function botUrl() { const b = brand(); if (b.botLink) return b.botLink; if (b.bot) return /^https?:/i.test(b.bot) ? b.bot : 'https://ble.ir/' + String(b.bot).replace(/^@/, ''); return ''; }
function openBot() { const u = botUrl(); if (u) return G(function () { return NG.openExternal(u); }, 'ربات بله باز شد'); return G(function () { return NG.licenseOpenBot(); }, 'ربات بله باز شد'); }

async function loadCfg() {
  try { S.cfg = await NG.getConfig(); } catch (e) { toast('خواندن تنظیمات ناموفق', 'error'); }
  if (S.cfg) {
    if (!Array.isArray(S.cfg.customGames)) S.cfg.customGames = [];
    if (!Array.isArray(S.cfg.sanctionSites)) S.cfg.sanctionSites = [];
  }
  S.san = uniq((S.cfg && S.cfg.sanctionSites) || []);
  return S.cfg;
}
async function saveCfg(p, quiet) {
  const base = S.cfg || await loadCfg() || {};
  const next = Object.assign({}, base, p || {});
  try { await NG.saveConfig(next); S.cfg = next; if (!quiet) toast('ذخیره شد', 'success'); return next; }
  catch (e) { toast('خطا در ذخیره: ' + e.message, 'error'); throw e; }
}
async function pullRemote(force) {
  try { const d = await NG.appConfig(!!force); if (d) { S.remote = d; applyBrand(); } return d; } catch (e) { return null; }
}
function applyBrand() {
  const b = brand();
  T('brandName', b.name); document.title = b.name;
  if (S.page === 'support') renderSupport();
  if (S.page === 'settings') renderReadonly();
}
async function loadAssets() {
  try { S.assets = await NG.appAssets(); } catch (e) { S.assets = null; }
  const u = S.assets && (S.assets.logo || S.assets.icon);
  if (!u) return;
  [['aboutLogo', 'aboutFallback'], ['brandLogo', 'brandFallback']].forEach(function (p) {
    const im = $(p[0]), f = $(p[1]);
    if (im) { im.src = u; im.hidden = false; im.onerror = function () { im.hidden = true; if (f) f.hidden = false; }; }
    if (f) f.hidden = true;
  });
}

/* ---------- router ---------- */
const TITLES = {
  home: ['خانه', 'DASHBOARD'], servers: ['سرورها', 'SERVERS'], subs: ['اشتراک‌ها', 'SUBSCRIPTIONS'],
  dns: ['DNS', 'NETWORK'], routing: ['مسیریابی', 'ROUTING'], gaming: ['حالت بازی', 'GAME MODE'],
  license: ['اشتراک من', 'MY LICENSE'], doctor: ['عیب‌یابی', 'DIAGNOSTICS'], logs: ['گزارش‌ها', 'LOGS'],
  settings: ['تنظیمات', 'SETTINGS'], support: ['پشتیبانی', 'SUPPORT'], about: ['درباره ما', 'ABOUT']
};
const LOAD = {
  home: renderHome, servers: renderServers, subs: renderSubs, dns: renderDnsPage,
  routing: renderRouting, gaming: renderGaming, license: renderLic, doctor: function () {},
  logs: renderLogs, settings: renderSettings, about: renderAbout,
  support: function () { renderSupport(); try { if (hasApi('noticesRefresh')) NG.noticesRefresh(); } catch (e) {} }
};
function go(pg) {
  if (!TITLES[pg]) pg = 'home';
  S.page = pg;
  $$('.page').forEach(function (p) { p.classList.remove('active'); });
  const p = $('page-' + pg); if (p) p.classList.add('active');
  $$('.nav-item').forEach(function (b) { b.classList.toggle('active', b.dataset.page === pg); });
  T('pageTitle', TITLES[pg][0]); T('pageCrumb', TITLES[pg][1]);
  document.body.classList.remove('nav-open');
  const m = document.querySelector('.main'); if (m) m.scrollTop = 0;
  if (LOAD[pg]) { try { LOAD[pg](); } catch (e) { console.error(e); toast('خطای رندر: ' + e.message, 'error'); } }
  // متن‌های تازه‌ساخته‌شده هم ترجمه شوند
  try { if (window.NGI18N) NGI18N.paint(); } catch (e) {}
}

/* ---------- connection ---------- */
async function poll() { try { S.st = await NG.status(); } catch (e) {} renderConn(); return S.st; }
function renderConn() {
  const st = S.st || {}, c = !!st.connected, bu = !!st.connecting || S.busy;
  const o = $('orbit');
  if (o) { o.classList.toggle('online', c && !bu); o.classList.toggle('connecting', bu); o.classList.toggle('idle', !c && !bu); }
  const s = $('heroState');
  if (s) { if (window.NGI18N) NGI18N.setText(s, bu ? 'در حال اتصال…' : (c ? (st.unhealthy ? 'متصل (ناپایدار)' : 'محافظت فعال') : 'قطع')); else s.textContent = (bu ? 'در حال اتصال…' : (c ? 'محافظت فعال' : 'قطع')); s.className = 'hero-state' + (bu ? ' busy' : (c ? (st.unhealthy ? ' warn' : ' on') : '')); }
  // نشان‌دادن دلیل قطع/ناپایداری برای عیب‌یابی سریع
  const hint = $('smartHint');
  const smartOn = ((S.cfg && S.cfg.routingMode) || 'smart') === 'smart';
  T('smartLabel', smartOn ? 'هوشمند' : 'سراسری');
  const bs = $('btnSmart'); if (bs) { bs.classList.toggle('on', smartOn); bs.title = smartOn ? 'حالت هوشمند روشن — برای تغییر کلیک کن' : 'حالت سراسری روشن — برای تغییر کلیک کن'; }
  if (hint) {
    let hv;
    if (st.unhealthy) hv = 'تونل پاسخ نمی‌دهد — اگر ادامه داشت سرور دیگری انتخاب کن.';
    else if (!c && st.reason) hv = 'آخرین خطا: ' + st.reason;
    else if (!c && st.lastError) hv = 'آخرین خطا: ' + st.lastError;
    else hv = smartOn ? 'حالت هوشمند: فقط سایت‌های تحریمی از تونل رد می‌شوند.' : 'حالت سراسری: همهٔ ترافیک از تونل رد می‌شود.';
    if (window.NGI18N) NGI18N.setText(hint, hv); else hint.textContent = hv;
  }
  T('orbitLabel', bu ? 'صبر کنید' : (c ? 'قطع اتصال' : 'اتصال'));
  const cfg = S.cfg || {};
  const sv = st.server || (cfg.servers || []).find(function (x) { return x.id === cfg.activeServerId; });
  T('heroServer', sv ? ((sv.country ? flag(sv.country) + ' ' : '') + (sv.name || sv.address)) : 'سروری انتخاب نشده');
  const b = $('btnConnect'); if (b) b.innerHTML = ic('power') + ' ' + E(L(c ? 'قطع اتصال' : 'اتصال'));
  const pw = $('btnPower'); if (pw) pw.disabled = bu;
  const ss = $('sideStatus');
  if (ss) ss.innerHTML = '<span class="dot ' + (bu ? 'busy' : c ? 'on' : 'off') + '"></span><span>' + E(L(bu ? 'اتصال…' : c ? 'متصل' : 'قطع')) + '</span>';
  T('navServerCount', (cfg.servers || []).length);
  SH('navGameDot', !!(cfg.gameMode && cfg.gameMode.enabled));
  const nb = $('navSanCount'); if (nb) { nb.textContent = String(S.san.length); nb.hidden = !S.san.length; }
  const sb = $('shieldBar');
  if (sb) {
    sb.classList.toggle('on', c);
    sb.innerHTML = c
      ? ic('shield', 'ic18') + '<span class="sb-text">' + E(L('ترافیک شما رمزنگاری و محافظت می‌شود — IP واقعی شما پنهان است.')) + '</span>'
      : ic('unlock', 'ic18') + '<span class="sb-text">' + E(L('ترافیک شما رمزنگاری نشده است — برای محافظت، متصل شوید.')) + '</span>';
  }
  const tc = $('ipTunnelCard');
  if (tc) { tc.classList.toggle('live', c); tc.classList.toggle('locked', !c); }
  T('ipTunnelState', c ? 'فعال' : 'خاموش');
  if (!c) { T('ipTunnelFlag', '🔒'); T('ipTunnelAddr', 'محافظت غیرفعال'); T('ipTunnelGeo', 'برای دیدن IP جدید وصل شوید'); T('ipTunnelIsp', '—'); }
  else if (S.ipTunnel) paintIp('Tunnel', S.ipTunnel);
  if (S.ut) clearInterval(S.ut);
  const tick = function () { T('heroUptime', S.st.connected && S.st.startedAt ? fdur(Date.now() - S.st.startedAt) : '—'); };
  tick(); S.ut = setInterval(tick, 1000);
  sweepUI();
}
async function toggle() {
  if (S.busy) return;
  S.busy = true; renderConn();
  const b = $('btnConnect'); if (b) b.disabled = true;
  try {
    if (S.st.connected) { await NG.disconnect(); toast('اتصال قطع شد', 'info'); S.ipTunnel = null; }
    else {
      const c = S.cfg || await loadCfg();
      const s = (c.servers || []).find(function (x) { return x.id === c.activeServerId; }) || (c.servers || [])[0];
      if (!s) { toast('اول سرور اضافه یا اشتراک را همگام‌سازی کن.', 'warn'); go('servers'); return; }
      toast('در حال اتصال به ' + (s.name || s.address) + '…', 'info');
      await NG.connect(s);
      setTimeout(function () { refreshIp(true); }, 1800);
    }
  } catch (e) { toast(e.message, 'error'); }
  finally { S.busy = false; if (b) b.disabled = false; await poll(); refreshIp(false); }
}
function normIp(d) {
  if (!d || typeof d !== 'object') return null;
  const ip = d.ip || d.query || d.addr || ''; if (!ip) return null;
  return { ip: ip, cc: d.country_code || d.countryCode || d.cc || '', country: d.country || d.country_name || d.cc || '', city: d.city || d.region || '', isp: d.isp || d.org || d.as || d.asn || '' };
}
function paintIp(which, d) {
  if (!d) return;
  T('ip' + which + 'Flag', d.cc ? flag(d.cc) : '🌐');
  T('ip' + which + 'Addr', d.ip);
  T('ip' + which + 'Geo', [d.country, d.city].filter(Boolean).join(' · ') || 'نامشخص');
  T('ip' + which + 'Isp', d.isp || '—');
  if (which === 'Direct') T('ipDirectState', 'شناسایی شد');
}
async function refreshIp(alsoTunnel) {
  if (S.ipBusy) return;
  S.ipBusy = true; T('ipDirectState', 'در حال بررسی');
  try { const d = normIp(await NG.getIPInfo(false)); if (d) { S.ipDirect = d; paintIp('Direct', d); } else { T('ipDirectAddr', 'نامشخص'); T('ipDirectState', 'خطا'); } }
  catch (e) { T('ipDirectAddr', 'عدم دسترسی'); T('ipDirectState', 'خطا'); }
  if (alsoTunnel || (S.st && S.st.connected)) {
    try { const t = normIp(await NG.getIPInfo(true)); if (t) { S.ipTunnel = t; if (S.st.connected) paintIp('Tunnel', t); } } catch (e) {}
  }
  S.ipBusy = false;
}
function renderHome() { renderConn(); renderQuota(); }
function renderQuota() {
  const l = S.lic || {}, u = Number(l.used || 0), t = Number(l.total || 0);
  const p = t > 0 ? Math.min(100, Math.round(u / t * 100)) : 0;
  T('quotaUsed', fb(u)); T('quotaTotal', 'از ' + (t > 0 ? fb(t) : 'نامحدود')); T('quotaPercent', p + '%');
  bar($('quotaBar'), p);
  T('quotaExpire', l.expiresAt ? fdate(l.expiresAt) + (l.daysLeft != null ? ' (' + l.daysLeft + ' روز)' : '') : '♾ نامحدود');
  // منبع عدد مصرف: سرور، حافظهٔ محلی، یا آفلاین
  const srcEl = $('quotaSource');
  if (srcEl) {
    const src = l.offline || l.source === 'cache' ? 'آخرین مقدار ثبت‌شده — آفلاین' : (l.source === 'server' ? 'به‌روز از سرور' : '—');
    if (window.NGI18N) NGI18N.setText(srcEl, l.active ? src : '—'); else srcEl.textContent = l.active ? src : '';
  }
  T('statQuota', t > 0 ? fb(Math.max(0, t - u)) : '∞');
  // مصرف امروز این دستگاه از فایل محلی (همیشه در دسترس، حتی آفلاین)
  try {
    NG.usageToday().then(function (s) {
      if (!s) return;
      const tot = (Number(s.up) || 0) + (Number(s.down) || 0);
      T('quotaToday', fb(tot));
      T('statSession', fb(tot));
    }).catch(function () {});
  } catch (e) {}
  T('dashSrvCount', ((S.cfg && S.cfg.servers) || []).length);
  T('dashDays', l.daysLeft != null ? l.daysLeft : '∞');
  const gm = (S.cfg && S.cfg.gameMode) || {}, gi = gameInfo(gm.game);
  T('dashGame', gm.enabled ? (gi ? gi.n : 'فعال') : 'خاموش');
  const w = $('quotaWarn');
  if (w) {
    let m = '', bad = false;
    if (l.exhausted) { m = 'حجم تمام شده. برای ادامه خرید کنید.'; bad = true; }
    else if (t > 0 && p >= 90) m = 'بیش از ۹۰٪ حجم مصرف شده!';
    else if (l.daysLeft != null && l.daysLeft <= 3) m = 'فقط ' + l.daysLeft + ' روز باقی مانده!';
    if (window.NGI18N) NGI18N.setText(w, m || '—'); else w.textContent = m;
    w.hidden = !m; w.classList.toggle('bad', bad);
  }
  const ch = $('chipLicense');
  if (ch) {
    // اگر سریال هست ولی معتبر/متصل نیست، «مهمان» گمراه‌کننده است
    const lb = l.active ? (t > 0 ? fb(Math.max(0, t - u)) : 'فعال')
      : (l.networkError ? 'آفلاین' : (l.serial ? 'نیاز به فعال‌سازی' : 'مهمان'));
    ch.innerHTML = ic('key', 'ic14') + ' <span>' + E(lb) + '</span>';
    ch.className = 'chip ' + (!l.active ? 'warn' : (l.exhausted ? 'bad' : p >= 90 ? 'warn' : 'good'));
  }
  sweepUI();
}
/* پیام‌های سیستمی مرورگر (confirm/alert) هم باید با زبان برنامه باشند */
(function () {
  try {
    const nativeConfirm = window.confirm.bind(window);
    const nativeAlert = window.alert.bind(window);
    window.confirm = function (msg) { return nativeConfirm(L(msg)); };
    window.alert = function (msg) { return nativeAlert(L(msg)); };
  } catch (e) {}
})();

function sweepUI() { try { if (window.NGI18N && NGI18N.lang === 'en') NGI18N.sweep(document.body); } catch (e) {} }
function renderSpeed(r) {
  T('spDelay', r.delay != null ? r.delay + ' ms' : '—');
  T('spDown', r.download != null ? r.download + ' Mbps' : '—');
  T('spUp', r.upload != null ? r.upload + ' Mbps' : '—');
  const h = $('dashHint');
  if (h) h.textContent = r.download != null ? (r.download >= 20 ? 'کیفیت عالی برای استریم و بازی' : r.download >= 5 ? 'کیفیت مناسب' : 'سرعت پایین — سرور دیگری امتحان کنید') : 'سرور پاسخ نداد.';
  const c = $('chipPing');
  if (c && r.delay != null) { c.innerHTML = ic('ping', 'ic14') + ' <span>' + r.delay + ' ms</span>'; c.className = 'chip ' + (r.delay < 120 ? 'good' : r.delay < 300 ? 'warn' : 'bad'); }
  toast('تست سرعت انجام شد', 'success');
}
function spark(v) {
  const b = $('sparkBox'); if (!b) return;
  const a = b._v = b._v || []; a.push(Number(v) || 0); if (a.length > 28) a.shift();
  const m = Math.max.apply(null, [1].concat(a));
  b.innerHTML = a.map(function (x) { return '<i style="height:' + Math.max(4, x / m * 100) + '%"></i>'; }).join('');
}

/* ---------- games ---------- */
function allGames() {
  const out = {};
  Object.keys(BUILTIN_GAMES).forEach(function (k) { out[k] = { n: BUILTIN_GAMES[k].n, e: BUILTIN_GAMES[k].e, servers: BUILTIN_GAMES[k].servers.slice(), builtin: true }; });
  ((S.cfg && S.cfg.customGames) || []).forEach(function (g) { if (!g || !g.id) return; out[g.id] = { n: g.name || g.id, e: g.emoji || '🎯', servers: (g.servers || []).slice(), builtin: false }; });
  const gs = (S.cfg && S.cfg.gameServers) || {};
  Object.keys(gs).forEach(function (k) { if (out[k] && Array.isArray(gs[k])) out[k].servers = out[k].servers.concat(gs[k]); });
  return out;
}
function gameInfo(k) { const g = allGames(); return g[k] || null; }

/* ---------- servers ---------- */
/* ==================== گروه‌های سرور ==================== */
function srvGroups() { const a = (S.cfg && S.cfg.serverGroups) || []; return Array.isArray(a) ? a.filter(function (g) { return g && g.id; }) : []; }
function groupById(id) { return srvGroups().find(function (g) { return String(g.id) === String(id); }) || null; }
function groupLabel(s) {
  const g = groupById(s && s.groupId);
  if (g) return g.name || 'گروه';
  return String((s && s.group) || '');
}
function groupCounts() {
  const m = {};
  ((S.cfg && S.cfg.servers) || []).forEach(function (s) {
    const k = s && s.groupId ? String(s.groupId) : '';
    m[k] = (m[k] || 0) + 1;
  });
  return m;
}
async function setGroupCollapsed(id, on) {
  const map = Object.assign({}, (S.cfg && S.cfg.groupCollapsed) || {});
  if (on) map[id] = 1; else delete map[id];
  S.cfg = await saveCfg({ groupCollapsed: map }, true);
  renderServers();
}
async function moveServersToGroup(ids, gid) {
  const c = S.cfg || await loadCfg();
  const set = ids.map(String);
  (c.servers || []).forEach(function (s) { if (set.indexOf(String(s.id)) >= 0) { if (gid) s.groupId = gid; else delete s.groupId; } });
  await saveCfg({ servers: c.servers }, true);
  renderServers();
}
async function createGroup(name) {
  name = String(name || '').trim();
  if (!name) return null;
  const list = srvGroups().slice();
  const g = { id: 'g' + Date.now().toString(36), name: name, order: list.length };
  list.push(g);
  S.cfg = await saveCfg({ serverGroups: list }, true);
  return g;
}
async function renameGroup(id, name) {
  name = String(name || '').trim(); if (!name) return;
  const list = srvGroups().map(function (g) { return String(g.id) === String(id) ? Object.assign({}, g, { name: name }) : g; });
  S.cfg = await saveCfg({ serverGroups: list }, true);
  renderServers();
}
async function deleteGroup(id) {
  const list = srvGroups().filter(function (g) { return String(g.id) !== String(id); });
  const c = S.cfg || await loadCfg();
  (c.servers || []).forEach(function (s) { if (String(s.groupId) === String(id)) delete s.groupId; });
  const flt = V('serverGroupFilter'); if (flt === String(id)) SV('serverGroupFilter', '');
  S.cfg = await saveCfg({ serverGroups: list, servers: c.servers, groupCollapsed: Object.assign({}, (c.groupCollapsed || {})) }, true);
  renderServers();
}

function sortedSrv() {
  let l = ((S.cfg && S.cfg.servers) || []).filter(function (s) { return s && typeof s === 'object'; });
  const q = String(V('serverSearch') || '').trim().toLowerCase();
  if (q) l = l.filter(function (s) { return [s.name, s.address, s.group, s.country, s.type].map(function (x) { return String(x == null ? '' : x); }).join(' ').toLowerCase().indexOf(q) >= 0; });
  const gf = V('serverGroupFilter');
  if (gf === '__none') l = l.filter(function (s) { return !s.subId; });
  else if (gf === '__nogroup') l = l.filter(function (s) { return !s.groupId; });
  else if (gf) l = l.filter(function (s) { return String(s.groupId || '') === gf || String(s.subId || '') === gf; });
  const m = V('serverSort');
  const pOf = function (s) { const h = S.ping[s.id]; return (h && h.last != null) ? h.last : 9e9; };
  const sOf = function (s) { const r = S.spd[s.id]; return (r && r.download != null) ? r.download : -1; };
  try {
    if (m === 'ping') l.sort(function (a, b) { return pOf(a) - pOf(b); });
    else if (m === 'speed') l.sort(function (a, b) { return sOf(b) - sOf(a); });
    else if (m === 'name') l.sort(function (a, b) { return String(a.name || '').localeCompare(String(b.name || ''), 'fa'); });
    else l.sort(function (a, b) { return (b.favorite ? 1 : 0) - (a.favorite ? 1 : 0); });
  } catch (e) {}
  return l;
}
function fillGroupFilter() {
  const sel = $('serverGroupFilter'); if (!sel) return;
  const cur = V('serverGroupFilter');
  const gs = srvGroups(), cnt = groupCounts();
  let h = '<option value="">همه گروه‌ها</option>';
  gs.forEach(function (g) { h += '<option value="' + E(g.id) + '">' + E(g.name || 'گروه') + ' (' + (cnt[String(g.id)] || 0) + ')</option>'; });
  h += '<option value="__nogroup">بدون گروه (' + (cnt[''] || 0) + ')</option>';
  h += '<option value="__none">دستی (بدون اشتراک)</option>';
  ((S.cfg && S.cfg.subscriptions) || []).forEach(function (s) { h += '<option value="' + E(s.id) + '">' + E(s.name || s.id) + '</option>'; });
  sel.innerHTML = h; SV('serverGroupFilter', cur);
}

/** نوار چیپ‌های گروه: ساخت/تغییر نام/حذف */
function renderGroupChips() {
  const box = $('srvGroupChips'); if (!box) return;
  const gs = srvGroups(), cnt = groupCounts();
  const cur = V('serverGroupFilter');
  let h = '<button type="button" class="gchip' + (!cur ? ' on' : '') + '" data-gfilter="">همه<span>' + ((S.cfg && S.cfg.servers) || []).length + '</span></button>';
  gs.forEach(function (g) {
    const n = cnt[String(g.id)] || 0;
    h += '<span class="gchip-wrap"><button type="button" class="gchip' + (cur === String(g.id) ? ' on' : '') + '" data-gfilter="' + E(g.id) + '">' + E(g.name || 'گروه') + '<span>' + n + '</span></button>' +
      '<button type="button" class="gchip-more" data-gmenu="' + E(g.id) + '" title="تنظیمات گروه">⋯</button></span>';
  });
  const un = cnt[''] || 0;
  if (un) h += '<button type="button" class="gchip muted' + (cur === '__nogroup' ? ' on' : '') + '" data-gfilter="__nogroup">بدون گروه<span>' + un + '</span></button>';
  box.innerHTML = h;
}

/** منوی گروه: تغییر نام، حذف، انتقال همهٔ اعضا */
function groupMenu(id) {
  const g = groupById(id); if (!g) return;
  const n = groupCounts()[String(id)] || 0;
  const h = '<div class="group-menu"><button type="button" class="mini-btn" data-act="grp-rename" data-id="' + E(id) + '">' + ic('edit', 'ic14') + ' تغییر نام</button>' +
    '<button type="button" class="mini-btn" data-act="grp-show" data-id="' + E(id) + '">' + ic('filter', 'ic14') + ' فقط همین گروه (' + n + ')</button>' +
    '<button type="button" class="mini-btn danger" data-act="grp-del" data-id="' + E(id) + '">' + ic('trash', 'ic14') + ' حذف گروه (سرورها می‌مانند)</button></div>';
  openGroupMenuDrawer('گروه «' + E(g.name || '') + '»', h);
}
function openGroupMenuDrawer(title, html) {
  const box = $('groupPickList');
  if (!box) return;
  $('groupPickTitle').innerHTML = title;
  box.innerHTML = html;
  bindGroupMenu();
  om('groupModal');
}
function bindGroupMenu() {
  const box = $('groupPickList'); if (!box) return;
  box.querySelectorAll('[data-act]').forEach(function (b) {
    b.addEventListener('click', function () {
      const a = b.getAttribute('data-act'), id = b.getAttribute('data-id');
      cm('groupModal');
      if (a === 'grp-rename') { const g = groupById(id); askDlg({ title: 'تغییر نام گروه', label: 'نام تازه', value: g ? g.name : '' }).then(function (n) { if (n) renameGroup(id, n); }); }
      else if (a === 'grp-del') {
        if (confirm('گروه حذف شود؟ سرورهای داخلش حذف نمی‌شوند، فقط بدون گروه می‌مانند.')) deleteGroup(id);
      } else if (a === 'grp-show') { SV('serverGroupFilter', id); renderServers(); }
    });
  });
}

/** انتخاب گروه برای یک یا چند سرور */
function openGroupPicker(ids) {
  const list = (ids || []).map(String);
  S._pickIds = list;
  const gs = srvGroups(), cnt = groupCounts();
  const two = list.length > 1;
  let h = '<button type="button" class="gpick" data-gid=""><b>بدون گروه</b><span>سرور از گروه فعلی خارج می‌شود</span></button>';
  gs.forEach(function (g) {
    h += '<button type="button" class="gpick" data-gid="' + E(g.id) + '"><b>' + E(g.name || 'گروه') + '</b><span>' + (cnt[String(g.id)] || 0) + ' سرور</span></button>';
  });
  openGroupMenuDrawer((two ? list.length + ' سرور' : 'یک سرور') + ' را به کدام گروه منتقل کنم؟', h);
  const box = $('groupPickList');
  box.querySelectorAll('[data-gid]').forEach(function (b) {
    b.addEventListener('click', function () {
      cm('groupModal');
      moveServersToGroup(list, b.getAttribute('data-gid') || '').then(function () { toast('گروه عوض شد', 'success'); });
    });
  });
}
function srvRowHtml(s, i) {
  const sid = String(s.id == null ? 'idx' + i : s.id);
  const act = String((S.cfg && S.cfg.activeServerId) || ''), cloudId = brand().cloudId;
  const h = S.ping[s.id] || {}, p = (h.last != null ? h.last : null), sp = S.spd[s.id];
  const hi = Array.isArray(h.hist) ? h.hist : [], mx = Math.max.apply(null, [1].concat(hi));
  const sk = hi.length ? '<div class="srv-spark">' + hi.slice(-16).map(function (x) { return '<i style="height:' + Math.max(8, (Number(x) || 0) / mx * 100) + '%"></i>'; }).join('') + '</div>' : '';
  const gl = groupLabel(s);
  return '<div class="srv' + (act === sid ? ' active' : '') + '">' +
    '<div class="srv-flag">' + flag(s.country) + '</div>' +
    '<div class="srv-main"><div class="srv-name">' + (s.favorite ? '<span class="star">' + ic('star') + '</span>' : '') + E(s.name || s.address || 'سرور') +
    (act === sid ? ' <span class="tag ok">' + 'فعال' + '</span>' : '') +
    (String(s.subId || '') === cloudId ? ' <span class="tag cloud">تحریم‌شکن</span>' : '') + '</div>' +
    '<div class="srv-sub"><span>' + E(s.type || '?') + '</span><span>•</span><span dir="ltr">' + E(s.address || '—') + ':' + E(s.port || '—') + '</span>' +
    (gl ? '<span>•</span><span>' + E(gl) + '</span>' : '') + '</div></div>' + sk +
    '<div class="srv-metrics"><span class="metric ' + (p != null ? lc(p) : '') + '">' + (p != null ? p + ' ms' : '— ms') + '</span>' +
    (sp && sp.download != null ? '<span class="metric ok">' + sp.download + ' Mb</span>' : '') + '</div>' +
    '<div class="srv-actions">' +
    '<button class="mini-btn" data-a="connect" data-id="' + E(sid) + '">' + ic('play') + ' اتصال</button>' +
    '<button class="mini-btn" data-a="ping" data-id="' + E(sid) + '" title="پینگ">' + ic('ping') + '</button>' +
    '<button class="mini-btn" data-a="speed" data-id="' + E(sid) + '" title="تست سرعت">' + ic('gauge') + '</button>' +
    '<button class="mini-btn" data-a="group" data-id="' + E(sid) + '" title="انتقال به گروه">' + ic('folder') + '</button>' +
    '<button class="mini-btn" data-a="fav" data-id="' + E(sid) + '" title="علاقه‌مندی">' + ic('star') + '</button>' +
    '<button class="mini-btn" data-a="copy" data-id="' + E(sid) + '" title="کپی لینک">' + ic('copy') + '</button>' +
    '<button class="mini-btn" data-a="edit" data-id="' + E(sid) + '" title="ویرایش">' + ic('edit') + '</button>' +
    '<button class="mini-btn" data-a="del" data-id="' + E(sid) + '" title="حذف">' + ic('trash') + '</button>' +
    '</div></div>';
}
function renderServers() {
  const box = $('serverList'); if (!box) return;
  fillGroupFilter();
  renderGroupChips();
  const all = (S.cfg && S.cfg.servers) || [];
  T('navServerCount', all.length);
  const l = sortedSrv();
  if (!l.length) {
    box.innerHTML = '<div class="empty">' + (all.length
      ? (V('serverSearch') ? 'هیچ سروری با این جستجو مطابقت ندارد.' : 'در این گروه سروری نیست.')
      : 'سروری نیست. لینک اضافه کن یا از «اشتراک‌ها» دریافت کن.') + '</div>';
    sweepUI();
    return;
  }
  const gf = V('serverGroupFilter'), q = String(V('serverSearch') || '').trim();
  const flat = !!(gf || q);
  const rows = []; let errs = 0;

  if (flat) {
    for (let i = 0; i < l.length; i++) { try { rows.push(srvRowHtml(l[i], i)); } catch (e) { errs++; } }
  } else {
    // بخش‌بندی: گروه‌های کاربر، بعد گروه‌های اشتراک، آخر بدون گروه
    const collapsed = (S.cfg && S.cfg.groupCollapsed) || {};
    const gs = srvGroups();
    const buckets = [];
    const seen = {};
    gs.forEach(function (g) {
      const list = l.filter(function (s) { return String(s.groupId || '') === String(g.id); });
      buckets.push({ key: 'g:' + g.id, gid: g.id, name: g.name || 'گروه', list: list, user: true });
      seen['g:' + g.id] = 1;
    });
    const subNames = [];
    l.forEach(function (s) {
      if (s.groupId) return;
      const nm = String(s.group || '').trim();
      if (nm && subNames.indexOf(nm) < 0) subNames.push(nm);
    });
    subNames.forEach(function (nm) {
      buckets.push({ key: 's:' + nm, name: nm, list: l.filter(function (s) { return !s.groupId && String(s.group || '').trim() === nm; }), user: false });
    });
    const none = l.filter(function (s) { return !s.groupId && !String(s.group || '').trim(); });
    if (none.length) buckets.push({ key: 'none', name: 'بدون گروه', list: none, user: false });
    buckets.forEach(function (b) {
      if (!b.list.length && b.user) { /* گروه خالی را نشان بده تا قابل مدیریت باشد */ }
      const isCol = !!collapsed[b.key];
      let hh = '<div class="grp-head' + (isCol ? ' folded' : '') + '" data-gkey="' + E(b.key) + '">' +
        '<span class="grp-caret">' + ic('chev', 'ic14') + '</span>' +
        '<b>' + E(b.name) + '</b><span class="tag">' + b.list.length + '</span>';
      if (b.user) hh += '<button type="button" class="mini-btn grp-more" data-gmenu="' + E(b.gid) + '">⋯</button>';
      hh += '</div>';
      rows.push('<div class="grp-sec">' + hh);
      if (!isCol) {
        rows.push('<div class="grp-body">' + (b.list.length ? b.list.map(function (s, i) { try { return srvRowHtml(s, i); } catch (e) { errs++; return ''; } }).join('') : '<div class="empty-mini">این گروه خالی است — با دکمهٔ پوشه روی هر سرور، آن را به این گروه منتقل کن.</div>') + '</div>');
      }
      rows.push('</div>');
    });
  }
  box.innerHTML = rows.join('') + (errs ? '<div class="empty-mini">' + errs + ' ردیف ناقص بود.</div>' : '');
  box.querySelectorAll('[data-a]').forEach(function (b) { b.addEventListener('click', function () { srvAct(b.dataset.a, b.dataset.id); }); });
  box.querySelectorAll('[data-gkey]').forEach(function (h) {
    h.addEventListener('click', function (e) {
      if (e.target.closest('[data-gmenu]')) return;
      const k = h.getAttribute('data-gkey');
      const was = !!((S.cfg && S.cfg.groupCollapsed) || {})[k];
      setGroupCollapsed(k, !was);
    });
  });
  box.querySelectorAll('[data-gmenu]').forEach(function (b) {
    b.addEventListener('click', function (e) { e.stopPropagation(); groupMenu(b.dataset.gmenu); });
  });
  sweepUI();
}
function findSrv(id) { return ((S.cfg && S.cfg.servers) || []).find(function (x) { return String(x.id) === String(id); }); }
async function srvAct(a, id) {
  const c = S.cfg || await loadCfg(), s = findSrv(id);
  if (!s) { toast('سرور یافت نشد.', 'error'); return; }
  if (a === 'connect') {
    await saveCfg({ activeServerId: s.id }, true); S.busy = true; renderConn();
    try { await NG.connect(s); toast('متصل شدی', 'success'); setTimeout(function () { refreshIp(true); }, 1800); }
    catch (e) { toast(e.message, 'error'); }
    finally { S.busy = false; await poll(); renderServers(); }
  } else if (a === 'ping') {
    const ms = await G(function () { return NG.pingServer(s); });
    const h = S.ping[s.id] = S.ping[s.id] || { hist: [] };
    h.last = ms; if (ms != null) { h.hist.push(ms); if (h.hist.length > 20) h.hist.shift(); }
    renderServers();
  } else if (a === 'speed') {
    toast('تست سرعت…', 'info');
    const r = await G(function () { return NG.speedTestServer(s); });
    if (r) { S.spd[s.id] = r; renderServers(); toast('دانلود: ' + (r.download == null ? '—' : r.download) + ' Mbps', 'success'); }
  } else if (a === 'fav') { s.favorite = !s.favorite; await saveCfg({ servers: c.servers }, true); renderServers(); }
  else if (a === 'copy') { if (s.raw) cp(s.raw, 'لینک سرور کپی شد'); else toast('لینک خام موجود نیست', 'warn'); }
  else if (a === 'edit') openEdit(s);
  else if (a === 'group') openGroupPicker([s.id]);
  else if (a === 'del') {
    if (!confirm('سرور «' + (s.name || s.address) + '» حذف شود؟')) return;
    c.servers = c.servers.filter(function (x) { return String(x.id) !== String(s.id); });
    if (String(c.activeServerId) === String(s.id)) c.activeServerId = (c.servers[0] && c.servers[0].id) || null;
    await saveCfg({ servers: c.servers, activeServerId: c.activeServerId }, true);
    renderServers(); toast('حذف شد', 'info');
  }
}
const EMAP = { edName: 'name', edCountry: 'country', edGroup: 'group', edAddress: 'address', edType: 'type', edUuid: 'uuid', edNetwork: 'network', edSecurity: 'security', edSni: 'sni', edHost: 'host', edPath: 'path', edFp: 'fp', edFlow: 'flow', edAlpn: 'alpn', edPbk: 'pbk', edSid: 'sid', edSpx: 'spx', edMethod: 'method' };
function fillEditGroups(cur) {
  const sel = $('edGroupSel'); if (!sel) return;
  let h = '<option value="">بدون گروه</option>';
  srvGroups().forEach(function (g) { h += '<option value="' + E(g.id) + '">' + E(g.name || 'گروه') + '</option>'; });
  h += '<option value="__new">+ گروه جدید…</option>';
  sel.innerHTML = h;
  SV('edGroupSel', cur || '');
  if (!sel._grp) {
    sel._grp = 1;
    sel.addEventListener('change', function () {
      if (sel.value !== '__new') return;
      askDlg({ title: 'گروه تازه', label: 'نام گروه', ok: 'ساخت' }).then(function (n) {
        if (!n) { SV('edGroupSel', (findSrv(S.eid) || {}).groupId || ''); return; }
        createGroup(n).then(function (g) { fillEditGroups(g ? g.id : ''); });
      });
    });
  }
}
function openEdit(s) { S.eid = s.id; Object.keys(EMAP).forEach(function (k) { SV(k, s[EMAP[k]]); }); SV('edPort', s.port); SV('edAlterId', s.alterId); SC('edInsecure', s.allowInsecure); SC('edFavorite', s.favorite); fillEditGroups(s.groupId || ''); om('serverModal'); }

/* ---------- subscriptions ---------- */
async function addSubFlow(testOnly) {
  const url = V('subUrl').trim(), out = $('subAddResult');
  if (!url) { toast('آدرس اشتراک لازم است.', 'warn'); return; }
  if (out) out.textContent = 'در حال دریافت…';
  let info = null;
  try { info = await NG.subInfo(url); } catch (e) { if (out) out.textContent = 'خطا: ' + e.message; toast('دریافت ناموفق: ' + e.message, 'error'); return; }
  const count = (info && (info.count != null ? info.count : (info.links || []).length)) || 0;
  if (testOnly) { if (out) out.textContent = 'لینک سالم — ' + count + ' سرور' + (info.title ? ' · ' + info.title : ''); toast('لینک سالم (' + count + ' سرور)', 'success'); return; }
  const c = S.cfg || await loadCfg(), id = 'sub-' + Date.now().toString(36);
  const subs = (c.subscriptions || []).slice();
  subs.push({ id: id, name: V('subName').trim() || (info && info.title) || 'اشتراک', url: url, auto: true, intervalHours: parseInt(V('subInterval')) || 12, lastUpdate: 0, count: count, info: (info && info.info) || {} });
  await saveCfg({ subscriptions: subs }, true);
  SV('subUrl', ''); SV('subName', '');
  try { const r = await NG.updateSub(id); if (out) out.textContent = ((r && r.count) || count) + ' سرور اضافه شد'; toast('اشتراک اضافه شد', 'success'); }
  catch (e) { if (out) out.textContent = 'ذخیره شد ولی دریافت سرور ناموفق: ' + e.message; }
  await loadCfg(); renderSubs(); renderServers();
}
async function cloudSync() {
  if (!(S.lic && S.lic.serial)) { toast('اول سریال را در «اشتراک‌ها» وارد کن.', 'warn'); go('subs'); return; }
  toast('همگام‌سازی با سرور…', 'info');
  const r = await G(function () { return NG.cloudSync(); });
  if (r) { await loadCfg(); renderSubs(); renderServers(); toast((r.count || 0) + ' سرور دریافت شد', 'success'); }
  await refreshLic(true);
}
function renderSubs() {
  const c = S.cfg || {}, l = S.lic || {};
  const tag = $('serialTag');
  if (tag) { tag.textContent = l.active ? (l.type === 'free' ? 'رایگان' : l.type === 'permanent' ? 'دائمی' : 'فعال') : 'مهمان'; tag.className = 'tag ' + (l.active ? 'ok' : 'warn'); }
  const si = $('serialInfo');
  if (si) si.innerHTML = l.serial
    ? '<div class="kv"><div><span>سریال</span><code>' + E(l.serial) + '</code></div><div><span>حجم باقی‌مانده</span><b>' + (Number(l.total) > 0 ? fb(Math.max(0, l.total - l.used)) : '∞') + '</b></div><div><span>انقضا</span><b>' + (l.expiresAt ? fdate(l.expiresAt) : '♾') + '</b></div></div>'
    : '<div class="empty-mini">سریالی وارد نشده — برنامه بدون سریال هم کار می‌کند.</div>';
  const cloudId = brand().cloudId;
  const cl = (c.subscriptions || []).find(function (s) { return s.id === cloudId || s.cloud; });
  const ct = $('cloudTag');
  if (ct) { ct.textContent = cl ? 'فعال' : (l.serial ? 'همگام نشده' : 'نیاز به سریال'); ct.className = 'tag ' + (cl ? 'ok' : 'warn'); }
  NG.licenseSubUrl().then(function (u) { T('cloudUrl', u || '—'); }).catch(function () { T('cloudUrl', '—'); });
  T('cloudLast', cl && cl.lastUpdate ? ftime(cl.lastUpdate) : '—');
  T('cloudCount', cl ? cl.count : '—');
  const box = $('subList'); if (!box) return;
  const list = (c.subscriptions || []).filter(function (s) { return s.id !== cloudId && !s.cloud; });
  if (!list.length) { box.innerHTML = '<div class="empty">اشتراک شخصی ندارید.</div>'; return; }
  box.innerHTML = list.map(function (s) {
    const i = s.info || {}, u = (i.upload || 0) + (i.download || 0), t = i.total || 0, p = t > 0 ? Math.round(u / t * 100) : 0;
    const cnt = ((c.servers || []).filter(function (x) { return x.subId === s.id; })).length;
    return '<div class="sub"><div class="sub-main"><div class="srv-name">' + E(s.name || 'اشتراک') + ' <span class="tag info">' + cnt + ' سرور</span></div>' +
      '<div class="srv-sub"><span dir="ltr" class="wrap">' + E(s.url) + '</span></div>' +
      '<div class="srv-sub"><span>' + (s.lastUpdate ? ftime(s.lastUpdate) : 'بروز نشده') + '</span>' +
      (t ? '<span>•</span><span>' + fb(u) + ' / ' + fb(t) + '</span>' : '') + (i.expire ? '<span>•</span><span>' + fdate(i.expire * 1000) + '</span>' : '') + '</div>' +
      (t ? '<div class="progress sub-bar"><i style="width:' + p + '%"></i></div>' : '') + '</div>' +
      '<div class="srv-actions">' +
      '<button class="mini-btn" data-s="upd" data-id="' + E(s.id) + '">' + ic('refresh') + ' بروز</button>' +
      '<button class="mini-btn" data-s="show" data-id="' + E(s.id) + '">' + ic('eye') + ' سرورها</button>' +
      '<button class="mini-btn" data-s="copy" data-id="' + E(s.id) + '">' + ic('copy') + '</button>' +
      '<button class="mini-btn" data-s="del" data-id="' + E(s.id) + '">' + ic('trash') + '</button></div></div>';
  }).join('');
  box.querySelectorAll('[data-s]').forEach(function (b) {
    b.addEventListener('click', async function () {
      const id = b.dataset.id, act = b.dataset.s, cc = S.cfg || await loadCfg();
      const sub = (cc.subscriptions || []).find(function (x) { return x.id === id; }); if (!sub) return;
      if (act === 'upd') { await G(function () { return NG.updateSub(id); }, 'بروزرسانی شد'); await loadCfg(); renderSubs(); renderServers(); }
      else if (act === 'show') { go('servers'); SV('serverGroupFilter', id); renderServers(); }
      else if (act === 'copy') cp(sub.url, 'لینک اشتراک کپی شد');
      else if (act === 'del') {
        if (!confirm('اشتراک و سرورهایش حذف شود؟')) return;
        cc.subscriptions = cc.subscriptions.filter(function (x) { return x.id !== id; });
        cc.servers = (cc.servers || []).filter(function (x) { return x.subId !== id; });
        await saveCfg({ subscriptions: cc.subscriptions, servers: cc.servers }, true);
        renderSubs(); renderServers(); toast('حذف شد', 'info');
      }
    });
  });
  sweepUI();
}
function fmtSerial(raw) {
  let v = String(raw || '').toUpperCase().replace(/[^A-Z0-9]/g, '');
  if (v.indexOf('NG') === 0) v = v.slice(2);
  v = v.slice(0, 12);
  const p = v.match(/.{1,4}/g) || [];
  return 'NG' + (p.length ? '-' + p.join('-') : (raw ? '-' : ''));
}
async function activateSerial(inputId, msgId) {
  const raw = V(inputId).trim().toUpperCase(), msg = $(msgId);
  if (!/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/.test(raw)) {
    if (msg) { msg.textContent = 'فرمت درست: NG-A1B2-C3D4-E5F6'; msg.className = 'serial-msg err'; }
    toast('فرمت سریال درست نیست.', 'error'); return;
  }
  if (msg) { msg.textContent = 'در حال اعتبارسنجی…'; msg.className = 'serial-msg info'; }
  try {
    const r = await NG.licenseActivate(raw);
    if (!r || r.ok === false) {
      const why = (r && r.error) || 'فعال‌سازی ناموفق بود.';
      if (msg) { msg.textContent = why; msg.className = 'serial-msg err'; }
      toast(why, 'error');
      // اگر مشکل شبکه بود، تست اتصال را پیشنهاد بده
      if (/ارتباط|قابل دسترس|پاسخ نداد|زمان/.test(why)) {
        const nc = await (NG.netCheck ? NG.netCheck() : null);
        if (nc && nc.summary && msg) msg.textContent = why + ' — ' + nc.summary;
      }
      return;
    }
    if (msg) { msg.textContent = 'فعال شد — سرورها دریافت شدند'; msg.className = 'serial-msg ok'; }
    toast('سریال فعال شد', 'success'); SV(inputId, '');
    await loadCfg(); await refreshLic(true); renderSubs(); renderServers();
  } catch (e) {
    const why = (e && e.message) || 'فعال‌سازی ناموفق بود.';
    if (msg) { msg.textContent = why; msg.className = 'serial-msg err'; }
    toast(why, 'error');
  }
}
async function refreshLic(force) {
  try { S.lic = await NG.licenseStatus(!!force); } catch (e) { S.lic = { active: false, reason: 'خطا در بررسی' }; }
  renderQuota();
  if (S.page === 'license') renderLic();
  if (S.page === 'subs') renderSubs();
  return S.lic;
}

/* ---------- DNS ---------- */
var DNSV = { cat: '', q: '', healthy: false, sort: false };
const DCAT = { gaming: { l: 'گیمینگ', i: 'game', o: 1 }, sanction: { l: 'ضدتحریم', i: 'shield', o: 2 }, isp: { l: 'اپراتور', i: 'ping', o: 3 }, public: { l: 'عمومی', i: 'globe', o: 4 }, secure: { l: 'امن', i: 'lock', o: 5 }, family: { l: 'خانوادگی', i: 'user', o: 6 } };
function jit(a) { if (a.length < 2) return 0; let s = 0; for (let i = 1; i < a.length; i++) s += Math.abs(a[i] - a[i - 1]); return Math.round(s / (a.length - 1)); }
function dsc(r) { if (!r || r.latency == null) return 9999; return Math.round(r.latency + (r.jitter || 0) * 2.5 + (r.loss || 0) * 40); }
function renderDnsPage() {
  const c = S.cfg || {}, d = c.dns || {};
  loadDnsCache();
  const now = $('dnsNow'), nm = $('dnsNowName'), cur = $('dnsCurrent');
  if (now) now.textContent = d.primary ? d.primary + (d.secondary ? ' · ' + d.secondary : '') : 'خودکار (شبکه)';
  if (nm) nm.textContent = d.primary ? (d.name || '') : 'از سرور اینترنت دریافت می‌شود';
  const hb = $('dnsHealth');
  if (hb) {
    const curP = (c.dnsProviders || []).concat(c.dnsOwn || []).filter(function (p) { return d.primary && String(p.primary) === String(d.primary); })[0];
    const r = curP ? S.dns[curP.id] : null;
    if (r && r.latency != null) { hb.textContent = r.latency + ' ms'; hb.className = 'tag ' + (['good','ok'].indexOf(lc(r.latency)) >= 0 ? 'ok' : lc(r.latency) === 'warn' ? 'warn' : 'bad'); }
    else if (r && r.latency == null) { hb.textContent = 'پاسخ نداد'; hb.className = 'tag bad'; }
    else { hb.textContent = d.primary ? 'تنظیم‌شده' : 'خودکار'; hb.className = 'tag info'; }
  }
  if (cur) cur.textContent = 'DNS فعلی: ' + (d.primary ? d.primary + (d.secondary ? ' / ' + d.secondary : '') + ' — ' + (d.name || '') : 'پیش‌فرض شبکه');
  SV('dnsP1', d.primary || ''); SV('dnsP2', d.secondary || '');
  NG.getAdapters().then(function (l) {
    const s = $('adapterSelect'); if (!s) return;
    const sel = c.selectedAdapter || '';
    s.innerHTML = '<option value="">همه کارت‌های فعال</option>' + (l || []).map(function (a) { return '<option value="' + E(a.Name) + '"' + (a.Name === sel ? ' selected' : '') + '>' + E(a.Name) + '</option>'; }).join('');
  }).catch(function () {});
  renderDnsCats();
  renderDnsGroups();
  sweepUI();
}
/** چیپ دسته‌ها با تعداد */
function renderDnsCats() {
  const box = $('dnsCats'); if (!box) return;
  const ps = allDnsProviders();
  const cnt = {};
  ps.forEach(function (p) { const k = p.category || 'public'; cnt[k] = (cnt[k] || 0) + 1; });
  const keys = Object.keys(DCAT).sort(function (a, b) { return (DCAT[a].o || 9) - (DCAT[b].o || 9); });
  let h = '<button type="button" class="dchip' + (!DNSV.cat ? ' on' : '') + '" data-dcat="">همه<span>' + ps.length + '</span></button>';
  keys.forEach(function (k) {
    if (!cnt[k]) return;
    h += '<button type="button" class="dchip' + (DNSV.cat === k ? ' on' : '') + '" data-dcat="' + k + '">' + E(DCAT[k].l) + '<span>' + cnt[k] + '</span></button>';
  });
  box.innerHTML = h;
  if (!box._b) {
    box._b = 1;
    box.addEventListener('click', function (e) {
      const b = e.target.closest('[data-dcat]'); if (!b) return;
      DNSV.cat = b.getAttribute('data-dcat') || '';
      renderDnsCats(); renderDnsGroups();
    });
  }
}function dnsRow(p, r, rank, ranked) {
  const lat = r && r.latency, cl = lc(lat), best = ranked && rank === 1 && lat != null;
  const pinned = !!(S.cfg && (S.cfg.dnsPinned || []).indexOf(p.id) >= 0);
  const own = String(p.id || '').indexOf('own-') === 0;
  const d = (S.cfg && S.cfg.dns) || {};
  const isCur = d.primary && String(d.primary) === String(p.primary);
  const score = r ? dsc(r) : null;
  const tipApply = TL('این DNS را روی سیستم اعمال می‌کند');
  const tipTest = TL('سرعت و پایداری این DNS را اندازه می‌گیرد');
  const tipPin = TL(pinned ? 'از نشان‌دار خارج می‌کند' : 'بالای فهرست نشان‌دار می‌کند');
  const tipCopy = TL('آدرس‌های این DNS را کپی می‌کند');
  const tipDel = TL('این DNS اختصاصی را از فهرست حذف می‌کند');
  return '<div class="dns-row' + (best ? ' best' : '') + (pinned ? ' pinned' : '') + (isCur ? ' cur' : '') + '">' +
    '<div class="dns-rank">' + (isCur ? ic('check', 'ic14') : rank) + '</div>' +
    '<div class="dns-info">' +
      '<div class="dns-name">' + E(TL(p.name)) + (p.tag ? ' <span class="tag">' + E(TL(p.tag)) + '</span>' : '') +
        (best ? ' <span class="tag ok">' + TL('بهترین') + '</span>' : '') + (isCur ? ' <span class="tag in">' + TL('فعال') + '</span>' : '') + (pinned ? ' <span class="tag in">★</span>' : '') + '</div>' +
      '<div class="dns-ips" dir="ltr">' + E(p.primary) + (p.secondary ? ' · ' + E(p.secondary) : '') + '</div>' +
    '</div>' +
    '<div class="dns-lat">' +
      '<div class="lat-bar lat-' + cl + '"><i style="width:' + lp(lat) + '%"></i></div>' +
      '<span class="lat-val lat-' + cl + '">' + (lat != null ? lat + ' ms' : (r ? TL('ناموفق') : '—')) + '</span>' +
      (r && score != null ? '<span class="dns-score">' + TL('امتیاز ') + score + '</span>' : '') +
    '</div>' +
    '<div class="dns-actions">' +
      '<button class="mini-btn act-apply" data-d="use" data-id="' + E(p.id) + '" title="' + tipApply + '">' + ic('check') + '<span>' + TL('اعمال') + '</span></button>' +
      '<button class="mini-btn icon" data-d="test" data-id="' + E(p.id) + '" title="' + tipTest + '">' + ic('ping') + '</button>' +
      '<button class="mini-btn icon' + (pinned ? ' on' : '') + '" data-d="pin" data-id="' + E(p.id) + '" title="' + tipPin + '">' + ic('star') + '</button>' +
      '<button class="mini-btn icon" data-d="copy" data-id="' + E(p.id) + '" title="' + tipCopy + '">' + ic('copy') + '</button>' +
      (own ? '<button class="mini-btn icon danger" data-d="del" data-id="' + E(p.id) + '" title="' + tipDel + '">' + ic('trash') + '</button>' : '') +
    '</div></div>';
}
function renderDnsGroups() {
  const box = $('dnsGroups'); if (!box) return;
  const ps = allDnsProviders(), gr = {};
  const pinned = (S.cfg && S.cfg.dnsPinned) || [];
  const q = String(DNSV.q || '').trim().toLowerCase();
  let shown = 0;
  ps.forEach(function (p) {
    const c = p.category || 'public';
    if (DNSV.cat && c !== DNSV.cat) return;
    if (q && (String(p.name) + ' ' + String(p.primary) + ' ' + String(p.secondary)).toLowerCase().indexOf(q) < 0) return;
    const r = S.dns[p.id];
    if (DNSV.healthy && r && r.latency == null) return;
    (gr[c] = gr[c] || []).push(p); shown++;
  });
  const cntEl = $('dnsCount'); if (cntEl) cntEl.textContent = String(shown);
  const ks = Object.keys(gr).sort(function (a, b) { return ((DCAT[a] && DCAT[a].o) || 9) - ((DCAT[b] && DCAT[b].o) || 9); });
  if (!ks.length) { box.innerHTML = '<div class="empty">' + E(TL('موردی با این فیلتر پیدا نشد.')) + '</div>'; return; }
  const srt = DNSV.sort;
  box.innerHTML = ks.map(function (k) {
    const m = DCAT[k] || { l: k, i: 'globe' };
    let rows = gr[k].map(function (p) { return { p: p, r: S.dns[p.id] || null }; });
    if (srt) rows.sort(function (a, b) { return dsc(a.r) - dsc(b.r); });
    rows.sort(function (a, b) { return (pinned.indexOf(b.p.id) >= 0 ? 1 : 0) - (pinned.indexOf(a.p.id) >= 0 ? 1 : 0); });
    const dn = rows.filter(function (x) { return x.r && x.r.latency != null; }).length;
    return '<div class="dns-group"><div class="dns-group-head"><span class="gi">' + ic(m.i, 'ic18') + '</span><span>' + E(TL(m.l)) + '</span><span class="gc">' + dn + '/' + rows.length + '</span></div>' +
      '<div class="dns-rows">' + rows.map(function (x, i) { return dnsRow(x.p, x.r, i + 1, srt); }).join('') + '</div></div>';
  }).join('');
  box.querySelectorAll('[data-d]').forEach(function (b) { b.addEventListener('click', function () { dnsAct(b.dataset.d, b.dataset.id); }); });
  sweepUI();   // برچسب دسته‌ها، تگ‌ها و راهنماها در حالت انگلیسی ترجمه شوند
}
function allDnsProviders() {
  const base = (S.cfg && S.cfg.dnsProviders) || [];
  const own = (S.cfg && S.cfg.dnsOwn) || [];
  return base.concat(own);
}
async function dnsOne(p) {
  const sm = []; let meth = null;
  for (let i = 0; i < 3; i++) {
    try { const r = await NG.testDns(p.primary); if (r && r.latency != null) { sm.push(r.latency); meth = r.method; } } catch (e) {}
    await new Promise(function (r) { setTimeout(r, 120); });
  }
  const loss = Math.round((3 - sm.length) / 3 * 100);
  if (!sm.length) return { latency: null, jitter: null, loss: 100, method: null };
  return { latency: Math.round(sm.reduce(function (a, b) { return a + b; }, 0) / sm.length), jitter: jit(sm), loss: loss, method: meth || 'udp', samples: sm };
}
async function dnsAct(a, id) {
  const p = allDnsProviders().find(function (x) { return x.id === id; }); if (!p) return;
  if (a === 'test') {
    const r = await dnsOne(p); S.dns[id] = r; saveDnsCache();
    renderDnsGroups();
    toast(p.name + ': ' + (r.latency != null ? r.latency + ' ms' : 'پاسخ نداد'), r.latency != null ? 'success' : 'warn');
    return;
  }
  if (a === 'copy') { cp(p.primary + (p.secondary ? ', ' + p.secondary : ''), 'آدرس DNS کپی شد'); return; }
  if (a === 'pin') {
    const cur = (S.cfg && S.cfg.dnsPinned) || [];
    const has = cur.indexOf(id) >= 0;
    const next = has ? cur.filter(function (x) { return x !== id; }) : cur.concat([id]);
    await saveCfg({ dnsPinned: next }, true);
    S.cfg.dnsPinned = next; renderDnsGroups();
    toast(has ? 'از پین خارج شد' : 'پین شد', 'info');
    return;
  }
  if (a === 'del') {
    const own = ((S.cfg && S.cfg.dnsOwn) || []).filter(function (x) { return x.id !== id; });
    await saveCfg({ dnsOwn: own }, true);
    S.cfg.dnsOwn = own; renderDnsGroups(); toast('حذف شد', 'info');
    return;
  }
  // اعمال
  const before = (S.cfg && S.cfg.dns && S.cfg.dns.primary) || '';
  const bRes = S.dns[((S.cfg.dnsProviders || []).find(function (x) { return x.primary === before; }) || {}).id];
  const applied = await G(function () { return NG.setDns({ mode: 'provider', name: p.name, primary: p.primary, secondary: p.secondary }); }, 'DNS اعمال شد');
  await loadCfg(); renderDnsPage();
  if (!applied) return;
  const after = S.dns[id];
  if (after && after.latency != null) {
    const msg = (bRes && bRes.latency != null)
      ? ('از ' + bRes.latency + 'ms به ' + after.latency + 'ms')
      : (p.name + ' · ' + after.latency + 'ms');
    toast(msg, 'success');
  }
}

/* کش نتیجهٔ تست DNS در تنظیمات تا بعد از بازکردن دوباره هم بماند */
function saveDnsCache() {
  try {
    const slim = {};
    Object.keys(S.dns || {}).forEach(function (k) {
      const r = S.dns[k]; if (!r) return;
      slim[k] = { latency: r.latency, jitter: r.jitter, loss: r.loss };
    });
    saveCfg({ dnsCache: slim, dnsCacheAt: Date.now() }, true);
  } catch (e) {}
}
function loadDnsCache() {
  try {
    const c = S.cfg || {};
    if (c.dnsCache && !Object.keys(S.dns || {}).length) {
      Object.keys(c.dnsCache).forEach(function (k) { S.dns[k] = c.dnsCache[k]; });
    }
  } catch (e) {}
}

/* ---------- sanctioned sites ---------- */
function normSite(raw) {
  let s = String(raw || '').trim();
  if (!s) return '';
  if (/^(domain|full|regexp|keyword|geosite|geoip):/i.test(s)) return s.replace(/^(domain|full|regexp|keyword|geosite|geoip):/i, function (m) { return m.toLowerCase(); });
  if (/^\d{1,3}(\.\d{1,3}){3}(\/\d{1,2})?$/.test(s)) return s;
  s = s.replace(/^[a-z][a-z0-9+.-]*:\/\//i, '').replace(/^[^@\/]*@/, '');
  s = s.split(/[\/?#]/)[0].split(':')[0];
  s = s.replace(/^\*+\./, '').replace(/^www\./i, '').toLowerCase();
  s = s.replace(/[^a-z0-9.\-*]/g, '');
  if (!s || s.indexOf('.') < 0) return '';
  if (!/^[a-z0-9]([a-z0-9.\-]*[a-z0-9])?$/.test(s)) return '';
  return 'domain:' + s;
}
function parseBulk(text) {
  const out = [];
  String(text || '').split(/[\r\n]+/).forEach(function (line) {
    line = line.trim();
    if (!line || line.charAt(0) === '#' || line.indexOf('//') === 0) return;
    const parts = /^(regexp|full|keyword):/i.test(line) ? [line] : line.split(/[\s,;]+/);
    parts.forEach(function (p) { const n = normSite(p); if (n) out.push(n); });
  });
  return uniq(out);
}
function fromJson(data) {
  let arr = null;
  if (Array.isArray(data)) arr = data;
  else if (data && typeof data === 'object') {
    arr = data.sanctionSites || data.sanctioned || data.sites || data.domains || data.proxy ||
      (data.rules && Array.isArray(data.rules.proxy) ? data.rules.proxy : null) || data.list || null;
  }
  if (!Array.isArray(arr)) return [];
  const out = [];
  arr.forEach(function (x) {
    if (typeof x === 'string') { const n = normSite(x); if (n) out.push(n); }
    else if (x && typeof x === 'object') { const n = normSite(x.domain || x.host || x.url || x.site || x.name || ''); if (n) out.push(n); }
  });
  return uniq(out);
}
function sanKind(s) {
  if (/^geosite:|^geoip:/i.test(s)) return ['geo', 'گروه'];
  if (/^regexp:/i.test(s)) return ['rx', 'الگو'];
  if (/^full:/i.test(s)) return ['', 'دقیق'];
  if (/^\d{1,3}(\.\d{1,3}){3}/.test(s)) return ['ip', 'IP'];
  return ['', 'دامنه'];
}
function sanDisplay(s) { return s.replace(/^domain:/i, ''); }
async function persistSan(msg) {
  S.san = uniq(S.san);
  const c = S.cfg || await loadCfg();
  const manual = ((c.rules && c.rules.proxy) || []).filter(function (x) { return S.san.indexOf(x) < 0; });
  const rules = Object.assign({}, c.rules || {}, { proxy: uniq(manual.concat(S.san)) });
  await saveCfg({ sanctionSites: S.san, rules: rules }, true);
  renderSanction(); renderRouting(); renderConn();
  if (msg) toast(msg, 'success');
}
function renderSanction() {
  const cnt = $('sanCount'); if (cnt) cnt.textContent = S.san.length + ' سایت';
  const nb = $('navSanCount'); if (nb) { nb.textContent = String(S.san.length); nb.hidden = !S.san.length; }
  const packs = $('sanPacks');
  if (packs && !packs._built) {
    packs._built = 1;
    packs.innerHTML = SAN_PACKS.map(function (p) {
      return '<button class="san-pack" data-pack="' + p.id + '">' + ic(p.icon) + '<span>' + E(p.name) + '</span><em>' + p.sites.length + '</em></button>';
    }).join('');
    packs.querySelectorAll('[data-pack]').forEach(function (b) {
      b.addEventListener('click', async function () {
        const p = SAN_PACKS.find(function (x) { return x.id === b.dataset.pack; }); if (!p) return;
        const before = S.san.length;
        S.san = uniq(S.san.concat(parseBulk(p.sites.join('\n'))));
        await persistSan((S.san.length - before) + ' سایت از بسته «' + p.name + '» اضافه شد');
      });
    });
  }
  const box = $('sanList'); if (!box) return;
  const q = S.sanQ.toLowerCase();
  const list = q ? S.san.filter(function (s) { return s.toLowerCase().indexOf(q) >= 0; }) : S.san;
  T('sanShown', list.length + ' از ' + S.san.length);
  if (!list.length) {
    box.innerHTML = '<div class="empty-mini">' + (S.san.length ? 'موردی با این جستجو یافت نشد.' : 'لیست خالی است — از بسته‌های آماده یا ورود فایل استفاده کنید.') + '</div>';
    SH('btnSanMore', false); return;
  }
  const shown = list.slice(0, S.sanCap);
  box.innerHTML = shown.map(function (s, i) {
    const k = sanKind(s);
    return '<div class="san-row"><span class="san-n">' + (i + 1) + '</span>' +
      '<span class="san-kind ' + k[0] + '">' + k[1] + '</span>' +
      '<span class="san-d">' + E(sanDisplay(s)) + '</span>' +
      '<button class="mini-btn" data-srm="' + E(s) + '" title="حذف">' + ic('x') + '</button></div>';
  }).join('');
  box.querySelectorAll('[data-srm]').forEach(function (b) {
    b.addEventListener('click', async function () {
      S.san = S.san.filter(function (x) { return x !== b.dataset.srm; });
      await persistSan('حذف شد');
    });
  });
  SH('btnSanMore', list.length > shown.length);
  if (list.length > shown.length) $('btnSanMore').textContent = 'نمایش بیشتر (' + (list.length - shown.length) + ' مورد دیگر)';
}
function sanImportText(text, label) {
  const arr = parseBulk(text);
  if (!arr.length) { toast('هیچ آدرس معتبری در فایل نبود', 'warn'); return; }
  const before = S.san.length;
  S.san = uniq(S.san.concat(arr));
  const added = S.san.length - before;
  const out = $('sanResult');
  if (out) out.textContent = label + ': ' + arr.length + ' مورد خوانده شد · ' + added + ' مورد جدید · ' + (arr.length - added) + ' تکراری';
  persistSan(added + ' سایت جدید اضافه شد');
}

/* ---------- routing ---------- */
function renderRouting() {
  const c = S.cfg || {}, m = c.routingMode || 'smart';
  $$('#routingMode button').forEach(function (b) { b.classList.toggle('active', b.dataset.mode === m); });
  T('routingHint', { smart: 'سایت‌های ایرانی مستقیم، بقیه از تونل.', global: 'همه ترافیک از تونل.', direct: 'همه مستقیم؛ فقط قوانین تونل و سایت‌های تحریمی از تونل عبور می‌کنند.' }[m]);
  $$('[data-preset]').forEach(function (i) { i.checked = !!(c.presets && c.presets[i.dataset.preset]); });
  const sanSet = {}; S.san.forEach(function (x) { sanSet[x] = 1; });
  const manual = ((c.rules && c.rules.proxy) || []).filter(function (x) { return !sanSet[x]; });
  SV('rulesDirect', ((c.rules && c.rules.direct) || []).join('\n'));
  SV('rulesProxy', manual.join('\n'));
  SV('rulesBlock', ((c.rules && c.rules.block) || []).join('\n'));
  SC('secureDnsEnabled', c.secureDns && c.secureDns.enabled);
  SV('secureDnsProvider', (c.secureDns && c.secureDns.provider) || 'cloudflare');
  SV('secureDnsCustom', (c.secureDns && c.secureDns.custom) || '');
  SC('blockQuic', c.secureDns && c.secureDns.blockQuic);
  renderSanction();
  sweepUI();
}
async function collectRouting() {
  const ln = function (i) { return V(i).split('\n').map(function (x) { return x.trim(); }).filter(Boolean); };
  const pr = {}; $$('[data-preset]').forEach(function (i) { pr[i.dataset.preset] = i.checked; });
  const ab = document.querySelector('#routingMode button.active');
  return {
    routingMode: ab ? ab.dataset.mode : 'smart', presets: pr,
    sanctionSites: S.san,
    rules: { direct: ln('rulesDirect'), proxy: uniq(ln('rulesProxy').concat(S.san)), block: ln('rulesBlock') },
    secureDns: { enabled: CH('secureDnsEnabled'), provider: V('secureDnsProvider'), custom: V('secureDnsCustom').trim(), blockQuic: CH('blockQuic') }
  };
}

/* ---------- gaming ---------- */
function renderGaming() {
  const g = (S.cfg && S.cfg.gameMode) || {}, games = allGames();
  if (!games[S.gk]) S.gk = Object.keys(games)[0] || 'pubg';
  if (g.game && games[g.game]) S.gk = g.game;
  const hero = $('gameHero'); if (hero) hero.classList.toggle('on', !!g.enabled);
  SC('gameModeToggle', g.enabled);
  const info = games[S.gk] || { n: S.gk, e: '🎮', servers: [] };
  T('gameTitle', g.enabled ? 'حالت بازی فعال — ' + info.n : 'حالت بازی خاموش است');
  T('gameSub', g.enabled ? 'DNS گیمینگ اعمال شد · مسیر بازی بهینه · QUIC مسدود' : 'با فعال‌سازی، DNS گیمینگ اعمال می‌شود.');
  const gb = $('gameBadge'); if (gb) gb.innerHTML = info.e && info.e.length <= 3 ? E(info.e) : ic('game', 'ic28');
  SH('navGameDot', !!g.enabled);

  // خط وضعیت صادق: واقعاً چه چیزی اعمال شده
  const sl = $('gameStatusLine');
  if (sl) {
    let txt = '';
    if (g.enabled) {
      const d = (S.cfg && S.cfg.gameDnsApplied) || {};
      const dn = d.primary ? (d.name || 'DNS') + ' · ' + d.primary : 'بدون تغییر DNS';
      txt = 'DNS: ' + dn + ' · ' + (S.cfg && S.cfg.routingMode === 'smart' ? 'مسیر: بهینه' : 'مسیر: سراسری') + ' · QUIC: مسدود';
    }
    SH('gameStatusLine', !!txt);
    if (txt && window.NGI18N) NGI18N.setText(sl, txt); else if (sl) sl.textContent = txt;
  }

  // نوار افقی بازی‌ها
  const strip = $('gameStrip');
  if (strip) {
    const keys = Object.keys(games);
    strip.innerHTML = keys.map(function (k) {
      return '<button type="button" class="game-chip' + (k === S.gk ? ' on' : '') + '" data-game="' + E(k) + '">' +
        '<span class="ge">' + E(games[k].e) + '</span><span class="gn">' + E(games[k].n) + '</span>' +
        (games[k].builtin ? '' : '<span class="gx" data-gdel="' + E(k) + '">×</span>') + '</button>';
    }).join('');
    strip.querySelectorAll('[data-game]').forEach(function (b) {
      b.addEventListener('click', async function (e) {
        if (e.target && e.target.getAttribute('data-gdel')) return;
        S.gk = b.getAttribute('data-game'); S.gsel = 0; S.pingHist = [];
        if (CH('gameModeToggle')) await G(function () { return NG.gamingActivate(S.gk); });
        await loadCfg(); renderGaming();
      });
    });
    strip.querySelectorAll('[data-gdel]').forEach(function (x) {
      x.addEventListener('click', async function (e) {
        e.stopPropagation();
        const key = x.getAttribute('data-gdel');
        if (!confirm('این بازی حذف شود؟')) return;
        const c = S.cfg || await loadCfg();
        c.customGames = (c.customGames || []).filter(function (g2) { return g2.id !== key; });
        await saveCfg({ customGames: c.customGames }, true);
        S.gk = 'pubg'; renderGaming();
      });
    });
  }

  renderGameDns();
  renderGameServers(); renderCustomGames();
  sweepUI();
}

/* ---------- DNS بازی: سه حالت ---------- */
function renderGameDns() {
  const c = S.cfg || {}, gd = c.gameDns || { mode: 'auto' };
  const mode = ['auto', 'custom', 'off'].indexOf(gd.mode) >= 0 ? gd.mode : 'auto';
  $$('[data-gdm]').forEach(function (b) { b.classList.toggle('on', b.getAttribute('data-gdm') === mode); });
  SH('gameDnsCustom', mode === 'custom');
  SV('gameDnsP1', gd.primary || '');
  SV('gameDnsP2', gd.secondary || '');
  const tag = $('gameDnsTag');
  if (tag) {
    const applied = c.gameDnsApplied || null;
    const label = !c.gameMode || !c.gameMode.enabled ? 'غیرفعال' : (applied && applied.primary ? 'فعال · ' + applied.primary : 'فعال · بدون تغییر');
    tag.textContent = label;
    tag.className = 'tag ' + (c.gameMode && c.gameMode.enabled ? 'ok' : '');
  }
}

async function saveGameDns(mode) {
  const c = S.cfg || {};
  const cur = c.gameDns || {};
  const payload = {
    mode: mode || cur.mode || 'auto',
    primary: V('gameDnsP1').trim(),
    secondary: V('gameDnsP2').trim(),
    name: 'DNS بازی'
  };
  if (payload.mode === 'custom' && !/^\d{1,3}(\.\d{1,3}){3}$/.test(payload.primary)) {
    toast('آدرس DNS اول را درست وارد کن', 'warn'); return null;
  }
  const r = await G(function () { return NG.gamingSetDns(payload); });
  if (!r) return null;
  await loadCfg(); renderGameDns();
  // اگر حالت بازی روشن است، همان لحظه اعمال شود
  if (S.cfg && S.cfg.gameMode && S.cfg.gameMode.enabled) {
    await G(function () { return NG.gamingActivate(S.cfg.gameMode.game); });
    await loadCfg(); renderGaming();
  }
  toast('DNS بازی ذخیره شد', 'success');
  return r;
}

function renderGameServers() {
  const box = $('gameServerList'); if (!box) return;
  const info = gameInfo(S.gk), list = (info && info.servers) || [];
  if (!list.length) { box.innerHTML = '<div class="empty-mini">سروری ندارد — از فرم زیر اضافه کنید.</div>'; return; }
  const builtLen = (BUILTIN_GAMES[S.gk] && BUILTIN_GAMES[S.gk].servers.length) || 0;
  box.innerHTML = list.map(function (s, i) {
    return '<div class="gs-row' + (i === S.gsel ? ' sel' : '') + '">' +
      '<button class="gs-pick" data-gs="' + i + '">' + (i === S.gsel ? '●' : '○') + '</button>' +
      '<div class="gs-info"><b>' + E(s.name || s.host) + '</b><span dir="ltr">' + E(s.host) + ':' + E(s.port || 443) + '</span></div>' +
      '<span class="metric" id="gsLat' + i + '">—</span>' +
      '<button class="mini-btn" data-gsp="' + i + '">' + ic('ping') + '</button>' +
      (i >= builtLen ? '<button class="mini-btn" data-gsd="' + i + '">' + ic('trash') + '</button>' : '') + '</div>';
  }).join('');
  box.querySelectorAll('[data-gs]').forEach(function (b) { b.addEventListener('click', function () { S.gsel = parseInt(b.dataset.gs) || 0; S.pingHist = []; renderGameServers(); }); });
  box.querySelectorAll('[data-gsp]').forEach(function (b) {
    b.addEventListener('click', async function () {
      const i = parseInt(b.dataset.gsp), s = list[i]; if (!s) return;
      const el = $('gsLat' + i); if (el) el.textContent = '…';
      const ms = await G(function () { return NG.pingServer({ address: s.host, port: s.port || 443 }); });
      if (el) { el.textContent = ms != null ? ms + ' ms' : 'ناموفق'; el.className = 'metric ' + lc(ms); }
    });
  });
  box.querySelectorAll('[data-gsd]').forEach(function (b) {
    b.addEventListener('click', async function () {
      const i = parseInt(b.dataset.gsd), c = S.cfg || await loadCfg();
      c.gameServers = c.gameServers || {};
      if (BUILTIN_GAMES[S.gk]) { (c.gameServers[S.gk] || []).splice(i - builtLen, 1); }
      else { const cg = (c.customGames || []).find(function (x) { return x.id === S.gk; }); if (cg) cg.servers.splice(i, 1); }
      await saveCfg({ gameServers: c.gameServers, customGames: c.customGames }, true);
      S.gsel = 0; renderGaming();
    });
  });
}
function renderCustomGames() {
  const box = $('customGameList'); if (!box) return;
  const list = (S.cfg && S.cfg.customGames) || [];
  if (!list.length) { box.innerHTML = '<div class="empty-mini">بازی دلخواهی اضافه نشده.</div>'; return; }
  box.innerHTML = list.map(function (g) {
    return '<div class="cg-row"><span class="cg-e">' + E(g.emoji || '🎯') + '</span>' +
      '<div class="gs-info"><b>' + E(g.name) + '</b><span>' + ((g.servers || []).length) + ' سرور</span></div>' +
      '<button class="mini-btn" data-cgu="' + E(g.id) + '">انتخاب</button>' +
      '<button class="mini-btn" data-cgd="' + E(g.id) + '">' + ic('trash') + '</button></div>';
  }).join('');
  box.querySelectorAll('[data-cgu]').forEach(function (b) { b.addEventListener('click', function () { S.gk = b.dataset.cgu; S.gsel = 0; renderGaming(); }); });
  box.querySelectorAll('[data-cgd]').forEach(function (b) {
    b.addEventListener('click', async function () {
      if (!confirm('این بازی حذف شود؟')) return;
      const c = S.cfg || await loadCfg();
      c.customGames = (c.customGames || []).filter(function (x) { return x.id !== b.dataset.cgd; });
      await saveCfg({ customGames: c.customGames }, true);
      S.gk = 'pubg'; renderGaming();
    });
  });
}
async function pingSelected(count) {
  const info = gameInfo(S.gk), s = info && info.servers[S.gsel];
  if (!s) throw new Error('سروری انتخاب نشده');
  const samples = [];
  for (let i = 0; i < (count || 5); i++) {
    try { const ms = await NG.pingServer({ address: s.host, port: s.port || 443 }); samples.push(ms != null ? ms : null); }
    catch (e) { samples.push(null); }
    await new Promise(function (r) { setTimeout(r, 180); });
  }
  const valid = samples.filter(function (x) { return x != null; });
  if (!valid.length) return { server: s.name || s.host, latency: null, jitter: null, score: null, samples: samples };
  const avg = Math.round(valid.reduce(function (a, b) { return a + b; }, 0) / valid.length), j = jit(valid);
  return { server: s.name || s.host, latency: avg, jitter: j, score: Math.round(avg + j * 2 + ((samples.length - valid.length) / samples.length) * 60), samples: samples };
}
function pingChart() {
  const b = $('pingChart'); if (!b) return;
  const a = S.pingHist.filter(function (x) { return x != null; }).slice(-30);
  if (!a.length) { b.innerHTML = ''; return; }
  const mx = Math.max.apply(null, a.concat([60]));
  b.innerHTML = a.map(function (v) { return '<i style="height:' + Math.max(6, v / mx * 100) + '%;background:' + lcol(lc(v)) + '"></i>'; }).join('');
}
function startMon() {
  stopMon();
  S.mon = setInterval(async function () {
    try {
      const r = await pingSelected(1);
      S.pingHist.push(r.latency); if (S.pingHist.length > 40) S.pingHist.shift();
      const j = jit(S.pingHist.filter(function (x) { return x != null; }).slice(-8));
      T('livePing', r.latency == null ? '—' : r.latency);
      T('liveJitter', j + ' ms');
      T('liveScore', r.latency == null ? '—' : Math.round(r.latency + j * 2));
      T('liveServer', r.server || '—');
      pingChart();
    } catch (e) {}
  }, 2000);
}
function stopMon() { if (S.mon) { clearInterval(S.mon); S.mon = null; } }

/* ---------- license / shop ---------- */
function renderLic() {
  const l = S.lic || {};
  T('licSerial', l.serial || '—');
  const st = $('licStatusTag');
  if (st) { st.textContent = l.active ? (l.offline ? 'آفلاین' : 'فعال') : 'مهمان'; st.className = 'tag ' + (l.active ? (l.offline ? 'warn' : 'ok') : 'warn'); }
  const tt = $('licTypeTag');
  if (tt) { const m = { free: 'رایگان', trial: 'آزمایشی', permanent: 'دائمی' }; tt.textContent = m[l.type] || l.type || '—'; tt.className = 'tag info'; }
  const u = Number(l.used || 0), t = Number(l.total || 0), p = t > 0 ? Math.min(100, Math.round(u / t * 100)) : 0;
  T('licUsed', fb(u)); T('licTotal', 'از ' + (t > 0 ? fb(t) : 'نامحدود')); T('licPercent', p + '%'); bar($('licBar'), p);
  T('licRemain', t > 0 ? fb(Math.max(0, t - u)) : '∞');
  T('licExpire', l.expiresAt ? fdate(l.expiresAt) : '♾ نامحدود');
  T('licDays', l.daysLeft != null ? l.daysLeft + ' روز' : '∞');
  NG.licenseMachineId().then(function (m) { T('licMachine', m); }).catch(function () {});
  const w = $('licWarn');
  if (w) {
    let m = '', bad = false;
    if (l.exhausted) { m = 'حجم تمام شده — از ربات بله خرید کنید.'; bad = true; }
    else if (!l.active && l.networkError) m = 'ارتباط با سرور برقرار نشد — یک بار «بررسی» در عیب‌یابی را بزن.';
    else if (!l.active && l.serial) m = 'سریال ' + l.serial + ' روی این دستگاه فعال نیست — از ربات بله «ریست دستگاه» بگیر یا سریال را دوباره فعال کن.';
    else if (!l.active) m = 'سریالی وارد نشده. برنامه آزاد است؛ برای سرورهای تحریم‌شکن از ربات سریال بگیرید.';
    else if (t > 0 && p >= 90) m = 'حجم رو به اتمام است.';
    else if (l.daysLeft != null && l.daysLeft <= 3) m = 'کمتر از ۳ روز مانده — تمدید کنید.';
    w.textContent = m; w.hidden = !m; w.classList.toggle('bad', bad);
  }
  renderPurchase(); renderQuota(); renderForecast(l);
  orderCatalog().then(function () {
    if (S.page !== 'license') return;
    renderCustomBuy();
    const pg = $('planGrid');
    if (pg && !pg.children.length) renderPlans();
  });
  sweepUI();
}
function renderForecast(l) {
  const avgEl = $('projAvg'), daysEl = $('projDays'), expEl = $('projExpire'), warn = $('projWarn');
  if (!avgEl || !daysEl) return;
  l = l || S.lic || {};
  const t = Number(l.total || 0), used = Number(l.used || 0);
  if (!l.active || t <= 0) {
    T('projAvg', '—'); T('projDays', '—');
    T('projExpire', l.daysLeft != null ? l.daysLeft + ' روز' : '∞');
    if (warn) { warn.textContent = l.active ? 'برای برآورد، اشتراک باید حجم محدود داشته باشد.' : 'برای پیش‌بینی مصرف، ابتدا سریال را فعال کنید.'; warn.hidden = false; }
    return;
  }
  T('projExpire', l.daysLeft != null ? l.daysLeft + ' روز' : '∞');
  const weekP = hasApi('usageWeek') ? NG.usageWeek() : (hasApi('usageToday') ? NG.usageToday() : null);
  Promise.resolve(weekP).then(function (s) {
    if (s && s.days == null) s.days = 1;
    const spanDays = Math.max(1, (s && s.days) || 7);
    const total = ((s && s.up) || 0) + ((s && s.down) || 0);
    const avg = total / spanDays;
    const remain = Math.max(0, t - used);
    const poor = avg < 512 * 1024;                     // کمتر از نیم مگابایت در روز = دادهٔ کافی نیست
    T('projAvg', poor ? 'دادهٔ کافی نیست' : fb(avg));
    let days = null;
    if (!poor) days = Math.floor(remain / avg);
    T('projDays', days == null ? '—' : (days > 999 ? 'بیش از ۹۹۹ روز' : days + ' روز'));
    let m = '', bad = false;
    if (poor) m = 'برای پیش‌بینی دقیق‌تر، چند روز از برنامه استفاده کنید.';
    else if (remain <= 0) { m = 'حجم اشتراک تمام شده است — برای ادامه تمدید کنید.'; bad = true; }
    else if (l.daysLeft != null && days != null && days < l.daysLeft) { m = 'با این روند، حجم پیش از پایان اعتبار تمام می‌شود.'; bad = days <= 3; }
    else if (l.daysLeft != null && days != null && days > l.daysLeft) m = 'اعتبار اشتراک پیش از اتمام حجم تمام می‌شود.';
    if (warn) { warn.textContent = m; warn.hidden = !m; warn.classList.toggle('bad', bad); }
  }).catch(function () { T('projAvg', '—'); T('projDays', '—'); });
}
/* هشدار پله‌ای مصرف: ۵۰٪، ۷۵٪، ۹۰٪ و ۱۰۰٪؛ برای هر حجم فقط یک بار */
function licAlert(u) {
  const t = Number(u && u.total || 0), used = Number(u && u.used || 0);
  if (!t || !used) return;
  const p = Math.min(100, used / t * 100);
  const c = S.cfg || {};
  let tier = Number(c.usageAlertTier || 0);
  if (Number(c.usageAlertTotal || 0) !== t) tier = 0;      // حجم تازه = شروع دوباره
  const next = p >= 100 ? 100 : p >= 90 ? 90 : p >= 75 ? 75 : p >= 50 ? 50 : 0;
  if (next <= tier) return;
  c.usageAlertTier = next; c.usageAlertTotal = t;
  try { NG.saveConfig({ usageAlertTier: next, usageAlertTotal: t }); } catch (e) {}
  const msg = next === 100 ? 'حجم اشتراک تمام شد — برای ادامه تمدید کنید.'
    : next === 90 ? '۹۰٪ حجم اشتراک مصرف شد — نزدیک اتمام است.'
    : next === 75 ? '۷۵٪ حجم اشتراک مصرف شد.' : '۵۰٪ حجم اشتراک مصرف شد.';
  toast(msg, next >= 90 ? 'error' : 'warn');
}
/* ==================== سفارش و رسید از داخل برنامه ==================== */
var ORD = { catalog: null, list: [], cur: null, file: null, busy: false, last: {} };

function orderHasSerial() {
  const l = S.lic || {};
  return !!(l.serial && /^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/.test(String(l.serial)));
}
function orderCatalog(force) {
  if (ORD.catalog && !force) return Promise.resolve(ORD.catalog);
  if (!hasApi('orderCatalog')) return Promise.resolve(null);
  return Promise.resolve(NG.orderCatalog()).then(function (c) {
    if (c && c.ok) ORD.catalog = c;
    return c || null;
  }).catch(function () { return null; });
}
function renderPurchase() {
  const need = $('orderNeed');
  if (need) need.hidden = orderHasSerial();
  renderPlans();
  renderCustomBuy();
  renderOrderList();
  sweepUI();
}
function renderCustomBuy() {
  const rateEl = $('customRate'), amtEl = $('customAmount'), box = $('customBuy');
  const c = ORD.catalog || {};
  const ppg = Number(c.price_per_gb || 0), minGb = Number(c.min_custom_gb || 1);
  if (box) box.hidden = ppg <= 0;
  if (rateEl) rateEl.textContent = ppg > 0 ? O('قیمت هر گیگ: ' + money(ppg) + ' تومان · حداقل ' + minGb + ' گیگ', 'Price per GB: ' + money(ppg) + ' Toman · min ' + minGb + ' GB') : '—';
  const inp = $('customGb');
  if (inp) inp.min = String(minGb);
  const gb = inp ? Number(inp.value) || 0 : 0;
  if (amtEl) amtEl.textContent = ppg > 0 && gb > 0 ? O(money(Math.round(gb * ppg)) + ' تومان', money(Math.round(gb * ppg)) + ' Toman') : '—';
}
function renderPlans() {
  const box = $('planGrid'); if (!box) return;
  const plans = ((S.remote && S.remote.plans) || []).length ? S.remote.plans : ((ORD.catalog && ORD.catalog.plans) || []);
  if (!plans.length) {
    box.innerHTML = '<div class="empty">پلن‌ها دریافت نشد. با دکمهٔ بالا از ربات خرید کنید.<div class="btn-row center" style="margin-top:12px"><button class="primary-btn" id="btnPlanBot">' + ic('bot') + ' باز کردن ربات بله</button></div></div>';
    const b = $('btnPlanBot'); if (b) b.addEventListener('click', openBot);
    Promise.resolve().then(function () { return orderCatalog(); }).then(function () { if (ORD.catalog && (ORD.catalog.plans || []).length) renderPlans(); });
    return;
  }
  box.innerHTML = plans.map(function (p, i) {
    const feats = Array.isArray(p.features) ? p.features : [];
    const gb = Number(p.traffic_gb || p.gb || 0), price = Number(p.price_toman || p.price || 0);
    const perGb = gb > 0 && price > 0 ? Math.round(price / gb) : 0;
    return '<div class="plan' + (p.badge ? ' hot' : '') + '">' + (p.badge ? '<span class="plan-badge">' + E(p.badge) + '</span>' : '') +
      '<div class="plan-name">' + E(p.name || ('پلن ' + (i + 1))) + '</div>' +
      '<div class="plan-vol">' + gb + '<small> GB</small></div>' +
      '<div class="plan-days">' + ic('clock', 'ic14') + ' ' + E(p.days || 30) + ' روز اعتبار</div>' +
      '<div class="plan-price">' + money(price) + ' <small>تومان</small></div>' +
      (perGb ? '<div class="plan-per">هر گیگ ' + money(perGb) + ' تومان</div>' : '') +
      (feats.length ? '<ul class="plan-feats">' + feats.map(function (f) { return '<li>' + ic('check') + '<span>' + E(f) + '</span></li>'; }).join('') + '</ul>' : '<div class="plan-feats"></div>') +
      '<button class="primary-btn" data-buyplan="' + i + '">' + ic('cart') + ' خرید همین پلن</button></div>';
  }).join('');
  box.querySelectorAll('[data-buyplan]').forEach(function (b) {
    b.addEventListener('click', function () {
      const p = plans[parseInt(b.dataset.buyplan, 10)];
      if (p) buyPlan(p);
    });
  });
}
function orderNeedsSerial() {
  const need = $('orderNeed'); if (need) need.hidden = false;
  need && need.scrollIntoView({ behavior: 'smooth', block: 'center' });
  toast('برای ثبت سفارش، اول سریال را فعال کنید', 'warn');
}
async function buyPlan(p) {
  if (!orderHasSerial()) return orderNeedsSerial();
  if (!hasApi('orderCreate')) { toast('خرید داخل برنامه در این نسخه در دسترس نیست', 'warn'); return; }
  if (ORD.busy) return;
  ORD.busy = true;
  try {
    const r = await NG.orderCreate({ plan_id: p.id });
    if (!r || !r.ok) { toast((r && r.error) || 'ثبت سفارش ناموفق بود', 'error'); if (r && (r.code === 'NO_SERIAL' || r.code === 'NEED_ACTIVATE')) orderNeedsSerial(); return; }
    showPay(r);
    toast('سفارش ثبت شد — مبلغ را پرداخت کنید', 'success');
    renderOrderList();
  } finally { ORD.busy = false; }
}
async function buyCustom() {
  if (!orderHasSerial()) return orderNeedsSerial();
  if (!hasApi('orderCreate')) { toast('خرید داخل برنامه در این نسخه در دسترس نیست', 'warn'); return; }
  const gb = Number(V('customGb')) || 0;
  if (gb <= 0) { toast('حجم را وارد کنید', 'warn'); return; }
  if (ORD.busy) return;
  ORD.busy = true;
  try {
    const r = await NG.orderCreate({ gb: gb });
    if (!r || !r.ok) { toast((r && r.error) || 'ثبت سفارش ناموفق بود', 'error'); return; }
    showPay(r);
    toast('سفارش ثبت شد — مبلغ را پرداخت کنید', 'success');
    renderOrderList();
  } finally { ORD.busy = false; }
}
function showPay(o) {
  ORD.cur = { id: o.order_id, code: o.code };
  ORD.file = null;
  T('payOrder', '#' + o.order_id + ' · ' + (o.code || ''));
  T('payAmount', money(o.amount) + ' تومان');
  const card = (ORD.catalog && ORD.catalog.card) || (S.remote && S.remote.payment && S.remote.payment.card) || o.card || '';
  const holder = (ORD.catalog && ORD.catalog.holder) || (S.remote && S.remote.payment && S.remote.payment.holder) || o.holder || '';
  T('payCard2', card || '—'); T('payHolder2', holder || '—');
  const pv = $('rcPreview'), nm = $('rcName'), btn = $('btnSendReceipt'), msg = $('rcMsg'), f = $('rcFile2');
  if (pv) { pv.hidden = true; pv.removeAttribute('src'); }
  if (nm) nm.textContent = '';
  if (btn) btn.disabled = true;
  if (msg) { msg.hidden = true; msg.textContent = ''; }
  if (f) f.value = '';
  const panel = $('payPanel');
  if (panel) { panel.hidden = false; panel.scrollIntoView({ behavior: 'smooth', block: 'start' }); }
}
function pickReceiptFile(file) {
  if (!file) return;
  const okType = /^image\/(png|jpe?g|webp)$/i.test(file.type || '') || /\.(png|jpe?g|webp)$/i.test(file.name || '');
  if (!okType) { toast('فقط تصویر JPG، PNG یا WEBP', 'warn'); return; }
  if (file.size > 8 * 1024 * 1024) { toast('حجم تصویر باید کمتر از ۸ مگابایت باشد', 'warn'); return; }
  const rd = new FileReader();
  rd.onload = function () {
    ORD.file = String(rd.result || '');
    const pv = $('rcPreview'), nm = $('rcName'), btn = $('btnSendReceipt');
    if (pv) { pv.src = ORD.file; pv.hidden = false; }
    if (nm) nm.textContent = file.name + ' · ' + (file.size / 1024).toFixed(0) + ' KB';
    if (btn) btn.disabled = false;
  };
  rd.onerror = function () { toast('خواندن فایل ناموفق بود', 'error'); };
  rd.readAsDataURL(file);
}
async function sendReceipt() {
  if (!ORD.cur || !ORD.file) return;
  if (!hasApi('orderSendReceipt')) { toast('ارسال رسید در این نسخه در دسترس نیست', 'warn'); return; }
  const btn = $('btnSendReceipt'), msg = $('rcMsg');
  if (btn) btn.disabled = true;
  if (msg) { msg.hidden = false; msg.textContent = 'در حال ارسال…'; }
  try {
    const r = await NG.orderSendReceipt({ order_id: ORD.cur.id, data: ORD.file, note: V('rcNote') });
    if (!r || !r.ok) {
      if (msg) msg.textContent = (r && r.error) || 'ارسال رسید ناموفق بود';
      if (btn) btn.disabled = false;
      toast((r && r.error) || 'ارسال رسید ناموفق بود', 'error');
      return;
    }
    if (msg) msg.textContent = O('رسید ثبت شد و برای بررسی به مدیران ارسال شد. پس از تأیید، حجم خودکار اضافه می‌شود.', 'Receipt sent for review. Data is added automatically after approval.');
    ORD.cur = null; ORD.file = null;
    renderOrderList();
    setTimeout(function () { refreshLic(true); }, 4000);
  } catch (e) {
    if (msg) msg.textContent = e.message || 'خطا';
    if (btn) btn.disabled = false;
  }
}
function renderNetSteps(r) {
  const steps = (r && Array.isArray(r.steps)) ? r.steps.filter(function (st) { return st.ui !== false; }) : [];
  if (!steps.length) return '<div class="quota-warn bad">' + E((r && r.summary) || 'بررسی نشد') + '</div>';
  return '<div class="netstep-head ' + (r.ok ? 'ok' : 'bad') + '">' + E(r.summary || '') + '</div>' +
    '<div class="netstep-list">' + steps.map(function (st) {
      const ico = st.status === 'ok' ? 'check' : 'x';
      return '<div class="netstep ' + st.status + '"><span class="ns-ico">' + ic(ico, 'ic14') + '</span><b>' + E(st.title) + '</b><span>' + E(st.detail || '') + '</span></div>';
    }).join('') + '</div>';
}
function orderStatusFa(st) {
  if (st === 'approved') return O('تأیید شده', 'Approved');
  if (st === 'rejected') return O('رد شده', 'Rejected');
  return O('در انتظار بررسی', 'Pending review');
}
function orderTagClass(st) { return st === 'approved' ? 'ok' : st === 'rejected' ? 'bad' : 'warn'; }
async function renderOrderList() {
  const box = $('orderList'); if (!box) return;
  if (!orderHasSerial()) { box.innerHTML = '<div class="empty-mini">' + O('برای دیدن سفارش‌ها، سریال را فعال کنید.', 'Activate your serial to see your orders.') + '</div>'; return; }
  if (!hasApi('orderList')) { box.innerHTML = '<div class="empty-mini">' + O('فهرست سفارش‌ها در دسترس نیست.', 'Order list is unavailable.') + '</div>'; return; }
  const r = await NG.orderList();
  const list = (r && r.ok && Array.isArray(r.orders)) ? r.orders : [];
  // تغییر وضعیت سفارش‌های قبلی → تازه‌سازی حجم
  let changed = false;
  list.forEach(function (o) {
    const prev = ORD.last[o.id];
    if (prev && prev !== o.status && o.status === 'approved') changed = true;
    ORD.last[o.id] = o.status;
  });
  if (changed) { toast('سفارش تأیید شد — حجم اضافه شد', 'success'); refreshLic(true); }
  if (!list.length) { box.innerHTML = '<div class="empty-mini">' + O('سفارشی ثبت نشده است.', 'No orders yet.') + '</div>'; return; }
  box.innerHTML = list.map(function (o) {
    const d = new Date(String(o.created_at).replace(' ', 'T'));
    const when = isNaN(d.getTime()) ? '' : d.toLocaleDateString('fa-IR');
    const canSend = o.status === 'pending';
    return '<div class="order-row">' +
      '<div class="order-main"><div class="order-title"><b>#' + o.id + '</b> <span class="tag ' + orderTagClass(o.status) + '">' + E(orderStatusFa(o.status)) + '</span></div>' +
      '<div class="order-sub">' + O(Number(o.gb).toFixed(o.gb % 1 ? 1 : 0) + ' گیگ · ' + o.days + ' روز · ' + money(o.amount) + ' تومان', Number(o.gb).toFixed(o.gb % 1 ? 1 : 0) + ' GB · ' + o.days + ' days · ' + money(o.amount) + ' Toman') + (when ? ' · ' + when : '') + '</div>' +
      (o.note ? '<div class="order-note">' + E(o.note) + '</div>' : '') +
      '<div class="order-sub muted">' + O('کد پیگیری: ', 'Tracking code: ') + '<span dir="ltr">' + E(o.code) + '</span>' + (o.has_receipt ? O(' · رسید ثبت شده', ' · receipt received') : '') + '</div></div>' +
      '<div class="order-acts">' + (canSend ? '<button class="mini-btn" data-receipt-for="' + o.id + '">' + ic('up', 'ic14') + ' ' + (o.has_receipt ? O('رسید جدید', 'New receipt') : O('ارسال رسید', 'Send receipt')) + '</button>' : '') +
      '<button class="mini-btn" data-copy-code="' + E(o.code) + '">' + ic('copy', 'ic14') + '</button></div>' +
      '</div>';
  }).join('');
  box.querySelectorAll('[data-receipt-for]').forEach(function (b) {
    b.addEventListener('click', function () {
      const id = Number(b.dataset.receiptFor);
      const o = list.find(function (x) { return x.id === id; });
      showPayFor(o);
    });
  });
  box.querySelectorAll('[data-copy-code]').forEach(function (b) {
    b.addEventListener('click', function () { cp(b.dataset.copyCode, 'کد پیگیری کپی شد'); });
  });
}
function showPayFor(o) {
  if (!o) return;
  const card = (ORD.catalog && ORD.catalog.card) || (S.remote && S.remote.payment && S.remote.payment.card) || '';
  const holder = (ORD.catalog && ORD.catalog.holder) || (S.remote && S.remote.payment && S.remote.payment.holder) || '';
  ORD.cur = { id: o.id, code: o.code };
  ORD.file = null;
  T('payOrder', '#' + o.id + ' · ' + (o.code || ''));
  T('payAmount', money(o.amount) + ' تومان');
  T('payCard2', card || '—'); T('payHolder2', holder || '—');
  const pv = $('rcPreview'), nm = $('rcName'), btn = $('btnSendReceipt'), msg = $('rcMsg'), f = $('rcFile2');
  if (pv) { pv.hidden = true; pv.removeAttribute('src'); }
  if (nm) nm.textContent = '';
  if (btn) btn.disabled = true;
  if (msg) { msg.hidden = true; msg.textContent = ''; }
  if (f) f.value = '';
  const panel = $('payPanel');
  if (panel) { panel.hidden = false; panel.scrollIntoView({ behavior: 'smooth', block: 'start' }); }
}

/* ---------- doctor ---------- */
/* ==================== تاریخچهٔ اتصال ==================== */
function connLogList() {
  const a = (S.cfg && S.cfg.connLog) || [];
  return Array.isArray(a) ? a : [];
}
var connSaveT = null;
function connLogRecord(connected, unexpected) {
  try {
    const srv = (S.cfg && (S.cfg.servers || []).find(function (x) { return x.id === S.cfg.activeServerId; })) || {};
    const list = connLogList().slice(0, 39);
    const last = list[0];
    if (last && last.c === (connected ? 1 : 0) && Date.now() - last.t < 4000) return;   // رویداد تکراری
    list.unshift({ t: Date.now(), c: connected ? 1 : 0, u: unexpected ? 1 : 0, n: String(srv.name || srv.address || '') });
    S.cfg = Object.assign({}, S.cfg || {}, { connLog: list });
    if (connSaveT) clearTimeout(connSaveT);
    connSaveT = setTimeout(function () { connSaveT = null; saveCfg({ connLog: list }, true).catch(function () {}); }, 1500);
    renderConnHist();
  } catch (e) {}
}
function renderConnHist() {
  const box = $('connHist'); if (!box) return;
  const list = connLogList();
  if (!list.length) { box.innerHTML = '<div class="empty-mini">هنوز اتصالی ثبت نشده است.</div>'; return; }
  box.innerHTML = list.slice(0, 12).map(function (e) {
    const d = new Date(e.t);
    const hh = String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0');
    const day = String(d.getMonth() + 1).padStart(2, '0') + '/' + String(d.getDate()).padStart(2, '0');
    const label = e.c ? (e.u ? 'قطع ناگهانی' : 'قطع') : 'اتصال';
    return '<div class="hist-row"><span class="tag ' + (e.u ? 'bad' : e.c ? 'warn' : 'ok') + '">' + E(label) + '</span>' +
      '<b>' + E(e.n || '—') + '</b><em>' + day + ' · ' + hh + '</em></div>';
  }).join('');
}

/* ==================== تست نشت و امنیت ==================== */
function secRow(status, title, detail) {
  const ico = status === 'ok' ? 'check' : status === 'warn' ? 'warn' : 'x';
  return '<div class="doc ' + status + '"><div class="doc-ico">' + ic(ico) + '</div>' +
    '<div class="doc-main"><b>' + E(title) + '</b><span>' + E(detail || '') + '</span></div></div>';
}
async function runSecTest() {
  const box = $('secList'), tag = $('secTag'), btn = $('btnSecTest');
  if (!box) return;
  if (btn) btn.disabled = true;
  box.innerHTML = '<div class="empty-mini">در حال بررسی…</div>';
  try {
    const st = (await NG.status()) || {};
    const c = S.cfg || {};
    const rows = [];
    let bad = 0, warn = 0;

    if (!st.connected) {
      rows.push(secRow('warn', 'تونل غیرفعال است', 'برای تست واقعی نشت، اول به یک سرور وصل شوید.'));
      warn++;
    } else {
      rows.push(secRow('ok', 'تونل فعال است', 'ترافیک برنامه از سرور عبور می‌کند.'));
    }

    let tun = S.ipTunnel;
    if (st.connected) {
      try { const t = normIp(await NG.getIPInfo(true)); if (t) { tun = t; S.ipTunnel = t; } } catch (e) {}
      if (tun && tun.ip) rows.push(secRow('ok', 'IP خروجی از تونل', tun.ip + (tun.country ? ' · ' + tun.country : '') + (tun.isp ? ' · ' + tun.isp : '')));
      else { rows.push(secRow('fail', 'IP خروجی پاسخ نداد', 'ممکن است ترافیک از تونل رد نشود؛ سرور دیگری امتحان کنید.')); bad++; }
      if (tun && tun.ip && S.ipDirect && S.ipDirect.ip && tun.ip === S.ipDirect.ip) {
        rows.push(secRow('fail', 'IP عوض نشده است', 'همان IP مستقیم دیده می‌شود — اتصال محافظت نمی‌کند.')); bad++;
      }
    }

    const d = c.dns || {}, sd = c.secureDns || {};
    if (sd.enabled) rows.push(secRow('ok', 'DNS امن', 'DoH فعال است؛ کوئری‌ها از شبکهٔ شما خوانده نمی‌شوند.'));
    else if (d.mode === 'custom' && d.primary) rows.push(secRow('ok', 'DNS سفارشی', d.primary + (d.secondary ? ' · ' + d.secondary : '')));
    else { rows.push(secRow('warn', 'DNS پیش‌فرض شبکه', 'DNS امن را از صفحهٔ DNS فعال کنید تا کوئری‌ها نشت نکنند.')); warn++; }

    rows.push(secRow('ok', 'WebRTC', 'برنامه WebRTC را اجرا نمی‌کند و صفحهٔ خارجی باز نمی‌کند.'));
    if (c.ks && c.ks.enabled) rows.push(secRow('ok', 'Kill Switch', 'با افت تونل، اینترنت موقتاً قطع می‌شود.'));
    else { rows.push(secRow('warn', 'Kill Switch خاموش', 'برای جلوگیری از نشت هنگام قطعی، آن را روشن کنید.')); warn++; }

    if (tag) { tag.textContent = bad ? (bad + ' مشکل') : warn ? (warn + ' هشدار') : 'سالم'; tag.className = 'tag ' + (bad ? 'bad' : warn ? 'warn' : 'ok'); }
    box.innerHTML = rows.join('');
  } catch (e) {
    box.innerHTML = secRow('fail', 'تست انجام نشد', e.message || '');
  } finally { if (btn) btn.disabled = false; }
}

async function runDoctor() {
  const box = $('doctorList');
  if (box) box.innerHTML = '<div class="empty-mini">در حال بررسی…</div>';
  const rows = await G(function () { return NG.doctor(); });
  if (!rows || !box) return;
  const o = rows.filter(function (r) { return r.status === 'ok'; }).length;
  const w = rows.filter(function (r) { return r.status === 'warn'; }).length;
  const f = rows.filter(function (r) { return r.status === 'fail'; }).length;
  const s = $('doctorSummary');
  if (s) { s.textContent = o + ' سالم · ' + w + ' هشدار · ' + f + ' مشکل'; s.className = 'doctor-summary ' + (f ? 'bad' : w ? 'warn' : 'ok'); }
  box.innerHTML = rows.map(function (r) {
    return '<div class="doc ' + E(r.status) + '"><div class="doc-ico">' + ic(r.status === 'ok' ? 'check' : r.status === 'warn' ? 'warn' : 'x') + '</div>' +
      '<div class="doc-main"><b>' + E(r.title) + '</b><span>' + E(r.detail || '') + '</span></div>' +
      (r.fix ? '<button class="mini-btn" data-fix="' + E(r.id) + '">' + ic('sparkle') + ' رفع</button>' : '') + '</div>';
  }).join('');
  box.querySelectorAll('[data-fix]').forEach(function (b) {
    b.addEventListener('click', async function () {
      b.disabled = true;
      const r = await G(function () { return NG.doctorFix(b.dataset.fix); });
      if (r && r.message) toast(r.message, r.success === false ? 'warn' : 'success');
      await loadCfg(); await runDoctor();
    });
  });
}

/* ---------- logs ---------- */
function renderLogs() {
  const box = $('logBox'); if (!box) return;
  const lv = V('logLevel'), q = V('logSearch').trim().toLowerCase();
  let l = S.logs;
  if (lv) l = l.filter(function (x) { return x.level === lv; });
  if (q) l = l.filter(function (x) { return String(x.message).toLowerCase().indexOf(q) >= 0; });
  if (!l.length) { box.innerHTML = '<div class="empty-mini">گزارشی نیست.</div>'; return; }
  box.innerHTML = l.slice(-400).reverse().map(function (x) { return '<div class="log ' + E(x.level) + '"><time>' + ftime(x.time) + '</time><p>' + E(x.message) + '</p></div>'; }).join('');
  sweepUI();
}

/* ---------- settings ---------- */
function renderReadonly() {
  const b = brand();
  T('roBot', b.bot ? (b.botLink || b.bot) : 'دریافت نشده');
  T('roSite', b.website || 'دریافت نشده');
  T('roChat', b.chat || 'دریافت نشده');
  T('roMail', b.email || 'دریافت نشده');
}
/* ---------- ظاهر: اندازهٔ متن، حالت لمسی و ساده ---------- */
var SIMPLE_PAGES = ['servers', 'subs', 'dns', 'routing', 'gaming', 'doctor', 'logs', 'about'];
function applyUi() {
  const ui = (S.cfg && S.cfg.ui) || {};
  document.body.classList.toggle('text-lg', ui.textSize === 'large');
  document.body.classList.toggle('text-xlarge', ui.textSize === 'xlarge');
  document.body.classList.toggle('touch', !!ui.touch);
  document.body.classList.toggle('simple-mode', !!ui.simple);
  if (ui.simple && SIMPLE_PAGES.indexOf(S.page) >= 0) { try { go('home'); } catch (e) {} }
}
async function setUi(patch) {
  const ui = Object.assign({}, (S.cfg && S.cfg.ui) || {}, patch || {});
  S.cfg = await saveCfg({ ui: ui }, true);
  applyUi();
}
function renderSettings() {
  const c = S.cfg || {};
  const ui = c.ui || {};
  SV('uiTextSize', ui.textSize || 'normal');
  SC('uiTouch', !!ui.touch); SC('uiSimple', !!ui.simple);
  SC('setSystemProxy', c.systemProxy); SC('setKillSwitch', c.killSwitch);
  SC('setAutoConnect', c.autoConnect); SC('setAutoSwitch', c.autoSwitch);
  SC('setWatchdog', c.watchdog && c.watchdog.enabled);
  SV('setWatchdogSec', (c.watchdog && c.watchdog.intervalSec) || 30);
  SC('ksAllowLan', c.ks && c.ks.allowLan); SC('ksStrict', c.ks && c.ks.strict);
  SV('setSocksPort', c.socksPort); SV('setHttpPort', c.httpPort); SV('setApiPort', c.apiPort);
  SV('setConcurrency', c.speedConcurrency || 3);
  SC('setAutoStart', c.autoStart); SC('setStartMin', c.startMinimized); SC('setNotify', c.notifications);
  SV('setUsageInterval', c.usageReportInterval || 120);
  try { SV('setLanguage', (window.NGI18N && NGI18N.lang) || c.language || 'fa'); } catch (e) {}
  try { SV('setApiBase', (S.remote && S.remote.apiBase) || c.apiBase || ''); } catch (e) {}
  SV('hkWindow', (c.hotkeys && c.hotkeys.window) || '');
  SV('hkConnect', (c.hotkeys && c.hotkeys.connect) || '');
  SC('setUpdAutoCheck', c.updateAutoCheck); SC('setUpdAutoDownload', c.updateAutoDownload); SC('setUpdInstallOnExit', c.installOnExit);
  SV('xrayPathView', c.corePath || '');
  renderReadonly(); renderKsApps(); coreInfo(); renderAdmin();
  NG.updateState().then(renderUpd).catch(function () {});
  sweepUI();
}
function renderAdmin() {
  const badge = $('adminBadge'), card = $('adminCard'), note = $('adminNote'), ok = S.admin !== false;
  if (badge) { badge.textContent = ok ? 'دسترسی کامل' : 'بدون دسترسی مدیر'; badge.className = 'tag ' + (ok ? 'ok' : 'warn'); }
  if (card) card.classList.toggle('warn', !ok);
  if (note) note.textContent = ok ? 'برنامه با دسترسی Administrator اجرا شده است — DNS، فایروال و Kill Switch کامل کار می‌کنند.' : 'برنامه بدون دسترسی Administrator اجرا شده است. تنظیم DNS، فایروال و Kill Switch کار نمی‌کند.';
  SH('btnRelaunchAdmin', !ok); SH('sideAdmin', !ok);
}
function renderKsApps() {
  const box = $('ksAppList'); if (!box) return;
  const a = (S.cfg && S.cfg.ks && S.cfg.ks.allowedApps) || [];
  if (!a.length) { box.innerHTML = '<div class="empty-mini">برنامه‌ای در لیست مجاز نیست.</div>'; return; }
  box.innerHTML = a.map(function (x, i) { return '<div class="app-item"><span>' + E(x) + '</span><button class="mini-btn" data-app="' + i + '">' + ic('trash') + '</button></div>'; }).join('');
  box.querySelectorAll('[data-app]').forEach(function (b) {
    b.addEventListener('click', async function () {
      const c = S.cfg || await loadCfg();
      c.ks.allowedApps.splice(parseInt(b.dataset.app), 1);
      await saveCfg({ ks: c.ks }, true); renderKsApps();
    });
  });
}
async function coreInfo() {
  const i = await G(function () { return NG.coreInfo(); }); if (!i) return;
  const b = $('coreStateBadge');
  if (b) { b.textContent = i.valid ? 'آماده' : i.exists ? 'نامعتبر' : 'پیدا نشد'; b.className = 'st ' + (i.valid ? 'ok' : i.exists ? 'warn' : 'bad'); }
  T('coreStateText', i.valid ? (i.version + ' · ' + ((i.assets || []).join(', ') || 'بدون فایل همراه')) : (i.reason || 'هسته در دسترس نیست'));
  if (!V('xrayPathView')) SV('xrayPathView', i.path || '');
  if (i.results && i.results.length) coreResults(i.results, i.path);
}
function coreResults(l, sel) {
  const box = $('coreResults'); if (!box) return;
  if (!l || !l.length) { box.hidden = true; return; }
  box.hidden = false;
  box.innerHTML = l.map(function (r) {
    return '<div class="core-res' + (r.path === sel ? ' sel' : '') + '"><code>' + E(r.path) + '</code><span class="tag ' + (r.temp ? 'warn' : 'ok') + '">' + E(r.version || '') + '</span><button class="mini-btn" data-core="' + E(r.path) + '">استفاده</button></div>';
  }).join('');
  box.querySelectorAll('[data-core]').forEach(function (b) {
    b.addEventListener('click', async function () { await G(function () { return NG.coreSetPath(b.dataset.core); }, 'مسیر هسته تنظیم شد'); await loadCfg(); coreInfo(); });
  });
}
function renderUpd(u) {
  if (!u) return;
  S.upd = u;
  renderUpdAbout(u);
  const M = { idle: ['—', ''], checking: ['بررسی…', 'warn'], available: ['نسخه جدید', 'ok'], uptodate: ['به‌روز', 'ok'], downloading: ['دانلود…', 'warn'], ready: ['آماده نصب', 'ok'], error: ['خطا', 'bad'] };
  const m = M[u.phase] || ['—', ''], tg = $('updTag');
  if (tg) { tg.textContent = m[0]; tg.className = 'tag ' + m[1]; }
  T('updText', u.error ? u.error : (u.latest ? 'فعلی ' + u.current + ' · جدید ' + u.latest : 'نسخه فعلی ' + u.current));
  SH('btnUpdDownload', u.phase === 'available' && !u.downloading);
  SH('btnUpdInstall', u.phase === 'ready');
  SH('btnUpdCancel', !!u.downloading);
  SH('btnUpdSkip', u.phase === 'available');
  SH('updProgWrap', !!u.downloading || u.phase === 'ready');
  bar($('updBar'), u.percent || 0);
  T('updProgText', u.downloading ? Math.round(u.percent || 0) + '% · ' + fr(u.speed) : (u.phase === 'ready' ? 'دانلود کامل شد' : ''));
}

/* ---------- به‌روزرسانی در «درباره ما» (همان منبع تنظیمات) ---------- */
function renderUpdAbout(u) {
  if (!u || !$('abUpdTag')) return;
  const M = { idle: ['—', ''], checking: ['بررسی…', 'warn'], available: ['نسخه جدید', 'ok'], uptodate: ['به‌روز', 'ok'], downloading: ['دانلود…', 'warn'], ready: ['آماده نصب', 'ok'], error: ['خطا', 'bad'] };
  const m = M[u.phase] || ['—', ''], tg = $('abUpdTag');
  if (tg) { tg.textContent = m[0]; tg.className = 'tag ' + m[1]; }
  const cur = u.current || (S.info && S.info.version) || '—';
  T('abUpdText', u.error ? u.error : (u.latest ? O('نسخه فعلی ' + cur + ' · نسخه جدید ' + u.latest, 'Current ' + cur + ' · new ' + u.latest) : O('نسخه فعلی ' + cur, 'Current version ' + cur)));
  SH('abUpdDownload', u.phase === 'available' && !u.downloading);
  SH('abUpdInstall', u.phase === 'ready');
  SH('abUpdCancel', !!u.downloading);
  SH('abUpdProgWrap', !!u.downloading || u.phase === 'ready');
  bar($('abUpdBar'), u.percent || 0);
  T('abUpdProgText', u.downloading ? Math.round(u.percent || 0) + '% · ' + fr(u.speed) : (u.phase === 'ready' ? 'دانلود کامل شد' : ''));
  const nb = $('abUpdNotes');
  if (nb) { nb.hidden = !u.notes || u.phase === 'idle'; nb.textContent = u.notes || ''; }
}

/* ---------- support ---------- */
function renderSupport() {
  const b = brand();
  T('supSiteUrl', b.website ? b.website.replace(/^https?:\/\//, '') : 'دریافت نشده');
  T('supBotName', b.bot ? (b.bot.indexOf('http') === 0 ? b.bot : '@' + String(b.bot).replace(/^@/, '')) : 'دریافت نشده');
  T('supChatId', b.chat ? String(b.chat).replace(/^https?:\/\//, '') : 'دریافت نشده');
  T('supMail', b.email || 'دریافت نشده');
  const supRaw = (S.remote && S.remote.support) || {};
  const items = (supRaw.items || []).filter(function (x, i, arr) {
    if (!x || !x.label) return false;
    return arr.findIndex(function (y) { return y && y.label === x.label && (y.href || '') === (x.href || ''); }) === i;
  });
  const hoursItem = items.filter(function (x) { return /ساعت/.test(x.label) && x.value; })[0];
  const sup = { hours: hoursItem ? hoursItem.value : '', note: '', items: items };
  const n = $('supportNote');
  if (n) {
    const parts = [];
    if (sup.hours) parts.push('ساعات پاسخگویی: ' + sup.hours);
    if (sup.note) parts.push(sup.note);
    if (!S.remote || !S.remote.remote) parts.push('اطلاعات از سایت دریافت نشد — دکمه «دریافت از سایت» را بزنید.');
    n.textContent = parts.join('\n') || 'برای پشتیبانی از یکی از راه‌های بالا استفاده کنید.';
  }
  sweepUI();
}
function diagTxt(d) {
  if (!d) return '';
  const L = [];
  Object.keys(d).forEach(function (k) { if (k !== 'logs' && k !== 'checks') L.push(k + ': ' + d[k]); });
  if (d.checks && d.checks.length) L.push.apply(L, ['', '--- CHECKS ---'].concat(d.checks));
  if (d.logs && d.logs.length) L.push.apply(L, ['', '--- LOGS ---'].concat(d.logs));
  return L.join('\n');
}

/* ---------- about ---------- */
async function renderAbout() {
  const i = S.info || await G(function () { return NG.appInfo(); });
  if (i) S.info = i;
  const b = brand(), ab = (S.remote && S.remote.about) || {};
  T('aboutTitle', ab.title || b.name); T('brandName', b.name);
  T('aboutVersion', 'v' + ((i && i.version) || '1.4.0'));
  T('brandVersion', 'v' + ((i && i.version) || '1.4.0'));
  T('aboutSubtitle', ab.subtitle || b.tagline || 'کلاینت امن تحریم‌شکن برای ویندوز');
  const pt = $('aboutPortable'); if (pt) { pt.textContent = i && i.portable ? 'نسخه پرتابل' : 'نسخه نصبی'; pt.className = 'tag info'; }
  const en = $('aboutEncrypted'); if (en) { en.textContent = i && i.encrypted ? 'تنظیمات رمزنگاری‌شده' : 'رمزنگاری غیرفعال'; en.className = 'tag ' + (i && i.encrypted ? 'ok' : 'warn'); }
  const src = $('aboutSource'); if (src) { src.textContent = S.remote && S.remote.remote ? 'متصل به سایت' : 'حالت آفلاین'; src.className = 'tag ' + (S.remote && S.remote.remote ? 'ok' : 'warn'); }
  sweepUI();
  const body = $('aboutBody');
  if (body) {
    const txt = String(ab.body || 'NetGozar یک کلاینت امن تحریم‌شکن بر پایه Xray است.');
    body.innerHTML = txt.split(/\n+/).filter(Boolean).map(function (p) { return '<p>' + E(p) + '</p>'; }).join('');
  }
  const fg = $('aboutFeatures');
  if (fg) {
    const feats = Array.isArray(ab.features) ? ab.features : [];
    fg.innerHTML = feats.length ? feats.map(function (f, n) { return '<div class="feature-item"><span class="fi-num">' + (n + 1) + '</span><p>' + E(typeof f === 'string' ? f : (f.text || f.title || '')) + '</p></div>'; }).join('') : '<div class="empty-mini">قابلیتی از سایت دریافت نشد.</div>';
  }
  const cl = Array.isArray(ab.changelog) ? ab.changelog : [];
  SH('changelogCard', !cl.length);
  const clBox = $('aboutChangelog');
  if (clBox && cl.length) {
    clBox.innerHTML = cl.map(function (c) {
      const items = Array.isArray(c.items) ? c.items : (typeof c.items === 'string' ? c.items.split('\n') : []);
      return '<div class="cl-item"><div class="cl-head"><span class="cl-ver">v' + E(c.version || '') + '</span>' + (c.date ? '<span class="cl-date">' + E(c.date) + '</span>' : '') + '</div><ul>' + items.filter(Boolean).map(function (x) { return '<li>' + E(x) + '</li>'; }).join('') + '</ul></div>';
    }).join('');
  }
  const links = Array.isArray(ab.links) ? ab.links : [];
  SH('aboutLinksCard', !links.length);
  const lk = $('aboutLinks');
  if (lk && links.length) {
    lk.innerHTML = links.map(function (l, n) { return '<button class="link-item" data-link="' + n + '">' + ic('link') + '<span>' + E(l.label || l.url) + '</span></button>'; }).join('');
    lk.querySelectorAll('[data-link]').forEach(function (btn) {
      btn.addEventListener('click', function () { const l = links[parseInt(btn.dataset.link)]; if (l && l.url) G(function () { return NG.openExternal(l.url); }); });
    });
  }
}

/* ---------- bindings ---------- */
function bindAll() {
  $$('.nav-item').forEach(function (b) { b.addEventListener('click', function () { go(b.dataset.page); }); });
  $$('[data-goto]').forEach(function (b) { b.addEventListener('click', function () { go(b.dataset.goto); }); });
  ck('btnOpenNav', function () { document.body.classList.toggle('nav-open'); });
  ck('btnLang', function () { setLang(NGI18N.lang === 'en' ? 'fa' : 'en'); });
  const selLang = $('setLanguage');
  if (selLang) selLang.addEventListener('change', function () { setLang(selLang.value); });
  const uiSize = $('uiTextSize');
  if (uiSize) uiSize.addEventListener('change', function () { setUi({ textSize: uiSize.value }); });
  const uiTouch = $('uiTouch');
  if (uiTouch) uiTouch.addEventListener('change', function () { setUi({ touch: uiTouch.checked }); });
  const uiSimple = $('uiSimple');
  if (uiSimple) uiSimple.addEventListener('change', function () {
    setUi({ simple: uiSimple.checked });
    toast(uiSimple.checked ? 'حالت ساده فعال شد' : 'حالت ساده خاموش شد', 'info');
  });
  ck('btnCloseNav', function () { document.body.classList.remove('nav-open'); });
  const sc = $('scrim'); if (sc) sc.addEventListener('click', function () { document.body.classList.remove('nav-open'); });
  document.addEventListener('keydown', function (e) { if (e.key === 'Escape') { document.body.classList.remove('nav-open'); cm('serverModal'); } });
  ck('btnRefreshAll', async function () {
    await loadCfg(); await pullRemote(true); await refreshLic(true); await poll(); await refreshIp(true);
    // اعلان‌ها هم با همان دکمه بروزرسانی شوند
    try { if (hasApi('noticesRefresh')) await NG.noticesRefresh(); } catch (e) {}
    if (LOAD[S.page]) LOAD[S.page]();
    toast('بروزرسانی شد', 'info');
  });
  $$('[data-close-modal]').forEach(function (b) { b.addEventListener('click', function () { cm(b.dataset.closeModal); }); });
  const sm = $('serverModal'); if (sm) sm.addEventListener('click', function (e) { if (e.target === sm) cm('serverModal'); });

  ck('btnPower', toggle); ck('btnConnect', toggle);
  ck('btnBest', async function () {
    if (S.busy) return; S.busy = true; renderConn();
    toast('یافتن سریع‌ترین سرور…', 'info');
    try { await NG.connectBest([]); setTimeout(function () { refreshIp(true); }, 1800); } catch (e) { toast(e.message, 'error'); }
    finally { S.busy = false; await poll(); }
  });
  ck('btnSpeed', async function () {
    const b = $('btnSpeed'); if (b) b.disabled = true;
    toast('تست سرعت از داخل تونل…', 'info');
    try {
      const r = await NG.speedTest();
      if (r && r.error) toast(r.error, 'error');
      else if (r) renderSpeed(r);
    } catch (e) { toast(e.message, 'error'); }
    finally { if (b) b.disabled = false; }
  });
  ck('btnQuality', async function () {
    const b = $('btnQuality'); if (b) b.disabled = true;
    try {
      const r = await NG.speedTest();
      if (r && r.error) toast(r.error, 'error'); else if (r) renderSpeed(r);
    } catch (e) { toast(e.message, 'error'); }
    finally { if (b) b.disabled = false; }
  });
  ck('btnSmart', async function () {
    const cur = ((S.cfg && S.cfg.routingMode) || 'smart') === 'smart' ? 'global' : 'smart';
    await NG.saveConfig({ routingMode: cur });
    S.cfg = await loadCfg();
    renderConn();
    const connected = S.st && S.st.connected;
    toast(cur === 'smart' ? 'حالت هوشمند فعال شد' : 'حالت سراسری فعال شد', 'success');
    if (connected && confirm('برای اعمال حالت جدید، اتصال یک بار قطع و وصل شود؟')) {
      await G(function () { return NG.disconnect(); });
      await poll();
      await new Promise(function (r) { setTimeout(r, 800); });
      const keep = S.st && S.st.server && S.st.server.id;
      await G(function () { return NG.connectBest(keep ? [keep] : []); });
      await poll();
    }
  });
  ck('btnIpRefresh', async function () { toast('تشخیص مجدد IP…', 'info'); await refreshIp(true); toast('بروزرسانی شد', 'success'); });
  ck('btnQuotaRefresh', function () { refreshLic(true); });
  ck('btnBuyTraffic', function () { go('license'); });
  ck('btnSyncCloud', cloudSync);

  ck('btnAddServer', async function () {
    const raw = V('srvLink').trim(), out = $('addServerResult');
    if (!raw) { toast('لینک را وارد کن.', 'warn'); return; }
    const lines = raw.split(/\r?\n/).map(function (x) { return x.trim(); }).filter(Boolean);
    const c = S.cfg || await loadCfg();
    let ok = 0; const fails = [];
    for (const l of lines) {
      try { const s = await NG.parseServer(l); if (s && s.address) { c.servers.push(s); ok++; } else fails.push(l.slice(0, 30)); }
      catch (e) { fails.push(e.message); }
    }
    if (!ok) { if (out) out.textContent = 'هیچ لینک معتبری نبود. ' + (fails[0] || ''); toast('لینک معتبری پیدا نشد.', 'error'); return; }
    if (!c.activeServerId) c.activeServerId = c.servers[0].id;
    await saveCfg({ servers: c.servers, activeServerId: c.activeServerId }, true);
    SV('srvLink', '');
    if (out) out.textContent = ok + ' سرور اضافه شد' + (fails.length ? ' (' + fails.length + ' نامعتبر)' : '');
    renderServers(); toast(ok + ' سرور اضافه شد', 'success');
  });
  ck('btnPasteLink', async function () { try { SV('srvLink', await navigator.clipboard.readText()); toast('چسبانده شد', 'info'); } catch (e) { toast('دسترسی به کلیپ‌بورد نیست', 'error'); } });
  ck('btnImportFile', function () { pickFile('.txt,.json,.conf', function (t) { SV('srvLink', t); toast('فایل خوانده شد — «افزودن» را بزن', 'info'); }); });
  ck('btnPingAll', async function () {
    const l = sortedSrv(); if (!l.length) return;
    toast('پینگ ' + l.length + ' سرور…', 'info');
    const q = l.slice();
    await Promise.all(Array.from({ length: 6 }, async function () {
      while (q.length) {
        const s = q.shift();
        try { const ms = await NG.pingServer(s); const h = S.ping[s.id] = S.ping[s.id] || { hist: [] }; h.last = ms; if (ms != null) { h.hist.push(ms); if (h.hist.length > 20) h.hist.shift(); } } catch (e) {}
      }
    }));
    SV('serverSort', 'ping'); renderServers(); toast('پینگ همه انجام شد — مرتب بر اساس کمترین پینگ', 'success');
  });
  ck('btnSpeedAll', async function () { SH('speedAllWrap', true); SH('btnCancelSpeedAll', true); bar($('speedAllBar'), 0); T('speedAllText', 'شروع…'); await G(function () { return NG.speedTestAll([]); }); SH('btnCancelSpeedAll', false); });
  ck('btnCancelSpeedAll', async function () { await NG.cancelSpeedAll(); SH('btnCancelSpeedAll', false); });
  const chips = $('srvGroupChips');
  if (chips && !chips._b) {
    chips._b = 1;
    chips.addEventListener('click', function (e) {
      const more = e.target.closest('[data-gmenu]');
      if (more) { groupMenu(more.getAttribute('data-gmenu')); return; }
      const f = e.target.closest('[data-gfilter]');
      if (f) { SV('serverGroupFilter', f.getAttribute('data-gfilter')); renderServers(); }
    });
  }
  ck('btnGroupNew', function () {
    askDlg({ title: 'گروه جدید', label: 'نام گروه', ok: 'ساخت' }).then(function (n) {
      if (!n) return;
      createGroup(n).then(function (g) { if (g) { renderServers(); toast('گروه ساخته شد', 'success'); } });
    });
  });
  ck('btnGroupPickNew', function () {
    askDlg({ title: 'گروه جدید', label: 'نام گروه', ok: 'ساخت و انتقال' }).then(function (n) {
      if (!n) return;
      const ids = S._pickIds || [];
      createGroup(n).then(function (g) {
        if (!g) return;
        cm('groupModal');
        if (ids.length) moveServersToGroup(ids, g.id).then(function () { toast('گروه ساخته شد و سرورها منتقل شدند', 'success'); });
        else { renderServers(); toast('گروه ساخته شد', 'success'); }
      });
    });
  });
  ck('btnClearServers', async function () { if (!confirm('همه سرورها حذف شوند؟')) return; await saveCfg({ servers: [], activeServerId: null }, true); renderServers(); toast('پاک شد', 'info'); });
  on('serverSearch', 'input', dbz(renderServers, 250));
  on('serverSort', 'change', renderServers);
  on('serverGroupFilter', 'change', renderServers);
  ck('btnSaveServerEdit', async function () {
    const c = S.cfg || await loadCfg(), s = findSrv(S.eid); if (!s) return;
    Object.keys(EMAP).forEach(function (k) { s[EMAP[k]] = V(k).trim(); });
    s.port = parseInt(V('edPort')) || s.port; s.alterId = parseInt(V('edAlterId')) || 0;
    s.allowInsecure = CH('edInsecure'); s.favorite = CH('edFavorite'); s.customName = true;
    const gid = V('edGroupSel');
    if (gid && gid !== '__new') s.groupId = gid; else if (!gid) delete s.groupId;
    if (s.type === 'trojan') s.password = s.uuid;
    await saveCfg({ servers: c.servers }, true);
    cm('serverModal'); renderServers(); toast('ویرایش شد', 'success');
  });

  const si = $('serialInput');
  if (si) { si.addEventListener('input', function () { si.value = fmtSerial(si.value); }); si.addEventListener('keydown', function (e) { if (e.key === 'Enter') activateSerial('serialInput', 'serialMsg'); }); }
  ck('btnSerialActivate', function () { activateSerial('serialInput', 'serialMsg'); });
  ck('btnSerialBot', openBot);
  ck('btnCloudSync', cloudSync);
  ck('btnCloudCopy', async function () { const u = await NG.licenseSubUrl(); if (u) cp(u, 'لینک کپی شد'); });
  ck('btnCloudRemove', async function () { if (!confirm('سرورهای تحریم‌شکن حذف شوند؟')) return; await G(function () { return NG.cloudRemove(); }, 'حذف شد'); await loadCfg(); renderSubs(); renderServers(); });
  ck('btnAddSub', function () { addSubFlow(false); });
  ck('btnTestSub', function () { addSubFlow(true); });
  ck('btnUpdateAllSubs', async function () { await G(function () { return NG.updateAllSubs(); }, 'همه بروزرسانی شدند'); await loadCfg(); renderSubs(); renderServers(); });

  ck('btnApplyDns', async function () {
    const p1 = V('dnsP1').trim(), p2 = V('dnsP2').trim();
    if (!p1) { toast('DNS اول را وارد کن.', 'warn'); return; }
    await G(function () { return NG.setDns({ mode: 'custom', name: 'سفارشی', primary: p1, secondary: p2 }); }, 'DNS اعمال شد');
    await loadCfg(); renderDnsPage();
  });
  ck('btnResetDns', async function () { await G(function () { return NG.resetDns(); }, 'پیش‌فرض شد'); await loadCfg(); renderDnsPage(); });
  ck('btnFlushDns', function () { G(function () { return NG.flushDns(); }, 'کش پاک شد'); });
  on('adapterSelect', 'change', function () { saveCfg({ selectedAdapter: V('adapterSelect') || null }, true); });
  (function bindDnsToolbar() {
    const q = $('dnsSearch');
    if (q && !q._b) { q._b = 1; q.addEventListener('input', function () { DNSV.q = q.value; renderDnsGroups(); }); }
    const h = $('dnsHealthyOnly');
    if (h && !h._b) { h._b = 1; h.addEventListener('change', function () { DNSV.healthy = h.checked; renderDnsGroups(); }); }
    const mt = $('btnDnsManualToggle');
    if (mt && !mt._b) {
      mt._b = 1;
      mt.addEventListener('click', function () {
        const box = $('dnsManual'); if (!box) return;
        box.hidden = !box.hidden;
        mt.querySelector('span') && (mt.querySelector('span').textContent = box.hidden ? 'نمایش' : 'بستن');
      });
    }
    const pst = $('btnDnsPaste');
    if (pst && !pst._b) {
      pst._b = 1;
      pst.addEventListener('click', function () {
        navigator.clipboard.readText().then(function (t) {
          const m = String(t || '').match(/(\d{1,3}(?:\.\d{1,3}){3})/g) || [];
          if (m[0]) SV('dnsP1', m[0]);
          if (m[1]) SV('dnsP2', m[1]);
          toast(m.length ? 'آدرس‌ها چسبانده شد' : 'آدرس DNS در متن نبود', m.length ? 'success' : 'warn');
        }).catch(function () { toast('دسترسی به کلیپ‌بورد نیست', 'error'); });
      });
    }
  })();
  ck('btnTestAllDns', async function () {
    if (S.dnsBusy) return;
    S.dnsBusy = true; S.dns = {};
    SH('dnsProgWrap', true); bar($('dnsProgBar'), 0);
    const l = allDnsProviders();
    T('dnsProgText', '0/' + l.length); renderDnsGroups();
    let dn = 0; const q = l.slice();
    await Promise.all(Array.from({ length: 8 }, async function () {
      while (q.length) { const p = q.shift(); S.dns[p.id] = await dnsOne(p); dn++; bar($('dnsProgBar'), dn / l.length * 100); T('dnsProgText', dn + '/' + l.length); renderDnsGroups(); }
    }));
    S.dnsBusy = false; $('dnsGroups')._s = true; saveDnsCache(); renderDnsGroups();
    toast('تست DNS کامل شد', 'success');
  });
  ck('btnSortDns', function () { DNSV.sort = !DNSV.sort; $('btnSortDns') && $('btnSortDns').classList.toggle('on', DNSV.sort); renderDnsGroups(); });
  ck('btnBestDns', async function () {
    const l = allDnsProviders().map(function (p) { return { p: p, r: S.dns[p.id] }; }).filter(function (x) { return x.r && x.r.latency != null; });
    if (!l.length) { toast('اول تست DNS را اجرا کن.', 'warn'); return; }
    l.sort(function (a, b) { return dsc(a.r) - dsc(b.r); });
    const b = l[0].p, cur = (S.cfg && S.cfg.dns) || {};
    const before = (S.cfg.dnsProviders || []).concat(S.cfg.dnsOwn || []).find(function (x) { return x.primary === cur.primary; });
    const bRes = before ? S.dns[before.id] : null;
    await G(function () { return NG.setDns({ mode: 'provider', name: b.name, primary: b.primary, secondary: b.secondary }); }, 'بهترین DNS: ' + b.name);
    await loadCfg(); renderDnsPage();
    const msg = (bRes && bRes.latency != null)
      ? ('از ' + bRes.latency + 'ms به ' + l[0].r.latency + 'ms')
      : (b.name + ' · ' + l[0].r.latency + 'ms');
    toast(msg, 'success');
  });

  /* DNS خودکار: تست و اعمال بهترین با یک کلیک */
  ck('btnAutoDns', async function () {
    if (S.dnsBusy) return;
    const b = $('btnAutoDns'); if (b) b.disabled = true;
    S.dnsBusy = true;
    try {
      SH('dnsProgWrap', true); bar($('dnsProgBar'), 0);
      const l = allDnsProviders();
      let dn = 0; const q = l.slice();
      T('dnsProgText', '0/' + l.length);
      await Promise.all(Array.from({ length: 8 }, async function () {
        while (q.length) {
          const p = q.shift(); S.dns[p.id] = await dnsOne(p); dn++;
          bar($('dnsProgBar'), l.length ? dn / l.length * 100 : 100);
          T('dnsProgText', dn + '/' + l.length);
        }
      }));
      saveDnsCache();
      const ok = l.map(function (p) { return { p: p, r: S.dns[p.id] }; }).filter(function (x) { return x.r && x.r.latency != null; });
      if (!ok.length) { toast('هیچ DNS پاسخ نداد', 'error'); return; }
      ok.sort(function (a, b2) { return dsc(a.r) - dsc(b2.r); });
      const best = ok[0];
      await G(function () { return NG.setDns({ mode: 'provider', name: best.p.name, primary: best.p.primary, secondary: best.p.secondary }); });
      await loadCfg(); renderDnsPage();
      toast('بهترین: ' + best.p.name + ' · ' + best.r.latency + 'ms', 'success');
    } catch (e) { toast(e.message, 'error'); }
    finally { S.dnsBusy = false; if (b) b.disabled = false; $('dnsGroups')._s = true; renderDnsGroups(); }
  });

  /* افزودن DNS اختصاصی */
  ck('btnAddDns', async function () {
    const name = V('dnsNewName').trim(), p1 = V('dnsNewP1').trim(), p2 = V('dnsNewP2').trim();
    if (!/^\d{1,3}(\.\d{1,3}){3}$/.test(p1)) { toast('آدرس DNS نامعتبر است', 'warn'); return; }
    if (p2 && !/^\d{1,3}(\.\d{1,3}){3}$/.test(p2)) { toast('آدرس DNS دوم نامعتبر است', 'warn'); return; }
    const own = ((S.cfg && S.cfg.dnsOwn) || []).concat([{
      id: 'own-' + Date.now().toString(36), name: name || 'DNS من', primary: p1, secondary: p2,
      tag: 'اختصاصی', category: 'public'
    }]);
    await saveCfg({ dnsOwn: own }, true);
    S.cfg.dnsOwn = own;
    SV('dnsNewName', ''); SV('dnsNewP1', ''); SV('dnsNewP2', '');
    renderDnsPage(); toast('DNS اضافه شد', 'success');
  });
  on('dnsHealthyOnly', 'change', renderDnsGroups);

  $$('#routingMode button').forEach(function (b) {
    b.addEventListener('click', async function () {
      $$('#routingMode button').forEach(function (x) { x.classList.remove('active'); });
      b.classList.add('active'); await saveCfg(await collectRouting(), true); renderRouting();
    });
  });
  $$('[data-preset]').forEach(function (i) { i.addEventListener('change', async function () { await saveCfg(await collectRouting(), true); }); });
  ['secureDnsEnabled', 'blockQuic', 'secureDnsProvider', 'secureDnsCustom'].forEach(function (id) { on(id, 'change', async function () { await saveCfg(await collectRouting(), true); }); });
  ck('btnSaveRules', async function () { await saveCfg(await collectRouting()); renderRouting(); });
  ck('btnReconnectRules', async function () {
    await saveCfg(await collectRouting(), true);
    if (S.st && S.st.connected) {
      const c = S.cfg, s = (c.servers || []).find(function (x) { return x.id === c.activeServerId; }) || c.servers[0];
      if (s) { await G(function () { return NG.connect(s); }, 'اتصال مجدد با قوانین جدید'); await poll(); }
    } else toast('ذخیره شد — هنگام اتصال اعمال می‌شود.', 'info');
  });
  ck('btnRulesImport', async function () { const r = await G(function () { return NG.rulesImport(); }); if (r) { await loadCfg(); renderRouting(); } });
  ck('btnRulesExport', function () { G(function () { return NG.rulesExport(); }, 'خروجی گرفته شد'); });

  /* sanctioned sites */
  ck('btnSanAdd', async function () {
    const arr = parseBulk(V('sanBulk'));
    if (!arr.length) { toast('آدرس معتبری وارد نشده', 'warn'); return; }
    const before = S.san.length;
    S.san = uniq(S.san.concat(arr));
    const added = S.san.length - before;
    const out = $('sanResult');
    if (out) out.textContent = arr.length + ' مورد بررسی شد · ' + added + ' جدید · ' + (arr.length - added) + ' تکراری';
    SV('sanBulk', '');
    await persistSan(added + ' سایت اضافه شد');
  });
  ck('btnSanPaste', async function () { try { SV('sanBulk', await navigator.clipboard.readText()); toast('چسبانده شد — «افزودن به لیست» را بزن', 'info'); } catch (e) { toast('دسترسی به کلیپ‌بورد نیست', 'error'); } });
  ck('btnSanTxt', function () { pickFile('.txt,.list,.conf,.csv,text/plain', function (t) { sanImportText(t, 'TXT'); }); });
  ck('btnSanJson', function () {
    pickFile('.json,application/json', function (t) {
      let d; try { d = JSON.parse(t); } catch (e) { toast('فایل JSON معتبر نیست', 'error'); return; }
      const arr = fromJson(d);
      if (!arr.length) { toast('در این JSON آدرس معتبری پیدا نشد', 'warn'); return; }
      const before = S.san.length;
      S.san = uniq(S.san.concat(arr));
      const added = S.san.length - before;
      const out = $('sanResult');
      if (out) out.textContent = 'JSON: ' + arr.length + ' مورد خوانده شد · ' + added + ' جدید';
      persistSan(added + ' سایت اضافه شد');
    });
  });
  ck('btnSanExpTxt', function () {
    if (!S.san.length) { toast('لیست خالی است', 'warn'); return; }
    download('netgozar-sanctioned.txt', S.san.map(sanDisplay).join('\n'), 'text/plain');
  });
  ck('btnSanExpJson', function () {
    if (!S.san.length) { toast('لیست خالی است', 'warn'); return; }
    download('netgozar-sanctioned.json', JSON.stringify({ app: 'NetGozar', exportedAt: new Date().toISOString(), count: S.san.length, sanctionSites: S.san, sites: S.san.map(sanDisplay) }, null, 2), 'application/json');
  });
  ck('btnSanFetch', async function () {
    const d = await pullRemote(true);
    const arr = d ? fromJson(d.sanctionSites ? d : (d.sanctioned ? d : (d.sites ? d : null))) : [];
    if (!arr.length) { toast('لیستی از سایت دریافت نشد', 'warn'); return; }
    const before = S.san.length;
    S.san = uniq(S.san.concat(arr));
    await persistSan((S.san.length - before) + ' سایت جدید از سرور دریافت شد');
  });
  ck('btnSanClear', async function () {
    if (!S.san.length) { toast('لیست خالی است', 'warn'); return; }
    if (!confirm('همه ' + S.san.length + ' سایت تحریمی حذف شوند؟')) return;
    S.san = []; await persistSan('لیست پاک شد');
  });
  on('sanSearch', 'input', dbz(function () { S.sanQ = V('sanSearch').trim(); S.sanCap = 200; renderSanction(); }, 220));
  ck('btnSanMore', function () { S.sanCap += 300; renderSanction(); });

  /* gaming */
  on('gameModeToggle', 'change', async function () {
    // DNS بازی و بازگردانی آن، در فرایند اصلی انجام می‌شود
    if (CH('gameModeToggle')) {
      await G(function () { return NG.gamingActivate(S.gk); }, 'حالت بازی فعال شد');
      startMon();
    } else {
      await G(function () { return NG.gamingDeactivate(); }, 'حالت بازی خاموش شد');
      stopMon();
    }
    await loadCfg(); renderGaming();
    if (S.st && S.st.connected) toast('برای اعمال کامل دوباره وصل شو.', 'warn');
  });
  ck('btnReloadGames', renderGaming);
  ck('btnStartMonitor', function () { startMon(); SH('btnStartMonitor', false); SH('btnStopMonitor', true); toast('پایش شروع شد', 'info'); });
  ck('btnStopMonitor', function () { stopMon(); SH('btnStartMonitor', true); SH('btnStopMonitor', false); toast('پایش متوقف شد', 'info'); });

  /* DNS بازی */
  $$('[data-gdm]').forEach(function (b) {
    b.addEventListener('click', async function () {
      const m = b.getAttribute('data-gdm');
      if (m === 'custom') {
        S.gameDnsMode = 'custom';
        const c = S.cfg || {}, gd = c.gameDns || {};
        $$('[data-gdm]').forEach(function (x) { x.classList.toggle('on', x.getAttribute('data-gdm') === 'custom'); });
        SH('gameDnsCustom', true);
        SV('gameDnsP1', gd.primary || '');
        SV('gameDnsP2', gd.secondary || '');
        return;
      }
      S.gameDnsMode = m;
      await saveGameDns(m);
    });
  });
  ck('btnGameDnsTest', async function () {
    const host = V('gameDnsP1').trim(), out = $('gameDnsResult');
    if (!/^\d{1,3}(\.\d{1,3}){3}$/.test(host)) { toast('آدرس DNS اول را درست وارد کن', 'warn'); return; }
    if (out) out.textContent = 'در حال تست…';
    const r = await G(function () { return NG.gamingTestDns({ primary: host }); });
    if (!out) return;
    out.textContent = r && r.latency != null ? ('پاسخ داد — ' + r.latency + ' ms') : 'پاسخ نداد';
    out.className = 'game-dns-result ' + (r && r.latency != null ? 'ok' : 'bad');
  });
  ck('btnGameDnsSave', function () { saveGameDns('custom'); });

  /* بازی دلخواه: پنل کوچک + انتخاب ایموجی */
  ck('btnCustomGame', function () {
    const pnl = $('customGamePanel');
    if (pnl) { pnl.hidden = !pnl.hidden; if (!pnl.hidden) pnl.scrollIntoView({ behavior: 'smooth', block: 'nearest' }); }
  });
  ck('btnCloseCustomGame', function () { SH('customGamePanel', false); });
  (function emojiPicker() {
    const box = $('emojiChoices'), input = $('cgEmoji');
    if (!box || !input) return;
    const list = ['🎯', '🎮', '🕹️', '⚔️', '🛡️', '🏆', '🚀', '👾', '🎲', '⚽', '🏎️', '🃏'];
    box.innerHTML = list.map(function (e) { return '<button type="button" class="emoji-btn" data-em="' + e + '">' + e + '</button>'; }).join('');
    box.querySelectorAll('[data-em]').forEach(function (b) {
      b.addEventListener('click', function () { input.value = b.getAttribute('data-em'); box.querySelectorAll('.emoji-btn').forEach(function (x) { x.classList.remove('on'); }); b.classList.add('on'); });
    });
  })();
  ck('btnGamePingTest', async function () {
    const box = $('gameResult');
    if (box) box.innerHTML = '<div class="empty-mini">در حال تست…</div>';
    let r; try { r = await pingSelected(5); } catch (e) { toast(e.message, 'error'); return; }
    if (!box) return;
    const co = lcol(lc(r.latency));
    const vd = r.score == null ? 'ناموفق' : r.score < 45 ? 'عالی برای بازی' : r.score < 90 ? 'قابل قبول' : r.score < 160 ? 'متوسط' : 'ضعیف';
    box.innerHTML =
      '<div class="gr-row"><span>سرور</span><b>' + E(r.server) + '</b></div>' +
      '<div class="gr-row"><span>میانگین پینگ</span><b style="color:' + co + '">' + (r.latency == null ? '—' : r.latency) + ' ms</b></div>' +
      '<div class="gr-row"><span>Jitter</span><b>' + (r.jitter == null ? '—' : r.jitter) + ' ms</b></div>' +
      '<div class="gr-row"><span>Lag Score</span><b style="color:' + co + '">' + (r.score == null ? '—' : r.score) + '</b></div>' +
      '<div class="gr-row"><span>نمونه‌ها</span><b>' + ((r.samples || []).map(function (x) { return x == null ? '×' : x; }).join(' · ') || '—') + '</b></div>' +
      '<div class="gr-row"><span>نتیجه</span><b style="color:' + co + '">' + vd + '</b></div>';
  });
  ck('btnAddGameServer', async function () {
    const host = V('gsHost').trim(), port = parseInt(V('gsPort')) || 443, name = V('gsName').trim() || host;
    if (!host) { toast('آدرس سرور لازم است.', 'warn'); return; }
    const c = S.cfg || await loadCfg();
    if (BUILTIN_GAMES[S.gk]) {
      c.gameServers = c.gameServers || {};
      c.gameServers[S.gk] = (c.gameServers[S.gk] || []).concat([{ name: name, host: host, port: port }]);
      await saveCfg({ gameServers: c.gameServers }, true);
    } else {
      const cg = (c.customGames || []).find(function (x) { return x.id === S.gk; });
      if (!cg) { toast('بازی یافت نشد', 'error'); return; }
      cg.servers = (cg.servers || []).concat([{ name: name, host: host, port: port }]);
      await saveCfg({ customGames: c.customGames }, true);
    }
    SV('gsHost', ''); SV('gsName', ''); renderGaming(); toast('سرور اضافه شد', 'success');
  });
  ck('btnAddCustomGame', async function () {
    const name = V('cgName').trim();
    if (!name) { toast('نام بازی لازم است.', 'warn'); return; }
    const host = V('cgHost').trim(), port = parseInt(V('cgPort')) || 443;
    const c = S.cfg || await loadCfg(), id = 'cg-' + Date.now().toString(36);
    c.customGames = (c.customGames || []).concat([{ id: id, name: name, emoji: V('cgEmoji').trim() || '🎯', servers: host ? [{ name: name + ' سرور', host: host, port: port }] : [] }]);
    await saveCfg({ customGames: c.customGames }, true);
    SV('cgName', ''); SV('cgHost', ''); S.gk = id; S.gsel = 0; renderGaming(); toast('بازی اضافه شد', 'success');
  });

  /* license */
  ck('btnCopySerial', function () { cp((S.lic && S.lic.serial) || '', 'سریال کپی شد'); });
  ck('btnLicRefresh', async function () { await refreshLic(true); toast('بروزرسانی شد', 'info'); });
  ck('btnLicBuy', function () {
    const c = $('purchaseGuide');
    if (c) c.scrollIntoView({ behavior: 'smooth', block: 'start' });
  });
  ck('btnLicBot', openBot); ck('btnBuyOpenBot', openBot);
  ck('btnNetCheck', async function () {
    const box = $('licNetSteps'), b = $('btnNetCheck');
    if (!hasApi('netCheck')) { toast('بررسی اتصال در این نسخه نیست', 'warn'); return; }
    if (b) b.disabled = true;
    if (box) { box.hidden = false; box.innerHTML = '<div class="empty-mini">در حال بررسی…</div>'; }
    try {
      const r = await NG.netCheck();
      if (box) box.innerHTML = renderNetSteps(r);
      toast((r && r.summary) || 'بررسی تمام شد', r && r.ok ? 'success' : 'warn');
    } catch (e) { if (box) box.innerHTML = '<div class="quota-warn bad">بررسی ناموفق بود</div>'; }
    finally { if (b) b.disabled = false; }
  });
  ck('btnReloadPlans', async function () { await pullRemote(true); await orderCatalog(true); renderPurchase(); toast('پلن‌ها بروزرسانی شد', 'success'); });
  ck('btnCopyCard', function () { cp((($('payCard') || {}).textContent) || '', 'شماره کارت کپی شد'); });
  /* سفارش و رسید از داخل برنامه */
  ck('btnBuyCustom', buyCustom);
  ck('btnPayClose', function () { const p = $('payPanel'); if (p) p.hidden = true; ORD.cur = null; ORD.file = null; });
  ck('btnPickReceipt', function () { const f = $('rcFile2'); if (f) f.click(); });
  ck('btnSendReceipt', sendReceipt);
  ck('btnOrdersRefresh', function () { renderOrderList(); });
  ck('btnCopyCard2', function () { cp((($('payCard2') || {}).textContent) || '', 'شماره کارت کپی شد'); });
  ck('btnOrderActivate', function () {
    go('license');
    setTimeout(function () { const i = $('licNewSerial'); if (i) { i.focus(); i.scrollIntoView({ behavior: 'smooth', block: 'center' }); } }, 200);
  });
  const cg = $('customGb'); if (cg) cg.addEventListener('input', renderCustomBuy);
  const rf = $('rcFile2'); if (rf) rf.addEventListener('change', function () { pickReceiptFile(rf.files && rf.files[0]); });
  const drop = $('rcDrop');
  if (drop) {
    ['dragenter', 'dragover'].forEach(function (ev) { drop.addEventListener(ev, function (e) { e.preventDefault(); drop.classList.add('hot'); }); });
    ['dragleave', 'dragend', 'drop'].forEach(function (ev) { drop.addEventListener(ev, function (e) { e.preventDefault(); drop.classList.remove('hot'); }); });
    drop.addEventListener('drop', function (e) {
      const f = e.dataTransfer && e.dataTransfer.files && e.dataTransfer.files[0];
      if (f) pickReceiptFile(f);
    });
  }
  ck('btnLicDeactivate', async function () { if (!confirm('از سریال خارج شوید؟ سرورهای تحریم‌شکن حذف می‌شوند.')) return; await G(function () { return NG.licenseDeactivate(); }, 'خارج شدی'); await loadCfg(); await refreshLic(true); renderServers(); });
  const lns = $('licNewSerial');
  if (lns) { lns.addEventListener('input', function () { lns.value = fmtSerial(lns.value); }); lns.addEventListener('keydown', function (e) { if (e.key === 'Enter') $('btnLicChange').click(); }); }
  ck('btnLicChange', async function () {
    const raw = V('licNewSerial').trim().toUpperCase();
    if (!/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/.test(raw)) { toast('فرمت سریال درست نیست.', 'error'); return; }
    try { await NG.licenseActivate(raw); toast('سریال جدید فعال شد', 'success'); SV('licNewSerial', ''); await loadCfg(); await refreshLic(true); renderServers(); }
    catch (e) { toast(e.message, 'error'); }
  });

  ck('btnDoctorRun', runDoctor);
  ck('btnSecTest', runSecTest);
  ck('btnConnHistClear', async function () {
    S.cfg = await saveCfg({ connLog: [] }, true);
    renderConnHist(); toast('تاریخچه پاک شد', 'info');
  });
  ck('btnDoctorFixAll', async function () {
    const rows = await G(function () { return NG.doctor(); }); if (!rows) return;
    for (const f of rows.filter(function (r) { return r.fix; })) { try { await NG.doctorFix(f.id); } catch (e) { toast(f.title + ': ' + e.message, 'warn'); } }
    await loadCfg(); runDoctor(); toast('رفع خودکار انجام شد', 'success');
  });

  on('logLevel', 'change', renderLogs);
  on('logSearch', 'input', dbz(renderLogs, 220));
  ck('btnCopyLogs', function () { cp(S.logs.map(function (l) { return '[' + l.time + '] ' + l.level + ': ' + l.message; }).join('\n'), 'کپی شد'); });
  ck('btnSaveLogs', function () { G(function () { return NG.saveLogs(); }, 'ذخیره شد'); });
  ck('btnExportXray', function () { G(function () { return NG.exportXrayConfig(); }, 'کانفیگ ذخیره شد'); });
  ck('btnClearLogs', function () { S.logs = []; renderLogs(); });

  ck('btnRelaunchAdmin', function () { G(function () { return NG.relaunchAdmin(); }, 'در حال اجرای مجدد با دسترسی مدیر…'); });
  ck('btnRoRefresh', async function () { const d = await pullRemote(true); renderReadonly(); toast(d && d.remote ? 'از سایت دریافت شد' : 'سرور پاسخ نداد', d && d.remote ? 'success' : 'warn'); });
  ck('btnSaveSettings', async function () {
    const c = S.cfg || await loadCfg();
    await saveCfg({
      systemProxy: CH('setSystemProxy'), killSwitch: CH('setKillSwitch'),
      autoConnect: CH('setAutoConnect'), autoSwitch: CH('setAutoSwitch'),
      watchdog: { enabled: CH('setWatchdog'), intervalSec: parseInt(V('setWatchdogSec')) || 30 },
      ks: { allowLan: CH('ksAllowLan'), strict: CH('ksStrict'), allowedApps: (c.ks && c.ks.allowedApps) || [] },
      socksPort: parseInt(V('setSocksPort')) || 10808,
      httpPort: parseInt(V('setHttpPort')) || 10809,
      apiPort: parseInt(V('setApiPort')) || 10810,
      speedConcurrency: Math.max(1, Math.min(5, parseInt(V('setConcurrency')) || 3)),
      autoStart: CH('setAutoStart'), startMinimized: CH('setStartMin'), notifications: CH('setNotify'),
      requireLicense: false,
      usageReportInterval: Math.max(60, parseInt(V('setUsageInterval')) || 120),
      hotkeys: { window: V('hkWindow').trim(), connect: V('hkConnect').trim() },
      updateAutoCheck: CH('setUpdAutoCheck'), updateAutoDownload: CH('setUpdAutoDownload'), installOnExit: CH('setUpdInstallOnExit'),
      ui: { textSize: V('uiTextSize') || 'normal', touch: CH('uiTouch'), simple: CH('uiSimple') }
    });
    applyUi();
  });
  ck('btnKsAddApp', async function () {
    const c = S.cfg || await loadCfg();
    const p = await G(function () { return NG.pickExe(); }); if (!p) return;
    c.ks = c.ks || { allowLan: true, strict: false, allowedApps: [] };
    c.ks.allowedApps = Array.from(new Set((c.ks.allowedApps || []).concat([p])));
    await saveCfg({ ks: c.ks }, true); renderKsApps();
  });
  ck('btnCorePick', async function () { const r = await G(function () { return NG.corePick(); }); if (r) { await loadCfg(); coreInfo(); } });
  ck('btnCoreApply', async function () { const p = V('xrayPathView').trim(); if (!p) { toast('مسیر خالی است.', 'warn'); return; } await G(function () { return NG.coreSetPath(p); }, 'اعمال شد'); await loadCfg(); coreInfo(); });
  ck('btnCoreSearch', async function () { SH('btnCoreSearchCancel', true); await G(function () { return NG.coreSearch(); }); SH('btnCoreSearchCancel', false); await loadCfg(); coreInfo(); });
  ck('btnCoreSearchCancel', function () { G(function () { return NG.coreSearchCancel(); }, 'لغو شد'); });
  ck('btnCoreTest', async function () { const v = await G(function () { return NG.coreVersion(); }); toast(v ? 'سالم — ' + v : 'هسته اجرا نشد', v ? 'success' : 'error'); });
  ck('btnCoreFolder', function () { G(function () { return NG.coreOpenFolder(); }); });
  /* به‌روزرسانی در صفحهٔ درباره ما */
  ck('abUpdCheck', function () {
    toast('در حال بررسی نسخه…', 'info');
    G(function () { return NG.checkUpdate(); }).then(function () { return NG.updateState(); }).then(renderUpd);
  });
  ck('abUpdDownload', function () { G(function () { return NG.downloadUpdate(); }, 'دانلود شروع شد'); });
  ck('abUpdInstall', function () { G(function () { return NG.installUpdate(); }); });
  ck('abUpdCancel', function () { G(function () { return NG.cancelUpdate(); }, 'لغو شد'); });
  ck('abUpdSite', function () {
    const u = S.upd || {};
    const url = (u.url && u.url.replace(/[^/]*$/, '')) || ((S.remote && S.remote.latest && S.remote.latest.url) ? '' : '');
    G(function () { return NG.openExternal(url || 'https://netgozar.top'); });
  });
  ck('btnBackupExport', function () { G(function () { return NG.backupExport(); }, 'پشتیبان ذخیره شد'); });
  ck('btnBackupImport', async function () { const r = await G(function () { return NG.backupImport(); }, 'بازیابی شد'); if (r) { await loadCfg(); renderSettings(); renderServers(); } });
  ck('btnOpenData', function () { G(function () { return NG.openDataFolder(); }); });

  ck('btnReloadBrand', async function () { const d = await pullRemote(true); renderSupport(); toast(d && d.remote ? 'از سایت دریافت شد' : 'سرور پاسخ نداد', d && d.remote ? 'success' : 'warn'); });
  ck('supSite', function () { const u = brand().website; if (u) G(function () { return NG.openExternal(u); }); else toast('از سایت دریافت نشده', 'warn'); });
  ck('supBot', openBot);
  ck('supChat', function () { const u = brand().chat; if (u) G(function () { return NG.openExternal(u); }); else toast('آیدی پشتیبانی از سایت دریافت نشده', 'warn'); });
  ck('supEmail', function () { const u = brand().email; if (u) G(function () { return NG.openExternal('mailto:' + u); }); else toast('از سایت دریافت نشده', 'warn'); });
  ck('btnDiagBot', async function () {
    const d = await G(function () { return NG.diagnostics(); }); if (!d) return;
    const t = diagTxt(d); T('diagBox', t); await cp(t, 'گزارش کپی شد — در ربات پیست کنید'); openBot();
  });
  ck('btnDiagCopy', async function () { const d = await G(function () { return NG.diagnostics(); }); if (d) { const t = diagTxt(d); T('diagBox', t); cp(t, 'گزارش کپی شد'); } });
  ck('btnDiagSave', function () { G(function () { return NG.saveLogs(); }, 'ذخیره شد'); });
  ck('btnDiagMail', async function () {
    const d = await G(function () { return NG.diagnostics(); }); if (!d) return;
    const em = brand().email; if (!em) { toast('ایمیل پشتیبانی از سایت دریافت نشده', 'warn'); return; }
    G(function () { return NG.openExternal('mailto:' + em + '?subject=' + encodeURIComponent('NetGozar Support') + '&body=' + encodeURIComponent(diagTxt(d).slice(0, 1800))); });
  });

  ck('btnAboutRefresh', async function () { const d = await pullRemote(true); await renderAbout(); toast(d && d.remote ? 'از سایت دریافت شد' : 'سرور پاسخ نداد', d && d.remote ? 'success' : 'warn'); });
  ck('btnAboutSite', function () { const u = brand().website; if (u) G(function () { return NG.openExternal(u); }); else toast('آدرس سایت تنظیم نشده', 'warn'); });

  NG.onLog(function (l) { S.logs.push(l); if (S.logs.length > 1000) S.logs.shift(); if (S.page === 'logs') renderLogs(); });
  NG.onConnectionChange(async function (st) {
    if (st && typeof st.connected === 'boolean') S.st = st; else await poll();
    renderConn(); if (S.page === 'servers') renderServers();
    if (st && typeof st.connected === 'boolean') connLogRecord(st.connected, !st.connected && st.unexpected);
    if (st && st.connected) setTimeout(function () { refreshIp(true); }, 1500);
    if (st && st.unexpected) { toast('اتصال ناگهانی قطع شد!', 'error'); S.ipTunnel = null; renderConn(); }
    if (st && st.unhealthy) toast('تونل ناپایدار است', 'warn');
  });
  NG.onStats(function (s) { T('statDown', fr(s.downRate)); T('statUp', fr(s.upRate)); T('statSession', fb((s.up || 0) + (s.down || 0))); spark((s.downRate || 0) + (s.upRate || 0)); });
  // رویدادهای تری ویندوز — همان رفتار برنامه
  if (NG.onTrayToggle) NG.onTrayToggle(async function () {
    try { S.busy = true; renderConn(); if (S.st && S.st.connected) await NG.disconnect(); else { const s = (S.cfg && S.cfg.servers || []).find(function (x) { return x.id === S.cfg.activeServerId; }) || (S.cfg && S.cfg.servers || [])[0]; if (s) await NG.connect(s); else { go('servers'); toast('اول یک سرور انتخاب کن', 'warn'); } } }
    finally { S.busy = false; await poll(); }
  });
  if (NG.onUiGoto) NG.onUiGoto(function (p) { if (p) go(p); });
  if (NG.onSpeedResult) NG.onSpeedResult(function (r) { if (r && !r.error) renderSpeed(r); else if (r && r.error) toast(r.error, 'error'); });
  if (NG.onStatsTotal) NG.onStatsTotal(function (t) { T('statSession', fb((t.up || 0) + (t.down || 0))); });
  if (NG.onReconnectNeeded) NG.onReconnectNeeded(function () { toast('برای اعمال تغییر، یک بار قطع و وصل کن', 'warn'); });
  NG.onSpeedProgress(function (p) {
    if (p.type === 'start') { SH('speedAllWrap', true); bar($('speedAllBar'), 0); T('speedAllText', '0/' + p.total); }
    else if (p.type === 'progress') { bar($('speedAllBar'), p.index / p.total * 100); T('speedAllText', p.index + '/' + p.total + ' · ' + p.name); }
    else if (p.type === 'result') { S.spd[p.id] = p.result; if (S.page === 'servers') renderServers(); }
    else if (p.type === 'done') { SH('btnCancelSpeedAll', false); T('speedAllText', p.cancelled ? 'لغو شد' : 'کامل شد'); if (S.page === 'servers') renderServers(); }
  });
  NG.onDnsProgress(function (p) { if (p.type === 'result' && p.id) { S.dns[p.id] = { latency: p.latency, method: p.method, jitter: 0, loss: p.latency == null ? 100 : 0 }; if (S.page === 'dns') renderDnsGroups(); } });
  NG.onCoreSearch(function (p) {
    if (p.type === 'phase') T('coreStateText', p.text || 'جستجو…');
    else if (p.type === 'verify') T('coreStateText', 'اعتبارسنجی ' + p.index + '/' + p.total);
    else if (p.type === 'done') { coreResults(p.results, p.selected); SH('btnCoreSearchCancel', false); }
    else if (p.type === 'idle') SH('btnCoreSearchCancel', false);
  });
  NG.onGamingPing(function (g) { if (S.mon) return; T('livePing', g.latency == null ? '—' : g.latency); T('liveJitter', g.jitter == null ? '—' : g.jitter + ' ms'); T('liveScore', g.score == null ? '—' : g.score); T('liveServer', g.server || '—'); });
  NG.onUpdateState(renderUpd);
  NG.onConfigChanged(async function (c) { S.cfg = c || await loadCfg(); S.san = uniq((S.cfg && S.cfg.sanctionSites) || []); if (LOAD[S.page]) LOAD[S.page](); renderConn(); });
  NG.onLicenseChanged(async function (l) { S.lic = l; renderLic(); renderQuota(); if (S.page === 'subs') renderSubs(); });
  NG.onLicenseUsage(function (u) { if (S.lic) { S.lic.used = u.used; S.lic.total = u.total; S.lic.remain = u.remain; S.lic.exhausted = u.exhausted; } renderQuota(); if (S.page === 'license') renderLic(); if (u.exhausted) toast('حجم تمام شد', 'error'); else licAlert(u); });
  NG.onCloudSync(async function (r) { await loadCfg(); if (S.page === 'subs') renderSubs(); if (S.page === 'servers') renderServers(); if (r && !r.ok && r.note) toast(r.note, 'warn'); });
  NG.onAppConfig(function (d) { S.remote = d; applyBrand(); if (S.page === 'about') renderAbout(); if (S.page === 'license') renderPurchase(); });
}

function setLang(lang) {
  const l = lang === 'en' ? 'en' : 'fa';
  if (window.NGI18N) NGI18N.apply(l);
  T('langLabel', l === 'en' ? 'فا' : 'EN');
  try { NG.saveConfig({ language: l }); } catch (e) {}
  if (S.cfg) S.cfg.language = l;
  // متن‌هایی که با جاوااسکریپت ساخته می‌شوند دوباره رندر شوند
  try { if (S.page) go(S.page); } catch (e) {}
  try { renderSupport(); renderAbout(); renderConn(); renderQuota(); renderConnHist(); } catch (e) {}
  try { if (window.NGI18N) NGI18N.paint(); } catch (e) {}
}

/* ==================== جستجوی سریع (Ctrl+K) و میان‌بر صفحه‌کلید ==================== */
var NGPAL = {
  pages: [['home','خانه'],['servers','سرورها'],['subs','اشتراک‌ها'],['dns','DNS'],['routing','مسیریابی'],
          ['gaming','حالت بازی'],['license','اشتراک من'],['doctor','عیب‌یابی'],['logs','گزارش‌ها'],
          ['settings','تنظیمات'],['support','پشتیبانی'],['about','درباره ما']],
  acts: [
    ['اتصال / قطع', function () { toggle(); }],
    ['سریع‌ترین سرور', function () { var b = $('btnBest'); if (b) b.click(); }],
    ['تست سرعت', function () { var b = $('btnSpeed'); if (b) b.click(); }],
    ['بررسی اتصال', function () { var b = $('btnDoctorRun'); if (b) { go('doctor'); setTimeout(function () { b.click(); }, 120); } }],
    ['بروزرسانی اعلان‌ها', function () { try { if (hasApi('noticesRefresh')) NG.noticesRefresh(); toast('اعلان‌ها بروزرسانی شد', 'info'); } catch (e) {} }],
    ['بررسی بروزرسانی', function () { go('about'); setTimeout(function () { var b = $('abUpdCheck'); if (b) b.click(); }, 150); }],
    ['خرید اشتراک', function () { openBot(); }],
    ['تغییر زبان', function () { var b = $('btnLang'); if (b) b.click(); }],
    ['پاک کردن کش DNS', function () { G(function () { return NG.flushDns(); }, 'کش پاک شد'); }]
  ],
  items: [], idx: 0, open: false
};
function ngpalAll() {
  var out = [];
  NGPAL.pages.forEach(function (p) { out.push({ label: p[1], kind: 'صفحه', run: function () { go(p[0]); } }); });
  NGPAL.acts.forEach(function (a) { out.push({ label: a[0], kind: 'دستور', run: a[1] }); });
  return out;
}
function ngpalRender() {
  var box = $('ngPalList'); if (!box) return;
  var q = ($('ngPalInput').value || '').trim().toLowerCase();
  NGPAL.items = ngpalAll().filter(function (it) {
    return !q || it.label.toLowerCase().indexOf(q) >= 0 || (window.NGI18N && NGI18N.t(it.label).toLowerCase().indexOf(q) >= 0);
  });
  if (NGPAL.idx >= NGPAL.items.length) NGPAL.idx = 0;
  if (!NGPAL.items.length) { box.innerHTML = '<div class="empty-mini">موردی پیدا نشد.</div>'; return; }
  box.innerHTML = NGPAL.items.map(function (it, i) {
    return '<button type="button" class="ngpal-item' + (i === NGPAL.idx ? ' on' : '') + '" data-i="' + i + '">' +
      '<span>' + E(it.label) + '</span><em>' + E(it.kind) + '</em></button>';
  }).join('');
}
function ngpalShow() {
  var o = $('ngPal'); if (!o) return;
  NGPAL.open = true; NGPAL.idx = 0;
  o.hidden = false; document.body.classList.add('ngpal-open');
  var inp = $('ngPalInput'); inp.value = '';
  ngpalRender(); setTimeout(function () { try { inp.focus(); } catch (e) {} }, 30);
}
function ngpalHide() {
  var o = $('ngPal'); if (!o) return;
  NGPAL.open = false; o.hidden = true; document.body.classList.remove('ngpal-open');
}
function ngpalRun(i) {
  var it = NGPAL.items[i]; if (!it) return;
  ngpalHide();
  setTimeout(function () { try { it.run(); } catch (e) {} }, 20);
}
function bindNgPal() {
  if (window.__ngPalBound) return; window.__ngPalBound = true;
  var inp = $('ngPalInput');
  if (inp) {
    inp.addEventListener('input', function () { NGPAL.idx = 0; ngpalRender(); });
    inp.addEventListener('keydown', function (e) {
      if (e.key === 'ArrowDown') { e.preventDefault(); NGPAL.idx = Math.min(NGPAL.items.length - 1, NGPAL.idx + 1); ngpalRender(); }
      else if (e.key === 'ArrowUp') { e.preventDefault(); NGPAL.idx = Math.max(0, NGPAL.idx - 1); ngpalRender(); }
      else if (e.key === 'Enter') { e.preventDefault(); ngpalRun(NGPAL.idx); }
      else if (e.key === 'Escape') { e.preventDefault(); ngpalHide(); }
    });
  }
  var list = $('ngPalList');
  if (list) list.addEventListener('click', function (e) { var b = e.target.closest('[data-i]'); if (b) ngpalRun(parseInt(b.getAttribute('data-i'), 10) || 0); });
  var ov = $('ngPal');
  if (ov) ov.addEventListener('click', function (e) { if (e.target === ov) ngpalHide(); });
  document.addEventListener('keydown', function (e) {
    var k = e.key ? e.key.toLowerCase() : '';
    if ((e.ctrlKey || e.metaKey) && k === 'k') { e.preventDefault(); if (NGPAL.open) ngpalHide(); else ngpalShow(); return; }
    if (e.key === 'Escape' && NGPAL.open) { ngpalHide(); return; }
    // Ctrl+Shift+C = اتصال/قطع، Ctrl+Shift+R = بروزرسانی لیست‌ها
    if ((e.ctrlKey || e.metaKey) && e.shiftKey && k === 'c') { e.preventDefault(); toggle(); return; }
    if ((e.ctrlKey || e.metaKey) && e.shiftKey && k === 'r') { e.preventDefault(); var b = $('btnRefreshAll'); if (b) b.click(); }
  });
  if (NG.onUiSearch) NG.onUiSearch(function (q) { ngpalShow(); var i = $('ngPalInput'); if (i) { i.value = q || ''; ngpalRender(); } });
}

async function init() {
  // هیچ خطایی در آماده‌سازی یک بخش نباید کل برنامه را از کار بیندازد
  try { bindAll(); } catch (e) { console.error('bindAll', e); }
  try { bindNgPal(); } catch (e) { console.error('bindNgPal', e); }
  await loadCfg();
  try { if (window.NGI18N) { await NGI18N.init((S.cfg && S.cfg.language) || 'fa'); T('langLabel', NGI18N.lang === 'en' ? 'فا' : 'EN'); } } catch (e) {}
  await loadAssets();
  await pullRemote(false);
  try { S.info = await NG.appInfo(); } catch (e) {}
  try { S.admin = await NG.isAdmin(); } catch (e) { S.admin = true; }
  if (S.info) T('brandVersion', 'v' + S.info.version);
  try { applyUi(); } catch (e) {}
  applyBrand(); renderAdmin();
  try { await refreshLic(true); } catch (e) { console.error('refreshLic', e); }
  try { await poll(); } catch (e) { console.error('poll', e); }
  try { go('home'); } catch (e) { console.error('go(home)', e); }
  refreshIp(false);
  setInterval(function () { refreshIp(false); }, 60000);
  NG.getLogs().then(function (l) { S.logs = l || []; }).catch(function () {});
  NG.ensureCore().catch(function () {});
  setInterval(function () { if (!(S.st && S.st.connected)) poll(); }, 20000);
  setInterval(function () { refreshLic(false); }, 120000);
  // وضعیت سفارش‌های در انتظار را دوره‌ای بررسی کن (تأیید مدیر در بله)
  setInterval(function () { if (S.page === 'license') renderOrderList(); }, 60000);
  setInterval(function () { pullRemote(false); }, 600000);
  if (S.admin === false) setTimeout(function () { toast('برنامه بدون دسترسی مدیر اجرا شده — به تنظیمات بروید.', 'warn'); }, 2500);
}

if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init);
else init();