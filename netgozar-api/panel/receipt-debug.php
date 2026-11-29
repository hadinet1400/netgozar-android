<?php
/**
 * panel/receipt-debug.php — عیب‌یابی یک رسید
 * اجرا: receipt-debug.php?id=<orderId>
 * فقط برای مدیر واردشده.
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
    try { $d = ngTokenRead($token); if (is_array($d) && !empty($d['u'])) { if (ngAdminFind((string)$d['u'])) $admin = $d['u']; } } catch (Throwable $e) {}
}
if ($admin === null) {
    while (ob_get_level() > 0) ob_end_clean();
    header('Location: login.php');
    exit;
}

require_once dirname(__DIR__) . '/services/OrderService.php';
require_once dirname(__DIR__) . '/services/ReceiptService.php';

$id = (int)(isset($_GET['id']) ? $_GET['id'] : 0);
$order = $id > 0 ? OrderService::get($id) : null;
$raw = $order ? trim((string)($order['receipt_image'] ?? '')) : '';
$fileId = $order ? OrderService::receiptFileId($raw) : '';
$local = $order ? ReceiptService::localFile($order) : '';
$probe = null;

if ($fileId !== '' && isset($_GET['probe'])) {
    $probe = ReceiptService::download($fileId);
}

function mask($s) {
    $s = (string)$s;
    if (strlen($s) <= 16) return $s;
    return substr($s, 0, 8) . '…' . substr($s, -8) . ' (' . strlen($s) . ')';
}
$h = function ($s) { return htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8'); };
?>
<!doctype html><html lang="fa" dir="rtl"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>عیب‌یابی رسید</title>
<style>
 body{margin:0;background:#04080f;color:#e8ecf8;font:14px/1.9 Tahoma,sans-serif;padding:20px}
 .w{max-width:820px;margin:0 auto}
 .c{background:#0d1a2b;border:1px solid #22344b;border-radius:14px;padding:16px;margin-bottom:14px}
 h1{font-size:17px;margin:0 0 12px}
 .r{display:flex;justify-content:space-between;gap:12px;padding:7px 0;border-bottom:1px dashed #22344b;font-size:13px}
 .r:last-child{border:0}
 .k{color:#8b9cba}
 .ok{color:#2fd47a}.bad{color:#ff5d6c}.warn{color:#ffb020}
 code{background:#0a1524;padding:1px 5px;border-radius:5px;direction:ltr;display:inline-block;word-break:break-all}
 a.btn{display:inline-block;padding:9px 14px;border-radius:9px;background:#22d3ee;color:#04121c;font-weight:800;text-decoration:none;margin-left:8px}
 pre{background:#08131f;border:1px solid #1b2a3d;border-radius:10px;padding:12px;direction:ltr;text-align:left;font-size:11.5px;white-space:pre-wrap;max-height:320px;overflow:auto}
</style>
<div class="w">
  <div class="c">
    <h1>عیب‌یابی رسید سفارش <?= $id > 0 ? '#' . (int)$id : '—' ?></h1>
    <?php if (!$order): ?>
      <p class="bad">سفارش پیدا نشد. شناسه را با <code>?id=123</code> بده.</p>
    <?php else: ?>
      <div class="r"><span class="k">وضعیت سفارش</span><span><?= $h($order['status']) ?></span></div>
      <div class="r"><span class="k">مقدار خام receipt_image</span><span><code><?= $h(mask($raw)) ?></code></span></div>
      <div class="r"><span class="k">طول شناسهٔ قابل استفاده</span><span class="<?= $fileId !== '' ? 'ok' : 'bad' ?>"><?= (int)strlen($fileId) ?></span></div>
      <div class="r"><span class="k">بریده به ۲۰۰ کاراکتر؟</span><span class="<?= strlen($raw) === 200 ? 'bad' : 'ok' ?>"><?= strlen($raw) === 200 ? 'بله — نسخهٔ قدیمی آن را بریده' : 'خیر' ?></span></div>
      <div class="r"><span class="k">فایل محلی</span><span class="<?= $local !== '' ? 'ok' : 'warn' ?>"><?= $local !== '' ? $h(basename($local)) : 'نیست' ?></span></div>
      <div style="margin-top:14px">
        <?php if ($fileId !== ''): ?>
          <a class="btn" href="receipt-debug.php?id=<?= (int)$id ?>&probe=1">تست getFile با بله</a>
        <?php endif; ?>
        <a class="btn" href="receipts-repair.php">تعمیر رسیدها</a>
        <a class="btn" href="index.php">پنل</a>
      </div>
      <?php if ($probe !== null): ?>
        <h1 style="margin-top:18px;font-size:14px">نتیجهٔ تست</h1>
        <div class="r"><span class="k">موفق</span><span class="<?= $probe['ok'] ? 'ok' : 'bad' ?>"><?= $probe['ok'] ? 'بله' : 'خیر' ?></span></div>
        <?php if ($probe['ok']): ?>
          <div class="r"><span class="k">حجم دریافت‌شده</span><span><?= (int)strlen($probe['bin']) ?> بایت</span></div>
        <?php else: ?>
          <div class="r"><span class="k">پیام بله</span><span class="bad"><?= $h($probe['error']) ?></span></div>
        <?php endif; ?>
      <?php endif; ?>
    <?php endif; ?>
  </div>
</div>
</html>
