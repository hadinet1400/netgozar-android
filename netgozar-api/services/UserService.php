<?php
require_once __DIR__ . '/../config.php';

class UserService
{
    const GB = 1073741824;

    public static function get($id) {
        $st = getDb()->prepare('SELECT * FROM ng_users WHERE id = ?');
        $st->execute([(int)$id]);
        return $st->fetch();
    }

    public static function used($u) { return (float)$u['upload'] + (float)$u['download']; }

    /* ---------- لیست کامل کاربران ---------- */
    public static function listAll($page = 1, $perPage = 50, $search = '', $status = '') {
        $db = getDb();
        $w = []; $p = [];
        if ($search !== '') { $w[] = '(serial_key LIKE ? OR username LIKE ? OR bale_user_id LIKE ?)'; $e = addcslashes((string)$search, '%_\\'); $p[] = "%$e%"; $p[] = "%$e%"; $p[] = "%$e%"; }
        if ($status !== '') { $w[] = 'status = ?'; $p[] = $status; }
        $where = $w ? ('WHERE ' . implode(' AND ', $w)) : '';

        $c = $db->prepare("SELECT COUNT(*) c FROM ng_users $where");
        $c->execute($p);
        $total = (int)$c->fetch()['c'];

        $page = max(1, (int)$page); $perPage = max(1, min(200, (int)$perPage));
        $off = ($page - 1) * $perPage;
        $st = $db->prepare("SELECT * FROM ng_users $where ORDER BY created_at DESC LIMIT " . (int)$perPage . " OFFSET " . (int)$off);
        $st->execute($p);
        $rows = $st->fetchAll();

        foreach ($rows as &$r) {
            $r['used_bytes']  = self::used($r);
            $r['remain_bytes']= max(0, (float)$r['total_traffic'] - $r['used_bytes']);
            $r['percent']     = $r['total_traffic'] > 0 ? round($r['used_bytes'] / $r['total_traffic'] * 100, 1) : 0;
            $r['days_left']   = $r['expire_at'] ? max(0, ceil((strtotime($r['expire_at']) - time()) / 86400)) : null;
            $q = $db->prepare('SELECT COUNT(*) c FROM ng_user_servers WHERE user_id=? AND enabled=1');
            $q->execute([$r['id']]);
            $r['server_count'] = (int)$q->fetch()['c'];
        }
        return ['users' => $rows, 'total' => $total, 'page' => $page, 'per_page' => $perPage];
    }

    /* ---------- جزئیات ---------- */
    public static function detail($id) {
        $db = getDb();
        $u = self::get($id);
        if (!$u) throw new Exception('کاربر یافت نشد.');
        $u['used_bytes'] = self::used($u);
        $u['remain_bytes'] = max(0, (float)$u['total_traffic'] - $u['used_bytes']);

        $st = $db->prepare('SELECT us.*, s.name, s.protocol, s.country, s.capacity_gb
                            FROM ng_user_servers us JOIN ng_servers s ON s.id = us.server_id
                            WHERE us.user_id = ? ORDER BY us.created_at DESC');
        $st->execute([$id]);
        $u['servers'] = $st->fetchAll();

        $st = $db->prepare('SELECT * FROM ng_orders WHERE user_id = ? ORDER BY created_at DESC LIMIT 20');
        $st->execute([$id]);
        $u['orders'] = $st->fetchAll();

        $st = $db->prepare('SELECT * FROM ng_user_edits WHERE user_id = ? ORDER BY created_at DESC LIMIT 30');
        $st->execute([$id]);
        $u['edits'] = $st->fetchAll();

        return $u;
    }

    private static function logEdit($id, $action, $detail) {
        getDb()->prepare('INSERT INTO ng_user_edits (user_id, action, detail) VALUES (?,?,?)')
               ->execute([(int)$id, $action, $detail]);
        logAction((int)$id, 'admin_' . $action, $detail);
    }

    /* ---------- افزودن حجم ---------- */
    public static function addTraffic($id, $gb) {
        $gb = (float)$gb;
        $bytes = (int)round($gb * self::GB);
        if (!is_finite($gb) || $gb > 100000 || $bytes <= 0) throw new Exception('مقدار باید مثبت باشد.');
        getDb()->prepare('UPDATE ng_users SET total_traffic = total_traffic + ? WHERE id = ?')->execute([$bytes, $id]);
        self::logEdit($id, 'add_traffic', sprintf('+%s GB', $gb));
        return true;
    }

    /* ---------- تنظیم حجم کل ---------- */
    public static function setTraffic($id, $gb) {
        $gb = (float)$gb;
        if (!is_finite($gb) || $gb < 0 || $gb > 100000) throw new Exception('مقدار نامعتبر.');
        getDb()->prepare('UPDATE ng_users SET total_traffic = ? WHERE id = ?')->execute([(int)round($gb * self::GB), $id]);
        self::logEdit($id, 'set_traffic', sprintf('= %s GB', $gb));
        return true;
    }

    /* ---------- صفر کردن مصرف ---------- */
    public static function resetUsage($id) {
        getDb()->prepare('UPDATE ng_users SET upload = 0, download = 0 WHERE id = ?')->execute([$id]);
        getDb()->prepare('UPDATE ng_user_servers SET used_bytes = 0 WHERE user_id = ?')->execute([$id]);
        self::logEdit($id, 'reset_usage', 'مصرف صفر شد');
        return true;
    }

    /* ---------- تمدید / تنظیم انقضا ---------- */
    public static function extendDays($id, $days) {
        $days = max(-3650, min(3650, (int)$days));
        $db = getDb();
        if ($days >= 0) {
            $db->prepare("UPDATE ng_users SET expire_at = DATE_ADD(GREATEST(COALESCE(expire_at, NOW()), NOW()), INTERVAL ? DAY), status='active' WHERE id = ?")
               ->execute([$days, $id]);
        } else {
            $db->prepare("UPDATE ng_users SET expire_at = DATE_SUB(NOW(), INTERVAL ? DAY) WHERE id = ?")
               ->execute([abs($days), $id]);
        }
        self::logEdit($id, 'extend_days', ($days >= 0 ? '+' : '') . $days . ' روز');
        return true;
    }

    public static function setExpire($id, $date) {
        $val = $date ? date('Y-m-d H:i:s', strtotime($date)) : null;
        getDb()->prepare('UPDATE ng_users SET expire_at = ? WHERE id = ?')->execute([$val, $id]);
        self::logEdit($id, 'set_expire', $val ?: 'نامحدود');
        return true;
    }

    /* ---------- وضعیت / نوع ---------- */
    public static function setStatus($id, $status) {
        if (!in_array($status, ['active', 'disabled', 'expired'])) throw new Exception('وضعیت نامعتبر.');
        getDb()->prepare('UPDATE ng_users SET status = ? WHERE id = ?')->execute([$status, $id]);
        self::logEdit($id, 'set_status', $status);
        return true;
    }

    public static function setType($id, $type) {
        if (!in_array($type, ['free', 'trial', 'permanent'])) throw new Exception('نوع نامعتبر.');
        getDb()->prepare('UPDATE ng_users SET type = ? WHERE id = ?')->execute([$type, $id]);
        self::logEdit($id, 'set_type', $type);
        return true;
    }

    public static function rename($id, $name) {
        getDb()->prepare('UPDATE ng_users SET username = ? WHERE id = ?')->execute([trim($name), $id]);
        self::logEdit($id, 'rename', $name);
        return true;
    }

    /* ---------- ریست دستگاه ---------- */
    public static function resetMachine($id) {
        getDb()->prepare('UPDATE ng_users SET machine_id = NULL WHERE id = ?')->execute([$id]);
        self::logEdit($id, 'reset_machine', 'unbind شد');
        return true;
    }

    /* ---------- سریال جدید ---------- */
    public static function regenerateSerial($id) {
        require_once __DIR__ . '/SerialService.php';
        $key = SerialService::newKey();
        getDb()->prepare('UPDATE ng_users SET serial_key = ?, machine_id = NULL WHERE id = ?')->execute([$key, $id]);
        self::logEdit($id, 'regenerate_serial', 'new=' . substr($key, 0, 7) . '…');
        return $key;
    }

    /* ---------- حذف ---------- */
    public static function delete($id) {
        getDb()->prepare('DELETE FROM ng_users WHERE id = ?')->execute([$id]);
        logAction(null, 'user_deleted', "id={$id}");
        return true;
    }

    /* ---------- تخصیص سرور ---------- */
    public static function assignServer($userId, $serverId, $quotaGb) {
        $db = getDb();
        $db->beginTransaction();   // ظرفیت و درج اتمیک (قبلاً دو تخصیص همزمان از ظرفیت می‌گذشت)
        try {
        $s = $db->prepare('SELECT * FROM ng_servers WHERE id = ? FOR UPDATE');
        $s->execute([(int)$serverId]);
        $srv = $s->fetch();
        if (!$srv) throw new Exception('سرور یافت نشد.');

        $quota = (int)round((float)$quotaGb * self::GB);
        if ($quota <= 0 || $quotaGb > 100000) throw new Exception('سهمیه باید مثبت باشد.');

        // ظرفیت باقی‌مانده سرور
        if ((float)$srv['capacity_gb'] > 0) {
            $a = $db->prepare('SELECT COALESCE(SUM(quota_bytes),0) s FROM ng_user_servers WHERE server_id = ?');
            $a->execute([$serverId]);
            $allocated = (float)$a->fetch()['s'];
            $cap = (float)$srv['capacity_gb'] * self::GB;
            $old = $db->prepare('SELECT quota_bytes FROM ng_user_servers WHERE user_id=? AND server_id=?');
            $old->execute([$userId, $serverId]);
            $prev = (float)($old->fetch()['quota_bytes'] ?? 0);
            if (($allocated - $prev + $quota) > $cap) {
                $freeGb = round(($cap - $allocated + $prev) / self::GB, 2);
                throw new Exception("ظرفیت کافی نیست. باقی‌مانده قابل تخصیص: {$freeGb} GB");
            }
        }

        $st = $db->prepare('INSERT INTO ng_user_servers (user_id, server_id, quota_bytes, enabled) VALUES (?,?,?,1)
                            ON DUPLICATE KEY UPDATE quota_bytes = VALUES(quota_bytes), enabled = 1');
        $st->execute([(int)$userId, (int)$serverId, $quota]);
        $db->commit();
        } catch (\Throwable $e) { if ($db->inTransaction()) $db->rollBack(); throw $e; }
        self::logEdit($userId, 'assign_server', "server={$serverId} quota={$quotaGb}GB");
        return true;
    }

    public static function unassignServer($userId, $serverId) {
        getDb()->prepare('DELETE FROM ng_user_servers WHERE user_id=? AND server_id=?')->execute([(int)$userId, (int)$serverId]);
        self::logEdit($userId, 'unassign_server', "server={$serverId}");
        return true;
    }

    public static function toggleUserServer($userId, $serverId, $enabled) {
        getDb()->prepare('UPDATE ng_user_servers SET enabled=? WHERE user_id=? AND server_id=?')
               ->execute([$enabled ? 1 : 0, (int)$userId, (int)$serverId]);
        return true;
    }

    /* ---------- ساخت کاربر دستی ---------- */
    public static function create($data) {
        require_once __DIR__ . '/SerialService.php';
        $type = $data['type'] ?? 'free';
        $days = max(1, min(3650, (int)($data['days'] ?? 30)));
        $gb   = max(0, min(100000, (float)($data['traffic_gb'] ?? 1)));
        $key  = SerialService::generate($type, $days, $gb);
        $db = getDb();
        $fields = [];
        if (!empty($data['username'])) $fields['username'] = trim($data['username']);
        if (!empty($data['bale_user_id'])) $fields['bale_user_id'] = trim($data['bale_user_id']);
        if ($fields) {
            $set = []; $vals = [];
            foreach ($fields as $k => $v) { $set[] = "$k = ?"; $vals[] = $v; }
            $vals[] = $key;
            $db->prepare('UPDATE ng_users SET ' . implode(',', $set) . ' WHERE serial_key = ?')->execute($vals);
        }
        return $key;
    }
}