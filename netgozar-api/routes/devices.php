<?php
error_reporting(E_ALL);
ini_set('display_errors', '0');

ob_start();
register_shutdown_function(function () {
    $e = error_get_last();
    if ($e && in_array($e['type'], array(E_ERROR, E_PARSE, E_CORE_ERROR, E_COMPILE_ERROR), true)) {
        while (ob_get_level() > 0) ob_end_clean();
        if (!headers_sent()) { http_response_code(500); header('Content-Type: application/json; charset=utf-8'); header('Access-Control-Allow-Origin: *'); }
        echo json_encode(array('error' => 'PHP FATAL: ' . $e['message'] . ' @ ' . basename($e['file']) . ':' . $e['line']), JSON_UNESCAPED_UNICODE);
    }
});

$dvCfgOk = false;
try { if (is_file(__DIR__ . '/../config.php')) { require_once __DIR__ . '/../config.php'; $dvCfgOk = true; } }
catch (Throwable $e) { $dvCfgOk = false; }

/* ---------------- helpers ---------------- */
function dvDb(): PDO {
    static $db = null;
    if ($db !== null) return $db;
    if (function_exists('getDb')) {
        try {
            $db = getDb();
            $db->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
            $db->setAttribute(PDO::ATTR_DEFAULT_FETCH_MODE, PDO::FETCH_ASSOC);
            $db->query('SELECT 1')->fetch();
            return $db;
        } catch (Throwable $e) { $db = null; }
    }
    $f = __DIR__ . '/../cache/db.json';
    if (!is_file($f)) throw new RuntimeException('config.php کار نمی‌کند و cache/db.json نیست — api/panel/fix.php را باز کنید.');
    $c = json_decode((string)file_get_contents($f), true);
    if (!is_array($c) || empty($c['name'])) throw new RuntimeException('cache/db.json نامعتبر است.');
    $db = new PDO('mysql:host=' . $c['host'] . ';dbname=' . $c['name'] . ';charset=utf8mb4', $c['user'], $c['pass'],
        array(PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION, PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC, PDO::ATTR_TIMEOUT => 8));
    return $db;
}
function dvQ($sql, array $p = array()) { $s = dvDb()->prepare($sql); $s->execute($p); return $s; }
function dvBody(): array {
    static $b = null;
    if ($b !== null) return $b;
    $raw = file_get_contents('php://input');
    $j = ($raw !== '' && $raw !== false) ? json_decode($raw, true) : null;
    $b = is_array($j) ? $j : (is_array($_POST) ? $_POST : array());
    return $b;
}
function dvHead() {
    if (headers_sent()) return;
    header('Content-Type: application/json; charset=utf-8');
    header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');
    header('Pragma: no-cache');
    header('X-Content-Type-Options: nosniff');
    header('Access-Control-Allow-Origin: *');
    header('Access-Control-Allow-Headers: Content-Type, Authorization, X-NG-Token');
    header('Access-Control-Allow-Methods: GET, POST, OPTIONS');
}
function dvJson($d, $code = 200) {
    while (ob_get_level() > 0) ob_end_clean();
    dvHead(); http_response_code((int)$code);
    echo json_encode($d, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}
function dvInt($v, $d = 0) { return is_numeric($v) ? (int)$v : (int)$d; }
function dvStr(array $a, $k, $d = '') { return isset($a[$k]) ? trim((string)$a[$k]) : $d; }
function dvIp() {
    foreach (array('HTTP_CF_CONNECTING_IP', 'HTTP_X_FORWARDED_FOR', 'REMOTE_ADDR') as $k)
        if (!empty($_SERVER[$k])) return trim(explode(',', $_SERVER[$k])[0]);
    return '';
}
function dvDir() {
    static $d = null;
    if ($d !== null) return $d;
    $d = __DIR__ . '/../cache';
    if (!is_dir($d)) @mkdir($d, 0775, true);
    if (!is_file($d . '/.htaccess')) @file_put_contents($d . '/.htaccess', "Require all denied\nDeny from all\n");
    return $d;
}
function dvTables(): array {
    static $t = null;
    if ($t !== null) return $t;
    $t = array();
    try { foreach (dvDb()->query('SHOW TABLES')->fetchAll(PDO::FETCH_NUM) as $r) $t[$r[0]] = true; } catch (Throwable $e) {}
    return $t;
}
function dvTable($n) { $t = dvTables(); return isset($t[$n]); }
function dvCols($t): array {
    static $c = array();
    if (isset($c[$t])) return $c[$t];
    $c[$t] = array();
    if (!dvTable($t)) return $c[$t];
    try { foreach (dvDb()->query('SHOW COLUMNS FROM `' . $t . '`')->fetchAll() as $r) $c[$t][$r['Field']] = true; } catch (Throwable $e) {}
    return $c[$t];
}
function dvCol($t, $c) { $x = dvCols($t); return isset($x[$c]); }
function dvCacheGet($k, $ttl) {
    $f = dvDir() . '/' . md5($k) . '.json';
    if (is_file($f) && time() - (int)filemtime($f) < $ttl) { $j = json_decode((string)@file_get_contents($f), true); if (is_array($j)) return $j; }
    return null;
}
function dvCacheSet($k, array $d) { @file_put_contents(dvDir() . '/' . md5($k) . '.json', json_encode($d, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES), LOCK_EX); }
function dvCacheFlush() { $g = glob(dvDir() . '/*.json'); if (is_array($g)) foreach ($g as $f) if (basename($f) !== 'db.json') @unlink($f); }

/* ---------------- auth: identical to admin.php ---------------- */
function dvSecret() {
    static $s = null;
    if ($s !== null) return $s;
    try {
        $r = dvQ('SELECT value FROM ng_settings WHERE key_name=? LIMIT 1', array('_auth_secret'))->fetch();
        if ($r && strlen(trim((string)$r['value'])) >= 32) { $s = trim((string)$r['value']); return $s; }
    } catch (Throwable $e) {}
    $f = dvDir() . '/auth.secret';
    if (is_file($f)) { $v = trim((string)@file_get_contents($f)); if (strlen($v) >= 32) { $s = $v; return $s; } }
    throw new RuntimeException('کلید نشست ساخته نشده — یک بار وارد پنل شوید یا fix.php را باز کنید.');
}
function dvUnB64($s) { return (string)base64_decode(strtr($s, '-_', '+/')); }
function dvTokenRead($t) {
    $t = trim((string)$t);
    if ($t === '' || strpos($t, '.') === false) return null;
    $p = explode('.', $t, 2);
    if (count($p) !== 2) return null;
    if (!hash_equals(hash_hmac('sha256', $p[0], dvSecret()), $p[1])) return null;
    $d = json_decode(dvUnB64($p[0]), true);
    if (!is_array($d) || empty($d['u']) || dvInt(isset($d['e']) ? $d['e'] : 0) < time()) return null;
    return $d;
}
function dvChannel() {
    if (!empty($_GET['token'])) return array('query', (string)$_GET['token']);
    $b = dvBody();
    if (!empty($b['token'])) return array('body', (string)$b['token']);
    if (!empty($_SERVER['HTTP_X_NG_TOKEN'])) return array('x-ng-token', trim($_SERVER['HTTP_X_NG_TOKEN']));
    foreach (array('HTTP_AUTHORIZATION', 'REDIRECT_HTTP_AUTHORIZATION') as $k)
        if (!empty($_SERVER[$k]) && preg_match('/Bearer\s+(\S+)/i', $_SERVER[$k], $m)) return array('authorization', $m[1]);
    if (function_exists('getallheaders')) {
        foreach ((array)getallheaders() as $k => $v) {
            $lk = strtolower((string)$k);
            if ($lk === 'x-ng-token') return array('x-ng-token', trim($v));
            if ($lk === 'authorization' && preg_match('/Bearer\s+(\S+)/i', $v, $m)) return array('authorization', $m[1]);
        }
    }
    if (!empty($_COOKIE['ng_token'])) return array('cookie', (string)$_COOKIE['ng_token']);
    return array('none', '');
}
function dvAdminCols(): array {
    dvDb()->exec("CREATE TABLE IF NOT EXISTS ng_admins (
        id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
        username VARCHAR(64) NOT NULL,
        pass_hash VARCHAR(255) NOT NULL DEFAULT '',
        created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
        last_login DATETIME NULL,
        UNIQUE KEY uniq_ng_admin_user (username)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    $c = dvCols('ng_admins');
    $u = 'username';
    foreach (array('username', 'user', 'user_name', 'name', 'login') as $x) if (isset($c[$x])) { $u = $x; break; }
    return array('u' => $u);
}
function dvAuth() {
    $ch = dvChannel();
    $d = dvTokenRead($ch[1]);
    if (!$d) return null;
    $ac = dvAdminCols();
    $row = dvQ('SELECT * FROM ng_admins WHERE `' . $ac['u'] . '`=? LIMIT 1', array((string)$d['u']))->fetch();
    if (!$row) return null;
    return array('id' => dvInt(isset($row['id']) ? $row['id'] : 0), 'username' => (string)$row[$ac['u']]);
}
function dvRequire() {
    try { $a = dvAuth(); }
    catch (Throwable $e) { dvJson(array('error' => $e->getMessage(), 'code' => 'AUTH'), 401); }
    if (!$a) { $ch = dvChannel(); dvJson(array('error' => 'نیاز به احراز هویت است — دوباره وارد پنل شوید.', 'code' => 'AUTH', 'channel' => $ch[0], 'tokenLen' => strlen($ch[1])), 401); }
    return $a;
}

/* ---------------- router ---------------- */
dvHead();
if ((isset($_SERVER['REQUEST_METHOD']) ? $_SERVER['REQUEST_METHOD'] : '') === 'OPTIONS') { http_response_code(204); exit; }
$action = (string)(isset($_GET['action']) ? $_GET['action'] : '');

if ($action === 'auth-probe') {
    $ch = dvChannel();
    try { $d = dvTokenRead($ch[1]); $ok = (bool)$d; $err = ''; } catch (Throwable $e) { $ok = false; $err = $e->getMessage(); }
    dvJson(array('file' => 'devices.php', 'php' => PHP_VERSION, 'configLoaded' => $dvCfgOk,
        'channel' => $ch[0], 'tokenLen' => strlen($ch[1]), 'tokenValid' => $ok, 'error' => $err,
        'devicesTable' => dvTable('ng_devices'), 'sessionsTable' => dvTable('ng_device_sessions')));
}

if (!dvTable('ng_devices')) {
    dvJson(array('error' => 'جدول ng_devices ساخته نشده — فایل api/app-extra.sql را در phpMyAdmin اجرا کنید.', 'code' => 'NO_TABLE'), 503);
}

$in = dvBody();

/* ---- public: app telemetry ---- */
if (in_array($action, array('register', 'heartbeat', 'session'), true)) {
    $installId = dvStr($in, 'install_id');
    if ($installId === '' || strlen($installId) > 64) dvJson(array('error' => 'install_id نامعتبر'), 400);
    $db = dvDb();

    if ($action === 'session') {
        $dur = max(0, dvInt(isset($in['duration']) ? $in['duration'] : 0));
        if (dvTable('ng_device_sessions')) {
            dvQ('INSERT INTO ng_device_sessions (install_id,server_name,duration,up_bytes,down_bytes,unexpected,ip) VALUES (?,?,?,?,?,?,?)',
                array($installId, mb_substr(dvStr($in, 'server_name'), 0, 190), $dur,
                    max(0, dvInt(isset($in['up']) ? $in['up'] : 0)), max(0, dvInt(isset($in['down']) ? $in['down'] : 0)),
                    !empty($in['unexpected']) ? 1 : 0, dvIp()));
        }
        dvQ('UPDATE ng_devices SET session_count=session_count+1, connect_count=connect_count+1, total_seconds=total_seconds+?, last_seen=NOW() WHERE install_id=?', array($dur, $installId));
        dvCacheFlush();
        dvJson(array('ok' => true));
    }

    $map = array(
        'machine_hash'=>'s','hostname'=>'s','os_user'=>'s','app_version'=>'s','electron'=>'s','chrome'=>'s',
        'os_name'=>'s','os_release'=>'s','os_arch'=>'s','cpu_model'=>'s','gpu_vendor'=>'s','gpu_renderer'=>'s',
        'locale'=>'s','timezone'=>'s','core_version'=>'s','serial_key'=>'s','active_server'=>'s','routing_mode'=>'s',
        'cpu_cores'=>'i','ram_total'=>'i','screen_w'=>'i','screen_h'=>'i','server_count'=>'i','sub_count'=>'i',
        'launch_count'=>'i','total_up'=>'i','total_down'=>'i','screen_scale'=>'f',
        'portable'=>'b','game_mode'=>'b','kill_switch'=>'b','connected'=>'b'
    );
    $fields = array();
    foreach ($map as $k => $t) {
        if (!dvCol('ng_devices', $k) || !array_key_exists($k, $in)) continue;
        $v = $in[$k];
        $fields[$k] = $t === 'i' ? max(0, dvInt($v)) : ($t === 'f' ? (is_numeric($v) ? (float)$v : 1) : ($t === 'b' ? (!empty($v) ? 1 : 0) : mb_substr((string)$v, 0, 190)));
    }
    if (dvCol('ng_devices', 'node_ver') && isset($in['node'])) $fields['node_ver'] = mb_substr((string)$in['node'], 0, 32);
    if (dvCol('ng_devices', 'packaged')) $fields['packaged'] = isset($in['packaged']) ? (!empty($in['packaged']) ? 1 : 0) : 1;
    if (dvCol('ng_devices', 'last_ip')) $fields['last_ip'] = dvIp();

    $ex = dvQ('SELECT id FROM ng_devices WHERE install_id=?', array($installId))->fetch();
    if ($ex) {
        if ($fields) {
            $set = array(); $vals = array();
            foreach ($fields as $k => $v) { $set[] = "`$k`=?"; $vals[] = $v; }
            $set[] = '`last_seen`=NOW()'; $vals[] = $installId;
            dvQ('UPDATE ng_devices SET ' . implode(',', $set) . ' WHERE install_id=?', $vals);
        } else dvQ('UPDATE ng_devices SET last_seen=NOW() WHERE install_id=?', array($installId));
        dvCacheFlush();
        dvJson(array('ok' => true, 'registered' => true, 'mode' => 'update'));
    }
    $fields['install_id'] = $installId;
    $cols = array(); $ph = array(); $vals = array();
    foreach ($fields as $k => $v) { $cols[] = "`$k`"; $ph[] = '?'; $vals[] = $v; }
    dvQ('INSERT INTO ng_devices (' . implode(',', $cols) . ') VALUES (' . implode(',', $ph) . ')', $vals);
    dvCacheFlush();
    dvJson(array('ok' => true, 'registered' => true, 'mode' => 'insert'));
}

/* ---- admin only ---- */
$admin = dvRequire();
$db = dvDb();

try {
    switch ($action) {

        case 'stats': {
            $c = isset($_GET['force']) ? null : dvCacheGet('dv_stats_v6', 20);
            if ($c) { $c['cached'] = true; dvJson($c); }
            $b = $db->query("SELECT COUNT(*) total,
                COALESCE(SUM(DATE(first_seen)=CURDATE()),0) today,
                COALESCE(SUM(DATE(last_seen)=CURDATE()),0) activeToday,
                COALESCE(SUM(last_seen >= DATE_SUB(NOW(), INTERVAL 7 DAY)),0) active7d,
                COALESCE(SUM(last_seen >= DATE_SUB(NOW(), INTERVAL 30 DAY)),0) active30d,
                COALESCE(SUM(connected=1 AND last_seen >= DATE_SUB(NOW(), INTERVAL 10 MINUTE)),0) online,
                COALESCE(SUM(portable=1),0) portable,
                COALESCE(SUM(serial_key<>''),0) withSerial,
                COALESCE(SUM(game_mode=1),0) gameMode,
                COALESCE(SUM(total_up),0) totalUp, COALESCE(SUM(total_down),0) totalDown,
                COALESCE(SUM(total_seconds),0) totalSeconds, COALESCE(SUM(session_count),0) sessions
                FROM ng_devices")->fetch();
            $r = array();
            foreach ($b as $k => $v) $r[$k] = is_numeric($v) ? (float)$v : $v;
            $r['versions']   = $db->query('SELECT app_version v, COUNT(*) c FROM ng_devices GROUP BY app_version ORDER BY c DESC LIMIT 12')->fetchAll();
            $r['osList']     = $db->query('SELECT CONCAT(os_name," ",os_arch) v, COUNT(*) c FROM ng_devices GROUP BY v ORDER BY c DESC LIMIT 12')->fetchAll();
            $r['locales']    = $db->query('SELECT locale v, COUNT(*) c FROM ng_devices GROUP BY locale ORDER BY c DESC LIMIT 10')->fetchAll();
            $r['countries']  = $db->query("SELECT last_country v, COUNT(*) c FROM ng_devices WHERE last_country<>'' GROUP BY v ORDER BY c DESC LIMIT 12")->fetchAll();
            $r['daily']      = $db->query('SELECT DATE(first_seen) d, COUNT(*) c FROM ng_devices WHERE first_seen >= DATE_SUB(CURDATE(), INTERVAL 30 DAY) GROUP BY d ORDER BY d ASC')->fetchAll();
            $r['topServers'] = dvTable('ng_device_sessions')
                ? $db->query("SELECT server_name v, COUNT(*) c FROM ng_device_sessions WHERE server_name<>'' GROUP BY v ORDER BY c DESC LIMIT 10")->fetchAll()
                : array();
            $r['cached'] = false;
            dvCacheSet('dv_stats_v6', $r);
            dvJson($r);
        }

        case 'list': {
            $page = max(1, dvInt(isset($_GET['page']) ? $_GET['page'] : 1, 1));
            $per  = min(200, max(10, dvInt(isset($_GET['per_page']) ? $_GET['per_page'] : 50, 50)));
            $q    = trim((string)(isset($_GET['search']) ? $_GET['search'] : ''));
            $ver  = trim((string)(isset($_GET['version']) ? $_GET['version'] : ''));
            $f    = trim((string)(isset($_GET['filter']) ? $_GET['filter'] : ''));
            $w = array(); $p = array();
            if ($q !== '') { $w[] = '(install_id LIKE ? OR hostname LIKE ? OR os_user LIKE ? OR serial_key LIKE ? OR last_ip LIKE ? OR cpu_model LIKE ?)'; for ($i = 0; $i < 6; $i++) $p[] = "%$q%"; }
            if ($ver !== '') { $w[] = 'app_version=?'; $p[] = $ver; }
            if ($f === 'online')   $w[] = 'connected=1 AND last_seen >= DATE_SUB(NOW(), INTERVAL 10 MINUTE)';
            if ($f === 'today')    $w[] = 'DATE(first_seen)=CURDATE()';
            if ($f === 'active')   $w[] = 'last_seen >= DATE_SUB(NOW(), INTERVAL 7 DAY)';
            if ($f === 'portable') $w[] = 'portable=1';
            if ($f === 'serial')   $w[] = "serial_key<>''";
            if ($f === 'blocked')  $w[] = 'blocked=1';
            $where = $w ? ('WHERE ' . implode(' AND ', $w)) : '';
            $total = (int)dvQ("SELECT COUNT(*) c FROM ng_devices $where", $p)->fetch()['c'];
            $off = ($page - 1) * $per;
            $want = array('id','install_id','hostname','os_user','app_version','os_name','os_release','os_arch',
                'cpu_model','cpu_cores','ram_total','screen_w','screen_h','locale','timezone','portable','serial_key',
                'connected','game_mode','routing_mode','kill_switch','server_count','sub_count','launch_count',
                'connect_count','session_count','total_up','total_down','total_seconds','last_ip','last_country',
                'first_seen','last_seen','blocked');
            $have = dvCols('ng_devices'); $sel = array();
            foreach ($want as $c) if (isset($have[$c])) $sel[] = "`$c`";
            if (!$sel) $sel = array('*');
            $rows = dvQ('SELECT ' . implode(',', $sel) . " FROM ng_devices $where ORDER BY last_seen DESC LIMIT " . (int)$per . ' OFFSET ' . (int)$off, $p)->fetchAll();
            dvJson(array('devices' => $rows, 'total' => $total, 'page' => $page, 'per_page' => $per));
        }

        case 'detail': {
            $id = trim((string)(isset($_GET['install_id']) ? $_GET['install_id'] : dvStr($in, 'install_id')));
            $d = dvQ('SELECT * FROM ng_devices WHERE install_id=?', array($id))->fetch();
            if (!$d) dvJson(array('error' => 'دستگاه یافت نشد'), 404);
            $d['sessions'] = array();
            if (dvTable('ng_device_sessions'))
                $d['sessions'] = dvQ('SELECT * FROM ng_device_sessions WHERE install_id=? ORDER BY id DESC LIMIT 60', array($id))->fetchAll();
            dvJson($d);
        }

        case 'note': {
            if (!dvCol('ng_devices', 'note')) { try { $db->exec('ALTER TABLE ng_devices ADD COLUMN note TEXT NULL'); } catch (Throwable $e) {} }
            dvQ('UPDATE ng_devices SET note=? WHERE install_id=?', array((string)(isset($in['note']) ? $in['note'] : ''), dvStr($in, 'install_id')));
            dvJson(array('success' => true));
        }

        case 'block': {
            if (!dvCol('ng_devices', 'blocked')) { try { $db->exec('ALTER TABLE ng_devices ADD COLUMN blocked TINYINT(1) NOT NULL DEFAULT 0'); } catch (Throwable $e) {} }
            dvQ('UPDATE ng_devices SET blocked=? WHERE install_id=?', array(!empty($in['blocked']) ? 1 : 0, dvStr($in, 'install_id')));
            dvCacheFlush();
            dvJson(array('success' => true));
        }

        case 'delete': {
            $id = dvStr($in, 'install_id');
            if (dvTable('ng_device_sessions')) dvQ('DELETE FROM ng_device_sessions WHERE install_id=?', array($id));
            dvQ('DELETE FROM ng_devices WHERE install_id=?', array($id));
            dvCacheFlush();
            dvJson(array('success' => true));
        }

        case 'export': {
            dvJson(array('devices' => $db->query('SELECT * FROM ng_devices ORDER BY last_seen DESC LIMIT 5000')->fetchAll()));
        }

        default: dvJson(array('error' => 'اکشن نامعتبر: ' . $action), 400);
    }
} catch (Throwable $e) {
    dvJson(array('error' => $e->getMessage()), 400);
}