<?php
/**
 * TrialService — تقسیم ظرفیت سرور بین کاربران و صدور/تمدید سهمیهٔ واقعی
 *
 * قاعدهٔ کار:
 *   • هر کاربر یک کلاینت مستقل روی پنل دارد (نه لینک مشترک).
 *   • مجموع سهمیه‌های تخصیص‌یافته از ظرفیت ثبت‌شدهٔ سرور بیشتر نمی‌شود.
 *   • سهمیه و انقضا را خود پنل اعمال می‌کند؛ پس با تمام‌شدن یک گیگ، اتصال قطع می‌شود.
 */
require_once __DIR__ . '/../config.php';
require_once __DIR__ . '/PanelService.php';

class TrialException extends Exception {}

class TrialService
{
    const GB = 1073741824;
    const RESERVED = "'active','pending'";

    /* ---------------- تنظیمات ---------------- */
    public static function trialGb(): float
    {
        $v = (float)getSetting('trial_traffic_gb', getSetting('default_traffic_gb', '1'));
        return $v > 0 ? $v : 1.0;
    }

    public static function trialDays(): int
    {
        $v = (int)getSetting('trial_days', getSetting('free_serial_days', '30'));
        return $v > 0 ? $v : 30;
    }

    public static function autoTrial(): bool
    {
        return getSetting('trial_auto_assign', '1') === '1';
    }

    /* ---------------- ظرفیت ---------------- */
    public static function allocatedBytes(int $serverId): int
    {
        ngEnsureSchema();
        $st = getDb()->prepare('SELECT COALESCE(SUM(quota_bytes),0) s FROM ng_user_servers WHERE server_id = ? AND state IN (' . self::RESERVED . ')');
        $st->execute([$serverId]);
        return (int)$st->fetch()['s'];
    }

    public static function capacityBytes(array $srv): int
    {
        return (int)round(((float)($srv['capacity_gb'] ?? 0)) * self::GB);
    }

    /** بایت آزاد؛ null یعنی بی‌نهایت */
    public static function freeBytes(array $srv): ?int
    {
        $cap = self::capacityBytes($srv);
        if ($cap <= 0) return null;
        return max(0, $cap - self::allocatedBytes((int)$srv['id']));
    }

    /** سرورهای واقعی (پنل‌دار) با ظرفیت آزاد، به ترتیب اولویت */
    public static function candidates(int $needBytes): array
    {
        ngEnsureSchema();
        $rows = getDb()->query("SELECT * FROM ng_servers WHERE enabled = 1 AND panel_type IN ('marzban','marzneshin','xui','x-ui','3x-ui') ORDER BY sort_order ASC, id ASC")->fetchAll();
        $out = [];
        foreach ($rows as $r) {
            $free = self::freeBytes($r);
            if ($free === null || $free >= $needBytes) $out[] = $r;
        }
        return $out;
    }

    /* ---------------- رزرو اتمیک ظرفیت ---------------- */
    private static function reserve(array $srv, int $userId, int $quotaBytes): int
    {
        $db = getDb();
        $db->beginTransaction();
        try {
            $st = $db->prepare('SELECT * FROM ng_servers WHERE id = ? FOR UPDATE');
            $st->execute([(int)$srv['id']]);
            $locked = $st->fetch();
            if (!$locked) throw new TrialException('سرور یافت نشد.');

            $cap = self::capacityBytes($locked);
            if ($cap > 0) {
                $a = $db->prepare('SELECT COALESCE(SUM(quota_bytes),0) s FROM ng_user_servers WHERE server_id = ? AND state IN (' . self::RESERVED . ')');
                $a->execute([(int)$srv['id']]);
                $alloc = (int)$a->fetch()['s'];
                if ($alloc + $quotaBytes > $cap) {
                    $freeGb = round(max(0, $cap - $alloc) / self::GB, 2);
                    throw new TrialException("ظرفیت سرور «{$locked['name']}» تکمیل است (باقی‌مانده {$freeGb} GB).");
                }
            }

            // یک ردیف برای هر (کاربر، سرور)؛ اگر ردیف غیرفعال قبلی هست همان را زنده می‌کنیم
            $old = $db->prepare('SELECT id FROM ng_user_servers WHERE user_id = ? AND server_id = ?');
            $old->execute([$userId, (int)$srv['id']]);
            $prev = $old->fetch();
            if ($prev) {
                $db->prepare("UPDATE ng_user_servers SET quota_bytes = ?, used_bytes = 0, enabled = 1, state = 'pending', panel_client_id = '', link = NULL WHERE id = ?")
                   ->execute([$quotaBytes, (int)$prev['id']]);
                $id = (int)$prev['id'];
            } else {
                $ins = $db->prepare("INSERT INTO ng_user_servers (user_id, server_id, quota_bytes, used_bytes, enabled, state) VALUES (?,?,?,0,1,'pending')");
                $ins->execute([$userId, (int)$srv['id'], $quotaBytes]);
                $id = (int)$db->lastInsertId();
            }
            $db->commit();
            return $id;
        } catch (Throwable $e) {
            if ($db->inTransaction()) $db->rollBack();
            throw $e;
        }
    }

    private static function release(int $assignmentId): void
    {
        getDb()->prepare("UPDATE ng_user_servers SET state = 'error', enabled = 0 WHERE id = ? AND state = 'pending'")->execute([$assignmentId]);
    }

    private static function panelUsername(int $userId): string
    {
        return 'ng' . $userId . '_' . strtolower(substr(bin2hex(random_bytes(3)), 0, 5));
    }

    private static function expireTs(?string $date): int
    {
        if (!$date) return 0;
        $t = strtotime($date);
        return $t ?: 0;
    }

    /* ---------------- صدور تست رایگان ---------------- */
    public static function issueTrial(array $user, ?float $gb = null, ?int $days = null): array
    {
        ngEnsureSchema();
        $userId = (int)$user['id'];

        $existing = getDb()->prepare("SELECT * FROM ng_user_servers WHERE user_id = ? AND state IN ('active','pending') LIMIT 1");
        $existing->execute([$userId]);
        $ex = $existing->fetch();
        if ($ex) {
            return ['ok' => true, 'status' => 'exists', 'assignment_id' => (int)$ex['id']];
        }

        $gb   = $gb ?? self::trialGb();
        $days = $days ?? self::trialDays();
        $quota = (int)round($gb * self::GB);
        if ($quota <= 0) throw new TrialException('سهمیهٔ تست نامعتبر است.');

        $servers = self::candidates($quota);
        if (!$servers) {
            $anyPanel = (int)getDb()->query("SELECT COUNT(*) c FROM ng_servers WHERE enabled = 1 AND panel_type IN ('marzban','marzneshin','xui','x-ui','3x-ui')")->fetchColumn();
            if ($anyPanel === 0) {
                return ['ok' => false, 'status' => 'not_configured', 'message' => 'هیچ سرور پنل‌داری ثبت نشده است؛ در پنل مدیر، سرور را با نوع مرزبان یا 3x-ui تنظیم کنید.'];
            }
            return ['ok' => false, 'status' => 'capacity_full', 'message' => 'ظرفیت سرورهای تست تکمیل شده است.'];
        }

        $lastErr = '';
        foreach ($servers as $srv) {
            $aid = 0;
            try {
                $aid = self::reserve($srv, $userId, $quota);
                $expireDate = date('Y-m-d H:i:s', time() + $days * 86400);
                $panel = PanelService::make($srv);
                $res = $panel->create(self::panelUsername($userId), $quota, time() + $days * 86400);

                $db = getDb();
                $db->prepare("UPDATE ng_user_servers SET state='active', panel_client_id=?, link=?, last_sync=NOW() WHERE id=?")
                   ->execute([$res['client_id'], json_encode($res['links'], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES), $aid]);
                $db->prepare("UPDATE ng_users SET total_traffic=?, expire_at=?, status='active' WHERE id=?")
                   ->execute([$quota, $expireDate, $userId]);
                logAction($userId, 'trial_issued', "server={$srv['id']} gb={$gb} days={$days}");

                return [
                    'ok' => true, 'status' => 'issued', 'assignment_id' => $aid,
                    'server' => $srv['name'], 'gb' => $gb, 'days' => $days,
                    'link' => $res['links'][0] ?? '',
                ];
            } catch (Throwable $e) {
                if ($aid) self::release($aid);
                $lastErr = $e->getMessage();
                logAction($userId, 'trial_failed', "server={$srv['id']} " . mb_substr($lastErr, 0, 200));
                continue; // سرور بعدی
            }
        }

        return ['ok' => false, 'status' => 'panel_error', 'message' => $lastErr ?: 'ساخت کلاینت روی هیچ سروری موفق نشد.'];
    }

    /* ---------------- خرید / تمدید ---------------- */
    /**
     * سهمیهٔ اضافه روی همان سرور کاربر اضافه می‌شود (تمدید)، و اگر کاربر
     * هنوز سهمیه‌ای نداشت، مثل تست از استخر ظرفیت تخصیص داده می‌شود.
     */
    public static function provision(int $userId, float $gb, int $days, string $reason = 'purchase'): array
    {
        ngEnsureSchema();
        $quota = (int)round($gb * self::GB);
        if ($quota <= 0) throw new TrialException('سهمیه نامعتبر است.');
        $days = max(1, $days);

        $db = getDb();
        $st = $db->prepare("SELECT * FROM ng_user_servers WHERE user_id = ? AND state = 'active' ORDER BY id ASC LIMIT 1");
        $st->execute([$userId]);
        $row = $st->fetch();

        if ($row) {
            $srv = $db->prepare('SELECT * FROM ng_servers WHERE id = ?');
            $srv->execute([(int)$row['server_id']]);
            $server = $srv->fetch();
            if (!$server) throw new TrialException('سرور کاربر یافت نشد.');

            $newQuota = (int)$row['quota_bytes'] + $quota;

            // بررسی ظرفیت با قفل ردیف
            $db->beginTransaction();
            try {
                $lk = $db->prepare('SELECT * FROM ng_servers WHERE id = ? FOR UPDATE');
                $lk->execute([(int)$server['id']]);
                $locked = $lk->fetch();
                $cap = self::capacityBytes($locked);
                if ($cap > 0) {
                    $a = $db->prepare('SELECT COALESCE(SUM(quota_bytes),0) s FROM ng_user_servers WHERE server_id = ? AND state IN (' . self::RESERVED . ')');
                    $a->execute([(int)$server['id']]);
                    $alloc = (int)$a->fetch()['s'];
                    if ($alloc + $quota > $cap) {
                        throw new TrialException('ظرفیت سرور تکمیل است؛ برای خرید بیشتر با پشتیبانی تماس بگیرید.');
                    }
                }
                $db->prepare('UPDATE ng_user_servers SET quota_bytes = ? WHERE id = ?')->execute([$newQuota, (int)$row['id']]);
                $db->commit();
            } catch (Throwable $e) {
                if ($db->inTransaction()) $db->rollBack();
                throw $e;
            }

            $expireTs = max(time(), self::expireTs($row['expire_at'])) + $days * 86400;
            $panel = PanelService::make($server);
            try {
                $panel->update((string)$row['panel_client_id'], $newQuota, $expireTs, true);
            } catch (Throwable $e) {
                // برگرداندن رزرو تا ظرفیت واقعی هدر نرود
                $db->prepare('UPDATE ng_user_servers SET quota_bytes = ? WHERE id = ?')->execute([(int)$row['quota_bytes'], (int)$row['id']]);
                throw new TrialException('به‌روزرسانی پنل ناموفق بود: ' . $e->getMessage());
            }

            $db->prepare('UPDATE ng_user_servers SET expire_at = ?, enabled = 1, last_sync = NOW() WHERE id = ?')
               ->execute([date('Y-m-d H:i:s', $expireTs), (int)$row['id']]);
            logAction($userId, 'provision_' . $reason, "server={$server['id']} +{$gb}GB {$days}d");

            return ['ok' => true, 'mode' => 'renew', 'server' => $server['name'], 'gb' => $gb, 'days' => $days];
        }

        // بدون سهمیهٔ قبلی → تخصیص تازه از استخر
        $servers = self::candidates($quota);
        if (!$servers) throw new TrialException('ظرفیت سرورها تکمیل است.');

        $lastErr = '';
        foreach ($servers as $srv) {
            $aid = 0;
            try {
                $aid = self::reserve($srv, $userId, $quota);
                $expireTs = time() + $days * 86400;
                $panel = PanelService::make($srv);
                $res = $panel->create(self::panelUsername($userId), $quota, $expireTs);

                $db->prepare("UPDATE ng_user_servers SET state='active', panel_client_id=?, link=?, expire_at=?, last_sync=NOW() WHERE id=?")
                   ->execute([$res['client_id'], json_encode($res['links'], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES), date('Y-m-d H:i:s', $expireTs), $aid]);
                logAction($userId, 'provision_new', "server={$srv['id']} {$gb}GB {$days}d");
                return ['ok' => true, 'mode' => 'new', 'server' => $srv['name'], 'gb' => $gb, 'days' => $days, 'link' => $res['links'][0] ?? ''];
            } catch (Throwable $e) {
                if ($aid) self::release($aid);
                $lastErr = $e->getMessage();
                continue;
            }
        }
        throw new TrialException($lastErr ?: 'تخصیص سرور ناموفق بود.');
    }

    /* ---------------- همگام‌سازی مصرف از پنل ---------------- */
    public static function syncServer(int $serverId): array
    {
        ngEnsureSchema();
        $db = getDb();
        $st = $db->prepare('SELECT * FROM ng_servers WHERE id = ?');
        $st->execute([$serverId]);
        $srv = $st->fetch();
        if (!$srv) return ['ok' => false, 'error' => 'سرور یافت نشد.'];

        $panel = PanelService::make($srv);
        $rows = $db->prepare("SELECT * FROM ng_user_servers WHERE server_id = ? AND state = 'active' AND panel_client_id <> ''");
        $rows->execute([$serverId]);
        $list = $rows->fetchAll();

        $ok = 0; $err = 0; $cut = 0;
        foreach ($list as $r) {
            try {
                $u = $panel->usage((string)$r['panel_client_id']);
                $used = (int)$u['used'];
                $quota = (int)($u['quota'] ?: $r['quota_bytes']);
                $enabled = $u['enabled'] ? 1 : 0;
                $exhausted = $quota > 0 && $used >= $quota;
                if ($exhausted) { $enabled = 0; $cut++; }

                $db->prepare('UPDATE ng_user_servers SET used_bytes = ?, quota_bytes = ?, enabled = ?, last_sync = NOW() WHERE id = ?')
                   ->execute([$used, $quota, $enabled, (int)$r['id']]);

                // جمع مصرف کاربر برای نمایش در ربات
                $sum = $db->prepare("SELECT COALESCE(SUM(used_bytes),0) s FROM ng_user_servers WHERE user_id = ? AND state = 'active'");
                $sum->execute([(int)$r['user_id']]);
                $total = (int)$sum->fetch()['s'];
                $db->prepare('UPDATE ng_users SET upload = 0, download = ? WHERE id = ?')->execute([$total, (int)$r['user_id']]);
                $ok++;
            } catch (Throwable $e) {
                $err++;
            }
        }
        return ['ok' => true, 'server' => $srv['name'], 'synced' => $ok, 'failed' => $err, 'cut' => $cut];
    }

    public static function syncAll(): array
    {
        $out = [];
        $rows = getDb()->query("SELECT id FROM ng_servers WHERE enabled = 1 AND panel_type IN ('marzban','marzneshin','xui','x-ui','3x-ui')")->fetchAll();
        foreach ($rows as $r) $out[] = self::syncServer((int)$r['id']);
        return $out;
    }

    /* ---------------- قطع دسترسی ---------------- */
    public static function revoke(int $userId): void
    {
        ngEnsureSchema();
        $db = getDb();
        $st = $db->prepare("SELECT * FROM ng_user_servers WHERE user_id = ? AND state = 'active'");
        $st->execute([$userId]);
        foreach ($st->fetchAll() as $r) {
            try {
                $s = $db->prepare('SELECT * FROM ng_servers WHERE id = ?');
                $s->execute([(int)$r['server_id']]);
                $srv = $s->fetch();
                if ($srv && !empty($r['panel_client_id'])) {
                    PanelService::make($srv)->update((string)$r['panel_client_id'], null, null, false);
                }
            } catch (Throwable $e) {}
            $db->prepare('UPDATE ng_user_servers SET enabled = 0 WHERE id = ?')->execute([(int)$r['id']]);
        }
    }
}
