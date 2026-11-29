<?php
/**
 * reset.php — ابزار بازیابی دسترسی پنل مدیر (نسخهٔ مستقل)
 *
 * این فایل به هیچ فایل دیگری جز config.php وابسته نیست و اگر config.php
 * پیدا نشد، خودش خطای خوانا نشان می‌دهد (نه صفحهٔ سفید ۵۰۰).
 *
 * استفاده:
 *   1) تشخیص:            /netgozar-api/reset.php
 *   2) جزئیات خطا:        /netgozar-api/reset.php?debug=1
 *   3) بازنشانی رمز:      فایل خالی RESET.flag را کنار همین فایل بساز،
 *      سپس فرم را پر کن. فایل پس از موفقیت حذف می‌شود.
 */

error_reporting(E_ALL);
ini_set('display_errors', '0');
ini_set('log_errors', '1');

$NG_DEBUG = isset($_GET['debug']) && $_GET['debug'] === '1';
$NG_DONE = false;

/* ---------- نمایش خطای کشنده به‌جای صفحهٔ سفید ---------- */
register_shutdown_function(function () use (&$NG_DONE) {
    if ($NG_DONE) return;
    $err = error_get_last();
    if (!$err) return;
    if (!in_array($err['type'], array(E_ERROR, E_PARSE, E_CORE_ERROR, E_COMPILE_ERROR, E_USER_ERROR), true)) return;
    while (ob_get_level() > 0) ob_end_clean();
    if (!headers_sent()) {
        http_response_code(200);
        header('Content-Type: text/html; charset=utf-8');
    }
    $msg = htmlspecialchars($err['message'], ENT_QUOTES, 'UTF-8');
    $file = htmlspecialchars(basename($err['file']), ENT_QUOTES, 'UTF-8');
    echo '<!doctype html><html lang="fa" dir="rtl"><meta charset="utf-8"><title>خطای reset.php</title>';
    echo '<body style="font:15px/1.9 Tahoma,sans-serif;background:#0b1020;color:#e8ecf8;padding:24px">';
    echo '<h2 style="color:#ff5d6c">reset.php نتوانست اجرا شود</h2>';
    echo '<p>خطای PHP در <code>' . $file . '</code> خط ' . (int)$err['line'] . ':</p>';
    echo '<pre style="background:#141b31;padding:14px;border-radius:10px;direction:ltr;text-align:left;white-space:pre-wrap">' . $msg . '</pre>';
    echo '<p style="color:#93a0c0">اگر پیام خالی بود، فایل error_log هاست را ببین.</p>';
    echo '</body></html>';
    exit;
});

/* ---------- پیدا کردن config.php ---------- */
$NG_CFG = null;
foreach (array(__DIR__ . '/config.php', dirname(__DIR__) . '/config.php', __DIR__ . '/api/config.php') as $p) {
    if (is_file($p)) { $NG_CFG = $p; break; }
}

$NG_FATAL = '';
if ($NG_CFG === null) {
    $NG_FATAL = 'فایل config.php پیدا نشد. reset.php باید کنار config.php باشد.';
} else {
    try {
        require_once $NG_CFG;
    } catch (Exception $ex) {
        $NG_FATAL = 'config.php خطا داد: ' . $ex->getMessage();
    } catch (Error $ex) {
        $NG_FATAL = 'config.php خطا داد: ' . $ex->getMessage();
    }
}

/* ---------- ابزارهای دیتابیس ---------- */
function ngResetDb(&$err) {
    $err = '';
    if (function_exists('getDb')) {
        try { $p = getDb(); $p->query('SELECT 1')->fetch(); return $p; }
        catch (Exception $e) { $err = $e->getMessage(); }
        catch (Error $e) { $err = $e->getMessage(); }
    }
    if (defined('DB_HOST') && defined('DB_NAME') && defined('DB_USER')) {
        try {
            $dsn = 'mysql:host=' . DB_HOST . ';dbname=' . DB_NAME . ';charset=utf8mb4';
            $pdo = new PDO($dsn, DB_USER, defined('DB_PASS') ? DB_PASS : '', array(
                PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
                PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
            ));
            $pdo->query('SELECT 1')->fetch();
            return $pdo;
        } catch (Exception $e) { $err = $e->getMessage(); }
    }
    if ($err === '') $err = 'اطلاعات دیتابیس در config.php تعریف نشده است.';
    return null;
}

function ngResetCols($pdo, $table) {
    try {
        $out = array();
        foreach ($pdo->query('SHOW COLUMNS FROM `' . $table . '`')->fetchAll() as $r) $out[] = $r['Field'];
        return $out;
    } catch (Exception $e) { return array(); }
}

function ngResetHasTable($pdo, $table) {
    // SHOW TABLES LIKE ? با prepared statement نیتیو کار نمی‌کند؛ از information_schema می‌خوانیم
    try {
        $st = $pdo->prepare('SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ?');
        $st->execute(array($table));
        if ((int)$st->fetchColumn() > 0) return true;
    } catch (Exception $e) {}
    try {
        $st = $pdo->prepare('SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND LOWER(table_name) = LOWER(?)');
        $st->execute(array($table));
        return (int)$st->fetchColumn() > 0;
    } catch (Exception $e) { return false; }
}

function ngResetPassOk($plain, $stored) {
    $stored = trim((string)$stored);
    if ($stored === '') return false;
    if ($stored[0] === '$' && function_exists('password_verify') && @password_verify($plain, $stored)) return true;
    if (preg_match('/^[a-f0-9]{32}$/i', $stored) && hash_equals(strtolower($stored), md5($plain))) return true;
    if (preg_match('/^[a-f0-9]{40}$/i', $stored) && hash_equals(strtolower($stored), sha1($plain))) return true;
    if (preg_match('/^[a-f0-9]{64}$/i', $stored) && hash_equals(strtolower($stored), hash('sha256', $plain))) return true;
    return hash_equals($stored, $plain);
}

function ngResetMask($s) {
    $s = (string)$s;
    $len = function_exists('mb_strlen') ? mb_strlen($s, 'UTF-8') : strlen($s);
    if ($len <= 1) return $s === '' ? '(خالی)' : $s;
    $first = function_exists('mb_substr') ? mb_substr($s, 0, 1, 'UTF-8') : substr($s, 0, 1);
    return $first . str_repeat('•', min(12, $len - 1));
}

/* ---------- تشخیص ---------- */
$diag = array('steps' => array(), 'admins' => array(), 'adminCount' => 0, 'userCols' => array(), 'passCols' => array());
$db = null;
$dbErr = '';
$flagFile = __DIR__ . '/RESET.flag';
$canReset = is_file($flagFile);

if ($NG_FATAL !== '') {
    $diag['steps'][] = array('fail', $NG_FATAL);
} else {
    $diag['steps'][] = array('ok', 'config.php پیدا شد: ' . basename($NG_CFG));
    $db = ngResetDb($dbErr);
    if (!$db) {
        $diag['steps'][] = array('fail', 'اتصال به دیتابیس ناموفق: ' . $dbErr);
    } else {
        $diag['steps'][] = array('ok', 'اتصال به دیتابیس برقرار است');

        if (!ngResetHasTable($db, 'ng_admins')) {
            try {
                $db->exec("CREATE TABLE IF NOT EXISTS ng_admins (
                    id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
                    username VARCHAR(64) NOT NULL,
                    pass_hash VARCHAR(255) NOT NULL DEFAULT '',
                    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    last_login DATETIME NULL,
                    UNIQUE KEY uniq_ng_admin_user (username)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                $diag['steps'][] = array('ok', 'جدول ng_admins ساخته شد');
            } catch (Exception $e) {
                $diag['steps'][] = array('fail', 'ساخت جدول ng_admins: ' . $e->getMessage());
            }
        }

        $cols = ngResetCols($db, 'ng_admins');
        foreach (array('username', 'user', 'user_name', 'name', 'login') as $c) if (in_array($c, $cols, true)) $diag['userCols'][] = $c;
        foreach (array('pass_hash', 'password_hash', 'password', 'passwd', 'pass') as $c) if (in_array($c, $cols, true)) $diag['passCols'][] = $c;

        $diag['steps'][] = array(
            ($diag['userCols'] && $diag['passCols']) ? 'ok' : 'fail',
            'ستون‌ها — نام کاربری: ' . ($diag['userCols'] ? implode(', ', $diag['userCols']) : 'هیچ') .
            ' | رمز: ' . ($diag['passCols'] ? implode(', ', $diag['passCols']) : 'هیچ')
        );

        try {
            $diag['adminCount'] = (int)$db->query('SELECT COUNT(*) FROM ng_admins')->fetchColumn();
            $diag['steps'][] = array($diag['adminCount'] > 0 ? 'ok' : 'warn',
                $diag['adminCount'] > 0 ? $diag['adminCount'] . ' حساب مدیر موجود است' : 'هیچ حساب مدیری وجود ندارد');

            if ($diag['adminCount'] > 0 && $diag['userCols'] && $diag['passCols']) {
                $sel = array('id');
                if (in_array('last_login', $cols, true)) $sel[] = 'last_login';
                foreach ($diag['userCols'] as $c) $sel[] = '`' . $c . '`';
                foreach ($diag['passCols'] as $c) $sel[] = '`' . $c . '`';
                $rows = $db->query('SELECT ' . implode(',', $sel) . ' FROM ng_admins ORDER BY id ASC LIMIT 10')->fetchAll();
                $anyPass = false;
                foreach ($rows as $r) {
                    $name = '';
                    foreach ($diag['userCols'] as $c) { if (trim((string)$r[$c]) !== '') { $name = (string)$r[$c]; break; } }
                    $filled = array();
                    foreach ($diag['passCols'] as $c) {
                        $has = trim((string)$r[$c]) !== '';
                        $filled[$c] = $has;
                        if ($has) $anyPass = true;
                    }
                    $diag['admins'][] = array(
                        'id' => (int)$r['id'],
                        'name' => ($canReset || $NG_DEBUG) ? ($name === '' ? '(خالی)' : $name) : ngResetMask($name),
                        'filled' => $filled,
                        'last' => isset($r['last_login']) ? $r['last_login'] : '',
                    );
                }
                $diag['steps'][] = array($anyPass ? 'ok' : 'fail',
                    $anyPass ? 'رمز مدیر در جدول ذخیره شده است' : 'رمز هیچ مدیری ذخیره نشده — باید بازنشانی شود');
            }
        } catch (Exception $e) {
            $diag['steps'][] = array('fail', 'خواندن جدول مدیر: ' . $e->getMessage());
        }
    }

    $cacheDir = dirname($NG_CFG) . '/cache';
    $diag['cacheWritable'] = is_dir($cacheDir) && is_writable($cacheDir);
    $diag['steps'][] = array($diag['cacheWritable'] ? 'ok' : 'warn',
        $diag['cacheWritable'] ? 'پوشهٔ cache قابل نوشتن است' : 'پوشهٔ cache نیست یا قابل نوشتن نیست (chmod 755)');
}

$diag['php'] = PHP_VERSION;

/* ---------- بازنشانی ---------- */
$msg = '';
$msgKind = '';
if ($_SERVER['REQUEST_METHOD'] === 'POST' && isset($_POST['do'])) {
    $u = trim((string)(isset($_POST['username']) ? $_POST['username'] : ''));
    $p = (string)(isset($_POST['password']) ? $_POST['password'] : '');

    if (!$db) {
        $msg = 'دیتابیس در دسترس نیست؛ اول مرحلهٔ تشخیص را درست کن.';
        $msgKind = 'fail';
    } elseif (!$canReset && $diag['adminCount'] > 0) {
        $msg = 'برای بازنشانی، فایل خالی RESET.flag را کنار reset.php بساز و صفحه را رفرش کن.';
        $msgKind = 'fail';
    } elseif (!preg_match('/^[a-zA-Z0-9._-]{3,64}$/', $u)) {
        $msg = 'نام کاربری باید ۳ تا ۶۴ کاراکتر انگلیسی/عدد باشد.';
        $msgKind = 'fail';
    } elseif (strlen($p) < 6) {
        $msg = 'رمز باید حداقل ۶ کاراکتر باشد.';
        $msgKind = 'fail';
    } else {
        try {
            $hash = function_exists('password_hash') ? password_hash($p, PASSWORD_DEFAULT) : md5($p);

            $found = null;
            if ($diag['userCols']) {
                $w = array();
                $args = array();
                foreach ($diag['userCols'] as $c) { $w[] = '`' . $c . '`=?'; $args[] = $u; }
                $st = $db->prepare('SELECT * FROM ng_admins WHERE ' . implode(' OR ', $w) . ' ORDER BY id ASC LIMIT 1');
                $st->execute($args);
                $found = $st->fetch();
            }

            if ($found) {
                $set = array();
                $args = array();
                foreach ($diag['passCols'] as $c) { $set[] = '`' . $c . '`=?'; $args[] = $hash; }
                if (!$set) throw new Exception('ستون رمز در جدول ng_admins وجود ندارد.');
                $args[] = (int)$found['id'];
                $db->prepare('UPDATE ng_admins SET ' . implode(',', $set) . ' WHERE id=?')->execute($args);
            } else {
                $names = array();
                $vals = array();
                foreach ($diag['userCols'] as $c) { $names[] = '`' . $c . '`'; $vals[] = $u; }
                foreach ($diag['passCols'] as $c) { $names[] = '`' . $c . '`'; $vals[] = $hash; }
                if (!$names) throw new Exception('ستون‌های جدول ng_admins قابل استفاده نیستند.');
                $db->prepare('INSERT INTO ng_admins (' . implode(',', $names) . ') VALUES (' . implode(',', array_fill(0, count($names), '?')) . ')')->execute($vals);
            }

            $ok = false;
            if ($diag['userCols'] && $diag['passCols']) {
                $w = array();
                $args = array();
                foreach ($diag['userCols'] as $c) { $w[] = '`' . $c . '`=?'; $args[] = $u; }
                $st = $db->prepare('SELECT * FROM ng_admins WHERE ' . implode(' OR ', $w) . ' LIMIT 1');
                $st->execute($args);
                $chk = $st->fetch();
                if ($chk) {
                    foreach ($diag['passCols'] as $c) {
                        if (ngResetPassOk($p, $chk[$c])) { $ok = true; break; }
                    }
                }
            }

            if ($ok) {
                @unlink($flagFile);
                $canReset = false;
                $msg = $found ? 'رمز حساب «' . $u . '» تغییر کرد. حالا وارد پنل شو.' : 'حساب مدیر «' . $u . '» ساخته شد. حالا وارد پنل شو.';
                $msgKind = 'ok';
            } else {
                $msg = 'ذخیره شد ولی تأیید رمز ناموفق بود. با ?debug=1 جزئیات ستون‌ها را ببین.';
                $msgKind = 'fail';
            }
        } catch (Exception $e) {
            $msg = 'خطا در بازنشانی: ' . $e->getMessage();
            $msgKind = 'fail';
        } catch (Error $e) {
            $msg = 'خطا در بازنشانی: ' . $e->getMessage();
            $msgKind = 'fail';
        }
    }
}

$NG_DONE = true;
function h($s) { return htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8'); }
?>
<!doctype html>
<html lang="fa" dir="rtl">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>بازیابی دسترسی پنل — NetGozar</title>
<style>
  :root{--bg:#0b1020;--card:#141b31;--line:#26304d;--tx:#e8ecf8;--mut:#93a0c0;--ok:#2fd47a;--fail:#ff5d6c;--warn:#ffc447;--cy:#49d6ff}
  *{box-sizing:border-box}
  body{margin:0;background:var(--bg);color:var(--tx);font:15px/1.9 Tahoma,system-ui,sans-serif;padding:24px}
  .wrap{max-width:840px;margin:0 auto}
  h1{font-size:20px;margin:0 0 4px}
  .sub{color:var(--mut);font-size:13px;margin-bottom:20px}
  .card{background:var(--card);border:1px solid var(--line);border-radius:14px;padding:18px;margin-bottom:16px}
  h2{font-size:15px;margin:0 0 12px}
  .step{display:flex;gap:10px;padding:7px 0;border-bottom:1px dashed var(--line);font-size:13.5px}
  .step:last-child{border-bottom:0}
  .dot{width:9px;height:9px;border-radius:50%;margin-top:9px;flex:none}
  .dot.ok{background:var(--ok)}.dot.fail{background:var(--fail)}.dot.warn{background:var(--warn)}
  label{display:block;margin:10px 0 4px;font-size:13px;color:var(--mut)}
  input{width:100%;padding:10px 12px;border-radius:10px;border:1px solid var(--line);background:#0e1426;color:var(--tx);font:inherit}
  button{margin-top:14px;padding:11px 20px;border:0;border-radius:10px;background:var(--cy);color:#04121c;font-weight:700;cursor:pointer;font:inherit}
  .msg{margin:12px 0;padding:11px 14px;border-radius:10px;font-size:13.5px}
  .msg.ok{background:rgba(47,212,122,.12);border:1px solid var(--ok)}
  .msg.fail{background:rgba(255,93,108,.12);border:1px solid var(--fail)}
  table{width:100%;border-collapse:collapse;font-size:13px}
  th,td{text-align:right;padding:6px 8px;border-bottom:1px solid var(--line)}
  th{color:var(--mut);font-weight:600}
  code{background:#0e1426;padding:2px 6px;border-radius:6px;direction:ltr;display:inline-block}
  .note{color:var(--mut);font-size:12.5px}
  .failtxt{color:var(--fail)}
</style>
</head>
<body>
<div class="wrap">
  <h1>بازیابی دسترسی پنل</h1>
  <div class="sub">تشخیص وضعیت ورود و بازنشانی امن رمز مدیر</div>

  <?php if ($msg !== ''): ?>
    <div class="msg <?= h($msgKind) ?>"><?= h($msg) ?></div>
  <?php endif; ?>

  <div class="card">
    <h2>تشخیص</h2>
    <?php foreach ($diag['steps'] as $s): ?>
      <div class="step"><span class="dot <?= h($s[0]) ?>"></span><span><?= h($s[1]) ?></span></div>
    <?php endforeach; ?>

    <?php if (!empty($diag['admins'])): ?>
      <table style="margin-top:12px">
        <thead><tr><th>شناسه</th><th>نام کاربری</th><th>ستون‌های رمز دارای مقدار</th><th>آخرین ورود</th></tr></thead>
        <tbody>
        <?php foreach ($diag['admins'] as $a): ?>
          <tr>
            <td><?= h($a['id']) ?></td>
            <td><code><?= h($a['name']) ?></code></td>
            <td>
              <?php
                $on = array();
                foreach ($a['filled'] as $c => $v) if ($v) $on[] = $c;
                echo $on ? h(implode(', ', $on)) : '<span class="failtxt">هیچ</span>';
              ?>
            </td>
            <td><?= h($a['last'] ? $a['last'] : '—') ?></td>
          </tr>
        <?php endforeach; ?>
        </tbody>
      </table>
    <?php endif; ?>

    <p class="note" style="margin-top:12px">PHP <?= h($diag['php']) ?> — اگر مرحله‌ای قرمز است، همان را اول درست کن.</p>
  </div>

  <div class="card">
    <h2>بازنشانی رمز</h2>
    <?php if (!$db): ?>
      <p class="note">تا وقتی اتصال دیتابیس برقرار نشود، بازنشانی ممکن نیست.</p>
    <?php elseif (!$canReset && $diag['adminCount'] > 0): ?>
      <p class="note">
        برای فعال‌شدن این فرم، یک فایل خالی با نام <code>RESET.flag</code> در همین پوشه بساز
        و صفحه را رفرش کن. مسیر دقیق: <code style="display:block;margin-top:6px"><?= h(__DIR__) ?>/RESET.flag</code>
        پس از موفقیت، فایل خودکار حذف می‌شود.
      </p>
    <?php else: ?>
      <form method="post" autocomplete="off">
        <input type="hidden" name="do" value="1">
        <label>نام کاربری مدیر</label>
        <input name="username" dir="ltr" required value="admin">
        <label>رمز جدید (حداقل ۶ کاراکتر)</label>
        <input name="password" type="password" dir="ltr" required minlength="6">
        <button type="submit">ذخیره و فعال‌سازی</button>
      </form>
      <p class="note" style="margin-top:10px">اگر نام کاربری را نمی‌دانی، همین نام فعلی را بزن؛ رمزش عوض می‌شود.</p>
    <?php endif; ?>
  </div>

  <p class="note">
    اگر خطا دیدی، آدرس را با <code>?debug=1</code> باز کن.
    در پایان کار این فایل را از سرور حذف کن.
  </p>
</div>
</body>
</html>
