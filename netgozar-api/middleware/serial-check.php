<?php
// api/middleware/serial-check.php — اعتبارسنجی سریال کلاینت
require_once __DIR__ . '/../config.php';

function validateSerial(string $key, string $machineId): array {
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

    // Bind machine ID اگر خالی بود
    if (empty($user['machine_id'])) {
        getDb()->prepare('UPDATE ng_users SET machine_id = ? WHERE id = ?')->execute([$machineId, $user['id']]);
    } elseif ($user['machine_id'] !== $machineId) {
        return ['valid' => false, 'error' => 'سریال روی دستگاه دیگری فعال شده است'];
    }

    return [
        'valid' => true,
        'type' => $user['type'],
        'expires_at' => $user['expire_at'],
        'traffic_used' => $user['upload'] + $user['download'],
        'traffic_total' => $user['total_traffic']
    ];
}