<?php
/**
 * services/SupportService.php — تیکت پشتیبانی و گزارش خطای برنامه
 *
 * هر تیکت یا گزارش خطا در جدول ng_tickets ذخیره می‌شود؛ پاسخ مدیران
 * در ستون replies (JSON) نگه داشته می‌شود و کاربر در برنامه می‌بیند.
 */
require_once __DIR__ . '/../config.php';

class SupportService
{
    const MAX_MESSAGE = 4000;
    const MAX_REPLY = 2000;

    public static function schema(): void
    {
        static $done = false;
        if ($done) return;
        $done = true;
        try {
            getDb()->exec("CREATE TABLE IF NOT EXISTS ng_tickets (
                id INT AUTO_INCREMENT PRIMARY KEY,
                user_id INT NULL,
                phone VARCHAR(20) NULL,
                serial_key VARCHAR(64) NULL,
                machine_id VARCHAR(64) NULL,
                kind VARCHAR(16) NOT NULL DEFAULT 'support',
                subject VARCHAR(190) NOT NULL DEFAULT '',
                message TEXT NULL,
                meta TEXT NULL,
                replies TEXT NULL,
                status VARCHAR(16) NOT NULL DEFAULT 'open',
                unread_user TINYINT NOT NULL DEFAULT 0,
                created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                updated_at DATETIME NULL,
                KEY idx_user (user_id),
                KEY idx_phone (phone),
                KEY idx_status (status)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");
        } catch (Throwable $e) {}
    }

    /** شمارهٔ موبایل ایران را یکسان می‌کند؛ نامعتبر → '' */
    public static function phone($raw): string
    {
        $d = preg_replace('/\D+/', '', (string)$raw);
        if (strlen($d) === 10 && $d[0] === '9') $d = '0' . $d;
        if (strlen($d) === 12 && substr($d, 0, 2) === '98') $d = '0' . substr($d, 2);
        return preg_match('/^09\d{9}$/', $d) ? $d : '';
    }

    public static function replies(array $row): array
    {
        $out = array();
        if (!empty($row['replies'])) {
            $j = json_decode((string)$row['replies'], true);
            if (is_array($j)) {
                foreach ($j as $r) {
                    if (!is_array($r) || !isset($r['text'])) continue;
                    $out[] = array(
                        'text' => (string)$r['text'],
                        'admin' => !empty($r['admin']),
                        'at' => (int)($r['at'] ?? 0),
                    );
                }
            }
        }
        return $out;
    }

    public static function addReply(int $id, string $text, bool $admin): bool
    {
        self::schema();
        $st = getDb()->prepare('SELECT * FROM ng_tickets WHERE id = ? LIMIT 1');
        $st->execute(array($id));
        $row = $st->fetch();
        if (!$row) return false;
        $list = self::replies($row);
        $list[] = array('text' => mb_substr($text, 0, self::MAX_REPLY), 'admin' => $admin, 'at' => time());
        $sql = $admin
            ? 'UPDATE ng_tickets SET replies = ?, status = ?, unread_user = 1, updated_at = NOW() WHERE id = ?'
            : 'UPDATE ng_tickets SET replies = ?, status = ?, updated_at = NOW() WHERE id = ?';
        $status = $admin ? (($row['status'] ?? 'open') === 'closed' ? 'open' : $row['status']) : 'open';
        getDb()->prepare($sql)->execute(array(
            json_encode($list, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES),
            $status,
            $id
        ));
        return true;
    }

    public static function create(array $data): int
    {
        self::schema();
        $db = getDb();
        $st = $db->prepare('INSERT INTO ng_tickets (user_id, phone, serial_key, machine_id, kind, subject, message, meta, status)
            VALUES (?,?,?,?,?,?,?,?,?)');
        $st->execute(array(
            !empty($data['user_id']) ? (int)$data['user_id'] : null,
            (string)($data['phone'] ?? ''),
            (string)($data['serial_key'] ?? ''),
            (string)($data['machine_id'] ?? ''),
            in_array($data['kind'] ?? '', array('support', 'error'), true) ? $data['kind'] : 'support',
            mb_substr((string)($data['subject'] ?? ''), 0, 190),
            mb_substr((string)($data['message'] ?? ''), 0, self::MAX_MESSAGE),
            is_string($data['meta'] ?? null) ? mb_substr($data['meta'], 0, 8000) : '',
            'open'
        ));
        return (int)$db->lastInsertId();
    }

    /** اطلاع به مدیران در بله */
    public static function notifyAdmins(array $ticket): bool
    {
        $ids = trim((string)getSetting('admin_bale_ids', ''));
        if ($ids === '') return false;
        try {
            require_once __DIR__ . '/BaleBotService.php';
            $kind = ($ticket['kind'] ?? '') === 'error' ? '🐞 گزارش خطا' : '💬 تیکت پشتیبانی';
            $txt = $kind . " #" . (int)$ticket['id'] . "\n"
                . "━━━━━━━━━━━━━━━━━━\n"
                . ($ticket['serial_key'] ? "🔑 <code>" . htmlspecialchars((string)$ticket['serial_key']) . "</code>\n" : '')
                . ($ticket['phone'] ? "📱 " . htmlspecialchars((string)$ticket['phone']) . "\n" : '')
                . ($ticket['subject'] ? "📝 " . htmlspecialchars((string)$ticket['subject']) . "\n" : '')
                . "━━━━━━━━━━━━━━━━━━\n"
                . htmlspecialchars(mb_substr((string)$ticket['message'], 0, 1200)) . "\n"
                . "━━━━━━━━━━━━━━━━━━\n"
                . "پاسخ از پنل ← «پشتیبانی»";
            return BaleBotService::notifyAdminsText($txt);
        } catch (Throwable $e) {
            return false;
        }
    }

    /** ارسال پاسخ مدیر به کاربر در بله (اگر کاربر ربات را استارت کرده باشد) */
    public static function notifyUser(array $ticket, string $text): bool
    {
        $chat = '';
        if (!empty($ticket['user_id'])) {
            try {
                $st = getDb()->prepare('SELECT bale_user_id FROM ng_users WHERE id = ? LIMIT 1');
                $st->execute(array((int)$ticket['user_id']));
                $chat = trim((string)$st->fetchColumn());
            } catch (Throwable $e) {}
        }
        if ($chat === '') return false;
        try {
            require_once __DIR__ . '/BaleBotService.php';
            return BaleBotService::sendToBaleUser($chat, "📩 پاسخ پشتیبانی NetGozar\n\n" . $text);
        } catch (Throwable $e) {
            return false;
        }
    }
}
