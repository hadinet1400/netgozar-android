<?php
error_reporting(E_ALL);
ini_set('display_errors', '0');
require_once __DIR__ . '/../config.php';
require_once __DIR__ . '/ratelimit.php';

const GB = 1073741824;
const MAX_REPORT = 5 * GB;   // سقف هر گزارش

ngRateLimit('usage-ip:' . ngClientIp(), 60, 60);
$in = json_decode(file_get_contents('php://input'), true) ?: $_POST;
$serial  = strtoupper(trim($in['serial'] ?? ''));
$machine = trim($in['machine_id'] ?? '');
$up      = (int)($in['upload'] ?? 0);
$down    = (int)($in['download'] ?? 0);
$serverId = (int)($in['server_id'] ?? 0);

if (!preg_match('/^NG-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/', $serial) || $machine === '') jsonResponse(['error' => 'درخواست نامعتبر'], 400);
if ($up < 0 || $down < 0) jsonResponse(['error' => 'مقدار نامعتبر'], 400);
ngRateLimit('usage-s:' . $serial, 12, 600);

$db = getDb();
$st = $db->prepare('SELECT * FROM ng_users WHERE serial_key = ?');
$st->execute([$serial]);
$u = $st->fetch();
// فقط دستگاهی که سریال روی آن فعال شده می‌تواند مصرف گزارش کند (جلوگیری از خالی‌کردن حجم دیگران)
if (!$u || empty($u['machine_id']) || !hash_equals((string)$u['machine_id'], $machine)) jsonResponse(['error' => 'درخواست نامعتبر'], 403);
if ($u['status'] !== 'active') jsonResponse(['error' => 'اشتراک فعال نیست'], 403);

// سقف واقعاً روی مقدارِ ثبت‌شده اعمال می‌شود (قبلاً فقط روی $delta بود)
$delta = $up + $down;
if ($delta > MAX_REPORT) { $f = MAX_REPORT / $delta; $up = (int)floor($up * $f); $down = (int)floor($down * $f); $delta = $up + $down; }
if ($delta > 0) {
    $db->prepare('UPDATE ng_users SET upload = upload + ?, download = download + ? WHERE id = ?')->execute([$up, $down, $u['id']]);
    $db->prepare('INSERT INTO ng_usage_reports (user_id, bytes) VALUES (?,?)')->execute([$u['id'], $delta]);
    if ($serverId) {
        $db->prepare('UPDATE ng_user_servers SET used_bytes = used_bytes + ? WHERE user_id = ? AND server_id = ?')->execute([$delta, $u['id'], $serverId]);
    } else {
        $db->prepare('UPDATE ng_user_servers SET used_bytes = used_bytes + ? WHERE user_id = ? AND enabled = 1')->execute([$delta, $u['id']]);
    }
}

$fresh = $db->prepare('SELECT upload, download, total_traffic, status, expire_at FROM ng_users WHERE id = ?');
$fresh->execute([$u['id']]);
$n = $fresh->fetch();
$used = (float)$n['upload'] + (float)$n['download'];
$total = (float)$n['total_traffic'];
$exhausted = ($total > 0 && $used >= $total);

if ($exhausted && getSetting('enforce_quota', '1') === '1') {
    $db->prepare('UPDATE ng_user_servers SET enabled = 0 WHERE user_id = ?')->execute([$u['id']]);
}

jsonResponse(['ok' => true, 'used' => $used, 'total' => $total, 'remain' => max(0, $total - $used),
    'exhausted' => $exhausted, 'status' => $n['status'], 'expire_at' => $n['expire_at']]);