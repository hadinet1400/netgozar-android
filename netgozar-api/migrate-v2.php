<?php
/**
 * migrate-v2.php — افزودن ستون‌های لازم برای تخصیص واقعی سرور
 *
 * اجرا: از پنل مدیر وارد شوید و آدرس /netgozar-api/migrate-v2.php?token=<توکن> را باز کنید
 * یا از خط فرمان: php migrate-v2.php
 * این اسکریپت idempotent است؛ اجرای دوباره خطری ندارد.
 */
error_reporting(E_ALL);
ini_set('display_errors', '0');
header('Content-Type: application/json; charset=utf-8');

require_once __DIR__ . '/config.php';

/* ---------- احراز هویت ---------- */
$isCli = (PHP_SAPI === 'cli');
if (!$isCli) {
    $t = '';
    if (!empty($_GET['token'])) $t = trim((string)$_GET['token']);
    if ($t === '' && !empty($_SERVER['HTTP_X_NG_TOKEN'])) $t = trim((string)$_SERVER['HTTP_X_NG_TOKEN']);
    if ($t === '' && !empty($_SERVER['HTTP_AUTHORIZATION']) && preg_match('/Bearer\s+(\S+)/i', $_SERVER['HTTP_AUTHORIZATION'], $m)) $t = $m[1];
    $ok = false;
    if ($t !== '' && strpos($t, '.') !== false) {
        [$p, $sig] = explode('.', $t, 2);
        try {
            $r = getDb()->prepare('SELECT value FROM ng_settings WHERE key_name=? LIMIT 1');
            $r->execute(['_auth_secret']);
            $row = $r->fetch();
            $secret = $row ? trim((string)$row['value']) : '';
            if (strlen($secret) >= 32 && hash_equals(hash_hmac('sha256', $p, $secret), $sig)) {
                $d = json_decode((string)base64_decode(strtr($p, '-_', '+/')), true);
                $ok = is_array($d) && !empty($d['u']) && (int)($d['e'] ?? 0) >= time();
            }
        } catch (Throwable $e) {}
    }
    if (!$ok) {
        http_response_code(401);
        echo json_encode(['error' => 'نیاز به ورود مدیر — با ?token=<توکن پنل> اجرا کنید.'], JSON_UNESCAPED_UNICODE);
        exit;
    }
}

$db = getDb();
$report = ['columns' => [], 'tables' => [], 'settings' => [], 'errors' => []];

function hasTable(PDO $db, string $t): bool
{
    try { $s = $db->prepare('SHOW TABLES LIKE ?'); $s->execute([$t]); return (bool)$s->fetch(); }
    catch (Throwable $e) { return false; }
}
function hasCol(PDO $db, string $t, string $c): bool
{
    try { $s = $db->prepare('SHOW COLUMNS FROM `' . $t . '` LIKE ?'); $s->execute([$c]); return (bool)$s->fetch(); }
    catch (Throwable $e) { return false; }
}
function hasIndex(PDO $db, string $t, string $i): bool
{
    try { $s = $db->prepare('SHOW INDEX FROM `' . $t . '` WHERE Key_name = ?'); $s->execute([$i]); return (bool)$s->fetch(); }
    catch (Throwable $e) { return false; }
}

/* ---------- ng_user_servers ---------- */
if (!hasTable($db, 'ng_user_servers')) {
    try {
        $db->exec("CREATE TABLE ng_user_servers (
            id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
            user_id INT UNSIGNED NOT NULL,
            server_id INT UNSIGNED NOT NULL,
            quota_bytes BIGINT NOT NULL DEFAULT 0,
            used_bytes BIGINT NOT NULL DEFAULT 0,
            enabled TINYINT(1) NOT NULL DEFAULT 1,
            created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
            UNIQUE KEY uniq_user_server (user_id, server_id),
            KEY idx_server (server_id),
            KEY idx_user (user_id)
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
        $report['tables'][] = 'ng_user_servers (ساخته شد)';
    } catch (Throwable $e) { $report['errors'][] = 'create ng_user_servers: ' . $e->getMessage(); }
} else {
    $report['tables'][] = 'ng_user_servers (موجود)';
}

$addToUserServers = [
    'panel_client_id' => "VARCHAR(190) NOT NULL DEFAULT ''",
    'link'            => "MEDIUMTEXT NULL",
    'state'           => "VARCHAR(16) NOT NULL DEFAULT 'active'",
    'expire_at'       => "DATETIME NULL",
    'last_sync'       => "DATETIME NULL",
];
foreach ($addToUserServers as $col => $def) {
    if (hasCol($db, 'ng_user_servers', $col)) { $report['columns'][] = "ng_user_servers.$col (موجود)"; continue; }
    try { $db->exec("ALTER TABLE ng_user_servers ADD COLUMN `$col` $def"); $report['columns'][] = "ng_user_servers.$col (ساخته شد)"; }
    catch (Throwable $e) { $report['errors'][] = "ng_user_servers.$col: " . $e->getMessage(); }
}
if (!hasIndex($db, 'ng_user_servers', 'idx_server_state')) {
    try { $db->exec('ALTER TABLE ng_user_servers ADD INDEX idx_server_state (server_id, state)'); $report['columns'][] = 'idx_server_state (ساخته شد)'; }
    catch (Throwable $e) { $report['errors'][] = 'idx_server_state: ' . $e->getMessage(); }
}

/* ---------- ng_servers ---------- */
$addToServers = [
    'panel_type'    => "VARCHAR(20) NOT NULL DEFAULT 'static'",
    'panel_url'     => "VARCHAR(255) NOT NULL DEFAULT ''",
    'panel_user'    => "VARCHAR(120) NOT NULL DEFAULT ''",
    'panel_pass'    => "VARCHAR(255) NOT NULL DEFAULT ''",
    'panel_token'   => "TEXT NULL",
    'panel_inbound' => "VARCHAR(120) NOT NULL DEFAULT ''",
    'panel_flow'    => "VARCHAR(40) NOT NULL DEFAULT ''",
    'panel_host'    => "VARCHAR(190) NOT NULL DEFAULT ''",
];
foreach ($addToServers as $col => $def) {
    if (hasCol($db, 'ng_servers', $col)) { $report['columns'][] = "ng_servers.$col (موجود)"; continue; }
    try { $db->exec("ALTER TABLE ng_servers ADD COLUMN `$col` $def"); $report['columns'][] = "ng_servers.$col (ساخته شد)"; }
    catch (Throwable $e) { $report['errors'][] = "ng_servers.$col: " . $e->getMessage(); }
}

/* ---------- تنظیمات پیش‌فرض ---------- */
$defaults = [
    'trial_traffic_gb'  => '1',
    'trial_days'        => '30',
    'trial_auto_assign' => '1',
    'panel_sync_key'    => bin2hex(random_bytes(16)),
];
foreach ($defaults as $k => $v) {
    try {
        $s = $db->prepare('SELECT COUNT(*) c FROM ng_settings WHERE key_name = ?');
        $s->execute([$k]);
        if ((int)$s->fetch()['c'] === 0) {
            $db->prepare('INSERT INTO ng_settings (key_name, value) VALUES (?, ?)')->execute([$k, $v]);
            $report['settings'][] = "$k = $v (ثبت شد)";
        } else {
            $report['settings'][] = "$k (موجود)";
        }
    } catch (Throwable $e) { $report['errors'][] = "setting $k: " . $e->getMessage(); }
}

$report['ok'] = empty($report['errors']);
echo json_encode($report, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_PRETTY_PRINT);
