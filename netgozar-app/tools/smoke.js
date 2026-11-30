'use strict';
/**
 * tools/smoke.js — اجرای مسیر راه‌اندازی رابط کاربری بدون Electron
 *
 * هدف: پیدا کردن خطاهای زمان اجرا که node --check نمی‌بیند.
 * یک DOM ساده و یک پل NetGozar تقلبی می‌سازد، فایل‌های renderer را اجرا
 * می‌کند و اولین خطای init را گزارش می‌دهد.
 */
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const ROOT = path.resolve(__dirname, '..');

let errors = [];
function fail(where, e) { errors.push(where + ': ' + (e && e.stack ? e.stack.split('\n').slice(0, 4).join(' | ') : String(e))); }

/* ---------------- DOM stub ---------------- */
class ClassList {
  constructor(el) { this.el = el; this.s = new Set(); }
  add(...c) { c.forEach(x => x && this.s.add(x)); }
  remove(...c) { c.forEach(x => this.s.delete(x)); }
  toggle(c, f) { const on = f === undefined ? !this.s.has(c) : !!f; on ? this.s.add(c) : this.s.delete(c); return on; }
  contains(c) { return this.s.has(c); }
}
class El {
  constructor(tag, doc) {
    this.tagName = String(tag || 'div').toUpperCase();
    this.nodeType = 1;
    this.ownerDocument = doc;
    this.id = '';
    this.className = '';
    this.children = [];
    this.childNodes = [];
    this.parentNode = null;
    this.attrs = new Map();
    this.dataset = {};
    this.style = {};
    this.hidden = false;
    this.value = '';
    this.checked = false;
    this.disabled = false;
    this._text = '';
    this._html = '';
    this.classList = new ClassList(this);
    this._events = {};
  }
  get textContent() { return this._text; }
  set textContent(v) { this._text = v == null ? '' : String(v); this.children = []; this.childNodes = []; }
  get innerHTML() { return this._html; }
  set innerHTML(v) { this._html = v == null ? '' : String(v); this.children = []; this.childNodes = []; }
  get outerHTML() { return this._html; }
  appendChild(c) { if (c) { this.children.push(c); this.childNodes.push(c); c.parentNode = this; } return c; }
  insertBefore(c, ref) { this.children.unshift(c); this.childNodes.unshift(c); c.parentNode = this; return c; }
  append(...cs) { cs.forEach(c => this.appendChild(c)); }
  removeChild(c) { this.children = this.children.filter(x => x !== c); this.childNodes = this.childNodes.filter(x => x !== c); return c; }
  remove() { if (this.parentNode) this.parentNode.removeChild(this); }
  setAttribute(k, v) { this.attrs.set(k, String(v)); if (k === 'id') this.id = String(v); if (k.startsWith('data-')) this.dataset[k.slice(5).replace(/-([a-z])/g, (m, c) => c.toUpperCase())] = String(v); }
  getAttribute(k) { return this.attrs.has(k) ? this.attrs.get(k) : null; }
  hasAttribute(k) { return this.attrs.has(k); }
  removeAttribute(k) { this.attrs.delete(k); }
  addEventListener(t, f) { (this._events[t] = this._events[t] || []).push(f); }
  removeEventListener(t, f) { if (this._events[t]) this._events[t] = this._events[t].filter(x => x !== f); }
  dispatchEvent(e) { (this._events[e && e.type] || []).forEach(f => { try { f(e); } catch (x) { fail('event ' + (e && e.type), x); } }); return true; }
  click() { this.dispatchEvent({ type: 'click', target: this, preventDefault() {}, stopPropagation() {} }); }
  querySelector() { return null; }
  querySelectorAll() { return []; }
  closest() { return null; }
  focus() {}
  blur() {}
  scrollIntoView() {}
  insertAdjacentHTML() {}
  getBoundingClientRect() { return { top: 0, left: 0, width: 100, height: 100 }; }
  get firstChild() { return this.childNodes[0] || null; }
  get firstElementChild() { return this.children[0] || null; }
  get lastChild() { return this.childNodes[this.childNodes.length - 1] || null; }
  get offsetWidth() { return 100; }
}

function makeDoc() {
  const byId = new Map();
  const doc = {
    readyState: 'complete',
    hidden: false,
    cookie: '',
    title: '',
    _byId: byId,
    createElement(tag) { return new El(tag, doc); },
    createTextNode(t) { return { nodeType: 3, nodeValue: String(t), parentNode: null }; },
    createDocumentFragment() { return new El('fragment', doc); },
    getElementById(id) {
      if (!byId.has(id)) { const e = new El('div', doc); e.id = id; byId.set(id, e); }
      return byId.get(id);
    },
    querySelector(sel) {
      const s = String(sel);
      let m = /#([A-Za-z0-9_-]+)/.exec(s);
      if (m) return doc.getElementById(m[1]);
      m = /\.([A-Za-z0-9_-]+)/.exec(s);
      if (m) { const e = new El('div', doc); e.className = m[1]; doc._classes[m[1]] = e; return e; }
      return null;
    },
    querySelectorAll() { return []; },
    _classes: {},
    createTreeWalker() { return { currentNode: null, nextNode() { return null; } }; },
    addEventListener() {},
    removeEventListener() {},
    body: null,
    documentElement: null,
    head: null
  };
  doc.body = new El('body', doc);
  doc.documentElement = new El('html', doc);
  doc.head = new El('head', doc);
  doc.body.parentNode = doc.documentElement;
  return doc;
}

/* ---------------- config fixture ---------------- */
const CONFIG = {
  servers: [
    { id: 's1', name: 'سرور تست ۱', address: 'example.com', port: 443, protocol: 'vless', group: 'تحریم‌شکن' },
    { id: 's2', name: 'سرور تست ۲', address: 'example2.com', port: 443, protocol: 'vmess', group: 'شخصی' }
  ],
  activeServerId: 's1',
  subscriptions: [{ id: 'sub1', name: 'اشتراک شخصی', url: 'https://example.com/sub', lastSync: 0, count: 2 }],
  license: { serial: ['NG','TEST','DEMO','0000'].join('-'), machineId: 'a'.repeat(32), activated: true, type: 'free', expiresAt: null },
  language: process.env.SMOKE_LANG === 'en' ? 'en' : 'fa',
  dnsOwn: [{ id: 'own-1', name: 'DNS من', primary: '1.2.3.4', secondary: '5.6.7.8', tag: 'سفارشی', category: 'public' }],
  dnsPinned: ['own-1'],
  routingMode: 'smart',
  ui: { textSize: 'normal', touch: false, simple: false },
  connLog: []
};

/* ---------------- NetGozar bridge mock ---------------- */
function bridge() {
  const base = {
    getConfig: async () => JSON.parse(JSON.stringify(CONFIG)),
    saveConfig: async c => c,
    licenseStatus: async () => ({ active: true, serial: CONFIG.license.serial, used: 1024 * 1024, total: 10 * 1024 * 1024 * 1024, remain: 9 * 1024 * 1024 * 1024, type: 'free', source: 'server' }),
    status: async () => ({ connected: false }),
    appInfo: async () => ({ version: '1.5.6', core: {} }),
    appAssets: async () => null,
    appConfig: async () => ({ plans: [{ id: 1, name: 'پلن', traffic_gb: 10, price_toman: 100000, days: 30 }], payment: { card: '6037', holder: 'تست' } }),
    isAdmin: async () => true,
    getAdapters: async () => [],
    getLogs: async () => [],
    usageToday: async () => ({ up: 0, down: 0 }),
    usageWeek: async () => ({ up: 0, down: 0, days: 7, series: [] }),
    doctor: async () => [],
    ensureCore: async () => ({}),
    updateState: async () => ({ phase: 'uptodate', current: '1.5.9', latest: null, percent: 0 }),
    checkUpdate: async () => ({ phase: 'uptodate', current: '1.5.9' }),
    orderCatalog: async () => ({ ok: true, plans: [], price_per_gb: 0, min_custom_gb: 1, card: '', holder: '' }),
    orderList: async () => ({ ok: true, orders: [] }),
    noticesList: async () => ({ ok: true, at: Date.now(), error: '', source: 'notices', items: [{ id: 9, kind: 'text', severity: 'info', title: { fa: 'اعلان آزمایشی', en: 'Test notice' }, body: { fa: 'متن آزمایشی', en: 'body' }, media: null, payload: {}, audience: 'all', pinned: false, startsAt: null, expiresAt: null, createdAt: Math.floor(Date.now() / 1000) }], read: [], unread: 1 }),
    noticesRefresh: async () => ({ ok: true, items: [], read: [], unread: 0 })
  };
  const OLD = new Set();
  if (process.env.SMOKE_OLD === '1') {
    // شبیه‌سازی پل قدیمی: فقط پل‌های تازه وجود ندارند
    ['orderCatalog', 'orderList', 'orderCreate', 'orderSendReceipt', 'noticesList'].forEach(k => { delete base[k]; OLD.add(k); });
  }
  return new Proxy(base, {
    get(t, k) {
      if (k in t) return t[k];
      if (typeof k === 'string' && /^on[A-Z]/.test(k)) return () => () => {};
      if (OLD.has(k)) return undefined;
      return async () => null;
    }
  });
}

/* ---------------- run ---------------- */
function run() {
  const doc = makeDoc();
  const listeners = {};
  const store = new Map();
  const ctx = {
    console,
    document: doc,
    location: { href: 'file:///app/renderer/index.html', origin: 'file://', protocol: 'file:', reload() {}, search: '' },
    navigator: { userAgent: 'smoke', clipboard: { readText: async () => '', writeText: async () => {} }, onLine: true },
    localStorage: { getItem: k => (store.has(k) ? store.get(k) : null), setItem: (k, v) => store.set(k, String(v)), removeItem: k => store.delete(k), clear: () => store.clear() },
    sessionStorage: { getItem: () => null, setItem: () => {}, removeItem: () => {} },
    addEventListener(t, f) { (listeners[t] = listeners[t] || []).push(f); },
    removeEventListener() {},
    setTimeout: (f, ms) => setTimeout(f, Math.min(Number(ms) || 0, 5)),
    clearTimeout: id => clearTimeout(id),
    setInterval: () => 0,
    clearInterval: () => {},
    requestAnimationFrame: f => setTimeout(f, 0),
    cancelAnimationFrame: () => {},
    matchMedia: () => ({ matches: false, addEventListener() {}, addListener() {} }),
    fetch: async () => ({ ok: true, json: async () => ({}), text: async () => '{}' }),
    FileReader: class { readAsDataURL() { this.onerror && this.onerror(new Error('stub')); } },
    Image: class { constructor() { setTimeout(() => this.onerror && this.onerror(new Error('stub')), 0); } },
    Blob: class { constructor() {} },
    URL: { createObjectURL: () => 'blob:stub', revokeObjectURL: () => {} },
    AbortController: global.AbortController,
    NodeFilter: { SHOW_TEXT: 4, FILTER_ACCEPT: 1, FILTER_REJECT: 2 },
    getComputedStyle: () => ({ getPropertyValue: () => '' }),
    MutationObserver: class { constructor(f) { this.f = f; } observe() {} disconnect() {} takeRecords() { return []; } },
    ResizeObserver: class { observe() {} disconnect() {} },
    alert: () => {},
    confirm: () => true,
    prompt: () => ''
  };
  ctx.window = ctx;
  ctx.globalThis = ctx;
  ctx.self = ctx;
  vm.createContext(ctx);

  const load = f => {
    const src = fs.readFileSync(path.join(ROOT, f), 'utf8');
    try { vm.runInContext(src, ctx, { filename: f }); return true; }
    catch (e) { fail(f, e); return false; }
  };

  // مثل preload: پل قبل از اسکریپت‌های صفحه آماده است
  ctx.NetGozar = bridge();
  // گره‌های واقعی صفحه که کد به آن‌ها تکیه دارد
  doc._classes['topbar-actions'] = new El('div', doc);
  doc._classes['topbar-actions'].className = 'topbar-actions';

  load('renderer/i18n-en.js');
  load('renderer/i18n.js');
  load('renderer/app.js');
  load('renderer/engine.js');
  load('renderer/extra.js');
  load('renderer/notices.js');

  process.on('unhandledRejection', e => fail('unhandledRejection', e));

  // init در app.js خودش اجرا می‌شود چون readyState کامل است
  return new Promise(res => {
    setTimeout(async () => {
      const out = [];
      // بررسی وضعیت رندر: تعداد سرور در صفحه
      ['home','servers','subs','dns','routing','gaming','license','doctor','logs','settings','support','about'].forEach(function (pg) {
        try { ctx.go(pg); } catch (e) { fail('go(' + pg + ')', e); }
      });
      ['renderPurchase','renderOrderList','renderConnHist','applyUi','renderCustomBuy'].forEach(function (fn) {
        try { if (typeof ctx[fn] === 'function') ctx[fn](); } catch (e) { fail(fn, e); }
      });
      try { ctx.go('servers'); } catch (e) { fail('go(servers) again', e); }
      // گروه‌بندی: ساخت گروه و انتقال یک سرور
      try {
        const g = await ctx.createGroup('گروه آزمون');
        if (!g) fail('createGroup', new Error('no group'));
        else {
          await ctx.moveServersToGroup([CONFIG.servers[0].id], g.id);
          const sl = doc.getElementById('serverList');
          const html = sl ? String(sl.innerHTML) : '';
          out.push('group section: ' + (html.indexOf('grp-sec') >= 0 ? 'yes' : 'no'));
          out.push('group name shown: ' + (html.indexOf('گروه آزمون') >= 0 ? 'yes' : 'no'));
        }
      } catch (e) { fail('group flow', e); }
      const srv = doc.getElementById('serverList');
      out.push('servers rendered: ' + (srv && srv.innerHTML ? (srv.innerHTML.match(/srv/g) || []).length : 0));
      const dns = doc.getElementById('dnsGroups');
      out.push('dns rendered: ' + (dns && dns.innerHTML ? dns.innerHTML.length : 0));
      const dc = doc.getElementById('dnsCats');
      out.push('dns categories: ' + (dc && /dchip/.test(String(dc.innerHTML)) ? 'yes' : 'no'));
      // راهنمای شناور برای دکمه‌های DNS
      const dnsHtml = fs.readFileSync(path.join(ROOT, 'renderer', 'index.html'), 'utf8');
      const dnsSec = dnsHtml.slice(dnsHtml.indexOf('id="page-dns"'), dnsHtml.indexOf('<!-- ============ ROUTING'));
      const btns = [...dnsSec.matchAll(/<button[^>]*id="(btn[A-Za-z]+)"[^>]*>/g)];
      const noTip = btns.filter(m => !/data-i18n-title|title=/.test(m[0])).map(m => m[1]);
      out.push('dns buttons with tooltip: ' + (btns.length - noTip.length) + '/' + btns.length + (noTip.length ? ' missing=' + noTip.join(',') : ''));
      // در حالت انگلیسی هیچ متن فارسی در لیست DNS نماند
      if (process.env.SMOKE_LANG === 'en') {
        try { ctx.DNSV = ctx.DNSV || {}; ctx.renderDnsGroups && ctx.renderDnsGroups(); } catch (e) {}
        const dg = doc.getElementById('dnsGroups');
        const html = dg ? String(dg.innerHTML) : '';
        const leaks = (html.match(/[\u0600-\u06FF]{3,}/g) || []).slice(0, 4);
        out.push('dns english leaks: ' + (leaks.length ? leaks.join(' | ') : 'none'));
      }
      const nc = doc.getElementById('ngNcList');
      out.push('notice list html: ' + (nc ? (String(nc.innerHTML).indexOf('اعلان آزمایشی') >= 0 ? 'has-item' : (String(nc.innerHTML).slice(0, 40) || 'empty')) : 'missing'));
      out.push('about update card: ' + (doc.getElementById('abUpdTag') ? (doc.getElementById('abUpdText') ? 'wired' : 'partial') : 'missing'));
      out.push('notice bell: ' + (doc.getElementById('ngNoticeBell') ? 'yes' : 'no'));
      out.push('notice card: ' + (doc.getElementById('ngNoticeCard') ? 'yes' : 'no'));
      const lic = doc.getElementById('licStatusTag');
      out.push('license tag: ' + (lic ? lic.textContent : 'n/a'));
      const quota = doc.getElementById('quotaUsed');
      out.push('quota used: ' + (quota ? quota.textContent : 'n/a'));
      console.log(out.join('\n'));
      if (errors.length) {
        console.error('\n' + errors.length + ' خطای زمان اجرا:');
        errors.forEach(e => console.error('  ✗ ' + e));
        process.exit(1);
      }
      console.log('\nSMOKE OK');
      process.exit(0);
    }, 120);
  });
}
run();
