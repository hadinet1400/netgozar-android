<?php
/**
 * panel/check.php — بررسی سریع نشست و توکن
 * آدرس: /<مسیر>/panel/check.php
 *
 * فقط اطلاعات تشخیصی نشان می‌دهد و هیچ‌چیز را تغییر نمی‌دهد.
 */
error_reporting(E_ALL);
ini_set('display_errors', '0');
header('Content-Type: text/html; charset=utf-8');
header('Cache-Control: no-store');

$CFG = null;
foreach (array(dirname(__DIR__) . '/config.php', dirname(__DIR__, 2) . '/config.php') as $p) {
    if (is_file($p)) { $CFG = $p; break; }
}
if ($CFG) { try { require_once $CFG; } catch (Throwable $e) {} }

if (!defined('NG_LIB_ONLY')) define('NG_LIB_ONLY', 1);
$libOk = false;
$libPath = dirname(__DIR__) . '/routes/admin.php';
if (is_file($libPath)) {
    try { require_once $libPath; $libOk = function_exists('ngTokenRead'); } catch (Throwable $e) {}
}

$cookie = isset($_COOKIE['ng_token']) ? (string)$_COOKIE['ng_token'] : '';
$qToken = isset($_GET['t']) ? trim((string)$_GET['t']) : '';
$token = $qToken !== '' ? $qToken : $cookie;

$valid = false; $who = ''; $err = '';
if ($token !== '' && $libOk) {
    try {
        $d = ngTokenRead($token);
        if (is_array($d) && !empty($d['u'])) {
            $row = ngAdminFind((string)$d['u']);
            if ($row) { $valid = true; $who = function_exists('ngAdminName') ? ngAdminName($row) : (string)$d['u']; }
            else $err = 'توکن معتبر است ولی کاربر «' . $d['u'] . '» در جدول مدیران نیست.';
        } else {
            $err = 'امضا یا انقضای توکن معتبر نیست (کلید نشست عوض شده یا توکن کهنه است).';
        }
    } catch (Throwable $e) { $err = $e->getMessage(); }
} elseif ($token === '') {
    $err = 'هیچ توکنی در کوکی یا آدرس نیست.';
} elseif (!$libOk) {
    $err = 'کتابخانهٔ توکن (routes/admin.php) بارگذاری نشد.';
}

$h = function ($s) { return htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8'); };
?>
<!doctype html><html lang="fa" dir="rtl"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>بررسی نشست</title>
<style>
 body{margin:0;background:#04080f;color:#e8ecf8;font:15px/1.9 Tahoma,sans-serif;padding:24px}
 .w{max-width:760px;margin:0 auto}
 .c{background:#0d1a2b;border:1px solid #22344b;border-radius:14px;padding:18px;margin-bottom:14px}
 h1{font-size:18px;margin:0 0 12px}
 .r{display:flex;justify-content:space-between;gap:14px;padding:7px 0;border-bottom:1px dashed #22344b;font-size:13.5px}
 .r:last-child{border:0}
 .k{color:#8b9cba}
 .ok{color:#2fd47a;font-weight:700}.bad{color:#ff5d6c;font-weight:700}
 code{background:#0a1524;padding:2px 6px;border-radius:6px;direction:ltr;display:inline-block;font-size:12px;word-break:break-all}
 a{color:#22d3ee}
</style>
<div class="w">
  <div class="c">
    <h1>بررسی نشست پنل</h1>
    <div class="r"><span class="k">PHP</span><span><?= $h(PHP_VERSION) ?></span></div>
    <div class="r"><span class="k">config</span><span><?= $h($CFG ? $CFG : 'پیدا نشد') ?></span></div>
    <div class="r"><span class="k">کتابخانهٔ توکن</span><span class="<?= $libOk ? 'ok' : 'bad' ?>"><?= $libOk ? 'بارگذاری شد' : 'بارگذاری نشد' ?></span></div>
    <div class="r"><span class="k">کوکی ng_token</span><span class="<?= $cookie !== '' ? 'ok' : 'bad' ?>"><?= $cookie !== '' ? 'هست (' . strlen($cookie) . ' کاراکتر)' : 'نیست' ?></span></div>
    <div class="r"><span class="k">توکن آدرس</span><span><?= $qToken !== '' ? 'هست' : 'نیست' ?></span></div>
    <div class="r"><span class="k">اعتبار توکن</span><span class="<?= $valid ? 'ok' : 'bad' ?>"><?= $valid ? 'معتبر' : 'نامعتبر' ?></span></div>
    <?php if ($valid): ?>
      <div class="r"><span class="k">کاربر</span><span class="ok"><?= $h($who) ?></span></div>
    <?php elseif ($err !== ''): ?>
      <div class="r"><span class="k">دلیل</span><span class="bad"><?= $h($err) ?></span></div>
    <?php endif; ?>
    <div class="r"><span class="k">مسیر کوکی (پیشنهادی)</span><span><code>/netgozar-api</code></span></div>
  </div>

  <div class="c">
    <?php if ($valid): ?>
      <p class="ok">نشست سالم است.</p>
      <p><a href="index.php">رفتن به پنل</a></p>
    <?php else: ?>
      <p class="bad">نشست معتبر نیست.</p>
      <p><a href="login.php?logout=1">پاک‌کردن نشست و ورود دوباره</a></p>
    <?php endif; ?>
    <p><a href="login.php?debug=1">تشخیص صفحهٔ ورود</a></p>
  </div>
</div>
</html>
