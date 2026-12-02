<?php
/**
 * routes/app-order.php — خرید و ارسال رسید از داخل خود برنامهٔ ویندوز
 *
 * چرا جدا از site.php؟ برنامه سریال و شناسهٔ دستگاه دارد؛ پس می‌توانیم
 * سفارش را محکم‌تر از سایت به همان حساب کاربری ربات بچسبانیم. هر گسترش
 * این فایل فقط روی کاربر authenticated اثر می‌گذارد.
 *
 * اکشن‌ها:
 *   GET  ?action=catalog                                  → پلن‌ها، نرخ گیگ، کارت، حداقل
 *   POST ?action=create   {serial, machine_id, plan_id|gb} → ثبت سفارش
 *   POST ?action=receipt  {serial, machine_id, order_id, data} → آپلود عکس رسید
 *   GET  ?action=list     {serial, machine_id}            → آخرین سفارش‌ها
 *
 * امنیت: هر اکشن غیر از catalog با سریال + شناسهٔ دستگاه همان رایانه
 * بررسی می‌شود؛ پس سفارش یا رسید برای دیگران ثبت نمی‌شود.
 */
error_reporting(E_ALL);
ini_set('display_errors', '0');
ob_start();

require_once __DIR__ . '/../config.php';
require_once __DIR__ . '/ratelimit.php';

const AO_SERIAL_RE = '/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/';

function aoOut($d, $code = 200)
{
    while (ob_get_level() > 0) ob_end_clean();
    if (!headers_sent()) {
        http_response_code($code);
        header('Content-Type: application/json; charset=utf-8');
        header('Cache-Control: no-store');
        header('X-Content-Type-Options: nosniff');
    }
    echo json_encode($d, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function aoBody()
{
    $raw = file_get_contents('php://input');
    $j = ($raw !== '' && $raw !== false) ? json_decode($raw, true) : null;
    return is_array($j) ? $j : $_POST;
}

/** پلن‌های فعال — همان منبعی که سایت و ربات می‌خوانند */
function aoPlans()
{
    $out = array();
    $raw = trim((string)getSetting('app_plans_override', ''));
    if ($raw !== '' && $raw !== '[]') {
        $j = json_decode($raw, true);
        if (is_array($j)) {
            foreach ($j as $p) {
                if (!is_array($p) || empty($p['id'])) continue;
                $out[] = array(
                    'id' => (int)$p['id'],
                    'name' => (string)($p['name'] ?? 'پلن'),
                    'traffic_gb' => (float)($p['traffic_gb'] ?? 0),
                    'days' => (int)($p['days'] ?? 30),
                    'price_toman' => (int)($p['price_toman'] ?? 0),
                );
            }
        }
    }
    if (!$out) {
        try {
            foreach (getDb()->query('SELECT * FROM ng_plans WHERE enabled = 1 ORDER BY sort_order ASC, id ASC')->fetchAll() as $r) {
                $out[] = array(
                    'id' => (int)$r['id'],
                    'name' => (string)$r['name'],
                    'traffic_gb' => (float)$r['traffic_gb'],
                    'days' => (int)$r['days'],
                    'price_toman' => (int)$r['price_toman'],
                );
            }
        } catch (Throwable $e) {}
    }
    return $out;
}

/** کد پیگیری — همان روش قطعی سایت تا در پنل و ربات یکی باشد */
function aoCodeFor($orderId)
{
    return strtoupper(substr(hash('sha256', 'ng-site-order-' . (int)$orderId), 0, 8));
}

function aoCol($col)
{
    try {
        $s = getDb()->prepare('SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?');
        $s->execute(array('ng_orders', $col));
        return ((int)$s->fetchColumn() > 0);
    } catch (Throwable $e) { return false; }
}

/** شمارهٔ موبایل ایران را به شکل یکسان درمی‌آورد؛ نامعتبر → '' */
function aoPhone($raw)
{
    $d = preg_replace('/\D+/', '', (string)$raw);
    if (strlen($d) === 10 && $d[0] === '9') $d = '0' . $d;
    if (strlen($d) === 12 && substr($d, 0, 2) === '98') $d = '0' . substr($d, 2);
    if (!preg_match('/^09\d{9}$/', $d)) return '';
    return $d;
}

/**
 * خرید بدون سریال: کاربر با شمارهٔ موبایل پیدا یا ساخته می‌شود.
 * سریالِ ساخته‌شده عمداً حجم صفر دارد؛ هیچ چیزی پیش از تأیید مدیر فعال نمی‌شود.
 */
function aoGuestUser($phone, $machine)
{
    // جلوگیری از ساخت بی‌رویه حساب با شماره‌های مختلف
    ngRateLimit('ao-guest-ip:' . ngClientIp(), 6, 900);
    ngRateLimit('ao-guest-ph:' . $phone, 6, 3600);
    $db = getDb();
    $st = $db->prepare('SELECT * FROM ng_users WHERE phone = ? ORDER BY id ASC LIMIT 1');
    $st->execute(array($phone));
    $u = $st->fetch();
    if ($u) {
        // سریال منقضی/غیرفعال را برای خرید دوباره فعال می‌کنیم
        if (($u['status'] ?? '') !== 'active') {
            try { $db->prepare("UPDATE ng_users SET status='active' WHERE id=?")->execute(array((int)$u['id'])); } catch (Throwable $e) {}
            $u['status'] = 'active';
        }
        $u['_guest'] = true;
        return $u;
    }
    require_once __DIR__ . '/../services/SerialService.php';
    $key = SerialService::generate('trial', 30, 0);   // صفر گیگ؛ فقط پس از تأیید شارژ می‌شود
    try {
        $db->prepare('UPDATE ng_users SET phone = ? WHERE serial_key = ?')->execute(array($phone, $key));
    } catch (Throwable $e) {}
    $st = $db->prepare('SELECT * FROM ng_users WHERE serial_key = ? LIMIT 1');
    $st->execute(array($key));
    $u = $st->fetch();
    if (!$u) aoOut(array('ok' => false, 'error' => 'ساخت حساب ناموفق بود؛ دوباره تلاش کنید.'), 500);
    logAction((int)$u['id'], 'guest_account_created', 'phone=' . substr($phone, 0, 4) . '***');
    $u['_guest'] = true;
    return $u;
}

/**
 * کاربر را از سریال + شناسهٔ دستگاه پیدا می‌کند؛ در صورت خطا خودش پاسخ می‌دهد.
 * اگر سریال نبود و allowGuest روشن باشد، شمارهٔ موبایل کافی است (خرید بدون سریال).
 */
function aoUser($in, $allowGuest = false)
{
    ngRateLimit('ao-ip:' . ngClientIp(), 40, 60);

    $serial = strtoupper(trim((string)($in['serial'] ?? '')));
    $machine = trim((string)($in['machine_id'] ?? ''));
    $phone = aoPhone($in['phone'] ?? '');

    if (!preg_match(AO_SERIAL_RE, $serial)) {
        if ($allowGuest && $phone !== '') {
            return aoGuestUser($phone, $machine);
        }
        if ($phone !== '') {
            aoOut(array('ok' => false, 'error' => 'این درخواست به سریال نیاز دارد.', 'code' => 'NO_SERIAL'), 404);
        }
        aoOut(array('ok' => false, 'error' => 'درخواست نامعتبر است.', 'code' => 'BAD_AUTH'), 400);
    }
    if (!preg_match('/^[a-f0-9]{16,64}$/i', $machine)) {
        aoOut(array('ok' => false, 'error' => 'درخواست نامعتبر است.', 'code' => 'BAD_AUTH'), 400);
    }
    ngRateLimit('ao-s:' . $serial, 60, 600);

    $st = getDb()->prepare('SELECT * FROM ng_users WHERE serial_key = ? LIMIT 1');
    $st->execute(array($serial));
    $u = $st->fetch();
    if (!$u) {
        aoOut(array('ok' => false, 'error' => 'سریال پیدا نشد. ابتدا سریال را در بخش «اشتراک من» فعال کنید.', 'code' => 'NO_SERIAL'), 404);
    }
    if (empty($u['machine_id'])) {
        // همان قاعدهٔ middleware سریال: سریالِ بدون دستگاه در اولین استفاده به همین رایانه بسته می‌شود
        try { getDb()->prepare('UPDATE ng_users SET machine_id = ? WHERE id = ? AND (machine_id IS NULL OR machine_id = \'\')')->execute(array($machine, (int)$u['id'])); } catch (Throwable $e) {}
        $u['machine_id'] = $machine;
    }
    if (!hash_equals((string)$u['machine_id'], $machine)) {
        logAction((int)$u['id'], 'app_order_bad_device', 'serial=' . substr($serial, 0, 7) . '…');
        aoOut(array('ok' => false, 'error' => 'این سریال روی دستگاه دیگری فعال است.', 'code' => 'BAD_DEVICE'), 403);
    }
    if (($u['status'] ?? '') === 'banned') {
        aoOut(array('ok' => false, 'error' => 'این حساب مسدود است. با پشتیبانی تماس بگیرید.', 'code' => 'BANNED'), 403);
    }
    return $u;
}

/* ==================== کاتالوگ ==================== */
function aoCatalog()
{
    $plans = aoPlans();
    $ppg = (int)getSetting('price_per_gb', '0');
    $minGb = (float)getSetting('min_custom_gb', '1');
    foreach ($plans as $i => $p) {
        $plans[$i]['per_gb'] = $p['traffic_gb'] > 0 && $p['price_toman'] > 0 ? (int)round($p['price_toman'] / $p['traffic_gb']) : 0;
    }
    aoOut(array(
        'ok' => true,
        'plans' => $plans,
        'price_per_gb' => $ppg,
        'min_custom_gb' => $minGb,
        'card' => (string)getSetting('card_number', ''),
        'holder' => (string)getSetting('card_holder', ''),
        'note' => (string)getSetting('bot_buy_note', ''),
        'bot_link' => 'https://ble.ir/' . ltrim((string)getSetting('bot_username', ''), '@'),
    ));
}

/* ==================== ثبت سفارش ==================== */
function aoCreate()
{
    ngRateLimit('ao-create:' . ngClientIp(), 10, 300);
    $in = aoBody();
    $u = aoUser($in, true);
    ngRateLimit('ao-create-u:' . (int)$u['id'], 6, 600);

    $planId = (int)($in['plan_id'] ?? 0);
    $gbIn = (float)($in['gb'] ?? 0);
    $typeIn = (string)($in['type'] ?? '');

    if ($planId > 0) {
        $plan = null;
        foreach (aoPlans() as $cand) if ((int)$cand['id'] === $planId) { $plan = $cand; break; }
        if (!$plan) aoOut(array('ok' => false, 'error' => 'این پلن دیگر موجود نیست.'), 404);
        $gb = (float)$plan['traffic_gb'];
        $days = (int)$plan['days'];
        $amount = (int)$plan['price_toman'];
        $title = (string)$plan['name'];
    } else {
        $ppg = (int)getSetting('price_per_gb', '0');
        $minGb = (float)getSetting('min_custom_gb', '1');
        if ($ppg <= 0) aoOut(array('ok' => false, 'error' => 'خرید حجم دلخواه فعلاً فعال نیست.'), 400);
        if ($gbIn < $minGb || $gbIn > 1000) aoOut(array('ok' => false, 'error' => 'حجم باید بین ' . $minGb . ' تا ۱۰۰۰ گیگ باشد.'), 400);
        $gb = $gbIn;
        $days = 30;
        $amount = (int)round($gb * $ppg);
        $title = 'حجم دلخواه';
    }
    if ($amount <= 0) aoOut(array('ok' => false, 'error' => 'مبلغ سفارش معتبر نیست.'), 400);

    $db = getDb();

    // سقف سفارش‌های باز: از شلوغی و سفارش تکراری جلوگیری می‌کند
    try {
        $q = $db->prepare("SELECT COUNT(*) FROM ng_orders WHERE user_id = ? AND status = 'pending'");
        $q->execute(array((int)$u['id']));
        if ((int)$q->fetchColumn() >= 3) {
            aoOut(array('ok' => false, 'error' => 'سه سفارش در انتظار دارید؛ تا بررسی شوند سفارش تازه ثبت نمی‌شود.', 'code' => 'TOO_MANY_PENDING'), 429);
        }
    } catch (Throwable $e) {}

    // اگر سرویس فعال دارد، «تمدید» حساب می‌شود
    $hasPlan = false;
    try {
        $q1 = $db->prepare("SELECT COUNT(*) FROM ng_user_servers WHERE user_id = ? AND state = 'active'");
        $q1->execute(array((int)$u['id']));
        $hasPlan = ((int)$q1->fetchColumn() > 0);
    } catch (Throwable $e) {
        $hasPlan = ((int)($u['total_traffic'] ?? 0) > 0);
    }
    $type = $planId > 0 ? ($hasPlan ? 'renew' : 'buy') : 'custom';
    if ($typeIn === 'renew' && $planId > 0) $type = 'renew';

    $st = $db->prepare('INSERT INTO ng_orders (user_id, plan_id, type, amount_toman, traffic_gb, days) VALUES (?,?,?,?,?,?)');
    $st->execute(array((int)$u['id'], $planId > 0 ? $planId : null, $type, $amount, $gb, $days));
    $orderId = (int)$db->lastInsertId();
    // شمارهٔ موبایل روی خود سفارش هم ذخیره می‌شود تا در پنل دیده شود
    $ph = aoPhone($in['phone'] ?? ($u['phone'] ?? ''));
    if ($orderId > 0 && $ph !== '') {
        try { $db->prepare('UPDATE ng_orders SET phone = ? WHERE id = ?')->execute(array($ph, $orderId)); } catch (Throwable $e) {}
    }
    // ایمیل اختیاری: برای بازیابی سریال با ایمیل هم استفاده می‌شود
    $em = strtolower(trim((string)($in['email'] ?? '')));
    if ($em !== '' && filter_var($em, FILTER_VALIDATE_EMAIL)) {
        try { $db->exec('ALTER TABLE ng_users ADD COLUMN `email` VARCHAR(190) NULL'); } catch (Throwable $e) {}
        try { $db->prepare('UPDATE ng_users SET email = ? WHERE id = ?')->execute(array($em, (int)$u['id'])); } catch (Throwable $e) {}
    }
    if ($orderId <= 0) aoOut(array('ok' => false, 'error' => 'ثبت سفارش ناموفق بود؛ دوباره تلاش کنید.'), 500);

    $code = aoCodeFor($orderId);
    try { $db->prepare('UPDATE ng_orders SET site_code = ? WHERE id = ?')->execute(array($code, $orderId)); }
    catch (Throwable $e) {
        try { $db->exec("ALTER TABLE ng_orders ADD COLUMN `site_code` VARCHAR(16) NULL");
              $db->prepare('UPDATE ng_orders SET site_code = ? WHERE id = ?')->execute(array($code, $orderId)); } catch (Throwable $e2) {}
    }

    logAction((int)$u['id'], 'order_created_app', "order={$orderId} amount={$amount} type={$type}");

    aoOut(array(
        'ok' => true,
        'order_id' => $orderId,
        'code' => $code,
        'amount' => $amount,
        'gb' => $gb,
        'days' => $days,
        'type' => $type,
        'title' => $title,
        'card' => (string)getSetting('card_number', ''),
        'holder' => (string)getSetting('card_holder', ''),
        'serial' => (string)($u['serial_key'] ?? ''),
        'message' => 'سفارش ثبت شد. مبلغ را کارت‌به‌کارت کنید و عکس رسید را همین‌جا بفرستید.',
    ));
}

/* ==================== آپلود رسید ==================== */
function aoReceipt()
{
    ngRateLimit('ao-receipt:' . ngClientIp(), 12, 600);
    $in = aoBody();
    $u = aoUser($in, true);
    ngRateLimit('ao-receipt-u:' . (int)$u['id'], 8, 600);

    $orderId = (int)($in['order_id'] ?? 0);
    $data = (string)($in['data'] ?? '');
    $note = trim(strip_tags((string)($in['note'] ?? '')));

    if ($orderId <= 0) aoOut(array('ok' => false, 'error' => 'سفارش مشخص نیست.'), 400);
    if ($data === '') aoOut(array('ok' => false, 'error' => 'عکسی انتخاب نشده است.'), 400);
    if (strlen($data) > 12 * 1024 * 1024) aoOut(array('ok' => false, 'error' => 'حجم تصویر بیش از حد مجاز است.'), 413);

    $db = getDb();
    $st = $db->prepare('SELECT * FROM ng_orders WHERE id = ? AND user_id = ? LIMIT 1');
    $st->execute(array($orderId, (int)$u['id']));
    $order = $st->fetch();
    if (!$order) aoOut(array('ok' => false, 'error' => 'این سفارش مال شما نیست.'), 404);
    if (($order['status'] ?? '') !== 'pending') aoOut(array('ok' => false, 'error' => 'این سفارش قبلاً بررسی شده است.'), 400);

    // تصویر: base64، سپس بررسی بایت‌های اول به‌جای نام فایل
    if (strpos($data, 'base64,') !== false) $data = substr($data, strpos($data, 'base64,') + 7);
    $bin = base64_decode($data, true);
    if ($bin === false || strlen($bin) < 200) aoOut(array('ok' => false, 'error' => 'فایل تصویر معتبر نیست.'), 400);
    if (strlen($bin) > 8 * 1024 * 1024) aoOut(array('ok' => false, 'error' => 'حجم تصویر بیش از ۸ مگابایت است.'), 413);

    $ext = '';
    if (substr($bin, 0, 8) === "\x89PNG\r\n\x1a\n") $ext = 'png';
    elseif (substr($bin, 0, 4) === 'RIFF' && substr($bin, 8, 4) === 'WEBP') $ext = 'webp';
    elseif (substr($bin, 0, 3) === "\xFF\xD8\xFF") $ext = 'jpg';
    if ($ext === '') aoOut(array('ok' => false, 'error' => 'فقط تصویر JPG، PNG یا WEBP پذیرفته می‌شود.'), 400);

    require_once __DIR__ . '/../services/ReceiptService.php';
    ReceiptService::schema();

    $name = 'a' . $orderId . '-' . substr(hash('sha256', $bin . microtime()), 0, 12) . '.' . $ext;
    $path = ReceiptService::dir() . '/' . $name;
    if (@file_put_contents($path, $bin, LOCK_EX) === false) {
        aoOut(array('ok' => false, 'error' => 'ذخیرهٔ رسید روی سرور ناموفق بود. با پشتیبانی تماس بگیرید.'), 500);
    }
    @chmod($path, 0644);

    $saved = false;
    if (ReceiptService::hasCol('receipt_path')) {
        try {
            $up = $db->prepare('UPDATE ng_orders SET receipt_path = ? WHERE id = ?');
            $up->execute(array($name, $orderId));
            $saved = $up->rowCount() > 0;
        } catch (Throwable $e) {}
    }
    if (!$saved) ReceiptService::storePath($orderId, $name);

    if (ReceiptService::hasCol('receipt_note') && $note !== '') {
        try { $db->prepare('UPDATE ng_orders SET receipt_note = ? WHERE id = ?')->execute(array(mb_substr($note, 0, 250), $orderId)); } catch (Throwable $e) {}
    }

    logAction((int)$u['id'], 'receipt_submitted_app', 'order=' . $orderId . ' file=' . $name);

    // اطلاع فوری به مدیران در بله تا همان‌جا تأیید کنند
    $notified = false;
    try {
        require_once __DIR__ . '/../services/BaleBotService.php';
        $notified = (bool)BaleBotService::notifyAdminsSiteOrder($orderId, 'app');
    } catch (Throwable $e) {}

    aoOut(array(
        'ok' => true,
        'order_id' => $orderId,
        'code' => aoCodeFor($orderId),
        'notified' => $notified,
        'message' => 'رسید ثبت شد. پس از بررسی، حجم به سریال شما اضافه می‌شود.',
    ));
}

/* ==================== فهرست سفارش‌ها ==================== */
function aoList()
{
    ngRateLimit('ao-list:' . ngClientIp(), 60, 60);
    $in = $_GET;
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') $in = aoBody();
    $u = aoUser($in, true);

    // خرید مهمان: فهرست سفارش‌ها فقط روی همان دستگاهی که خرید کرده نمایش داده می‌شود
    if (!empty($u['_guest'])) {
        $machine = trim((string)($in['machine_id'] ?? ''));
        $bound = trim((string)($u['machine_id'] ?? ''));
        if ($bound !== '' && $machine !== '' && !hash_equals($bound, $machine)) {
            aoOut(array('ok' => true, 'orders' => array()));
        }
    }

    $db = getDb();
    $st = $db->prepare('SELECT * FROM ng_orders WHERE user_id = ? ORDER BY id DESC LIMIT 10');
    $st->execute(array((int)$u['id']));

    $out = array();
    foreach ($st->fetchAll() as $o) {
        $hasReceipt = !empty($o['receipt_image']) || !empty($o['receipt_path']);
        if (!$hasReceipt) {
            try { $hasReceipt = ReceiptService::localFile($o) !== ''; } catch (Throwable $e) {}
        }
        $out[] = array(
            'id' => (int)$o['id'],
            'code' => aoCodeFor((int)$o['id']),
            'status' => (string)$o['status'],
            'type' => (string)($o['type'] ?? 'buy'),
            'gb' => (float)$o['traffic_gb'],
            'days' => (int)$o['days'],
            'amount' => (int)$o['amount_toman'],
            'note' => (string)($o['admin_note'] ?? ''),
            'has_receipt' => $hasReceipt,
            'created_at' => (string)$o['created_at'],
        );
    }
    aoOut(array('ok' => true, 'orders' => $out));
}

/* ==================== مسیردهی ==================== */
try {
    require_once __DIR__ . '/../services/ReceiptService.php';
} catch (Throwable $e) {}

$action = (string)(isset($_GET['action']) ? $_GET['action'] : 'catalog');
try {
    if ($action === 'catalog') { aoCatalog(); }
    elseif ($action === 'create') {
        if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') aoOut(array('ok' => false, 'error' => 'متد نامعتبر'), 405);
        aoCreate();
    } elseif ($action === 'receipt') {
        if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') aoOut(array('ok' => false, 'error' => 'متد نامعتبر'), 405);
        aoReceipt();
    } elseif ($action === 'list') { aoList(); }
    else { aoOut(array('ok' => false, 'error' => 'اکشن نامعتبر'), 400); }
} catch (Throwable $e) {
    aoOut(array('ok' => false, 'error' => 'خطای سرور؛ لحظه‌ای بعد دوباره تلاش کنید.'), 500);
}
