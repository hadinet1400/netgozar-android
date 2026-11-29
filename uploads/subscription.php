<?php
error_reporting(E_ALL);
ini_set('display_errors', '0');
require_once __DIR__ . '/../config.php';
require_once __DIR__ . '/ratelimit.php';
ngRateLimit('sub:' . ngClientIp(), 30, 60);

const GB = 1073741824;

$serial = strtoupper(trim($_GET['serial'] ?? $_GET['key'] ?? ''));
$machine = trim($_GET['machine_id'] ?? '');
// machine_id اجباری است؛ قبلاً با حذف آن، بررسی قفل دستگاه دور زده می‌شد
if (!$serial || !preg_match('/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/', $serial) || $machine === '') { header('Content-Type: application/json'); jsonResponse(['error' => 'سریال لازم است'], 400); }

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
if (empty($u['machine_id'])) $db->prepare('UPDATE ng_users SET machine_id=? WHERE id=?')->execute([$machine, $u['id']]);
elseif (!hash_equals((string)$u['machine_id'], $machine)) failSub('سریال روی دستگاه دیگری فعال است');

$used = (float)$u['upload'] + (float)$u['download'];
$total = (float)$u['total_traffic'];
$enforce = getSetting('enforce_quota', '1') === '1';

if ($enforce && $total > 0 && $used >= $total) { failSub('حجم شما تمام شده است. از ربات خرید کنید.'); }

/* ---- انتخاب لینک‌ها ---- */
$links = [];
$qs = $db->prepare('SELECT us.quota_bytes, us.used_bytes, s.link, s.name, s.enabled AS srv_enabled
                    FROM ng_user_servers us JOIN ng_servers s ON s.id = us.server_id
                    WHERE us.user_id = ? AND us.enabled = 1 ORDER BY us.id ASC');
$qs->execute([$u['id']]);
$assigned = $qs->fetchAll();

if ($assigned) {
    foreach ($assigned as $a) {
        if (!$a['srv_enabled']) continue;
        if ($enforce && (float)$a['quota_bytes'] > 0 && (float)$a['used_bytes'] >= (float)$a['quota_bytes']) continue;
        $links[] = $a['link'];
    }
} else {
    // سهمیه اختصاصی ندارد → سرورهای عمومی
    foreach ($db->query('SELECT link FROM ng_servers WHERE enabled = 1 ORDER BY sort_order ASC, id ASC')->fetchAll() as $r) {
        $links[] = $r['link'];
    }
}

if (!$links) { failSub('هیچ سرور فعالی با حجم باقی‌مانده برای شما وجود ندارد.'); }

$remain = $total > 0 ? max(0, $total - $used) : 0;
header('subscription-userinfo: upload=' . (int)$u['upload'] . '; download=' . (int)$u['download'] . '; total=' . (int)$total . '; expire=' . ($u['expire_at'] ? strtotime($u['expire_at']) : 0));
header('profile-title: base64:' . base64_encode('NetGozar'));
header('profile-update-interval: 1');
header('Content-Type: text/plain; charset=utf-8');
echo implode("\n", array_values(array_unique($links)));
exit;

function failSub($msg) {
    header('Content-Type: text/plain; charset=utf-8');
    header('subscription-userinfo: upload=0; download=0; total=0; expire=0');
    header('profile-title: base64:' . base64_encode('NetGozar - ' . $msg));
    http_response_code(200);
    echo "# NetGozar\n# " . $msg . "\n# https://netgozar.top\n";
    exit;
}