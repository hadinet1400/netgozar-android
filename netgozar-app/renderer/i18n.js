'use strict';
/**
 * renderer/i18n.js — ترجمهٔ رابط کاربری (فارسی / انگلیسی)
 *
 * قاعدهٔ اصلی: هر متنی که ترجمه می‌شود، نسخهٔ فارسی‌اش ذخیره می‌شود تا با
 * برگشت به فارسی دقیقاً همان متن اولیه بازگردد. برای همین هیچ متنی «گیر نمی‌کند».
 */
(function () {
  const FA_DIGITS = '۰۱۲۳۴۵۶۷۸۹';
  const FA_RE = /[؀-ۿ]/;

  const I18N = {
    lang: 'fa',
    dict: {},
    _prefixes: null,
    _origText: new Map(),   // textNode -> متن اولیهٔ فارسی
    _origAttr: new Map(),   // element  -> { title, placeholder }
    _phrases: null,

    /** نصب: بارگذاری دیکشنری و اعمال زبان */
    async init(lang) {
      if (window.NG_I18N_EN && typeof window.NG_I18N_EN === 'object') {
        this.dict = window.NG_I18N_EN;
      } else {
        try {
          const r = await fetch('i18n-en.json', { cache: 'no-store' });
          if (r.ok) this.dict = await r.json();
        } catch (e) { this.dict = {}; }
      }
      this._prefixes = null;
      this._phrases = null;
      this._pre = null;
      this.apply(lang || 'fa');
    },

    t(s) {
      const str = String(s == null ? '' : s);
      if (this.lang === 'fa') return str;
      return this.dict[str] || str;
    },

    /** ترجمهٔ متنی که ممکن است مقدار داشته باشد: "DNS فعلی: 1.1.1.1" */
    tp(s) {
      const str = String(s == null ? '' : s);
      if (this.lang === 'fa') return str;
      return this._tr(str);
    },

    /** هستهٔ ترجمهٔ یک رشته با حفظ ساختار */
    _tr(str) {
      if (!str || !FA_RE.test(str)) return str;
      const padded = str;
      const core = str.trim();
      if (!core) return str;

      // ۱) تطابق کامل
      const exact = this.dict[core];
      if (exact) return padded.replace(core, exact);

      // ۲) الگوی «برچسب: مقدار»
      const m = core.match(/^([^:،]+):\s*(.*)$/);
      if (m) {
        const lab = this.dict[m[1] + ':'] || this.dict[m[1]];
        if (lab) return lab.replace(/:\s*$/, '') + ': ' + m[2];
      }

      // ۳) عدد + واحد شمارشی: "۳ سرور"، "۳۰ روز اعتبار"
      const numUnit = core.match(/^([0-9۰-۹]+)\s*(سرور|روز|ماه|ساعت|دقیقه|ثانیه|کاربر|سایت|برنامه|مورد|پلن|بازی|اشتراک)\s*(.*)$/);
      if (numUnit) {
        const n = this._latinNum(numUnit[1]);
        const unit = {
          'سرور': n == 1 ? 'server' : 'servers',
          'روز': n == 1 ? 'day' : 'days',
          'ماه': n == 1 ? 'month' : 'months',
          'ساعت': n == 1 ? 'hour' : 'hours',
          'دقیقه': n == 1 ? 'minute' : 'minutes',
          'ثانیه': n == 1 ? 'second' : 'seconds',
          'کاربر': n == 1 ? 'user' : 'users',
          'سایت': n == 1 ? 'site' : 'sites',
          'برنامه': n == 1 ? 'app' : 'apps',
          'مورد': n == 1 ? 'item' : 'items',
          'پلن': n == 1 ? 'plan' : 'plans',
          'بازی': n == 1 ? 'game' : 'games',
          'اشتراک': n == 1 ? 'subscription' : 'subscriptions'
        }[numUnit[2]];
        const rest = this._tr(numUnit[3] || '');
        return (n + ' ' + unit + (rest ? ' ' + rest : '')).trim();
      }

      // ۴) «از X»، «تا X» و ترکیب‌های رایج
      const combo = core.match(/^(از|تا|به)\s+(.+)$/);
      if (combo) {
        const w = { 'از': 'of', 'تا': 'to', 'به': 'to' }[combo[1]];
        return w + ' ' + this._tr(combo[2]);
      }

      // ۴.۵) پیشوندهای پویا مثل «در حال اتصال به X…» یا «خطا در ذخیره: …»
      if (!this._pre) {
        this._pre = Object.keys(this.dict)
          .filter(k => /[\s:(]$/.test(k))
          .sort((a, b) => b.length - a.length);
      }
      for (let i = 0; i < this._pre.length; i++) {
        const k = this._pre[i];
        if (str.startsWith(k)) {
          const rest = str.slice(k.length);
          return this.dict[k] + (FA_RE.test(rest) ? this._tr(rest) : rest);
        }
      }

      // ۵) جایگزینی عبارت‌های شناخته‌شده در متن‌های چندبخشی (بلندترین اول)
      const rep = this._replaceKnown(core);
      if (rep !== core) return padded.replace(core, rep);

      return str;
    },

    /**
     * جایگزینی عبارت‌های شناخته‌شده داخل یک جملهٔ ترکیبی.
     * فقط روی مرزِ عبارت انجام می‌شود تا «سرور» داخل «سرورها» نصفه جایگزین نشود.
     */
    _replaceKnown(str) {
      if (!this._phrases) {
        this._phrases = Object.keys(this.dict)
          .filter(k => k.length >= 4 && k === k.trim() && !/[<>{}]/.test(k))
          .sort((a, b) => b.length - a.length);
      }
      let out = str;
      let hits = 0;
      for (let i = 0; i < this._phrases.length; i++) {
        const k = this._phrases[i];
        let idx = out.indexOf(k);
        while (idx >= 0) {
          const before = idx > 0 ? out[idx - 1] : ' ';
          const after = idx + k.length < out.length ? out[idx + k.length] : ' ';
          const boundary = (ch) => /[\s،؛:!؟«»()\[\]،.\-'"]/.test(ch);
          if (boundary(before) && boundary(after)) {
            out = out.slice(0, idx) + '\u0001' + i + '\u0001' + out.slice(idx + k.length);
            hits++;
            idx = out.indexOf(k, idx + 1);
          } else {
            idx = out.indexOf(k, idx + 1);
          }
        }
      }
      if (!hits) return str;
      return out.replace(/\u0001(\d+)\u0001/g, (_, i) => this.dict[this._phrases[+i]]);
    },

    _latinNum(s) {
      return String(s == null ? '' : s).replace(/[۰-۹]/g, d => String('۰۱۲۳۴۵۶۷۸۹'.indexOf(d)));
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
      if (document.body) document.body.classList.toggle('lang-en', l === 'en');
      // مهم: اول همهٔ متن‌ها به فارسی برمی‌گردند، بعد اگر لازم است انگلیسی می‌شوند
      this.restoreAll();
      this.paint(document);
      try { window.dispatchEvent(new CustomEvent('ng:lang', { detail: { lang: l } })); } catch (e) {}
    },

    /** برگرداندن همهٔ متن‌های ترجمه‌شده به فارسی اولیه */
    restoreAll() {
      let n = 0;
      this._origText.forEach((orig, node) => {
        try {
          if (node && node.isConnected !== false) { node.nodeValue = orig; n++; }
        } catch (e) {}
      });
      this._origText.clear();
      this._origAttr.forEach((o, el) => {
        try {
          if (!el) return;
          if (o.title != null) el.setAttribute('title', o.title);
          if (o.placeholder != null) el.setAttribute('placeholder', o.placeholder);
        } catch (e) {}
      });
      this._origAttr.clear();
      return n;
    },

    /** متن‌های marcشده با data-i18n و آدرس‌هایشان */
    paint(root) {
      const scope = root || document;
      scope.querySelectorAll('[data-i18n]').forEach(el => {
        // اگر داخل عنصر مارک‌آپ هست (مثل آیکون)، دست نزن؛ متنش جداگانه مدیریت می‌شود
        if (el.children && el.children.length) return;
        if (!el._ngOrigText) el._ngOrigText = el.textContent;
        const fa = el._ngOrigText;
        if (!fa || !fa.trim()) return;
        const out = this.lang === 'fa' ? fa : (this.dict[fa.trim()] || this._tr(fa));
        if (el.textContent !== out) el.textContent = out;
      });
      scope.querySelectorAll('[data-i18n-ph]').forEach(el => {
        if (!el._ngOrigPh) el._ngOrigPh = el.getAttribute('placeholder') || '';
        const fa = el._ngOrigPh;
        if (!fa.trim()) return;
        el.setAttribute('placeholder', this.lang === 'fa' ? fa : (this.dict[fa.trim()] || this._tr(fa)));
      });
      scope.querySelectorAll('[data-i18n-title]').forEach(el => {
        if (!el._ngOrigTi) el._ngOrigTi = el.getAttribute('title') || '';
        const fa = el._ngOrigTi;
        if (!fa.trim()) return;
        el.setAttribute('title', this.lang === 'fa' ? fa : (this.dict[fa.trim()] || this._tr(fa)));
      });
      if (this.lang === 'en') this.sweep(document.body);
    },

    /** ترجمهٔ متن خام */
    txt(s) {
      return this._tr(String(s == null ? '' : s));
    },

    /**
     * پیمایش زیردرخت و ترجمهٔ متن‌های خام و صفت‌ها.
     * نسخهٔ فارسی هر گره ذخیره می‌شود تا در restoreAll برگردد.
     */
    sweep(root) {
      if (this.lang !== 'en') return;
      const scope = root || document.body;
      if (!scope) return;

      // گره‌های جداشده را دور بریز تا حافظه رشد نکند
      if (this._origText.size > 400) {
        this._origText.forEach((v, node) => { if (!node || node.isConnected === false) this._origText.delete(node); });
      }

      const SKIP = /^(SCRIPT|STYLE|SVG|CODE|PRE)$/;
      let walker;
      try {
        walker = document.createTreeWalker(scope, NodeFilter.SHOW_TEXT, {
          acceptNode: (n) => {
            if (!n.nodeValue || !FA_RE.test(n.nodeValue)) return NodeFilter.FILTER_REJECT;
            let p = n.parentNode;
            while (p && p !== scope) {
              if (p.nodeType === 1) {
                if (SKIP.test(p.tagName)) return NodeFilter.FILTER_REJECT;
                if (p.hasAttribute('data-i18n')) return NodeFilter.FILTER_REJECT;
                if (p._ngSkipI18n) return NodeFilter.FILTER_REJECT;
              }
              p = p.parentNode;
            }
            return NodeFilter.FILTER_ACCEPT;
          }
        });
      } catch (e) { return; }

      const nodes = [];
      while (walker.nextNode()) nodes.push(walker.currentNode);
      nodes.forEach(node => {
        try {
          if (!this._origText.has(node)) this._origText.set(node, node.nodeValue);
          const orig = this._origText.get(node);
          const out = this._tr(orig);
          if (out !== node.nodeValue) node.nodeValue = out;
        } catch (e) {}
      });

      scope.querySelectorAll('[title]').forEach(el => {
        if (el.hasAttribute('data-i18n-title')) return;
        try {
          const cur = el.getAttribute('title') || '';
          if (!FA_RE.test(cur)) return;
          const rec = this._origAttr.get(el) || {};
          if (rec.title == null) rec.title = cur;
          this._origAttr.set(el, rec);
          el.setAttribute('title', this._tr(rec.title));
        } catch (e) {}
      });
      scope.querySelectorAll('[placeholder]').forEach(el => {
        if (el.hasAttribute('data-i18n-ph')) return;
        try {
          const cur = el.getAttribute('placeholder') || '';
          if (!FA_RE.test(cur)) return;
          const rec = this._origAttr.get(el) || {};
          if (rec.placeholder == null) rec.placeholder = cur;
          this._origAttr.set(el, rec);
          el.setAttribute('placeholder', this._tr(rec.placeholder));
        } catch (e) {}
      });
    },

    /**
     * نوشتن متن در یک عنصر به‌صورت برگشت‌پذیر:
     * نسخهٔ فارسی روی خود عنصر ذخیره می‌شود و paint بعدی آن را مدیریت می‌کند.
     */
    setText(el, faText) {
      if (!el) return;
      const fa = String(faText == null ? '—' : faText);
      el._ngOrigText = fa;
      if (!el.hasAttribute('data-i18n')) el.setAttribute('data-i18n', '');
      const out = this.lang === 'fa' ? fa : (this.dict[fa.trim()] || this._tr(fa));
      if (el.textContent !== out) el.textContent = out;
    },

    html(s) { return this.t(s); }
  };

  window.NGI18N = I18N;
})();
