<?php
/**
 * panel/receipts-repair.php — تعمیر رسیدهای قدیمی
 *
 * برای سفارش‌هایی که رسید دارند ولی عکسشان روی سرور ذخیره نشده،
 * عکس را از بله می‌گیرد و ذخیره می‌کند. سپس پنل بدون وابستگی به بله نمایش می‌دهد.
 *
 * اجرا: /<مسیر>/panel/receipts-repair.php   (فقط برای مدیر واردشده)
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
    try {
        $d = ngTokenRead($token);
        if (is_array($d) && !empty($d['u'])) { $row = ngAdminFind((string)$d['u']); if ($row) $admin = $d['u']; }
    } catch (Throwable $e) {}
}
if ($admin === null) {
    while (ob_get_level() > 0) ob_end_clean();
    header('Location: login.php');
    exit;
}

require_once dirname(__DIR__) . '/services/OrderService.php';
require_once dirname(__DIR__) . '/services/ReceiptService.php';
ReceiptService::schema();

$run = isset($_GET['run']) && $_GET['run'] === '1';
$rows = array();
$stats = array('total' => 0, 'fixed' => 0, 'already' => 0, 'failed' => 0, 'noreceipt' => 0);

$hasPath = ReceiptService::hasCol('receipt_path');
try {
    $sql = $hasPath
        ? "SELECT id, receipt_image, receipt_path, status FROM ng_orders
           WHERE (receipt_image IS NOT NULL AND receipt_image <> '')
              OR (receipt_path IS NOT NULL AND receipt_path <> '')
           ORDER BY id DESC LIMIT 300"
        : "SELECT id, receipt_image, NULL AS receipt_path, status FROM ng_orders
           WHERE receipt_image IS NOT NULL AND receipt_image <> ''
           ORDER BY id DESC LIMIT 300";
    $list = getDb()->query($sql)->fetchAll();
} catch (Throwable $e) { $list = array(); }

// سفارش‌هایی که فایل روی سرور دارند ولی ستون‌هایشان خالی است (رسید سایت)
$known = array();
foreach ($list as $o) $known[(int)$o['id']] = true;
$dir = ReceiptService::dir();
foreach (glob($dir . '/*') ?: array() as $fp) {
    $bn = basename($fp);
    if (!preg_match('/^[rsu](\d+)-/', $bn, $m)) continue;
    $oid = (int)$m[1];
    if ($oid <= 0 || isset($known[$oid])) continue;
    $known[$oid] = true;
    $list[] = array('id' => $oid, 'receipt_image' => '', 'receipt_path' => '', 'status' => '?');
}

foreach ($list as $o) {
    $stats['total']++;
    $id = (int)$o['id'];
    $local = ReceiptService::localFile($o);
    if ($local !== '') {
        // فایل هست ولی ممکن است ستون receipt_path خالی باشد؛ ثبتش کن تا پنل مستقیم بخواند
        $linked = trim((string)($o['receipt_path'] ?? '')) !== '';
        if (!$linked && $run) {
            ReceiptService::storePath($id, basename($local));
            $stats['fixed']++;
            $rows[] = array($id, 'ok', 'فایل پیدا و به سفارش پیوند شد: ' . basename($local));
        } else {
            $stats['already']++;
            $rows[] = array($id, 'ok', 'از قبل ذخیره شده: ' . basename($local));
        }
        continue;
    }

    $fileId = OrderService::receiptFileId($o['receipt_image']);
    if ($fileId === '') {
        $isUrl = preg_match('#^https?://#i', trim((string)$o['receipt_image']));
        $stats['noreceipt']++;
        $rows[] = array($id, 'warn', $isUrl ? 'رسید به‌صورت آدرس ذخیره شده (قابل نمایش)' : 'شناسهٔ فایل قابل استفاده نیست');
        continue;
    }

    if (!$run) {
        $len = strlen((string)$o['receipt_image']);
        $note = 'آمادهٔ دانلود';
        if ($len === 200) $note = 'احتمالاً بریده شده (۲۰۰ کاراکتر) — از کاربر رسید مجدد بخواه';
        elseif ($len > 200) $note = 'طول شناسه: ' . $len . ' کاراکتر';
        $rows[] = array($id, 'wait', $note);
        continue;
    }

    $res = ReceiptService::download($fileId);
    if (!$res['ok']) {
        $stats['failed']++;
        $msg = $res['error'];
        if (stripos($msg, 'invalid file id') !== false) {
            $msg .= ' — شناسهٔ ذخیره‌شده (' . strlen($fileId) . ' کاراکتر) نزد بله معتبر نیست؛ از کاربر رسید مجدد بخواه.';
        }
        $rows[] = array($id, 'bad', $msg);
        continue;
    }

    $name = ReceiptService::save($id, $fileId);
    if ($name === '') { $stats['failed']++; $rows[] = array($id, 'bad', 'ذخیره روی دیسک ناموفق بود (دسترسی پوشه)'); continue; }

    ReceiptService::storePath($id, $name);
    $stats['fixed']++;
    $rows[] = array($id, 'ok', 'ذخیره شد: ' . $name);
}

$h = function ($s) { return htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8'); };
?>
<!doctype html><html lang="fa" dir="rtl"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>تعمیر رسیدها</title>
<style>
 body{margin:0;background:#04080f;color:#e8ecf8;font:14px/1.9 Tahoma,sans-serif;padding:20px}
 .w{max-width:860px;margin:0 auto}
 .c{background:#0d1a2b;border:1px solid #22344b;border-radius:14px;padding:16px;margin-bottom:14px}
 h1{font-size:17px;margin:0 0 10px}
 table{width:100%;border-collapse:collapse;font-size:12.5px}
 th,td{padding:6px 8px;border-bottom:1px solid #1b2a3d;text-align:right}
 th{color:#8b9cba}
 .ok{color:#2fd47a}.bad{color:#ff5d6c}.warn{color:#ffb020}.wait{color:#8b9cba}
 a.btn{display:inline-block;padding:10px 16px;border-radius:10px;background:#22d3ee;color:#04121c;font-weight:800;text-decoration:none}
 .st{display:flex;gap:14px;flex-wrap:wrap;font-size:13px;margin-bottom:10px}
 code{background:#0a1524;padding:1px 5px;border-radius:5px;direction:ltr;display:inline-block}
</style>
<div class="w">
  <div class="c">
    <h1>تعمیر رسیدهای سفارش</h1>
    <div class="st">
      <span>کل: <b><?= (int)$stats['total'] ?></b></span>
      <span class="ok">از قبل ذخیره: <?= (int)$stats['already'] ?></span>
      <span class="ok">تعمیر شد: <?= (int)$stats['fixed'] ?></span>
      <span class="bad">ناموفق: <?= (int)$stats['failed'] ?></span>
      <span class="warn">بدون شناسه: <?= (int)$stats['noreceipt'] ?></span>
    </div>
    <?php if (!$run): ?>
      <a class="btn" href="receipts-repair.php?run=1">شروع دانلود و ذخیره</a>
      <p style="color:#8b9cba;font-size:12.5px;margin-top:10px">پوشهٔ ذخیره: <code><?= $h(ReceiptService::dir()) ?></code></p>
    <?php else: ?>
      <a class="btn" href="receipts-repair.php">بررسی دوباره</a>
    <?php endif; ?>
  </div>
  <?php if ($rows): ?>
  <div class="c">
    <table>
      <thead><tr><th>#</th><th>وضعیت</th><th>توضیح</th></tr></thead>
      <tbody>
      <?php foreach ($rows as $r): ?>
        <tr><td><?= (int)$r[0] ?></td><td class="<?= $h($r[1]) ?>"><?= $h($r[1]) ?></td><td><?= $h($r[2]) ?></td></tr>
      <?php endforeach; ?>
      </tbody>
    </table>
  </div>
  <?php endif; ?>
  <p style="color:#8b9cba;font-size:12px"><a href="index.php" style="color:#22d3ee">بازگشت به پنل</a></p>
</div>
</html>
