'use strict';
(function () {
  var NG = window.NetGozar;
  if (!NG) return;
  var GB = 1073741824, range = 1, tries = 0, healthRows = [], curGame = 'pubg';

  function fb(b) {
    b = Number(b) || 0;
    if (b < 1024) return Math.round(b) + ' B';
    if (b < 1048576) return Math.round(b / 1024) + ' KB';
    if (b < GB) return Math.round(b / 1048576) + ' MB';
    var g = b / GB;
    return (g >= 10 ? Math.round(g) : Math.round(g * 10) / 10) + ' GB';
  }
  function h(s) { return String(s == null ? '' : s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;'); }
  function el(i) { return document.getElementById(i); }
  function toast(m, k) {
    var b = el('toasts'); if (!b) return;
    var d = document.createElement('div'); d.className = 'toast ' + (k || 'info'); d.textContent = m;
    b.appendChild(d); setTimeout(function () { d.classList.add('out'); setTimeout(function () { d.remove(); }, 320); }, 3200);
  }
  function lc(ms) { return ms == null ? '' : ms < 60 ? 'good' : ms < 120 ? 'ok' : ms < 250 ? 'warn' : 'bad'; }

  /* ---------- صفحهٔ مصرف داده در منو ---------- */
  function addNav() {
    if (el('navUsageItem')) return true;
    var nav = document.querySelector('.nav');
    if (!nav) return false;
    var b = document.createElement('button');
    b.className = 'nav-item'; b.id = 'navUsageItem'; b.type = 'button';
    b.innerHTML = '<svg class="ic" aria-hidden="true"><use href="#i-gauge"></use></svg><span>مصرف داده</span>';
    var ref = nav.querySelector('[data-page="logs"]');
    if (ref && ref.parentNode === nav) nav.insertBefore(b, ref); else nav.appendChild(b);
    b.addEventListener('click', function (ev) {
      ev.preventDefault(); ev.stopImmediatePropagation();
      document.querySelectorAll('.page').forEach(function (p) { p.classList.remove('active'); });
      document.querySelectorAll('.nav-item').forEach(function (x) { x.classList.toggle('active', x === b); });
      var pg = el('page-usage'); if (pg) pg.classList.add('active');
      var t = el('pageTitle'); if (t) t.textContent = 'مصرف داده';
      var c = el('pageCrumb'); if (c) c.textContent = 'DATA USAGE';
      document.body.classList.remove('nav-open');
      var m = document.querySelector('.main'); if (m) m.scrollTop = 0;
      loadUsage();
    }, true);
    return true;
  }
  function addPage() {
    if (el('page-usage')) return true;
    var main = document.querySelector('.main');
    if (!main) return false;
    var pg = document.createElement('section');
    pg.className = 'page'; pg.id = 'page-usage';
    pg.innerHTML =
      '<div class="card"><div class="card-head"><h3>مصرف داده</h3><div class="head-tools">' +
      '<div class="seg" id="uRange"><button data-r="1" class="active" type="button">امروز</button>' +
      '<button data-r="7" type="button">۷ روز</button><button data-r="30" type="button">۳۰ روز</button></div>' +
      '<button class="mini-btn" id="uRefresh" type="button">بروزرسانی</button>' +
      '<button class="mini-btn" id="uExport" type="button">خروجی JSON</button>' +
      '<button class="mini-btn" id="uReset" type="button">پاک کردن</button></div></div>' +
      '<div class="metric-row" id="uStats"></div>' +
      '<div class="spark" id="uChart" style="height:70px"></div>' +
      '<div class="two-col" style="margin-top:14px">' +
      '<div><div class="muted" style="font-weight:800;margin-bottom:8px">مصرف هر سرور</div><div class="server-list" id="uServers"></div></div>' +
      '<div><div class="muted" style="font-weight:800;margin-bottom:8px">مصرف برنامه‌ها <span class="tag info">تخمینی</span></div><div class="app-list" id="uApps"></div></div>' +
      '</div><div class="muted" id="uNote" style="margin-top:10px">—</div></div>';
    main.appendChild(pg);
    el('uRange').querySelectorAll('[data-r]').forEach(function (b) {
      b.addEventListener('click', function () {
        range = parseInt(b.dataset.r, 10) || 1;
        el('uRange').querySelectorAll('[data-r]').forEach(function (x) { x.classList.toggle('active', x === b); });
        loadUsage();
      });
    });
    el('uRefresh').addEventListener('click', loadUsage);
    el('uExport').addEventListener('click', function () {
      Promise.resolve(NG.usageExport()).then(function (d) {
        if (!d) return;
        var blob = new Blob([JSON.stringify(d, null, 2)], { type: 'application/json;charset=utf-8' });
        var a = document.createElement('a'); a.href = URL.createObjectURL(blob); a.download = 'netgozar-usage.json'; a.click();
        setTimeout(function () { URL.revokeObjectURL(a.href); }, 3000);
        toast('خروجی ذخیره شد', 'success');
      });
    });
    el('uReset').addEventListener('click', function () {
      if (!confirm('همهٔ آمار مصرف پاک شود؟')) return;
      Promise.resolve(NG.usageReset()).then(function () { loadUsage(); toast('آمار پاک شد', 'info'); });
    });
    setInterval(function () { var p = el('page-usage'); if (p && p.classList.contains('active')) loadUsage(); }, 15000);
    loadUsage();
    return true;
  }
  function mcard(lbl, val, kind) {
    return '<div class="m-card"><div class="m-top"><span class="m-ico ' + kind + '"></span><span class="m-lbl">' + h(lbl) + '</span></div><div class="m-val">' + h(val) + '</div></div>';
  }
  function loadUsage() {
    if (!el('uStats')) return;
    Promise.resolve(NG.usageSummary(range)).then(function (s) {
      if (!s) return;
      var tun = (s.up || 0) + (s.down || 0), net = (s.ifaceRx || 0) + (s.ifaceTx || 0);
      var hrs = Math.floor((s.seconds || 0) / 3600), mins = Math.floor(((s.seconds || 0) % 3600) / 60);
      el('uStats').innerHTML =
        mcard('دانلود تونل', fb(s.down), 'down') + mcard('آپلود تونل', fb(s.up), 'up') +
        mcard('کل تونل', fb(tun), 'quota') + mcard('کل اینترنت', fb(net), 'srv') +
        mcard('زمان اتصال', hrs + 'س ' + mins + 'د', 'days') +
        mcard('این جلسه', fb((s.session && (s.session.up + s.session.down)) || 0), 'game');
      var ser = s.series || [], mx = Math.max.apply(null, [1].concat(ser.map(function (x) { return (x.up || 0) + (x.down || 0); })));
      el('uChart').innerHTML = ser.map(function (x) {
        var v = (x.up || 0) + (x.down || 0);
        return '<i title="' + h(x.day) + ': ' + fb(v) + '" style="height:' + Math.max(3, v / mx * 100) + '%"></i>';
      }).join('');
      var sl = s.servers || [];
      el('uServers').innerHTML = sl.length ? sl.slice(0, 25).map(function (x) {
        return '<div class="gs-row"><div class="gs-info"><b>' + h(x.name || x.id) + '</b><span>↓ ' + fb(x.down) + ' · ↑ ' + fb(x.up) + '</span></div>' +
          '<span class="metric ok">' + fb((x.up || 0) + (x.down || 0)) + '</span></div>';
      }).join('') : '<div class="empty-mini">مصرفی ثبت نشده.</div>';
      var al = s.apps || [];
      el('uApps').innerHTML = al.length ? al.slice(0, 25).map(function (x) {
        return '<div class="app-item"><span>' + h(x.name) + '</span><span class="metric">' + fb((x.up || 0) + (x.down || 0)) + '</span></div>';
      }).join('') : '<div class="empty-mini">برنامه‌ای شناسایی نشد.</div>';
      el('uNote').textContent = 'کل از ابتدا: ↓ ' + fb(s.allTime.down) + ' · ↑ ' + fb(s.allTime.up) +
        ' — سهم برنامه‌ها از تعداد اتصال فعال به پروکسی محاسبه می‌شود (تخمینی).';
    });
  }

  /* ---------- گیمینگ بهبودیافته ---------- */
  function addGaming() {
    if (el('ngGameCard')) return true;
    var host = el('page-gaming');
    if (!host) return false;
    var box = document.createElement('div');
    box.id = 'ngGameCard'; box.className = 'card';
    box.style.borderColor = 'rgba(163,230,53,.3)';
    box.innerHTML =
      '<div class="card-head"><h3>سرورهای پاک بازی</h3><div class="head-tools">' +
      '<span class="st" id="gState">—</span>' +
      '<select id="gGame" class="mini-input"></select>' +
      '<button class="mini-btn" id="gTest" type="button">تست همه</button>' +
      '<button class="mini-btn" id="gBest" type="button">بهترین</button>' +
      '<button class="mini-btn" id="gHide" type="button">حذف ناموفق‌ها</button></div></div>' +
      '<div class="server-list" id="gList"><div class="empty-mini">یک بازی انتخاب و «تست همه» را بزنید.</div></div>' +
      '<div class="muted" id="gNote" style="margin-top:10px">سرورهای تکراری ادغام شده‌اند؛ فقط نقاط پاسخ‌گو باقی می‌مانند.</div>';
    host.insertBefore(box, host.firstChild);
    var hideDead = false;
    Promise.resolve(NG.gamingCatalog()).then(function (l) {
      var sel = el('gGame');
      sel.innerHTML = (l || []).map(function (g) {
        return '<option value="' + h(g.id) + '">' + h(g.e) + ' ' + h(g.n) + ' (' + g.count + ')</option>';
      }).join('');
      if (l && l.length) curGame = l[0].id;
      sel.addEventListener('change', function () { curGame = sel.value; healthRows = []; paintG(); });
    });
    el('gTest').addEventListener('click', function () {
      el('gState').textContent = 'در حال تست…'; el('gState').className = 'st warn';
      healthRows = [];
      Promise.resolve(NG.gamingHealth(curGame)).then(function (rows) {
        healthRows = rows || []; paintG();
        var ok = healthRows.filter(function (x) { return x.ok; }).length;
        el('gState').textContent = ok + '/' + healthRows.length + ' سالم';
        el('gState').className = 'st ' + (ok ? 'ok' : 'bad');
        toast(ok + ' سرور سالم از ' + healthRows.length, ok ? 'success' : 'warn');
      });
    });
    el('gBest').addEventListener('click', function () {
      var ok = healthRows.filter(function (x) { return x.ok; });
      if (!ok.length) { toast('اول «تست همه» را بزنید', 'warn'); return; }
      var b = ok[0];
      el('gNote').textContent = 'پیشنهاد: ' + b.name + ' (' + b.host + ') — پینگ ' + b.ms + ' ms · Jitter ' + (b.jitter || 0) + ' ms · Score ' + b.score;
      toast('بهترین: ' + b.name + ' — ' + b.ms + ' ms', 'success');
    });
    el('gHide').addEventListener('click', function () {
      hideDead = !hideDead;
      el('gHide').textContent = hideDead ? 'نمایش همه' : 'حذف ناموفق‌ها';
      paintG();
    });
    if (NG.onGamingHealth) NG.onGamingHealth(function (row) {
      if (!row) return;
      var i = -1;
      for (var k = 0; k < healthRows.length; k++) if (healthRows[k].id === row.id) { i = k; break; }
      if (i >= 0) healthRows[i] = row; else healthRows.push(row);
      paintG();
    });
    function paintG() {
      var box = el('gList'); if (!box) return;
      var rows = healthRows.slice().sort(function (a, b) { return (a.score == null ? 1e9 : a.score) - (b.score == null ? 1e9 : b.score); });
      if (hideDead) rows = rows.filter(function (r) { return r.ok; });
      if (!rows.length) { box.innerHTML = '<div class="empty-mini">موردی نیست — «تست همه» را بزنید.</div>'; return; }
      box.innerHTML = rows.map(function (r) {
        return '<div class="gs-row' + (r.ok && r === rows[0] ? ' sel' : '') + '">' +
          '<div class="gs-info"><b>' + h(r.name) + '</b><span dir="ltr">' + h(r.host) + ':' + r.port + '</span></div>' +
          '<span class="metric ' + lc(r.ms) + '">' + (r.ok ? r.ms + ' ms' : 'ناموفق') + '</span>' +
          (r.ok ? '<span class="metric">J:' + (r.jitter || 0) + '</span><span class="metric ok">S:' + r.score + '</span>' : '<span class="tag bad">حذف</span>') +
          '</div>';
      }).join('');
    }
    return true;
  }

  function boot() {
    var a = addNav(), b = addPage(), c = addGaming();
    if ((!a || !b || !c) && ++tries < 30) setTimeout(boot, 700);
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot);
  else boot();
  try {
    new MutationObserver(function () { if (!el('page-usage') || !el('ngGameCard') || !el('navUsageItem')) boot(); })
      .observe(document.body, { childList: true, subtree: true });
  } catch (e) {}
})();