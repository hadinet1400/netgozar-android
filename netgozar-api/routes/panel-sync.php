<?php
/**
 * routes/panel-sync.php — همگام‌سازی مصرف با پنل‌ها (برای cron)
 *
 * اجرای زمان‌بندی‌شده هر ۵ دقیقه:
 *   curl "https://site/netgozar-api/routes/panel-sync.php?key=SECRET"
 * کلید در تنظیمات با نام panel_sync_key ذخیره می‌شود.
 */
error_reporting(E_ALL);
ini_set('display_errors', '0');
require_once __DIR__ . '/../config.php';
require_once __DIR__ . '/../services/TrialService.php';

$isCli = (PHP_SAPI === 'cli');
$ok = $isCli;
if (!$ok) {
    $key = trim((string)($_GET['key'] ?? ''));
    $want = trim((string)getSetting('panel_sync_key', ''));
    if ($want !== '' && $key !== '' && hash_equals($want, $key)) $ok = true;
    if (!$ok) {
        require_once __DIR__ . '/ratelimit.php';
        if (function_exists('ngIsAdminRequest') && ngIsAdminRequest()) $ok = true;
    }
}
if (!$ok) jsonResponse(['error' => 'دسترسی ندارید'], 401);

ngRateLimit('sync:' . ngClientIp(), 20, 60);

$res = TrialService::syncAll();
$total = ['servers' => count($res), 'synced' => 0, 'failed' => 0, 'cut' => 0];
foreach ($res as $r) {
    $total['synced'] += (int)($r['synced'] ?? 0);
    $total['failed'] += (int)($r['failed'] ?? 0);
    $total['cut']    += (int)($r['cut'] ?? 0);
}
jsonResponse(['ok' => true, 'summary' => $total, 'servers' => $res]);
