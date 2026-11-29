<?php
/**
 * ReceiptService — ذخیره و سرو عکس رسید
 *
 * چرا فایل محلی؟ شناسهٔ فایل بله (file_id) فقط تا وقتی معتبر است که خودِ
 * ربات بتواند از سرور بله دانلودش کند. اگر توکن عوض شود، فایل قدیمی شود یا
 * سرور بله در دسترس نباشد، پنل «رسید در دسترس نیست» می‌دهد. پس همان لحظهٔ
 * دریافت، عکس روی سرور خودمان ذخیره می‌شود و پنل از همان می‌خواند.
 */
require_once __DIR__ . '/../config.php';

class ReceiptService
{
    const MAX_BYTES = 12 * 1024 * 1024;   // ۱۲ مگابایت

    /* ---------------- مسیر ذخیره ---------------- */
    /** پوشهٔ ذخیره؛ اگر پوشهٔ پیش‌فرض قابل نوشتن نبود، مسیر جایگزین */
    public static function dir(): string
    {
        static $resolved = null;
        if ($resolved !== null) return $resolved;

        $base = dirname(__DIR__);
        $candidates = array($base . '/storage/receipts', $base . '/cache/receipts', sys_get_temp_dir() . '/ng-receipts');

        foreach ($candidates as $d) {
            if (!is_dir($d)) @mkdir($d, 0775, true);
            if (is_dir($d) && is_writable($d)) {
                $h = $d . '/.htaccess';
                if (!is_file($h)) @file_put_contents($h, "Require no authentication\nRequire all denied\nDeny from all\n");
                return $resolved = $d;
            }
        }
        return $resolved = $candidates[0];
    }

    public static function schema(): void
    {
        static $done = false;
        if ($done) return;
        $done = true;
        try {
            $db = getDb();
            $cols = array();
            foreach ($db->query('SHOW COLUMNS FROM ng_orders')->fetchAll() as $c) $cols[$c['Field']] = $c;
            if (!isset($cols['receipt_path'])) {
                $db->exec("ALTER TABLE ng_orders ADD COLUMN `receipt_path` VARCHAR(255) NULL");
            }
            if (!isset($cols['receipt_note'])) {
                $db->exec("ALTER TABLE ng_orders ADD COLUMN `receipt_note` VARCHAR(255) NULL");
            }
            // ستون قدیمی ممکن است VARCHAR(255) باشد و مقدار بلندتر خطا بدهد
            if (isset($cols['receipt_image']) && stripos((string)$cols['receipt_image']['Type'], 'text') === false) {
                $db->exec("ALTER TABLE ng_orders MODIFY COLUMN `receipt_image` TEXT NULL");
            }
        } catch (Throwable $e) {
            // اگر دسترسی ALTER نبود، بدون این ستون‌ها هم ادامه می‌دهیم
        }
    }

    public static function hasCol(string $col): bool
    {
        static $cache = array();
        if (isset($cache[$col])) return $cache[$col];
        try {
            $s = getDb()->prepare('SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?');
            $s->execute(array('ng_orders', $col));
            return $cache[$col] = ((int)$s->fetchColumn() > 0);
        } catch (Throwable $e) { return $cache[$col] = false; }
    }

    /* ---------------- دانلود از بله ---------------- */
    private static function baleToken(): string
    {
        return trim((string)getSetting('bot_token', defined('BALE_BOT_TOKEN_FALLBACK') ? BALE_BOT_TOKEN_FALLBACK : ''));
    }

    /** دانلود بایت عکس با شناسهٔ فایل؛ خروجی: ['ok'=>bool,'bin'=>string,'ext'=>string,'error'=>string] */
    public static function download(string $fileId): array
    {
        if ($fileId === '') return array('ok' => false, 'bin' => '', 'ext' => '', 'error' => 'شناسهٔ فایل خالی است');
        $token = self::baleToken();
        if ($token === '') return array('ok' => false, 'bin' => '', 'ext' => '', 'error' => 'توکن ربات تنظیم نشده است');
        if (!function_exists('curl_init')) return array('ok' => false, 'bin' => '', 'ext' => '', 'error' => 'cURL روی هاست فعال نیست');

        $api = 'https://tapi.bale.ai/bot' . $token;

        $gf = self::getFile($api, $fileId);
        if ($gf['file'] === null) {
            $why = 'پاسخ نامعتبر';
            foreach ($gf['tries'] as $t) { $why = $t['note']; if ($t['code'] === 400) break; }
            return array('ok' => false, 'bin' => '', 'ext' => '', 'error' => 'بله: ' . $why, 'tries' => $gf['tries']);
        }
        $j = $gf['file'];

        $path = (string)$j['result']['file_path'];
        $ext  = strtolower(pathinfo($path, PATHINFO_EXTENSION));
        if (!in_array($ext, array('jpg', 'jpeg', 'png', 'webp'), true)) $ext = 'jpg';

        $ch = curl_init('https://tapi.bale.ai/file/bot' . $token . '/' . ltrim($path, '/'));
        curl_setopt_array($ch, array(
            CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => 40, CURLOPT_CONNECTTIMEOUT => 10,
            CURLOPT_SSL_VERIFYPEER => true, CURLOPT_FOLLOWLOCATION => true, CURLOPT_MAXREDIRS => 3,
        ));
        $bin = curl_exec($ch);
        $err2 = curl_error($ch);
        $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
        curl_close($ch);

        if ($bin === false || $code >= 400 || strlen($bin) < 100) {
            return array('ok' => false, 'bin' => '', 'ext' => $ext, 'error' => 'دانلود فایل: ' . ($err2 !== '' ? $err2 : 'HTTP ' . $code));
        }
        if (strlen($bin) > self::MAX_BYTES) {
            return array('ok' => false, 'bin' => '', 'ext' => $ext, 'error' => 'حجم رسید بیش از حد مجاز است');
        }
        return array('ok' => true, 'bin' => $bin, 'ext' => $ext, 'error' => '');
    }

    /** یک درخواست خام؛ خروجی: ['code'=>int,'body'=>string,'json'=>array|null,'err'=>string] */
    private static function http(string $method, string $url, $payload = null, array $headers = array()): array
    {
        $ch = curl_init($url);
        $opt = array(
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_TIMEOUT        => 25,
            CURLOPT_CONNECTTIMEOUT => 10,
            CURLOPT_SSL_VERIFYPEER => true,
            CURLOPT_FOLLOWLOCATION => true,
            CURLOPT_MAXREDIRS      => 3,
            CURLOPT_CUSTOMREQUEST  => $method,
        );
        if ($payload !== null) $opt[CURLOPT_POSTFIELDS] = $payload;
        if ($headers) $opt[CURLOPT_HTTPHEADER] = $headers;
        curl_setopt_array($ch, $opt);
        $body = curl_exec($ch);
        $err  = curl_error($ch);
        $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
        curl_close($ch);
        $json = ($body !== false) ? json_decode($body, true) : null;
        return array('code' => $code, 'body' => ($body === false ? '' : (string)$body), 'json' => is_array($json) ? $json : null, 'err' => $err);
    }

    /**
     * getFile را با همهٔ شکل‌های پذیرفته‌شده امتحان می‌کند.
     * خروجی: ['file'=>array|null, 'tries'=>array]
     * طبق مستندات بله، هم query string و هم body پذیرفته می‌شود؛
     * بعضی نسخه‌های سرور فقط یکی را قبول می‌کنند.
     */
    public static function getFile(string $api, string $fileId): array
    {
        $tries = array();
        $variants = array(
            'GET query'   => array('GET',  $api . '/getFile?file_id=' . rawurlencode($fileId), null, array()),
            'POST json'   => array('POST', $api . '/getFile', json_encode(array('file_id' => $fileId)), array('Content-Type: application/json')),
            'POST form'   => array('POST', $api . '/getFile', http_build_query(array('file_id' => $fileId)), array('Content-Type: application/x-www-form-urlencoded')),
            'POST url'    => array('POST', $api . '/getFile?file_id=' . rawurlencode($fileId), '', array()),
        );

        foreach ($variants as $label => $v) {
            $r = self::http($v[0], $v[1], $v[2], $v[3]);
            $desc = is_array($r['json']) && isset($r['json']['description']) ? (string)$r['json']['description'] : ($r['err'] !== '' ? $r['err'] : 'HTTP ' . $r['code']);
            $tries[] = array('variant' => $label, 'code' => $r['code'], 'ok' => is_array($r['json']) ? !empty($r['json']['ok']) : false, 'note' => $desc);
            if (is_array($r['json']) && !empty($r['json']['result']['file_path'])) {
                return array('file' => $r['json'], 'tries' => $tries);
            }
        }
        return array('file' => null, 'tries' => $tries);
    }

    /** تست دستی یک شناسه برای صفحهٔ عیب‌یابی */
    public static function probe(string $fileId): array
    {
        $token = self::baleToken();
        if ($token === '') return array('token' => '', 'me' => null, 'tries' => array());
        $api = 'https://tapi.bale.ai/bot' . $token;
        $me = self::http('GET', $api . '/getMe', null, array());
        $gf = self::getFile($api, $fileId);
        return array(
            'tokenLen' => strlen($token),
            'me' => is_array($me['json']) ? ($me['json']['result'] ?? null) : null,
            'meErr' => is_array($me['json']) && isset($me['json']['description']) ? $me['json']['description'] : $me['err'],
            'tries' => $gf['tries'],
            'found' => $gf['file'] !== null,
        );
    }

    /** ذخیرهٔ عکس روی سرور؛ خروجی نام فایل یا '' در صورت خطا */
    public static function save(int $orderId, string $fileId): string
    {
        $res = self::download($fileId);
        if (!$res['ok']) return '';
        $name = 'r' . $orderId . '-' . substr(hash('sha256', $fileId . microtime()), 0, 12) . '.' . $res['ext'];
        $target = self::dir() . '/' . $name;
        if (@file_put_contents($target, $res['bin'], LOCK_EX) === false) return '';
        @chmod($target, 0644);
        return $name;
    }

    /** مسیر فایل محلی رسید برای یک سفارش؛ '' اگر نبود */
    /**
     * مسیر فایل محلی رسید؛ '' اگر نبود.
     * اول از ستون receipt_path (منبع اصلی)، بعد جست‌وجو با هر پیشوندی
     * (r برای ربات، s برای سایت، u برای آپلود دستی) و در آخر پیدا کردن
     * فایلی که نامش با شناسهٔ سفارش شروع می‌شود.
     */
    public static function localFile(array $order): string
    {
        $id = (int)($order['id'] ?? 0);
        if ($id <= 0) return '';

        $name = trim((string)($order['receipt_path'] ?? ''));
        if ($name === '' && self::hasCol('receipt_path')) {
            try {
                $st = getDb()->prepare('SELECT receipt_path FROM ng_orders WHERE id = ?');
                $st->execute(array($id));
                $name = trim((string)$st->fetchColumn());
            } catch (Throwable $e) {}
        }
        if ($name !== '') {
            $p = self::dir() . '/' . basename($name);
            if (is_file($p) && filesize($p) > 0) return $p;
        }

        $dir = self::dir();
        foreach (array('r', 's', 'u') as $prefix) {
            $hits = glob($dir . '/' . $prefix . $id . '-*') ?: array();
            foreach ($hits as $p) if (is_file($p) && filesize($p) > 0) return $p;
        }
        // آخرین تلاش: هر فایلی که نامش با شناسهٔ سفارش شروع شود
        foreach (glob($dir . '/*') ?: array() as $p) {
            if (!is_file($p)) continue;
            if (preg_match('/^[a-z]0*' . $id . '-/i', basename($p))) return $p;
        }
        return '';
    }

    public static function storePath(int $orderId, string $name): void
    {
        if (!self::hasCol('receipt_path')) return;
        try { getDb()->prepare('UPDATE ng_orders SET receipt_path = ? WHERE id = ?')->execute(array($name, $orderId)); }
        catch (Throwable $e) {}
    }
}
