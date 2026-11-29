<?php
/**
 * panel/receipt-status.php — فهرست رسیدهای سفارش‌ها و وضعیت ذخیره‌شان
 * اجرا: /<مسیر>/panel/receipt-status.php   (فقط مدیر)
 *
 * برای هر سفارش نشان می‌دهد: ستون receipt_path، فایل واقعی روی دیسک،
 * و اینکه پنل می‌تواند نمایش بدهد یا نه.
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

require_once dirname(__DIR__) . '/services/OrderService.php';
require_once dirname(__DIR__) . '/services/ReceiptService.php';
ReceiptService::schema();

$hasPath = ReceiptService::hasCol('receipt_path');
$dir = ReceiptService::dir();
$dirOk = is_dir($dir) && is_writable($dir);

$rows = array();
try {
    $sql = "SELECT id, status, receipt_image, " . ($hasPath ? 'receipt_path' : 'NULL AS receipt_path') . ", created_at
            FROM ng_orders ORDER BY id DESC LIMIT 60";
    $rows = getDb()->query($sql)->fetchAll();
} catch (Throwable $e) {}

$files = 0;
foreach (glob($dir . '/*') ?: array() as $f) if (is_file($f)) $files++;

$h = function ($s) { return htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8'); };
?>
<!doctype html><html lang="fa" dir="rtl"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>وضعیت رسیدها</title>
<style>
 body{margin:0;background:#04080f;color:#e8ecf8;font:14px/1.9 Tahoma,sans-serif;padding:16px}
 .w{max-width:1000px;margin:0 auto}
 .c{background:#0d1a2b;border:1px solid #22344b;border-radius:14px;padding:14px;margin-bottom:12px}
 h1{font-size:16px;margin:0 0 10px}
 .k{display:flex;gap:16px;flex-wrap:wrap;font-size:12.5px;margin-bottom:8px}
 .ok{color:#2fd47a}.bad{color:#ff5d6c}.warn{color:#ffb020}.mut{color:#8b9cba}
 table{width:100%;border-collapse:collapse;font-size:12px}
 th,td{padding:6px 7px;border-bottom:1px solid #1b2a3d;text-align:right;vertical-align:middle}
 th{color:#8b9cba;font-weight:600;font-size:11px}
 code{background:#0a1524;padding:1px 5px;border-radius:5px;direction:ltr;display:inline-block;font-size:11px;word-break:break-all}
 a.btn{display:inline-block;padding:8px 13px;border-radius:9px;background:#22d3ee;color:#04121c;font-weight:800;text-decoration:none;font-size:12px}
 .tw{overflow:auto}
</style>
<div class="w">
  <div class="c">
    <h1>وضعیت رسیدها</h1>
    <div class="k">
      <span>پوشه: <code><?= $h($dir) ?></code></span>
      <span class="<?= $dirOk ? 'ok' : 'bad' ?>"><?= $dirOk ? 'قابل نوشتن' : 'قابل نوشتن نیست' ?></span>
      <span>فایل‌ها: <b><?= (int)$files ?></b></span>
      <span class="<?= $hasPath ? 'ok' : 'bad' ?>">ستون receipt_path: <?= $hasPath ? 'هست' : 'نیست' ?></span>
    </div>
    <a class="btn" href="receipts-repair.php">تعمیر و پیوند رسیدها</a>
    <a class="btn" href="index.php">پنل</a>
  </div>

  <div class="c tw">
    <table>
      <thead><tr><th>#</th><th>وضعیت</th><th>ستون receipt_path</th><th>شناسهٔ بله</th><th>فایل روی دیسک</th><th>نمایش</th></tr></thead>
      <tbody>
      <?php foreach ($rows as $o):
        $id = (int)$o['id'];
        $pathName = trim((string)($o['receipt_path'] ?? ''));
        $local = ReceiptService::localFile($o);
        $imgs = trim((string)($o['receipt_image'] ?? ''));
      ?>
        <tr>
          <td><?= $id ?></td>
          <td class="<?= $o['status']==='approved'?'ok':($o['status']==='pending'?'warn':'mut') ?>"><?= $h($o['status']) ?></td>
          <td><?= $pathName !== '' ? '<code>'.$h($pathName).'</code>' : '<span class="mut">خالی</span>' ?></td>
          <td><?= $imgs !== '' ? '<span class="ok">'.$h(mb_substr($imgs,0,10)).'…</span>' : '<span class="mut">—</span>' ?></td>
          <td><?= $local !== '' ? '<span class="ok">'.h(basename($local)).'</span>' : '<span class="bad">نیست</span>' ?></td>
          <td><?= $local !== '' ? '<a class="btn" target="_blank" href="../routes/bale-bot.php?action=receipt&id='.$id.'">بازکردن</a>' : '<span class="mut">—</span>' ?></td>
        </tr>
      <?php endforeach; ?>
      </tbody>
    </table>
  </div>
</div>
</html>
