<?php
error_reporting(E_ALL);
ini_set('display_errors', '0');
ob_start();
register_shutdown_function(function () {
    $e = error_get_last();
    if ($e && in_array($e['type'], array(E_ERROR, E_PARSE, E_CORE_ERROR, E_COMPILE_ERROR), true)) {
        while (ob_get_level() > 0) ob_end_clean();
        if (!headers_sent()) { http_response_code(500); header('Content-Type: application/json; charset=utf-8'); header('Access-Control-Allow-Origin: *'); }
        echo json_encode(array('error' => 'FATAL: ' . $e['message']), JSON_UNESCAPED_UNICODE);
    }
});
try { if (is_file(__DIR__ . '/../config.php')) require_once __DIR__ . '/../config.php'; } catch (Throwable $e) {}

function cDb(): PDO {
    static $db = null;
    if ($db !== null) return $db;
    if (function_exists('getDb')) { try { $db = getDb(); $db->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION); $db->setAttribute(PDO::ATTR_DEFAULT_FETCH_MODE, PDO::FETCH_ASSOC); $db->query('SELECT 1')->fetch(); return $db; } catch (Throwable $e) { $db = null; } }
    $f = __DIR__ . '/../cache/db.json';
    if (!is_file($f)) throw new RuntimeException('دیتابیس در دسترس نیست — fix.php را باز کنید.');
    $c = json_decode((string)file_get_contents($f), true);
    $db = new PDO('mysql:host=' . $c['host'] . ';dbname=' . $c['name'] . ';charset=utf8mb4', $c['user'], $c['pass'], array(PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION, PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC));
    return $db;
}
function cQ($s, $p = array()) { $x = cDb()->prepare($s); $x->execute($p); return $x; }
function cBody(): array { static $b = null; if ($b !== null) return $b; $r = file_get_contents('php://input'); $j = ($r !== '' && $r !== false) ? json_decode($r, true) : null; $b = is_array($j) ? $j : (is_array($_POST) ? $_POST : array()); return $b; }
function cHead() { if (headers_sent()) return; header('Content-Type: application/json; charset=utf-8'); header('Cache-Control: no-store'); header('Access-Control-Allow-Origin: *'); header('Access-Control-Allow-Headers: Content-Type, Authorization, X-NG-Token'); header('Access-Control-Allow-Methods: GET, POST, OPTIONS'); }
function cJson($d, $c = 200) { while (ob_get_level() > 0) ob_end_clean(); cHead(); http_response_code((int)$c); echo json_encode($d, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES); exit; }
function cStr($a, $k, $d = '') { return isset($a[$k]) ? trim((string)$a[$k]) : $d; }
function cSecret() { $r = cQ('SELECT value FROM ng_settings WHERE key_name=? LIMIT 1', array('_auth_secret'))->fetch(); if (!$r || strlen(trim($r['value'])) < 32) throw new RuntimeException('کلید نشست نیست'); return trim($r['value']); }
function cToken() {
    if (!empty($_GET['token'])) return (string)$_GET['token'];
    $b = cBody(); if (!empty($b['token'])) return (string)$b['token'];
    if (!empty($_SERVER['HTTP_X_NG_TOKEN'])) return trim($_SERVER['HTTP_X_NG_TOKEN']);
    foreach (array('HTTP_AUTHORIZATION', 'REDIRECT_HTTP_AUTHORIZATION') as $k) if (!empty($_SERVER[$k]) && preg_match('/Bearer\s+(\S+)/i', $_SERVER[$k], $m)) return $m[1];
    if (!empty($_COOKIE['ng_token'])) return (string)$_COOKIE['ng_token'];
    return '';
}
function cAuth() {
    $t = cToken(); if ($t === '' || strpos($t, '.') === false) return null;
    $p = explode('.', $t, 2); if (count($p) !== 2) return null;
    try { if (!hash_equals(hash_hmac('sha256', $p[0], cSecret()), $p[1])) return null; } catch (Throwable $e) { return null; }
    $d = json_decode((string)base64_decode(strtr($p[0], '-_', '+/')), true);
    if (!is_array($d) || empty($d['u']) || (int)($d['e'] ?? 0) < time()) return null;
    return $d['u'];
}
function cRequire() { $u = cAuth(); if (!$u) cJson(array('error' => 'نیاز به ورود', 'code' => 'AUTH'), 401); return $u; }
function cDir() { $d = __DIR__ . '/../core/files'; if (!is_dir($d)) @mkdir($d, 0775, true); $h = $d . '/.htaccess'; if (!is_file($h)) @file_put_contents($h, "Require all denied\nDeny from all\n"); return $d; }
function cSet($k, $v) { $n = (int)cQ('SELECT COUNT(*) FROM ng_settings WHERE key_name=?', array($k))->fetchColumn(); if ($n > 1) cQ('DELETE FROM ng_settings WHERE key_name=? LIMIT ' . ($n - 1), array($k)); if ($n >= 1) cQ('UPDATE ng_settings SET value=? WHERE key_name=?', array($v, $k)); else cQ('INSERT INTO ng_settings (key_name,value) VALUES (?,?)', array($k, $v)); }
function cGet($k, $d = '') { $r = cQ('SELECT value FROM ng_settings WHERE key_name=? LIMIT 1', array($k))->fetch(); return $r ? (string)$r['value'] : $d; }
function cBaseUrl() { $s = (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off') || (($_SERVER['HTTP_X_FORWARDED_PROTO'] ?? '') === 'https') ? 'https' : 'http'; $h = $_SERVER['HTTP_HOST'] ?? 'localhost'; $p = rtrim(str_replace('\\', '/', dirname($_SERVER['SCRIPT_NAME'] ?? '/api/routes')), '/'); return $s . '://' . $h . $p; }
function cList() { $out = array(); foreach (glob(cDir() . '/*/meta.json') ?: array() as $m) { $j = json_decode((string)@file_get_contents($m), true); if (is_array($j)) $out[] = $j; } usort($out, function ($a, $b) { return ($b['added'] ?? 0) <=> ($a['added'] ?? 0); }); return $out; }
function cStore($bin, $version, $source) {
    if (strlen($bin) < 1024 || substr($bin, 0, 2) !== 'MZ') throw new RuntimeException('فایل معتبر xray.exe نیست (PE/MZ نیست).');
    $sha = hash('sha256', $bin); $dir = cDir() . '/' . $sha;
    if (!is_dir($dir)) @mkdir($dir, 0775, true);
    file_put_contents($dir . '/xray.exe', $bin, LOCK_EX);
    $meta = array('sha256' => $sha, 'version' => $version ?: 'unknown', 'size' => strlen($bin), 'source' => $source, 'added' => time());
    file_put_contents($dir . '/meta.json', json_encode($meta, JSON_UNESCAPED_SLASHES), LOCK_EX);
    return $meta;
}
function cActivate($sha) {
    $dir = cDir() . '/' . $sha; $mf = $dir . '/meta.json';
    if (!preg_match('/^[a-f0-9]{64}$/', $sha) || !is_file($mf)) throw new RuntimeException('هسته یافت نشد.');
    $m = json_decode((string)file_get_contents($mf), true);
    $m['url'] = cBaseUrl() . '/core.php?action=get&sha=' . $sha;
    cSet('app_core', json_encode($m, JSON_UNESCAPED_SLASHES));
    return $m;
}

cHead();
if (($_SERVER['REQUEST_METHOD'] ?? '') === 'OPTIONS') { http_response_code(204); exit; }
$action = (string)($_GET['action'] ?? '');

/* public: stream core for the app */
if ($action === 'get') {
    $sha = preg_replace('/[^a-f0-9]/', '', (string)($_GET['sha'] ?? ''));
    if ($sha === '') { $a = json_decode(cGet('app_core', '{}'), true); $sha = is_array($a) ? ($a['sha256'] ?? '') : ''; }
    $f = cDir() . '/' . $sha . '/xray.exe';
    if ($sha === '' || !is_file($f)) { http_response_code(404); header('Content-Type: text/plain'); echo 'core not found'; exit; }
    while (ob_get_level() > 0) ob_end_clean();
    header('Content-Type: application/octet-stream');
    header('Content-Length: ' . filesize($f));
    header('Content-Disposition: attachment; filename="xray.exe"');
    header('Cache-Control: public, max-age=31536000, immutable');
    header('X-Core-Sha256: ' . $sha);
    readfile($f); exit;
}
if ($action === 'manifest') {
    $a = json_decode(cGet('app_core', '{}'), true);
    cJson(array('ok' => true, 'core' => is_array($a) ? $a : null, 'auto' => cGet('app_core_auto', '1') === '1'));
}

$admin = cRequire();
try {
    switch ($action) {
        case 'status': {
            $active = json_decode(cGet('app_core', '{}'), true);
            cJson(array('ok' => true, 'cores' => cList(), 'active' => is_array($active) ? $active : null,
                'auto' => cGet('app_core_auto', '1') === '1', 'maxUpload' => 64 * 1024 * 1024,
                'manifestUrl' => cBaseUrl() . '/core.php?action=manifest', 'dirWritable' => is_writable(cDir())));
        }
        case 'upload': {
            $b = cBody(); $data = cStr($b, 'data');
            if ($data === '') cJson(array('error' => 'داده خالی است'), 400);
            if (strpos($data, 'base64,') !== false) $data = substr($data, strpos($data, 'base64,') + 7);
            $bin = base64_decode($data, true);
            if ($bin === false) cJson(array('error' => 'base64 نامعتبر'), 400);
            if (strlen($bin) > 64 * 1024 * 1024) cJson(array('error' => 'حجم بیش از ۶۴MB'), 413);
            $m = cStore($bin, cStr($b, 'version'), 'upload');
            if (!empty($b['activate'])) $m = cActivate($m['sha256']);
            cJson(array('success' => true, 'core' => $m));
        }
        case 'fetch-url': {
            $b = cBody(); $url = cStr($b, 'url');
            if (!preg_match('/^https?:\/\//i', $url)) cJson(array('error' => 'آدرس نامعتبر'), 400);
            if (!function_exists('curl_init')) cJson(array('error' => 'cURL فعال نیست'), 500);
            $ch = curl_init($url);
            curl_setopt_array($ch, array(CURLOPT_RETURNTRANSFER => true, CURLOPT_FOLLOWLOCATION => true, CURLOPT_MAXREDIRS => 5, CURLOPT_TIMEOUT => 180, CURLOPT_CONNECTTIMEOUT => 15, CURLOPT_SSL_VERIFYPEER => true, CURLOPT_USERAGENT => 'NetGozar-CoreFetcher', CURLOPT_ENCODING => ''));
            $bin = curl_exec($ch); $err = curl_error($ch); $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE); curl_close($ch);
            if ($bin === false || $code >= 400) cJson(array('error' => 'دانلود ناموفق: ' . ($err ?: 'HTTP ' . $code)), 502);
            if (strlen($bin) > 64 * 1024 * 1024) cJson(array('error' => 'حجم بیش از ۶۴MB'), 413);
            $m = cStore($bin, cStr($b, 'version'), $url);
            if (!isset($b['activate']) || $b['activate']) $m = cActivate($m['sha256']);
            cJson(array('success' => true, 'core' => $m));
        }
        case 'activate': { $m = cActivate(cStr(cBody(), 'sha256')); cJson(array('success' => true, 'core' => $m)); }
        case 'auto': { cSet('app_core_auto', !empty(cBody()['enabled']) ? '1' : '0'); cJson(array('success' => true)); }
        case 'delete': {
            $sha = preg_replace('/[^a-f0-9]/', '', cStr(cBody(), 'sha256'));
            $a = json_decode(cGet('app_core', '{}'), true);
            if (is_array($a) && ($a['sha256'] ?? '') === $sha) cJson(array('error' => 'هستهٔ فعال قابل حذف نیست — ابتدا دیگری را فعال کنید.'), 400);
            $d = cDir() . '/' . $sha;
            if (is_dir($d)) { @unlink($d . '/xray.exe'); @unlink($d . '/meta.json'); @rmdir($d); }
            cJson(array('success' => true));
        }
        case 'clear-active': { cSet('app_core', '{}'); cJson(array('success' => true)); }
        default: cJson(array('error' => 'اکشن نامعتبر: ' . $action), 400);
    }
} catch (Throwable $e) { cJson(array('error' => $e->getMessage()), 400); }