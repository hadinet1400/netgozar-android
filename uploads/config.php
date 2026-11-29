<?php
error_reporting(0);

define('DB_HOST', 'localhost');
define('DB_NAME', 'nwqmvtim_net');
define('DB_USER', 'nwqmvtim_net');
define('DB_PASS', 'Qaz363400!@#$00');
define('DB_CHARSET', 'utf8mb4');

define('API_VERSION', '1.0.0');
define('APP_NAME', 'NetGozar');
define('JWT_SECRET', 'nG7xK9mP2qR5wT8yA3bC6dE0fH4jL1oS');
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