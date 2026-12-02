<?php
/**
 * routes/notices.php — اعلان‌های رسمی برای برنامهٔ NetGozar
 *
 * GET ?action=list  → { ok, notices: [...] }
 *
 * شکل هر اعلان همان چیزی است که core/notices.js در برنامه انتظار دارد:
 *   id, kind, title{fa,en}, body{fa,en}, severity, media{kind,url,sha256},
 *   payload{...}, pinned, startsAt, expiresAt, createdAt, audience
 */
error_reporting(E_ALL);
ini_set('display_errors', '0');
ob_start();

register_shutdown_function(function () {
    $e = error_get_last();
    if ($e && in_array($e['type'], array(E_ERROR, E_PARSE, E_CORE_ERROR, E_COMPILE_ERROR), true)) {
        while (ob_get_level() > 0) ob_end_clean();
        if (!headers_sent()) { http_response_code(500); header('Content-Type: application/json; charset=utf-8'); }
        echo json_encode(array('ok' => false, 'notices' => array()), JSON_UNESCAPED_UNICODE);
    }
});

try { if (is_file(__DIR__ . '/../config.php')) require_once __DIR__ . '/../config.php'; } catch (Throwable $e) {}

function ntOut(array $d, $code = 200)
{
    while (ob_get_level() > 0) ob_end_clean();
    if (!headers_sent()) {
        http_response_code($code);
        header('Content-Type: application/json; charset=utf-8');
        header('Access-Control-Allow-Origin: *');
        header('Cache-Control: no-store');
        header('X-Content-Type-Options: nosniff');
    }
    echo json_encode($d, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function ntDb()
{
    static $d = null;
    if ($d !== null) return $d;
    if (function_exists('getDb')) { $d = getDb(); return $d; }
    $f = __DIR__ . '/../cache/db.json';
    if (!is_file($f)) throw new RuntimeException('DB unavailable');
    $c = json_decode((string)@file_get_contents($f), true);
    $d = new PDO('mysql:host=' . $c['host'] . ';dbname=' . $c['name'] . ';charset=utf8mb4', $c['user'], $c['pass'], array(
        PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
        PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC
    ));
    return $d;
}

/** ساخت جدول در اولین اجرا (ایمن و تکرارپذیر) */
function ntSchema()
{
    static $done = false;
    if ($done) return;
    $done = true;
    try {
        ntDb()->exec("CREATE TABLE IF NOT EXISTS ng_notices (
            id INT AUTO_INCREMENT PRIMARY KEY,
            kind VARCHAR(16) NOT NULL DEFAULT 'text',
            severity VARCHAR(12) NOT NULL DEFAULT 'info',
            title_fa VARCHAR(190) NOT NULL DEFAULT '',
            title_en VARCHAR(190) NOT NULL DEFAULT '',
            body_fa TEXT NULL,
            body_en TEXT NULL,
            media_kind VARCHAR(8) NOT NULL DEFAULT '',
            media_url VARCHAR(500) NOT NULL DEFAULT '',
            media_sha256 CHAR(64) NOT NULL DEFAULT '',
            payload TEXT NULL,
            audience VARCHAR(16) NOT NULL DEFAULT 'all',
            pinned TINYINT NOT NULL DEFAULT 0,
            active TINYINT NOT NULL DEFAULT 1,
            starts_at INT NULL,
            expires_at INT NULL,
            created_at INT NOT NULL DEFAULT 0,
            views INT NOT NULL DEFAULT 0
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");
    } catch (Throwable $e) {}
}

function ntRow(array $r)
{
    $payload = array();
    if (!empty($r['payload'])) { $j = json_decode((string)$r['payload'], true); if (is_array($j)) $payload = $j; }
    return array(
        'id'        => (int)$r['id'],
        'kind'      => (string)$r['kind'],
        'severity'  => (string)$r['severity'],
        'title'     => array('fa' => (string)$r['title_fa'], 'en' => (string)$r['title_en']),
        'body'      => array('fa' => (string)$r['body_fa'], 'en' => (string)$r['body_en']),
        'media'     => $r['media_url'] !== '' ? array('kind' => $r['media_kind'] ?: 'image', 'url' => (string)$r['media_url'], 'sha256' => (string)$r['media_sha256']) : null,
        'payload'   => $payload,
        'audience'  => (string)$r['audience'],
        'pinned'    => (int)$r['pinned'] === 1,
        'startsAt'  => $r['starts_at'] !== null ? (int)$r['starts_at'] : null,
        'expiresAt' => $r['expires_at'] !== null ? (int)$r['expires_at'] : null,
        'createdAt' => (int)$r['created_at'],
    );
}


/** شناسه‌های دستگاه درخواست‌دهنده (برای اعلان «دستگاه خاص») */
function ntDeviceIds()
{
    $ids = array();
    foreach (array('_m', '_s', '_i', 'machine', 'serial', 'install') as $k) {
        $v = trim((string)(isset($_GET[$k]) ? $_GET[$k] : (isset($_POST[$k]) ? $_POST[$k] : '')));
        if ($v !== '') $ids[] = strtolower($v);
    }
    return $ids;
}

/** اعلان‌های «دستگاه خاص» فقط برای همان دستگاه برگردانده می‌شوند */
function ntFilterForDevice(array $list, array $ids)
{
    $out = array();
    foreach ($list as $n) {
        if ((string)(isset($n['audience']) ? $n['audience'] : '') !== 'device') { $out[] = $n; continue; }
        $t = strtolower(trim((string)(isset($n['payload']['target']) ? $n['payload']['target'] : '')));
        if ($t !== '' && in_array($t, $ids, true)) $out[] = $n;
    }
    return $out;
}

$action = (string)(isset($_GET['action']) ? $_GET['action'] : 'list');

try {
    if ($action !== 'list') ntOut(array('ok' => false, 'error' => 'اکشن نامعتبر'), 400);

    ntSchema();
    $db = ntDb();
    $now = time();

    // حداکثر ۳۰ اعلان فعال تا حجم پاسخ کوچک بماند
    $st = $db->prepare("SELECT * FROM ng_notices
        WHERE active = 1
          AND (starts_at IS NULL OR starts_at <= ?)
          AND (expires_at IS NULL OR expires_at > ?)
        ORDER BY pinned DESC, created_at DESC
        LIMIT 30");
    $st->execute(array($now, $now));

    $out = array();
    foreach ($st->fetchAll() as $r) $out[] = ntRow($r);
    // اعلان «دستگاه خاص» فقط به همان دستگاه داده می‌شود
    $out = ntFilterForDevice($out, ntDeviceIds());

    // شمارش بازدید (سبک و بی‌اثر روی سرعت)
    try {
        if ($out) {
            $ids = array_map(function ($n) { return (int)$n['id']; }, $out);
            $ph = implode(',', array_fill(0, count($ids), '?'));
            $db->prepare("UPDATE ng_notices SET views = views + 1 WHERE id IN ($ph)")->execute($ids);
        }
    } catch (Throwable $e) {}

    ntOut(array('ok' => true, 'notices' => $out, 'at' => $now));
} catch (Throwable $e) {
    ntOut(array('ok' => false, 'notices' => array(), 'error' => 'server error'), 200);
}
