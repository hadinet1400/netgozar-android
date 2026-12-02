<?php
/**
 * routes/support.php — تیکت پشتیبانی و گزارش خطای برنامه
 *
 * اکشن‌ها:
 *   POST ?action=create  {machine_id, serial?, phone?, kind, subject, message, meta}
 *   POST ?action=reply   {machine_id, ticket_id, message}
 *   GET|POST ?action=list {machine_id, serial?, phone?}
 *
 * امنیت: هر تیکت فقط با شناسهٔ دستگاه یا شمارهٔ موبایل همان کاربر
 * خوانده می‌شود؛ سقف درخواست هم برای IP و هم برای شماره اعمال می‌شود.
 */
error_reporting(E_ALL);
ini_set('display_errors', '0');
ob_start();

register_shutdown_function(function () {
    $e = error_get_last();
    if ($e && in_array($e['type'], array(E_ERROR, E_PARSE, E_CORE_ERROR, E_COMPILE_ERROR), true)) {
        while (ob_get_level() > 0) ob_end_clean();
        if (!headers_sent()) {
            http_response_code(200);
            header('Content-Type: application/json; charset=utf-8');
        }
        @error_log('support fatal: ' . $e['message']);
        echo json_encode(array('ok' => false, 'error' => 'خطای موقت سرور'), JSON_UNESCAPED_UNICODE);
    }
});

try {
    require_once __DIR__ . '/../config.php';
    require_once __DIR__ . '/ratelimit.php';
    require_once __DIR__ . '/../services/SupportService.php';
} catch (Throwable $e) {
    while (ob_get_level() > 0) ob_end_clean();
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode(array('ok' => false, 'error' => 'پیکربندی سرور کامل نیست'), JSON_UNESCAPED_UNICODE);
    exit;
}

function spOut(array $d, int $code = 200): void
{
    while (ob_get_level() > 0) ob_end_clean();
    if (!headers_sent()) {
        http_response_code($code);
        header('Content-Type: application/json; charset=utf-8');
        header('Cache-Control: no-store');
        header('X-Content-Type-Options: nosniff');
        header('Access-Control-Allow-Origin: *');
    }
    echo json_encode($d, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function spBody(): array
{
    $raw = file_get_contents('php://input');
    $j = ($raw !== '' && $raw !== false) ? json_decode($raw, true) : null;
    return is_array($j) ? $j : (is_array($_POST) ? $_POST : array());
}

function spUser(array $in)
{
    $serial = strtoupper(trim((string)($in['serial'] ?? '')));
    $machine = trim((string)($in['machine_id'] ?? ''));
    $phone = SupportService::phone($in['phone'] ?? '');
    if (!preg_match('/^[a-f0-9]{16,64}$/i', $machine)) {
        spOut(array('ok' => false, 'error' => 'درخواست نامعتبر است.'), 400);
    }
    $u = null;
    if (preg_match('/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/', $serial)) {
        $st = getDb()->prepare('SELECT * FROM ng_users WHERE serial_key = ? LIMIT 1');
        $st->execute(array($serial));
        $u = $st->fetch() ?: null;
    }
    if (!$u && $phone !== '') {
        $st = getDb()->prepare('SELECT * FROM ng_users WHERE phone = ? ORDER BY id ASC LIMIT 1');
        $st->execute(array($phone));
        $u = $st->fetch() ?: null;
    }
    return array($u, $machine, $phone);
}

$action = (string)($_GET['action'] ?? '');
$in = spBody();

try {
    if ($action === 'create') {
        ngRateLimit('sp-ip:' . ngClientIp(), 10, 600);
        $machine = trim((string)($in['machine_id'] ?? ''));
        if (!preg_match('/^[a-f0-9]{16,64}$/i', $machine)) {
            spOut(array('ok' => false, 'error' => 'درخواست نامعتبر است.'), 400);
        }
        ngRateLimit('sp-m:' . $machine, 5, 1800);
        list($u, $machine, $phone) = spUser($in);

        $kind = (string)($in['kind'] ?? 'support');
        if (!in_array($kind, array('support', 'error'), true)) $kind = 'support';
        $subject = trim((string)($in['subject'] ?? ''));
        $message = trim((string)($in['message'] ?? ''));
        if ($message === '' && $kind === 'error') $message = 'گزارش خودکار خطا';
        if (mb_strlen($message) < 3) {
            spOut(array('ok' => false, 'error' => 'متن پیام خیلی کوتاه است.'), 400);
        }
        if ($u && !empty($u['status']) && $u['status'] === 'banned') {
            spOut(array('ok' => false, 'error' => 'این حساب مسدود است.'), 403);
        }
        $meta = $in['meta'] ?? '';
        if (is_array($meta)) $meta = json_encode($meta, JSON_UNESCAPED_UNICODE);

        $id = SupportService::create(array(
            'user_id' => $u ? (int)$u['id'] : 0,
            'phone' => $u ? (string)($u['phone'] ?? '') : $phone,
            'serial_key' => $u ? (string)$u['serial_key'] : '',
            'machine_id' => $machine,
            'kind' => $kind,
            'subject' => $subject,
            'message' => $message,
            'meta' => (string)$meta,
        ));
        if ($id <= 0) spOut(array('ok' => false, 'error' => 'ثبت تیکت ناموفق بود؛ دوباره تلاش کنید.'), 500);

        $notified = false;
        try {
            $st = getDb()->prepare('SELECT * FROM ng_tickets WHERE id = ?');
            $st->execute(array($id));
            $ticket = $st->fetch();
            if ($ticket) $notified = SupportService::notifyAdmins($ticket);
        } catch (Throwable $e) {}

        spOut(array('ok' => true, 'ticket_id' => $id, 'notified' => $notified,
            'message' => 'پیام شما ثبت شد؛ پاسخ از همین صفحه دیده می‌شود.'));
    }

    if ($action === 'reply') {
        ngRateLimit('sp-r-ip:' . ngClientIp(), 20, 600);
        $machine = trim((string)($in['machine_id'] ?? ''));
        $id = (int)($in['ticket_id'] ?? 0);
        $text = trim((string)($in['message'] ?? ''));
        if ($id <= 0 || mb_strlen($text) < 2) {
            spOut(array('ok' => false, 'error' => 'پیام یا تیکت نامعتبر است.'), 400);
        }
        if (!preg_match('/^[a-f0-9]{16,64}$/i', $machine)) {
            spOut(array('ok' => false, 'error' => 'درخواست نامعتبر است.'), 400);
        }
        $st = getDb()->prepare('SELECT * FROM ng_tickets WHERE id = ? LIMIT 1');
        $st->execute(array($id));
        $t = $st->fetch();
        if (!$t) spOut(array('ok' => false, 'error' => 'تیکت پیدا نشد.'), 404);
        // فقط همان دستگاهی که تیکت را باز کرده
        if (!hash_equals((string)$t['machine_id'], $machine)) {
            spOut(array('ok' => false, 'error' => 'این تیکت مال شما نیست.'), 403);
        }
        SupportService::addReply($id, $text, false);
        try {
            require_once __DIR__ . '/../services/BaleBotService.php';
            BaleBotService::notifyAdminsText("💬 پاسخ کاربر روی تیکت #" . $id . "\n\n" . htmlspecialchars(mb_substr($text, 0, 800)));
        } catch (Throwable $e) {}
        spOut(array('ok' => true));
    }

    if ($action === 'list') {
        ngRateLimit('sp-l-ip:' . ngClientIp(), 60, 60);
        list($u, $machine, $phone) = spUser($in);
        SupportService::schema();
        $rows = array();
        if ($u) {
            $st = getDb()->prepare('SELECT * FROM ng_tickets WHERE user_id = ? AND machine_id = ? ORDER BY id DESC LIMIT 30');
            $st->execute(array((int)$u['id'], $machine));
            $rows = $st->fetchAll();
        } elseif ($phone !== '') {
            $st = getDb()->prepare('SELECT * FROM ng_tickets WHERE phone = ? AND machine_id = ? ORDER BY id DESC LIMIT 30');
            $st->execute(array($phone, $machine));
            $rows = $st->fetchAll();
        } else {
            $st = getDb()->prepare('SELECT * FROM ng_tickets WHERE machine_id = ? ORDER BY id DESC LIMIT 30');
            $st->execute(array($machine));
            $rows = $st->fetchAll();
        }
        $out = array();
        foreach ($rows as $r) {
            $out[] = array(
                'id' => (int)$r['id'],
                'kind' => (string)$r['kind'],
                'subject' => (string)$r['subject'],
                'message' => (string)$r['message'],
                'status' => (string)$r['status'],
                'unread' => (int)$r['unread_user'] === 1,
                'created_at' => (string)$r['created_at'],
                'replies' => SupportService::replies($r),
            );
        }
        // خوانده‌شدن اعلان‌ها
        if ($out) {
            try {
                $ids = array_map(function ($r) { return (int)$r['id']; }, $rows);
                $ph = implode(',', array_fill(0, count($ids), '?'));
                getDb()->prepare("UPDATE ng_tickets SET unread_user = 0 WHERE id IN ($ph)")->execute($ids);
            } catch (Throwable $e) {}
        }
        spOut(array('ok' => true, 'tickets' => $out));
    }

    spOut(array('ok' => false, 'error' => 'اکشن نامعتبر'), 400);
} catch (Throwable $e) {
    @error_log('support error: ' . $e->getMessage());
    spOut(array('ok' => false, 'error' => 'خطای موقت سرور؛ کمی بعد دوباره تلاش کنید.'), 500);
}
