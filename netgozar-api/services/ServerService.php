<?php
require_once __DIR__ . '/../config.php';

class ServerService
{
    const GB = 1073741824;

    private static function checkLink($link) {
        $link = trim((string)$link);
        if (strlen($link) > 4096 || preg_match('/\s/', $link) || !preg_match('/^(vless|vmess|trojan|ss):\/\//i', $link))
            throw new Exception('لینک سرور نامعتبر است.');
        return $link;
    }

    public static function listAll() {
        $db = getDb();
        $rows = $db->query('SELECT * FROM ng_servers ORDER BY sort_order ASC, id ASC')->fetchAll();
        foreach ($rows as &$r) {
            $st = $db->prepare('SELECT COALESCE(SUM(quota_bytes),0) alloc, COALESCE(SUM(used_bytes),0) used, COUNT(*) cnt FROM ng_user_servers WHERE server_id = ?');
            $st->execute([$r['id']]);
            $a = $st->fetch();
            $cap = (float)$r['capacity_gb'] * self::GB;
            $r['allocated_gb'] = round((float)$a['alloc'] / self::GB, 2);
            $r['used_gb']      = round((float)$a['used'] / self::GB, 2);
            $r['free_gb']      = $cap > 0 ? round(max(0, $cap - (float)$a['alloc']) / self::GB, 2) : null;
            $r['user_count']   = (int)$a['cnt'];
            $r['capacity_used_percent'] = $cap > 0 ? round((float)$a['alloc'] / $cap * 100, 1) : 0;
        }
        return $rows;
    }

    public static function get($id) {
        $st = getDb()->prepare('SELECT * FROM ng_servers WHERE id = ?');
        $st->execute([(int)$id]);
        return $st->fetch();
    }

    public static function add($d) {
        $name = trim($d['name'] ?? '');
        $link = trim($d['link'] ?? '');
        if (!$name || !$link) throw new Exception('نام و لینک لازم است.');
        $link = self::checkLink($link);
        if (!preg_match('/^(vless|vmess|trojan|ss):\/\//i', $link)) throw new Exception('لینک باید vless/vmess/trojan/ss باشد.');

        $protocol = strtolower(explode(':', $link)[0]);
        $st = getDb()->prepare('INSERT INTO ng_servers (name, link, country, protocol, capacity_gb, cost_toman, provider, expire_at, note, sort_order, enabled) VALUES (?,?,?,?,?,?,?,?,?,?,?)');
        $st->execute([
            $name, $link,
            strtoupper(trim($d['country'] ?? 'UN')),
            $protocol,
            (float)($d['capacity_gb'] ?? 0),
            (int)($d['cost_toman'] ?? 0),
            trim($d['provider'] ?? ''),
            !empty($d['expire_at']) ? date('Y-m-d H:i:s', strtotime($d['expire_at'])) : null,
            trim($d['note'] ?? ''),
            (int)($d['sort_order'] ?? 0),
            isset($d['enabled']) ? (int)$d['enabled'] : 1
        ]);
        $id = (int)getDb()->lastInsertId();
        logAction(null, 'server_added', "id={$id} name={$name} cap=" . (float)($d['capacity_gb'] ?? 0));
        return $id;
    }

    public static function update($id, $d) {
        $allow = ['name','link','country','protocol','capacity_gb','cost_toman','provider','note','sort_order','enabled'];
        $set = []; $vals = [];
        foreach ($allow as $f) {
            if (array_key_exists($f, $d)) { $set[] = "$f = ?"; $vals[] = ($f === 'link') ? self::checkLink($d[$f]) : $d[$f]; }
        }
        if (array_key_exists('expire_at', $d)) {
            $set[] = 'expire_at = ?';
            $vals[] = $d['expire_at'] ? date('Y-m-d H:i:s', strtotime($d['expire_at'])) : null;
        }
        if (!$set) return false;
        $vals[] = (int)$id;
        getDb()->prepare('UPDATE ng_servers SET ' . implode(',', $set) . ' WHERE id = ?')->execute($vals);
        logAction(null, 'server_updated', "id={$id}");
        return true;
    }

    public static function delete($id) {
        getDb()->prepare('DELETE FROM ng_servers WHERE id = ?')->execute([(int)$id]);
        logAction(null, 'server_deleted', "id={$id}");
        return true;
    }

    public static function users($id) {
        $st = getDb()->prepare('SELECT us.*, u.serial_key, u.username, u.bale_user_id, u.status
                                FROM ng_user_servers us JOIN ng_users u ON u.id = us.user_id
                                WHERE us.server_id = ? ORDER BY us.quota_bytes DESC');
        $st->execute([(int)$id]);
        return $st->fetchAll();
    }

    /* ---------- توزیع خودکار ظرفیت ---------- */
    public static function autoDistribute($serverId, $gbPerUser, $onlyActive = true) {
        $db = getDb();
        $srv = self::get($serverId);
        if (!$srv) throw new Exception('سرور یافت نشد.');
        $cap = (float)$srv['capacity_gb'] * self::GB;
        if ($cap <= 0) throw new Exception('این سرور ظرفیت مشخص ندارد.');
        $per = (int)round((float)$gbPerUser * self::GB);
        if ($per <= 0) throw new Exception('سهمیه نامعتبر.');

        $maxUsers = (int)floor($cap / $per);
        $sql = 'SELECT id FROM ng_users' . ($onlyActive ? " WHERE status='active'" : '') . ' ORDER BY created_at ASC LIMIT ' . max(0, min(1000000, $maxUsers));
        $users = $db->query($sql)->fetchAll();

        $db->beginTransaction();   // قبلاً خطا وسط کار، همهٔ تخصیص‌ها (با used_bytes) را از بین می‌برد
        try {
            $db->prepare('DELETE FROM ng_user_servers WHERE server_id = ?')->execute([$serverId]);
            $ins = $db->prepare('INSERT INTO ng_user_servers (user_id, server_id, quota_bytes, enabled) VALUES (?,?,?,1)');
            $n = 0;
            foreach ($users as $u) { $ins->execute([$u['id'], $serverId, $per]); $n++; }
            $db->commit();
        } catch (\Throwable $e) { $db->rollBack(); throw $e; }
        logAction(null, 'server_distribute', "server={$serverId} users={$n} per={$gbPerUser}GB");
        return ['assigned' => $n, 'per_gb' => $gbPerUser, 'max_users' => $maxUsers];
    }
}