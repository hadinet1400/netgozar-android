<?php
require_once __DIR__ . '/../config.php';

class PaymentService {

    public static function getPlans(): array {
        $stmt = getDb()->prepare('SELECT * FROM ng_plans WHERE enabled = 1 ORDER BY sort_order ASC');
        $stmt->execute();
        return $stmt->fetchAll();
    }

    public static function createOrder(int $userId, string $type, ?int $planId = null, float $customGb = 0): array {
        $db = getDb();

        if ($type === 'buy' || $type === 'renew') {
            $stmt = $db->prepare('SELECT * FROM ng_plans WHERE id = ? AND enabled = 1');
            $stmt->execute([$planId]);
            $plan = $stmt->fetch();
            if (!$plan) throw new \Exception('پلن یافت نشد.');
            $amount = (int)$plan['price_toman'];
            $gb = (float)$plan['traffic_gb'];
            $days = (int)$plan['days'];
        } elseif ($type === 'custom') {
            $pricePerGb = (int)getSetting('price_per_gb', '50000');
            $minGb = (float)getSetting('min_custom_gb', '1');
            if (!is_finite($customGb) || $customGb > 1000) throw new \Exception('حداکثر ۱۰۰۰ گیگابایت.');
            if ($customGb < $minGb || $customGb <= 0) throw new \Exception("حداقل {$minGb} گیگابایت.");
            $amount = (int)($customGb * $pricePerGb);
            $gb = $customGb;
            $days = 30;
        } else {
            throw new \Exception('نوع سفارش نامعتبر.');
        }

        $stmt = $db->prepare('INSERT INTO ng_orders (user_id, plan_id, type, amount_toman, traffic_gb, days) VALUES (?, ?, ?, ?, ?, ?)');
        $stmt->execute([$userId, $planId, $type, $amount, $gb, $days]);
        $orderId = (int)$db->lastInsertId();

        logAction($userId, 'order_created', "order={$orderId} type={$type} amount={$amount}");
        return ['order_id' => $orderId, 'amount' => $amount, 'gb' => $gb, 'days' => $days];
    }

    public static function submitReceipt(int $orderId, int $userId, string $receiptUrl): bool {
        $receiptUrl = substr(strip_tags($receiptUrl), 0, 500);
        $stmt = getDb()->prepare('UPDATE ng_orders SET receipt_image = ? WHERE id = ? AND user_id = ? AND status = ?');
        $stmt->execute([$receiptUrl, $orderId, $userId, 'pending']);
        return $stmt->rowCount() > 0;
    }

    public static function approveOrder(int $orderId, ?string $note = null): array {
        $db = getDb();
        $db->beginTransaction();
        try {
            // قفل ردیف: قبلاً SELECT بیرون از تراکنش بود و دو تأیید همزمان حجم را دوبار اضافه می‌کرد
            $stmt = $db->prepare('SELECT * FROM ng_orders WHERE id = ? AND status = ? FOR UPDATE');
            $stmt->execute([$orderId, 'pending']);
            $order = $stmt->fetch();
            if (!$order) { $db->rollBack(); throw new \Exception('سفارش یافت نشد یا قبلاً پردازش شده.'); }
            $db->prepare('UPDATE ng_orders SET status = ?, admin_note = ? WHERE id = ? AND status = ?')
               ->execute(['approved', $note, $orderId, 'pending']);

            // افزودن حجم به کاربر
            $addBytes = (int)($order['traffic_gb'] * 1073741824);
            $db->prepare('UPDATE ng_users SET total_traffic = total_traffic + ?, balance_bytes = balance_bytes + ? WHERE id = ?')
               ->execute([$addBytes, $addBytes, $order['user_id']]);

            // اگر renew باشد، تاریخ انقضا تمدید شود
            if ($order['type'] === 'renew') {
                $days = (int)$order['days'];
                $db->prepare("UPDATE ng_users SET expire_at = DATE_ADD(COALESCE(expire_at, NOW()), INTERVAL ? DAY), status = 'active' WHERE id = ?")
                   ->execute([$days, $order['user_id']]);
            }

            $db->commit();
            logAction(null, 'order_approved', "order={$orderId} user={$order['user_id']} gb={$order['traffic_gb']}");
            return ['success' => true, 'user_id' => $order['user_id'], 'gb' => $order['traffic_gb']];
        } catch (\Throwable $e) {
            if ($db->inTransaction()) $db->rollBack();
            throw $e;
        }
    }

    public static function rejectOrder(int $orderId, string $reason = ''): bool {
        $stmt = getDb()->prepare('UPDATE ng_orders SET status = ?, admin_note = ? WHERE id = ? AND status = ?');
        $stmt->execute(['rejected', $reason, $orderId, 'pending']);
        logAction(null, 'order_rejected', "order={$orderId} reason={$reason}");
        return $stmt->rowCount() > 0;
    }

    public static function getPendingOrders(): array {
        $stmt = getDb()->prepare('
            SELECT o.*, u.serial_key, u.username, u.bale_user_id 
            FROM ng_orders o 
            LEFT JOIN ng_users u ON o.user_id = u.id 
            WHERE o.status = ? 
            ORDER BY o.created_at ASC
        ');
        $stmt->execute(['pending']);
        return $stmt->fetchAll();
    }

    public static function getUserOrders(int $userId, int $limit = 10): array {
        $limit = max(1, min(100, (int)$limit));
        $stmt = getDb()->prepare('SELECT * FROM ng_orders WHERE user_id = ? ORDER BY created_at DESC LIMIT ' . $limit);
        $stmt->execute([$userId]);
        return $stmt->fetchAll();
    }

    public static function fmtToman(int $amount): string {
        return number_format($amount) . ' تومان';
    }
}