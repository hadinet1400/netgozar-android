<?php
require_once __DIR__ . '/../config.php';

class SerialService {
    public static function generate(string $type = 'free', int $days = 30, float $trafficGb = 10): string {
        $days = max(1, min(3650, $days));
        $trafficGb = max(0, min(100000, $trafficGb));
        if (!in_array($type, ['free', 'trial', 'permanent', 'paid'], true)) $type = 'free';
        $key = self::newKey();
        $expireAt = $type === 'permanent' ? null : date('Y-m-d H:i:s', strtotime("+{$days} days"));
        $totalTraffic = (int)($trafficGb * 1073741824);

        $stmt = getDb()->prepare('INSERT INTO ng_users (serial_key, type, expire_at, total_traffic, status) VALUES (?, ?, ?, ?, ?)');
        $stmt->execute([$key, $type, $expireAt, $totalTraffic, 'active']);
        logAction(null, 'serial_created', 'key=' . substr($key, 0, 7) . '… type=' . $type);
        return $key;
    }

    /** سریال با ~۶۲ بیت آنتروپی (قبلاً ۴۸ بیت) و بررسی تکرار؛ فرمت NG-XXXX-XXXX-XXXX حفظ شده */
    public static function newKey(): string {
        $al = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789';
        do {
            $parts = [];
            for ($i = 0; $i < 3; $i++) { $p = ''; for ($j = 0; $j < 4; $j++) $p .= $al[random_int(0, 35)]; $parts[] = $p; }
            $key = 'NG-' . implode('-', $parts);
            $c = getDb()->prepare('SELECT 1 FROM ng_users WHERE serial_key = ?'); $c->execute([$key]);
        } while ($c->fetch());
        return $key;
    }

    public static function activate(string $key, string $machineId): array {
        require_once __DIR__ . '/../middleware/serial-check.php';
        return validateSerial($key, $machineId);
    }

    public static function disable(string $key): bool {
        $stmt = getDb()->prepare('UPDATE ng_users SET status = ? WHERE serial_key = ?');
        $stmt->execute(['disabled', $key]);
        logAction(null, 'serial_disabled', 'key=' . substr($key, 0, 7) . '…');
        return $stmt->rowCount() > 0;
    }

    public static function list(int $page = 1, int $perPage = 50, ?string $search = null): array {
        $offset = ($page - 1) * $perPage;
        $where = $search ? "WHERE serial_key LIKE ? OR username LIKE ?" : "";
        $esc = $search ? addcslashes($search, '%_\\') : '';
        $params = $search ? ["%{$esc}%", "%{$esc}%"] : [];
        $page = max(1, $page); $perPage = max(1, min(200, $perPage)); $offset = ($page - 1) * $perPage;

        $countStmt = getDb()->prepare("SELECT COUNT(*) as total FROM ng_users {$where}");
        $countStmt->execute($params);
        $total = $countStmt->fetch()['total'];

        $stmt = getDb()->prepare("SELECT id, bale_user_id, username, serial_key, type, status, upload, download, total_traffic, expire_at, created_at FROM ng_users {$where} ORDER BY created_at DESC LIMIT ? OFFSET ?");
        $stmt->execute([...$params, $perPage, $offset]);

        return ['users' => $stmt->fetchAll(), 'total' => (int)$total, 'page' => $page, 'per_page' => $perPage];
    }

    public static function getByKey(string $key): ?array {
        $stmt = getDb()->prepare('SELECT * FROM ng_users WHERE serial_key = ?');
        $stmt->execute([$key]);
        return $stmt->fetch() ?: null;
    }
}