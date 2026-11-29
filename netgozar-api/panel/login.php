<?php
/**
 * panel/login.php — ورود پنل مدیر، کاملاً سمت سرور
 *
 * چرا این فایل؟ صفحهٔ ورود قبلی با JavaScript و fetch کار می‌کرد؛ اگر JS
 * خطا می‌داد یا پاسخ JSON خراب بود، هیچ پیامی دیده نمی‌شد و «هیچ اتفاقی»
 * نمی‌افتاد. اینجا فرم معمولی POST می‌شود، PHP خودش بررسی می‌کند، کوکی
 * نشست را می‌گذارد و به پنل می‌فرستد. به JavaScript وابسته نیست.
 *
 * نشانی: /<مسیر سایت>/panel/login.php
 * پارامترهای اختیاری:
 *   ?logout=1   خروج (پاک‌کردن کوکی)
 *   ?debug=1    نمایش جزئیات تشخیصی
 */

error_reporting(E_ALL);
ini_set('display_errors', '0');
ini_set('log_errors', '1');

// بافر خروجی: اگر config.php یا هر فایلی خروجی ناخواسته (BOM/فاصله) تولید کند،
// هدر Location همچنان ارسال می‌شود و صفحه سفید/بدون‌انتقال پیش نمی‌آید.
ob_start();

$NG_TTL = 604800;
$DONE = false;

/* ---------- خطای کشنده را به‌جای صفحهٔ سفید نشان بده ---------- */
register_shutdown_function(function () use (&$DONE) {
    if ($DONE) return;
    $err = error_get_last();
    if (!$err) return;
    if (!in_array($err['type'], array(E_ERROR, E_PARSE, E_CORE_ERROR, E_COMPILE_ERROR, E_USER_ERROR), true)) return;
    while (ob_get_level() > 0) ob_end_clean();
    if (!headers_sent()) { http_response_code(200); header('Content-Type: text/html; charset=utf-8'); }
    $m = htmlspecialchars($err['message'], ENT_QUOTES, 'UTF-8');
    $f = htmlspecialchars(basename($err['file']), ENT_QUOTES, 'UTF-8');
    echo '<!doctype html><html lang="fa" dir="rtl"><meta charset="utf-8"><title>خطا</title>';
    echo '<body style="font:15px/1.9 Tahoma,sans-serif;background:#0b1020;color:#e8ecf8;padding:24px">';
    echo '<h2 style="color:#ff5d6c">login.php اجرا نشد</h2>';
    echo '<p>خطای PHP در <code>' . $f . '</code> خط ' . (int)$err['line'] . ':</p>';
    echo '<pre style="background:#141b31;padding:14px;border-radius:10px;direction:ltr;text-align:left;white-space:pre-wrap">' . $m . '</pre>';
    echo '</body></html>';
    exit;
});

/* ---------- پیدا کردن config.php ---------- */
$CFG = null;
$CFG_TRIED = array();
foreach (array(
    dirname(__DIR__) . '/config.php',        // panel/ -> ریشهٔ api
    dirname(__DIR__, 2) . '/config.php',
    __DIR__ . '/../config.php',
    __DIR__ . '/config.php',
) as $p) {
    $CFG_TRIED[] = $p;
    if (is_file($p)) { $CFG = $p; break; }
}
$FATAL = '';
if ($CFG === null) {
    $FATAL = 'فایل config.php پیدا نشد. login.php باید داخل پوشهٔ panel و کنار ریشهٔ api باشد.';
} else {
    try { require_once $CFG; } catch (Exception $e) { $FATAL = 'config.php: ' . $e->getMessage(); }
    catch (Error $e) { $FATAL = 'config.php: ' . $e->getMessage(); }
}

// همان توابع ساخت/بررسی توکن که پنل استفاده می‌کند؛ تضمین سازگاری امضا و کلید
$ADMIN_LIB = false;
if ($FATAL === '') {
    $libPath = dirname(__DIR__) . '/routes/admin.php';
    if (is_file($libPath)) {
        try {
            if (!defined('NG_LIB_ONLY')) define('NG_LIB_ONLY', 1);
            require_once $libPath;      // با NG_LIB_ONLY روتر آن اجرا نمی‌شود
            $ADMIN_LIB = function_exists('ngTokenMake') && function_exists('ngTokenRead');
        } catch (Exception $e) { $ADMIN_LIB = false; }
        catch (Error $e) { $ADMIN_LIB = false; }
    }
}

/* ---------- دیتابیس ---------- */
function lgDb(&$err) {
    $err = '';
    if (function_exists('getDb')) {
        try { $p = getDb(); $p->query('SELECT 1')->fetch(); return $p; }
        catch (Exception $e) { $err = $e->getMessage(); }
        catch (Error $e) { $err = $e->getMessage(); }
    }
    if (defined('DB_HOST') && defined('DB_NAME') && defined('DB_USER')) {
        try {
            $pdo = new PDO(
                'mysql:host=' . DB_HOST . ';dbname=' . DB_NAME . ';charset=utf8mb4',
                DB_USER, defined('DB_PASS') ? DB_PASS : '',
                array(PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION, PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC)
            );
            $pdo->query('SELECT 1')->fetch();
            return $pdo;
        } catch (Exception $e) { $err = $e->getMessage(); }
    }
    if ($err === '') $err = 'اطلاعات دیتابیس در config.php نیست.';
    return null;
}

function lgCols($pdo, $t) {
    try { $o = array(); foreach ($pdo->query('SHOW COLUMNS FROM `' . $t . '`')->fetchAll() as $r) $o[] = $r['Field']; return $o; }
    catch (Exception $e) { return array(); }
}
function lgHasTable($pdo, $t) {
    try {
        $s = $pdo->prepare('SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ?');
        $s->execute(array($t));
        return (int)$s->fetchColumn() > 0;
    } catch (Exception $e) { return false; }
}
function lgPassOk($plain, $stored) {
    $stored = trim((string)$stored);
    if ($stored === '') return false;
    if ($stored[0] === '$' && @password_verify($plain, $stored)) return true;
    if (preg_match('/^[a-f0-9]{32}$/i', $stored) && hash_equals(strtolower($stored), md5($plain))) return true;
    if (preg_match('/^[a-f0-9]{40}$/i', $stored) && hash_equals(strtolower($stored), sha1($plain))) return true;
    if (preg_match('/^[a-f0-9]{64}$/i', $stored) && hash_equals(strtolower($stored), hash('sha256', $plain))) return true;
    return hash_equals($stored, $plain);
}
function lgSub($s, $n) {
    $s = (string)$s;
    return function_exists('mb_substr') ? mb_substr($s, 0, $n, 'UTF-8') : substr($s, 0, $n);
}
function lgMask($s) {
    $s = (string)$s;
    $len = function_exists('mb_strlen') ? mb_strlen($s, 'UTF-8') : strlen($s);
    if ($len <= 1) return $s === '' ? '(خالی)' : $s;
    $f = function_exists('mb_substr') ? mb_substr($s, 0, 1, 'UTF-8') : substr($s, 0, 1);
    return $f . str_repeat('•', min(14, $len - 1));
}

/* ---------- انتقال مقاوم: هدر، و اگر هدر ممکن نبود HTML ---------- */
function lgGo($target) {
    while (ob_get_level() > 0) { ob_end_clean(); }
    if (!headers_sent()) {
        header('Location: ' . $target, true, 302);
        exit;
    }
    $u = htmlspecialchars($target, ENT_QUOTES, 'UTF-8');
    echo '<!doctype html><html lang="fa" dir="rtl"><head><meta charset="utf-8">'
       . '<meta http-equiv="refresh" content="0;url=' . $u . '">'
       . '<title>انتقال به پنل</title></head>'
       . '<body style="font:15px/1.9 Tahoma,sans-serif;background:#04080f;color:#e8ecf8;padding:24px">'
       . '<p>ورود موفق بود.</p>'
       . '<p><a href="' . $u . '" style="color:#22d3ee;font-weight:700">اگر منتقل نشدی، اینجا را بزن</a></p>'
       . '<script>try{location.replace(' . json_encode($target) . ')}catch(e){}</script>'
       . '</body></html>';
    exit;
}

/* ---------- کلید امضای نشست (همان منطق admin.php) ---------- */
function lgSecret($pdo) {
    $val = '';
    try {
        $r = $pdo->query("SELECT value FROM ng_settings WHERE key_name = '_auth_secret' ORDER BY 1 LIMIT 1")->fetch();
        if ($r && strlen(trim((string)$r['value'])) >= 32) $val = trim((string)$r['value']);
    } catch (Exception $e) {}
    if ($val === '') {
        $f = dirname(__DIR__) . '/cache/auth.secret';
        if (is_file($f)) { $s = trim((string)@file_get_contents($f)); if (strlen($s) >= 32) $val = $s; }
    }
    if ($val === '') {
        try { $val = bin2hex(random_bytes(32)); } catch (Exception $e) { $val = hash('sha256', uniqid('', true) . mt_rand()); }
        try {
            $pdo->exec("DELETE FROM ng_settings WHERE key_name = '_auth_secret'");
            $st = $pdo->prepare("INSERT INTO ng_settings (key_name, value) VALUES ('_auth_secret', ?)");
            $st->execute(array($val));
        } catch (Exception $e) {
            $d = dirname(__DIR__) . '/cache';
            if (!is_dir($d)) @mkdir($d, 0755, true);
            @file_put_contents($d . '/auth.secret', $val);
        }
    }
    return $val;
}
function lgToken($name, $id, $secret) {
    $payload = rtrim(strtr(base64_encode(json_encode(array('u' => $name, 'i' => (int)$id, 'e' => time() + 604800), JSON_UNESCAPED_UNICODE)), '+/', '-_'), '=');
    return $payload . '.' . hash_hmac('sha256', $payload, $secret);
}

/* ---------- مسیر کوکی ---------- */
function lgCookiePath() {
    $script = isset($_SERVER['SCRIPT_NAME']) ? str_replace('\\', '/', $_SERVER['SCRIPT_NAME']) : '/panel/login.php';
    $dir = rtrim(dirname($script), '/');
    if (substr($dir, -6) === '/panel') $dir = substr($dir, 0, -6);
    return ($dir === '' || $dir === '.') ? '/' : $dir;
}
function lgIsHttps() {
    return (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off')
        || (isset($_SERVER['HTTP_X_FORWARDED_PROTO']) && strtolower($_SERVER['HTTP_X_FORWARDED_PROTO']) === 'https');
}
function lgSetCookie($token) {
    $path = lgCookiePath();
    $opts = array('expires' => time() + 604800, 'path' => $path, 'httponly' => true, 'samesite' => 'Lax');
    if (lgIsHttps()) $opts['secure'] = true;
    if (PHP_VERSION_ID >= 70300) { setcookie('ng_token', $token, $opts); }
    else { setcookie('ng_token', $token, time() + 604800, $path, '', lgIsHttps(), true); }
    $_COOKIE['ng_token'] = $token;
}

/* ---------- خروج ---------- */
if (isset($_GET['logout'])) {
    $path = lgCookiePath();
    setcookie('ng_token', '', time() - 3600, $path);
    $_COOKIE['ng_token'] = '';
}

/* ---------- محدودیت تلاش ---------- */
function lgRateLimit() {
    $dir = dirname(__DIR__) . '/cache/rl';
    if (!is_dir($dir)) { @mkdir($dir, 0750, true); @file_put_contents($dir . '/.htaccess', "Require all denied\nDeny from all\n"); }
    $ip = isset($_SERVER['REMOTE_ADDR']) ? $_SERVER['REMOTE_ADDR'] : '0';
    $f = $dir . '/login-' . substr(hash('sha256', $ip), 0, 24) . '.json';
    $now = time(); $hits = array();
    $fh = @fopen($f, 'c+');
    if (!$fh) return array(false, 0);
    flock($fh, LOCK_EX);
    $arr = json_decode((string)stream_get_contents($fh), true);
    if (is_array($arr)) foreach ($arr as $t) if ($t > $now - 600) $hits[] = $t;
    if (count($hits) >= 15) {
        flock($fh, LOCK_UN); fclose($fh);
        return array(true, 0);
    }
    $hits[] = $now;
    ftruncate($fh, 0); rewind($fh); fwrite($fh, json_encode($hits));
    flock($fh, LOCK_UN); fclose($fh);
    return array(false, 15 - count($hits));
}

/* ---------- بررسی ورود ---------- */
$db = null; $dbErr = '';
$error = ''; $errorCode = ''; $okUser = '';
$userCols = array(); $passCols = array(); $admins = array();

if ($FATAL === '') {
    $db = lgDb($dbErr);
    if ($db) {
        if (!lgHasTable($db, 'ng_admins')) {
            try {
                $db->exec("CREATE TABLE IF NOT EXISTS ng_admins (
                    id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
                    username VARCHAR(64) NOT NULL,
                    pass_hash VARCHAR(255) NOT NULL DEFAULT '',
                    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    last_login DATETIME NULL,
                    UNIQUE KEY uniq_ng_admin_user (username)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            } catch (Exception $e) {}
        }
        $cols = lgCols($db, 'ng_admins');
        foreach (array('username', 'user', 'user_name', 'name', 'login') as $c) if (in_array($c, $cols, true)) $userCols[] = $c;
        foreach (array('pass_hash', 'password_hash', 'password', 'passwd', 'pass') as $c) if (in_array($c, $cols, true)) $passCols[] = $c;
        try {
            $sel = array('id');
            if (in_array('last_login', $cols, true)) $sel[] = 'last_login';
            foreach ($userCols as $c) $sel[] = '`' . $c . '`';
            $admins = $db->query('SELECT ' . implode(',', $sel) . ' FROM ng_admins ORDER BY id ASC LIMIT 20')->fetchAll();
        } catch (Exception $e) {}
    }
}

if ($_SERVER['REQUEST_METHOD'] === 'POST' && $FATAL === '') {
    $u = isset($_POST['username']) ? trim((string)$_POST['username']) : '';
    $p = isset($_POST['password']) ? (string)$_POST['password'] : '';

    if (!$db) {
        $error = 'اتصال به دیتابیس برقرار نشد: ' . $dbErr; $errorCode = 'DB';
    } elseif ($u === '' || $p === '') {
        $error = 'نام کاربری و رمز عبور را وارد کنید.'; $errorCode = 'EMPTY';
    } else {
        list($limited, $left) = lgRateLimit();
        if ($limited) {
            $error = 'تلاش‌های ناموفق زیاد بود. ۱۰ دقیقه صبر کنید و دوباره تلاش کنید.'; $errorCode = 'RATE';
        } else {
            try {
                $row = null;
                if ($userCols) {
                    $w = array(); $a = array();
                    foreach ($userCols as $c) { $w[] = 'LOWER(`' . $c . '`) = LOWER(?)'; $a[] = $u; }
                    $st = $db->prepare('SELECT * FROM ng_admins WHERE ' . implode(' OR ', $w) . ' ORDER BY id ASC LIMIT 1');
                    $st->execute($a);
                    $row = $st->fetch();
                }

                if (!$row) {
                    // اگر هیچ حساب مدیری وجود ندارد، همین ورودی اولین حساب را می‌سازد
                    if (count($admins) === 0 && $userCols && $passCols) {
                        $names = array(); $vals = array();
                        foreach ($userCols as $c) { $names[] = '`' . $c . '`'; $vals[] = $u; }
                        $hash = password_hash($p, PASSWORD_DEFAULT);
                        foreach ($passCols as $c) { $names[] = '`' . $c . '`'; $vals[] = $hash; }
                        $db->prepare('INSERT INTO ng_admins (' . implode(',', $names) . ') VALUES (' . implode(',', array_fill(0, count($names), '?')) . ')')->execute($vals);
                        $st = $db->prepare('SELECT * FROM ng_admins WHERE id = ?');
                        $st->execute(array((int)$db->lastInsertId()));
                        $row = $st->fetch();
                    } else {
                        $error = 'نام کاربری «' . htmlspecialchars(lgSub($u, 40), ENT_QUOTES, 'UTF-8') . '» وجود ندارد.';
                        $errorCode = 'NO_USER';
                    }
                }

                if ($row && $error === '') {
                    $okCol = null;
                    foreach ($passCols as $c) {
                        if (isset($row[$c]) && lgPassOk($p, $row[$c])) { $okCol = $c; break; }
                    }
                    if ($okCol === null) {
                        $error = 'رمز عبور اشتباه است.'; $errorCode = 'BAD_PASS';
                        try { $db->prepare("INSERT INTO ng_logs (user_id, action, detail, ip_address) VALUES (?,?,?,?)")
                                 ->execute(array((int)$row['id'], 'login_failed', lgSub($u, 60), isset($_SERVER['REMOTE_ADDR']) ? $_SERVER['REMOTE_ADDR'] : '')); } catch (Exception $e) {}
                    } else {
                        $stored = trim((string)$row[$okCol]);
                        if ($stored === '' || $stored[0] !== '$' || password_needs_rehash($stored, PASSWORD_DEFAULT)) {
                            try { $db->prepare('UPDATE ng_admins SET `' . $okCol . '` = ? WHERE id = ?')->execute(array(password_hash($p, PASSWORD_DEFAULT), (int)$row['id'])); } catch (Exception $e) {}
                        }
                        try { $db->prepare('UPDATE ng_admins SET last_login = NOW() WHERE id = ?')->execute(array((int)$row['id'])); } catch (Exception $e) {}

                        $name = '';
                        foreach ($userCols as $c) { if (trim((string)$row[$c]) !== '') { $name = (string)$row[$c]; break; } }
                        if ($name === '') $name = $u;
                        $okUser = $name;

                        $secret = lgSecret($db);
                        $token = lgToken($name, (int)$row['id'], $secret);
                        $tokenCheck = 'builtin';
                        if ($ADMIN_LIB) {
                            try {
                                $t2 = ngTokenMake($name, (int)$row['id']);
                                $d2 = ngTokenRead($t2);
                                if (is_array($d2) && (string)$d2['u'] === (string)$name) { $token = $t2; $tokenCheck = 'ok'; }
                                else { $tokenCheck = 'fail'; }
                            } catch (Exception $e) { $tokenCheck = 'fail'; }
                            catch (Error $e) { $tokenCheck = 'fail'; }
                        }
                        lgSetCookie($token);

                        try { $db->prepare("INSERT INTO ng_logs (user_id, action, detail, ip_address) VALUES (?,?,?,?)")
                                 ->execute(array((int)$row['id'], 'login_success', lgSub($name, 60), isset($_SERVER['REMOTE_ADDR']) ? $_SERVER['REMOTE_ADDR'] : '')); } catch (Exception $e) {}

                        $DONE = true;
                        $target = 'index.php';
                        if (isset($_GET['next']) && preg_match('/^[a-zA-Z0-9._-]+\.(html|php)$/', (string)$_GET['next'])) $target = (string)$_GET['next'];
                        $base = rtrim(dirname(isset($_SERVER['SCRIPT_NAME']) ? $_SERVER['SCRIPT_NAME'] : '/panel/login.php'), '/');
                        // توکن یک بار در آدرس هم فرستاده می‌شود تا اگر هاست کوکی را حذف کند،
                        // index.php خودش کوکی را ست کند و آدرس را پاک کند.
                        lgGo(($base === '' ? '' : $base) . '/' . $target . '?t=' . rawurlencode($token));
                    }
                }
            } catch (Exception $e) {
                $error = 'خطا در بررسی ورود: ' . $e->getMessage(); $errorCode = 'EX';
            } catch (Error $e) {
                $error = 'خطا در بررسی ورود: ' . $e->getMessage(); $errorCode = 'ERR';
            }
        }
    }
}

$DONE = true;
$debug = isset($_GET['debug']) && $_GET['debug'] === '1';
$h = function ($s) { return htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8'); };
$hasCookie = !empty($_COOKIE['ng_token']);
?>
<!doctype html>
<html lang="fa" dir="rtl">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="theme-color" content="#071120">
<title>ورود به پنل — NetGozar</title>
<style>
  :root{--bg:#04080f;--card:#0d1a2b;--ln:#22344b;--tx:#e8ecf8;--mu:#8b9cba;--cy:#22d3ee;--te:#14b8a6;--bl:#3b82f6;--dg:#ff5d6c;--ok:#2fd47a;--wn:#ffb020}
  *{box-sizing:border-box}
  html,body{height:100%}
  body{margin:0;background:radial-gradient(900px 520px at 50% -12%,rgba(34,211,238,.14),transparent 62%),linear-gradient(170deg,#071120,#04080f);color:var(--tx);font:15px/1.8 Tahoma,system-ui,-apple-system,sans-serif;display:grid;place-items:center;padding:max(18px,env(safe-area-inset-top)) 16px max(18px,env(safe-area-inset-bottom));min-height:100%}
  .card{width:min(420px,100%);background:linear-gradient(165deg,#102338,#081422);border:1px solid var(--ln);border-radius:22px;padding:30px 24px 20px;box-shadow:0 24px 60px rgba(0,0,0,.45);position:relative;overflow:hidden;animation:in .34s cubic-bezier(.22,1,.36,1)}
  @keyframes in{from{opacity:0;transform:translateY(12px) scale(.985)}to{opacity:1;transform:none}}
  .card::before{content:"";position:absolute;inset:0 0 auto;height:2px;background:linear-gradient(90deg,transparent,var(--te),var(--cy),var(--bl),transparent)}
  .logo{width:62px;height:62px;margin:0 auto 12px;border-radius:19px;display:grid;place-items:center;font-size:22px;font-weight:900;color:#041820;background:linear-gradient(140deg,var(--te),var(--cy) 55%,var(--bl));box-shadow:0 10px 30px rgba(34,211,238,.22)}
  h1{text-align:center;font-size:19px;font-weight:900;margin:0}
  .sub{text-align:center;color:var(--mu);font-size:12px;margin:5px 0 18px}
  label.f{display:block;margin-bottom:12px}
  label.f>span{display:block;font-size:11.5px;font-weight:700;color:var(--mu);margin-bottom:6px}
  .wrap{position:relative;display:flex;align-items:center}
  .wrap input{width:100%;padding:12px 42px;border-radius:12px;font-size:15px;background:rgba(4,8,15,.62);border:1px solid var(--ln);color:var(--tx);outline:none;min-height:48px;direction:ltr;text-align:left;transition:border-color .15s,box-shadow .15s}
  .wrap input:focus{border-color:var(--cy);box-shadow:0 0 0 3px rgba(34,211,238,.15)}
  .ico{position:absolute;inset-inline-start:13px;width:17px;height:17px;color:#4a5f7d;pointer-events:none;fill:none;stroke:currentColor;stroke-width:2}
  .eye{position:absolute;inset-inline-end:6px;width:36px;height:36px;border:0;background:transparent;color:var(--mu);cursor:pointer;display:grid;place-items:center;border-radius:9px}
  .eye:hover{color:var(--cy);background:rgba(34,211,238,.08)}
  .rem{display:flex;align-items:center;gap:8px;font-size:12px;color:var(--mu);margin:2px 0 14px;cursor:pointer}
  .rem input{width:16px;height:16px;accent-color:var(--cy)}
  button.go{display:flex;align-items:center;justify-content:center;gap:8px;width:100%;padding:13px;border-radius:12px;font:800 14px/1 Tahoma,sans-serif;border:0;color:#041820;background:linear-gradient(135deg,var(--te),var(--cy) 58%,var(--bl));cursor:pointer;min-height:48px;box-shadow:0 8px 24px rgba(34,211,238,.2)}
  button.go:active{transform:scale(.99)}
  .err{background:rgba(255,93,108,.1);border:1px solid rgba(255,93,108,.42);color:#ffb3ba;border-radius:11px;padding:11px 13px;font-size:13px;font-weight:700;margin-bottom:14px;line-height:1.8}
  .ok{background:rgba(47,212,122,.1);border:1px solid rgba(47,212,122,.4);color:#8ff0b6;border-radius:11px;padding:11px 13px;font-size:13px;margin-bottom:14px}
  .warn{background:rgba(255,176,32,.1);border:1px solid rgba(255,176,32,.4);color:#ffd591;border-radius:11px;padding:11px 13px;font-size:12.5px;margin-bottom:14px;line-height:1.85}
  .foot{margin-top:16px;padding-top:13px;border-top:1px solid #1b2a3d;display:flex;justify-content:space-between;align-items:center;gap:10px;font-size:11.5px;color:#6b7f9c}
  .foot a{color:var(--cy);text-decoration:none;font-weight:700}
  .foot a:hover{text-decoration:underline}
  code{background:#0a1524;padding:2px 6px;border-radius:6px;direction:ltr;display:inline-block;font-size:12px}
  .dbg{margin-top:14px;background:#08131f;border:1px solid #1b2a3d;border-radius:12px;padding:12px;font:11px/1.9 Consolas,monospace;direction:ltr;text-align:left;color:#8b9cba;max-height:260px;overflow:auto;white-space:pre-wrap}
  .dbg b{color:#22d3ee}
  table{width:100%;border-collapse:collapse;font-size:12px;margin-top:8px}
  th,td{padding:5px 6px;border-bottom:1px solid #1b2a3d;text-align:right}
  th{color:#6b7f9c;font-weight:600}
  @media(max-width:420px){body{padding:12px}.card{padding:24px 18px 16px;border-radius:18px}.logo{width:54px;height:54px;font-size:19px}h1{font-size:17px}}
  @media(max-height:560px){body{place-items:start center;padding-top:14px}.logo{display:none}}
</style>
</head>
<body>
<div class="card">
  <div class="logo">NG</div>
  <h1>ورود به پنل مدیریت</h1>
  <div class="sub">NetGozar Control Center</div>

  <?php if ($FATAL !== ''): ?>
    <div class="err"><?= $h($FATAL) ?></div>
    <div class="warn">
      مسیرهای امتحان‌شده برای config.php:<br>
      <?php foreach ($CFG_TRIED as $t) echo '<code>' . $h($t) . '</code><br>'; ?>
    </div>
  <?php elseif ($error !== ''): ?>
    <div class="err"><?= $h($error) ?></div>
    <?php if ($errorCode === 'NO_USER'): ?>
      <div class="warn">
        نام کاربری را از فهرست پایین صفحهٔ <a href="../reset.php" style="color:#22d3ee">بازیابی</a> بردار،
        یا فایل <code>RESET.flag</code> را کنار <code>reset.php</code> بساز و رمز را از نو تعیین کن.
      </div>
    <?php elseif ($errorCode === 'BAD_PASS'): ?>
      <div class="warn">رمز اشتباه است. اگر مطمئن نیستی، از <a href="../reset.php" style="color:#22d3ee">بازیابی رمز</a> استفاده کن.</div>
    <?php elseif ($errorCode === 'DB'): ?>
      <div class="warn">اطلاعات دیتابیس در <code>config.php</code> را بررسی کن. خطا: <?= $h($dbErr) ?></div>
    <?php endif; ?>
  <?php elseif ($okUser !== ''): ?>
    <div class="ok">ورود موفق. اگر منتقل نشدی، <a href="index.html" style="color:#22d3ee">اینجا</a> را بزن.</div>
  <?php endif; ?>

  <?php if ($hasCookie && $okUser === '' && $error === ''): ?>
    <div class="warn">
      یک نشست قبلی روی این مرورگر هست. اگر پنل باز نشد،
      <a href="login.php?logout=1" style="color:#22d3ee">نشست را پاک کن</a> و دوباره وارد شو.
    </div>
  <?php endif; ?>

  <form method="post" action="login.php<?= $debug ? '?debug=1' : '' ?>" autocomplete="on">
    <label class="f"><span>نام کاربری</span>
      <div class="wrap">
        <svg class="ico" viewBox="0 0 24 24"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
        <input name="username" type="text" dir="ltr" autocapitalize="none" autocorrect="off" spellcheck="false" autocomplete="username" required value="<?= $h(isset($_POST['username']) ? $_POST['username'] : '') ?>" placeholder="username">
      </div>
    </label>
    <label class="f"><span>رمز عبور</span>
      <div class="wrap">
        <svg class="ico" viewBox="0 0 24 24"><path d="M21 2l-2 2m-7.6 7.6a5 5 0 1 1-7.1 7.1 5 5 0 0 1 7.1-7.1zm0 0L15.5 7.5m0 0l3 3L22 7l-3-3"/></svg>
        <input id="pw" name="password" type="password" dir="ltr" autocomplete="current-password" required placeholder="••••••••">
        <button class="eye" id="eye" type="button" aria-label="نمایش رمز">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
        </button>
      </div>
    </label>
    <label class="rem"><input type="checkbox" checked> مرا به خاطر بسپار</label>
    <button class="go" type="submit">ورود</button>
  </form>

  <div class="foot">
    <a href="../reset.php">فراموشی رمز؟</a>
    <a href="login.php?debug=1">تشخیص</a>
  </div>

  <?php if ($debug): ?>
    <div class="dbg">
<b>php</b>       <?= $h(PHP_VERSION) ?>

<b>config</b>    <?= $h($CFG ? $CFG : 'NOT FOUND') ?>

<b>db</b>        <?= $db ? 'OK' : ('FAIL — ' . $h($dbErr)) ?>

<b>userCols</b>  <?= $h(implode(', ', $userCols) ?: 'none') ?>

<b>passCols</b>  <?= $h(implode(', ', $passCols) ?: 'none') ?>

<b>admins</b>    <?= (int)count($admins) ?>

<b>cookiePath</b> <?= $h(lgCookiePath()) ?>

<b>https</b>     <?= lgIsHttps() ? 'yes' : 'no' ?>

<b>error</b>     <?= $h($errorCode ?: '—') ?>

<b>tokenCheck</b> <?= $h(isset($tokenCheck) ? $tokenCheck : '—') ?>

<b>adminLib</b>  <?= $ADMIN_LIB ? 'loaded' : 'not loaded' ?>

    </div>
    <?php if ($admins): ?>
      <table>
        <thead><tr><th>#</th><th>نام کاربری</th><th>آخرین ورود</th></tr></thead>
        <tbody>
        <?php foreach ($admins as $a):
            $nm = '';
            foreach ($userCols as $c) { if (isset($a[$c]) && trim((string)$a[$c]) !== '') { $nm = (string)$a[$c]; break; } }
        ?>
          <tr>
            <td><?= (int)$a['id'] ?></td>
            <td><code><?= $h($nm === '' ? '(خالی)' : $nm) ?></code></td>
            <td><?= $h(!empty($a['last_login']) ? $a['last_login'] : '—') ?></td>
          </tr>
        <?php endforeach; ?>
        </tbody>
      </table>
    <?php endif; ?>
  <?php endif; ?>
</div>
<script>
(function(){
  var pw=document.getElementById('pw'),eye=document.getElementById('eye');
  if(pw&&eye)eye.addEventListener('click',function(){var v=pw.type==='password';pw.type=v?'text':'password';try{pw.focus()}catch(e){}});
})();
</script>
</body>
</html>
