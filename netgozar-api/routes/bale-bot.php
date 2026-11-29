<?php
// api/routes/bale-bot.php
error_reporting(E_ALL);
ini_set('display_errors', '0');

require_once __DIR__ . '/../config.php';
require_once __DIR__ . '/ratelimit.php';

$action = isset($_GET['action']) ? $_GET['action'] : '';

// اگر action=webhook یا خالی بود → دریافت آپدیت از بله
if ($action === 'webhook' || $action === '') {
    handleWebhook();
    exit;
}

// بقیه اکشن‌ها فقط برای مدیر واردشده؛ قبلاً بدون احراز هویت بود و هر کسی می‌توانست webhook ربات را عوض کند یا پیام بفرستد
if (!ngIsAdminRequest()) jsonResponse(['error' => 'نیاز به ورود مدیر', 'code' => 'AUTH'], 401);
switch ($action) {
    case 'set-webhook':      proxyBale('setWebhook', 'POST'); break;
    case 'delete-webhook':   proxyBale('deleteWebhook', 'POST'); break;
    case 'get-webhook':      proxyBale('getWebhookInfo', 'GET'); break;
    case 'get-me':           proxyBale('getMe', 'GET'); break;
    case 'send-message':     proxyBale('sendMessage', 'POST'); break;
    case 'get-free-serial':  handleGetFreeSerial(); break;
    case 'receipt':          handleReceiptImage(); break;
    default:
        jsonResponse(['error' => 'اکشن نامعتبر: ' . $action], 400);
}

/* ==================== RECEIPT IMAGE (فقط مدیر) ==================== */
/**
 * GET ?action=receipt&id=<orderId>
 * عکس رسید را از سرور بله می‌گیرد و به‌صورت تصویر برمی‌گرداند تا پنل نمایش دهد.
 */
function handleReceiptImage() {
    $id = (int)(isset($_GET['id']) ? $_GET['id'] : 0);
    if ($id <= 0) { http_response_code(400); echo 'bad request'; exit; }

    require_once __DIR__ . '/../services/OrderService.php';
    $order = OrderService::get($id);
    if (!$order) { http_response_code(404); echo 'not found'; exit; }

    $fileId = OrderService::receiptFileId($order['receipt_image'] ?? '');
    if ($fileId === '') { http_response_code(404); echo 'no receipt'; exit; }

    $token = getSetting('bot_token', BALE_BOT_TOKEN_FALLBACK);
    if (!$token) { http_response_code(503); echo 'bot token missing'; exit; }
    if (!function_exists('curl_init')) { http_response_code(503); echo 'curl missing'; exit; }

    $api = 'https://tapi.bale.ai/bot' . $token;

    // ۱) گرفتن مسیر فایل
    $ch = curl_init($api . '/getFile?file_id=' . rawurlencode($fileId));
    curl_setopt_array($ch, [CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => 20, CURLOPT_SSL_VERIFYPEER => true]);
    $resp = curl_exec($ch); $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE); curl_close($ch);
    $j = $resp !== false ? json_decode($resp, true) : null;
    $path = is_array($j) && !empty($j['result']['file_path']) ? (string)$j['result']['file_path'] : '';
    if ($path === '') { http_response_code(404); echo 'file path unavailable'; exit; }

    // ۲) دانلود فایل و ارسال به مرورگر
    $ch = curl_init('https://tapi.bale.ai/file/bot' . $token . '/' . ltrim($path, '/'));
    curl_setopt_array($ch, [
        CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => 30, CURLOPT_SSL_VERIFYPEER => true,
        CURLOPT_FOLLOWLOCATION => true, CURLOPT_MAXREDIRS => 3,
    ]);
    $bin = curl_exec($ch); $ctype = (string)curl_getinfo($ch, CURLINFO_CONTENT_TYPE); $code2 = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE); curl_close($ch);
    if ($bin === false || $code2 >= 400) { http_response_code(502); echo 'download failed'; exit; }

    if ($ctype === '' || stripos($ctype, 'image') === false) $ctype = 'image/jpeg';
    while (ob_get_level() > 0) ob_end_clean();
    header('Content-Type: ' . $ctype);
    header('Content-Length: ' . strlen($bin));
    header('Cache-Control: private, max-age=3600');
    header('X-Content-Type-Options: nosniff');
    echo $bin;
    exit;
}

/* ==================== WEBHOOK ==================== */
function handleWebhook() {
    // همیشه 200 برگردان تا بله retry نکند
    // اگر bot_webhook_secret تنظیم شده باشد، webhook باید با ?secret=... ثبت شده باشد
    $wsec = (string)getSetting('bot_webhook_secret', '');
    if ($wsec !== '' && !hash_equals($wsec, (string)($_GET['secret'] ?? ''))) { http_response_code(403); echo '{"ok":false}'; exit; }
    ngRateLimit('wh:' . ngClientIp(), 600, 60);
    $raw = file_get_contents('php://input');

    // لاگ خام برای دیباگ
    $logDir = __DIR__ . '/../logs';
    if (!is_dir($logDir)) { @mkdir($logDir, 0755, true); }
    // لاگ خام (شامل پیام و شناسهٔ کاربران) غیرفعال شد؛ فقط با تنظیم bot_debug_log=1 فعال می‌شود
    if (getSetting('bot_debug_log', '0') === '1') @file_put_contents($logDir . '/bot-updates.log', date('Y-m-d H:i:s') . " " . $raw . "\n", FILE_APPEND);

    $update = json_decode($raw, true);
    if (!$update) {
        jsonResponse(['ok' => true, 'note' => 'no valid json']);
        return;
    }

    try {
        require_once __DIR__ . '/../services/BaleBotService.php';
        $bot = new BaleBotService();
        $bot->handleUpdate($update);
    } catch (Throwable $e) {
        @file_put_contents($logDir . '/bot-errors.log',
            date('Y-m-d H:i:s') . " " . $e->getMessage() . " @ " . $e->getFile() . ":" . $e->getLine() . "\n",
            FILE_APPEND);
    }

    jsonResponse(['ok' => true]);
}

/* ==================== PROXY (رفع CORS) ==================== */
function proxyBale($method, $httpMethod = 'POST') {
    $token = getSetting('bot_token', BALE_BOT_TOKEN_FALLBACK);
    if (!$token) {
        jsonResponse(['ok' => false, 'error' => 'توکن ربات تنظیم نشده است. اول توکن را در پنل ذخیره کن.'], 400);
        return;
    }

    $url = 'https://tapi.bale.ai/bot' . $token . '/' . $method;

    $ch = curl_init();
    curl_setopt_array($ch, [
        CURLOPT_URL            => $url,
        CURLOPT_RETURNTRANSFER => true,
        CURLOPT_TIMEOUT        => 20,
        CURLOPT_CONNECTTIMEOUT => 10,
        CURLOPT_SSL_VERIFYPEER => true,
        CURLOPT_HTTPHEADER     => ['Content-Type: application/json'],
    ]);

    if ($httpMethod === 'POST') {
        $body = file_get_contents('php://input');
        if (!$body) { $body = '{}'; }
        curl_setopt($ch, CURLOPT_POST, true);
        curl_setopt($ch, CURLOPT_POSTFIELDS, $body);
    }

    $resp = curl_exec($ch);
    $err  = curl_error($ch);
    $code = curl_getinfo($ch, CURLINFO_HTTP_CODE);
    curl_close($ch);

    if ($resp === false) {
        jsonResponse(['ok' => false, 'error' => 'خطای ارتباط با سرور بله: ' . $err], 502);
        return;
    }

    $data = json_decode($resp, true);
    if ($data === null) {
        jsonResponse(['ok' => false, 'error' => 'پاسخ غیرمعتبر از بله', 'raw' => substr($resp, 0, 400)], 502);
        return;
    }

    jsonResponse($data, ($code >= 200 && $code < 300) ? 200 : $code);
}

/* ==================== FREE SERIAL (کلاینت) ==================== */
function handleGetFreeSerial() {
    $input = json_decode(file_get_contents('php://input'), true);
    if (!$input) { $input = $_POST; }
    $userId = isset($input['user_id']) ? trim($input['user_id']) : '';

    if (!$userId) {
        jsonResponse(['error' => 'user_id لازم است'], 400);
        return;
    }

    try {
        require_once __DIR__ . '/../services/SerialService.php';
        require_once __DIR__ . '/../services/TrialService.php';
        $db = getDb();

        $stmt = $db->prepare('SELECT serial_key FROM ng_users WHERE bale_user_id = ? AND status = ? ORDER BY created_at DESC LIMIT 1');
        $stmt->execute([$userId, 'active']);
        $existing = $stmt->fetch();

        if ($existing) {
            jsonResponse(['serial' => $existing['serial_key']]);
            return;
        }

        $freeDays = (int)getSetting('free_serial_days', '30');
        $freeGb   = (float)getSetting('default_traffic_gb', '1');
        $key = SerialService::generate('free', $freeDays, $freeGb);
        $db->prepare('UPDATE ng_users SET bale_user_id = ? WHERE serial_key = ?')->execute([$userId, $key]);

        // تست رایگان واقعی: کلاینت محدود روی سرور ساخته می‌شود
        $trial = ['ok' => false, 'status' => 'skipped'];
        if (TrialService::autoTrial()) {
            try {
                $nu = $db->prepare('SELECT * FROM ng_users WHERE serial_key = ?');
                $nu->execute([$key]);
                $trial = TrialService::issueTrial($nu->fetch());
            } catch (Throwable $e) {
                $trial = ['ok' => false, 'status' => 'error', 'message' => $e->getMessage()];
            }
        }

        jsonResponse(['serial' => $key, 'trial' => $trial['status'] ?? 'skipped']);
    } catch (Throwable $e) {
        jsonResponse(['error' => $e->getMessage()], 500);
    }
}