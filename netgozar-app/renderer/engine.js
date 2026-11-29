'use strict';
(function () {
  var NG = window.NetGozar;
  if (!NG) return;
  var tries = 0;

  function h(s) { return String(s == null ? '' : s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;'); }
  function cardOf(el) { while (el && el !== document.body) { if (el.classList && el.classList.contains('card')) return el; el = el.parentElement; } return null; }
  function toast(m, k) {
    var b = document.getElementById('toasts'); if (!b) return;
    var d = document.createElement('div'); d.className = 'toast ' + (k || 'info'); d.textContent = m;
    b.appendChild(d); setTimeout(function () { d.classList.add('out'); setTimeout(function () { d.remove(); }, 320); }, 3200);
  }

  /* ---------- کارت موتور اتصال ---------- */
  function buildEngine() {
    if (document.getElementById('ngEngineBox')) return true;
    var anchor = document.getElementById('btnCoreTest') || document.getElementById('coreStateText') || document.getElementById('xrayPathView');
    var host = cardOf(anchor) || document.getElementById('page-settings');
    if (!host) return false;
    var box = document.createElement('div');
    box.id = 'ngEngineBox'; box.className = 'card';
    box.style.marginTop = '14px'; box.style.borderColor = 'rgba(163,230,53,.28)';
    box.innerHTML =
      '<div class="card-head"><h3>موتور اتصال</h3><div class="head-tools"><span class="st" id="ngEngChip">—</span></div></div>' +
      '<div class="core-state" style="margin-top:0"><span class="dot off" id="ngEngDot"></span>' +
      '<b id="ngEngState" style="flex:1;min-width:120px">در حال بررسی…</b><span class="muted mono" id="ngEngVer"></span></div>' +
      '<div class="progress-wrap" id="ngEngProg" hidden><div class="progress"><i id="ngEngBar"></i></div><span class="muted" id="ngEngPct">0%</span></div>' +
      '<div class="muted" id="ngEngLink" style="margin:8px 0;font-family:Consolas,monospace;direction:ltr;text-align:left;overflow-wrap:anywhere"></div>' +
      '<div class="btn-row"><button class="primary-btn sm" id="ngEngDl" type="button">بررسی و دانلود از سایت</button>' +
      '<button class="ghost-btn sm" id="ngEngSearch" type="button">جستجوی خودکار</button>' +
      '<button class="ghost-btn sm" id="ngEngFolder" type="button">پوشه هسته</button></div>' +
      '<p class="muted" style="margin-top:10px">اگر هسته روی سیستم نباشد، برنامه خودش آن را از سایت دریافت و نصب می‌کند.</p>';
    host.appendChild(box);

    var chip = document.getElementById('ngEngChip'), dot = document.getElementById('ngEngDot'),
        st = document.getElementById('ngEngState'), ver = document.getElementById('ngEngVer'),
        prog = document.getElementById('ngEngProg'), bar = document.getElementById('ngEngBar'),
        pct = document.getElementById('ngEngPct'), link = document.getElementById('ngEngLink'),
        dl = document.getElementById('ngEngDl');

    function refresh() {
      Promise.resolve(NG.coreInfo()).then(function (i) {
        if (!i) return;
        var ok = !!i.valid;
        dot.className = 'dot ' + (ok ? 'on' : 'off');
        chip.className = 'st ' + (ok ? 'ok' : (i.exists ? 'warn' : 'bad'));
        chip.textContent = ok ? 'آماده' : (i.exists ? 'نامعتبر' : 'نیاز به دانلود');
        st.textContent = ok ? 'هسته آماده است' : (i.reason || 'هسته در دسترس نیست');
        ver.textContent = i.version ? 'نسخه ' + i.version : '';
      });
      if (NG.coreManifest) Promise.resolve(NG.coreManifest()).then(function (m) { if (m && m.url) link.textContent = 'لینک: ' + m.url; });
    }
    dl.addEventListener('click', function () {
      dl.disabled = true; st.textContent = 'در حال دریافت…';
      Promise.resolve((NG.coreDownload || NG.ensureCore)()).then(function () { refresh(); dl.disabled = false; });
    });
    document.getElementById('ngEngSearch').addEventListener('click', function () { NG.coreSearch(); });
    document.getElementById('ngEngFolder').addEventListener('click', function () { NG.coreOpenFolder(); });
    if (NG.onCore) NG.onCore(function (d) {
      if (!d) return;
      if (d.type === 'downloading') {
        prog.hidden = false;
        var p = Math.max(0, Math.min(100, d.percent || 0));
        bar.style.width = p + '%'; pct.textContent = p + '%';
        st.textContent = 'در حال دانلود هسته…'; chip.className = 'st warn'; chip.textContent = 'دانلود'; dot.className = 'dot busy';
      } else if (d.type === 'installed' || d.type === 'uptodate') {
        prog.hidden = true; chip.className = 'st ok'; chip.textContent = 'آماده'; dot.className = 'dot on'; refresh();
      } else if (d.type === 'error') {
        st.textContent = 'خطا: ' + (d.message || ''); chip.className = 'st bad'; chip.textContent = 'خطا'; dot.className = 'dot off';
      }
    });
    refresh();
    Promise.resolve(NG.coreInfo()).then(function (i) { if (i && !i.valid) NG.ensureCore(); });
    return true;
  }

  /* ---------- نوار سریع DNS ---------- */
  function buildDnsBar() {
    if (document.getElementById('ngDnsBar')) return true;
    var host = document.getElementById('page-dns');
    if (!host) return false;
    var first = host.querySelector('.card');
    var bar = document.createElement('div');
    bar.id = 'ngDnsBar'; bar.className = 'card';
    bar.style.borderColor = 'rgba(34,211,238,.28)';
    bar.innerHTML =
      '<div class="card-head"><h3>اعمال سریع روی همه کارت‌ها</h3><div class="head-tools"><span class="st" id="ngDnsState">—</span></div></div>' +
      '<div class="form-grid three">' +
      '<label class="f"><span>DNS اول</span><input id="ngDns1" dir="ltr" placeholder="1.1.1.1"></label>' +
      '<label class="f"><span>DNS دوم</span><input id="ngDns2" dir="ltr" placeholder="1.0.0.1"></label>' +
      '<label class="f"><span>کارت شبکه</span><select id="ngDnsAd"><option value="">همه کارت‌های فعال</option></select></label>' +
      '</div><div class="btn-row">' +
      '<button class="primary-btn sm" id="ngDnsApply" type="button">اعمال روی همه</button>' +
      '<button class="ghost-btn sm" id="ngDnsCf" type="button">Cloudflare</button>' +
      '<button class="ghost-btn sm" id="ngDnsGg" type="button">Google</button>' +
      '<button class="ghost-btn sm" id="ngDnsShecan" type="button">شکن</button>' +
      '<button class="ghost-btn sm" id="ngDnsReset" type="button">پیش‌فرض شبکه</button>' +
      '<button class="ghost-btn sm" id="ngDnsFlush" type="button">پاک کردن کش</button></div>' +
      '<div class="muted" id="ngDnsMsg" style="margin-top:10px">—</div>';
    if (first && first.parentNode === host) host.insertBefore(bar, first); else host.appendChild(bar);

    var msg = document.getElementById('ngDnsMsg'), state = document.getElementById('ngDnsState');
    function fillAdapters() {
      Promise.resolve(NG.getAdapters()).then(function (l) {
        var s = document.getElementById('ngDnsAd'); if (!s) return;
        s.innerHTML = '<option value="">همه کارت‌های فعال</option>' + (l || []).map(function (a) {
          return '<option value="' + h(a.Name) + '">' + h(a.Name) + ' — ' + h(a.Status || '') + '</option>';
        }).join('');
        state.className = 'st ok'; state.textContent = (l || []).length + ' کارت';
      });
    }
    function apply(p1, p2) {
      var ad = document.getElementById('ngDnsAd').value;
      msg.textContent = 'در حال اعمال…';
      Promise.resolve(NG.setDns({ mode: 'custom', name: 'سریع', primary: p1, secondary: p2, adapter: ad })).then(function (r) {
        if (r && r.ok) { msg.textContent = 'روی ' + (r.applied || 0) + ' کارت اعمال شد' + (r.adapters ? ': ' + r.adapters.join('، ') : ''); toast('DNS اعمال شد', 'success'); }
        else { msg.textContent = (r && r.error) || 'اعمال نشد'; toast('اعمال DNS ناموفق', 'error'); }
      });
    }
    document.getElementById('ngDnsApply').addEventListener('click', function () {
      var p1 = document.getElementById('ngDns1').value.trim(), p2 = document.getElementById('ngDns2').value.trim();
      if (!p1) { toast('DNS اول را وارد کنید', 'warn'); return; }
      apply(p1, p2);
    });
    document.getElementById('ngDnsCf').addEventListener('click', function () { document.getElementById('ngDns1').value = '1.1.1.1'; document.getElementById('ngDns2').value = '1.0.0.1'; apply('1.1.1.1', '1.0.0.1'); });
    document.getElementById('ngDnsGg').addEventListener('click', function () { document.getElementById('ngDns1').value = '8.8.8.8'; document.getElementById('ngDns2').value = '8.8.4.4'; apply('8.8.8.8', '8.8.4.4'); });
    document.getElementById('ngDnsShecan').addEventListener('click', function () { document.getElementById('ngDns1').value = '178.22.122.100'; document.getElementById('ngDns2').value = '185.51.200.2'; apply('178.22.122.100', '185.51.200.2'); });
    document.getElementById('ngDnsReset').addEventListener('click', function () {
      Promise.resolve(NG.resetDns()).then(function (r) { msg.textContent = (r && r.ok) ? 'به پیش‌فرض شبکه برگشت' : 'ناموفق'; });
    });
    document.getElementById('ngDnsFlush').addEventListener('click', function () { NG.flushDns().then(function () { msg.textContent = 'کش DNS پاک شد'; }); });
    fillAdapters();
    return true;
  }

  /* ---------- پنل سریع حالت بازی ---------- */
  function buildGameBar() {
    if (document.getElementById('ngGameBar')) return true;
    var host = document.getElementById('page-gaming');
    if (!host) return false;
    var first = host.querySelector('.card');
    var box = document.createElement('div');
    box.id = 'ngGameBar'; box.className = 'card';
    box.style.borderColor = 'rgba(163,230,53,.3)';
    box.innerHTML =
      '<div class="card-head"><h3>پینگ سریع سرورهای بازی</h3><div class="head-tools"><span class="st" id="ngGameState">—</span></div></div>' +
      '<div class="btn-row" id="ngGameQuick"></div>' +
      '<div class="server-list" id="ngGameList" style="margin-top:12px"></div>' +
      '<div class="btn-row"><button class="primary-btn sm" id="ngGameTestAll" type="button">تست همه</button>' +
      '<button class="ghost-btn sm" id="ngGameBest" type="button">انتخاب بهترین</button></div>' +
      '<div class="muted" id="ngGameMsg" style="margin-top:10px">یک سرور را انتخاب و تست کنید.</div>';
    if (first && first.parentNode === host) host.insertBefore(box, first); else host.appendChild(box);

    var TARGETS = [
      { name: 'Cloudflare', host: '1.1.1.1', port: 443 },
      { name: 'AWS بحرین', host: '157.175.0.1', port: 443 },
      { name: 'AWS سنگاپور', host: '13.250.0.1', port: 443 },
      { name: 'AWS فرانکفورت', host: '3.120.0.1', port: 443 },
      { name: 'AWS آمریکا', host: '3.80.0.1', port: 443 },
      { name: 'Google', host: '8.8.8.8', port: 443 }
    ];
    var results = {};
    var list = document.getElementById('ngGameList'), msg = document.getElementById('ngGameMsg');

    function cls(ms) { return ms == null ? '' : ms < 60 ? 'good' : ms < 120 ? 'ok' : ms < 250 ? 'warn' : 'bad'; }
    function paint() {
      list.innerHTML = TARGETS.map(function (t, i) {
        var ms = results[i];
        return '<div class="gs-row"><div class="gs-info"><b>' + h(t.name) + '</b><span dir="ltr">' + h(t.host) + ':' + t.port + '</span></div>' +
          '<span class="metric ' + cls(ms) + '">' + (ms == null ? '— ms' : ms + ' ms') + '</span>' +
          '<button class="mini-btn" data-gp="' + i + '">پینگ</button></div>';
      }).join('');
      list.querySelectorAll('[data-gp]').forEach(function (b) {
        b.addEventListener('click', function () { one(parseInt(b.dataset.gp, 10)); });
      });
      var ok = Object.keys(results).filter(function (k) { return results[k] != null; });
      document.getElementById('ngGameState').textContent = ok.length + '/' + TARGETS.length;
      document.getElementById('ngGameState').className = 'st ' + (ok.length ? 'ok' : '');
    }
    function one(i) {
      var t = TARGETS[i];
      return Promise.resolve(NG.pingServer({ address: t.host, port: t.port })).then(function (ms) {
        results[i] = (typeof ms === 'number') ? ms : null; paint();
      });
    }
    document.getElementById('ngGameTestAll').addEventListener('click', function () {
      msg.textContent = 'در حال تست…';
      var q = TARGETS.map(function (_, i) { return i; });
      Promise.all(Array.from({ length: 4 }, function () {
        return (async function () { while (q.length) { await one(q.shift()); } })();
      })).then(function () { msg.textContent = 'تست کامل شد'; });
    });
    document.getElementById('ngGameBest').addEventListener('click', function () {
      var best = null, bv = 1e9;
      Object.keys(results).forEach(function (k) { var v = results[k]; if (v != null && v < bv) { bv = v; best = TARGETS[k]; } });
      if (!best) { toast('اول تست همه را بزنید', 'warn'); return; }
      msg.textContent = 'بهترین: ' + best.name + ' (' + bv + ' ms)';
      toast('بهترین سرور: ' + best.name, 'success');
    });
    document.getElementById('ngGameQuick').innerHTML = TARGETS.slice(0, 4).map(function (t, i) {
      return '<button class="mini-btn" data-gq="' + i + '">' + h(t.name) + '</button>';
    }).join('');
    document.getElementById('ngGameQuick').querySelectorAll('[data-gq]').forEach(function (b) {
      b.addEventListener('click', function () { one(parseInt(b.dataset.gq, 10)); });
    });
    paint();
    return true;
  }

  function boot() {
    var a = buildEngine(), b = buildDnsBar(), c = buildGameBar();
    if ((!a || !b || !c) && ++tries < 20) setTimeout(boot, 700);
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot);
  else boot();
  var mo = new MutationObserver(function () {
    if (!document.getElementById('ngEngineBox') || !document.getElementById('ngDnsBar') || !document.getElementById('ngGameBar')) boot();
  });
  try { mo.observe(document.body, { childList: true, subtree: true }); } catch (e) {}
})();