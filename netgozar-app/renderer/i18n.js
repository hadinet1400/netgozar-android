'use strict';
/**
 * renderer/i18n.js — ترجمهٔ رابط کاربری (فارسی / انگلیسی)
 *
 * متن‌های نشانه‌گذاری‌شده با data-i18n از همین فایل ترجمه می‌شوند و
 * جهت صفحه (rtl/ltr) هم خودکار عوض می‌شود.
 */
(function () {
  const FA_DIGITS = '۰۱۲۳۴۵۶۷۸۹';

  const I18N = {
    lang: 'fa',
    dict: {},
    originals: new WeakMap(),

    /** نصب: بارگذاری دیکشنری و اعمال زبان */
    async init(lang) {
      // دیکشنری به‌صورت فایل JS بارگذاری شده است (بدون نیاز به fetch در file://)
      if (window.NG_I18N_EN && typeof window.NG_I18N_EN === 'object') {
        this.dict = window.NG_I18N_EN;
      } else {
        try {
          const r = await fetch('i18n-en.json', { cache: 'no-store' });
          if (r.ok) this.dict = await r.json();
        } catch (e) { this.dict = {}; }
      }
      this.apply(lang || 'fa');
    },

    t(s) {
      const str = String(s == null ? '' : s);
      if (this.lang === 'fa') return str;
      return this.dict[str] || str;
    },

    /** ترجمهٔ متنی که ممکن است الگو داشته باشد (مثل "DNS فعلی: 1.1.1.1") */
    tp(s) {
      const str = String(s == null ? '' : s);
      if (this.lang === 'fa') return str;
      const hit = this.dict[str];
      if (hit) return hit;
      // فهرست پیشوندها یک‌بار ساخته و کش می‌شود (نه در هر فراخوانی)
      if (!this._prefixes) {
        this._prefixes = [];
        for (const k of Object.keys(this.dict)) {
          const i = k.indexOf(': ');
          if (i > 0) this._prefixes.push([k.slice(0, i + 1), this.dict[k].replace(/—\s*$/, '').trimEnd()]);
        }
        this._prefixes.sort((a, b) => b[0].length - a[0].length);
      }
      for (let n = 0; n < this._prefixes.length; n++) {
        const p = this._prefixes[n];
        if (str.startsWith(p[0])) return p[1] + ' ' + str.slice(p[0].length).trim();
      }
      return str;
    },

    /** اعداد را به رقم فارسی/لاتین تبدیل می‌کند */
    num(n) {
      const s = String(n == null ? '' : n);
      if (this.lang !== 'fa') return s;
      return s.replace(/[0-9]/g, d => FA_DIGITS[+d]);
    },

    apply(lang) {
      const l = lang === 'en' ? 'en' : 'fa';
      this.lang = l;
      const html = document.documentElement;
      html.lang = l;
      html.dir = l === 'en' ? 'ltr' : 'rtl';
      document.body.classList.toggle('lang-en', l === 'en');
      this.paint();
      try { window.dispatchEvent(new CustomEvent('ng:lang', { detail: { lang: l } })); } catch (e) {}
    },

    /** همهٔ متن‌های برچسب‌خورده را دوباره می‌نویسد */
    paint(root) {
      const scope = root || document;
      scope.querySelectorAll('[data-i18n]').forEach(el => {
        if (!this.originals.has(el)) this.originals.set(el, el.textContent);
        const fa = this.originals.get(el);
        if (!fa || !fa.trim()) return;   // عنصر خالی را دست نزن
        el.textContent = this.lang === 'fa' ? fa : (this.dict[fa.trim()] || fa);
      });
      scope.querySelectorAll('[data-i18n-ph]').forEach(el => {
        if (!el.dataset.i18nPhOrig) el.dataset.i18nPhOrig = el.getAttribute('placeholder') || '';
        const fa = el.dataset.i18nPhOrig;
        el.setAttribute('placeholder', this.lang === 'fa' ? fa : (this.dict[fa.trim()] || fa));
      });
      scope.querySelectorAll('[data-i18n-title]').forEach(el => {
        if (!el.dataset.i18nTitleOrig) el.dataset.i18nTitleOrig = el.getAttribute('title') || '';
        const fa = el.dataset.i18nTitleOrig;
        el.setAttribute('title', this.lang === 'fa' ? fa : (this.dict[fa.trim()] || fa));
      });
      this.sweep(scope === document ? document.body : scope);
    },

    /** ترجمهٔ متن خام (بدون تغییر ساختار) */
    txt(s) {
      const str = String(s == null ? '' : s);
      if (this.lang === 'fa' || !str.trim()) return str;
      const t = str.trim();
      const hit = this.dict[t];
      if (hit) return str.replace(t, hit);
      // الگوهای رایج: «متن: مقدار» و «(متن)»
      const m = t.match(/^([^:]+):\s*(.*)$/);
      if (m && this.dict[m[1] + ':']) return this.dict[m[1] + ':'] + ' ' + m[2];
      return str;
    },

    /**
     * پیمایش یک زیردرخت و ترجمهٔ متن‌های خام و صفت‌ها.
     * برای HTMLهایی است که با جاوااسکریپت ساخته می‌شوند.
     */
    sweep(root) {
      if (this.lang === 'fa') return;
      const scope = root || document.body;
      if (!scope) return;
      const SKIP = /^(SCRIPT|STYLE|SVG|CODE|PRE|TEXTAREA)$/;
      const walker = document.createTreeWalker(scope, NodeFilter.SHOW_TEXT, {
        acceptNode: (n) => {
          if (!n.nodeValue || !/[\u0600-\u06FF]/.test(n.nodeValue)) return NodeFilter.FILTER_REJECT;
          let p = n.parentNode;
          while (p && p !== scope) {
            if (p.nodeType === 1 && SKIP.test(p.tagName)) return NodeFilter.FILTER_REJECT;
            if (p.nodeType === 1 && p.hasAttribute('data-i18n')) return NodeFilter.FILTER_REJECT;
            p = p.parentNode;
          }
          return NodeFilter.FILTER_ACCEPT;
        }
      });
      const nodes = [];
      while (walker.nextNode()) nodes.push(walker.currentNode);
      nodes.forEach(n => { try { const v = this.txt(n.nodeValue); if (v !== n.nodeValue) n.nodeValue = v; } catch (e) {} });
      scope.querySelectorAll('[title]').forEach(el => {
        if (el.hasAttribute('data-i18n-title')) return;
        if (!el.dataset.i18nTOrig) el.dataset.i18nTOrig = el.getAttribute('title') || '';
        const t = this.txt(el.dataset.i18nTOrig);
        if (t !== el.getAttribute('title')) el.setAttribute('title', t);
      });
      scope.querySelectorAll('[placeholder]').forEach(el => {
        if (el.hasAttribute('data-i18n-ph')) return;
        if (!el.dataset.i18nPOrig) el.dataset.i18nPOrig = el.getAttribute('placeholder') || '';
        const t = this.txt(el.dataset.i18nPOrig);
        if (t !== el.getAttribute('placeholder')) el.setAttribute('placeholder', t);
      });
    },

    /** برای متن‌هایی که با جاوااسکریپت ساخته می‌شوند */
    html(s) { return this.t(s); }
  };

  window.NGI18N = I18N;
})();
