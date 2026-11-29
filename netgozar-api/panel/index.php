<?php
/**
 * panel/index.php — ورودی اصلی پنل
 *
 * چرا PHP و نه index.html خام؟ دو دلیل:
 *
 *  ۱) کوکی نشست HttpOnly است؛ جاوااسکریپت نمی‌تواند بخواندش. اینجا خود سرور
 *     توکن را می‌خواند و تأیید می‌کند، سپس در data-ng-token روی <body>
 *     می‌گذارد تا پنل بدون هیچ حدسی آن را بردارد. اگر توکن معتبر نباشد،
 *     مستقیم به صفحهٔ ورود فرستاده می‌شود.
 *
 *  ۲) index.html یک Content-Security-Policy با هش ثابت دارد. هر بار که
 *     اسکریپت‌های داخل صفحه تغییر کنند، هش‌ها کهنه می‌شوند و مرورگر کل
 *     جاوااسکریپت را بلاک می‌کند (همین باعث می‌شد ورود انجام شود ولی پنل
 *     باز نشود). اینجا هش‌ها از خود فایل محاسبه و جای‌گذاری می‌شوند.
 */

error_reporting(E_ALL);
ini_set('display_errors', '0');
ob_start();

$DONE = false;
register_shutdown_function(function () use (&$DONE) {
    if ($DONE) return;
    $e = error_get_last();
    if (!$e) return;
    if (!in_array($e['type'], array(E_ERROR, E_PARSE, E_CORE_ERROR, E_COMPILE_ERROR, E_USER_ERROR), true)) return;
    while (ob_get_level() > 0) ob_end_clean();
    if (!headers_sent()) { http_response_code(200); header('Content-Type: text/html; charset=utf-8'); }
    echo '<!doctype html><meta charset="utf-8"><body style="font:15px Tahoma,sans-serif;background:#04080f;color:#e8ecf8;padding:24px">';
    echo '<h2 style="color:#ff5d6c">index.php اجرا نشد</h2>';
    echo '<pre style="direction:ltr;text-align:left;white-space:pre-wrap">' . htmlspecialchars($e['message'] . ' @ ' . basename($e['file']) . ':' . $e['line'], ENT_QUOTES, 'UTF-8') . '</pre>';
    echo '<p><a href="login.php" style="color:#22d3ee">صفحهٔ ورود</a></p></body>';
    exit;
});

/* ---------- پیدا کردن config ---------- */
$CFG = null;
foreach (array(dirname(__DIR__) . '/config.php', dirname(__DIR__, 2) . '/config.php', __DIR__ . '/../config.php') as $p) {
    if (is_file($p)) { $CFG = $p; break; }
}
if ($CFG === null) {
    header('Location: login.php');
    exit;
}
try { require_once $CFG; } catch (Exception $e) { header('Location: login.php'); exit; }
catch (Error $e) { header('Location: login.php'); exit; }

/* ---------- کتابخانهٔ توکن پنل ---------- */
if (!defined('NG_LIB_ONLY')) define('NG_LIB_ONLY', 1);
$libOk = false;
$libPath = dirname(__DIR__) . '/routes/admin.php';
if (is_file($libPath)) {
    try { require_once $libPath; $libOk = function_exists('ngTokenRead') && function_exists('ngAdminFind'); }
    catch (Exception $e) { $libOk = false; }
    catch (Error $e) { $libOk = false; }
}

/* ---------- توکن: از ?t= یا کوکی ---------- */
$token = '';
if (!empty($_GET['t'])) $token = trim((string)$_GET['t']);
if ($token === '' && !empty($_COOKIE['ng_token'])) $token = (string)$_COOKIE['ng_token'];

$valid = false;
$userName = '';
if ($token !== '' && $libOk) {
    try {
        $d = ngTokenRead($token);
        if (is_array($d) && !empty($d['u'])) {
            $row = ngAdminFind((string)$d['u']);
            if ($row) { $valid = true; $userName = function_exists('ngAdminName') ? ngAdminName($row) : (string)$d['u']; }
        }
    } catch (Exception $e) { $valid = false; }
    catch (Error $e) { $valid = false; }
}

/* ---------- اگر توکن از آدرس آمد: کوکی را ست کن و آدرس را پاک کن ---------- */
if ($valid && !empty($_GET['t'])) {
    while (ob_get_level() > 0) ob_end_clean();
    $dir = rtrim(dirname(isset($_SERVER['SCRIPT_NAME']) ? $_SERVER['SCRIPT_NAME'] : '/panel/index.php'), '/');
    if (substr($dir, -6) === '/panel') $dir = substr($dir, 0, -6);
    $opts = array('expires' => time() + 604800, 'path' => ($dir === '' ? '/' : $dir), 'httponly' => true, 'samesite' => 'Lax');
    if ((!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off')
        || (isset($_SERVER['HTTP_X_FORWARDED_PROTO']) && strtolower($_SERVER['HTTP_X_FORWARDED_PROTO']) === 'https')) $opts['secure'] = true;
    if (PHP_VERSION_ID >= 70300) { setcookie('ng_token', $token, $opts); }
    else { setcookie('ng_token', $token, time() + 604800, ($dir === '' ? '/' : $dir)); }
    header('Location: index.php', true, 302);
    exit;
}

/* ---------- توکن نامعتبر → صفحهٔ ورود ---------- */
if (!$valid) {
    while (ob_get_level() > 0) ob_end_clean();
    // اگر توکنی در آدرس بود ولی نامعتبر، همان را پاک کن
    if (!empty($_GET['t'])) {
        $dir = rtrim(dirname(isset($_SERVER['SCRIPT_NAME']) ? $_SERVER['SCRIPT_NAME'] : '/panel/index.php'), '/');
        if (substr($dir, -6) === '/panel') $dir = substr($dir, 0, -6);
        setcookie('ng_token', '', time() - 3600, ($dir === '' ? '/' : $dir));
    }
    header('Location: login.php', true, 302);
    exit;
}

/* ---------- خروج ---------- */
if (isset($_GET['logout'])) {
    while (ob_get_level() > 0) ob_end_clean();
    $dir = rtrim(dirname(isset($_SERVER['SCRIPT_NAME']) ? $_SERVER['SCRIPT_NAME'] : '/panel/index.php'), '/');
    if (substr($dir, -6) === '/panel') $dir = substr($dir, 0, -6);
    setcookie('ng_token', '', time() - 3600, ($dir === '' ? '/' : $dir));
    header('Location: login.php', true, 302);
    exit;
}

/* ---------- خواندن قالب ---------- */
$tpl = __DIR__ . '/index.html';
if (!is_file($tpl)) {
    while (ob_get_level() > 0) ob_end_clean();
    http_response_code(500);
    header('Content-Type: text/plain; charset=utf-8');
    echo 'panel/index.html پیدا نشد.';
    exit;
}
$html = (string)file_get_contents($tpl);

/* ---------- گذاشتن توکن روی <body> ---------- */
$attrToken = htmlspecialchars($token, ENT_QUOTES, 'UTF-8');
$attrUser  = htmlspecialchars($userName, ENT_QUOTES, 'UTF-8');
$inject = ' data-ng-token="' . $attrToken . '" data-ng-user="' . $attrUser . '"';
$pos = stripos($html, '<body');
if ($pos !== false) {
    $gt = strpos($html, '>', $pos);
    if ($gt !== false) $html = substr($html, 0, $gt) . $inject . substr($html, $gt);
}

/* ---------- بازسازی CSP با هش‌های واقعی ---------- */
if (function_exists('hash') && preg_match_all('/<script\b[^>]*>(.*?)<\/script>/is', $html, $m)) {
    $hashes = array();
    foreach ($m[1] as $body) {
        $hashes[] = "'sha256-" . base64_encode(hash('sha256', $body, true)) . "'";
    }
    if ($hashes) {
        $csp = "default-src 'self'; script-src 'self' " . implode(' ', $hashes)
             . "; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:;"
             . " connect-src 'self'; frame-src 'self'; frame-ancestors 'self'; base-uri 'none';"
             . " form-action 'self'; object-src 'none'";
        $html = preg_replace(
            '/<meta[^>]+http-equiv=["\']Content-Security-Policy["\'][^>]*>/i',
            '<meta http-equiv="Content-Security-Policy" content="' . htmlspecialchars($csp, ENT_QUOTES, 'UTF-8') . '">',
            $html, 1
        );
    }
}

/* ---------- ارسال ---------- */
while (ob_get_level() > 0) ob_end_clean();
if (!headers_sent()) {
    header('Content-Type: text/html; charset=utf-8');
    header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');
    header('Pragma: no-cache');
    header('X-Content-Type-Options: nosniff');
}
$DONE = true;
echo $html;
