<?php
/**
 * login.php — هدایت به صفحهٔ ورود پنل
 * اگر این آدرس را باز کردی، مستقیم به panel/login.php می‌روی.
 */
$target = 'panel/login.php';
$qs = isset($_SERVER['QUERY_STRING']) && $_SERVER['QUERY_STRING'] !== '' ? ('?' . $_SERVER['QUERY_STRING']) : '';
if (!headers_sent()) {
    header('Location: ' . $target . $qs, true, 302);
    exit;
}
?>
<!doctype html><html lang="fa" dir="rtl"><meta charset="utf-8">
<meta http-equiv="refresh" content="0;url=<?= htmlspecialchars($target . $qs, ENT_QUOTES, 'UTF-8') ?>">
<body style="font:15px Tahoma,sans-serif;background:#04080f;color:#e8ecf8;padding:24px">
در حال انتقال به <a href="<?= htmlspecialchars($target . $qs, ENT_QUOTES, 'UTF-8') ?>" style="color:#22d3ee">صفحهٔ ورود</a>…
</body></html>
