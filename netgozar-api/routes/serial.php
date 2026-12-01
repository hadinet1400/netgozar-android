<?php
// POST /routes/serial.php?action=activate  {serial, machine_id}
// GET|POST /routes/serial.php?action=status  (key|serial, machine_id)
require_once __DIR__ . '/../config.php';
require_once __DIR__ . '/../services/SerialService.php';
require_once __DIR__ . '/../middleware/serial-check.php';
require_once __DIR__ . '/ratelimit.php';

$action = $_GET['action'] ?? $_POST['action'] ?? '';
const SERIAL_RE = '/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/';
const MID_RE = '/^[a-f0-9]{16,64}$/i';

match($action) {
    'activate' => handleActivate(),
    'status' => handleStatus(),
    default => jsonResponse(['error' => 'اکشن نامعتبر'], 400)
};

function handleActivate(): never {
    ngRateLimit('act:' . ngClientIp(), 10, 60);
    $input = json_decode(file_get_contents('php://input'), true) ?? $_POST;
    $serial = strtoupper(trim($input['serial'] ?? ''));
    $machineId = trim($input['machine_id'] ?? '');
    if (!preg_match(SERIAL_RE, $serial) || !preg_match(MID_RE, $machineId)) jsonResponse(['error' => 'سریال یا شناسه دستگاه نامعتبر است'], 400);
    ngRateLimit('act-s:' . $serial, 10, 600);
    $result = SerialService::activate($serial, $machineId);
    if (!$result['valid']) {
        // پیام‌های امن و قابل‌فهم (بدون افشای اطلاعات حساب)
        $why = (string)($result['error'] ?? '');
        $safe = 'فعال‌سازی ناموفق بود.';
        $code = 'ACTIVATE_FAILED';
        elseif (stripos($why, 'ظرفیت') !== false) { $safe = $why; $code = 'DEVICE_LIMIT'; }
        elseif (stripos($why, 'دستگاه دیگری') !== false) { $safe = 'این سریال روی دستگاه دیگری فعال شده است. برای انتقال، از ربات بله «ریست دستگاه» بگیرید.'; $code = 'DEVICE_MISMATCH'; }
        elseif (stripos($why, 'منقضی') !== false) { $safe = 'این سریال منقضی شده است. از فروشگاه تمدید کنید.'; $code = 'EXPIRED'; }
        elseif (stripos($why, 'ترافیک') !== false || stripos($why, 'حجم') !== false) { $safe = 'حجم این سریال تمام شده است. از فروشگاه حجم اضافه کنید.'; $code = 'EXHAUSTED'; }
        elseif (stripos($why, 'غیرفعال') !== false) { $safe = 'این سریال غیرفعال است. با پشتیبانی تماس بگیرید.'; $code = 'DISABLED'; }
        elseif (stripos($why, 'یافت نشد') !== false) { $safe = 'این سریال پیدا نشد. سریال را با دقت دوباره وارد کنید.'; $code = 'NOT_FOUND'; }
        jsonResponse(['error' => $safe, 'code' => $code], 403);
    }
    logAction(null, 'serial_activated', 'key=' . substr($serial, 0, 7) . '…');     // سریال کامل در لاگ نریزید
    jsonResponse([
        'success' => true,
        'type' => $result['type'],
        'expires_at' => $result['expires_at'],
        'devices' => $result['devices'] ?? 1,
        'max_devices' => $result['max_devices'] ?? NG_DEFAULT_MAX_DEVICES,
    ]);
}

function handleStatus(): never {
    ngRateLimit('st:' . ngClientIp(), 30, 60);
    $input = json_decode(file_get_contents('php://input'), true) ?: [];
    $key = strtoupper(trim($input['serial'] ?? $_GET['key'] ?? $_GET['serial'] ?? ''));
    $machineId = trim($input['machine_id'] ?? $_GET['machine_id'] ?? '');
    if (!preg_match(SERIAL_RE, $key) || !preg_match(MID_RE, $machineId)) jsonResponse(['error' => 'درخواست نامعتبر'], 400);
    $result = validateSerial($key, $machineId);
    if (!$result['valid']) {
        $why = (string)($result['error'] ?? '');
        $safe = 'سریال نامعتبر است';
        $code = 'INVALID';
        if (stripos($why, 'ظرفیت') !== false) { $safe = $why; $code = 'DEVICE_LIMIT'; }
        elseif (stripos($why, 'دستگاه دیگری') !== false) { $safe = 'این سریال روی دستگاه دیگری فعال است.'; $code = 'DEVICE_MISMATCH'; }
        elseif (stripos($why, 'منقضی') !== false) { $safe = 'سریال منقضی شده است.'; $code = 'EXPIRED'; }
        elseif (stripos($why, 'ترافیک') !== false) { $safe = 'حجم سریال تمام شده است.'; $code = 'EXHAUSTED'; }
        elseif (stripos($why, 'غیرفعال') !== false) { $safe = 'سریال غیرفعال است.'; $code = 'DISABLED'; }
        elseif (stripos($why, 'یافت نشد') !== false) { $safe = 'سریال پیدا نشد.'; $code = 'NOT_FOUND'; }
        jsonResponse(['valid' => false, 'error' => $safe, 'code' => $code], 403);
    }
    jsonResponse($result, 200);
}