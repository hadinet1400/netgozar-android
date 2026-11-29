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
    public static function dir(): string
    {
        $d = dirname(__DIR__) . '/storage/receipts';
        if (!is_dir($d)) { @mkdir($d, 0775, true); }
        $h = $d . '/.htaccess';
        if (!is_file($h)) @file_put_contents($h, "Require all denied\nDeny from all\n");
        return $d;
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

        // getFile را هم با GET و هم با POST امتحان می‌کنیم؛ بعضی نسخه‌های بله فقط یکی را می‌پذیرند
        $j = self::getFile($api, $fileId);
        if (!is_array($j) || empty($j['result']['file_path'])) {
            $why = is_array($j) && isset($j['description']) ? (string)$j['description'] : 'پاسخ نامعتبر';
            return array('ok' => false, 'bin' => '', 'ext' => '', 'error' => 'بله: ' . $why);
        }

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

    /** درخواست getFile با دو روش؛ خروجی آرایهٔ پاسخ بله */
    private static function getFile(string $api, string $fileId): ?array
    {
        // ۱) GET با پارامتر
        $ch = curl_init($api . '/getFile?file_id=' . rawurlencode($fileId));
        curl_setopt_array($ch, array(
            CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => 25, CURLOPT_CONNECTTIMEOUT => 10,
            CURLOPT_SSL_VERIFYPEER => true, CURLOPT_FOLLOWLOCATION => true, CURLOPT_MAXREDIRS => 3,
        ));
        $resp = curl_exec($ch);
        $err  = curl_error($ch);
        curl_close($ch);
        $j = $resp !== false ? json_decode($resp, true) : null;
        if (is_array($j) && !empty($j['result']['file_path'])) return $j;

        // ۲) POST با JSON
        $ch = curl_init($api . '/getFile');
        curl_setopt_array($ch, array(
            CURLOPT_POST => true,
            CURLOPT_POSTFIELDS => json_encode(array('file_id' => $fileId)),
            CURLOPT_HTTPHEADER => array('Content-Type: application/json'),
            CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => 25, CURLOPT_CONNECTTIMEOUT => 10,
            CURLOPT_SSL_VERIFYPEER => true, CURLOPT_FOLLOWLOCATION => true, CURLOPT_MAXREDIRS => 3,
        ));
        $resp2 = curl_exec($ch);
        $err2  = curl_error($ch);
        curl_close($ch);
        $j2 = $resp2 !== false ? json_decode($resp2, true) : null;
        if (is_array($j2) && !empty($j2['result']['file_path'])) return $j2;

        // هیچ‌کدام نشد: پاسخ گویاتر را برگردان
        if (is_array($j2)) return $j2;
        if (is_array($j)) return $j;
        return array('ok' => false, 'description' => $err2 !== '' ? $err2 : $err);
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
    public static function localFile(array $order): string
    {
        $id = (int)($order['id'] ?? 0);
        if ($id <= 0) return '';

        $name = '';
        if (self::hasCol('receipt_path')) {
            $st = getDb()->prepare('SELECT receipt_path FROM ng_orders WHERE id = ?');
            $st->execute(array($id));
            $name = trim((string)$st->fetchColumn());
        }
        if ($name !== '') {
            $p = self::dir() . '/' . basename($name);
            if (is_file($p)) return $p;
        }

        // اگر ستون خالی بود، بر اساس الگوی نام فایل بگرد
        foreach (glob(self::dir() . '/r' . $id . '-*') ?: array() as $p) {
            if (is_file($p)) return $p;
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
