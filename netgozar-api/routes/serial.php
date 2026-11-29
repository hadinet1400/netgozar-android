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
    if (!$result['valid']) jsonResponse(['error' => 'فعال‌سازی ناموفق بود'], 403);   // پیام عمومی؛ علت دقیق لو نمی‌رود
    logAction(null, 'serial_activated', 'key=' . substr($serial, 0, 7) . '…');     // سریال کامل در لاگ نریزید
    jsonResponse(['success' => true, 'type' => $result['type'], 'expires_at' => $result['expires_at']]);
}

function handleStatus(): never {
    ngRateLimit('st:' . ngClientIp(), 30, 60);
    $input = json_decode(file_get_contents('php://input'), true) ?: [];
    $key = strtoupper(trim($input['serial'] ?? $_GET['key'] ?? $_GET['serial'] ?? ''));
    $machineId = trim($input['machine_id'] ?? $_GET['machine_id'] ?? '');
    if (!preg_match(SERIAL_RE, $key) || !preg_match(MID_RE, $machineId)) jsonResponse(['error' => 'درخواست نامعتبر'], 400);
    $result = validateSerial($key, $machineId);
    if (!$result['valid']) jsonResponse(['valid' => false, 'error' => 'سریال نامعتبر است'], 403);
    jsonResponse($result, 200);
}