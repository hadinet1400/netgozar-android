<?php
/**
 * reset.php — ابزار بازیابی دسترسی پنل مدیر
 *
 * ۱) تشخیص: اتصال دیتابیس، ستون‌های جدول مدیر، پایداری کلید نشست
 * ۲) بازنشانی رمز: فقط وقتی فایل RESET.flag کنار همین فایل وجود داشته باشد
 *
 * نحوهٔ استفاده:
 *   - فایل خالی RESET.flag را در همین پوشه بساز (از فایل‌منیجر هاست).
 *   - آدرس /netgozar-api/reset.php را باز کن.
 *   - نام کاربری و رمز جدید را بزن. فایل flag خودکار حذف می‌شود.
 */
error_reporting(E_ALL);
ini_set('display_errors', '0');
require_once __DIR__ . '/config.php';
define('NG_LIB_ONLY', 1);
require_once __DIR__ . '/routes/admin.php';

$flagFile = __DIR__ . '/RESET.flag';
$canReset = is_file($flagFile);
$msg = '';
$msgKind = '';

/* ---------------- تشخیص ---------------- */
function ngResetDiag(bool $reveal = false): array
{
    $d = array('ok' => false, 'steps' => array());
    try {
        getDb()->query('SELECT 1')->fetch();
        $d['db'] = true;
        $d['steps'][] = array('ok', 'اتصال به دیتابیس برقرار است');
    } catch (Throwable $e) {
        $d['db'] = false;
        $d['steps'][] = array('fail', 'اتصال به دیتابیس ناموفق: ' . $e->getMessage());
        return $d;
    }

    try {
        $sc = ngAdminSchema();
        $d['userColumns'] = $sc['users'];
        $d['passColumns'] = $sc['passes'];
        $d['steps'][] = array('ok', 'ستون‌های نام کاربری: ' . implode(', ', $sc['users']) . ' — ستون‌های رمز: ' . implode(', ', $sc['passes']));

        $count = ngAdminCount();
        $d['adminCount'] = $count;
        $d['steps'][] = array($count > 0 ? 'ok' : 'warn', $count > 0 ? "{$count} حساب مدیر موجود است" : 'هیچ حساب مدیری وجود ندارد');

        if ($count > 0) {
            $sel = array('id');
            foreach ($sc['users'] as $c) $sel[] = '`' . $c . '`';
            foreach ($sc['passes'] as $c) $sel[] = '`' . $c . '`';
            $rows = ngDb()->query('SELECT ' . implode(',', $sel) . ' FROM ng_admins ORDER BY id ASC LIMIT 10')->fetchAll();
            $d['admins'] = array();
            foreach ($rows as $r) {
                $name = ngAdminName($r);
                $filled = array();
                foreach ($sc['passes'] as $c) $filled[$c] = trim((string)(isset($r[$c]) ? $r[$c] : '')) !== '';
                $d['admins'][] = array(
                    'id' => (int)$r['id'],
                    'name' => $reveal ? ($name === '' ? '(خالی)' : $name)
                                      : ($name === '' ? '(خالی)' : (mb_substr($name, 0, 1) . str_repeat('•', max(1, mb_strlen($name) - 1)))),
                    'passFilled' => $filled,
                );
            }
            $anyPass = false;
            foreach ($d['admins'] as $a) foreach ($a['passFilled'] as $v) if ($v) $anyPass = true;
            $d['steps'][] = array($anyPass ? 'ok' : 'fail',
                $anyPass ? 'رمز مدیر در جدول ذخیره شده است' : 'رمز هیچ مدیری در جدول ذخیره نشده — باید بازنشانی شود');
        }
    } catch (Throwable $e) {
        $d['steps'][] = array('fail', 'بررسی جدول مدیر: ' . $e->getMessage());
    }

    try {
        $si = ngSecretInfo();
        $d['secretSource'] = $si['source'];
        $d['secretStable'] = $si['stable'];
        $d['steps'][] = array($si['stable'] ? 'ok' : 'fail',
            $si['stable'] ? 'کلید امضای نشست پایدار است (' . $si['source'] . ')' : 'کلید نشست پایدار نیست — ورود بلافاصله باطل می‌شود');
    } catch (Throwable $e) {
        $d['steps'][] = array('fail', 'کلید نشست: ' . $e->getMessage());
    }

    $d['cacheWritable'] = is_writable(__DIR__ . '/cache');
    $d['steps'][] = array($d['cacheWritable'] ? 'ok' : 'warn',
        $d['cacheWritable'] ? 'پوشهٔ cache قابل نوشتن است' : 'پوشهٔ cache قابل نوشتن نیست (chmod 755 یا 775)');

    $d['php'] = PHP_VERSION;
    $d['ok'] = $d['db'] && !empty($d['secretStable']);
    return $d;
}

/* ---------------- بازنشانی ---------------- */
if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST' && isset($_POST['do'])) {
    if (!$canReset) {
        $msg = 'برای بازنشانی، ابتدا فایل خالی RESET.flag را در همین پوشه بساز.';
        $msgKind = 'fail';
    } else {
        $u = trim((string)($_POST['username'] ?? ''));
        $p = (string)($_POST['password'] ?? '');
        if (!preg_match('/^[a-zA-Z0-9._-]{3,64}$/', $u)) {
            $msg = 'نام کاربری باید ۳ تا ۶۴ کاراکتر انگلیسی/عدد باشد.';
            $msgKind = 'fail';
        } elseif (strlen($p) < 6) {
            $msg = 'رمز باید حداقل ۶ کاراکتر باشد.';
            $msgKind = 'fail';
        } else {
            try {
                $existed = ngAdminFind($u) !== null;
                ngSeedAdmin($u, $p);
                // تأیید نهایی: همان مسیری که login استفاده می‌کند
                $row = ngAdminFind($u);
                $ok = $row && ngPassFindCol($row, $p) !== null;
                if ($ok) {
                    @unlink($flagFile);
                    ngLog(null, 'admin_reset_tool', $u);
                    $msg = $existed ? "رمز حساب «{$u}» با موفقیت تغییر کرد. حالا وارد پنل شو." : "حساب مدیر «{$u}» ساخته شد. حالا وارد پنل شو.";
                    $msgKind = 'ok';
                    $canReset = false;
                } else {
                    $msg = 'بازنشانی انجام شد ولی تأیید رمز ناموفق بود — ستون رمز را در جدول بررسی کن.';
                    $msgKind = 'fail';
                }
            } catch (Throwable $e) {
                $msg = 'خطا در بازنشانی: ' . $e->getMessage();
                $msgKind = 'fail';
            }
        }
    }
}

$diag = ngResetDiag($canReset);
$e = function ($s) { return htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8'); };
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
  body{margin:0;background:var(--bg);color:var(--tx);font:15px/1.8 system-ui,Tahoma,sans-serif;padding:24px}
  .wrap{max-width:820px;margin:0 auto}
  h1{font-size:20px;margin:0 0 4px}
  .sub{color:var(--mut);font-size:13px;margin-bottom:20px}
  .card{background:var(--card);border:1px solid var(--line);border-radius:14px;padding:18px;margin-bottom:16px}
  h2{font-size:15px;margin:0 0 12px}
  .step{display:flex;gap:10px;padding:7px 0;border-bottom:1px dashed var(--line);font-size:13.5px}
  .step:last-child{border-bottom:0}
  .dot{width:9px;height:9px;border-radius:50%;margin-top:8px;flex:none}
  .dot.ok{background:var(--ok)}.dot.fail{background:var(--fail)}.dot.warn{background:var(--warn)}
  label{display:block;margin:10px 0 4px;font-size:13px;color:var(--mut)}
  input{width:100%;padding:10px 12px;border-radius:10px;border:1px solid var(--line);background:#0e1426;color:var(--tx);font:inherit}
  button{margin-top:14px;padding:11px 20px;border:0;border-radius:10px;background:var(--cy);color:#04121c;font-weight:700;cursor:pointer;font:inherit}
  button:disabled{opacity:.5;cursor:not-allowed}
  .msg{margin:12px 0;padding:11px 14px;border-radius:10px;font-size:13.5px}
  .msg.ok{background:rgba(47,212,122,.12);border:1px solid var(--ok)}
  .msg.fail{background:rgba(255,93,108,.12);border:1px solid var(--fail)}
  table{width:100%;border-collapse:collapse;font-size:13px}
  th,td{text-align:right;padding:6px 8px;border-bottom:1px solid var(--line)}
  th{color:var(--mut);font-weight:600}
  code{background:#0e1426;padding:2px 6px;border-radius:6px;direction:ltr;display:inline-block}
  .note{color:var(--mut);font-size:12.5px}
</style>
</head>
<body>
<div class="wrap">
  <h1>بازیابی دسترسی پنل</h1>
  <div class="sub">تشخیص وضعیت ورود و بازنشانی امن رمز مدیر</div>

  <?php if ($msg !== ''): ?>
    <div class="msg <?= $e($msgKind) ?>"><?= $e($msg) ?></div>
  <?php endif; ?>

  <div class="card">
    <h2>تشخیص</h2>
    <?php foreach ($diag['steps'] as $s): ?>
      <div class="step"><span class="dot <?= $e($s[0]) ?>"></span><span><?= $e($s[1]) ?></span></div>
    <?php endforeach; ?>
    <?php if (!empty($diag['admins'])): ?>
      <table style="margin-top:12px">
        <thead><tr><th>شناسه</th><th>نام کاربری</th><th>ستون‌های رمز دارای مقدار</th></tr></thead>
        <tbody>
        <?php foreach ($diag['admins'] as $a): ?>
          <tr>
            <td><?= $e($a['id']) ?></td>
            <td><code><?= $e($a['name']) ?></code></td>
            <td><?php
              $on = array();
              foreach ($a['passFilled'] as $c => $v) if ($v) $on[] = $c;
              echo $on ? $e(implode(', ', $on)) : '<span style="color:var(--fail)">هیچ</span>';
            ?></td>
          </tr>
        <?php endforeach; ?>
        </tbody>
      </table>
    <?php endif; ?>
    <p class="note" style="margin-top:12px">PHP <?= $e($diag['php']) ?> — اگر مرحله‌ای قرمز است، همان را اول درست کن.</p>
  </div>

  <div class="card">
    <h2>بازنشانی رمز</h2>
    <?php if (!$canReset): ?>
      <p class="note">
        برای فعال‌شدن این فرم، یک فایل خالی با نام <code>RESET.flag</code> در همین پوشه بساز
        (کنار <code>reset.php</code>) و صفحه را رفرش کن. پس از موفقیت، فایل خودکار حذف می‌شود.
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

  <p class="note">پس از پایان کار، این فایل را از سرور حذف کن.</p>
</div>
</body>
</html>
