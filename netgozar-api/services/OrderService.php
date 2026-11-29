<?php
/**
 * OrderService — تأیید/رد سفارش، مشترک بین پنل و ربات
 *
 * یک منطق واحد: هم دکمهٔ پنل، هم دکمهٔ داخل ربات از همین استفاده می‌کنند
 * تا حجم، تاریخ انقضا و تخصیص سرور دقیقاً یکسان اعمال شود.
 */
require_once __DIR__ . '/../config.php';

class OrderService
{
    const GB = 1073741824;

    public static function get(int $orderId): ?array
    {
        $st = getDb()->prepare('SELECT o.*, u.serial_key, u.username, u.bale_user_id
                                FROM ng_orders o LEFT JOIN ng_users u ON u.id = o.user_id
                                WHERE o.id = ?');
        $st->execute([$orderId]);
        return $st->fetch() ?: null;
    }

    /** شناسهٔ فایل رسید از ستون receipt_image (قالب: fileId | caption) */
    public static function receiptFileId(?string $receipt): string
    {
        $receipt = trim((string)$receipt);
        if ($receipt === '') return '';
        $id = explode(' | ', $receipt, 2)[0];
        $id = trim($id);
        // شناسهٔ فایل بله می‌تواند بلند باشد؛ فقط فاصله داشتن غیرعادی است
        if ($id === '' || strlen($id) > 2000) return '';
        return preg_match('/^\S{8,2000}$/', $id) ? $id : '';
    }

    public static function approve(int $orderId, ?string $note = null): array
    {
        $db = getDb();
        $order = self::get($orderId);
        if (!$order) throw new Exception('سفارش یافت نشد.');
        if ($order['status'] !== 'pending') throw new Exception('این سفارش قبلاً بررسی شده است.');

        $gb   = (float)$order['traffic_gb'];
        $days = max(1, (int)($order['days'] ?? 30));
        $uid  = (int)$order['user_id'];

        // تخصیص واقعی روی پنل.
        // نکته: حجم و تاریخ انقضا همیشه باید اضافه شوند؛ اگر پنل در دسترس نبود،
        // سفارش رد نمی‌شود بلکه تخصیص سرور جداگانه گزارش می‌شود تا مدیر بعداً همگام کند.
        $provisioned = false;
        $provisionError = '';
        try {
            $hasPanel = (int)$db->query("SELECT COUNT(*) FROM ng_servers WHERE enabled=1 AND panel_type IN ('marzban','marzneshin','xui','x-ui','3x-ui')")->fetchColumn() > 0;
            if ($hasPanel) {
                require_once __DIR__ . '/TrialService.php';
                TrialService::provision($uid, $gb, $days, 'order');
                $provisioned = true;
            }
        } catch (Throwable $e) {
            $provisionError = $e->getMessage();
            logAction($uid, 'provision_failed', "order={$orderId} " . mb_substr($provisionError, 0, 200));
        }

        $db->beginTransaction();
        try {
            $st = $db->prepare("SELECT * FROM ng_orders WHERE id = ? AND status = 'pending' FOR UPDATE");
            $st->execute([$orderId]);
            $locked = $st->fetch();
            if (!$locked) { $db->rollBack(); throw new Exception('این سفارش قبلاً بررسی شده است.'); }

            $db->prepare("UPDATE ng_users SET total_traffic = total_traffic + ?,
                          expire_at = DATE_ADD(GREATEST(COALESCE(expire_at, NOW()), NOW()), INTERVAL ? DAY),
                          status = 'active' WHERE id = ?")
               ->execute([(int)round($gb * self::GB), $days, $uid]);

            $hasNote = self::hasCol('ng_orders', 'admin_note');
            $hasUpd  = self::hasCol('ng_orders', 'updated_at');
            $sql = "UPDATE ng_orders SET status='approved'" . ($hasNote ? ', admin_note=?' : '') . ($hasUpd ? ', updated_at=NOW()' : '') . ' WHERE id=? AND status=\'pending\'';
            $args = $hasNote ? [$note ?: 'تأیید شد', $orderId] : [$orderId];
            $db->prepare($sql)->execute($args);

            $db->commit();
        } catch (Throwable $e) {
            if ($db->inTransaction()) $db->rollBack();
            throw $e;
        }

        logAction($uid, 'order_approved', "order={$orderId} gb={$gb}");
        return [
            'success' => true, 'order_id' => $orderId, 'user_id' => $uid,
            'gb' => $gb, 'days' => $days, 'provisioned' => $provisioned,
            'provision_error' => $provisionError,
            'bale_user_id' => (string)($order['bale_user_id'] ?? ''),
            'username' => (string)($order['username'] ?? ''),
        ];
    }

    public static function reject(int $orderId, string $reason = ''): array
    {
        $order = self::get($orderId);
        if (!$order) throw new Exception('سفارش یافت نشد.');
        if ($order['status'] !== 'pending') throw new Exception('این سفارش قبلاً بررسی شده است.');

        $reason = $reason !== '' ? $reason : 'تأیید نشد.';
        $hasNote = self::hasCol('ng_orders', 'admin_note');
        $hasUpd  = self::hasCol('ng_orders', 'updated_at');
        $sql = "UPDATE ng_orders SET status='rejected'" . ($hasNote ? ', admin_note=?' : '') . ($hasUpd ? ', updated_at=NOW()' : '') . " WHERE id=? AND status='pending'";
        $args = $hasNote ? [$reason, $orderId] : [$orderId];
        getDb()->prepare($sql)->execute($args);

        logAction((int)$order['user_id'], 'order_rejected', "order={$orderId} reason={$reason}");
        return [
            'success' => true, 'order_id' => $orderId, 'user_id' => (int)$order['user_id'],
            'reason' => $reason, 'bale_user_id' => (string)($order['bale_user_id'] ?? ''),
        ];
    }

    private static function hasCol(string $table, string $col): bool
    {
        static $cache = [];
        $k = $table . '.' . $col;
        if (isset($cache[$k])) return $cache[$k];
        try {
            $s = getDb()->prepare('SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?');
            $s->execute([$table, $col]);
            return $cache[$k] = ((int)$s->fetchColumn() > 0);
        } catch (Throwable $e) { return $cache[$k] = false; }
    }
}
