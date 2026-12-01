<?php
// api/middleware/serial-check.php — اعتبارسنجی سریال کلاینت
require_once __DIR__ . '/../config.php';

/**
 * چند دستگاه روی یک سریال؟
 * مقدار پیش‌فرض ۳ است (مثلاً ویندوز + گوشی + تبلت) و با ستون
 * ng_users.max_devices برای هر سریال قابل تغییر است.
 */
if (!defined('NG_DEFAULT_MAX_DEVICES')) define('NG_DEFAULT_MAX_DEVICES', 3);

function ngEnsureDeviceColumns(): void {
    static $done = false;
    if ($done) return;
    $done = true;
    try {
        $db = getDb();
        $cols = array();
        foreach ($db->query('SHOW COLUMNS FROM ng_users') as $row) $cols[] = $row['Field'];
        if (!in_array('max_devices', $cols, true)) {
            $db->exec('ALTER TABLE ng_users ADD COLUMN `max_devices` INT NOT NULL DEFAULT 0');
        }
        if (!in_array('devices', $cols, true)) {
            $db->exec('ALTER TABLE ng_users ADD COLUMN `devices` TEXT NULL');
        }
    } catch (Throwable $e) { /* اگر دسترسی ALTER نبود، ستون machine_id تنها می‌ماند */ }
}

/** فهرست دستگاه‌های ثبت‌شده روی این سریال */
function ngDevices(string $devicesJson, string $legacyMachineId): array {
    $list = array();
    if ($devicesJson !== '') {
        $dec = json_decode($devicesJson, true);
        if (is_array($dec)) {
            foreach ($dec as $d) {
                if (is_string($d) && $d !== '') $list[] = $d;
                elseif (is_array($d) && !empty($d['id'])) $list[] = (string)$d['id'];
            }
        }
    }
    if ($legacyMachineId !== '' && !in_array($legacyMachineId, $list, true)) {
        array_unshift($list, $legacyMachineId);
    }
    return array_values(array_unique($list));
}

function ngMaxDevices(array $user): int {
    $n = (int)($user['max_devices'] ?? 0);
    return $n > 0 ? $n : NG_DEFAULT_MAX_DEVICES;
}

function validateSerial(string $key, string $machineId): array {
    ngEnsureDeviceColumns();

    $stmt = getDb()->prepare('SELECT * FROM ng_users WHERE serial_key = ? AND status = ?');
    $stmt->execute([$key, 'active']);
    $user = $stmt->fetch();

    if (!$user) return ['valid' => false, 'error' => 'سریال یافت نشد یا غیرفعال است'];

    // بررسی انقضا
    if ($user['expire_at'] && strtotime($user['expire_at']) < time()) {
        getDb()->prepare('UPDATE ng_users SET status = ? WHERE id = ?')->execute(['expired', $user['id']]);
        return ['valid' => false, 'error' => 'سریال منقضی شده است'];
    }

    // بررسی ترافیک
    if ($user['total_traffic'] > 0 && ($user['upload'] + $user['download']) >= $user['total_traffic']) {
        return ['valid' => false, 'error' => 'ترافیک تمام شده است'];
    }

    // ---- ثبت دستگاه ----
    $max = ngMaxDevices($user);
    $devices = ngDevices((string)($user['devices'] ?? ''), (string)($user['machine_id'] ?? ''));
    $isNew = !in_array($machineId, $devices, true);

    if ($isNew) {
        if (count($devices) >= $max) {
            return array(
                'valid' => false,
                'error' => 'این سریال روی ' . count($devices) . ' دستگاه فعال است و ظرفیت آن (' . $max . ' دستگاه) پر شده است',
                'devices' => count($devices),
                'max_devices' => $max,
            );
        }
        $devices[] = $machineId;
        try {
            getDb()->prepare('UPDATE ng_users SET devices = ?, machine_id = COALESCE(NULLIF(machine_id, ""), ?) WHERE id = ?')
                ->execute([json_encode(array_values($devices)), $machineId, $user['id']]);
        } catch (Throwable $e) {
            getDb()->prepare('UPDATE ng_users SET machine_id = ? WHERE id = ?')->execute([$machineId, $user['id']]);
        }
    }

    return array(
        'valid' => true,
        'type' => $user['type'],
        'expires_at' => $user['expire_at'],
        'traffic_used' => $user['upload'] + $user['download'],
        'traffic_total' => $user['total_traffic'],
        'devices' => count($devices),
        'max_devices' => $max,
        'device_id' => $machineId,
    );
}
