<?php
/**
 * routes/app-trial.php — هدیهٔ ۱ گیگ برای هر نصب تازه
 *
 * POST {machine_id, install_id}
 *
 * قاعده:
 *  • هر دستگاه (machine_id) فقط یک بار سریال آزمایشی می‌گیرد.
 *  • اگر همان دستگاه از قبل سریال دارد، همان برگردانده می‌شود.
 *  • سهمیه روی سرور پنل‌دار واقعی صادر می‌شود تا لینک اشتراک کار کند؛
 *    اگر سرور پنل‌دار نبود، سریال با حجم ۱ گیگ ساخته می‌شود و اشتراک
 *    از سرورهای عمومی استفاده می‌کند.
 */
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
        @error_log('app-trial fatal: ' . $e['message']);
        echo json_encode(array('ok' => false, 'error' => 'خطای موقت سرور'), JSON_UNESCAPED_UNICODE);
    }
});

try {
    require_once __DIR__ . '/../config.php';
    require_once __DIR__ . '/ratelimit.php';
    require_once __DIR__ . '/../services/SerialService.php';
    require_once __DIR__ . '/../services/TrialService.php';
    require_once __DIR__ . '/../middleware/serial-check.php';
} catch (Throwable $e) {
    while (ob_get_level() > 0) ob_end_clean();
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode(array('ok' => false, 'error' => 'پیکربندی سرور کامل نیست'), JSON_UNESCAPED_UNICODE);
    exit;
}

function atOut(array $d, int $code = 200): void
{
    while (ob_get_level() > 0) ob_end_clean();
    if (!headers_sent()) {
        http_response_code($code);
        header('Content-Type: application/json; charset=utf-8');
        header('Cache-Control: no-store');
        header('X-Content-Type-Options: nosniff');
        header('Access-Control-Allow-Origin: *');
    }
    echo json_encode($d, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

$raw = file_get_contents('php://input');
$j = ($raw !== '' && $raw !== false) ? json_decode($raw, true) : null;
$in = is_array($j) ? $j : (is_array($_POST) ? $_POST : array());

$machine = trim((string)($in['machine_id'] ?? ''));
$hint = strtolower(trim((string)($in['device_hint'] ?? '')));
if (!preg_match('/^[a-f0-9]{16,64}$/i', $machine)) {
    atOut(array('ok' => false, 'error' => 'درخواست نامعتبر است.'), 400);
}
if (!preg_match('/^[a-f0-9]{16,64}$/', $hint)) $hint = '';

ngRateLimit('at-ip:' . ngClientIp(), 20, 3600);
ngRateLimit('at-m:' . $machine, 5, 86400);
if ($hint !== '') ngRateLimit('at-h:' . $hint, 3, 604800);

try {
    ngEnsureDeviceColumns();
    $db = getDb();
    // ستون شناسهٔ پایدار دستگاه (برای جلوگیری از تکرار هدیه با پاک‌کردن داده)
    try { $db->exec('ALTER TABLE ng_users ADD COLUMN `device_hint` VARCHAR(64) NULL'); } catch (Throwable $e) {}
    try { $db->exec('ALTER TABLE ng_users ADD INDEX `idx_device_hint` (`device_hint`)'); } catch (Throwable $e) {}

    // ۱) همین دستگاه قبلاً سریال گرفته؟
    $u = null;
    if ($hint !== '') {
        try {
            $st = $db->prepare('SELECT * FROM ng_users WHERE device_hint = ? ORDER BY id ASC LIMIT 1');
            $st->execute(array($hint));
            $u = $st->fetch() ?: null;
        } catch (Throwable $e) {}
    }
    if (!$u) {
        $st = $db->prepare('SELECT * FROM ng_users WHERE machine_id = ? ORDER BY id ASC LIMIT 1');
        $st->execute(array($machine));
        $u = $st->fetch();
    }
    if (!$u) {
        // شاید دستگاه در ستون devices ثبت شده باشد
        $st2 = $db->prepare("SELECT * FROM ng_users WHERE devices LIKE ? ORDER BY id ASC LIMIT 1");
        $st2->execute(array('%' . $machine . '%'));
        $u = $st2->fetch() ?: null;
    }

    if ($u) {
        atOut(array(
            'ok' => true,
            'existing' => true,
            'serial' => (string)$u['serial_key'],
            'gb' => (float)($u['total_traffic'] > 0 ? round($u['total_traffic'] / 1073741824, 2) : 0),
            'days' => 0,
            'trial' => 'exists',
        ));
    }

    // ۲) ساخت سریال آزمایشی — همیشه حجم صفر اول، بعد سهمیهٔ تست
    $gb = TrialService::trialGb();
    $days = TrialService::trialDays();
    $key = SerialService::generate('trial', $days, $gb);

    try {
        $db->prepare('UPDATE ng_users SET machine_id = ?, devices = ?, device_hint = ? WHERE serial_key = ?')
            ->execute(array($machine, json_encode(array($machine)), $hint !== '' ? $hint : null, $key));
    } catch (Throwable $e) {
        try { $db->prepare('UPDATE ng_users SET machine_id = ? WHERE serial_key = ?')->execute(array($machine, $key)); } catch (Throwable $e2) {}
    }

    $trial = array('ok' => false, 'status' => 'skipped');
    try {
        $st = $db->prepare('SELECT * FROM ng_users WHERE serial_key = ? LIMIT 1');
        $st->execute(array($key));
        $row = $st->fetch();
        if ($row && TrialService::autoTrial()) {
            $trial = TrialService::issueTrial($row, $gb, $days);
        }
    } catch (Throwable $e) {
        $trial = array('ok' => false, 'status' => 'error');
    }

    logAction(null, 'app_trial_issued', 'key=' . substr($key, 0, 7) . '… gb=' . $gb . ' status=' . ($trial['status'] ?? ''));

    atOut(array(
        'ok' => true,
        'existing' => false,
        'serial' => $key,
        'gb' => $gb,
        'days' => $days,
        'trial' => (string)($trial['status'] ?? 'skipped'),
        'message' => 'هدیهٔ ' . $gb . ' گیگابایتی شما فعال شد.',
    ));
} catch (Throwable $e) {
    @error_log('app-trial error: ' . $e->getMessage());
    atOut(array('ok' => false, 'error' => 'صدور هدیه ناموفق بود؛ کمی بعد دوباره تلاش کنید.'), 500);
}
