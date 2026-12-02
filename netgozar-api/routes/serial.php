<?php
// POST /routes/serial.php?action=activate  {serial, machine_id}
// GET|POST /routes/serial.php?action=status  (key|serial, machine_id)
// GET /routes/serial.php?action=ping  → سلامت سرویس
//
// این فایل عمداً مقاوم نوشته شده است: هر خطای غیرمنتظره به‌جای صفحهٔ سفید 500،
// یک پاسخ JSON با پیام روشن برمی‌گرداند تا برنامه بتواند دلیل را نشان دهد.

error_reporting(E_ALL);
ini_set('display_errors', '0');
ob_start();

register_shutdown_function(function () {
    $e = error_get_last();
    if ($e && in_array($e['type'], array(E_ERROR, E_PARSE, E_CORE_ERROR, E_COMPILE_ERROR), true)) {
        while (ob_get_level() > 0) ob_end_clean();
        if (!headers_sent()) {
            http_response_code(200);
            header('Content-Type: application/json; charset=utf-8');
        }
        // جزئیات فقط در لاگ سرور می‌ماند، نه در پاسخ کاربر
        @error_log('serial fatal: ' . $e['message'] . ' @ ' . basename($e['file']) . ':' . $e['line']);
        echo json_encode(array(
            'ok' => false,
            'error' => 'خطای داخلی سرویس سریال',
            'code' => 'SERVER_ERROR'
        ), JSON_UNESCAPED_UNICODE);
    }
});

try {
    require_once __DIR__ . '/../config.php';
    require_once __DIR__ . '/../services/SerialService.php';
    require_once __DIR__ . '/../middleware/serial-check.php';
    require_once __DIR__ . '/ratelimit.php';
} catch (Throwable $e) {
    while (ob_get_level() > 0) ob_end_clean();
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode(array('ok' => false, 'error' => 'پیکربندی سرور کامل نیست', 'code' => 'CONFIG_ERROR'), JSON_UNESCAPED_UNICODE);
    exit;
}

/** مقدار پیش‌فرض سقف دستگاه؛ حتی اگر فایل دیگری آن را تعریف نکرده باشد */
if (!defined('NG_DEFAULT_MAX_DEVICES')) define('NG_DEFAULT_MAX_DEVICES', 3);

if (!defined('SERIAL_RE')) define('SERIAL_RE', '/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/');
if (!defined('MID_RE')) define('MID_RE', '/^[a-f0-9]{16,64}$/i');

$action = isset($_GET['action']) ? $_GET['action'] : (isset($_POST['action']) ? $_POST['action'] : '');

function srOut(array $data, $code = 200) {
    while (ob_get_level() > 0) ob_end_clean();
    if (!headers_sent()) {
        http_response_code($code);
        header('Content-Type: application/json; charset=utf-8');
        header('Access-Control-Allow-Origin: *');
    }
    echo json_encode($data, JSON_UNESCAPED_UNICODE);
    exit;
}

/** ورودی را از JSON یا فرم می‌خواند */
function srInput(): array {
    $raw = file_get_contents('php://input');
    $json = ($raw !== '' && $raw !== false) ? json_decode($raw, true) : null;
    return is_array($json) ? $json : (is_array($_POST) ? $_POST : array());
}

/** دلیل خطا را به پیام امن و کد قابل‌فهم تبدیل می‌کند */
function srReason($why, $activate) {
    $why = (string)$why;
    if (stripos($why, 'ظرفیت') !== false) return array($why, 'DEVICE_LIMIT');
    if (stripos($why, 'دستگاه دیگری') !== false) {
        return array($activate
            ? 'این سریال روی دستگاه دیگری فعال شده است. برای انتقال، در ربات بله «ریست دستگاه» بگیرید.'
            : 'این سریال روی دستگاه دیگری فعال است.', 'DEVICE_MISMATCH');
    }
    if (stripos($why, 'منقضی') !== false) {
        return array($activate ? 'این سریال منقضی شده است. از فروشگاه تمدید کنید.' : 'سریال منقضی شده است.', 'EXPIRED');
    }
    if (stripos($why, 'ترافیک') !== false || stripos($why, 'حجم') !== false) {
        return array($activate ? 'حجم این سریال تمام شده است. از فروشگاه حجم اضافه کنید.' : 'حجم سریال تمام شده است.', 'EXHAUSTED');
    }
    if (stripos($why, 'غیرفعال') !== false) {
        return array($activate ? 'این سریال غیرفعال است. با پشتیبانی تماس بگیرید.' : 'سریال غیرفعال است.', 'DISABLED');
    }
    if (stripos($why, 'یافت نشد') !== false) {
        return array($activate ? 'این سریال پیدا نشد. سریال را با دقت دوباره وارد کنید.' : 'سریال پیدا نشد.', 'NOT_FOUND');
    }
    return array($activate ? 'فعال‌سازی ناموفق بود.' : 'سریال نامعتبر است', $activate ? 'ACTIVATE_FAILED' : 'INVALID');
}

try {
    if ($action === 'ping') {
        srOut(array('ok' => true, 'service' => 'serial', 'time' => time()));
    }

    if ($action === 'activate') {
        ngRateLimit('act:' . ngClientIp(), 10, 60);
        $input = srInput();
        $serial = strtoupper(trim(isset($input['serial']) ? $input['serial'] : ''));
        $machineId = trim(isset($input['machine_id']) ? $input['machine_id'] : '');
        if (!preg_match(SERIAL_RE, $serial) || !preg_match(MID_RE, $machineId)) {
            srOut(array('ok' => false, 'error' => 'سریال یا شناسه دستگاه نامعتبر است', 'code' => 'BAD_INPUT'), 400);
        }
        ngRateLimit('act-s:' . $serial, 10, 600);

        $result = SerialService::activate($serial, $machineId);
        if (empty($result['valid'])) {
            list($safe, $code) = srReason(isset($result['error']) ? $result['error'] : '', true);
            srOut(array('ok' => false, 'error' => $safe, 'code' => $code), 403);
        }
        if (function_exists('logAction')) {
            logAction(null, 'serial_activated', 'key=' . substr($serial, 0, 7) . '…');
        }
        srOut(array(
            'ok' => true,
            'success' => true,
            'type' => isset($result['type']) ? $result['type'] : 'free',
            'expires_at' => isset($result['expires_at']) ? $result['expires_at'] : null,
            'devices' => isset($result['devices']) ? (int)$result['devices'] : 1,
            'max_devices' => isset($result['max_devices']) ? (int)$result['max_devices'] : NG_DEFAULT_MAX_DEVICES,
        ));
    }

    /**
     * بازیابی سریال با شمارهٔ موبایل — برای کاربری که سریال را فراموش کرده.
     * فقط روی همان شمارهٔ ثبت‌شده کار می‌کند و سقف درخواست دارد.
     */
    if ($action === 'recover') {
        ngRateLimit('rec-ip:' . ngClientIp(), 10, 3600);
        $input = srInput();
        $phoneRaw = preg_replace('/\D+/', '', (string)($input['phone'] ?? ''));
        if (strlen($phoneRaw) === 10 && $phoneRaw[0] === '9') $phoneRaw = '0' . $phoneRaw;
        if (strlen($phoneRaw) === 12 && substr($phoneRaw, 0, 2) === '98') $phoneRaw = '0' . substr($phoneRaw, 2);
        $emailRaw = strtolower(trim((string)($input['email'] ?? '')));
        $machineId = trim((string)($input['machine_id'] ?? ''));
        if (!preg_match('/^09\d{9}$/', $phoneRaw) && $emailRaw === '') {
            srOut(array('ok' => false, 'error' => 'شمارهٔ موبایل (۰۹…) یا ایمیل خرید را بزن', 'code' => 'BAD_INPUT'), 400);
        }
        if ($emailRaw !== '' && !filter_var($emailRaw, FILTER_VALIDATE_EMAIL)) {
            srOut(array('ok' => false, 'error' => 'ایمیل معتبر نیست', 'code' => 'BAD_INPUT'), 400);
        }
        if (!preg_match(MID_RE, $machineId)) {
            srOut(array('ok' => false, 'error' => 'درخواست نامعتبر است', 'code' => 'BAD_INPUT'), 400);
        }
        if ($phoneRaw !== '') ngRateLimit('rec-ph:' . $phoneRaw, 8, 3600);
        if ($emailRaw !== '') ngRateLimit('rec-em:' . $emailRaw, 8, 3600);
        try {
            // ستون ایمیل در نصب‌های قدیمی وجود ندارد؛ یک بار اضافه می‌شود
            try { getDb()->exec('ALTER TABLE ng_users ADD COLUMN `email` VARCHAR(190) NULL'); } catch (Throwable $e) {}
            if ($emailRaw !== '') {
                $st = getDb()->prepare('SELECT serial_key FROM ng_users WHERE LOWER(email) = ? ORDER BY id ASC LIMIT 1');
                $st->execute(array($emailRaw));
            } else {
                $st = getDb()->prepare('SELECT serial_key FROM ng_users WHERE phone = ? ORDER BY id ASC LIMIT 1');
                $st->execute(array($phoneRaw));
            }
            $key = strtoupper(trim((string)$st->fetchColumn()));
        } catch (Throwable $e) {
            $key = '';
        }
        if ($key === '' || !preg_match(SERIAL_RE, $key)) {
            srOut(array('ok' => false, 'error' => 'با این مشخصات سریالی پیدا نشد. اگر خریدی، از پشتیبانی پیام بده.', 'code' => 'NOT_FOUND'), 404);
        }
        $result = validateSerial($key, $machineId);
        if (empty($result['valid'])) {
            list($safe, $code) = srReason(isset($result['error']) ? $result['error'] : '', true);
            srOut(array('ok' => false, 'error' => $safe, 'code' => $code), 403);
        }
        logAction(null, 'serial_recovered', 'key=' . substr($key, 0, 7) . '…');
        $result['ok'] = true;
        $result['serial'] = $key;
        srOut($result);
    }

    if ($action === 'status') {
        ngRateLimit('st:' . ngClientIp(), 30, 60);
        $input = srInput();
        $key = strtoupper(trim(isset($input['serial']) ? $input['serial'] : (isset($_GET['key']) ? $_GET['key'] : (isset($_GET['serial']) ? $_GET['serial'] : ''))));
        $machineId = trim(isset($input['machine_id']) ? $input['machine_id'] : (isset($_GET['machine_id']) ? $_GET['machine_id'] : ''));
        if (!preg_match(SERIAL_RE, $key) || !preg_match(MID_RE, $machineId)) {
            srOut(array('ok' => false, 'valid' => false, 'error' => 'درخواست نامعتبر', 'code' => 'BAD_INPUT'), 400);
        }
        $result = validateSerial($key, $machineId);
        if (empty($result['valid'])) {
            list($safe, $code) = srReason(isset($result['error']) ? $result['error'] : '', false);
            srOut(array('ok' => false, 'valid' => false, 'error' => $safe, 'code' => $code), 403);
        }
        $result['ok'] = true;
        srOut($result);
    }

    srOut(array('ok' => false, 'error' => 'اکشن نامعتبر', 'code' => 'BAD_ACTION'), 400);
} catch (Throwable $e) {
    @error_log('serial error: ' . $e->getMessage() . ' @ ' . basename($e->getFile()) . ':' . $e->getLine());
    srOut(array(
        'ok' => false,
        'error' => 'خطای داخلی سرویس سریال',
        'code' => 'SERVER_ERROR'
    ), 200);
}
