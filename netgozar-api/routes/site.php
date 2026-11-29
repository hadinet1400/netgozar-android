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

/* ==================== کاتالوگ ==================== */
function siteCatalog()
{
    $db = getDb();
    $plans = array();
    try {
        foreach ($db->query('SELECT * FROM ng_plans WHERE enabled = 1 ORDER BY sort_order ASC, id ASC')->fetchAll() as $r) {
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
    } catch (Throwable $e) {}

    // آمار قابل نمایش (فقط عدد کلی، نه دادهٔ کاربر)
    $stats = array('servers' => 0, 'countries' => 0);
    try {
        $stats['servers'] = (int)$db->query('SELECT COUNT(*) FROM ng_servers WHERE enabled = 1')->fetchColumn();
        $stats['countries'] = (int)$db->query("SELECT COUNT(DISTINCT country) FROM ng_servers WHERE enabled = 1 AND country <> ''")->fetchColumn();
    } catch (Throwable $e) {}

    $planCount = 0;
    try { $planCount = (int)$db->query('SELECT COUNT(*) FROM ng_users')->fetchColumn(); } catch (Throwable $e) {}

    return array(
        'ok'      => true,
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
    } catch (Throwable $e) {}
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
        $st = $db->prepare('SELECT * FROM ng_plans WHERE id = ? AND enabled = 1');
        $st->execute(array($planId));
        $plan = $st->fetch();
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

    /* ---- ثبت سفارش ---- */
    $st = $db->prepare('INSERT INTO ng_orders (user_id, plan_id, type, amount_toman, traffic_gb, days) VALUES (?,?,?,?,?,?)');
    $st->execute(array((int)$user['id'], $planId > 0 ? $planId : null, $type, $amount, $gb, $days));
    $orderId = (int)$db->lastInsertId();

    // کد پیگیری قطعی و مستقل از ستون‌های دیتابیس: فقط از شناسهٔ سفارش ساخته می‌شود
    siteEnsureSchema();
    $code = siteCodeFor($orderId);
    if (ReceiptColumnExists($db, 'site_code')) {
        try { $db->prepare('UPDATE ng_orders SET site_code = ? WHERE id = ?')->execute(array($code, $orderId)); } catch (Throwable $e) {}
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
        'order_id'  => $orderId,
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
function siteOrderStatus()
{
    $code = strtoupper(trim((string)(isset($_GET['code']) ? $_GET['code'] : '')));
    if ($code === '') siteOut(array('ok' => false, 'error' => 'کد پیگیری لازم است.'), 400);
    ngRateLimit('site-status:' . ngClientIp(), 30, 60);

    $db = getDb();
    if ($code === '' || !preg_match('/^[A-Z0-9]{6,16}$/', $code)) {
        siteOut(array('ok' => false, 'error' => 'کد پیگیری معتبر نیست.'), 400);
    }
    $orderIdIn = (int)(isset($_GET['order_id']) ? $_GET['order_id'] : 0);
    $order = null;
    if ($orderIdIn > 0 && hash_equals(siteCodeFor($orderIdIn), $code)) {
        $st = $db->prepare('SELECT id, status, traffic_gb, days, amount_toman, created_at, admin_note FROM ng_orders WHERE id = ? LIMIT 1');
        $st->execute(array($orderIdIn));
        $order = $st->fetch() ?: null;
    }
    if (!$order && ReceiptColumnExists($db, 'site_code')) {
        $st = $db->prepare('SELECT id, status, traffic_gb, days, amount_toman, created_at, admin_note FROM ng_orders WHERE site_code = ? LIMIT 1');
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
    $st = null;
    if (!$order) siteOut(array('ok' => false, 'error' => 'سفارش پیدا نشد.'), 404);
    $o = $st->fetch();
    if (!$o) siteOut(array('ok' => false, 'error' => 'سفارش پیدا نشد.'), 404);

    siteOut(array(
        'ok' => true,
        'order' => array(
            'id' => (int)$o['id'],
            'status' => (string)$o['status'],
            'status_fa' => $o['status'] === 'pending' ? 'در انتظار بررسی' : ($o['status'] === 'approved' ? 'تأیید شده' : 'رد شده'),
            'gb' => (float)$o['traffic_gb'],
            'days' => (int)$o['days'],
            'amount' => (int)$o['amount_toman'],
            'note' => (string)($o['admin_note'] ?? ''),
            'created_at' => (string)$o['created_at'],
        ),
    ));
}

/* ==================== صدور سریال بدون ربات ==================== */
/**
 * کاربر بدون ربات می‌تواند سریال بگیرد. اگر سرور پنل‌دار تنظیم شده باشد،
 * تست رایگان واقعی هم صادر می‌شود (همان TrialService ربات).
 * محدودیت: هر IP چند سریال در بازهٔ مشخص، تا کسی سریال انبوه نسازد.
 */
function siteSerial()
{
    ngRateLimit('site-serial:' . ngClientIp(), 3, 3600);
    $in = siteBody();
    $name = trim((string)($in['name'] ?? ''));
    if ($name !== '' && (mb_strlen($name) > 60 || preg_match('/[\r\n\t]/', $name))) {
        siteOut(array('ok' => false, 'error' => 'نام واردشده معتبر نیست.'), 400);
    }

    require_once __DIR__ . '/../services/SerialService.php';
    require_once __DIR__ . '/../services/TrialService.php';

    $gb   = TrialService::trialGb();
    $days = TrialService::trialDays();

    $db = getDb();
    $key = SerialService::generate('trial', $days, $gb);
    if ($name !== '') {
        try { $db->prepare('UPDATE ng_users SET username = ? WHERE serial_key = ?')->execute(array($name, $key)); } catch (Throwable $e) {}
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

    logAction(null, 'serial_created_site', 'key=' . substr($key, 0, 7) . '…');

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

    if ($code === '' || !preg_match('/^[A-Z0-9]{6,16}$/', $code)) {
        siteOut(array('ok' => false, 'error' => 'کد پیگیری معتبر نیست.'), 400);
    }
    if ($data === '') siteOut(array('ok' => false, 'error' => 'عکسی انتخاب نشده است.'), 400);

    siteEnsureSchema();
    $db = getDb();
    $orderIdIn = (int)($in['order_id'] ?? 0);

    // مسیر اصلی: کد از روی شناسهٔ سفارش بازسازی و مقایسه می‌شود (بدون وابستگی به ستون)
    if ($orderIdIn > 0 && hash_equals(siteCodeFor($orderIdIn), $code)) {
        $st = $db->prepare('SELECT * FROM ng_orders WHERE id = ? LIMIT 1');
        $st->execute(array($orderIdIn));
        $order = $st->fetch() ?: null;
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

    logAction((int)$order['user_id'], 'receipt_submitted_site', 'order=' . (int)$order['id'] . ' file=' . $name);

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
