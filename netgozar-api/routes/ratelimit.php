<?php
// routes/ratelimit.php — محدودیت تعداد درخواست (فایل‌محور، بدون وابستگی)
// استفاده: ngRateLimit('serial:'.ngClientIp(), 20, 60);  → اگر از حد گذشت خودش 429 می‌دهد
if (!function_exists('ngClientIp')) {
    function ngClientIp(): string { return (string)($_SERVER['REMOTE_ADDR'] ?? '0.0.0.0'); } // عمداً X-Forwarded-For را باور نمی‌کنیم
}
if (!function_exists('ngRateLimit')) {
    function ngRateLimit(string $key, int $max, int $windowSec): void {
        $dir = __DIR__ . '/../cache/rl';
        if (!is_dir($dir)) { @mkdir($dir, 0750, true); @file_put_contents($dir . '/.htaccess', "Require all denied\nDeny from all\n"); }
        $f = $dir . '/' . hash('sha256', $key) . '.json';
        $now = time(); $hits = [];
        $fh = @fopen($f, 'c+');
        if (!$fh) return; // اگر نوشتن ممکن نیست، سرویس را قطع نکن
        flock($fh, LOCK_EX);
        $raw = stream_get_contents($fh);
        $arr = json_decode((string)$raw, true);
        if (is_array($arr)) foreach ($arr as $t) if ($t > $now - $windowSec) $hits[] = $t;
        if (count($hits) >= $max) {
            flock($fh, LOCK_UN); fclose($fh);
            header('Retry-After: ' . $windowSec);
            if (function_exists('jsonResponse')) jsonResponse(['error' => 'تعداد درخواست زیاد است؛ کمی بعد دوباره تلاش کنید.'], 429);
            http_response_code(429); header('Content-Type: application/json'); echo '{"error":"rate limited"}'; exit;
        }
        $hits[] = $now;
        ftruncate($fh, 0); rewind($fh); fwrite($fh, json_encode($hits));
        flock($fh, LOCK_UN); fclose($fh);
        if (mt_rand(1, 200) === 1) { foreach (glob($dir . '/*.json') ?: [] as $x) if (@filemtime($x) < $now - 86400) @unlink($x); }
    }
}
// تأیید توکن مدیر (همان توکن admin.php) برای فایل‌های دیگر
if (!function_exists('ngIsAdminRequest')) {
    function ngIsAdminRequest(): bool {
        $t = '';
        if (!empty($_SERVER['HTTP_X_NG_TOKEN'])) $t = trim($_SERVER['HTTP_X_NG_TOKEN']);
        foreach (['HTTP_AUTHORIZATION', 'REDIRECT_HTTP_AUTHORIZATION'] as $k)
            if ($t === '' && !empty($_SERVER[$k]) && preg_match('/Bearer\s+(\S+)/i', $_SERVER[$k], $m)) $t = $m[1];
        if ($t === '' && !empty($_COOKIE['ng_token'])) $t = (string)$_COOKIE['ng_token'];
        if ($t === '' || strpos($t, '.') === false) return false;
        [$p, $sig] = explode('.', $t, 2);
        try {
            $r = getDb()->prepare('SELECT value FROM ng_settings WHERE key_name=? LIMIT 1'); $r->execute(['_auth_secret']);
            $row = $r->fetch(); $secret = $row ? trim((string)$row['value']) : '';
            if (strlen($secret) < 32) { $f = __DIR__ . '/../cache/auth.secret'; $secret = is_file($f) ? trim((string)file_get_contents($f)) : ''; }
            if (strlen($secret) < 32 || !hash_equals(hash_hmac('sha256', $p, $secret), $sig)) return false;
        } catch (Throwable $e) { return false; }
        $d = json_decode((string)base64_decode(strtr($p, '-_', '+/')), true);
        return is_array($d) && !empty($d['u']) && (int)($d['e'] ?? 0) >= time();
    }
}