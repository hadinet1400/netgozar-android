<?php
/**
 * routes/usage.php — گزارش مصرف
 *
 * برای کاربرانی که روی پنل کلاینت واقعی دارند، عدد معتبر همان مصرف پنل است؛
 * گزارش خود نرم‌افزار فقط برای نمایش ذخیره می‌شود تا سهمیه دوبار کم نشود.
 */
error_reporting(E_ALL);
ini_set('display_errors', '0');
require_once __DIR__ . '/../config.php';
require_once __DIR__ . '/ratelimit.php';
require_once __DIR__ . '/../services/PanelService.php';
ngEnsureSchema();

const GB = 1073741824;
const MAX_REPORT = 5 * GB;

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
if (!$u || empty($u['machine_id']) || !hash_equals((string)$u['machine_id'], $machine)) jsonResponse(['error' => 'درخواست نامعتبر'], 403);
if ($u['status'] !== 'active') jsonResponse(['error' => 'اشتراک فعال نیست'], 403);

/* ---- آیا کاربر کلاینت واقعی روی پنل دارد؟ ---- */
$as = $db->prepare("SELECT * FROM ng_user_servers WHERE user_id = ? AND state = 'active' ORDER BY id ASC LIMIT 1");
$as->execute([(int)$u['id']]);
$assignment = $as->fetch();
$panelBacked = $assignment && !empty($assignment['panel_client_id']);

if ($panelBacked) {
    // همگام‌سازی حداکثر هر ۳۰ ثانیه تا فشار روی پنل کم بماند
    $needSync = empty($assignment['last_sync']) || (time() - strtotime($assignment['last_sync'])) >= 30;
    if ($needSync) {
        try {
            $ss = $db->prepare('SELECT * FROM ng_servers WHERE id = ?');
            $ss->execute([(int)$assignment['server_id']]);
            $srv = $ss->fetch();
            if ($srv) {
                $pu = PanelService::make($srv)->usage((string)$assignment['panel_client_id']);
                $used = (int)$pu['used'];
                $quota = (int)($pu['quota'] ?: $assignment['quota_bytes']);
                $enabled = $pu['enabled'] ? 1 : 0;
                if ($quota > 0 && $used >= $quota) $enabled = 0;
                $db->prepare('UPDATE ng_user_servers SET used_bytes = ?, quota_bytes = ?, enabled = ?, last_sync = NOW() WHERE id = ?')
                   ->execute([$used, $quota, $enabled, (int)$assignment['id']]);
                $db->prepare('UPDATE ng_users SET upload = 0, download = ? WHERE id = ?')->execute([$used, (int)$u['id']]);
            }
        } catch (Throwable $e) {
            // اگر پنل در دسترس نبود، از آخرین عدد ذخیره‌شده استفاده می‌کنیم
        }
    }

    $f = $db->prepare('SELECT upload, download, total_traffic, status, expire_at FROM ng_users WHERE id = ?');
    $f->execute([(int)$u['id']]);
    $n = $f->fetch();
    $a = $db->prepare('SELECT COALESCE(SUM(used_bytes),0) used, COALESCE(SUM(quota_bytes),0) quota FROM ng_user_servers WHERE user_id = ? AND state = ?');
    $a->execute([(int)$u['id'], 'active']);
    $agg = $a->fetch();

    $used = (int)$agg['used'];
    $total = (int)$n['total_traffic'];
    $exhausted = ($total > 0 && $used >= $total);

    jsonResponse(['ok' => true, 'used' => $used, 'total' => $total, 'remain' => max(0, $total - $used),
        'exhausted' => $exhausted, 'status' => $n['status'], 'expire_at' => $n['expire_at'], 'source' => 'panel']);
}

/* ---- سرور استاتیک: رفتار قبلی (گزارش خود نرم‌افزار) ---- */
$delta = $up + $down;
if ($delta > MAX_REPORT) { $f = MAX_REPORT / $delta; $up = (int)floor($up * $f); $down = (int)floor($down * $f); $delta = $up + $down; }
if ($delta > 0) {
    $db->prepare('UPDATE ng_users SET upload = upload + ?, download = download + ? WHERE id = ?')->execute([$up, $down, $u['id']]);
    try { $db->prepare('INSERT INTO ng_usage_reports (user_id, bytes) VALUES (?,?)')->execute([$u['id'], $delta]); } catch (Throwable $e) {}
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
    'exhausted' => $exhausted, 'status' => $n['status'], 'expire_at' => $n['expire_at'], 'source' => 'client']);
