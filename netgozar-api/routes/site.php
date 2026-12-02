<?php
/**
 * routes/site.php — API عمومی سایت (بدون نیاز به ورود مدیر)
 *
 * چرا لازم است؟ صفحهٔ اصلی سایت از مرورگر به `ng_plans` و تنظیمات پرداخت
 * دسترسی ندارد. اینجا فقط داده‌های عمومی خوانده می‌شود و ثبت سفارش از سایت
 * با همان منطق و همان جدول سفارش‌های ربات انجام می‌گیرد.
 *
 * اکشن‌ها:
 *   GET  ?action=catalog                 → پلن‌ها، نرخ هر گیگ، کارت، ربات، آمارهای قابل نمایش
 *   POST ?action=order  {plan_id|gb, serial, name}
 *   GET  ?action=order-status&code=...   → وضعیت سفارش با کد پیگیری
 *
 * امنیت: فقط خواندن دادهٔ عمومی + ثبت سفارش. هیچ دادهٔ خصوصی یا مدیریتی نیست.
 */
error_reporting(E_ALL);
ini_set('display_errors', '0');
ob_start();

require_once __DIR__ . '/../config.php';
require_once __DIR__ . '/ratelimit.php';

$action = (string)(isset($_GET['action']) ? $_GET['action'] : '');

function siteOut($d, $code = 200)
{
    while (ob_get_level() > 0) ob_end_clean();
    http_response_code($code);
    header('Content-Type: application/json; charset=utf-8');
    header('Cache-Control: no-store');
    header('X-Content-Type-Options: nosniff');
    echo json_encode($d, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function siteBody()
{
    $raw = file_get_contents('php://input');
    $j = ($raw !== '' && $raw !== false) ? json_decode($raw, true) : null;
    return is_array($j) ? $j : (is_array($_POST) ? $_POST : array());
}

/**
 * پلن‌های قابل نمایش و خرید — یک منبع مشترک با ربات و اپ.
 * اگر مدیر در پنل «ارسال به اپ» زده باشد (app_plans_override) همان استفاده می‌شود،
 * وگرنه جدول ng_plans. این‌طوری قیمت سایت، اپ و ربات یکی می‌ماند.
 */
function sitePlans()
{
    static $cache = null;
    if ($cache !== null) return $cache;
    $out = array();
    $raw = trim((string)getSetting('app_plans_override', ''));
    if ($raw !== '' && $raw !== '[]') {
        $j = json_decode($raw, true);
        if (is_array($j)) {
            foreach ($j as $p) {
                if (!is_array($p) || empty($p['id'])) continue;
                $out[] = array(
                    'id'          => (int)$p['id'],
                    'name'        => (string)($p['name'] ?? 'پلن'),
                    'traffic_gb'  => (float)($p['traffic_gb'] ?? 0),
                    'days'        => (int)($p['days'] ?? 30),
                    'price_toman' => (int)($p['price_toman'] ?? 0),
                    'sort_order'  => (int)($p['sort_order'] ?? 0),
                );
            }
        }
    }
    if (!$out) {
        try {
            foreach (getDb()->query('SELECT * FROM ng_plans WHERE enabled = 1 ORDER BY sort_order ASC, id ASC')->fetchAll() as $r) {
                $out[] = array(
                    'id'          => (int)$r['id'],
                    'name'        => (string)$r['name'],
                    'traffic_gb'  => (float)$r['traffic_gb'],
                    'days'        => (int)$r['days'],
                    'price_toman' => (int)$r['price_toman'],
                    'sort_order'  => (int)$r['sort_order'],
                );
            }
        } catch (Throwable $e) {}
    }
    return $cache = $out;
}

/* ==================== کاتالوگ ==================== */
function siteCatalog()
{
    $db = getDb();
    $plans = array();
    foreach (sitePlans() as $r) {
        $gb = (float)$r['traffic_gb'];
        $price = (int)$r['price_toman'];
        $plans[] = array(
            'id'          => (int)$r['id'],
            'name'        => (string)$r['name'],
            'traffic_gb'  => $gb,
            'days'        => (int)$r['days'],
            'price_toman' => $price,
            'per_gb'      => $gb > 0 ? (int)round($price / $gb) : 0,
            'sort_order'  => (int)$r['sort_order'],
        );
    }

    // آمار قابل نمایش (فقط عدد کلی، نه دادهٔ کاربر)
    $stats = array('servers' => 0, 'countries' => 0);
    try {
        $stats['servers'] = (int)$db->query('SELECT COUNT(*) FROM ng_servers WHERE enabled = 1')->fetchColumn();
        $stats['countries'] = (int)$db->query("SELECT COUNT(DISTINCT country) FROM ng_servers WHERE enabled = 1 AND country <> ''")->fetchColumn();
    } catch (Throwable $e) {}

    $planCount = 0;
    try { $planCount = (int)$db->query('SELECT COUNT(*) FROM ng_users')->fetchColumn(); } catch (Throwable $e) {}

    /* اعلان‌های فعال — همین داده در app-config هم ارائه می‌شود */
    $notices = array();
    try {
        $now = time();
        $st = $db->prepare("SELECT * FROM ng_notices WHERE active=1 AND (starts_at IS NULL OR starts_at<=?) AND (expires_at IS NULL OR expires_at>?) ORDER BY pinned DESC, created_at DESC LIMIT 30");
        $st->execute(array($now, $now));
        foreach ($st->fetchAll() as $r) {
            $pl = array();
            if (!empty($r['payload'])) { $j = json_decode((string)$r['payload'], true); if (is_array($j)) $pl = $j; }
            $notices[] = array(
                'id' => (int)$r['id'], 'kind' => (string)$r['kind'], 'severity' => (string)$r['severity'],
                'title' => array('fa' => (string)$r['title_fa'], 'en' => (string)$r['title_en']),
                'body' => array('fa' => (string)$r['body_fa'], 'en' => (string)$r['body_en']),
                'media' => $r['media_url'] !== '' ? array('kind' => $r['media_kind'] ?: 'image', 'url' => (string)$r['media_url'], 'sha256' => (string)$r['media_sha256']) : null,
                'payload' => $pl, 'audience' => (string)$r['audience'], 'pinned' => (int)$r['pinned'] === 1,
                'startsAt' => $r['starts_at'] !== null ? (int)$r['starts_at'] : null,
                'expiresAt' => $r['expires_at'] !== null ? (int)$r['expires_at'] : null,
                'createdAt' => (int)$r['created_at']
            );
        }
    } catch (Throwable $e) {}

    // اعلان «دستگاه خاص» فقط برای همان دستگاه
    $devIds = array();
    foreach (array('_m', '_s', '_i', 'machine', 'serial', 'install') as $k) {
        $v = trim((string)(isset($_GET[$k]) ? $_GET[$k] : ''));
        if ($v !== '') $devIds[] = strtolower($v);
    }
    $notices = array_values(array_filter($notices, function ($n) use ($devIds) {
        if ((string)$n['audience'] !== 'device') return true;
        $t = strtolower(trim((string)(isset($n['payload']['target']) ? $n['payload']['target'] : '')));
        return $t !== '' && in_array($t, $devIds, true);
    }));

    return array(
        'ok'      => true,
        'notices' => $notices,
        'plans'   => $plans,
        'payment' => array(
            'card'        => (string)getSetting('card_number', ''),
            'holder'      => (string)getSetting('card_holder', ''),
            'price_per_gb'=> (int)getSetting('price_per_gb', '0'),
            'min_custom_gb' => (float)getSetting('min_custom_gb', '1'),
            'note'        => (string)getSetting('payment_note', 'پس از کارت‌به‌کارت، رسید را در ربات بفرستید.'),
        ),
        'bot'     => array(
            'username' => (string)getSetting('bot_username', ''),
            'link'     => 'https://ble.ir/' . ltrim((string)getSetting('bot_username', ''), '@'),
        ),
        'support' => array(
            'telegram' => (string)getSetting('support_telegram', ''),
            'email'    => (string)getSetting('support_email', ''),
            'site'     => (string)getSetting('site_url', ''),
        ),
        'app'     => array(
            'version'  => (string)getSetting('app_version', ''),
            'url'      => (string)getSetting('app_download_url', ''),
            'sha256'   => (string)getSetting('app_download_sha256', ''),
            'notes'    => (string)getSetting('app_release_notes', ''),
        ),
        'stats'   => $stats,
        'users'   => $planCount,
        'serverTime' => time(),
    );
}

/* ==================== اسکیما ==================== */
function siteEnsureSchema()
{
    static $done = false;
    if ($done) return;
    $done = true;
    try {
        $db = getDb();
        if (!ReceiptColumnExists($db, 'site_code')) {
            $db->exec("ALTER TABLE ng_orders ADD COLUMN `site_code` VARCHAR(16) NULL");
            try { $db->exec("ALTER TABLE ng_orders ADD INDEX `idx_site_code` (`site_code`)"); } catch (Throwable $e) {}
        }
        if (!ReceiptColumnExists($db, 'receipt_path')) {
            $db->exec("ALTER TABLE ng_orders ADD COLUMN `receipt_path` VARCHAR(255) NULL");
        }
        if (!ReceiptColumnExists($db, 'receipt_note')) {
            $db->exec("ALTER TABLE ng_orders ADD COLUMN `receipt_note` VARCHAR(255) NULL");
        }
        if (!ReceiptColumnExists($db, 'phone')) {
            $db->exec("ALTER TABLE ng_orders ADD COLUMN `phone` VARCHAR(20) NULL");
        }
        try {
            $c = $db->prepare('SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?');
            $c->execute(array('ng_users', 'phone'));
            if ((int)$c->fetchColumn() === 0) {
                $db->exec("ALTER TABLE ng_users ADD COLUMN `phone` VARCHAR(20) NULL");
                try { $db->exec("ALTER TABLE ng_users ADD INDEX `idx_phone` (`phone`)"); } catch (Throwable $e) {}
            }
        } catch (Throwable $e) {}
    } catch (Throwable $e) {}
}

/* شمارهٔ موبایل ایرانی: تبدیل ارقام فارسی/عربی و نرمال‌سازی */
function sitePhone($raw)
{
    $map = array('۰'=>'0','۱'=>'1','۲'=>'2','۳'=>'3','۴'=>'4','۵'=>'5','۶'=>'6','۷'=>'7','۸'=>'8','۹'=>'9',
                 '٠'=>'0','١'=>'1','٢'=>'2','٣'=>'3','٤'=>'4','٥'=>'5','٦'=>'6','٧'=>'7','٨'=>'8','٩'=>'9');
    $p = strtr((string)$raw, $map);
    $p = preg_replace('/[^0-9]/', '', $p);
    if (strlen($p) === 10 && strpos($p, '9') === 0) $p = '0' . $p;      // 9123456789
    if (strlen($p) === 12 && strpos($p, '989') === 0) $p = '0' . substr($p, 2);  // 989123456789
    if (preg_match('/^09\d{9}$/', $p)) return $p;
    return '';
}

/* کد پیگیری: ۸ کاراکتر، فقط از شناسهٔ سفارش — پس همیشه قابل بازسازی است */
function siteCodeFor($orderId)
{
    return strtoupper(substr(hash('sha256', 'ng-site-order-' . (int)$orderId), 0, 8));
}

/* ==================== ثبت سفارش ==================== */
function siteOrder()
{
    ngRateLimit('site-order:' . ngClientIp(), 10, 300);

    $in = siteBody();
    $serial = strtoupper(trim((string)($in['serial'] ?? '')));
    $name   = trim((string)($in['name'] ?? ''));
    $planId = (int)($in['plan_id'] ?? 0);
    $gb     = (float)($in['gb'] ?? 0);
    $phone  = sitePhone($in['phone'] ?? '');

    if ($name !== '' && (mb_strlen($name) > 60 || preg_match('/[\r\n\t]/', $name))) {
        siteOut(array('ok' => false, 'error' => 'نام واردشده معتبر نیست.'), 400);
    }

    $db = getDb();

    /* ---- پیدا کردن کاربر ---- */
    $user = null;
    if ($serial !== '' && preg_match('/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/', $serial)) {
        $st = $db->prepare('SELECT * FROM ng_users WHERE serial_key = ?');
        $st->execute(array($serial));
        $user = $st->fetch() ?: null;
        if (!$user) siteOut(array('ok' => false, 'error' => 'سریال پیدا نشد. اگر سریال ندارید، اول از ربات سریال رایگان بگیرید.'), 404);
    }

    /* ---- مبلغ و حجم ---- */
    if ($planId > 0) {
        $plan = null;
        foreach (sitePlans() as $cand) if ((int)$cand['id'] === $planId) { $plan = $cand; break; }
        if (!$plan) siteOut(array('ok' => false, 'error' => 'این پلن دیگر موجود نیست.'), 404);
        $gb = (float)$plan['traffic_gb'];
        $days = (int)$plan['days'];
        $amount = (int)$plan['price_toman'];
        $type = 'buy';
    } else {
        $ppg = (int)getSetting('price_per_gb', '0');
        $minGb = (float)getSetting('min_custom_gb', '1');
        if ($ppg <= 0) siteOut(array('ok' => false, 'error' => 'فروش حجم دلخواه فعلاً فعال نیست.'), 400);
        if ($gb < $minGb || $gb > 1000) siteOut(array('ok' => false, 'error' => "حجم باید بین {$minGb} و ۱۰۰۰ گیگ باشد."), 400);
        $amount = (int)round($gb * $ppg);
        $days = 30;
        $type = 'custom';
    }

    if (!$user) {
        siteOut(array('ok' => false, 'error' => 'برای ثبت سفارش، سریال خود را وارد کنید یا از ربات خرید کنید.', 'code' => 'NO_SERIAL'), 400);
    }

    // وضعیت فعلی کاربر: آیا از قبل سرویس فعال دارد؟ سفارش در انتظار دارد؟
    $hasActivePlan = false;
    $pendingCount = 0;
    try {
        $q1 = $db->prepare("SELECT COUNT(*) FROM ng_user_servers WHERE user_id = ? AND state = 'active'");
        $q1->execute(array((int)$user['id']));
        $hasActivePlan = ((int)$q1->fetchColumn() > 0);
    } catch (Throwable $e) {
        $hasActivePlan = ((int)($user['total_traffic'] ?? 0) > 0);
    }
    try {
        $q2 = $db->prepare("SELECT COUNT(*) FROM ng_orders WHERE user_id = ? AND status = 'pending'");
        $q2->execute(array((int)$user['id']));
        $pendingCount = (int)$q2->fetchColumn();
    } catch (Throwable $e) {}

    /* ---- ثبت سفارش ---- */
    $st = $db->prepare('INSERT INTO ng_orders (user_id, plan_id, type, amount_toman, traffic_gb, days) VALUES (?,?,?,?,?,?)');
    $st->execute(array((int)$user['id'], $planId > 0 ? $planId : null, $type, $amount, $gb, $days));

    // شناسه را همان لحظه بگیر؛ قبل از هر UPDATE دیگر
    $orderId = (int)$db->lastInsertId();
    if ($orderId <= 0) siteOut(array('ok' => false, 'error' => 'ثبت سفارش ناموفق بود؛ دوباره تلاش کنید.'), 500);

    if ($phone !== '') {
        try { $db->prepare('UPDATE ng_orders SET phone = ? WHERE id = ?')->execute(array($phone, $orderId)); }
        catch (Throwable $e) {
            try { $db->exec("ALTER TABLE ng_orders ADD COLUMN `phone` VARCHAR(20) NULL");
                  $db->prepare('UPDATE ng_orders SET phone = ? WHERE id = ?')->execute(array($phone, $orderId)); } catch (Throwable $e2) {}
        }
    }

    // کد پیگیری قطعی و مستقل از ستون‌های دیتابیس: فقط از شناسهٔ سفارش ساخته می‌شود
    siteEnsureSchema();
    $code = siteCodeFor($orderId);
    // ذخیرهٔ کد پیگیری در خود سفارش تا در پنل دیده شود (مستقل از وجود ستون)
    try {
        $db->prepare('UPDATE ng_orders SET site_code = ? WHERE id = ?')->execute(array($code, $orderId));
    } catch (Throwable $e) {
        try {
            $db->exec("ALTER TABLE ng_orders ADD COLUMN `site_code` VARCHAR(16) NULL");
            $db->prepare('UPDATE ng_orders SET site_code = ? WHERE id = ?')->execute(array($code, $orderId));
        } catch (Throwable $e2) {}
    }
    if ($name !== '') {
        try { $db->prepare('UPDATE ng_users SET username = ? WHERE id = ? AND (username IS NULL OR username = ?)')->execute(array($name, (int)$user['id'], '')); } catch (Throwable $e) {}
    }

    logAction((int)$user['id'], 'order_created_site', "order={$orderId} amount={$amount}");
    ngCacheFlushPublic();

    siteOut(array(
        'ok'        => true,
        'order_id'  => $orderId,
        'code'      => $code,
        'phone'     => $phone,
        'has_plan'  => $hasActivePlan ? 1 : 0,
        'pending_count' => $pendingCount,
        'amount'    => $amount,
        'gb'        => $gb,
        'days'      => $days,
        'type'      => $type,
        'card'      => (string)getSetting('card_number', ''),
        'holder'    => (string)getSetting('card_holder', ''),
        'bot_link'  => 'https://ble.ir/' . ltrim((string)getSetting('bot_username', ''), '@'),
        'message'   => 'سفارش ثبت شد. مبلغ را کارت‌به‌کارت کنید و عکس رسید را در ربات بفرستید.',
    ));
}

function ReceiptColumnExists($db, $col)
{
    try {
        $s = $db->prepare('SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?');
        $s->execute(array('ng_orders', $col));
        return ((int)$s->fetchColumn() > 0);
    } catch (Throwable $e) { return false; }
}

function ngCacheFlushPublic()
{
    try {
        $dir = __DIR__ . '/../cache';
        foreach (glob($dir . '/*.json') ?: array() as $f) @unlink($f);
    } catch (Throwable $e) {}
}

/* ==================== وضعیت سفارش ==================== */
/* خروجی یکسان وضعیت سفارش */
function siteOrderPayload($o)
{
    // آیا رسید (از ربات یا سایت) برای این سفارش ثبت شده است؟
    $hasReceipt = false;
    if (!empty($o['receipt_image']) || !empty($o['receipt_path'])) {
        $hasReceipt = true;
    } else {
        try {
            require_once __DIR__ . '/../services/ReceiptService.php';
            $hasReceipt = ReceiptService::localFile($o) !== '';
        } catch (Throwable $e) {}
    }
    return array(
        'has_receipt' => $hasReceipt,
        'id' => (int)$o['id'],
        'status' => (string)$o['status'],
        'status_fa' => $o['status'] === 'pending' ? 'در انتظار بررسی' : ($o['status'] === 'approved' ? 'تأیید شده' : 'رد شده'),
        'gb' => (float)$o['traffic_gb'],
        'days' => (int)$o['days'],
        'amount' => (int)$o['amount_toman'],
        'note' => (string)($o['admin_note'] ?? ''),
        'created_at' => (string)$o['created_at'],
        'code' => strtoupper(substr(hash('sha256', 'ng-site-order-' . (int)$o['id']), 0, 8)),
    );
}

function siteOrderStatus()
{
    siteEnsureSchema();   // ستون‌های receipt_path/phone/site_code را قبل از کوئری تضمین می‌کند
    $codeRaw  = trim((string)(isset($_GET['code']) ? $_GET['code'] : ''));
    $phoneIn  = sitePhone(isset($_GET['phone']) ? $_GET['phone'] : '');
    $serialIn = strtoupper(trim((string)(isset($_GET['serial']) ? $_GET['serial'] : '')));
    $code = strtoupper($codeRaw);
    if ($code === '' && $phoneIn === '' && $serialIn === '') {
        siteOut(array('ok' => false, 'error' => 'کد پیگیری، شماره موبایل یا سریال لازم است.'), 400);
    }
    ngRateLimit('site-status:' . ngClientIp(), 30, 60);

    // پیگیری با سریال: آخرین سفارش همان کاربر
    if ($serialIn !== '' && $code === '' && $phoneIn === '') {
        if (!preg_match('/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/', $serialIn)) {
            siteOut(array('ok' => false, 'error' => 'سریال معتبر نیست.'), 400);
        }
        $dbs = getDb();
        $q = $dbs->prepare("SELECT o.id, o.status, o.traffic_gb, o.days, o.amount_toman, o.created_at, o.admin_note, o.receipt_image, o.receipt_path
                            FROM ng_orders o JOIN ng_users u ON u.id = o.user_id
                            WHERE u.serial_key = ? ORDER BY o.id DESC LIMIT 1");
        $q->execute(array($serialIn));
        $found = $q->fetch() ?: null;
        if (!$found) siteOut(array('ok' => false, 'error' => 'برای این سریال سفارشی ثبت نشده است.'), 404);
        $code = strtoupper(substr(hash('sha256', 'ng-site-order-' . (int)$found['id']), 0, 8));
    }

    // پیگیری با شماره موبایل: آخرین سفارش همان شماره
    if ($phoneIn !== '' && $code === '') {
        $dbp = getDb();
        $found = null;
        try {
            $q = $dbp->prepare("SELECT id, status, traffic_gb, days, amount_toman, created_at, admin_note, receipt_image, receipt_path
                                FROM ng_orders WHERE phone = ? ORDER BY id DESC LIMIT 1");
            $q->execute(array($phoneIn));
            $found = $q->fetch() ?: null;
        } catch (Throwable $e) {
            try {
                $dbp->exec("ALTER TABLE ng_orders ADD COLUMN `phone` VARCHAR(20) NULL");
                $q = $dbp->prepare("SELECT id, status, traffic_gb, days, amount_toman, created_at, admin_note, receipt_image, receipt_path
                                    FROM ng_orders WHERE phone = ? ORDER BY id DESC LIMIT 1");
                $q->execute(array($phoneIn));
                $found = $q->fetch() ?: null;
            } catch (Throwable $e2) {}
        }
        if (!$found) {
            // اگر سفارشی با این شماره نبود، شاید شماره فقط روی سریال ثبت شده باشد
            try {
                $u = $dbp->prepare("SELECT u.id FROM ng_users u WHERE u.phone = ? LIMIT 1");
                $u->execute(array($phoneIn));
                $uid = (int)$u->fetchColumn();
                if ($uid > 0) {
                    $q2 = $dbp->prepare("SELECT id, status, traffic_gb, days, amount_toman, created_at, admin_note, receipt_image, receipt_path
                                         FROM ng_orders WHERE user_id = ? ORDER BY id DESC LIMIT 1");
                    $q2->execute(array($uid));
                    $found = $q2->fetch() ?: null;
                }
            } catch (Throwable $e) {}
        }
        if (!$found) siteOut(array('ok' => false, 'error' => 'سفارشی با این شماره ثبت نشده است.'), 404);
        $code = strtoupper(substr(hash('sha256', 'ng-site-order-' . (int)$found['id']), 0, 8));
        $order = $found;
    }
    if (!isset($order)) $order = null;

    $db = getDb();
    if ($code === '' || !preg_match('/^[A-Z0-9]{6,16}$/', $code)) {
        siteOut(array('ok' => false, 'error' => 'کد پیگیری معتبر نیست.'), 400);
    }
    // اگر با شماره یا سریال پیدا شد، همان را استفاده کن و دوباره نگرد
    if (is_array($order)) {
        siteOut(array('ok' => true, 'order' => siteOrderPayload($order)));
    }
    $orderIdIn = (int)(isset($_GET['order_id']) ? $_GET['order_id'] : 0);
    if ($orderIdIn > 0 && hash_equals(siteCodeFor($orderIdIn), $code)) {
        $st = $db->prepare('SELECT id, status, traffic_gb, days, amount_toman, created_at, admin_note, receipt_image, receipt_path FROM ng_orders WHERE id = ? LIMIT 1');
        $st->execute(array($orderIdIn));
        $order = $st->fetch() ?: null;
    }
    if (!$order && ReceiptColumnExists($db, 'site_code')) {
        $st = $db->prepare('SELECT id, status, traffic_gb, days, amount_toman, created_at, admin_note, receipt_image, receipt_path FROM ng_orders WHERE site_code = ? LIMIT 1');
        $st->execute(array($code));
        $order = $st->fetch() ?: null;
    }
    if (!$order) {
        // بازسازی با روش قدیمی
        foreach ($db->query("SELECT o.id, o.status, o.traffic_gb, o.days, o.amount_toman, o.created_at, o.admin_note, u.serial_key
                             FROM ng_orders o LEFT JOIN ng_users u ON u.id=o.user_id ORDER BY o.id DESC LIMIT 500")->fetchAll() as $cand) {
            $legacy = strtoupper(substr(hash('sha256', (int)$cand['id'] . '|' . (string)($cand['serial_key'] ?? '')), 0, 8));
            if (hash_equals($legacy, $code) || hash_equals(siteCodeFor((int)$cand['id']), $code)) { $order = $cand; break; }
        }
    }
    // خطای قبلی: $st همیشه null بود و ->fetch() خطای مرگبار می‌داد (همان «خطای سرور»)
    $o = $order;
    if (!$o) siteOut(array('ok' => false, 'error' => 'سفارش پیدا نشد.'), 404);

    siteOut(array('ok' => true, 'order' => siteOrderPayload($o)));
}

/* ==================== صدور سریال بدون ربات ==================== */
/**
 * کاربر بدون ربات می‌تواند سریال بگیرد. اگر سرور پنل‌دار تنظیم شده باشد،
 * تست رایگان واقعی هم صادر می‌شود (همان TrialService ربات).
 * محدودیت: هر IP چند سریال در بازهٔ مشخص، تا کسی سریال انبوه نسازد.
 */
function siteSerial()
{
    $in = siteBody();
    $name  = trim((string)($in['name'] ?? ''));
    $phone = sitePhone($in['phone'] ?? '');

    if ($name !== '' && (mb_strlen($name) > 60 || preg_match('/[\r\n\t]/', $name))) {
        siteOut(array('ok' => false, 'error' => 'نام واردشده معتبر نیست.'), 400);
    }

    // ── محدودیت‌ها ────────────────────────────────────────────────
    // ۱) هر شماره موبایل فقط یک سریال رایگان می‌گیرد (قانون اصلی)
    // ۲) هر IP در ۲۴ ساعت حداکثر ۲ سریال
    // ۳) اگر شماره نداده باشد، فقط یک سریال بر اساس اثر انگشت مرورگر
    if ($phone === '') {
        siteOut(array(
            'ok' => false,
            'error' => 'برای دریافت سریال رایگان، شماره موبایل خود را وارد کنید.',
            'code' => 'PHONE_REQUIRED',
        ), 400);
    }

    $db = getDb();
    siteEnsureSchema();

    // اگر این شماره قبلاً سریال گرفته، همان را برگردان (سریال دوباره ساخته نمی‌شود)
    $existing = null;
    try {
        $st = $db->prepare('SELECT serial_key FROM ng_users WHERE phone = ? ORDER BY id ASC LIMIT 1');
        $st->execute(array($phone));
        $row = $st->fetch();
        if ($row) $existing = (string)$row['serial_key'];
    } catch (Throwable $e) {
        // ستون phone هنوز ساخته نشده
        try {
            $db->exec("ALTER TABLE ng_users ADD COLUMN `phone` VARCHAR(20) NULL");
            $db->exec("ALTER TABLE ng_users ADD INDEX `idx_phone` (`phone`)");
        } catch (Throwable $e2) {}
    }

    if ($existing !== null) {
        siteOut(array(
            'ok' => false,
            'code' => 'ALREADY_HAVE_SERIAL',
            'error' => 'این شماره قبلاً سریال رایگان گرفته است. برای حجم بیشتر، همین سریال را بخرید.',
            'serial' => $existing,
        ), 409);
    }

    // محدودیت IP: حداکثر ۲ سریال در ۲۴ ساعت
    ngRateLimit('site-serial-ip:' . ngClientIp(), 2, 86400);

    require_once __DIR__ . '/../services/SerialService.php';
    require_once __DIR__ . '/../services/TrialService.php';

    $gb   = TrialService::trialGb();
    $days = TrialService::trialDays();

    $key = SerialService::generate('trial', $days, $gb);

    // ثبت نام و شماره روی سریال
    try {
        $up = $db->prepare('UPDATE ng_users SET username = ?, phone = ? WHERE serial_key = ?');
        $up->execute(array($name !== '' ? $name : null, $phone, $key));
    } catch (Throwable $e) {
        try { $db->prepare('UPDATE ng_users SET username = ? WHERE serial_key = ?')->execute(array($name !== '' ? $name : null, $key)); } catch (Throwable $e2) {}
    }

    // تست واقعی روی پنل، اگر سرور پنل‌دار وجود داشته باشد
    $trial = array('ok' => false, 'status' => 'skipped');
    try {
        $st = $db->prepare('SELECT * FROM ng_users WHERE serial_key = ?');
        $st->execute(array($key));
        $u = $st->fetch();
        if ($u && TrialService::autoTrial()) $trial = TrialService::issueTrial($u);
    } catch (Throwable $e) {
        $trial = array('ok' => false, 'status' => 'error', 'message' => $e->getMessage());
    }

    logAction(null, 'serial_created_site', 'key=' . substr($key, 0, 7) . '… phone=' . substr($phone, 0, 4) . '***');

    siteOut(array(
        'ok'     => true,
        'serial' => $key,
        'gb'     => $gb,
        'days'   => $days,
        'trial'  => (string)($trial['status'] ?? 'skipped'),
        'message'=> 'سریال شما ساخته شد. همین حالا می‌توانید حجم بخرید یا برنامه را دانلود کنید.',
    ));
}

/* ==================== آپلود رسید از سایت ==================== */
/**
 * POST {code, data(base64)} → رسید روی سرور ذخیره و سفارش آمادهٔ بررسی می‌شود.
 */
function siteReceipt()
{
    ngRateLimit('site-receipt:' . ngClientIp(), 12, 600);

    $in = siteBody();
    $code = strtoupper(trim((string)($in['code'] ?? '')));
    $data = (string)($in['data'] ?? '');
    $phone = sitePhone($in['phone'] ?? '');

    if ($code === '' || !preg_match('/^[A-Z0-9]{6,16}$/', $code)) {
        siteOut(array('ok' => false, 'error' => 'کد پیگیری معتبر نیست.'), 400);
    }
    if ($data === '') siteOut(array('ok' => false, 'error' => 'عکسی انتخاب نشده است.'), 400);

    siteEnsureSchema();
    $db = getDb();
    $orderIdIn = (int)($in['order_id'] ?? 0);
    $serialIn  = strtoupper(trim((string)($in['serial'] ?? '')));

    // مسیر اصلی: کد از روی شناسهٔ سفارش بازسازی و مقایسه می‌شود (بدون وابستگی به ستون)
    if ($orderIdIn > 0 && hash_equals(siteCodeFor($orderIdIn), $code)) {
        $st = $db->prepare('SELECT * FROM ng_orders WHERE id = ? LIMIT 1');
        $st->execute(array($orderIdIn));
        $order = $st->fetch() ?: null;
    } elseif ($serialIn !== '' && preg_match('/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/', $serialIn)) {
        // بدون کد معتبر: آخرین سفارش در انتظار همان سریال (کاربر کد را گم کرده)
        $order = null;
        try {
            $q = $db->prepare("SELECT o.* FROM ng_orders o JOIN ng_users u ON u.id = o.user_id
                               WHERE u.serial_key = ? AND o.status = 'pending'
                               ORDER BY o.id DESC LIMIT 1");
            $q->execute(array($serialIn));
            $order = $q->fetch() ?: null;
        } catch (Throwable $e) {}
        if ($order) {
            // کد را با سفارش هماهنگ کن تا پیام‌های بعدی درست باشند
            $code = siteCodeFor((int)$order['id']);
        }
    } else {
        $order = null;
        if (ReceiptColumnExists($db, 'site_code')) {
            $st = $db->prepare('SELECT * FROM ng_orders WHERE site_code = ? LIMIT 1');
            $st->execute(array($code));
            $order = $st->fetch() ?: null;
        }
        // آخرین تلاش: کد با روش قدیمی (شناسه + سریال)
        if (!$order) {
            foreach ($db->query("SELECT * FROM ng_orders WHERE status='pending' ORDER BY id DESC LIMIT 300")->fetchAll() as $cand) {
                $legacy = strtoupper(substr(hash('sha256', (int)$cand['id'] . '|' . (string)($cand['serial_key'] ?? '')), 0, 8));
                if (hash_equals($legacy, $code) || hash_equals(siteCodeFor((int)$cand['id']), $code)) { $order = $cand; break; }
            }
        }
    }

    if (!$order) siteOut(array('ok' => false, 'error' => 'سفارشی با این کد پیدا نشد. کد را از صفحهٔ خرید دوباره بگیر.'), 404);

    // اگر کد در سفارش ثبت نشده بود، همین حالا ذخیره کن
    try {
        $db->prepare('UPDATE ng_orders SET site_code = ? WHERE id = ? AND (site_code IS NULL OR site_code = ?)')
           ->execute(array($code, (int)$order['id'], ''));
    } catch (Throwable $e) {}
    if ($order['status'] !== 'pending') {
        siteOut(array('ok' => false, 'error' => 'این سفارش قبلاً بررسی شده است.'), 400);
    }

    // رمزگشایی و بررسی تصویر
    if (strpos($data, 'base64,') !== false) $data = substr($data, strpos($data, 'base64,') + 7);
    $bin = base64_decode($data, true);
    if ($bin === false || strlen($bin) < 100) siteOut(array('ok' => false, 'error' => 'فایل تصویر معتبر نیست.'), 400);
    if (strlen($bin) > 8 * 1024 * 1024) siteOut(array('ok' => false, 'error' => 'حجم تصویر بیش از ۸ مگابایت است.'), 413);

    $ext = '';
    if (substr($bin, 0, 8) === "\x89PNG\r\n\x1a\n") $ext = 'png';
    elseif (substr($bin, 0, 4) === 'RIFF' && substr($bin, 8, 4) === 'WEBP') $ext = 'webp';
    elseif (substr($bin, 0, 3) === "\xFF\xD8\xFF") $ext = 'jpg';
    if ($ext === '') siteOut(array('ok' => false, 'error' => 'فقط تصویر JPG، PNG یا WEBP پذیرفته می‌شود.'), 400);

    require_once __DIR__ . '/../services/ReceiptService.php';
    ReceiptService::schema();

    $name = 's' . (int)$order['id'] . '-' . substr(hash('sha256', $bin . microtime()), 0, 12) . '.' . $ext;
    $path = ReceiptService::dir() . '/' . $name;
    if (@file_put_contents($path, $bin, LOCK_EX) === false) {
        siteOut(array('ok' => false, 'error' => 'ذخیرهٔ رسید روی سرور ناموفق بود. با پشتیبانی تماس بگیرید.'), 500);
    }
    @chmod($path, 0644);

    // مسیر را مستقیم در همین جا بنویس تا پنل بتواند فایل را پیدا کند
    $saved = false;
    try {
        if (ReceiptService::hasCol('receipt_path')) {
            $up = $db->prepare('UPDATE ng_orders SET receipt_path = ? WHERE id = ?');
            $up->execute(array($name, (int)$order['id']));
            $saved = $up->rowCount() > 0;
        }
    } catch (Throwable $e) {}
    if (!$saved) ReceiptService::storePath((int)$order['id'], $name);

    // اگر ستون receipt_path نبود، تلاش برای ساختش و ذخیرهٔ دوباره
    if (!ReceiptService::hasCol('receipt_path')) {
        try {
            $db->exec("ALTER TABLE ng_orders ADD COLUMN `receipt_path` VARCHAR(255) NULL");
            $db->prepare('UPDATE ng_orders SET receipt_path = ? WHERE id = ?')->execute(array($name, (int)$order['id']));
        } catch (Throwable $e) {}
    }

    if ($phone !== '') {
        try { $db->prepare('UPDATE ng_orders SET phone = ? WHERE id = ?')->execute(array($phone, (int)$order['id'])); }
        catch (Throwable $e) {
            try { $db->exec("ALTER TABLE ng_orders ADD COLUMN `phone` VARCHAR(20) NULL");
                  $db->prepare('UPDATE ng_orders SET phone = ? WHERE id = ?')->execute(array($phone, (int)$order['id'])); } catch (Throwable $e2) {}
        }
    }

    logAction((int)$order['user_id'], 'receipt_submitted_site', 'order=' . (int)$order['id'] . ' file=' . $name . ($phone !== '' ? ' phone=' . substr($phone, 0, 4) . '***' : ''));

    // اطلاع به مدیران در بله تا همان‌جا تأیید کنند
    try {
        require_once __DIR__ . '/../services/BaleBotService.php';
        BaleBotService::notifyAdminsSiteOrder((int)$order['id']);
    } catch (Throwable $e) {}

    siteOut(array(
        'ok' => true,
        'order_id' => (int)$order['id'],
        'code' => $code,
        'message' => 'رسید ثبت شد. پس از بررسی، حجم به سریال شما اضافه می‌شود.',
    ));
}

/* ==================== مسیر‌دهی ==================== */
try {
    if ($action === 'catalog') siteOut(siteCatalog());
    elseif ($action === 'order') {
        if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') siteOut(array('ok' => false, 'error' => 'متد نامعتبر'), 405);
        siteOrder();
    } elseif ($action === 'order-status') siteOrderStatus();
    elseif ($action === 'serial') {
        if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') siteOut(array('ok' => false, 'error' => 'متد نامعتبر'), 405);
        siteSerial();
    } elseif ($action === 'receipt') {
        if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') siteOut(array('ok' => false, 'error' => 'متد نامعتبر'), 405);
        siteReceipt();
    }
    else siteOut(array('ok' => false, 'error' => 'اکشن نامعتبر', 'available' => array('catalog', 'order', 'order-status', 'serial', 'receipt')), 400);
} catch (Throwable $e) {
    siteOut(array('ok' => false, 'error' => 'خطای سرور'), 500);
}
