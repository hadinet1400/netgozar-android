<?php
error_reporting(0);

define('DB_HOST', 'localhost');
define('DB_NAME', 'YOUR_DB_NAME');
define('DB_USER', 'YOUR_DB_USER');
define('DB_PASS', 'YOUR_DB_PASSWORD');
define('DB_CHARSET', 'utf8mb4');

define('API_VERSION', '1.0.0');
define('APP_NAME', 'NetGozar');
define('JWT_SECRET', 'CHANGE_ME_TO_RANDOM_32_CHARS');
define('ADMIN_SESSION_LIFETIME', 86400);
define('BALE_BOT_TOKEN_FALLBACK', '');

function getDb() {
    static $pdo = null;
    if ($pdo === null) {
        $dsn = 'mysql:host=' . DB_HOST . ';dbname=' . DB_NAME . ';charset=' . DB_CHARSET;
        $pdo = new PDO($dsn, DB_USER, DB_PASS, array(
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
            PDO::ATTR_EMULATE_PREPARES => false
        ));
    }
    return $pdo;
}

function getSetting($key, $default = '') {
    try {
        $stmt = getDb()->prepare('SELECT value FROM ng_settings WHERE key_name = ?');
        $stmt->execute(array($key));
        $row = $stmt->fetch();
        return $row ? $row['value'] : $default;
    } catch (Exception $e) {
        return $default;
    }
}

function setSetting($key, $value) {
    $db = getDb();
    $stmt = $db->prepare('INSERT INTO ng_settings (key_name, value) VALUES (?, ?) ON DUPLICATE KEY UPDATE value = VALUES(value)');
    $stmt->execute(array($key, $value));
}

/* ------------------------------------------------------------------
 *  نگهبان اسکیما — ستون‌های لازم برای تخصیص واقعی سرور
 *  یک بار در هر درخواست بررسی می‌شود و نتیجه در cache علامت می‌خورد.
 * ------------------------------------------------------------------ */
function ngHasColumn($table, $col) {
    static $cache = array();
    $k = $table . '.' . $col;
    if (isset($cache[$k])) return $cache[$k];
    try {
        $s = getDb()->prepare('SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?');
        $s->execute(array($table, $col));
        return $cache[$k] = ((int)$s->fetchColumn() > 0);
    } catch (Throwable $e) { return $cache[$k] = false; }
}

function ngEnsureSchema() {
    static $done = null;
    if ($done !== null) return $done;
    $flag = __DIR__ . '/cache/schema_v2.ok';
    if (is_file($flag)) return $done = true;
    try {
        $db = getDb();
        $cols = array(
            'ng_servers' => array(
                'panel_type'    => "VARCHAR(20) NOT NULL DEFAULT 'static'",
                'panel_url'     => "VARCHAR(255) NOT NULL DEFAULT ''",
                'panel_user'    => "VARCHAR(120) NOT NULL DEFAULT ''",
                'panel_pass'    => "VARCHAR(255) NOT NULL DEFAULT ''",
                'panel_token'   => "TEXT NULL",
                'panel_inbound' => "VARCHAR(120) NOT NULL DEFAULT ''",
                'panel_flow'    => "VARCHAR(40) NOT NULL DEFAULT ''",
                'panel_host'    => "VARCHAR(190) NOT NULL DEFAULT ''",
            ),
            'ng_user_servers' => array(
                'panel_client_id' => "VARCHAR(190) NOT NULL DEFAULT ''",
                'link'            => "MEDIUMTEXT NULL",
                'state'           => "VARCHAR(16) NOT NULL DEFAULT 'active'",
                'expire_at'       => "DATETIME NULL",
                'last_sync'       => "DATETIME NULL",
            ),
        );
        foreach ($cols as $table => $defs) {
            foreach ($defs as $c => $def) {
                if (!ngHasColumn($table, $c)) $db->exec("ALTER TABLE `$table` ADD COLUMN `$c` $def");
            }
        }
        $dir = __DIR__ . '/cache';
        if (!is_dir($dir)) @mkdir($dir, 0755, true);
        @file_put_contents($flag, date('c'));
        return $done = true;
    } catch (Throwable $e) {
        return $done = false;
    }
}

function jsonResponse($data, $code = 200) {
    http_response_code($code);
    header('Content-Type: application/json; charset=utf-8');
    header('Access-Control-Allow-Origin: *');
    header('Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS');
    header('Access-Control-Allow-Headers: Content-Type, Authorization');
    echo json_encode($data, JSON_UNESCAPED_UNICODE);
    exit;
}

function logAction($userId, $action, $detail = null) {
    try {
        $ip = isset($_SERVER['REMOTE_ADDR']) ? $_SERVER['REMOTE_ADDR'] : '0.0.0.0';
        $stmt = getDb()->prepare('INSERT INTO ng_logs (user_id, action, detail, ip_address) VALUES (?, ?, ?, ?)');
        $stmt->execute(array($userId, $action, $detail, $ip));
    } catch (Exception $e) {
        // silent
    }
}

if ($_SERVER['REQUEST_METHOD'] === 'OPTIONS') {
    http_response_code(204);
    header('Access-Control-Allow-Origin: *');
    header('Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS');
    header('Access-Control-Allow-Headers: Content-Type, Authorization');
    exit;
}