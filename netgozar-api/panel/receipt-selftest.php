<?php
/**
 * panel/receipt-selftest.php — تست مستقیم getFile با بله
 *
 * یک file_id را از پیام بله کپی کن، اینجا بچسبان و «تست» را بزن.
 * چهار شکل درخواست امتحان می‌شود و پاسخ خام بله نمایش داده می‌شود؛
 * همین مشخص می‌کند مشکل شناسه است یا شکل درخواست یا توکن.
 *
 * اجرا: /<مسیر>/panel/receipt-selftest.php  (فقط مدیر)
 */
error_reporting(E_ALL);
ini_set('display_errors', '0');
ob_start();

$CFG = null;
foreach (array(dirname(__DIR__) . '/config.php', dirname(__DIR__, 2) . '/config.php') as $p) {
    if (is_file($p)) { $CFG = $p; break; }
}
if ($CFG) { try { require_once $CFG; } catch (Throwable $e) {} }

if (!defined('NG_LIB_ONLY')) define('NG_LIB_ONLY', 1);
$libOk = false;
if (is_file(dirname(__DIR__) . '/routes/admin.php')) {
    try { require_once dirname(__DIR__) . '/routes/admin.php'; $libOk = function_exists('ngTokenRead'); } catch (Throwable $e) {}
}
$token = !empty($_COOKIE['ng_token']) ? (string)$_COOKIE['ng_token'] : '';
$admin = null;
if ($token !== '' && $libOk) {
    try { $d = ngTokenRead($token); if (is_array($d) && !empty($d['u']) && ngAdminFind((string)$d['u'])) $admin = $d['u']; } catch (Throwable $e) {}
}
if ($admin === null) {
    while (ob_get_level() > 0) ob_end_clean();
    header('Location: login.php');
    exit;
}

require_once dirname(__DIR__) . '/services/ReceiptService.php';

$input = trim((string)(isset($_POST['file_id']) ? $_POST['file_id'] : (isset($_GET['file_id']) ? $_GET['file_id'] : '')));
$result = null;
if ($input !== '') {
    $result = ReceiptService::probe($input);
}

// آخرین خطوط لاگ رسید
$logLines = array();
$logFile = dirname(__DIR__) . '/logs/receipt.log';
if (is_file($logFile)) {
    $all = @file($logFile, FILE_IGNORE_NEW_LINES | FILE_SKIP_EMPTY_LINES) ?: array();
    $logLines = array_slice($all, -25);
}

$h = function ($s) { return htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8'); };
?>
<!doctype html><html lang="fa" dir="rtl"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>تست رسید بله</title>
<style>
 body{margin:0;background:#04080f;color:#e8ecf8;font:14px/1.9 Tahoma,sans-serif;padding:18px}
 .w{max-width:860px;margin:0 auto}
 .c{background:#0d1a2b;border:1px solid #22344b;border-radius:14px;padding:16px;margin-bottom:14px}
 h1{font-size:16px;margin:0 0 12px}
 input,textarea{width:100%;padding:11px 12px;border-radius:10px;border:1px solid #22344b;background:#08131f;color:#e8ecf8;font:13px Consolas,monospace;direction:ltr;text-align:left}
 button{margin-top:10px;padding:11px 18px;border:0;border-radius:10px;background:#22d3ee;color:#04121c;font:800 13px Tahoma;cursor:pointer}
 table{width:100%;border-collapse:collapse;font-size:12.5px}
 th,td{padding:6px 8px;border-bottom:1px solid #1b2a3d;text-align:right}
 th{color:#8b9cba}
 .ok{color:#2fd47a}.bad{color:#ff5d6c}.warn{color:#ffb020}
 pre{background:#08131f;border:1px solid #1b2a3d;border-radius:10px;padding:12px;direction:ltr;text-align:left;font-size:11.5px;white-space:pre-wrap;max-height:340px;overflow:auto}
 code{background:#0a1524;padding:1px 5px;border-radius:5px}
 .note{color:#8b9cba;font-size:12px;margin-top:8px}
</style>
<div class="w">
  <div class="c">
    <h1>تست مستقیم getFile بله</h1>
    <form method="post">
      <input name="file_id" placeholder="file_id را اینجا بچسبان" value="<?= $h($input) ?>">
      <button type="submit">تست</button>
    </form>
    <p class="note">
      برای پیدا کردن یک file_id تازه: در بله روی پیام عکس رسید، دکمهٔ «کپی» یا «Forward» را ببین،
      یا از لاگ پایین همین صفحه سر و ته شناسه‌ای که ربات دیده را ببین.
    </p>
  </div>

  <?php if (is_array($result)): ?>
    <div class="c">
      <h1>نتیجه</h1>
      <table>
        <tr><th>طول توکن ربات</th><td><?= (int)($result['tokenLen'] ?? 0) ?></td></tr>
        <tr><th>getMe</th><td class="<?= !empty($result['me']) ? 'ok' : 'bad' ?>">
          <?php if (!empty($result['me'])): ?>
            ربات: <code><?= $h(isset($result['me']['username']) ? $result['me']['username'] : '?') ?></code>
            (id <?= (int)(isset($result['me']['id']) ? $result['me']['id'] : 0) ?>)
          <?php else: ?>
            ناموفق — <?= $h($result['meErr'] ?? '') ?>
          <?php endif; ?>
        </td></tr>
        <tr><th>نتیجهٔ کلی</th><td class="<?= !empty($result['found']) ? 'ok' : 'bad' ?>">
          <?= !empty($result['found']) ? 'فایل پیدا شد' : 'فایل پیدا نشد' ?>
        </td></tr>
      </table>

      <table style="margin-top:12px">
        <thead><tr><th>شیوهٔ درخواست</th><th>HTTP</th><th>پاسخ بله</th></tr></thead>
        <tbody>
        <?php foreach (($result['tries'] ?? array()) as $t): ?>
          <tr>
            <td><code><?= $h($t['variant']) ?></code></td>
            <td><?= (int)$t['code'] ?></td>
            <td class="<?= $t['ok'] ? 'ok' : 'bad' ?>"><?= $h($t['note']) ?></td>
          </tr>
        <?php endforeach; ?>
        </tbody>
      </table>
    </div>
  <?php endif; ?>

  <div class="c">
    <h1>لاگ دریافت رسیدها (۲۵ خط آخر)</h1>
    <?php if (!$logLines): ?>
      <p class="note">لاگی نیست. یعنی از این نسخه هنوز رسیدی نرسیده.</p>
    <?php else: ?>
      <pre><?php foreach ($logLines as $l) echo $h($l) . "\n"; ?></pre>
      <p class="note">اگر «HAS_WHITESPACE_OR_PIPE» دیدی یعنی شناسه خراب ذخیره شده است.</p>
    <?php endif; ?>
  </div>

  <p class="note"><a href="index.php" style="color:#22d3ee">بازگشت به پنل</a></p>
</div>
</html>
