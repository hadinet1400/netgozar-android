'use strict';
(function () {
  var NG = window.NetGozar;
  if (!NG) return;
  var S = { items: [], read: [], unread: 0, at: 0, error: '', source: '', url: '' }, tries = 0, modal = null;

  function h(s) { return String(s == null ? '' : s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;'); }
  function el(i) { return document.getElementById(i); }
  function lang() { try { return (window.NGI18N && NGI18N.lang === 'en') ? 'en' : 'fa'; } catch (e) { return 'fa'; } }
  var KIND = {
    text: { fa: 'اطلاعیه', en: 'Notice' },
    discount: { fa: 'تخفیف', en: 'Discount' },
    server: { fa: 'سرور جدید', en: 'New servers' },
    link: { fa: 'لینک', en: 'Link' },
    poll: { fa: 'نظرسنجی', en: 'Poll' }
  };
  function kindLabel(k, l) { var m = KIND[k]; return m ? m[l || lang()] : String(k || ''); }
  function tx(o) { if (!o) return ''; return (lang() === 'en' ? (o.en || o.fa) : o.fa) || ''; }
  function sev(n) { return n.severity === 'danger' ? 'bad' : n.severity === 'warn' ? 'warn' : n.severity === 'success' ? 'ok' : 'info'; }
  function toast(m, k) {
    var b = el('toasts'); if (!b) return;
    var d = document.createElement('div'); d.className = 'toast ' + (k || 'info'); d.textContent = m;
    b.appendChild(d); setTimeout(function () { d.classList.add('out'); setTimeout(function () { d.remove(); }, 320); }, 4200);
  }
  function ago(ts) {
    if (!ts) return '';
    var s = Math.floor(Date.now() / 1000) - ts;
    if (s < 60) return lang() === 'en' ? 'just now' : 'همین حالا';
    if (s < 3600) return Math.floor(s / 60) + (lang() === 'en' ? ' min ago' : ' دقیقه پیش');
    if (s < 86400) return Math.floor(s / 3600) + (lang() === 'en' ? ' h ago' : ' ساعت پیش');
    return Math.floor(s / 86400) + (lang() === 'en' ? ' d ago' : ' روز پیش');
  }

  function ensureModal() {
    if (modal) return modal;
    modal = document.createElement('div');
    modal.className = 'modal'; modal.id = 'ngNoticeModal';
    modal.innerHTML = '<div class="modal-box"><div class="modal-head"><h3 id="ngNmTitle">—</h3>' +
      '<button class="ghost-btn sm" id="ngNmClose" type="button">' + (lang() === 'en' ? 'Close' : 'بستن') + '</button></div>' +
      '<div id="ngNmBody"></div></div>';
    document.body.appendChild(modal);
    el('ngNmClose').onclick = function () { modal.classList.remove('show'); el('ngNmBody').innerHTML = ''; };
    modal.addEventListener('click', function (e) { if (e.target === modal) { modal.classList.remove('show'); el('ngNmBody').innerHTML = ''; } });
    return modal;
  }
  function openMedia(n) {
    ensureModal();
    el('ngNmTitle').textContent = tx(n.title);
    var body = el('ngNmBody');
    body.innerHTML = '<div class="empty-mini">' + (lang() === 'en' ? 'Loading…' : 'در حال دریافت…') + '</div>';
    modal.classList.add('show');
    NG.noticesMedia(n.id).then(function (r) {
      if (!r || !r.ok) { body.innerHTML = '<div class="empty-mini">' + h((r && r.error) || 'خطا') + '</div>'; return; }
      if (r.kind === 'video') {
        body.innerHTML = '<video controls playsinline style="width:100%;border-radius:12px;background:#000" src="' + h(r.url) + '"></video>';
      } else {
        body.innerHTML = '<img alt="" style="width:100%;border-radius:12px" src="' + h(r.dataUri) + '">';
      }
    });
  }

  function addServers(n) {
    var pl = n.payload || {}, links = Array.isArray(pl.links) ? pl.links : [];
    if (pl.subUrl && NG.subInfo) {
      NG.subInfo(pl.subUrl).then(function (i) {
        var l = (i && i.links) || [];
        if (l.length) doAdd(l, pl.name || n.title.fa); else toast(lang() === 'en' ? 'No servers found' : 'سروری یافت نشد', 'warn');
      });
      return;
    }
    if (!links.length) { toast(lang() === 'en' ? 'No codes in this notice' : 'کدی در این اعلان نیست', 'warn'); return; }
    doAdd(links, pl.name || tx(n.title));
  }
  function doAdd(links, group) {
    NG.getConfig().then(function (c) {
      c = c || {}; c.servers = Array.isArray(c.servers) ? c.servers : [];
      var chain = Promise.resolve(0);
      links.forEach(function (l) {
        chain = chain.then(function (ok) {
          return NG.parseServer(l).then(function (s) {
            if (s && s.address) { s.group = s.group || group; c.servers.push(s); return ok + 1; }
            return ok;
          }).catch(function () { return ok; });
        });
      });
      chain.then(function (ok) {
        if (!ok) { toast(lang() === 'en' ? 'No valid codes' : 'کد معتبری نبود', 'error'); return; }
        if (!c.activeServerId) c.activeServerId = c.servers[0].id;
        NG.saveConfig(c).then(function () {
          toast(ok + (lang() === 'en' ? ' servers added' : ' سرور اضافه شد'), 'success');
          NG.noticesMarkRead(n_id);
        });
      });
    });
  }
  var n_id = 0;

  function bell() {
    if (el('ngNoticeBell')) return true;
    var host = document.querySelector('.topbar-actions');
    if (!host) return false;
    var b = document.createElement('button');
    b.className = 'icon-btn'; b.id = 'ngNoticeBell'; b.type = 'button';
    b.title = lang() === 'en' ? 'Notifications' : 'اعلان‌ها';
    b.style.position = 'relative';
    b.innerHTML = '<svg class="ic" aria-hidden="true"><use href="#i-bell"></use></svg>' +
      '<span id="ngNoticeBadge" hidden style="position:absolute;top:-4px;inset-inline-end:-4px;min-width:17px;height:17px;border-radius:99px;background:var(--danger);color:#fff;font-size:10px;font-weight:800;display:grid;place-items:center;padding:0 4px">0</span>';
    host.insertBefore(b, host.firstChild);
    b.onclick = function () {
      var nav = document.querySelector('.nav-item[data-page="support"]');
      if (nav) nav.click();
      setTimeout(function () { var c = el('ngNoticeCard'); if (c) c.scrollIntoView({ behavior: 'smooth', block: 'start' }); }, 120);
    };
    return true;
  }
  function card() {
    if (el('ngNoticeCard')) return true;
    var host = el('page-support');
    if (!host) return false;
    var c = document.createElement('div');
    c.className = 'card'; c.id = 'ngNoticeCard';
    c.innerHTML = '<div class="card-head"><h3>' + (lang() === 'en' ? 'Official notices' : 'اعلان‌های رسمی') + '</h3>' +
      '<div class="head-tools"><span class="tag info" id="ngNcCount">0</span>' +
      '<button class="mini-btn" id="ngNcRefresh" type="button">' + (lang() === 'en' ? 'Refresh' : 'بروزرسانی') + '</button>' +
      '<button class="mini-btn" id="ngNcRead" type="button">' + (lang() === 'en' ? 'Mark all read' : 'خواندم همه') + '</button></div></div>' +
      '<div class="notice-status" id="ngNcStatus"></div>' +
      '<div class="server-list" id="ngNcList"></div>';
    host.insertBefore(c, host.firstChild);
    el('ngNcRefresh').onclick = function () {
      var b = el('ngNcRefresh'); if (b) { b.disabled = true; }
      status(lang() === 'en' ? 'Refreshing…' : 'در حال بروزرسانی…', '');
      Promise.resolve(NG.noticesRefresh()).then(function (r) {
        if (b) b.disabled = false;
        paint(r);
        if (r && r.error) toast((lang() === 'en' ? 'Could not refresh: ' : 'بروزرسانی ناموفق: ') + r.error, 'error');
      }).catch(function (e) {
        if (b) b.disabled = false;
        status((lang() === 'en' ? 'Refresh failed: ' : 'بروزرسانی ناموفق: ') + (e && e.message || ''), 'bad');
      });
    };
    el('ngNcRead').onclick = function () { NG.noticesMarkAll().then(paint); };
    return true;
  }
  function status(text, kind) {
    var el2 = el('ngNcStatus'); if (!el2) return;
    el2.textContent = text || '';
    el2.className = 'notice-status' + (kind ? ' ' + kind : '');
    el2.hidden = !text;
  }
  function stamp(ts) {
    if (!ts) return '';
    try {
      var d = new Date(ts);
      var p = function (n) { return (n < 10 ? '0' : '') + n; };
      return p(d.getHours()) + ':' + p(d.getMinutes());
    } catch (e) { return ''; }
  }
  function paint(st) {
    if (st) {
      S.items = st.items || []; S.read = st.read || []; S.unread = st.unread || 0;
      S.at = st.at || 0; S.error = st.error || ''; S.source = st.source || ''; S.url = st.url || '';
      if (S.error) {
        var host = '';
        try { host = S.url ? new URL(S.url).host : ''; } catch (e) { host = ''; }
        status((lang() === 'en' ? 'Could not fetch notices: ' : 'دریافت اعلان‌ها ناموفق بود: ') + S.error + (host ? ' (' + host + ')' : ''), 'bad');
      }
      else if (S.at) status((lang() === 'en' ? 'Last update: ' : 'آخرین بروزرسانی: ') + stamp(S.at) +
        (S.items.length ? (lang() === 'en' ? ' · ' + S.items.length + ' notice(s)' : ' · ' + S.items.length + ' اعلان') : ''), '');
    }
    var badge = el('ngNoticeBadge');
    if (badge) { badge.hidden = !S.unread; badge.textContent = String(S.unread); }
    var nav = document.querySelector('.nav-item[data-page="support"]');
    if (nav) {
      var dot = nav.querySelector('.nav-count');
      if (!dot && S.unread) { dot = document.createElement('em'); dot.className = 'nav-count'; nav.appendChild(dot); }
      if (dot) { dot.textContent = String(S.unread); dot.hidden = !S.unread; }
    }
    var box = el('ngNcList'); if (!box) return;
    var cnt = el('ngNcCount'); if (cnt) cnt.textContent = String(S.items.length);
    if (!S.items.length) {
      var msg = S.error
        ? (lang() === 'en' ? 'Notices could not be loaded. Check your connection and press Refresh.' : 'اعلان‌ها دریافت نشد. اتصال اینترنت را بررسی کنید و «بروزرسانی» را بزنید.')
        : (lang() === 'en' ? 'No notices yet.' : 'هنوز اعلانی منتشر نشده است.');
      box.innerHTML = '<div class="empty-mini">' + msg + '</div>';
      return;
    }
    box.innerHTML = S.items.map(function (n) {
      var un = S.read.indexOf(n.id) < 0;
      var acts = '';
      if (n.media) acts += '<button class="mini-btn" data-nm="' + n.id + '">' + (n.media.kind === 'video' ? (lang() === 'en' ? 'Play' : 'پخش') : (lang() === 'en' ? 'View' : 'نمایش')) + '</button>';
      if (n.kind === 'server') acts += '<button class="mini-btn" data-na="' + n.id + '">' + (lang() === 'en' ? 'Add servers' : 'افزودن سرورها') + '</button>';
      if (n.kind === 'link' && n.payload && n.payload.url) acts += '<button class="mini-btn" data-nl="' + n.id + '">' + (lang() === 'en' ? 'Open' : 'باز کردن') + '</button>';
      acts += '<button class="mini-btn" data-nd="' + n.id + '">' + (lang() === 'en' ? 'Dismiss' : 'بستن') + '</button>';
      return '<div class="srv' + (un ? ' active' : '') + '"><div class="srv-main">' +
        '<div class="srv-name">' + (n.pinned ? '📌 ' : '') + h(tx(n.title)) + ' <span class="tag ' + sev(n) + '">' + h(kindLabel(n.kind)) + '</span>' +
        (un ? ' <span class="tag ok">' + (lang() === 'en' ? 'new' : 'جدید') + '</span>' : '') + '</div>' +
        '<div class="srv-sub" style="font-family:inherit;font-size:12px">' + h(tx(n.body)).slice(0, 400) + '</div>' +
        '<div class="srv-sub">' + h(ago(n.createdAt)) + '</div></div>' +
        '<div class="srv-actions">' + acts + '</div></div>';
    }).join('');
    box.querySelectorAll('[data-nm]').forEach(function (b) { b.onclick = function () { var n = find(b.dataset.nm); if (n) { NG.noticesMarkRead(n.id); openMedia(n); } }; });
    box.querySelectorAll('[data-na]').forEach(function (b) { b.onclick = function () { var n = find(b.dataset.na); if (n) { n_id = n.id; addServers(n); } }; });
    box.querySelectorAll('[data-nl]').forEach(function (b) { b.onclick = function () { var n = find(b.dataset.nl); if (n && n.payload && n.payload.url) { NG.noticesMarkRead(n.id); NG.openExternal(n.payload.url); } }; });
    box.querySelectorAll('[data-nd]').forEach(function (b) { b.onclick = function () { NG.noticesDismiss(parseInt(b.dataset.nd)).then(paint); }; });
  }
  function find(id) { return S.items.filter(function (x) { return String(x.id) === String(id); })[0]; }

  function boot() {
    var a = bell(), b = card();
    if ((!a || !b) && ++tries < 30) { setTimeout(boot, 700); return; }
    if (NG.noticesList) NG.noticesList().then(paint);
    if (NG.onNoticesState) NG.onNoticesState(paint);
    if (window.NGI18N) window.addEventListener('ng:lang', function () { try { if (NG.noticesList) NG.noticesList().then(paint); } catch (e) {} });
  if (NG.onNoticesNew) NG.onNoticesNew(function (d) {
      toast((d.count || 1) + (lang() === 'en' ? ' new notice(s)' : ' اعلان جدید'), 'info');
      if (NG.noticesList) NG.noticesList().then(paint);
    });
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot); else boot();
  try { new MutationObserver(function () { if (!el('ngNoticeCard') || !el('ngNoticeBell')) boot(); }).observe(document.body, { childList: true, subtree: true }); } catch (e) {}
})();