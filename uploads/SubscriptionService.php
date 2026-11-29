<?php
require_once __DIR__ . '/../config.php';

class SubscriptionService {
    public static function getLinks(): array {
        $stmt = getDb()->prepare('SELECT link FROM ng_servers WHERE enabled = 1 ORDER BY sort_order ASC, id ASC');
        $stmt->execute();
        return array_column($stmt->fetchAll(), 'link');
    }

    public static function getUserInfo(string $serialKey): ?array {
        $stmt = getDb()->prepare('SELECT upload, download, total_traffic, expire_at FROM ng_users WHERE serial_key = ? AND status = ?');
        $stmt->execute([$serialKey, 'active']);
        $user = $stmt->fetch();
        if (!$user) return null;
        return [
            'upload' => (int)$user['upload'],
            'download' => (int)$user['download'],
            'total' => (int)$user['total_traffic'],
            'expire' => $user['expire_at'] ? strtotime($user['expire_at']) : 0
        ];
    }

    private static function checkLink($link) {
        $link = trim((string)$link);
        if (strlen($link) > 4096 || preg_match('/\s/', $link) || !preg_match('/^(vless|vmess|trojan|ss):\/\//i', $link))
            throw new Exception('لینک سرور نامعتبر است.');
        return $link;
    }

    public static function addServer(string $name, string $link, string $country = 'UN', string $protocol = 'vless'): int {
        $link = self::checkLink($link);
        $stmt = getDb()->prepare('INSERT INTO ng_servers (name, link, country, protocol) VALUES (?, ?, ?, ?)');
        $stmt->execute([$name, $link, $country, $protocol]);
        logAction(null, 'server_added', "name={$name}");
        return (int)getDb()->lastInsertId();
    }

    public static function updateServer(int $id, array $data): bool {
        $fields = []; $params = [];
        foreach (['name', 'link', 'country', 'protocol', 'enabled', 'sort_order'] as $f) {
            if (isset($data[$f])) { $fields[] = "{$f} = ?"; $params[] = ($f === 'link') ? self::checkLink($data[$f]) : $data[$f]; }
        }
        if (!$fields) return false;
        $params[] = $id;
        $stmt = getDb()->prepare('UPDATE ng_servers SET ' . implode(', ', $fields) . ' WHERE id = ?');
        $stmt->execute($params);
        return $stmt->rowCount() > 0;
    }

    public static function deleteServer(int $id): bool {
        $stmt = getDb()->prepare('DELETE FROM ng_servers WHERE id = ?');
        $stmt->execute([$id]);
        return $stmt->rowCount() > 0;
    }

    public static function listServers(): array {
        $stmt = getDb()->prepare('SELECT * FROM ng_servers ORDER BY sort_order ASC, id ASC');
        $stmt->execute();
        return $stmt->fetchAll();
    }
}