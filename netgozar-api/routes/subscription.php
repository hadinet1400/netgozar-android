<?php
/**
 * routes/subscription.php — لینک اشتراک اختصاصی هر کاربر
 *
 * قبلاً اگر کاربر سهمیهٔ اختصاصی نداشت، لینک همهٔ سرورها به او داده می‌شد
 * و سهمیه هیچ‌جا اعمال نمی‌شد. حالا فقط کلاینتِ خود کاربر روی پنل برگردانده
 * می‌شود و با تمام‌شدن سهمیه، پنل اتصال را قطع می‌کند.
 */
error_reporting(E_ALL);
ini_set('display_errors', '0');
require_once __DIR__ . '/../config.php';
require_once __DIR__ . '/ratelimit.php';
require_once __DIR__ . '/../services/TrialService.php';
require_once __DIR__ . '/../middleware/serial-check.php';
ngEnsureSchema();

ngRateLimit('sub:' . ngClientIp(), 30, 60);

const GB = 1073741824;

$serial = strtoupper(trim($_GET['serial'] ?? $_GET['key'] ?? ''));
$machine = trim($_GET['machine_id'] ?? '');
if (!$serial || !preg_match('/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/', $serial) || $machine === '') {
    header('Content-Type: application/json');
    jsonResponse(['error' => 'سریال لازم است'], 400);
}

$db = getDb();
$st = $db->prepare('SELECT * FROM ng_users WHERE serial_key = ?');
$st->execute([$serial]);
$u = $st->fetch();

if (!$u) { failSub('سریال معتبر نیست'); }
if ($u['status'] !== 'active') { failSub('اشتراک غیرفعال است'); }
if ($u['expire_at'] && strtotime($u['expire_at']) < time()) {
    $db->prepare("UPDATE ng_users SET status='expired' WHERE id=?")->execute([$u['id']]);
    failSub('اشتراک منقضی شده است');
}
// چند دستگاهی: همان منطق ثبت دستگاه که در سریال استفاده می‌شود
$chk = validateSerial($serial, $machine);
if (empty($chk['valid'])) { failSub((string)($chk['error'] ?? 'سریال معتبر نیست')); }

$enforce = getSetting('enforce_quota', '1') === '1';
$userId = (int)$u['id'];

/* ---- سهمیه‌های کاربر ---- */
$qs = $db->prepare("SELECT us.*, s.link AS shared_link, s.name AS srv_name, s.enabled AS srv_enabled, s.panel_type
                    FROM ng_user_servers us JOIN ng_servers s ON s.id = us.server_id
                    WHERE us.user_id = ? AND us.state = 'active' ORDER BY us.id ASC");
$qs->execute([$userId]);
$assigned = $qs->fetchAll();

$links = [];
$usedBytes = 0;
$quotaBytes = 0;

if ($assigned) {
    foreach ($assigned as $a) {
        if (!$a['srv_enabled']) continue;
        if ($a['expire_at'] && strtotime($a['expire_at']) < time()) continue;

        $aQuota = (int)$a['quota_bytes'];
        $aUsed = (int)$a['used_bytes'];
        $quotaBytes += $aQuota;
        $usedBytes += $aUsed;

        if ($enforce && $aQuota > 0 && $aUsed >= $aQuota) continue;   // سهمیهٔ همین سرور تمام شده
        if ((int)$a['enabled'] !== 1) continue;

        // لینک اختصاصی (JSON) یا لینک مشترک سرور استاتیک
        $raw = trim((string)($a['link'] ?? ''));
        if ($raw !== '') {
            $dec = json_decode($raw, true);
            if (is_array($dec)) { foreach ($dec as $l) if (is_string($l) && $l !== '') $links[] = $l; }
            else $links[] = $raw;
        } elseif (!empty($a['shared_link'])) {
            $links[] = (string)$a['shared_link'];
        }
    }
} else {
    // کاربر بدون سهمیهٔ اختصاصی: سرورهای فعال عمومی داده می‌شوند تا
    // کاربری که تازه سریال/اشتراک خریده بدون هیچ لینکی نماند.
    // (قبلاً این مسیر فقط با تنظیم دستی allow_public_fallback کار می‌کرد)
    // فقط حسابی که حجم خریده (یا آزمایشی گرفته) سرور عمومی می‌گیرد؛
    // سریالِ تازه‌ساخته‌شده با حجم صفر نباید بدون پرداخت وصل شود.
    $allowPublic = getSetting('allow_public_fallback', '1') === '1' && (int)$u['total_traffic'] > 0;
    // اول سرورهای پیش‌فرض پنل (اگر مدیر تعیین کرده باشد)
    $defaults = getSetting('app_default_servers', '');
    if ($defaults !== '') {
        $dec = json_decode($defaults, true);
        if (is_array($dec)) { foreach ($dec as $l) if (is_string($l) && $l !== '') $links[] = $l; }
    }
    if (!$links && $allowPublic) {
        try {
            $rows = $db->query("SELECT link FROM ng_servers WHERE enabled = 1 AND COALESCE(link,'') <> '' ORDER BY sort_order ASC, id ASC")->fetchAll();
            foreach ($rows as $r) {
                $raw = trim((string)$r['link']);
                if ($raw === '') continue;
                $dec = json_decode($raw, true);
                if (is_array($dec)) { foreach ($dec as $l) if (is_string($l) && $l !== '') $links[] = $l; }
                else $links[] = $raw;
            }
        } catch (Throwable $e) {}
    }
}

$links = array_values(array_unique(array_filter($links)));

$total = (int)$u['total_traffic'];
$used = max((int)$u['upload'] + (int)$u['download'], $usedBytes);
$quotaLeft = !$enforce || $total <= 0 || $used < $total;

// اگر سهمیهٔ اختصاصی لینک نداشت (مثلاً سرور پنل بدون لینک ثبت شده بود)،
// سرورهای پیش‌فرض پنل آخرین راه‌حل هستند تا کاربر بدون سرور نماند.
// فقط وقتی حجم باقی مانده است تا سهمیه دور زده نشود.
if (!$links && $quotaLeft) {
    $defaults = getSetting('app_default_servers', '');
    if ($defaults !== '') {
        $dec = json_decode($defaults, true);
        if (is_array($dec)) {
            foreach ($dec as $l) if (is_string($l) && trim($l) !== '') $links[] = trim($l);
        } elseif (trim($defaults) !== '') {
            foreach (preg_split('/[\r\n]+/', $defaults) as $l) if (trim($l) !== '') $links[] = trim($l);
        }
    }
}
$links = array_values(array_unique(array_filter($links)));

if ($enforce && $total > 0 && $used >= $total) {
    failSub('حجم شما تمام شده است. برای تمدید از ربات خرید کنید.');
}
if (!$links) {
    failSub('برای این سریال هنوز سروری فعال نشده است. در ربات /start را بزن یا از پشتیبانی کمک بگیر.');
}

header('subscription-userinfo: upload=' . (int)$u['upload'] . '; download=' . (int)$u['download'] . '; total=' . $total . '; expire=' . ($u['expire_at'] ? strtotime($u['expire_at']) : 0));
header('profile-title: base64:' . base64_encode('NetGozar'));
header('profile-update-interval: 1');
header('Content-Type: text/plain; charset=utf-8');
echo implode("\n", $links);
exit;

function failSub($msg) {
    header('Content-Type: text/plain; charset=utf-8');
    header('subscription-userinfo: upload=0; download=0; total=0; expire=0');
    header('profile-title: base64:' . base64_encode('NetGozar - ' . $msg));
    http_response_code(200);
    echo "# NetGozar\n# " . $msg . "\n# https://netgozar.top\n";
    exit;
}
