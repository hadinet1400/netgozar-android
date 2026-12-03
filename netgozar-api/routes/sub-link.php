<?php
/**
 * routes/sub-link.php — ساخت لینک کوتاه اشتراک
 *
 * لینک بلند قبلی هر بار سریال و شناسهٔ ۳۲ کاراکتری دستگاه را داشت
 * (~۱۳۰ کاراکتر) و در پیام و کیو‌آر بد بود. حالا برای هر (سریال، دستگاه)
 * یک توکن کوتاه پایدار ساخته می‌شود و لینک کوتاه با s.php کار می‌کند:
 *
 *   https://netgozar.top/netgozar-api/s.php?t=AB12CD34
 *
 * اگر اپ نتواند این مسیر را بخواند (سرور قدیمی)، خودش لینک بلند قبلی را
 * نشان می‌دهد؛ پس سازگاری با نسخه‌های قبلی حفظ می‌شود.
 */
error_reporting(E_ALL);
ini_set('display_errors', '0');

require_once __DIR__ . '/../config.php';
require_once __DIR__ . '/ratelimit.php';

ngRateLimit('sublink:' . ngClientIp(), 30, 60);

$serial = strtoupper(trim($_GET['serial'] ?? $_POST['serial'] ?? ''));
$machine = trim($_GET['machine_id'] ?? $_POST['machine_id'] ?? '');

if (!$serial || !preg_match('/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/', $serial) || $machine === '') {
    jsonResponse(['ok' => false, 'error' => 'سریال لازم است'], 400);
}

try {
    $db = getDb();
    $db->exec("CREATE TABLE IF NOT EXISTS ng_sub_tokens (
        token VARCHAR(24) NOT NULL PRIMARY KEY,
        serial_key VARCHAR(32) NOT NULL,
        machine_id VARCHAR(64) NOT NULL,
        created_at DATETIME NOT NULL,
        last_used DATETIME NULL,
        UNIQUE KEY uniq_serial_machine (serial_key, machine_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

    $st = $db->prepare('SELECT status FROM ng_users WHERE serial_key = ?');
    $st->execute([$serial]);
    $u = $st->fetch();
    if (!$u || $u['status'] !== 'active') {
        jsonResponse(['ok' => false, 'error' => 'سریال معتبر نیست'], 404);
    }

    $st = $db->prepare('SELECT token FROM ng_sub_tokens WHERE serial_key = ? AND machine_id = ? LIMIT 1');
    $st->execute([$serial, $machine]);
    $token = (string)($st->fetchColumn() ?: '');

    if ($token === '') {
        $ins = $db->prepare('INSERT INTO ng_sub_tokens (token, serial_key, machine_id, created_at) VALUES (?, ?, ?, NOW())');
        for ($i = 0; $i < 6 && $token === ''; $i++) {
            $candidate = strtoupper(bin2hex(random_bytes(4)));
            try {
                $ins->execute([$candidate, $serial, $machine]);
                $token = $candidate;
            } catch (Throwable $e) {
                // احتمالاً توکن تکراری؛ دوباره
            }
        }
        if ($token === '') {
            // اگر درج نشد، از توکن موجود (درخواست هم‌زمان) بخوان
            $st->execute([$serial, $machine]);
            $token = (string)($st->fetchColumn() ?: '');
        }
    }

    if ($token === '') {
        jsonResponse(['ok' => false, 'error' => 'ساخت لینک کوتاه ناموفق بود'], 500);
    }

    $scheme = (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off') ? 'https' : 'http';
    $host = $_SERVER['HTTP_HOST'] ?? 'netgozar.top';
    $dir = str_replace('\\', '/', dirname($_SERVER['SCRIPT_NAME'] ?? '/netgozar-api/routes/sub-link.php'));
    $dir = preg_replace('#/routes$#', '', rtrim($dir, '/'));

    $url = $scheme . '://' . $host . $dir . '/s.php?t=' . $token;
    jsonResponse([
        'ok' => true,
        'token' => $token,
        'url' => $url,
    ]);
} catch (Throwable $e) {
    jsonResponse(['ok' => false, 'error' => 'خطای داخلی سرور'], 500);
}
