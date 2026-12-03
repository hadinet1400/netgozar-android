<?php
/**
 * s.php — لینک کوتاه اشتراک
 *
 *   https://netgozar.top/netgozar-api/s.php?t=AB12CD34
 *
 * توکن در routes/sub-link.php ساخته می‌شود و به (سریال، شناسهٔ دستگاه)
 * نگاشت شده است. این فایل همان منطق routes/subscription.php را با همان
 * هدرها و همان سهمیه اجرا می‌کند؛ فقط ورودی از توکن خوانده می‌شود.
 */
error_reporting(E_ALL);
ini_set('display_errors', '0');

require_once __DIR__ . '/config.php';

$token = preg_replace('/[^A-Za-z0-9]/', '', (string)($_GET['t'] ?? ''));

function ngShortFail($msg, $code = 404) {
    http_response_code($code);
    header('Content-Type: text/plain; charset=utf-8');
    header('subscription-userinfo: upload=0; download=0; total=0; expire=0');
    header('profile-title: base64:' . base64_encode('NetGozar'));
    echo "# NetGozar\n# " . $msg . "\n# https://netgozar.top\n";
    exit;
}

if ($token === '' || strlen($token) > 24) {
    ngShortFail('لینک اشتراک پیدا نشد');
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

    $st = $db->prepare('SELECT serial_key, machine_id FROM ng_sub_tokens WHERE token = ? LIMIT 1');
    $st->execute([$token]);
    $row = $st->fetch();

    if (!$row) {
        ngShortFail('لینک اشتراک پیدا نشد');
    }

    // آمار استفادهٔ لینک (بدون اثر روی پاسخ اگر خطا داد)
    try {
        $db->prepare('UPDATE ng_sub_tokens SET last_used = NOW() WHERE token = ?')->execute([$token]);
    } catch (Throwable $e) { }

    $_GET['serial'] = (string)$row['serial_key'];
    $_GET['key'] = (string)$row['serial_key'];
    $_GET['machine_id'] = (string)$row['machine_id'];

    require __DIR__ . '/routes/subscription.php';
} catch (Throwable $e) {
    ngShortFail('خطای موقت سرور', 500);
}
