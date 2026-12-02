<?php
error_reporting(E_ALL);
ini_set('display_errors', '0');
ob_start();   // خروجی ناخواسته (BOM، اخطار) نباید JSON را خراب کند
require_once __DIR__ . '/../config.php';

const NG_GB = 1073741824;
const NG_TTL = 604800;

function ngDb(): PDO {
    static $db = null;
    if ($db === null) {
        $db = getDb();
        $db->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
        $db->setAttribute(PDO::ATTR_DEFAULT_FETCH_MODE, PDO::FETCH_ASSOC);
    }
    return $db;
}
function ngQ($sql, array $p = array()) { $s = ngDb()->prepare($sql); $s->execute($p); return $s; }
function ngBody(): array {
    static $b = null;
    if ($b !== null) return $b;
    $raw = file_get_contents('php://input');
    $j = ($raw !== '' && $raw !== false) ? json_decode($raw, true) : null;
    $b = is_array($j) ? $j : (is_array($_POST) ? $_POST : array());
    return $b;
}
function ngHead() {
    if (headers_sent()) return;
    header('Content-Type: application/json; charset=utf-8');
    header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');
    header('Pragma: no-cache');
    header('X-Content-Type-Options: nosniff');
    header('Access-Control-Allow-Origin: *');
    header('Access-Control-Allow-Headers: Content-Type, Authorization, X-NG-Token');
    header('Access-Control-Allow-Methods: GET, POST, OPTIONS');
}
function ngJson($d, $code = 200) {
    while (ob_get_level() > 0) { ob_end_clean(); }   // هر خروجی ناخواسته حذف شود
    ngHead(); http_response_code((int)$code);
    echo json_encode($d, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}
function ngInt($v, $d = 0) { return is_numeric($v) ? (int)$v : (int)$d; }
function ngFlt($v, $d = 0) { return is_numeric($v) ? (float)$v : (float)$d; }
function ngStr(array $a, $k, $d = '') { return isset($a[$k]) ? trim((string)$a[$k]) : $d; }
function ngIp() {
    foreach (array('HTTP_CF_CONNECTING_IP','HTTP_X_FORWARDED_FOR','REMOTE_ADDR') as $k)
        if (!empty($_SERVER[$k])) return trim(explode(',', $_SERVER[$k])[0]);
    return '';
}
function ngHttps() {
    return (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off')
        || (isset($_SERVER['HTTP_X_FORWARDED_PROTO']) && $_SERVER['HTTP_X_FORWARDED_PROTO'] === 'https');
}
function ngDir() {
    static $d = null;
    if ($d !== null) return $d;
    $d = __DIR__ . '/../cache';
    if (!is_dir($d)) @mkdir($d, 0775, true);
    if (!is_file($d . '/.htaccess')) @file_put_contents($d . '/.htaccess', "Require all denied\nDeny from all\n");
    return $d;
}
function ngLog($uid, $action, $detail = '') {
    try {
        if (!ngTable('ng_logs')) return;
        ngQ('INSERT INTO ng_logs (user_id,action,detail,ip_address) VALUES (?,?,?,?)',
            array($uid ? $uid : null, $action, mb_substr($detail, 0, 500), ngIp()));
    } catch (Throwable $e) {}
}
function ngTables(): array {
    static $t = null;
    if ($t !== null) return $t;
    $t = array();
    try { foreach (ngDb()->query('SHOW TABLES')->fetchAll(PDO::FETCH_NUM) as $r) $t[$r[0]] = true; } catch (Throwable $e) {}
    return $t;
}
function ngTable($n) { $t = ngTables(); return isset($t[$n]); }
function ngCols($t): array {
    static $c = array();
    if (isset($c[$t])) return $c[$t];
    $c[$t] = array();
    if (!ngTable($t)) return $c[$t];
    try { foreach (ngDb()->query('SHOW COLUMNS FROM `' . $t . '`')->fetchAll() as $r) $c[$t][$r['Field']] = true; } catch (Throwable $e) {}
    return $c[$t];
}
function ngCol($t, $c) { $x = ngCols($t); return isset($x[$c]); }

/* ---------------- secret (DB-first, survives non-writable dirs) ---------------- */
function ngSecretInfo(): array {
    static $info = null;
    if ($info !== null) return $info;
    $val = ''; $src = 'none';
    try {
        $r = ngQ('SELECT value FROM ng_settings WHERE key_name=? ORDER BY 1 LIMIT 1', array('_auth_secret'))->fetch();
        if ($r && strlen(trim((string)$r['value'])) >= 32) { $val = trim((string)$r['value']); $src = 'db'; }
    } catch (Throwable $e) {}
    if ($val === '') {
        $f = ngDir() . '/auth.secret';
        if (is_file($f)) { $s = trim((string)@file_get_contents($f)); if (strlen($s) >= 32) { $val = $s; $src = 'file'; } }
    }
    if ($val === '') {
        try { $val = bin2hex(random_bytes(32)); }
        catch (Throwable $e) { $val = hash('sha256', uniqid('', true) . mt_rand()); }
        $src = 'new';
        try {
            ngQ('DELETE FROM ng_settings WHERE key_name=?', array('_auth_secret'));
            ngQ('INSERT INTO ng_settings (key_name,value) VALUES (?,?)', array('_auth_secret', $val));
            $src = 'db';
        } catch (Throwable $e) {
            if (@file_put_contents(ngDir() . '/auth.secret', $val, LOCK_EX) !== false) $src = 'file';
        }
    }
    $info = array('value' => $val, 'source' => $src, 'stable' => ($src === 'db' || $src === 'file'));
    return $info;
}
function ngSecret() { $i = ngSecretInfo(); return $i['value']; }

/* ---------------- admins ---------------- */
function ngAdminSchema(): array {
    static $s = null;
    if ($s !== null) return $s;
    ngDb()->exec("CREATE TABLE IF NOT EXISTS ng_admins (
        id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
        username VARCHAR(64) NOT NULL,
        pass_hash VARCHAR(255) NOT NULL DEFAULT '',
        created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
        last_login DATETIME NULL,
        UNIQUE KEY uniq_ng_admin_user (username)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    $cols = ngCols('ng_admins');

    // همهٔ ستون‌های ممکن را نگه می‌داریم؛ نسخه‌های قدیمی نام ستون‌ها را عوض کرده‌اند
    $userCols = array();
    foreach (array('username','user','user_name','name','login') as $c) if (isset($cols[$c])) $userCols[] = $c;
    if (!$userCols) {
        try { ngDb()->exec("ALTER TABLE ng_admins ADD COLUMN username VARCHAR(64) NOT NULL DEFAULT ''"); } catch (Throwable $e) {}
        $userCols = array('username');
    }

    $passCols = array();
    foreach (array('pass_hash','password_hash','password','passwd','pass') as $c) if (isset($cols[$c])) $passCols[] = $c;
    if (!$passCols) {
        try { ngDb()->exec("ALTER TABLE ng_admins ADD COLUMN pass_hash VARCHAR(255) NOT NULL DEFAULT ''"); } catch (Throwable $e) {}
        $passCols = array('pass_hash');
    }

    $s = array('user' => $userCols[0], 'pass' => $passCols[0], 'users' => $userCols, 'passes' => $passCols);
    return $s;
}
function ngAdminCount() {
    try { ngAdminSchema(); return (int)ngDb()->query('SELECT COUNT(*) FROM ng_admins')->fetchColumn(); }
    catch (Throwable $e) { return 0; }
}
function ngAdminFind($u) {
    $sc = ngAdminSchema();
    $w = array(); $p = array();
    foreach ($sc['users'] as $c) { $w[] = '`' . $c . '`=?'; $p[] = $u; }
    if (!$w) return null;
    $r = ngQ('SELECT * FROM ng_admins WHERE ' . implode(' OR ', $w) . ' ORDER BY id ASC LIMIT 1', $p)->fetch();
    return $r ? $r : null;
}
function ngPassOk($plain, $stored) {
    $stored = trim((string)$stored);
    if ($stored === '') return false;
    if ($stored[0] === '$' && password_verify($plain, $stored)) return true;
    if (preg_match('/^[a-f0-9]{32}$/i', $stored) && hash_equals(strtolower($stored), md5($plain))) return true;
    if (preg_match('/^[a-f0-9]{40}$/i', $stored) && hash_equals(strtolower($stored), sha1($plain))) return true;
    if (preg_match('/^[a-f0-9]{64}$/i', $stored) && hash_equals(strtolower($stored), hash('sha256', $plain))) return true;
    return hash_equals($stored, $plain);
}
/* رمز را در همهٔ ستون‌های ممکن امتحان می‌کند و نام ستون درست را برمی‌گرداند */
function ngPassFindCol(array $row, $plain) {
    $sc = ngAdminSchema();
    foreach ($sc['passes'] as $c) {
        if (!isset($row[$c])) continue;
        if (ngPassOk($plain, $row[$c])) return $c;
    }
    return null;
}
function ngSeedAdmin($u, $p) {
    $sc = ngAdminSchema();
    $h = password_hash($p, PASSWORD_DEFAULT);
    $row = ngAdminFind($u);
    if ($row) {
        // اگر رمز فعلی در ستون دیگری ذخیره شده، همان را به‌روز کن و ستون اصلی را هم پر کن
        $target = $sc['pass'];
        foreach ($sc['passes'] as $c) {
            if (trim((string)(isset($row[$c]) ? $row[$c] : '')) !== '') { $target = $c; break; }
        }
        $id = ngInt(isset($row['id']) ? $row['id'] : 0);
        ngQ('UPDATE ng_admins SET `' . $target . '`=? WHERE id=?', array($h, $id));
        if ($target !== $sc['pass']) {
            try { ngQ('UPDATE ng_admins SET `' . $sc['pass'] . '`=? WHERE id=?', array($h, $id)); } catch (Throwable $e) {}
        }
    } else {
        ngQ('INSERT INTO ng_admins (`' . $sc['user'] . '`,`' . $sc['pass'] . '`) VALUES (?,?)', array($u, $h));
    }
    return ngAdminFind($u);
}

/* ---------------- token: every channel ---------------- */
function ngB64($s) { return rtrim(strtr(base64_encode($s), '+/', '-_'), '='); }
function ngUnB64($s) { return (string)base64_decode(strtr($s, '-_', '+/')); }
function ngTokenMake($u, $i) {
    $p = ngB64(json_encode(array('u' => $u, 'i' => (int)$i, 'e' => time() + NG_TTL), JSON_UNESCAPED_UNICODE));
    return $p . '.' . hash_hmac('sha256', $p, ngSecret());
}
function ngTokenRead($t) {
    $t = trim((string)$t);
    if ($t === '' || strpos($t, '.') === false) return null;
    $parts = explode('.', $t, 2);
    if (count($parts) !== 2) return null;
    if (!hash_equals(hash_hmac('sha256', $parts[0], ngSecret()), $parts[1])) return null;
    $d = json_decode(ngUnB64($parts[0]), true);
    if (!is_array($d) || empty($d['u']) || ngInt(isset($d['e']) ? $d['e'] : 0) < time()) return null;
    return $d;
}
function ngTokenChannel() {
    if (!empty($_GET['token'])) return array('query', (string)$_GET['token']);
    $b = ngBody();
    if (!empty($b['token'])) return array('body', (string)$b['token']);
    if (!empty($_SERVER['HTTP_X_NG_TOKEN'])) return array('x-ng-token', trim($_SERVER['HTTP_X_NG_TOKEN']));
    foreach (array('HTTP_AUTHORIZATION','REDIRECT_HTTP_AUTHORIZATION') as $k)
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
function ngAdminName(array $row): string {
    $sc = ngAdminSchema();
    foreach ($sc['users'] as $c) {
        $v = trim((string)(isset($row[$c]) ? $row[$c] : ''));
        if ($v !== '') return $v;
    }
    return '';
}
function ngAuth() {
    $c = ngTokenChannel();
    $d = ngTokenRead($c[1]);
    if (!$d) return null;
    $row = ngAdminFind((string)$d['u']);
    if (!$row) return null;
    return array('id' => ngInt(isset($row['id']) ? $row['id'] : 0), 'username' => ngAdminName($row));
}
function ngRequire() {
    $a = ngAuth();
    if (!$a) {
        $c = ngTokenChannel();
        ngJson(array('error' => 'نشست نامعتبر است — دوباره وارد شوید.', 'code' => 'AUTH',
                     'channel' => $c[0], 'tokenLen' => strlen($c[1])), 401);
    }
    return $a;
}

/* ---------------- settings ---------------- */
function ngSettingsRaw($fresh = false): array {
    static $c = null;
    if ($c !== null && !$fresh) return $c;
    try { $c = ngDb()->query('SELECT key_name,value FROM ng_settings')->fetchAll(PDO::FETCH_KEY_PAIR); if (!is_array($c)) $c = array(); }
    catch (Throwable $e) { $c = array(); }
    return $c;
}
function ngSettings($fresh = false): array {
    $all = ngSettingsRaw($fresh); $out = array();
    foreach ($all as $k => $v) if (strpos((string)$k, '_') !== 0) $out[$k] = $v;
    return $out;
}
function ngGet($k, $d = '') { $a = ngSettingsRaw(); return array_key_exists($k, $a) && $a[$k] !== null ? (string)$a[$k] : $d; }
function ngVal($v) {
    if (is_array($v) || is_object($v)) return json_encode($v, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    if (is_bool($v)) return $v ? '1' : '0';
    return $v === null ? '' : (string)$v;
}
function ngDedupe($k) {
    $n = (int)ngQ('SELECT COUNT(*) FROM ng_settings WHERE key_name=?', array($k))->fetchColumn();
    if ($n <= 1) return 0;
    ngQ('DELETE FROM ng_settings WHERE key_name=? LIMIT ' . ($n - 1), array($k));
    return $n - 1;
}
function ngSave(array $pairs): array {
    $db = ngDb(); $saved = array(); $skipped = array();
    $own = !$db->inTransaction();
    if ($own) $db->beginTransaction();
    try {
        foreach ($pairs as $k => $v) {
            $k = trim((string)$k);
            if ($k === '' || strlen($k) > 96 || $k[0] === '_' || is_resource($v)) { $skipped[] = (string)$k; continue; }
            $val = ngVal($v);
            if (strlen($val) > 1000000) { $skipped[] = $k; continue; }
            ngDedupe($k);
            $has = (int)ngQ('SELECT COUNT(*) FROM ng_settings WHERE key_name=?', array($k))->fetchColumn() > 0;
            if ($has) ngQ('UPDATE ng_settings SET value=? WHERE key_name=?', array($val, $k));
            else ngQ('INSERT INTO ng_settings (key_name,value) VALUES (?,?)', array($k, $val));
            $saved[] = $k;
        }
        if ($own) $db->commit();
    } catch (Throwable $e) {
        if ($own && $db->inTransaction()) $db->rollBack();
        throw $e;
    }
    ngSettingsRaw(true); ngCacheFlush();
    return array('saved' => $saved, 'skipped' => $skipped);
}
function ngUnique() {
    try { return (bool)ngDb()->query("SHOW INDEX FROM ng_settings WHERE Non_unique=0 AND Column_name='key_name'")->fetch(); }
    catch (Throwable $e) { return false; }
}
function ngDupes() {
    try { return (int)ngDb()->query('SELECT COUNT(*) c FROM (SELECT key_name FROM ng_settings GROUP BY key_name HAVING COUNT(*)>1) x')->fetch()['c']; }
    catch (Throwable $e) { return 0; }
}
function ngAllowed(): array {
    return array('bot_token','bot_username','site_url','support_telegram','support_email','admin_bale_ids',
        'app_version','app_download_url','app_release_notes','free_serial_days','default_traffic_gb',
        'enforce_quota','usage_report_interval','maintenance_mode','card_number','card_holder','price_per_gb',
        'min_custom_gb','auto_approve_under','app_brand','app_about','app_support','app_payment',
        'app_buy_steps','app_plans_override','app_sanction_sites','telemetry_enabled',
        'app_download_sha256','bot_webhook_secret','bot_debug_log',
        'trial_traffic_gb','trial_days','trial_auto_assign','allow_public_fallback','panel_sync_key',
        // متن و دکمه‌های ربات — از پنل قابل ویرایش
        'bot_welcome_note','bot_support_text','bot_support_hours','bot_support_note','bot_help_text',
        'bot_btn_serial','bot_btn_status','bot_btn_shop','bot_btn_orders','bot_btn_download',
        'bot_btn_support','bot_btn_help','bot_show_download','bot_show_support','bot_orders_limit',
        'bot_receipt_prompt','bot_buy_note','bot_custom_buttons','support_chat',
        // نسخه و بروزرسانی مخصوص اندروید — از پنل قابل تنظیم
        'android_version','android_url','android_url_arm64','android_url_arm32','android_notes','android_min_sdk','android_sha256',
        // سرورهای پیش‌فرض و لینک اشتراک عمومی — تا کاربر تازه‌وارد بدون لینک نماند
        'app_default_servers','app_subscription_url',
        // حمایت مالی و متن‌های آن — از تب موبایل پنل
        'app_donate',
        // متن‌های حقوقی برنامه (حریم خصوصی، شرایط، امنیت، درباره)
        'app_legal');
}
function ngCacheGet($k, $ttl) {
    $f = ngDir() . '/' . md5($k) . '.json';
    if (is_file($f) && time() - (int)filemtime($f) < $ttl) {
        $j = json_decode((string)@file_get_contents($f), true);
        if (is_array($j)) return $j;
    }
    return null;
}
function ngCacheSet($k, array $d) { @file_put_contents(ngDir() . '/' . md5($k) . '.json', json_encode($d, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES), LOCK_EX); }
function ngCacheFlush() { $g = glob(ngDir() . '/*.json'); if (is_array($g)) foreach ($g as $f) @unlink($f); }

function ngOptimize(): array {
    $db = ngDb();
    $r = array('deduped' => 0, 'unique' => false, 'indexes' => array(), 'cache' => false, 'errors' => array());

    try {
        foreach ($db->query('SELECT key_name FROM ng_settings GROUP BY key_name HAVING COUNT(*)>1')->fetchAll(PDO::FETCH_COLUMN) as $k)
            $r['deduped'] += ngDedupe((string)$k);
    } catch (Throwable $e) { $r['errors'][] = 'dedupe: ' . $e->getMessage(); }

    $plan = array(
        array('ng_settings',        'uniq_key_name',    '`key_name`',                'UNIQUE'),
        array('ng_admins',          'uniq_ng_admin_user','`username`',               'UNIQUE'),
        array('ng_users',           'idx_status',       '`status`',                  'INDEX'),
        array('ng_users',           'idx_created',      '`created_at`',              'INDEX'),
        array('ng_users',           'idx_bale',         '`bale_user_id`',            'INDEX'),
        array('ng_users',           'idx_serial',       '`serial_key`',              'INDEX'),
        array('ng_servers',         'idx_enabled_sort', '`enabled`,`sort_order`',    'INDEX'),
        array('ng_user_servers',    'idx_server',       '`server_id`',               'INDEX'),
        array('ng_user_servers',    'idx_user',         '`user_id`',                 'INDEX'),
        array('ng_orders',          'idx_status_time',  '`status`,`created_at`',     'INDEX'),
        array('ng_orders',          'idx_user',         '`user_id`',                 'INDEX'),
        array('ng_plans',           'idx_enabled_sort', '`enabled`,`sort_order`',    'INDEX'),
        array('ng_logs',            'idx_created',      '`created_at`',              'INDEX'),
        array('ng_logs',            'idx_action',       '`action`',                  'INDEX'),
        array('ng_devices',         'idx_last_seen',    '`last_seen`',               'INDEX'),
        array('ng_devices',         'idx_first_seen',   '`first_seen`',              'INDEX'),
        array('ng_devices',         'idx_version',      '`app_version`',             'INDEX'),
        array('ng_devices',         'idx_serial',       '`serial_key`',              'INDEX'),
        array('ng_device_sessions', 'idx_install_time', '`install_id`,`created_at`', 'INDEX')
    );

    foreach ($plan as $p) {
        list($t, $n, $cols, $kind) = $p;
        if (!ngTable($t)) continue;

        // ستون‌های واقعی جدول — از ایندکس روی ستون ناموجود جلوگیری می‌کند
        $have = ngCols($t);
        $need = array();
        foreach (explode(',', $cols) as $c) {
            $c = trim(trim($c), '`');
            if ($c !== '') $need[] = $c;
        }
        $missing = array();
        foreach ($need as $c) if (!isset($have[$c])) $missing[] = $c;
        if ($missing) { $r['indexes'][] = "$t.$n (رد شد — ستون نیست: " . implode(',', $missing) . ')'; continue; }

        try {
            $ex = (int)ngQ('SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name=? AND index_name=?', array($t, $n))->fetchColumn();
            if ($ex > 0) { $r['indexes'][] = "$t.$n (موجود)"; continue; }

            // *** اصلاح اصلی: دیگر «ADD INDEX INDEX» ساخته نمی‌شود ***
            $kindSql = (strtoupper($kind) === 'UNIQUE') ? 'UNIQUE INDEX' : 'INDEX';
            $db->exec("ALTER TABLE `$t` ADD $kindSql `$n` ($cols)");
            $r['indexes'][] = "$t.$n (ساخته شد)";
        } catch (Throwable $e) {
            $msg = $e->getMessage();
            if (stripos($msg, 'Duplicate key name') !== false) { $r['indexes'][] = "$t.$n (موجود)"; continue; }
            if (strtoupper($kind) === 'UNIQUE' && stripos($msg, 'Duplicate entry') !== false) {
                $r['errors'][] = "$t.$n: داده تکراری مانع ایندکس یکتا شد.";
                continue;
            }
            $r['errors'][] = "$t.$n: " . $msg;
        }
    }

    $defs = array('bot_username'=>'netgozar_bot','bot_token'=>'','site_url'=>'https://netgozar.top',
        'support_telegram'=>'','support_chat'=>'','support_email'=>'','admin_bale_ids'=>'','app_version'=>'1.4.0',
        'app_download_url'=>'','app_release_notes'=>'','free_serial_days'=>'30','default_traffic_gb'=>'1',
        'enforce_quota'=>'1','usage_report_interval'=>'120','maintenance_mode'=>'0','card_number'=>'',
        'card_holder'=>'','price_per_gb'=>'50000','min_custom_gb'=>'1','auto_approve_under'=>'0',
        'app_brand'=>'{}','app_about'=>'{}','app_support'=>'{}','app_payment'=>'{}',
        'app_buy_steps'=>'[]','app_plans_override'=>'[]','app_sanction_sites'=>'[]');
    try {
        $have = ngSettingsRaw(true);
        foreach ($defs as $k => $v) if (!array_key_exists($k, $have)) ngQ('INSERT INTO ng_settings (key_name,value) VALUES (?,?)', array($k, $v));
    } catch (Throwable $e) { $r['errors'][] = 'seed: ' . $e->getMessage(); }

    ngSecretInfo();
    $r['unique'] = ngUnique();
    ngCacheFlush();
    $r['cache'] = is_writable(ngDir());
    ngSettingsRaw(true);
    return $r;
}
function ngSerialKey() {
    $abc = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
    do {
        $p = array();
        for ($i = 0; $i < 3; $i++) { $s = ''; for ($j = 0; $j < 4; $j++) $s .= $abc[mt_rand(0, strlen($abc) - 1)]; $p[] = $s; }
        $key = 'NG-' . implode('-', $p);
        $ex = (int)ngQ('SELECT COUNT(*) FROM ng_users WHERE serial_key=?', array($key))->fetchColumn();
    } while ($ex > 0);
    return $key;
}
function ngUserCreate(array $in) {
    $key = ngSerialKey();
    $gb = max(0.1, ngFlt(isset($in['traffic_gb']) ? $in['traffic_gb'] : ngGet('default_traffic_gb', '1'), 1));
    $days = max(1, ngInt(isset($in['days']) ? $in['days'] : ngGet('free_serial_days', '30'), 30));
    $type = in_array((isset($in['type']) ? $in['type'] : 'free'), array('free','trial','permanent'), true) ? $in['type'] : 'free';
    $name = ngStr($in, 'username'); $bale = ngStr($in, 'bale_user_id');
    ngQ("INSERT INTO ng_users (bale_user_id,username,serial_key,type,status,upload,download,total_traffic,expire_at)
         VALUES (?,?,?,?,'active',0,0,?,DATE_ADD(NOW(), INTERVAL ? DAY))",
        array($bale !== '' ? $bale : null, $name !== '' ? $name : null, $key, $type, (int)round($gb * NG_GB), $days));
    ngLog(null, 'serial_created', $key . ' · ' . $gb . 'GB · ' . $days . 'd');
    return $key;
}
/** جدول اعلان‌ها — یک بار در هر درخواست بررسی و در صورت نبود ساخته می‌شود */
function ngNoticeSchema() {
    static $done = false;
    if ($done) return;
    $done = true;
    try {
        ngDb()->exec("CREATE TABLE IF NOT EXISTS ng_notices (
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

/**
 * اعلان‌های فعال را داخل app_landing هم می‌نویسد.
 * چرا؟ نسخه‌های قدیمی app-config.php فیلد notices ندارند ولی همه «landing» را
 * برمی‌گردانند؛ با این آینه، اعلان حتی با فایل‌های قدیمی سرور به برنامه می‌رسد.
 */
function ngNoticesMirror() {
    try {
        $now = time();
        $rows = ngQ("SELECT * FROM ng_notices WHERE active=1 AND (starts_at IS NULL OR starts_at<=?) AND (expires_at IS NULL OR expires_at>?) ORDER BY pinned DESC, created_at DESC LIMIT 30", array($now, $now))->fetchAll();
        $out = array();
        foreach ($rows as $r) {
            $pl = array();
            if (!empty($r['payload'])) { $j = json_decode((string)$r['payload'], true); if (is_array($j)) $pl = $j; }
            $out[] = array(
                'id' => (int)$r['id'], 'kind' => (string)$r['kind'], 'severity' => (string)$r['severity'],
                'title' => array('fa' => (string)$r['title_fa'], 'en' => (string)$r['title_en']),
                'body' => array('fa' => (string)$r['body_fa'], 'en' => (string)$r['body_en']),
                'media' => $r['media_url'] !== '' ? array('kind' => $r['media_kind'] ?: 'image', 'url' => (string)$r['media_url'], 'sha256' => (string)$r['media_sha256']) : null,
                'payload' => $pl, 'audience' => (string)$r['audience'], 'pinned' => (int)$r['pinned'] === 1,
                'startsAt' => $r['starts_at'] !== null ? (int)$r['starts_at'] : null,
                'expiresAt' => $r['expires_at'] !== null ? (int)$r['expires_at'] : null,
                'createdAt' => (int)$r['created_at']
            );
        }
        $same = json_encode($out, JSON_UNESCAPED_UNICODE);
        $pairs = array();
        // آینه در دو کلیدی که همهٔ نسخه‌های app-config برمی‌گردانند
        foreach (array('app_landing', 'app_about') as $key) {
            $obj = json_decode((string)ngGet($key, ''), true);
            if (!is_array($obj)) $obj = array();
            $prev = isset($obj['notices']) ? json_encode($obj['notices'], JSON_UNESCAPED_UNICODE) : '';
            if ($prev === $same) continue;
            $obj['notices'] = $out;
            $pairs[$key] = json_encode($obj, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
        }
        if ($pairs) ngSave($pairs);
    } catch (Throwable $e) {}
}

function ngBotProxy($method, $http) {
    $token = ngGet('bot_token', defined('BALE_BOT_TOKEN_FALLBACK') ? BALE_BOT_TOKEN_FALLBACK : '');
    if ($token === '') ngJson(array('ok' => false, 'error' => 'توکن ربات ذخیره نشده است.'), 400);
    if (!function_exists('curl_init')) ngJson(array('ok' => false, 'error' => 'cURL روی هاست فعال نیست.'), 500);
    $ch = curl_init('https://tapi.bale.ai/bot' . $token . '/' . $method);
    curl_setopt_array($ch, array(CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => 15, CURLOPT_CONNECTTIMEOUT => 6,
        CURLOPT_SSL_VERIFYPEER => true, CURLOPT_HTTPHEADER => array('Content-Type: application/json'), CURLOPT_ENCODING => ''));
    if ($http === 'POST') {
        curl_setopt($ch, CURLOPT_POST, true);
        curl_setopt($ch, CURLOPT_POSTFIELDS, file_get_contents('php://input') ?: '{}');
    }
    $resp = curl_exec($ch); $err = curl_error($ch); $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE); curl_close($ch);
    if ($resp === false) ngJson(array('ok' => false, 'error' => 'ارتباط با بله: ' . $err), 502);
    $d = json_decode($resp, true);
    if ($d === null) ngJson(array('ok' => false, 'error' => 'پاسخ نامعتبر از بله'), 502);
    ngJson($d, ($code >= 200 && $code < 300) ? 200 : $code);
}

/* ================= router ================= */
if (defined('NG_LIB_ONLY')) return;   // فقط توابع لازم است (مثلاً reset.php) — روتر اجرا نشود
ngHead();
if ((isset($_SERVER['REQUEST_METHOD']) ? $_SERVER['REQUEST_METHOD'] : '') === 'OPTIONS') { http_response_code(204); exit; }
$action = (string)(isset($_GET['action']) ? $_GET['action'] : '');

if ($action === 'auth-probe') {
    $c = ngTokenChannel();
    $d = ngTokenRead($c[1]);
    $si = ngSecretInfo();
    $hdrs = array();
    foreach ($_SERVER as $k => $v) if (strpos($k, 'HTTP_') === 0) $hdrs[] = $k;
    ngJson(array(
        'php' => PHP_VERSION,
        'php8' => version_compare(PHP_VERSION, '8.0.0', '>='),
        'channel' => $c[0], 'tokenLen' => strlen($c[1]),
        'tokenValid' => (bool)$d, 'tokenUser' => $d ? $d['u'] : null,
        'secretSource' => $si['source'], 'secretStable' => $si['stable'], 'secretLen' => strlen($si['value']),
        'cacheWritable' => is_writable(ngDir()),
        'adminCount' => ngAdminCount(),
        'headersSeen' => $hdrs,
        'cookieSeen' => isset($_COOKIE['ng_token']),
        'https' => ngHttps(),
        'hint' => $c[0] === 'none' ? 'هیچ توکنی به سرور نرسید' : (!$d ? 'توکن رسید ولی امضا/انقضا معتبر نیست' : 'توکن معتبر است')
    ));
}

if ($action === 'diag') {
    $out = array('ok' => false, 'php' => PHP_VERSION, 'time' => date('c'), 'steps' => array());
    try { ngDb()->query('SELECT 1')->fetch(); $out['db'] = true; $out['steps'][] = array('db','ok','اتصال پایگاه داده برقرار است'); }
    catch (Throwable $e) { $out['db'] = false; $out['steps'][] = array('db','fail',$e->getMessage()); ngJson($out); }
    $out['tables'] = array();
    foreach (array('ng_users','ng_servers','ng_settings','ng_admins','ng_plans','ng_orders','ng_logs','ng_user_servers','ng_devices','ng_rules') as $t)
        $out['tables'][$t] = ngTable($t);
    $out['steps'][] = array('tables', $out['tables']['ng_users'] ? 'ok' : 'fail', 'جدول‌های اصلی بررسی شد');
    try {
        $sc = ngAdminSchema();
        $out['adminSchema'] = $sc; $out['adminCount'] = ngAdminCount();
        $out['steps'][] = array('admins', $out['adminCount'] > 0 ? 'ok' : 'warn',
            $out['adminCount'] > 0 ? ($out['adminCount'] . ' حساب مدیر موجود است') : 'هیچ حساب مدیری وجود ندارد');
        $out['admins'] = array();
        $out['adminColumns'] = array('userColumns' => $sc['users'], 'passColumns' => $sc['passes'],
            'primaryUser' => $sc['user'], 'primaryPass' => $sc['pass']);
        $sel = array('id');
        foreach ($sc['users'] as $c) $sel[] = '`' . $c . '`';
        foreach ($sc['passes'] as $c) $sel[] = '`' . $c . '`';
        $sel[] = 'last_login';
        foreach (ngDb()->query('SELECT ' . implode(',', $sel) . ' FROM ng_admins ORDER BY id ASC LIMIT 20')->fetchAll() as $r) {
            $name = ngAdminName($r);
            $masked = $name === '' ? '' : (mb_substr($name, 0, 1) . str_repeat('•', max(1, mb_strlen($name) - 1)));
            $hasPass = array();
            foreach ($sc['passes'] as $c) $hasPass[$c] = trim((string)(isset($r[$c]) ? $r[$c] : '')) !== '';
            $out['admins'][] = array('id' => ngInt($r['id']), 'username' => $masked,
                'nameLen' => mb_strlen($name), 'passwordColumnsFilled' => $hasPass, 'lastLogin' => $r['last_login']);
        }
    } catch (Throwable $e) { $out['steps'][] = array('admins','fail',$e->getMessage()); }
    $si = ngSecretInfo();
    $out['secretSource'] = $si['source']; $out['secretStable'] = $si['stable'];
    $out['steps'][] = array('secret', $si['stable'] ? 'ok' : 'fail',
        $si['stable'] ? ('کلید نشست پایدار است (' . $si['source'] . ')') : 'کلید نشست پایدار نیست — ورود کار نمی‌کند');
    $out['settingsUnique'] = ngUnique(); $out['settingsDupes'] = ngDupes(); $out['settingsCount'] = count(ngSettings());
    $out['steps'][] = array('settings', $out['settingsUnique'] ? 'ok' : 'warn',
        $out['settingsUnique'] ? 'ایندکس یکتای تنظیمات سالم است' : 'ایندکس یکتا نیست — ذخیره تنظیمات برمی‌گردد');
    $out['cacheWritable'] = is_writable(ngDir());
    $out['steps'][] = array('cache', $out['cacheWritable'] ? 'ok' : 'warn', 'پوشه کش بررسی شد');
    $out['resetFlag'] = is_file(__DIR__ . '/../RESET.flag');
    $out['https'] = ngHttps();
    $out['ok'] = $out['db'] && $si['stable'];
    ngJson($out);
}

if ($action === 'setup-status') { ngAdminSchema(); ngJson(array('adminCount' => ngAdminCount(), 'resetFlag' => is_file(__DIR__ . '/../RESET.flag'))); }

if ($action === 'setup-admin') {
    $in = ngBody();
    $u = ngStr($in, 'username'); if ($u === '') $u = 'admin';
    $p = (string)(isset($in['password']) ? $in['password'] : '');
    if (!preg_match('/^[a-zA-Z0-9._-]{3,64}$/', $u)) ngJson(array('error' => 'نام کاربری باید ۳ تا ۶۴ کاراکتر انگلیسی/عدد باشد.'), 400);
    if (strlen($p) < 6) ngJson(array('error' => 'رمز عبور باید حداقل ۶ کاراکتر باشد.'), 400);
    $count = ngAdminCount(); $flag = __DIR__ . '/../RESET.flag';
    if ($count > 0 && !is_file($flag)) ngJson(array('error' => 'برای بازنشانی رمز، فایل خالی api/RESET.flag را بسازید.', 'needFlag' => true), 403);
    ngSeedAdmin($u, $p);
    if (is_file($flag)) @unlink($flag);
    ngLog(null, $count > 0 ? 'admin_reset' : 'admin_created', $u);
    ngJson(array('success' => true, 'username' => $u, 'created' => $count === 0));
}

if ($action === 'login') {
    $in = ngBody();
    $u = ngStr($in, 'username'); $p = (string)(isset($in['password']) ? $in['password'] : '');
    if ($u === '' && isset($_POST['username'])) $u = trim((string)$_POST['username']);
    if ($p === '' && isset($_POST['password'])) $p = (string)$_POST['password'];

    if ($u === '' || $p === '') ngJson(array('error' => 'نام کاربری و رمز عبور لازم است.'), 400);

    // محدودیت تلاش برای جلوگیری از حدس رمز
    try {
        require_once __DIR__ . '/ratelimit.php';
        if (function_exists('ngRateLimit')) ngRateLimit('login:' . ngClientIp(), 12, 600);
    } catch (Throwable $e) {}

    ngAdminSchema();
    if (ngAdminCount() === 0) ngSeedAdmin('admin', 'admin');

    $row = ngAdminFind($u);
    if (!$row) {
        // تطبیق بدون حساسیت به حروف بزرگ/کوچک، مستقل از collation دیتابیس
        $sc0 = ngAdminSchema();
        $w = array(); $a = array();
        foreach ($sc0['users'] as $c) { $w[] = 'LOWER(`' . $c . '`)=LOWER(?)'; $a[] = $u; }
        if ($w) {
            $r = ngQ('SELECT * FROM ng_admins WHERE ' . implode(' OR ', $w) . ' ORDER BY id ASC LIMIT 1', $a)->fetch();
            if ($r) $row = $r;
        }
    }
    if (!$row) {
        ngLog(null, 'login_failed_nouser', mb_substr($u, 0, 60));
        ngJson(array('error' => 'نام کاربری «' . mb_substr($u, 0, 60) . '» وجود ندارد. نام کاربری را چک کنید یا از «فراموشی رمز؟» استفاده کنید.', 'code' => 'NO_USER'), 401);
    }

    $passCol = ngPassFindCol($row, $p);
    if ($passCol === null) {
        ngLog(ngInt($row['id']), 'login_failed_pass', mb_substr($u, 0, 60));
        ngJson(array('error' => 'رمز عبور اشتباه است. اگر آن را فراموش کرده‌اید از «فراموشی رمز؟» استفاده کنید.', 'code' => 'BAD_PASS'), 401);
    }

    $stored = trim((string)$row[$passCol]);
    if ($stored === '' || $stored[0] !== '$' || password_needs_rehash($stored, PASSWORD_DEFAULT)) {
        ngQ('UPDATE ng_admins SET `' . $passCol . '`=? WHERE id=?', array(password_hash($p, PASSWORD_DEFAULT), ngInt($row['id'])));
    }
    try { ngQ('UPDATE ng_admins SET last_login=NOW() WHERE id=?', array(ngInt($row['id']))); } catch (Throwable $e) {}

    $name = ngAdminName($row); if ($name === '') $name = $u;
    $id = ngInt(isset($row['id']) ? $row['id'] : 0);
    $tok = ngTokenMake($name, $id);
    @setcookie('ng_token', $tok, time() + NG_TTL, '/', '', ngHttps(), true);
    ngLog($id, 'login_success', $name);
    $si = ngSecretInfo();
    ngJson(array('token' => $tok, 'admin' => array('id' => $id, 'username' => $name),
                 'secretStable' => $si['stable'], 'secretSource' => $si['source']));
}

if ($action === 'logout') { @setcookie('ng_token', '', time() - 3600, '/'); ngJson(array('success' => true)); }

$admin = ngRequire();

try {
    switch ($action) {
        case 'whoami': ngJson(array('admin' => $admin, 'channel' => ngTokenChannel()[0]));

        case 'change-password': {
            $in = ngBody();
            $cur = (string)(isset($in['current']) ? $in['current'] : '');
            $new = (string)(isset($in['password']) ? $in['password'] : '');
            if (strlen($new) < 6) ngJson(array('error' => 'رمز جدید باید حداقل ۶ کاراکتر باشد.'), 400);
            $sc = ngAdminSchema(); $row = ngAdminFind($admin['username']);
            $passCol = $row ? ngPassFindCol($row, $cur) : null;
            if (!$row || $passCol === null) ngJson(array('error' => 'رمز فعلی اشتباه است.'), 403);
            ngQ('UPDATE ng_admins SET `' . $passCol . '`=? WHERE id=?', array(password_hash($new, PASSWORD_DEFAULT), ngInt($row['id'])));
            ngLog($admin['id'], 'password_changed', $admin['username']);
            ngJson(array('success' => true));
        }

        case 'health': {
            $t0 = microtime(true); ngDb()->query('SELECT 1')->fetch();
            $si = ngSecretInfo();
            ngJson(array('ok' => true, 'php' => PHP_VERSION, 'dbMs' => round((microtime(true) - $t0) * 1000, 1),
                'settingsUnique' => ngUnique(), 'settingsDupes' => ngDupes(), 'settingsCount' => count(ngSettings()),
                'cacheWritable' => is_writable(ngDir()), 'adminCount' => ngAdminCount(),
                'secretSource' => $si['source'], 'secretStable' => $si['stable'], 'channel' => ngTokenChannel()[0],
                'tables' => array('devices' => ngTable('ng_devices'), 'sessions' => ngTable('ng_device_sessions'),
                    'userServers' => ngTable('ng_user_servers'), 'orders' => ngTable('ng_orders'),
                    'plans' => ngTable('ng_plans'), 'logs' => ngTable('ng_logs')),
                'serverTime' => time()));
        }
        case 'optimize': { $r = ngOptimize(); ngLog($admin['id'], 'db_optimized', implode(',', $r['indexes'])); $r['success'] = true; ngJson($r); }
        case 'cache-flush': { ngCacheFlush(); ngJson(array('success' => true)); }

        case 'stats': {
            $c = isset($_GET['force']) ? null : ngCacheGet('ng_stats_v5', 15);
            if ($c) { $c['cached'] = true; ngJson($c); }
            $db = ngDb();
            $r = array('totalUsers'=>0,'activeUsers'=>0,'todayNew'=>0,'totalServers'=>0,'totalCapacityGb'=>0.0,
                'allocatedGb'=>0.0,'pendingOrders'=>0,'todayRevenue'=>0,'totalDevices'=>0,'onlineDevices'=>0,'todayDevices'=>0,'cached'=>false);
            $u = $db->query("SELECT COUNT(*) t, COALESCE(SUM(status='active'),0) a, COALESCE(SUM(DATE(created_at)=CURDATE()),0) d FROM ng_users")->fetch();
            $r['totalUsers'] = (int)$u['t']; $r['activeUsers'] = (int)$u['a']; $r['todayNew'] = (int)$u['d'];
            if (ngCol('ng_servers','capacity_gb')) {
                $s = $db->query('SELECT COUNT(*) t, COALESCE(SUM(capacity_gb),0) c FROM ng_servers')->fetch();
                $r['totalServers'] = (int)$s['t']; $r['totalCapacityGb'] = round((float)$s['c'], 2);
            } else $r['totalServers'] = (int)$db->query('SELECT COUNT(*) c FROM ng_servers')->fetch()['c'];
            if (ngTable('ng_user_servers'))
                $r['allocatedGb'] = round((float)$db->query('SELECT COALESCE(SUM(quota_bytes),0) s FROM ng_user_servers')->fetch()['s'] / NG_GB, 2);
            if (ngTable('ng_orders')) {
                $tc = ngCol('ng_orders','updated_at') ? 'updated_at' : 'created_at';
                $o = $db->query("SELECT COALESCE(SUM(status='pending'),0) p, COALESCE(SUM(CASE WHEN status='approved' AND DATE($tc)=CURDATE() THEN amount_toman ELSE 0 END),0) r FROM ng_orders")->fetch();
                $r['pendingOrders'] = (int)$o['p']; $r['todayRevenue'] = (int)$o['r'];
            }
            if (ngTable('ng_devices')) {
                $d = $db->query("SELECT COUNT(*) t, COALESCE(SUM(DATE(first_seen)=CURDATE()),0) n, COALESCE(SUM(connected=1 AND last_seen>=DATE_SUB(NOW(),INTERVAL 10 MINUTE)),0) o FROM ng_devices")->fetch();
                $r['totalDevices'] = (int)$d['t']; $r['todayDevices'] = (int)$d['n']; $r['onlineDevices'] = (int)$d['o'];
            }
            ngCacheSet('ng_stats_v5', $r); ngJson($r);
        }

        case 'settings': ngJson(array('values' => ngSettings(), 'allowed' => ngAllowed(), 'unique' => ngUnique()));
        case 'save-settings': {
            $in = ngBody(); unset($in['token']);
            if (!$in) ngJson(array('error' => 'داده‌ای دریافت نشد.'), 400);
            $allow = array_flip(ngAllowed()); $pairs = array(); $rejected = array();
            foreach ($in as $k => $v) { $k = (string)$k; if (!isset($allow[$k]) || is_resource($v)) { $rejected[] = $k; continue; } $pairs[$k] = $v; }
            if (!$pairs) ngJson(array('error' => 'هیچ کلید مجازی ارسال نشد.', 'rejected' => $rejected), 400);
            $res = ngSave($pairs);
            ngLog($admin['id'], 'settings_updated', implode(',', $res['saved']));
            $fresh = ngSettings(true); $values = array();
            foreach ($res['saved'] as $k) $values[$k] = isset($fresh[$k]) ? $fresh[$k] : '';
            ngJson(array('success'=>true,'saved'=>$res['saved'],
                'skipped'=>array_values(array_unique(array_merge($res['skipped'],$rejected))),
                'values'=>$values,'unique'=>ngUnique(),'verified'=>true));
        }

        case 'users': {
            $page = max(1, ngInt(isset($_GET['page']) ? $_GET['page'] : 1, 1));
            $per = min(200, max(10, ngInt(isset($_GET['per_page']) ? $_GET['per_page'] : 50, 50)));
            $q = trim((string)(isset($_GET['search']) ? $_GET['search'] : ''));
            $st = trim((string)(isset($_GET['status']) ? $_GET['status'] : ''));
            $w = array(); $p = array();
            if ($q !== '') { $w[] = '(u.serial_key LIKE ? OR u.username LIKE ? OR u.bale_user_id LIKE ?)'; array_push($p, "%$q%", "%$q%", "%$q%"); }
            if (in_array($st, array('active','disabled','expired'), true)) { $w[] = 'u.status=?'; $p[] = $st; }
            $where = $w ? ('WHERE ' . implode(' AND ', $w)) : '';
            $total = (int)ngQ("SELECT COUNT(*) c FROM ng_users u $where", $p)->fetch()['c'];
            $join = ngTable('ng_user_servers') ? 'LEFT JOIN (SELECT user_id,COUNT(*) c FROM ng_user_servers WHERE enabled=1 GROUP BY user_id) us ON us.user_id=u.id' : '';
            $cnt = $join ? 'COALESCE(us.c,0)' : '0'; $off = ($page - 1) * $per;
            $rows = ngQ("SELECT u.id,u.bale_user_id,u.username,u.serial_key,u.type,u.status,u.upload,u.download,u.total_traffic,u.expire_at,u.created_at,$cnt server_count
                FROM ng_users u $join $where ORDER BY u.created_at DESC LIMIT " . (int)$per . ' OFFSET ' . (int)$off, $p)->fetchAll();
            $now = time();
            foreach ($rows as &$r) {
                $used = (float)$r['upload'] + (float)$r['download']; $tot = (float)$r['total_traffic'];
                $r['used_bytes'] = $used; $r['remain_bytes'] = max(0, $tot - $used);
                $r['percent'] = $tot > 0 ? round($used / $tot * 100, 1) : 0;
                $r['days_left'] = $r['expire_at'] ? max(0, (int)ceil((strtotime($r['expire_at']) - $now) / 86400)) : null;
                $r['server_count'] = (int)$r['server_count'];
            }
            unset($r);
            ngJson(array('users'=>$rows,'total'=>$total,'page'=>$page,'per_page'=>$per));
        }
        case 'user-detail': {
            $id = ngInt(isset($_GET['id']) ? $_GET['id'] : (ngBody()['id'] ?? 0));
            $u = ngQ('SELECT * FROM ng_users WHERE id=?', array($id))->fetch();
            if (!$u) ngJson(array('error' => 'کاربر یافت نشد.'), 404);
            $u['used_bytes'] = (float)$u['upload'] + (float)$u['download'];
            $u['servers'] = ngTable('ng_user_servers') ? ngQ('SELECT us.server_id,us.quota_bytes,us.used_bytes,us.enabled,s.name FROM ng_user_servers us JOIN ng_servers s ON s.id=us.server_id WHERE us.user_id=? ORDER BY s.sort_order,s.id', array($id))->fetchAll() : array();
            $u['orders'] = ngTable('ng_orders') ? ngQ('SELECT * FROM ng_orders WHERE user_id=? ORDER BY id DESC LIMIT 40', array($id))->fetchAll() : array();
            $u['edits'] = ngTable('ng_logs') ? ngQ('SELECT action,detail,created_at FROM ng_logs WHERE user_id=? ORDER BY id DESC LIMIT 40', array($id))->fetchAll() : array();
            ngJson($u);
        }
        case 'user-create': ngCacheFlush(); ngJson(array('serial'=>ngUserCreate(ngBody()),'success'=>true));
        case 'user-add-traffic': { $i=ngBody(); ngQ('UPDATE ng_users SET total_traffic=total_traffic+? WHERE id=?', array((int)round(ngFlt($i['gb'] ?? 0)*NG_GB), ngInt($i['id'] ?? 0))); ngLog(ngInt($i['id'] ?? 0),'traffic_added'); ngCacheFlush(); ngJson(array('success'=>true)); }
        case 'user-set-traffic': { $i=ngBody(); ngQ('UPDATE ng_users SET total_traffic=? WHERE id=?', array((int)round(ngFlt($i['gb'] ?? 0)*NG_GB), ngInt($i['id'] ?? 0))); ngLog(ngInt($i['id'] ?? 0),'traffic_set'); ngCacheFlush(); ngJson(array('success'=>true)); }
        case 'user-reset-usage': { $id=ngInt(ngBody()['id'] ?? 0); ngQ('UPDATE ng_users SET upload=0,download=0 WHERE id=?', array($id)); if(ngTable('ng_user_servers')) ngQ('UPDATE ng_user_servers SET used_bytes=0 WHERE user_id=?', array($id)); ngLog($id,'usage_reset'); ngJson(array('success'=>true)); }
        case 'user-extend': { $i=ngBody(); $id=ngInt($i['id'] ?? 0); $d=ngInt($i['days'] ?? 0); ngQ("UPDATE ng_users SET expire_at=DATE_ADD(GREATEST(COALESCE(expire_at,NOW()),NOW()), INTERVAL ? DAY), status='active' WHERE id=?", array($d,$id)); ngLog($id,'extended',$d.'d'); ngJson(array('success'=>true)); }
        case 'user-set-expire': { $i=ngBody(); $id=ngInt($i['id'] ?? 0); $d=ngStr($i,'date'); if($d==='') ngQ('UPDATE ng_users SET expire_at=NULL WHERE id=?', array($id)); else ngQ('UPDATE ng_users SET expire_at=? WHERE id=?', array($d.' 23:59:59',$id)); ngLog($id,'expire_set',$d); ngJson(array('success'=>true)); }
        case 'user-set-status': { $i=ngBody(); $s=ngStr($i,'status','active'); if(!in_array($s,array('active','disabled','expired'),true)) ngJson(array('error'=>'وضعیت نامعتبر'),400); ngQ('UPDATE ng_users SET status=? WHERE id=?', array($s,ngInt($i['id'] ?? 0))); ngJson(array('success'=>true)); }
        case 'user-set-type': { $i=ngBody(); $t=ngStr($i,'type','free'); if(!in_array($t,array('free','trial','permanent'),true)) ngJson(array('error'=>'نوع نامعتبر'),400); ngQ('UPDATE ng_users SET type=? WHERE id=?', array($t,ngInt($i['id'] ?? 0))); ngJson(array('success'=>true)); }
        case 'user-rename': { $i=ngBody(); ngQ('UPDATE ng_users SET username=? WHERE id=?', array(ngStr($i,'name'),ngInt($i['id'] ?? 0))); ngJson(array('success'=>true)); }
        case 'user-reset-machine': { $id=ngInt(ngBody()['id'] ?? 0); if(ngCol('ng_users','machine_id')) ngQ('UPDATE ng_users SET machine_id=NULL WHERE id=?', array($id)); ngLog($id,'machine_reset'); ngJson(array('success'=>true)); }
        case 'user-new-serial': { $id=ngInt(ngBody()['id'] ?? 0); $k=ngSerialKey(); ngQ('UPDATE ng_users SET serial_key=?,machine_id=NULL WHERE id=?', array($k,$id)); ngLog($id,'serial_regenerated',$k); ngCacheFlush(); ngJson(array('serial'=>$k,'success'=>true)); }
        case 'user-clear-serial': {
            // حذف سریال از پنل: رکورد کاربر می‌ماند ولی سریال باطل و آزاد می‌شود
            $id = ngInt(ngBody()['id'] ?? 0);
            if ($id <= 0) ngJson(array('error' => 'شناسه لازم است.'), 400);
            $u = ngQ('SELECT serial_key FROM ng_users WHERE id=? LIMIT 1', array($id))->fetch();
            if (!$u) ngJson(array('error' => 'کاربر یافت نشد.'), 404);
            $void = 'DEL-' . strtoupper(bin2hex(random_bytes(6)));
            ngQ("UPDATE ng_users SET serial_key=?, machine_id=NULL, devices=NULL, status='disabled' WHERE id=?", array($void, $id));
            ngLog($id, 'serial_cleared', 'old=' . substr((string)$u['serial_key'], 0, 9) . '…');
            ngCacheFlush();
            ngJson(array('success' => true, 'void' => $void));
        }
        case 'user-delete': { $id=ngInt(ngBody()['id'] ?? 0); if(ngTable('ng_user_servers')) ngQ('DELETE FROM ng_user_servers WHERE user_id=?', array($id)); ngQ('DELETE FROM ng_users WHERE id=?', array($id)); ngLog(null,'user_deleted','id='.$id); ngCacheFlush(); ngJson(array('success'=>true)); }
        case 'user-assign-server': {
            ngEnsureSchema();
            $i=ngBody(); $uid=ngInt($i['user_id'] ?? 0); $sid=ngInt($i['server_id'] ?? 0); $gb=ngFlt($i['quota_gb'] ?? 0);
            if(!$uid||!$sid||$gb<=0) ngJson(array('error'=>'پارامتر نامعتبر'),400);
            if(!ngTable('ng_user_servers')) ngJson(array('error'=>'جدول ng_user_servers نیست — upgrade.sql را اجرا کنید.'),400);
            $q=(int)round($gb*NG_GB);
            $ex=ngQ('SELECT id FROM ng_user_servers WHERE user_id=? AND server_id=?', array($uid,$sid))->fetch();
            if($ex) ngQ('UPDATE ng_user_servers SET quota_bytes=?,enabled=1 WHERE id=?', array($q,$ex['id']));
            else ngQ('INSERT INTO ng_user_servers (user_id,server_id,quota_bytes,used_bytes,enabled) VALUES (?,?,?,0,1)', array($uid,$sid,$q));
            ngLog($uid,'server_assigned',"server=$sid {$gb}GB"); ngCacheFlush(); ngJson(array('success'=>true));
        }
        case 'user-unassign-server': { $i=ngBody(); ngQ('DELETE FROM ng_user_servers WHERE user_id=? AND server_id=?', array(ngInt($i['user_id'] ?? 0),ngInt($i['server_id'] ?? 0))); ngCacheFlush(); ngJson(array('success'=>true)); }
        case 'user-toggle-server': { $i=ngBody(); ngQ('UPDATE ng_user_servers SET enabled=? WHERE user_id=? AND server_id=?', array(ngInt($i['enabled'] ?? 1)?1:0,ngInt($i['user_id'] ?? 0),ngInt($i['server_id'] ?? 0))); ngJson(array('success'=>true)); }

        case 'servers': {
            ngEnsureSchema();
            $hasCap = ngCol('ng_servers','capacity_gb');
            if (ngTable('ng_user_servers'))
                $rows = ngDb()->query("SELECT s.*,COALESCE(a.alloc,0) alloc,COALESCE(a.used,0) used,COALESCE(a.cnt,0) cnt FROM ng_servers s LEFT JOIN (SELECT server_id,SUM(quota_bytes) alloc,SUM(used_bytes) used,COUNT(*) cnt FROM ng_user_servers WHERE state IN ('active','pending') GROUP BY server_id) a ON a.server_id=s.id ORDER BY s.sort_order ASC,s.id ASC")->fetchAll();
            else $rows = ngDb()->query('SELECT *,0 alloc,0 used,0 cnt FROM ng_servers ORDER BY sort_order ASC,id ASC')->fetchAll();
            foreach ($rows as &$r) {
                $cap = $hasCap ? (float)$r['capacity_gb'] * NG_GB : 0.0;
                $r['allocated_gb'] = round((float)$r['alloc'] / NG_GB, 2);
                $r['used_gb'] = round((float)$r['used'] / NG_GB, 2);
                $r['free_gb'] = $cap > 0 ? round(max(0, $cap - (float)$r['alloc']) / NG_GB, 2) : null;
                $r['user_count'] = (int)$r['cnt'];
                $r['capacity_used_percent'] = $cap > 0 ? round((float)$r['alloc'] / $cap * 100, 1) : 0;
                unset($r['alloc'], $r['used'], $r['cnt'], $r['panel_pass'], $r['panel_token']);
            }
            unset($r); ngJson($rows);
        }
        case 'add-server': {
            ngEnsureSchema();
            $i=ngBody(); $n=ngStr($i,'name'); $l=ngStr($i,'link');
            $pt=strtolower(ngStr($i,'panel_type','static')); if(!in_array($pt,array('static','marzban','xui'),true)) $pt='static';
            if($n==='') ngJson(array('error'=>'نام سرور لازم است.'),400);
            if($pt==='static'&&$l==='') ngJson(array('error'=>'برای سرور استاتیک لینک لازم است.'),400);
            $cols=array('name'=>$n,'link'=>$l,'country'=>ngStr($i,'country','UN'),'protocol'=>ngStr($i,'protocol','vless'),
                'capacity_gb'=>ngFlt($i['capacity_gb'] ?? 0),'cost_toman'=>ngInt($i['cost_toman'] ?? 0),
                'provider'=>ngStr($i,'provider'),'expire_at'=>ngStr($i,'expire_at')?:null,'note'=>ngStr($i,'note'),
                'enabled'=>1,'sort_order'=>ngInt($i['sort_order'] ?? 0));
            if(ngCol('ng_servers','panel_type')){
                $cols['panel_type']=$pt;
                $cols['panel_url']=ngStr($i,'panel_url');
                $cols['panel_user']=ngStr($i,'panel_user');
                $cols['panel_pass']=ngStr($i,'panel_pass');
                $cols['panel_token']=ngStr($i,'panel_token');
                $cols['panel_inbound']=ngStr($i,'panel_inbound');
                $cols['panel_flow']=ngStr($i,'panel_flow');
                $cols['panel_host']=ngStr($i,'panel_host');
            }
            $ks=array_keys($cols);
            ngQ('INSERT INTO ng_servers (`'.implode('`,`',$ks).'`) VALUES ('.implode(',',array_fill(0,count($ks),'?')).')', array_values($cols));
            $id=(int)ngDb()->lastInsertId(); ngLog(null,'server_added',$n); ngCacheFlush(); ngJson(array('id'=>$id,'success'=>true));
        }
        case 'update-server': {
            ngEnsureSchema();
            $i=ngBody(); $id=ngInt($i['id'] ?? 0);
            $map=array('name'=>'s','link'=>'s','country'=>'s','protocol'=>'s','provider'=>'s','note'=>'s','capacity_gb'=>'f','cost_toman'=>'i','sort_order'=>'i','enabled'=>'i',
                'panel_type'=>'s','panel_url'=>'s','panel_user'=>'s','panel_pass'=>'s','panel_token'=>'s','panel_inbound'=>'s','panel_flow'=>'s','panel_host'=>'s');
            $set=array(); $vals=array();
            foreach ($map as $k=>$t){ if(!array_key_exists($k,$i)||!ngCol('ng_servers',$k)) continue;
                if(($k==='panel_pass'||$k==='panel_token') && (string)$i[$k]==='') continue; // خالی = بدون تغییر
                $set[]="`$k`=?"; $vals[]=$t==='f'?ngFlt($i[$k]):($t==='i'?ngInt($i[$k]):(string)$i[$k]); }
            if(array_key_exists('expire_at',$i)&&ngCol('ng_servers','expire_at')){ $set[]='`expire_at`=?'; $vals[]=ngStr($i,'expire_at')?:null; }
            if(!$set) ngJson(array('error'=>'فیلدی برای ویرایش نیست.'),400);
            $vals[]=$id; ngQ('UPDATE ng_servers SET '.implode(',',$set).' WHERE id=?',$vals);
            ngLog(null,'server_updated','id='.$id); ngCacheFlush(); ngJson(array('success'=>true));
        }
        case 'server-test-panel': {
            ngEnsureSchema();
            $i=ngBody(); $sid=ngInt($i['id'] ?? 0);
            $srv=$sid?ngQ('SELECT * FROM ng_servers WHERE id=?',array($sid))->fetch():$i;
            if(!$srv) ngJson(array('error'=>'سرور یافت نشد.'),404);
            require_once __DIR__.'/../services/PanelService.php';
            try { ngJson(PanelService::make($srv)->test()); }
            catch(Throwable $e){ ngJson(array('ok'=>false,'message'=>$e->getMessage())); }
        }
        case 'server-sync': {
            ngEnsureSchema();
            $i=ngBody(); $sid=ngInt($i['id'] ?? 0);
            if(!$sid) ngJson(array('error'=>'سرور لازم است.'),400);
            require_once __DIR__.'/../services/TrialService.php';
            try { ngJson(TrialService::syncServer($sid)); }
            catch(Throwable $e){ ngJson(array('ok'=>false,'error'=>$e->getMessage()),400); }
        }
        case 'provision-user': {
            ngEnsureSchema();
            $i=ngBody(); $uid=ngInt($i['user_id'] ?? 0); $gb=ngFlt($i['gb'] ?? 0); $days=ngInt($i['days'] ?? 30);
            if(!$uid||$gb<=0) ngJson(array('error'=>'پارامتر نامعتبر'),400);
            require_once __DIR__.'/../services/TrialService.php';
            try { $r=TrialService::provision($uid,$gb,$days,'admin'); ngLog($uid,'provision_admin',json_encode($r,JSON_UNESCAPED_UNICODE)); ngJson($r); }
            catch(Throwable $e){ ngJson(array('ok'=>false,'error'=>$e->getMessage()),400); }
        }
        case 'delete-server': { $id=ngInt(ngBody()['id'] ?? 0); if(ngTable('ng_user_servers')) ngQ('DELETE FROM ng_user_servers WHERE server_id=?', array($id)); ngQ('DELETE FROM ng_servers WHERE id=?', array($id)); ngLog(null,'server_deleted','id='.$id); ngCacheFlush(); ngJson(array('success'=>true)); }
        case 'server-users': { $id=ngInt($_GET['id'] ?? 0); if(!ngTable('ng_user_servers')) ngJson(array()); ngJson(ngQ('SELECT us.user_id,us.quota_bytes,us.used_bytes,us.enabled,u.username,u.serial_key FROM ng_user_servers us JOIN ng_users u ON u.id=us.user_id WHERE us.server_id=? ORDER BY us.id DESC', array($id))->fetchAll()); }
        case 'server-distribute': {
            ngEnsureSchema();
            $i=ngBody(); $sid=ngInt($i['server_id'] ?? 0); $gb=ngFlt($i['gb_per_user'] ?? 1); $only=!empty($i['only_active']);
            if(!$sid||$gb<=0) ngJson(array('error'=>'پارامتر نامعتبر'),400);
            if(!ngTable('ng_user_servers')) ngJson(array('error'=>'جدول ng_user_servers نیست.'),400);
            $srv=ngQ('SELECT * FROM ng_servers WHERE id=?', array($sid))->fetch();
            if(!$srv) ngJson(array('error'=>'سرور یافت نشد.'),404);
            if(($srv['panel_type'] ?? 'static') !== 'static')
                ngJson(array('error'=>'این سرور پنل‌دار است؛ سهمیه‌ها با تأیید سفارش یا تست رایگان خودکار تخصیص می‌یابند.'),400);
            $users=ngQ('SELECT id FROM ng_users'.($only?" WHERE status='active'":'').' ORDER BY id ASC')->fetchAll(PDO::FETCH_COLUMN);
            $cap=(float)($srv['capacity_gb'] ?? 0);
            if($cap>0){ $max=(int)floor($cap/$gb); if(count($users)>$max) $users=array_slice($users,0,$max); }
            $q=(int)round($gb*NG_GB); $db=ngDb(); $db->beginTransaction();
            try {
                ngQ('DELETE FROM ng_user_servers WHERE server_id=?', array($sid));
                $ins=$db->prepare('INSERT INTO ng_user_servers (user_id,server_id,quota_bytes,used_bytes,enabled) VALUES (?,?,?,0,1)');
                foreach($users as $uid) $ins->execute(array((int)$uid,$sid,$q));
                $db->commit();
            } catch(Throwable $e){ $db->rollBack(); throw $e; }
            ngLog(null,'server_distributed',"server=$sid users=".count($users)); ngCacheFlush();
            ngJson(array('success'=>true,'assigned'=>count($users),'per_gb'=>$gb));
        }

        case 'create-serial': ngCacheFlush(); ngJson(array('serial'=>ngUserCreate(ngBody()),'success'=>true));
        case 'disable-serial': { $k=ngStr(ngBody(),'key'); $n=ngQ("UPDATE ng_users SET status='disabled' WHERE serial_key=?", array($k))->rowCount(); ngLog(null,'serial_disabled',$k); ngCacheFlush(); ngJson(array('success'=>$n>0)); }

        case 'save-rules': {
            $i=ngBody(); $rules=isset($i['rules'])?$i['rules']:$i;
            if(!isset($rules['direct'])&&!isset($rules['proxy'])&&!isset($rules['block'])) ngJson(array('error'=>'فرمت نامعتبر'),400);
            if(!ngTable('ng_rules')) ngDb()->exec("CREATE TABLE IF NOT EXISTS ng_rules (id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,name VARCHAR(128),rules_json LONGTEXT,is_default TINYINT(1) DEFAULT 0) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            $json=json_encode($rules,JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES);
            $ex=ngDb()->query('SELECT id FROM ng_rules WHERE is_default=1 LIMIT 1')->fetch();
            if($ex) ngQ('UPDATE ng_rules SET rules_json=? WHERE id=?', array($json,$ex['id']));
            else ngQ('INSERT INTO ng_rules (name,rules_json,is_default) VALUES (?,?,1)', array('قوانین پیش‌فرض',$json));
            ngLog($admin['id'],'rules_saved'); ngCacheFlush(); ngJson(array('success'=>true));
        }

        case 'tickets': {
            require_once __DIR__.'/../services/SupportService.php';
            SupportService::schema();
            $status = ngStr($_GET, 'status', '');
            $where = in_array($status, array('open','closed'), true) ? 'WHERE t.status = ?' : '';
            $sql = "SELECT t.*, u.username, u.serial_key AS user_serial, u.bale_user_id FROM ng_tickets t LEFT JOIN ng_users u ON u.id = t.user_id $where ORDER BY t.id DESC LIMIT 200";
            $st = ngDb()->prepare($sql);
            $st->execute($where ? array($status) : array());
            $rows = $st->fetchAll();
            foreach ($rows as &$r) {
                $r['replies'] = SupportService::replies($r);
                // متن فنی گزارش خطا (نسخه، دستگاه، لاگ‌ها) برای مدیر
                $r['meta'] = (string)($r['meta'] ?? '');
            }
            unset($r);
            ngJson($rows);
        }
        case 'ticket-detail': {
            require_once __DIR__.'/../services/SupportService.php';
            $id = ngInt($_GET['id'] ?? 0);
            $st = ngDb()->prepare('SELECT * FROM ng_tickets WHERE id = ? LIMIT 1');
            $st->execute(array($id));
            $r = $st->fetch();
            if (!$r) ngJson(array('error' => 'تیکت پیدا نشد.'), 404);
            $r['replies'] = SupportService::replies($r);
            ngJson($r);
        }
        case 'ticket-reply': {
            require_once __DIR__.'/../services/SupportService.php';
            $i = ngBody();
            $id = ngInt($i['id'] ?? 0);
            $text = trim((string)($i['text'] ?? ''));
            if (!$id || $text === '') ngJson(array('error' => 'متن پاسخ لازم است.'), 400);
            SupportService::addReply($id, $text, true);
            $st = ngDb()->prepare('SELECT * FROM ng_tickets WHERE id = ? LIMIT 1');
            $st->execute(array($id));
            $t = $st->fetch();
            $sent = false;
            if ($t) $sent = SupportService::notifyUser($t, $text);
            ngLog(null, 'ticket_replied', '#' . $id);
            ngJson(array('success' => true, 'bale' => $sent));
        }
        case 'ticket-close': {
            require_once __DIR__.'/../services/SupportService.php';
            $id = ngInt(ngBody()['id'] ?? 0);
            if (!$id) ngJson(array('error' => 'شناسه لازم است.'), 400);
            ngQ("UPDATE ng_tickets SET status='closed', updated_at=NOW() WHERE id=?", array($id));
            ngJson(array('success' => true));
        }
        case 'plans': ngJson(ngTable('ng_plans') ? ngDb()->query('SELECT * FROM ng_plans ORDER BY sort_order ASC,id ASC')->fetchAll() : array());
        case 'create-plan': {
            $i=ngBody(); $n=ngStr($i,'name'); $gb=ngFlt($i['traffic_gb'] ?? 0); $pr=ngInt($i['price_toman'] ?? 0);
            if($n===''||$gb<=0||$pr<=0) ngJson(array('error'=>'نام، حجم و قیمت لازم است.'),400);
            ngQ('INSERT INTO ng_plans (name,traffic_gb,price_toman,days,sort_order,enabled) VALUES (?,?,?,?,?,1)', array($n,$gb,$pr,max(1,ngInt($i['days'] ?? 30,30)),ngInt($i['sort_order'] ?? 0)));
            ngCacheFlush(); ngJson(array('id'=>(int)ngDb()->lastInsertId(),'success'=>true));
        }
                case 'update-plan': {
            $i = ngBody(); $id = ngInt($i['id'] ?? 0);
            if (!$id) ngJson(array('error' => 'شناسه پلن لازم است.'), 400);
            $p = ngQ('SELECT * FROM ng_plans WHERE id=?', array($id))->fetch();
            if (!$p) ngJson(array('error' => 'پلن یافت نشد.'), 404);
            $name = ngStr($i, 'name'); $gb = ngFlt($i['traffic_gb'] ?? 0); $price = ngInt($i['price_toman'] ?? 0);
            if ($name === '' || $gb <= 0 || $price <= 0) ngJson(array('error' => 'نام، حجم و قیمت معتبر لازم است.'), 400);
            $days = max(1, ngInt($i['days'] ?? 30, 30));
            $sort = ngInt($i['sort_order'] ?? 0);
            $enabled = isset($i['enabled']) ? (ngInt($i['enabled']) ? 1 : 0) : (int)$p['enabled'];
            ngQ('UPDATE ng_plans SET name=?, traffic_gb=?, price_toman=?, days=?, sort_order=?, enabled=? WHERE id=?',
                array($name, $gb, $price, $days, $sort, $enabled, $id));
            ngLog($admin['id'] ?? null, 'plan_updated', '#' . $id . ' ' . $name);
            ngCacheFlush();
            ngJson(array('success' => true, 'id' => $id));
        }
        case 'delete-plan': ngQ('DELETE FROM ng_plans WHERE id=?', array(ngInt(ngBody()['id'] ?? 0))); ngCacheFlush(); ngJson(array('success'=>true));
        case 'pending-orders': {
            if(!ngTable('ng_orders')) ngJson(array());
            require_once __DIR__.'/../services/ReceiptService.php';
            ReceiptService::schema();   // ستون‌های receipt_path و receipt_note در صورت نبود ساخته می‌شوند
            $rows = ngDb()->query("SELECT o.*,u.serial_key,u.username,u.bale_user_id,u.phone AS user_phone FROM ng_orders o LEFT JOIN ng_users u ON u.id=o.user_id WHERE o.status='pending' ORDER BY o.created_at ASC LIMIT 300")->fetchAll();
            require_once __DIR__.'/../services/OrderService.php';
            foreach ($rows as &$r) {
                $r['receipt_file_id'] = OrderService::receiptFileId($r['receipt_image'] ?? '');
                // رسید سایت/آپلود دستی شناسهٔ بله ندارند و فقط فایل محلی دارند
                $r['has_local'] = ReceiptService::localFile($r) !== '' ? 1 : 0;
                $r['has_receipt'] = ($r['receipt_file_id'] !== '' || $r['has_local']) ? 1 : 0;
                $r['source'] = $r['has_local'] ? 'site' : ($r['receipt_file_id'] !== '' ? 'bot' : '');
                // کد پیگیری: اگر روی سفارش نیست، از شناسه بازسازی می‌شود
                if (trim((string)($r['site_code'] ?? '')) === '') {
                    $r['site_code'] = strtoupper(substr(hash('sha256', 'ng-site-order-' . (int)$r['id']), 0, 8));
                }
                // موبایل: ستون سفارش، وگرنه موبایل ثبت‌شدهٔ کاربر
                $ph = trim((string)($r['phone'] ?? ''));
                if ($ph === '') $ph = trim((string)($r['user_phone'] ?? ''));
                $r['phone'] = $ph;
                unset($r['receipt_image'], $r['receipt_path'], $r['user_phone']);
            }
            unset($r);
            ngJson($rows);
        }
        case 'approve-order': {
            $i=ngBody(); $id=ngInt($i['id'] ?? 0);
            if(!$id) ngJson(array('error'=>'شناسه سفارش لازم است.'),400);
            require_once __DIR__.'/../services/OrderService.php';
            try {
                $r = OrderService::approve($id, ngStr($i,'note') ?: null);
                ngLog((int)$r['user_id'],'order_approved',"#$id {$r['gb']}GB");
                ngCacheFlush();
                if (!empty($r['bale_user_id'])) {
                    require_once __DIR__.'/../services/BaleBotService.php';
                    BaleBotService::notifyOrderResult($r['bale_user_id'], $id, 'approved',
                        "📦 {$r['gb']} گیگابایت • {$r['days']} روز");
                }
                ngJson(array('success'=>true,'gb'=>$r['gb'],'user_id'=>$r['user_id'],
                    'provisioned'=>$r['provisioned'],
                    'provision_error'=>(string)($r['provision_error'] ?? '')));
            } catch(Throwable $e) {
                ngJson(array('error'=>$e->getMessage(),'code'=>'APPROVE'),400);
            }
        }
        case 'reject-order': {
            $i=ngBody(); $id=ngInt($i['id'] ?? 0);
            if(!$id) ngJson(array('error'=>'شناسه سفارش لازم است.'),400);
            require_once __DIR__.'/../services/OrderService.php';
            try {
                $r = OrderService::reject($id, ngStr($i,'reason'));
                ngLog((int)$r['user_id'],'order_rejected',"#$id");
                ngCacheFlush();
                if (!empty($r['bale_user_id'])) {
                    require_once __DIR__.'/../services/BaleBotService.php';
                    BaleBotService::notifyOrderResult($r['bale_user_id'], $id, 'rejected', $r['reason']);
                }
                ngJson(array('success'=>true));
            } catch(Throwable $e) {
                ngJson(array('error'=>$e->getMessage()),400);
            }
        }
        case 'upload-receipt': {
            $i=ngBody(); $id=ngInt($i['id'] ?? 0); $data=(string)($i['data'] ?? '');
            if(!$id) ngJson(array('error'=>'شناسه سفارش لازم است.'),400);
            if($data==='') ngJson(array('error'=>'فایلی انتخاب نشده است.'),400);
            if(strpos($data,'base64,')!==false) $data=substr($data,strpos($data,'base64,')+7);
            $bin=base64_decode($data,true);
            if($bin===false||strlen($bin)<100) ngJson(array('error'=>'فایل تصویر معتبر نیست.'),400);
            if(strlen($bin)>8*1024*1024) ngJson(array('error'=>'حجم تصویر بیش از ۸ مگابایت است.'),413);
            $ext='jpg';
            if(substr($bin,0,8)==="\x89PNG\r\n\x1a\n") $ext='png';
            elseif(substr($bin,0,4)==='RIFF'&&substr($bin,8,4)==='WEBP') $ext='webp';
            elseif(substr($bin,0,3)==="\xFF\xD8\xFF") $ext='jpg';
            else ngJson(array('error'=>'فقط تصویر JPG، PNG یا WEBP پذیرفته می‌شود.'),400);
            require_once __DIR__.'/../services/ReceiptService.php';
            ReceiptService::schema();
            $name='u'.$id.'-'.substr(hash('sha256',$bin.microtime()),0,12).'.'.$ext;
            $path=ReceiptService::dir().'/'.$name;
            if(@file_put_contents($path,$bin,LOCK_EX)===false) ngJson(array('error'=>'ذخیره روی دیسک ناموفق بود؛ دسترسی پوشهٔ storage/receipts را بررسی کنید.'),500);
            @chmod($path,0644);
            ReceiptService::storePath($id,$name);
            ngLog(null,'receipt_uploaded','#'.$id);
            ngCacheFlush();
            ngJson(array('success'=>true,'file'=>$name));
        }
        case 'backfill-codes': {
            ngEnsureSchema();
            require_once __DIR__.'/../services/ReceiptService.php';
            try {
                ngDb()->exec("ALTER TABLE ng_orders ADD COLUMN `site_code` VARCHAR(16) NULL");
            } catch (Throwable $e) {}
            try {
                $rows = ngDb()->query("SELECT id FROM ng_orders WHERE site_code IS NULL OR site_code=''")->fetchAll();
                $n = 0;
                $up = ngDb()->prepare('UPDATE ng_orders SET site_code = ? WHERE id = ?');
                foreach ($rows as $r) {
                    $code = strtoupper(substr(hash('sha256', 'ng-site-order-' . (int)$r['id']), 0, 8));
                    $up->execute(array($code, (int)$r['id']));
                    $n++;
                }
                ngLog(null, 'site_codes_backfilled', 'count=' . $n);
                ngJson(array('success' => true, 'updated' => $n));
            } catch (Throwable $e) {
                ngJson(array('error' => $e->getMessage()), 400);
            }
        }
        case 'request-receipt': {
            $i=ngBody(); $id=ngInt($i['id'] ?? 0);
            if(!$id) ngJson(array('error'=>'شناسه سفارش لازم است.'),400);
            $o=ngQ('SELECT o.*,u.bale_user_id FROM ng_orders o LEFT JOIN ng_users u ON u.id=o.user_id WHERE o.id=?',array($id))->fetch();
            if(!$o) ngJson(array('error'=>'سفارش یافت نشد.'),404);
            if(empty($o['bale_user_id'])) ngJson(array('error'=>'این سفارش به کاربر بله وصل نیست.'),400);
            require_once __DIR__.'/../services/BaleBotService.php';
            $ok = BaleBotService::requestReceiptAgain($o['bale_user_id'], $id);
            ngLog((int)$o['user_id'],'receipt_requested','#'.$id);
            ngJson(array('success'=>(bool)$ok));
        }
        case 'payment-settings': { $o=array(); foreach(array('card_number','card_holder','price_per_gb','min_custom_gb','auto_approve_under') as $k) $o[$k]=ngGet($k,''); ngJson($o); }

        case 'bot-set-webhook': ngBotProxy('setWebhook','POST');
        case 'bot-delete-webhook': ngBotProxy('deleteWebhook','POST');
        case 'bot-get-webhook': ngBotProxy('getWebhookInfo','GET');
        case 'bot-get-me': ngBotProxy('getMe','GET');
        case 'bot-send-message': ngBotProxy('sendMessage','POST');
        /* ==================== اعلان‌های برنامه ==================== */
        case 'notices-list': {
            ngNoticeSchema();
            ngNoticesMirror();   // اگر آینه عقب مانده باشد، با باز کردن این تب همگام می‌شود
            $rows = ngQ("SELECT * FROM ng_notices ORDER BY pinned DESC, created_at DESC LIMIT 200")->fetchAll();
            $out = array();
            foreach ($rows as $r) {
                $pl = array();
                if (!empty($r['payload'])) { $j = json_decode((string)$r['payload'], true); if (is_array($j)) $pl = $j; }
                $out[] = array(
                    'id' => (int)$r['id'], 'kind' => $r['kind'], 'severity' => $r['severity'],
                    'title_fa' => $r['title_fa'], 'title_en' => $r['title_en'],
                    'body_fa' => $r['body_fa'], 'body_en' => $r['body_en'],
                    'media_kind' => $r['media_kind'], 'media_url' => $r['media_url'], 'media_sha256' => $r['media_sha256'],
                    'payload' => $pl, 'audience' => $r['audience'], 'pinned' => (int)$r['pinned'],
                    'active' => (int)$r['active'], 'starts_at' => $r['starts_at'], 'expires_at' => $r['expires_at'],
                    'created_at' => (int)$r['created_at'], 'views' => (int)$r['views']
                );
            }
            ngJson(array('success' => true, 'notices' => $out));
        }
        case 'notices-save': {
            ngNoticeSchema();
            $in = ngBody();
            $id = ngInt(isset($in['id']) ? $in['id'] : 0);
            $kind = ngStr($in, 'kind', 'text');
            if (!in_array($kind, array('text', 'discount', 'server', 'link', 'poll'), true)) $kind = 'text';
            $sev = ngStr($in, 'severity', 'info');
            if (!in_array($sev, array('info', 'success', 'warn', 'danger'), true)) $sev = 'info';
            $aud = ngStr($in, 'audience', 'all');
            if (!in_array($aud, array('all', 'licensed', 'guest', 'device'), true)) $aud = 'all';
            $tFa = mb_substr(ngStr($in, 'title_fa'), 0, 190);
            $tEn = mb_substr(ngStr($in, 'title_en'), 0, 190);
            if ($tFa === '' && $tEn === '') ngJson(array('error' => 'عنوان اعلان لازم است.'), 400);
            $bFa = ngStr($in, 'body_fa'); $bEn = ngStr($in, 'body_en');
            $mKind = ngStr($in, 'media_kind'); if (!in_array($mKind, array('', 'image', 'video'), true)) $mKind = '';
            $mUrl = ngStr($in, 'media_url');
            if ($mUrl !== '' && !preg_match('#^https://#i', $mUrl)) ngJson(array('error' => 'آدرس رسانه باید https باشد.'), 400);
            $mSha = strtolower(ngStr($in, 'media_sha256'));
            if ($mSha !== '' && !preg_match('/^[a-f0-9]{64}$/', $mSha)) $mSha = '';
            $payload = isset($in['payload']) ? $in['payload'] : array();
            // اعلان «دستگاه خاص» بدون شناسهٔ هدف معنا ندارد
            if ($aud === 'device') {
                $target = is_array($payload) ? trim((string)(isset($payload['target']) ? $payload['target'] : '')) : '';
                if ($target === '') ngJson(array('error' => 'برای اعلان دستگاه خاص، شناسهٔ دستگاه یا سریال لازم است.'), 400);
                $payload['target'] = mb_substr($target, 0, 120);
            }
            $plJson = is_array($payload) ? json_encode($payload, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES) : '{}';
            $pinned = !empty($in['pinned']) ? 1 : 0;
            $active = array_key_exists('active', $in) ? (!empty($in['active']) ? 1 : 0) : 1;
            $starts = ngInt(isset($in['starts_at']) ? $in['starts_at'] : 0);
            $ends = ngInt(isset($in['expires_at']) ? $in['expires_at'] : 0);
            $startsV = $starts > 0 ? $starts : null;
            $endsV = $ends > 0 ? $ends : null;
            if ($startsV && $endsV && $endsV <= $startsV) ngJson(array('error' => 'پایان باید بعد از شروع باشد.'), 400);

            if ($id > 0) {
                ngQ("UPDATE ng_notices SET kind=?, severity=?, title_fa=?, title_en=?, body_fa=?, body_en=?, media_kind=?, media_url=?, media_sha256=?, payload=?, audience=?, pinned=?, active=?, starts_at=?, expires_at=? WHERE id=?",
                    array($kind, $sev, $tFa, $tEn, $bFa, $bEn, $mKind, $mUrl, $mSha, $plJson, $aud, $pinned, $active, $startsV, $endsV, $id));
            } else {
                ngQ("INSERT INTO ng_notices (kind,severity,title_fa,title_en,body_fa,body_en,media_kind,media_url,media_sha256,payload,audience,pinned,active,starts_at,expires_at,created_at)
                     VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    array($kind, $sev, $tFa, $tEn, $bFa, $bEn, $mKind, $mUrl, $mSha, $plJson, $aud, $pinned, $active, $startsV, $endsV, time()));
                $id = (int)ngDb()->lastInsertId();
            }
            ngLog($admin['id'], 'notice_saved', 'id=' . $id . ' kind=' . $kind);
            ngNoticesMirror();
            ngCacheFlush();
            ngJson(array('success' => true, 'id' => $id));
        }
        case 'notices-delete': {
            ngNoticeSchema();
            $in = ngBody();
            $id = ngInt(isset($in['id']) ? $in['id'] : 0);
            if ($id <= 0) ngJson(array('error' => 'شناسه لازم است.'), 400);
            ngQ("DELETE FROM ng_notices WHERE id=?", array($id));
            ngLog($admin['id'], 'notice_deleted', 'id=' . $id);
            ngNoticesMirror();
            ngCacheFlush();
            ngJson(array('success' => true));
        }
        case 'hash-url': {
            // هش SHA-256 فایل نصبی را از لینک https حساب می‌کند (بدون ذخیرهٔ فایل روی دیسک)
            $in = ngBody();
            $url = trim((string)(isset($in['url']) ? $in['url'] : ''));
            if (!preg_match('#^https://#i', $url)) ngJson(array('error' => 'فقط لینک https مجاز است.'), 400);
            if (!function_exists('curl_init')) ngJson(array('error' => 'cURL روی هاست فعال نیست.'), 500);
            $ch = curl_init($url);
            curl_setopt_array($ch, array(
                CURLOPT_RETURNTRANSFER => false,
                CURLOPT_FOLLOWLOCATION => true,
                CURLOPT_MAXREDIRS => 3,
                CURLOPT_TIMEOUT => 180,
                CURLOPT_CONNECTTIMEOUT => 10,
                CURLOPT_SSL_VERIFYPEER => true,
                CURLOPT_SSL_VERIFYHOST => 2,
                CURLOPT_USERAGENT => 'NetGozar-Hash/1.0',
                CURLOPT_WRITEFUNCTION => function ($c, $data) { return strlen($data); }
            ));
            $ctx = hash_init('sha256');
            $size = 0;
            curl_setopt($ch, CURLOPT_WRITEFUNCTION, function ($c, $data) use ($ctx, &$size) {
                hash_update($ctx, $data); $size += strlen($data); return strlen($data);
            });
            $ok = curl_exec($ch);
            $err = curl_error($ch);
            $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
            curl_close($ch);
            if ($ok === false) ngJson(array('error' => 'دانلود فایل ناموفق: ' . $err), 502);
            if ($code !== 200) ngJson(array('error' => 'سرور فایل پاسخ ' . $code . ' داد.'), 502);
            if ($size < 1024) ngJson(array('error' => 'فایل خیلی کوچک است — لینک را بررسی کن.'), 400);
            ngJson(array('success' => true, 'sha256' => hash_final($ctx), 'size' => $size));
        }

        case 'bot-preview': {
            require_once __DIR__ . '/../services/BaleBotService.php';
            try {
                $bot = new BaleBotService();
                ngJson($bot->preview());
            } catch (Throwable $e) {
                ngJson(array('ok' => false, 'error' => 'پیش‌نمایش ناموفق: ' . $e->getMessage()), 500);
            }
            break;
        }

        case 'logs': {
            if(!ngTable('ng_logs')) ngJson(array('logs'=>array(),'total'=>0));
            $page=max(1,ngInt($_GET['page'] ?? 1,1)); $limit=min(500,max(20,ngInt($_GET['limit'] ?? 100,100)));
            $q=trim((string)($_GET['search'] ?? '')); $f=trim((string)($_GET['filter'] ?? ''));
            $w=array(); $p=array();
            if($q!==''){ $w[]='(l.action LIKE ? OR l.detail LIKE ? OR u.username LIKE ? OR u.serial_key LIKE ?)'; array_push($p,"%$q%","%$q%","%$q%","%$q%"); }
            if($f!==''){ $w[]='l.action LIKE ?'; $p[]="%$f%"; }
            $where=$w?('WHERE '.implode(' AND ',$w)):'';
            $total=(int)ngQ("SELECT COUNT(*) c FROM ng_logs l LEFT JOIN ng_users u ON u.id=l.user_id $where",$p)->fetch()['c'];
            $off=($page-1)*$limit;
            $rows=ngQ("SELECT l.*,u.username,u.serial_key FROM ng_logs l LEFT JOIN ng_users u ON u.id=l.user_id $where ORDER BY l.id DESC LIMIT ".(int)$limit.' OFFSET '.(int)$off,$p)->fetchAll();
            ngJson(array('logs'=>$rows,'total'=>$total,'page'=>$page,'limit'=>$limit));
        }

        default: ngJson(array('error' => 'اکشن نامعتبر: ' . $action), 400);
    }
} catch (Throwable $e) {
    ngJson(array('error' => $e->getMessage()), 400);
}