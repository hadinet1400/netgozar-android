<?php
// api/services/BaleBotService.php
require_once __DIR__ . '/../config.php';
require_once __DIR__ . '/SerialService.php';
require_once __DIR__ . '/TrialService.php';

class BaleBotService
{
    private $token;
    private $apiBase = 'https://tapi.bale.ai/bot';

    public function __construct()
    {
        $this->token = getSetting('bot_token', BALE_BOT_TOKEN_FALLBACK);
    }

    /* ==================== HELPERS ==================== */
    /** متن قابل ویرایش از پنل؛ اگر خالی بود، پیش‌فرض */
    private function tx($key, $default)
    {
        $v = getSetting($key, '');
        return trim((string)$v) !== '' ? (string)$v : $default;
    }

    /** آیا دکمهٔ این بخش فعال است */
    private function showSection($key)
    {
        return getSetting($key, '1') === '1';
    }

    private function siteUrl()      { return rtrim(getSetting('site_url', 'https://netgozar.top'), '/'); }
    private function cardNumber()   { return getSetting('card_number', '---- ---- ---- ----'); }
    private function cardHolder()   { return getSetting('card_holder', 'نام صاحب حساب'); }
    private function pricePerGb()   { return (int)getSetting('price_per_gb', '50000'); }
    private function minCustomGb()  { return (float)getSetting('min_custom_gb', '1'); }

    private function fmtB($b)
    {
        $b = (float)$b;
        if ($b < 1024) return round($b) . ' B';
        if ($b < 1048576) return round($b / 1024, 1) . ' KB';
        if ($b < 1073741824) return round($b / 1048576, 1) . ' MB';
        return round($b / 1073741824, 2) . ' GB';
    }

    private function fmtToman($n) { return number_format((int)$n) . ' تومان'; }

    private function bar($pct, $len = 14)
    {
        $f = (int)round(max(0, min(100, $pct)) / 100 * $len);
        return str_repeat('█', $f) . str_repeat('░', $len - $f);
    }

    private function logErr($msg)
    {
        $dir = __DIR__ . '/../logs';
        if (!is_dir($dir)) { @mkdir($dir, 0755, true); }
        @file_put_contents($dir . '/bot-errors.log', date('Y-m-d H:i:s') . ' ' . $msg . "\n", FILE_APPEND);
    }

    /* ==================== API CALLS ==================== */
    private function call($method, array $data)
    {
        if (!$this->token) { $this->logErr('No bot token set'); return null; }
        $url = $this->apiBase . $this->token . '/' . $method;
        $ch = curl_init($url);
        curl_setopt_array($ch, [
            CURLOPT_POST           => true,
            CURLOPT_POSTFIELDS     => json_encode($data, JSON_UNESCAPED_UNICODE),
            CURLOPT_HTTPHEADER     => ['Content-Type: application/json'],
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_TIMEOUT        => 15,
            CURLOPT_CONNECTTIMEOUT => 8,
            CURLOPT_SSL_VERIFYPEER => true,
        ]);
        $resp = curl_exec($ch);
        $err  = curl_error($ch);
        curl_close($ch);
        if ($resp === false) { $this->logErr("call {$method}: {$err}"); return null; }
        $j = json_decode($resp, true);
        if (!$j || empty($j['ok'])) { $this->logErr("call {$method} resp: " . substr($resp, 0, 300)); }
        return $j;
    }

    private function text($chatId, $text, $keyboard = null)
    {
        $data = ['chat_id' => $chatId, 'text' => $text, 'parse_mode' => 'HTML'];
        if ($keyboard) {
            $data['reply_markup'] = json_encode([
                'keyboard'          => $keyboard,
                'resize_keyboard'   => true,
                'one_time_keyboard' => false
            ], JSON_UNESCAPED_UNICODE);
        }
        return $this->call('sendMessage', $data);
    }

    private function inline($chatId, $text, $buttons)
    {
        return $this->call('sendMessage', [
            'chat_id'      => $chatId,
            'text'         => $text,
            'parse_mode'   => 'HTML',
            'reply_markup' => json_encode(['inline_keyboard' => $buttons], JSON_UNESCAPED_UNICODE)
        ]);
    }

    private function answerCb($id, $txt = '')
    {
        if (!$id) return;
        $this->call('answerCallbackQuery', ['callback_query_id' => $id, 'text' => $txt]);
    }

    /* ==================== MAIN MENU KEYBOARD ==================== */
    /** برچسب دکمه‌های منو؛ از پنل قابل تغییر */
    private function btnLabels()
    {
        return array(
            'serial'   => $this->tx('bot_btn_serial',   '🔑 سریال من'),
            'status'   => $this->tx('bot_btn_status',   '📊 وضعیت'),
            'shop'     => $this->tx('bot_btn_shop',     '🛒 فروشگاه'),
            'orders'   => $this->tx('bot_btn_orders',   '📋 سفارش‌ها'),
            'download' => $this->tx('bot_btn_download', '⬇️ دانلود'),
            'support'  => $this->tx('bot_btn_support',  '💬 پشتیبانی'),
            'help'     => $this->tx('bot_btn_help',     '❓ راهنما'),
        );
    }

    /** لینک ربات در بله از یوزرنیم پنل */
    private function baleLink()
    {
        $u = trim((string)getSetting('bot_username', ''));
        $u = ltrim($u, '@');
        return $u !== '' ? 'https://ble.ir/' . $u : $this->siteUrl();
    }

    /** دادهٔ صفحهٔ سایت (همان چیزی که در تب «صفحهٔ سایت» ذخیره می‌شود) */
    private function landingData()
    {
        static $d = null;
        if ($d !== null) return $d;
        $d = array();
        try {
            $raw = getSetting('app_landing', '');
            $j = $raw !== '' ? json_decode($raw, true) : null;
            if (is_array($j)) $d = $j;
        } catch (Throwable $e) {}
        return $d;
    }

    /** حذف هر اشاره به تلگرام از متن‌های قدیمی ذخیره‌شده */
    private function noTelegram($t)
    {
        $t = (string)$t;
        if (mb_stripos($t, 'تلگرام') === false) return $t;
        $t = preg_replace('/\s*(یا|و)?\s*تلگرام/iu', '', $t);
        return trim((string)$t);
    }

    /** آیدی/لینک چت مستقیم که مدیر از پنل ثبت می‌کند */
    private function supportChat()
    {
        static $v = null;
        if ($v !== null) return $v;
        $v = trim((string)getSetting('support_chat', ''));
        if ($v === '') $v = trim((string)getSetting('support_telegram', ''));
        return $v;
    }

    private function supportChatLink()
    {
        $v = $this->supportChat();
        if ($v === '') return '';
        if (preg_match('#^https?://#i', $v)) return $v;
        if (preg_match('/^@?[A-Za-z][A-Za-z0-9_.]{2,63}$/', $v)) return 'https://ble.ir/' . ltrim($v, '@');
        return '';
    }

    /**
     * بخش پشتیبانی — همان قواعد سرور (app-config) تا سایت و ربات یکسان باشند:
     * تلگرام بی‌لینک حذف، آیتم تکراری حذف، «چت مستقیم» از تنظیم پشتیبانی اضافه.
     */
    private function landingSupport()
    {
        $l = $this->landingData();
        $sup = isset($l['support']) && is_array($l['support']) ? $l['support'] : array();
        $items = isset($sup['items']) && is_array($sup['items']) ? $sup['items'] : array();
        $sub = trim((string)($sup['sub'] ?? ''));

        $lines = array(); $seen = array(); $hours = '';
        foreach ($items as $it) {
            if (!is_array($it)) continue;
            $label = trim((string)($it['label'] ?? ''));
            $value = trim((string)($it['value'] ?? ''));
            $href  = trim((string)($it['href'] ?? ''));
            if ($label === '') continue;
            if (mb_strpos($label, 'ساعت') !== false) { $hours = $value; continue; }
            if (mb_strpos($label, 'تلگرام') !== false) {
                if ($href === '') continue;
                $label = 'بله';
            }
            if (mb_strpos($label, 'چت مستقیم') !== false) continue;   // جدا و در دکمه می‌آید
            $key = $label . '|' . $href . '|' . $value;
            if (isset($seen[$key])) continue;
            $seen[$key] = 1;
            if ($href !== '' && preg_match('#^https?://#i', $href)) {
                $lines[] = '• <a href="' . htmlspecialchars($href) . '">' . htmlspecialchars($label) . '</a>' . ($value !== '' ? ' — ' . htmlspecialchars($value) : '');
            } else {
                $lines[] = '• ' . htmlspecialchars($label) . ($value !== '' ? ': <b>' . htmlspecialchars($value) . '</b>' : '');
            }
        }

        $chat = $this->supportChat();
        $chatLink = $this->supportChatLink();
        if ($chatLink !== '') $lines = array_merge(array('• چت مستقیم با پشتیبانی: <a href="' . htmlspecialchars($chatLink) . '">' . htmlspecialchars(ltrim($chat, '@')) . '</a>'), $lines);
        elseif (preg_match('/^\d{4,20}$/', $chat)) $lines = array_merge(array('• آیدی بله پشتیبانی: <b>' . htmlspecialchars($chat) . '</b>'), $lines);

        if ($sub !== '' && mb_strpos($sub, 'تلگرام') !== false) $sub = trim(preg_replace('/\s*(یا|و)?\s*تلگرام/iu', '', $sub));

        return array('sub' => $sub, 'hours' => $hours, 'lines' => $lines, 'chat' => $chat, 'chatLink' => $chatLink);
    }

    /** دکمه‌های دلخواه که مدیر از پنل یا داخل ربات اضافه می‌کند */
    private function customButtons()
    {
        static $list = null;
        if ($list !== null) return $list;
        $list = array();
        try {
            $raw = trim((string)getSetting('bot_custom_buttons', ''));
            if ($raw === '') return $list;
            $j = json_decode($raw, true);
            if (!is_array($j)) return $list;
            foreach ($j as $b) {
                if (!is_array($b)) continue;
                $t = trim((string)($b['t'] ?? ($b['text'] ?? '')));
                if ($t === '') continue;
                $u = trim((string)($b['u'] ?? ($b['url'] ?? '')));
                $r = trim((string)($b['r'] ?? ($b['reply'] ?? '')));
                if ($u === '' && $r === '') continue;
                $list[] = array('t' => mb_substr($t, 0, 40), 'u' => $u, 'r' => $r);
            }
        } catch (Throwable $e) {}
        if (count($list) > 8) $list = array_slice($list, 0, 8);
        return $list;
    }

    private function customButtonFor($text)
    {
        foreach ($this->customButtons() as $b) if ($b['t'] === $text) return $b;
        return null;
    }

    /** نمایش دکمهٔ دلخواه: متن پاسخ + دکمهٔ لینک */
    private function showCustomButton($chatId, array $b)
    {
        $body = $b['r'] !== '' ? $b['r'] : ('🔗 <b>' . htmlspecialchars($b['t']) . '</b>');
        $rows = array();
        if ($b['u'] !== '') $rows[] = array(array('text' => '🔗 ' . $b['t'], 'url' => $b['u']));
        $rows[] = array(array('text' => '🏠 منوی اصلی', 'callback_data' => 'menu'));
        $this->inline($chatId, $body, $rows);
    }

    /** ذخیرهٔ دکمه‌های دلخواه از داخل ربات (فقط مدیر) */
    private function saveCustomButtons(array $list)
    {
        $val = json_encode(array_values($list), JSON_UNESCAPED_UNICODE);
        $db = getDb();
        $st = $db->prepare('SELECT COUNT(*) FROM ng_settings WHERE key_name = ?');
        $st->execute(array('bot_custom_buttons'));
        $n = (int)$st->fetchColumn();
        if ($n > 1) $db->prepare('DELETE FROM ng_settings WHERE key_name = ? LIMIT ' . ($n - 1))->execute(array('bot_custom_buttons'));
        if ($n >= 1) $db->prepare('UPDATE ng_settings SET value = ? WHERE key_name = ?')->execute(array($val, 'bot_custom_buttons'));
        else $db->prepare('INSERT INTO ng_settings (key_name, value) VALUES (?, ?)')->execute(array('bot_custom_buttons', $val));
    }

    private function mainKeyboard()
    {
        $b = $this->btnLabels();
        $rows = array(
            array(array('text' => $b['serial']), array('text' => $b['status'])),
            array(array('text' => $b['shop']),   array('text' => $b['orders'])),
        );
        $last = array();
        if ($this->showSection('bot_show_download')) $last[] = array('text' => $b['download']);
        if ($this->showSection('bot_show_support'))  $last[] = array('text' => $b['support']);
        if ($last) $rows[] = $last;

        // دکمه‌های دلخواه (دو تا در هر ردیف)
        $row = array();
        foreach ($this->customButtons() as $cb) {
            $row[] = array('text' => $cb['t']);
            if (count($row) === 2) { $rows[] = $row; $row = array(); }
        }
        if ($row) $rows[] = $row;

        $rows[] = array(array('text' => $b['help']));
        return $rows;
    }

    /**
     * نگاشت برچسب سفارشی به عملیات؛ اگر مدیر متن دکمه را عوض کند
     * همچنان همان عملیات اجرا می‌شود (با برچسب پیش‌فرض هم سازگار است).
     */
    private function labelAction($text)
    {
        $map = array(
            'serial'   => array('🔑 سریال من', '/serial'),
            'status'   => array('📊 وضعیت', '/status'),
            'shop'     => array('🛒 فروشگاه', '/shop'),
            'orders'   => array('📋 سفارش‌ها', '/orders'),
            'download' => array('⬇️ دانلود', '/download'),
            'support'  => array('💬 پشتیبانی', '/support'),
            'help'     => array('❓ راهنما', '/help'),
        );
        $labels = $this->btnLabels();
        foreach ($map as $action => $defaults) {
            $strs = array_merge($defaults, array($labels[$action]));
            foreach ($strs as $lbl) {
                if ($lbl !== '' && $text === $lbl) return $action;
            }
        }
        return '';
    }

    /* ==================== UPDATE HANDLER ==================== */
    public function handleUpdate(array $update)
    {
        try {
            if (isset($update['callback_query'])) {
                $this->onCallback($update['callback_query']);
                return;
            }

            $msg = isset($update['message']) ? $update['message'] : null;
            if (!$msg) return;

            $chatId = (string)(isset($msg['chat']['id']) ? $msg['chat']['id'] : '');
            $fromId = (string)(isset($msg['from']['id']) ? $msg['from']['id'] : '');
            $name   = isset($msg['from']['first_name']) ? $msg['from']['first_name'] : 'کاربر';
            $text   = isset($msg['text']) ? trim($msg['text']) : '';

            if (!$chatId) return;
            if ($fromId) $this->touchUser($fromId, $name);

            // رسید عکس
            if (isset($msg['photo']) && is_array($msg['photo'])) {
                $this->onReceipt($chatId, $fromId, $msg);
                return;
            }

            // پاسخ مدیر به پیام پشتیبانی (ریپلای)
            if ($text !== '' && !empty($msg['reply_to_message'])) {
                if ($this->maybeAdminReply($chatId, $fromId, $msg)) return;
            }

            // حالت «در انتظار پیام پشتیبانی»
            if ($text !== '' && $text[0] !== '/' && $this->labelAction($text) === '' && !$this->customButtonFor($text)) {
                if ($this->takeWaitingSupport($fromId)) {
                    $this->forwardSupport($chatId, $fromId, $text);
                    return;
                }
            }

            // حالت انتظار عدد برای خرید دلخواه
            if ($text !== '' && strlen($text) <= 8 && preg_match('/^\d+(\.\d+)?$/', $text)) {
                if ($this->isWaitingCustom($fromId)) {
                    $this->onCustomAmount($chatId, $fromId, (float)$text);
                    return;
                }
            }

            // دکمه‌های دلخواه که مدیر ساخته است
            $custom = $text !== '' ? $this->customButtonFor($text) : null;
            if ($custom) { $this->showCustomButton($chatId, $custom); return; }

            // اگر مدیر متن دکمه‌ها را از پنل عوض کرده باشد، همین‌جا به عملیات نگاشت می‌شود
            $mapped = $this->labelAction($text);
            if ($mapped !== '') {
                switch ($mapped) {
                    case 'serial':   $this->cmdSerial($chatId, $fromId); return;
                    case 'status':   $this->cmdStatus($chatId, $fromId); return;
                    case 'shop':     $this->cmdShop($chatId, $fromId); return;
                    case 'orders':   $this->cmdOrders($chatId, $fromId); return;
                    case 'download': $this->cmdDownload($chatId); return;
                    case 'support':  $this->cmdSupport($chatId); return;
                    case 'help':     $this->cmdHelp($chatId); return;
                }
            }

            switch (true) {
                case $text === '/start':
                case $text === '🏠 منوی اصلی':
                    $this->cmdStart($chatId, $fromId, $name); break;

                case $text === '/serial':
                case $text === '🔑 سریال من':
                    $this->cmdSerial($chatId, $fromId); break;

                case $text === '/status':
                case $text === '📊 وضعیت':
                    $this->cmdStatus($chatId, $fromId); break;

                case $text === '/shop':
                case $text === '🛒 فروشگاه':
                    $this->cmdShop($chatId, $fromId); break;

                case $text === '/orders':
                case $text === '📋 سفارش‌ها':
                    $this->cmdOrders($chatId, $fromId); break;

                case $text === '/download':
                case $text === '⬇️ دانلود':
                    $this->cmdDownload($chatId); break;

                case $text === '/support':
                case $text === '💬 پشتیبانی':
                    $this->cmdSupport($chatId); break;

                case $text === '/help':
                case $text === '❓ راهنما':
                    $this->cmdHelp($chatId); break;

                case strpos($text, '/addbtn') === 0:
                    $this->cmdAddButton($chatId, $fromId, $text); break;

                case strpos($text, '/delbtn') === 0:
                    $this->cmdDelButton($chatId, $fromId, $text); break;

                case strpos($text, '/btns') === 0:
                    $this->cmdListButtons($chatId, $fromId); break;

                case $text === '/cancel':
                    $this->clearWaiting($fromId);
                    $this->text($chatId, '❌ لغو شد.', $this->mainKeyboard());
                    break;

                default:
                    $this->text($chatId, "❓ متوجه نشدم.\nاز دکمه‌های زیر استفاده کنید 👇", $this->mainKeyboard());
            }
        } catch (Throwable $e) {
            $this->logErr('handleUpdate: ' . $e->getMessage() . ' @ ' . $e->getLine());
        }
    }

    private function onCallback(array $cq)
    {
        $chatId = (string)(isset($cq['message']['chat']['id']) ? $cq['message']['chat']['id'] : '');
        $fromId = (string)(isset($cq['from']['id']) ? $cq['from']['id'] : '');
        $data   = isset($cq['data']) ? $cq['data'] : '';
        $cbId   = isset($cq['id']) ? $cq['id'] : '';

        $isAdminAction = (strpos($data, 'ordok_') === 0 || strpos($data, 'ordno_') === 0);
        if (!$isAdminAction) $this->answerCb($cbId);
        if (!$chatId) return;

        try {
            if (strpos($data, 'ordok_') === 0 || strpos($data, 'ordno_') === 0) {
                $this->onAdminOrderAction($chatId, $fromId, $data, isset($cq['message']['message_id']) ? $cq['message']['message_id'] : 0, $cbId);
                return;
            }
            if ($data === 'supmsg') {
                $this->setWaitingSupport($fromId);
                $this->inline($chatId, "✍️ <b>پیام خود را بنویسید</b>\n\nمشکل یا سؤال‌تان را در یک پیام بفرستید؛ همراه سریال و نسخهٔ برنامه پاسخ دقیق‌تری می‌گیرید.", array(
                    array(array('text' => '❌ انصراف', 'callback_data' => 'support'))
                ));
                return;
            }
            if (strpos($data, 'rcpt_') === 0) {
                $this->askReceiptFor($chatId, $fromId, (int)substr($data, 5));
                return;
            }
            if (strpos($data, 'buy_') === 0) {
                $this->createPlanOrder($chatId, $fromId, (int)substr($data, 4), 'buy');
                return;
            }
            if (strpos($data, 'renew_') === 0) {
                $this->createPlanOrder($chatId, $fromId, (int)substr($data, 6), 'renew');
                return;
            }

            switch ($data) {
                case 'menu':      $this->cmdStart($chatId, $fromId, ''); break;
                case 'serial':    $this->cmdSerial($chatId, $fromId); break;
                case 'status':    $this->cmdStatus($chatId, $fromId); break;
                case 'shop':      $this->cmdShop($chatId, $fromId); break;
                case 'orders':    $this->cmdOrders($chatId, $fromId); break;
                case 'download':  $this->cmdDownload($chatId); break;
                case 'support':   $this->cmdSupport($chatId); break;
                case 'help':      $this->cmdHelp($chatId); break;
                case 'custom':    $this->askCustom($chatId, $fromId); break;
                case 'renewmenu': $this->cmdRenewMenu($chatId, $fromId); break;
                case 'cancel':    $this->cancelOrder($chatId, $fromId); break;
            }
        } catch (Throwable $e) {
            $this->logErr('onCallback: ' . $e->getMessage());
        }
    }


    /* ==================== ADMIN ORDER ACTION ==================== */
    private function onAdminOrderAction($chatId, $fromId, $data, $messageId, $cbId)
    {
        if (!$this->isAdminId($fromId)) {
            $this->answerCb($cbId, 'این دکمه فقط برای مدیر است.');
            return;
        }
        require_once __DIR__ . '/OrderService.php';

        $isOk = strpos($data, 'ordok_') === 0;
        $orderId = (int)substr($data, $isOk ? 6 : 6);

        try {
            if ($isOk) {
                $r = OrderService::approve($orderId, 'تأیید از ربات');
                $this->answerCb($cbId, 'سفارش تأیید شد.');
                $this->editText($chatId, $messageId,
                    "✅ <b>سفارش #{$orderId} تأیید شد</b>\n\n📦 {$r['gb']} گیگ • {$r['days']} روز"
                    . ($r['provisioned'] ? "\n🖥 سرور نیز تخصیص داده شد." : ""),
                    [[['text' => '🖥 پنل مدیریت', 'url' => $this->siteUrl() . '/panel/']]]);
                if (!empty($r['bale_user_id'])) {
                    self::notifyOrderResult($r['bale_user_id'], $orderId, 'approved',
                        "📦 {$r['gb']} گیگابایت • {$r['days']} روز");
                }
            } else {
                $r = OrderService::reject($orderId, 'رد از ربات');
                $this->answerCb($cbId, 'سفارش رد شد.');
                $this->editText($chatId, $messageId,
                    "❌ <b>سفارش #{$orderId} رد شد</b>",
                    [[['text' => '🖥 پنل مدیریت', 'url' => $this->siteUrl() . '/panel/']]]);
                if (!empty($r['bale_user_id'])) {
                    self::notifyOrderResult($r['bale_user_id'], $orderId, 'rejected', $r['reason']);
                }
            }
        } catch (Throwable $e) {
            $this->answerCb($cbId, 'خطا: ' . mb_substr($e->getMessage(), 0, 120));
            $this->logErr('admin order action: ' . $e->getMessage());
        }
    }

    /* ==================== USER HELPERS ==================== */
    private function touchUser($baleId, $name)
    {
        if (!$baleId || $baleId === '0') return;
        try {
            $db = getDb();
            $st = $db->prepare('SELECT id, username FROM ng_users WHERE bale_user_id = ? LIMIT 1');
            $st->execute([$baleId]);
            $u = $st->fetch();
            if ($u && empty($u['username']) && $name) {
                $db->prepare('UPDATE ng_users SET username = ? WHERE id = ?')->execute([$name, $u['id']]);
            }
        } catch (Throwable $e) {}
    }

    private function findUser($baleId)
    {
        $st = getDb()->prepare('SELECT * FROM ng_users WHERE bale_user_id = ? ORDER BY created_at DESC LIMIT 1');
        $st->execute([$baleId]);
        return $st->fetch();
    }

    private $lastTrial = null;

    private function ensureUser($baleId, $name = 'کاربر')
    {
        $u = $this->findUser($baleId);
        if (!$u) {
            $days = (int)getSetting('free_serial_days', '30');
            $gb   = (float)getSetting('default_traffic_gb', '1');
            $key  = SerialService::generate('free', $days, $gb);
            getDb()->prepare('UPDATE ng_users SET bale_user_id = ?, username = ? WHERE serial_key = ?')
                   ->execute([$baleId, $name, $key]);
            logAction(null, 'bot_register', "bale={$baleId}");
            $u = $this->findUser($baleId);
        }
        if ($u) $this->maybeIssueTrial($u);
        return $u;
    }

    /**
     * تست رایگان واقعی: یک کلاینت با سهمیهٔ محدود روی سرور ساخته می‌شود.
     * فقط برای کاربر رایگان/آزمایشی که هنوز سهمیه‌ای ندارد اجرا می‌شود.
     */
    private function maybeIssueTrial(array $u)
    {
        if ($this->lastTrial !== null) return;
        if (!TrialService::autoTrial()) return;
        if (!in_array($u['type'], ['free', 'trial'], true)) return;

        $trialQuota = (int)round(TrialService::trialGb() * TrialService::GB);
        if ((int)$u['total_traffic'] > $trialQuota * 1.01) return;   // مشتری است، تست نده

        try {
            $this->lastTrial = TrialService::issueTrial($u);
        } catch (Throwable $e) {
            $this->lastTrial = ['ok' => false, 'status' => 'error', 'message' => $e->getMessage()];
        }
    }

    /* ==================== WAITING STATE (خرید دلخواه) ==================== */
    private function waitFile($baleId) { return __DIR__ . '/../logs/wait-' . preg_replace('/\D/', '', $baleId) . '.txt'; }
    private function setWaiting($baleId)
    {
        $d = __DIR__ . '/../logs';
        if (!is_dir($d)) { @mkdir($d, 0755, true); }
        @file_put_contents($this->waitFile($baleId), time());
    }
    private function clearWaiting($baleId) { @unlink($this->waitFile($baleId)); }
    private function isWaitingCustom($baleId)
    {
        $f = $this->waitFile($baleId);
        if (!file_exists($f)) return false;
        if (time() - (int)file_get_contents($f) > 600) { $this->clearWaiting($baleId); return false; }
        return true;
    }

    /* ==================== پشتیبانی: پیام کاربر و پاسخ مدیر ==================== */
    private function supWaitFile($baleId) { return __DIR__ . '/../logs/supwait-' . preg_replace('/\D/', '', (string)$baleId) . '.txt'; }
    private function setWaitingSupport($baleId)
    {
        $d = __DIR__ . '/../logs';
        if (!is_dir($d)) @mkdir($d, 0755, true);
        @file_put_contents($this->supWaitFile($baleId), time());
    }
    private function takeWaitingSupport($baleId)
    {
        $f = $this->supWaitFile($baleId);
        if (!is_file($f)) return false;
        $t = (int)@file_get_contents($f);
        @unlink($f);
        return (time() - $t) <= 1800;
    }

    private function supportMapFile() { return __DIR__ . '/../logs/support-map.json'; }
    private function rememberSupportMsg($chatId, $msgId, $userId)
    {
        $map = array();
        $f = $this->supportMapFile();
        if (is_file($f)) { $j = json_decode((string)@file_get_contents($f), true); if (is_array($j)) $map = $j; }
        $map[(string)$chatId . ':' . (string)$msgId] = (string)$userId;
        if (count($map) > 500) $map = array_slice($map, -500, 500, true);
        @file_put_contents($f, json_encode($map), LOCK_EX);
    }
    private function lookupSupportMsg($chatId, $msgId)
    {
        $f = $this->supportMapFile();
        if (!is_file($f)) return '';
        $j = json_decode((string)@file_get_contents($f), true);
        $k = (string)$chatId . ':' . (string)$msgId;
        return is_array($j) && isset($j[$k]) ? (string)$j[$k] : '';
    }

    private function isAdminId($baleId)
    {
        foreach (preg_split('/[,\s]+/', trim((string)getSetting('admin_bale_ids', ''))) as $a) {
            if ($a !== '' && (string)$a === (string)$baleId) return true;
        }
        return false;
    }

    /** پیام کاربر را برای مدیران می‌فرستد و نقشهٔ ریپلای را ذخیره می‌کند */
    private function forwardSupport($chatId, $userId, $text)
    {
        $u = $this->findUser($userId);
        $name = $u ? (string)$u['username'] : '';
        $serial = $u ? (string)$u['serial_key'] : '—';
        $body = "📨 <b>پیام پشتیبانی</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n\n"
            . "👤 " . htmlspecialchars($name !== '' ? $name : 'کاربر') . "\n"
            . "🔑 <code>{$serial}</code>\n"
            . "🆔 <code>" . htmlspecialchars((string)$userId) . "</code>\n\n"
            . htmlspecialchars(mb_substr($text, 0, 3000)) . "\n\n"
            . "<i>برای پاسخ، روی همین پیام ریپلای کنید.</i>";

        $admins = preg_split('/[,\s]+/', trim((string)getSetting('admin_bale_ids', '')));
        // آیدی عددی «چت مستقیم» هم مقصد پیام است
        $chatIdSupport = $this->supportChat();
        if (preg_match('/^\d{4,20}$/', $chatIdSupport)) $admins[] = $chatIdSupport;
        $admins = array_values(array_unique(array_filter(array_map('trim', $admins), 'strlen')));
        $sent = 0;
        foreach ($admins as $a) {
            if ($a === '') continue;
            $r = $this->call('sendMessage', array('chat_id' => $a, 'text' => $body, 'parse_mode' => 'HTML'));
            if (!empty($r['ok']) && isset($r['result']['message_id'])) {
                $this->rememberSupportMsg((string)$a, (int)$r['result']['message_id'], (string)$userId);
                $sent++;
            }
        }
        if ($sent === 0) $this->logErr('forwardSupport: هیچ ادمینی پیام نگرفت');

        $this->text($chatId, "✅ <b>پیام شما به پشتیبانی ارسال شد.</b>\n\nپاسخ در همین چت ارسال می‌شود.", $this->mainKeyboard());
    }

    /** اگر مدیر روی پیام پشتیبانی ریپلای کند، پاسخ به کاربر می‌رسد */
    private function maybeAdminReply($chatId, $fromId, array $msg)
    {
        if (!$this->isAdminId($fromId)) return false;
        $replyId = isset($msg['reply_to_message']['message_id']) ? (int)$msg['reply_to_message']['message_id'] : 0;
        if ($replyId <= 0) return false;
        $target = $this->lookupSupportMsg((string)$chatId, $replyId);
        if ($target === '') return false;

        $txt = isset($msg['text']) ? trim((string)$msg['text']) : '';
        if ($txt === '') { $this->text($chatId, '⚠️ فقط متن را ریپلای کنید.', $this->mainKeyboard()); return true; }

        $this->text($target, "💬 <b>پاسخ پشتیبانی</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n\n"
            . htmlspecialchars(mb_substr($txt, 0, 3000)), $this->mainKeyboard());
        $this->text($chatId, '✅ پاسخ برای کاربر ارسال شد.');
        return true;
    }

    /* ==================== COMMANDS ==================== */
    private function cmdStart($chatId, $userId, $name)
    {
        $existing = $this->findUser($userId);
        $isNew = !$existing;
        $u = $this->ensureUser($userId, $name ?: 'کاربر');

        $freeGb = TrialService::trialGb();
        $freeDays = TrialService::trialDays();

        $trialNote = '';
        $t = $this->lastTrial;
        if (is_array($t)) {
            if (($t['status'] ?? '') === 'issued') {
                $trialNote = "\n\n🎁 تست رایگان <b>{$freeGb} گیگابایتی</b> برای {$freeDays} روز روی سرور «" . htmlspecialchars($t['server']) . "» فعال شد.";
            } elseif (($t['status'] ?? '') === 'capacity_full') {
                $trialNote = "\n\n⚠️ ظرفیت سرورهای تست تکمیل شده است. برای استفاده، از فروشگاه اشتراک تهیه کنید.";
            } elseif (($t['status'] ?? '') === 'not_configured') {
                $trialNote = "\n\n⚠️ سرویس تست هنوز آماده نشده است. لطفاً کمی بعد دوباره تلاش کنید یا با پشتیبانی تماس بگیرید.";
            } elseif (($t['status'] ?? '') === 'panel_error' || ($t['status'] ?? '') === 'error') {
                $trialNote = "\n\n⚠️ ساخت تست رایگان با خطا مواجه شد. لطفاً با پشتیبانی تماس بگیرید.";
            }
        }

        $head = $isNew
            ? "🎉 <b>خوش آمدی " . htmlspecialchars($name ?: 'کاربر') . "!</b>" . $trialNote
            : "👋 <b>سلام مجدد!</b>" . $trialNote;

        $used = (float)$u['upload'] + (float)$u['download'];
        $total = (float)$u['total_traffic'];
        $left = max(0, $total - $used);

        $text = $head . "\n\n"
            . "🛡 <b>NetGozar</b> — تحریم‌شکن و DNS امن\n"
            . "━━━━━━━━━━━━━━━━━━\n"
            . "🔑 سریال: <code>{$u['serial_key']}</code>\n"
            . "💾 باقی‌مانده: <b>" . $this->fmtB($left) . "</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n";

        $welcome = $this->tx('bot_welcome_note', '');
        if ($welcome !== '') $text .= "\n" . $welcome . "\n";

        $text .= "\nیکی از گزینه‌های زیر را انتخاب کنید 👇";

        $this->text($chatId, $text, $this->mainKeyboard());
    }

    private function cmdSerial($chatId, $userId)
    {
        $u = $this->ensureUser($userId);
        $exp = $u['expire_at'] ? date('Y/m/d', strtotime($u['expire_at'])) : '♾ نامحدود';
        $typeL = $u['type'] === 'free' ? '🆓 رایگان' : ($u['type'] === 'trial' ? '🧪 آزمایشی' : '♾ دائمی');

        $text = "🔑 <b>سریال اختصاصی شما</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n\n"
            . "<code>{$u['serial_key']}</code>\n\n"
            . "📌 نوع: {$typeL}\n"
            . "📅 انقضا: {$exp}\n\n"
            . "📋 <i>روی سریال بزنید تا کپی شود، سپس در نرم‌افزار وارد کنید.</i>";

        $b = $this->btnLabels();
        $rows = array(
            array(array('text' => $b['status'], 'callback_data' => 'status'), array('text' => $b['shop'], 'callback_data' => 'shop')),
        );
        $dl = trim((string)getSetting('app_download_url', ''));
        if ($dl === '' || !preg_match('#^https?://#i', $dl)) $dl = $this->siteUrl();
        $rows[] = array(array('text' => $b['download'], 'url' => $dl));
        $rows[] = array(array('text' => '🏠 منوی اصلی', 'callback_data' => 'menu'));
        $this->inline($chatId, $text, $rows);
    }

    private function cmdStatus($chatId, $userId)
    {
        $u = $this->ensureUser($userId);
        $used = (float)$u['upload'] + (float)$u['download'];
        $total = (float)$u['total_traffic'];
        $left = max(0, $total - $used);
        $pct = $total > 0 ? round($used / $total * 100, 1) : 0;
        $exp = $u['expire_at'] ? date('Y/m/d', strtotime($u['expire_at'])) : '♾ نامحدود';
        $days = $u['expire_at'] ? max(0, ceil((strtotime($u['expire_at']) - time()) / 86400)) : null;
        $stIcon = $u['status'] === 'active' ? '✅ فعال' : ($u['status'] === 'expired' ? '⏰ منقضی' : '🚫 غیرفعال');

        $warn = '';
        if ($days !== null && $days <= 3) $warn .= "\n⚠️ <b>فقط {$days} روز مانده!</b>";
        if ($total > 0 && $left <= 1073741824) $warn .= "\n⚠️ <b>حجم شما رو به اتمام است!</b>";

        $text = "📊 <b>وضعیت اشتراک</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n\n"
            . "🔑 <code>" . htmlspecialchars($u['serial_key']) . "</code>\n"
            . "🔘 وضعیت: {$stIcon}\n\n"
            . "💾 مصرف: <b>" . $this->fmtB($used) . "</b> از " . $this->fmtB($total) . "\n"
            . "📦 باقی‌مانده: <b>" . $this->fmtB($left) . "</b>\n"
            . $this->bar($pct) . " {$pct}%\n\n"
            . "📅 انقضا: {$exp}" . ($days !== null ? " ({$days} روز)" : '')
            . $warn;

        // آخرین سفارش و کد پیگیری‌اش، همان‌جا در وضعیت
        try {
            $lo = getDb()->prepare('SELECT * FROM ng_orders WHERE user_id = ? ORDER BY id DESC LIMIT 1');
            $lo->execute([(int)$u['id']]);
            $last = $lo->fetch();
            if ($last) {
                $lbl = $last['status'] === 'pending' ? '⏳ در انتظار' : ($last['status'] === 'approved' ? '✅ تأیید شده' : '❌ رد شده');
                $text .= "\n\n🏷 <b>آخرین سفارش</b> #{$last['id']} • {$lbl}\n"
                    . "کد پیگیری: <code>" . $this->orderCode($last) . "</code>";
            }
        } catch (Throwable $e) {}

        $b = $this->btnLabels();
        $this->inline($chatId, $text, [
            [['text' => $b['shop'], 'callback_data' => 'shop'], ['text' => '🔄 تمدید', 'callback_data' => 'renewmenu']],
            [['text' => $b['serial'], 'callback_data' => 'serial'], ['text' => '🔄 بروزرسانی', 'callback_data' => 'status']],
            [['text' => '🏠 منوی اصلی', 'callback_data' => 'menu']]
        ]);
    }

    /**
     * پلن‌های ربات — همان منبعی که سایت و اپ استفاده می‌کنند.
     * اگر مدیر در پنل «ارسال به اپ» زده باشد (app_plans_override) همان اولویت دارد،
     * وگرنه جدول ng_plans؛ تا قیمت ربات با سایت فرق نکند.
     */
    private function getPlans()
    {
        static $cache = null;
        if ($cache !== null) return $cache;
        $out = array();
        try {
            $raw = trim((string)getSetting('app_plans_override', ''));
            if ($raw !== '' && $raw !== '[]') {
                $j = json_decode($raw, true);
                if (is_array($j)) {
                    foreach ($j as $p) {
                        if (!is_array($p) || empty($p['id'])) continue;
                        $out[] = array(
                            'id'          => (int)$p['id'],
                            'name'        => (string)($p['name'] ?? 'پلن'),
                            'traffic_gb'  => (float)($p['traffic_gb'] ?? 0),
                            'days'        => (int)($p['days'] ?? 30),
                            'price_toman' => (int)($p['price_toman'] ?? 0),
                            'sort_order'  => (int)($p['sort_order'] ?? 0),
                        );
                    }
                }
            }
            if (!$out) {
                $out = getDb()->query('SELECT * FROM ng_plans WHERE enabled = 1 ORDER BY sort_order ASC, id ASC')->fetchAll();
            }
        } catch (Throwable $e) { $out = array(); }
        return $cache = $out;
    }

    private function cmdShop($chatId, $userId)
    {
        $plans = $this->getPlans();
        $text = "🛒 <b>فروشگاه NetGozar</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n\n"
            . "💎 پلن مورد نظر را انتخاب کنید:\n\n";

        $buttons = [];
        if ($plans) {
            foreach ($plans as $p) {
                $text .= htmlspecialchars($p['name']) . "\n"
                    . "📦 " . rtrim(rtrim(number_format((float)$p['traffic_gb'], 2), '0'), '.') . " گیگ • ⏳ {$p['days']} روز\n"
                    . "💰 <b>" . $this->fmtToman($p['price_toman']) . "</b>\n\n";
                $label = $p['name'] . ' • ' . number_format((int)$p['price_toman'] / 1000) . ' هزار تومان';
                $buttons[] = [['text' => $label, 'callback_data' => 'buy_' . $p['id']]];
            }
        } else {
            $text .= "⚠️ پلنی ثبت نشده است.\nاز خرید حجم دلخواه استفاده کنید.\n\n";
        }

        $text .= "━━━━━━━━━━━━━━━━━━\n"
            . "📦 یا حجم دلخواه: هر گیگ <b>" . $this->fmtToman($this->pricePerGb()) . "</b>";

        $buttons[] = [['text' => '📦 خرید حجم دلخواه', 'callback_data' => 'custom']];
        $buttons[] = [['text' => '🔄 تمدید اشتراک', 'callback_data' => 'renewmenu']];
        $buttons[] = [['text' => '📋 سفارش‌های من', 'callback_data' => 'orders'], ['text' => '🏠 منو', 'callback_data' => 'menu']];

        $this->inline($chatId, $text, $buttons);
    }

    private function cmdRenewMenu($chatId, $userId)
    {
        $plans = $this->getPlans();
        if (!$plans) { $this->cmdShop($chatId, $userId); return; }

        $text = "🔄 <b>تمدید اشتراک</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n\n"
            . "با تمدید، هم حجم اضافه می‌شود و هم تاریخ انقضا جلو می‌رود.\n\n";

        $buttons = [];
        foreach ($plans as $p) {
            $text .= htmlspecialchars($p['name']) . " — {$p['traffic_gb']} گیگ / {$p['days']} روز — " . $this->fmtToman($p['price_toman']) . "\n";
            $buttons[] = [['text' => '🔄 ' . $p['name'], 'callback_data' => 'renew_' . $p['id']]];
        }
        $buttons[] = [['text' => '🔙 فروشگاه', 'callback_data' => 'shop']];

        $this->inline($chatId, $text, $buttons);
    }

    private function askCustom($chatId, $userId)
    {
        $this->setWaiting($userId);
        $text = "📦 <b>خرید حجم دلخواه</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n\n"
            . "💰 قیمت هر گیگ: <b>" . $this->fmtToman($this->pricePerGb()) . "</b>\n"
            . "📏 حداقل: <b>" . $this->minCustomGb() . " گیگ</b>\n\n"
            . "✍️ مقدار مورد نظر را <b>به عدد</b> ارسال کنید.\n"
            . "مثال: <code>5</code>\n\n"
            . "برای لغو /cancel را بزنید.";
        $this->inline($chatId, $text, [[['text' => '❌ لغو', 'callback_data' => 'shop']]]);
    }

    private function onCustomAmount($chatId, $userId, $gb)
    {
        $this->clearWaiting($userId);
        $min = $this->minCustomGb();
        if ($gb < $min) {
            $this->text($chatId, "❌ حداقل مقدار {$min} گیگابایت است.\nدوباره عدد بفرستید یا /cancel.", $this->mainKeyboard());
            $this->setWaiting($userId);
            return;
        }
        if ($gb > 1000) {
            $this->text($chatId, "❌ حداکثر ۱۰۰۰ گیگابایت.", $this->mainKeyboard());
            return;
        }
        $u = $this->ensureUser($userId);
        $amount = (int)round($gb * $this->pricePerGb());
        try {
            $db = getDb();
            $st = $db->prepare('INSERT INTO ng_orders (user_id, plan_id, type, amount_toman, traffic_gb, days) VALUES (?, NULL, ?, ?, ?, ?)');
            $st->execute([$u['id'], 'custom', $amount, $gb, 30]);
            $orderId = (int)$db->lastInsertId();
            $this->payInstructions($chatId, $orderId, $amount, $gb, 30, 'خرید حجم دلخواه');
        } catch (Throwable $e) {
            $this->logErr('order: ' . $e->getMessage());
            $this->text($chatId, '❌ خطا در ثبت سفارش؛ بعداً دوباره تلاش کنید.', $this->mainKeyboard());
        }
    }

    private function createPlanOrder($chatId, $userId, $planId, $type)
    {
        $u = $this->ensureUser($userId);
        $p = null;
        foreach ($this->getPlans() as $cand) if ((int)$cand['id'] === (int)$planId) { $p = $cand; break; }
        if (!$p) { $this->text($chatId, '❌ این پلن دیگر موجود نیست.', $this->mainKeyboard()); return; }

        try {
            $db = getDb();
            $ins = $db->prepare('INSERT INTO ng_orders (user_id, plan_id, type, amount_toman, traffic_gb, days) VALUES (?, ?, ?, ?, ?, ?)');
            $ins->execute([$u['id'], $planId, $type, (int)$p['price_toman'], (float)$p['traffic_gb'], (int)$p['days']]);
            $orderId = (int)$db->lastInsertId();
            $title = ($type === 'renew' ? 'تمدید — ' : 'خرید — ') . $p['name'];
            $this->payInstructions($chatId, $orderId, (int)$p['price_toman'], (float)$p['traffic_gb'], (int)$p['days'], $title);
        } catch (Throwable $e) {
            $this->text($chatId, '❌ خطا در ثبت سفارش: ' . $e->getMessage(), $this->mainKeyboard());
        }
    }

    private function payInstructions($chatId, $orderId, $amount, $gb, $days, $title)
    {
        $text = "💳 <b>{$title}</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n\n"
            . "🧾 شماره سفارش: <code>#{$orderId}</code>\n"
            . "📦 حجم: <b>{$gb} گیگابایت</b>\n"
            . "⏳ مدت: <b>{$days} روز</b>\n"
            . "💰 مبلغ: <b>" . $this->fmtToman($amount) . "</b>\n\n"
            . "━━━━━━━━━━━━━━━━━━\n"
            . "💳 <b>شماره کارت</b>\n"
            . "<code>" . $this->cardNumber() . "</code>\n"
            . "👤 به نام: <b>" . htmlspecialchars($this->cardHolder()) . "</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n\n"
            . "1️⃣ مبلغ بالا را کارت‌به‌کارت کنید\n"
            . "2️⃣ " . $this->tx('bot_receipt_prompt', '<b>عکس رسید</b> را همینجا بفرستید 📸') . "\n\n"
            . $this->tx('bot_buy_note', '⏳ پس از تأیید، حجم خودکار اضافه می‌شود.');

        $this->inline($chatId, $text, [
            [['text' => '📋 پیگیری سفارش', 'callback_data' => 'orders']],
            [['text' => '❌ لغو سفارش', 'callback_data' => 'cancel'], ['text' => '🛒 فروشگاه', 'callback_data' => 'shop']]
        ]);
    }

    private function onReceipt($chatId, $userId, array $msg)
    {
        $u = $this->findUser($userId);
        if (!$u) { $this->text($chatId, '❌ اول /start را بزنید.', $this->mainKeyboard()); return; }

        // اگر از دکمهٔ «ارسال رسید #n» آمده، همان سفارش هدف است
        $pickedId = $this->takeWaitingReceipt($userId);
        if ($pickedId > 0) {
            $st = getDb()->prepare("SELECT * FROM ng_orders WHERE id = ? AND user_id = ? AND status = 'pending' LIMIT 1");
            $st->execute([$pickedId, $u['id']]);
            $order = $st->fetch();
        } else {
            $st = getDb()->prepare("SELECT * FROM ng_orders WHERE user_id = ? AND status = 'pending' ORDER BY created_at DESC LIMIT 1");
            $st->execute([$u['id']]);
            $order = $st->fetch();
        }

        if (!$order) {
            $this->inline($chatId, "❌ <b>سفارش فعالی ندارید.</b>\n\nابتدا از فروشگاه یک پلن انتخاب کنید، بعد رسید را بفرستید.", [
                [['text' => '🛒 فروشگاه', 'callback_data' => 'shop']]
            ]);
            return;
        }

        // شناسه‌های نامزد: همهٔ سایزهای عکس (بزرگ به کوچک) و اگر فایل بود، فایل
        $candidates = array();
        if (isset($msg['photo'])) {
            $photo = $msg['photo'];
            if (is_array($photo)) {
                $sizes = array();
                foreach ($photo as $k => $ph) {
                    if (is_array($ph) && !empty($ph['file_id'])) {
                        $sizes[] = array('id' => (string)$ph['file_id'], 'size' => (int)($ph['file_size'] ?? 0), 'k' => $k);
                    }
                }
                // اگر آرایه کلید متنی داشت (یک شیء تکی)، همان یک مورد کافی است
                usort($sizes, function ($a, $b) { return $b['size'] <=> $a['size']; });
                foreach ($sizes as $sz) if (!in_array($sz['id'], $candidates, true)) $candidates[] = $sz['id'];
            } elseif (is_string($photo) && $photo !== '') {
                $candidates[] = $photo;
            }
        }
        if (isset($msg['document']) && is_array($msg['document'])) {
            $doc = $msg['document'];
            $mime = isset($doc['mime_type']) ? (string)$doc['mime_type'] : '';
            if (($mime === '' || stripos($mime, 'image') !== false) && !empty($doc['file_id'])) {
                $dId = (string)$doc['file_id'];
                if (!in_array($dId, $candidates, true)) $candidates[] = $dId;
            }
        }
        $caption = isset($msg['caption']) ? trim(strip_tags((string)$msg['caption'])) : '';

        require_once __DIR__ . '/ReceiptService.php';
        ReceiptService::schema();

        // هر نامزد تا اولین موفقیت امتحان می‌شود؛ شناسهٔ موفق ذخیره می‌شود.
        $savedName = '';
        $saveErr = '';
        $fileId = '';
        $triedNotes = array();

        foreach ($candidates as $candId) {
            $res = ReceiptService::download($candId);
            if ($res['ok']) {
                $name = 'r' . (int)$order['id'] . '-' . substr(hash('sha256', $candId . microtime()), 0, 12) . '.' . $res['ext'];
                $target = ReceiptService::dir() . '/' . $name;
                if (@file_put_contents($target, $res['bin'], LOCK_EX) !== false) {
                    @chmod($target, 0644);
                    $savedName = $name;
                    $fileId = $candId;
                    break;
                }
                $saveErr = 'ذخیره روی دیسک ناموفق بود (دسترسی پوشهٔ storage/receipts)';
            } else {
                $saveErr = $res['error'];
                $triedNotes[] = substr($candId, 0, 6) . '…' . strlen($candId) . ':' . mb_substr($saveErr, 0, 40);
            }
        }

        if ($fileId === '' && $candidates) $fileId = $candidates[0];   // برای تلاش دوباره نگه می‌داریم
        if (!$candidates) $saveErr = 'شناسهٔ فایل در پیام نبود';
        if ($triedNotes) $saveErr .= ' [' . implode(' | ', $triedNotes) . ']';

        if ($savedName === '') {
            $this->logErr('receipt save order=' . $order['id'] . ' idLen=' . strlen($fileId) . ' err=' . $saveErr);
            // ثبت جزئیات برای عیب‌یابی: طول شناسه، سر و ته آن و پاسخ بله
            $this->logReceiptDebug((int)$order['id'], $fileId, $saveErr);
        } else {
            $this->logReceiptDebug((int)$order['id'], $fileId, 'OK name=' . $savedName);
        }

        $set = array('receipt_image = ?');
        $args = array($fileId);
        if (ReceiptService::hasCol('receipt_path')) { $set[] = 'receipt_path = ?'; $args[] = $savedName !== '' ? $savedName : null; }
        if (ReceiptService::hasCol('receipt_note')) { $set[] = 'receipt_note = ?'; $args[] = $caption !== '' ? mb_substr($caption, 0, 250) : null; }
        $args[] = (int)$order['id'];
        try {
            getDb()->prepare('UPDATE ng_orders SET ' . implode(', ', $set) . ' WHERE id = ?')->execute($args);
        } catch (Throwable $e) {
            $this->logErr('receipt save: ' . $e->getMessage());
        }
        logAction($u['id'], 'receipt_submitted', "order={$order['id']} local=" . ($savedName !== '' ? '1' : '0') . ($saveErr !== '' ? ' err=' . mb_substr($saveErr, 0, 80) : ''));

        $order['receipt_image'] = $fileId;
        $order['receipt_path'] = $savedName;

        if ($savedName === '') {
            $this->text($chatId, "⚠️ <b>رسید دریافت شد ولی ذخیره نشد.</b>\n\nلطفاً عکس را یک بار دیگر بفرستید.", $this->mainKeyboard());
            $this->notifyAdminsUnavailable($order, $u, $saveErr);
            return;
        }

        $text = "✅ <b>رسید دریافت شد!</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n\n"
            . "🧾 سفارش: <code>#{$order['id']}</code>\n"
            . "📦 حجم: {$order['traffic_gb']} گیگ\n"
            . "💰 مبلغ: " . $this->fmtToman($order['amount_toman']) . "\n\n"
            . "⏳ در صف بررسی قرار گرفت.\n"
            . "🔔 نتیجه همینجا اطلاع داده می‌شود.";

        $this->inline($chatId, $text, [
            [['text' => '📋 پیگیری', 'callback_data' => 'orders'], ['text' => '🏠 منو', 'callback_data' => 'menu']]
        ]);

        $this->notifyAdmins($order, $u);
    }

    /** از کاربر می‌خواهد برای سفارش مشخصی عکس رسید بفرستد */
    private function askReceiptFor($chatId, $userId, $orderId)
    {
        $u = $this->findUser($userId);
        if (!$u) { $this->text($chatId, '❌ اول /start را بزنید.', $this->mainKeyboard()); return; }

        $st = getDb()->prepare('SELECT * FROM ng_orders WHERE id = ? AND user_id = ? LIMIT 1');
        $st->execute(array($orderId, $u['id']));
        $o = $st->fetch();
        if (!$o) { $this->text($chatId, '❌ این سفارش پیدا نشد.', $this->mainKeyboard()); return; }
        if ($o['status'] !== 'pending') {
            $this->text($chatId, '✅ این سفارش قبلاً بررسی شده است.', $this->mainKeyboard());
            return;
        }

        // سفارش انتخابی را موقتاً به عنوان «در انتظار رسید» علامت می‌زنیم
        $this->setWaitingReceipt($userId, (int)$o['id']);

        $gb = rtrim(rtrim(number_format((float)$o['traffic_gb'], 2), '0'), '.');
        $text = "📎 <b>ارسال رسید برای سفارش #{$o['id']}</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n\n"
            . "📦 {$gb} گیگ • 💰 " . $this->fmtToman((int)$o['amount_toman']) . "\n"
            . "💳 کارت: <code>" . $this->cardNumber() . "</code>\n"
            . "👤 به نام: <b>" . htmlspecialchars($this->cardHolder()) . "</b>\n\n"
            . "حالا " . $this->tx('bot_receipt_prompt', '<b>عکس رسید</b> را همین‌جا بفرستید 📸');
        $this->inline($chatId, $text, array(
            array(array('text' => '❌ انصراف', 'callback_data' => 'orders'))
        ));
    }

    private function receiptWaitFile($baleId)
    {
        return __DIR__ . '/../logs/rcpt-' . preg_replace('/\D/', '', (string)$baleId) . '.txt';
    }
    private function setWaitingReceipt($baleId, $orderId)
    {
        $d = __DIR__ . '/../logs';
        if (!is_dir($d)) @mkdir($d, 0755, true);
        @file_put_contents($this->receiptWaitFile($baleId), (int)$orderId);
    }
    private function takeWaitingReceipt($baleId)
    {
        $f = $this->receiptWaitFile($baleId);
        if (!is_file($f)) return 0;
        $id = (int)trim((string)@file_get_contents($f));
        @unlink($f);
        return $id;
    }

    private function notifyAdmins($order, $u)
    {
        $adminIds = trim((string)getSetting('admin_bale_ids', ''));
        if ($adminIds === '') {
            $this->logErr('notifyAdmins: admin_bale_ids خالی است');
            return;
        }

        $orderId = (int)$order['id'];
        $userName = htmlspecialchars((string)($u['username'] ?? '') !== '' ? $u['username'] : 'کاربر');
        $gb = rtrim(rtrim(number_format((float)$order['traffic_gb'], 2), '0'), '.');
        $days = (int)($order['days'] ?? 30);

        $caption = "🔔 <b>سفارش جدید #{$orderId}</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n"
            . "👤 " . $userName . "\n"
            . "🆔 <code>" . htmlspecialchars((string)$u['bale_user_id']) . "</code>\n"
            . "🔑 <code>" . htmlspecialchars((string)$u['serial_key']) . "</code>\n"
            . "📦 {$gb} گیگ • {$days} روز\n"
            . "💰 <b>" . $this->fmtToman((int)$order['amount_toman']) . "</b>\n"
            . "🧾 " . htmlspecialchars((string)($order['type'] ?? 'buy')) . "\n"
            . "━━━━━━━━━━━━━━━━━━\n"
            . "📸 رسید بالا — تأیید می‌کنی؟";

        $buttons = [[
            ['text' => '✅ تأیید سفارش', 'callback_data' => 'ordok_' . $orderId],
            ['text' => '❌ رد', 'callback_data' => 'ordno_' . $orderId],
        ]];

        require_once __DIR__ . '/OrderService.php';
        $fileId = OrderService::receiptFileId($order['receipt_image'] ?? '');

        foreach (preg_split('/[,\s]+/', $adminIds) as $aid) {
            $aid = trim((string)$aid);
            if ($aid === '') continue;
            $ok = false;
            if ($fileId !== '') {
                $r = $this->sendPhoto($aid, $fileId, $caption, $buttons);
                $ok = is_array($r) && !empty($r['ok']);
            }
            if (!$ok) {
                $this->inline($aid, $caption, $buttons);
            }
        }
    }

    private function logReceiptDebug($orderId, $fileId, $note)
    {
        try {
            $dir = __DIR__ . '/../logs';
            if (!is_dir($dir)) @mkdir($dir, 0755, true);
            $id = (string)$fileId;
            $shape = strlen($id) . ' chars';
            if (preg_match('/^AgACAg/', $id)) $shape .= ' (photo)';
            if (strpbrk($id, " \t\n|") !== false) $shape .= ' HAS_WHITESPACE_OR_PIPE';
            $head = substr($id, 0, 10);
            $tail = substr($id, -6);
            @file_put_contents($dir . '/receipt.log',
                date('Y-m-d H:i:s') . " order={$orderId} {$shape} head={$head}… tail=…{$tail} | {$note}\n",
                FILE_APPEND);
        } catch (Throwable $e) {}
    }

    private function notifyAdminsUnavailable($order, $u, $reason)
    {
        $adminIds = trim((string)getSetting('admin_bale_ids', ''));
        if ($adminIds === '') return;
        $txt = "⚠️ <b>رسید سفارش #" . (int)$order['id'] . " ذخیره نشد</b>\n\n"
            . "👤 " . htmlspecialchars((string)($u['username'] ?? 'کاربر')) . "\n"
            . "📦 " . $order['traffic_gb'] . " گیگ • " . $this->fmtToman((int)$order['amount_toman']) . "\n"
            . "❗ " . htmlspecialchars(mb_substr((string)$reason, 0, 200)) . "\n\n"
            . "از کاربر خواسته شد عکس را دوباره بفرستد.";
        foreach (preg_split('/[,\s]+/', $adminIds) as $aid) {
            if (trim((string)$aid) !== '') $this->text(trim((string)$aid), $txt);
        }
    }

    /** درخواست ارسال دوبارهٔ رسید از کاربر (از پنل) */
    /**
     * اطلاع به مدیران دربارهٔ سفارش تازه از سایت (رسید روی سرور ذخیره شده است).
     * از سایت صدا زده می‌شود تا مدیر همان‌جا در بله تأیید کند.
     */
    /** ارسال یک متن ساده (بدون دکمه) به یک چت */
    private function sendText($chatId, $text)
    {
        return $this->call('sendMessage', array(
            'chat_id' => $chatId,
            'text' => $text,
            'parse_mode' => 'HTML',
            'disable_web_page_preview' => true,
        ));
    }

    /** ارسال یک متن ساده به همهٔ مدیران ثبت‌شده در پنل */
    public static function notifyAdminsText($text)
    {
        try {
            $ids = trim((string)getSetting('admin_bale_ids', ''));
            if ($ids === '') return false;
            $bot = new self();
            $ok = false;
            foreach (preg_split('/[,\s]+/', $ids) as $aid) {
                $aid = trim((string)$aid);
                if ($aid === '') continue;
                if ($bot->sendText($aid, $text) !== null) $ok = true;
            }
            return $ok;
        } catch (Throwable $e) {
            return false;
        }
    }

    /** ارسال پیام به یک کاربر بله (پاسخ پشتیبانی) */
    public static function sendToBaleUser($chatId, $text)
    {
        try {
            $chatId = trim((string)$chatId);
            if ($chatId === '') return false;
            $bot = new self();
            return $bot->sendText($chatId, $text) !== null;
        } catch (Throwable $e) {
            return false;
        }
    }

    public static function notifyAdminsSiteOrder($orderId, $source = 'site')
    {
        try {
            $order = null;
            try {
                require_once __DIR__ . '/OrderService.php';
                $order = OrderService::get((int)$orderId);
            } catch (Throwable $e) { return false; }
            if (!$order) return false;

            $adminIds = trim((string)getSetting('admin_bale_ids', ''));
            if ($adminIds === '') return false;

            $bot = new self();
            $gb = rtrim(rtrim(number_format((float)$order['traffic_gb'], 2), '0'), '.');
            $days = (int)($order['days'] ?? 30);
            $code = (string)($order['site_code'] ?? '');
            $uName = (string)($order['username'] ?? '');
            if ($uName === '') $uName = 'کاربر سایت';

            $from = $source === 'app' ? 'برنامه' : 'سایت';
            $txt = "🌐 <b>سفارش تازه از {$from} #" . (int)$orderId . "</b>\n"
                . "━━━━━━━━━━━━━━━━━━\n"
                . "👤 " . htmlspecialchars($uName) . "\n"
                . "🔑 <code>" . htmlspecialchars((string)$order['serial_key']) . "</code>\n"
                . ($code !== '' ? "🏷 کد پیگیری: <code>" . htmlspecialchars($code) . "</code>\n" : '')
                . "📦 {$gb} گیگ • {$days} روز\n"
                . "💰 <b>" . $bot->fmtToman((int)$order['amount_toman']) . "</b>\n"
                . "━━━━━━━━━━━━━━━━━━\n"
                . "📸 رسید در پنل (فروشگاه ← رسید) قابل مشاهده است.";

            $buttons = array(array(
                array('text' => '✅ تأیید سفارش', 'callback_data' => 'ordok_' . (int)$orderId),
                array('text' => '❌ رد', 'callback_data' => 'ordno_' . (int)$orderId),
            ));

            foreach (preg_split('/[,\s]+/', $adminIds) as $aid) {
                $aid = trim((string)$aid);
                if ($aid !== '') $bot->inline($aid, $txt, $buttons);
            }
            return true;
        } catch (Throwable $e) {
            return false;
        }
    }

    public static function requestReceiptAgain($baleUserId, $orderId)
    {
        try {
            $bot = new self();
            $txt = "📸 <b>درخواست رسید مجدد</b>\n\n"
                . "برای سفارش <code>#" . (int)$orderId . "</code> عکس رسید به‌دست ما نرسید.\n"
                . "لطفاً همین‌جا عکس رسید پرداخت را دوباره بفرستید.";
            $bot->inline((string)$baleUserId, $txt, [[['text' => '📋 سفارش‌های من', 'callback_data' => 'orders']]]);
            return true;
        } catch (Throwable $e) { return false; }
    }

    private function cancelOrder($chatId, $userId)
    {
        $u = $this->findUser($userId);
        if (!$u) return;
        getDb()->prepare("UPDATE ng_orders SET status='rejected', admin_note='لغو توسط کاربر' WHERE user_id=? AND status='pending'")
               ->execute([$u['id']]);
        $this->inline($chatId, "❌ سفارش‌های در انتظار لغو شدند.", [
            [['text' => '🛒 فروشگاه', 'callback_data' => 'shop'], ['text' => '🏠 منو', 'callback_data' => 'menu']]
        ]);
    }

    /** ستون site_code ممکن است در دیتابیس قدیمی نباشد */
    private function orderCode(array $o)
    {
        $c = trim((string)($o['site_code'] ?? ''));
        if ($c !== '') return $c;
        // همان روش قطعی سایت: ۸ کاراکتر از شناسهٔ سفارش
        return strtoupper(substr(hash('sha256', 'ng-site-order-' . (int)$o['id']), 0, 8));
    }

    private function cmdOrders($chatId, $userId)
    {
        $u = $this->findUser($userId);
        if (!$u) { $this->text($chatId, '❌ اول /start را بزنید.', $this->mainKeyboard()); return; }

        $limit = max(3, min(15, (int)getSetting('bot_orders_limit', '8')));
        $st = getDb()->prepare('SELECT * FROM ng_orders WHERE user_id = ? ORDER BY created_at DESC LIMIT ' . $limit);
        $st->execute([$u['id']]);
        $orders = $st->fetchAll();

        if (!$orders) {
            $this->inline($chatId, "📋 <b>سفارشی ندارید.</b>\n\nاز فروشگاه شروع کنید.", [
                [['text' => '🛒 فروشگاه', 'callback_data' => 'shop']]
            ]);
            return;
        }

        $text = "📋 <b>سفارش‌های شما</b>\n━━━━━━━━━━━━━━━━━━\n\n";
        $buttons = array();
        foreach ($orders as $o) {
            $status = (string)$o['status'];
            $icon = $status === 'pending' ? '⏳' : ($status === 'approved' ? '✅' : '❌');
            $lbl  = $status === 'pending' ? 'در انتظار' : ($status === 'approved' ? 'تأیید شده' : 'رد شده');
            $code = $this->orderCode($o);
            $gb = rtrim(rtrim(number_format((float)$o['traffic_gb'], 2), '0'), '.');
            $hasR = (!empty($o['receipt_image']) || !empty($o['receipt_path'])) ? ' 📸' : '';

            $text .= "{$icon} <b>سفارش #{$o['id']}</b>{$hasR}\n"
                . "   📦 {$gb} گیگ • 💰 " . $this->fmtToman((int)$o['amount_toman']) . "\n"
                . "   🏷 کد پیگیری: <code>{$code}</code>\n"
                . "   🔘 {$lbl} • 🕐 " . date('m/d H:i', strtotime($o['created_at'])) . "\n\n";

            if ($status === 'pending') {
                $buttons[] = array(array('text' => '📎 ارسال رسید #' . $o['id'], 'callback_data' => 'rcpt_' . $o['id']));
            }
        }

        $b = $this->btnLabels();
        $buttons[] = array(
            array('text' => $b['shop'], 'callback_data' => 'shop'),
            array('text' => '🔄 بروزرسانی', 'callback_data' => 'orders'),
        );
        $buttons[] = array(array('text' => '🏠 منوی اصلی', 'callback_data' => 'menu'));

        $text .= "━━━━━━━━━━━━━━━━━━\n"
            . "📌 کد پیگیری را برای پیگیری در سایت نگه دارید:\n"
            . $this->siteUrl();

        $this->inline($chatId, $text, $buttons);
    }

    private function cmdDownload($chatId)
    {
        $ver = getSetting('app_version', '1.3.0');
        $text = "⬇️ <b>دانلود NetGozar</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n\n"
            . "📦 نسخه: <b>v{$ver}</b>\n"
            . "💻 ویندوز ۱۰ و ۱۱ (۶۴ بیت)\n\n"
            . "✨ <b>امکانات</b>\n"
            . "• اتصال امن با هسته Xray\n"
            . "• مدیریت اشتراک + حجم و انقضا\n"
            . "• تست سرعت واقعی سرورها\n"
            . "• DNS امن و ضد نشت\n"
            . "• Kill Switch پیشرفته\n"
            . "• حالت گیمینگ 🎮\n"
            . "• نسخه پرتابل بدون نصب";

        $dl = trim((string)getSetting('app_download_url', ''));
        if ($dl === '' || !preg_match('#^https?://#i', $dl)) $dl = $this->siteUrl();

        $this->inline($chatId, $text, [
            [['text' => "⬇️ دانلود نسخه {$ver}", 'url' => $dl]],
            [['text' => '🌐 وب‌سایت', 'url' => $this->siteUrl()], ['text' => '🔑 سریال من', 'callback_data' => 'serial']],
            [['text' => '🏠 منوی اصلی', 'callback_data' => 'menu']]
        ]);
    }

    private function cmdSupport($chatId)
    {
        $site = $this->landingSupport();
        // چت مستقیم: آیدی/لینکی که مدیر از پنل ثبت کرده؛ اگر نبود، خود ربات در بله
        $chatLink = $site['chatLink'] !== '' ? $site['chatLink'] : '';
        $link = $chatLink !== '' ? $chatLink : $this->baleLink();
        $chatNumeric = ($chatLink === '' && preg_match('/^\d{4,20}$/', (string)$site['chat']));
        $em = trim((string)getSetting('support_email', ''));

        $hours = $this->tx('bot_support_hours', $site['hours'] !== '' ? $site['hours'] : '۹ صبح تا ۱۲ شب');

        $fallback = "برای دریافت پاسخ سریع، مشکل خود را همراه با <b>سریال</b> و <b>نسخهٔ برنامه</b> بنویسید.\n"
            . "اگر اتصال برقرار نمی‌شود، از داخل نرم‌افزار «کپی اطلاعات عیب‌یابی» را بزنید و همین‌جا بفرستید.";
        if ($site['lines']) $fallback = implode("\n", $site['lines']);

        $body = $this->noTelegram($this->tx('bot_support_text', $fallback));
        $note = $this->noTelegram($this->tx('bot_support_note', 'پاسخ‌گویی در ساعات کاری انجام می‌شود؛ خارج از آن، پیام شما در صف می‌ماند.'));

        $text = "💬 <b>پشتیبانی NetGozar</b>\n"
            . "━━━━━━━━━━━━━━━━━━\n\n"
            . "🕐 ساعات پاسخ‌گویی: <b>{$hours}</b>\n"
            . ($chatNumeric ? "🆔 آیدی پشتیبانی: <code>" . htmlspecialchars($site['chat']) . "</code>\n" : '')
            . ($em !== '' ? "📧 <code>{$em}</code>\n" : '')
            . "\n" . $body . "\n\n"
            . "<i>" . $note . "</i>";

        $rows = array();
        $rows[] = array(array('text' => $chatLink !== '' ? '💬 چت مستقیم با پشتیبانی' : '💬 پشتیبانی در بله', 'url' => $link));
        if ($em !== '') $rows[] = array(array('text' => '📧 ایمیل', 'url' => 'mailto:' . $em));
        $rows[] = array(array('text' => '✍️ نوشتن پیام به پشتیبانی', 'callback_data' => 'supmsg'));
        $b = $this->btnLabels();
        $rows[] = array(
            array('text' => $b['orders'], 'callback_data' => 'orders'),
            array('text' => $b['serial'], 'callback_data' => 'serial'),
        );
        $rows[] = array(array('text' => $b['help'], 'callback_data' => 'help'), array('text' => '🏠 منو', 'callback_data' => 'menu'));

        $this->inline($chatId, $text, $rows);
    }

    /* ==================== مدیریت دکمه‌های ربات از داخل بله ==================== */
    private function cmdAddButton($chatId, $userId, $text)
    {
        if (!$this->isAdminId($userId)) { $this->text($chatId, '⛔ این دستور فقط برای مدیر است.', $this->mainKeyboard()); return; }
        $arg = trim(mb_substr($text, 7));
        if ($arg === '') {
            $this->text($chatId, "➕ <b>افزودن دکمه</b>\n\n"
                . "قالب: <code>/addbtn برچسب | لینک</code>\n"
                . "یا متن پاسخ: <code>/addbtn برچسب | متن</code>\n\n"
                . "مثال:\n<code>/addbtn 🌐 سایت ما | https://netgozar.top</code>\n"
                . "<code>/addbtn 📜 قوانین | استفاده فقط برای کاربران دارای سریال مجاز است.</code>\n\n"
                . "حذف: <code>/delbtn برچسب</code>", $this->mainKeyboard());
            return;
        }
        $parts = preg_split('/\s*\|\s*/u', $arg, 2);
        $label = trim($parts[0]);
        $val = isset($parts[1]) ? trim($parts[1]) : '';
        if ($label === '' || $val === '') { $this->text($chatId, '❌ قالب درست نیست. از <code>|</code> بین برچسب و مقدار استفاده کنید.', $this->mainKeyboard()); return; }

        $list = $this->customButtons();
        $isUrl = (bool)preg_match('#^https?://#i', $val);
        $item = array('t' => mb_substr($label, 0, 40), 'u' => $isUrl ? $val : '', 'r' => $isUrl ? '' : $val);

        $replaced = false;
        foreach ($list as $i => $b) if ($b['t'] === $item['t']) { $list[$i] = $item; $replaced = true; break; }
        if (!$replaced) $list[] = $item;
        if (count($list) > 8) { $this->text($chatId, '⚠️ حداکثر ۸ دکمهٔ دلخواه می‌توانید داشته باشید.', $this->mainKeyboard()); return; }

        $this->saveCustomButtons($list);
        $this->text($chatId, ($replaced ? '♻️ دکمه به‌روز شد: ' : '✅ دکمه اضافه شد: ') . '<b>' . htmlspecialchars($item['t']) . '</b>', $this->mainKeyboard());
    }

    private function cmdDelButton($chatId, $userId, $text)
    {
        if (!$this->isAdminId($userId)) { $this->text($chatId, '⛔ این دستور فقط برای مدیر است.', $this->mainKeyboard()); return; }
        $label = trim(mb_substr($text, 7));
        if ($label === '') { $this->text($chatId, 'قالب: <code>/delbtn برچسب</code>', $this->mainKeyboard()); return; }
        $list = $this->customButtons();
        $out = array(); $removed = false;
        foreach ($list as $b) { if ($b['t'] === $label) { $removed = true; continue; } $out[] = $b; }
        if (!$removed) { $this->text($chatId, '❌ دکمه‌ای با این برچسب نیست. فهرست: /btns', $this->mainKeyboard()); return; }
        $this->saveCustomButtons($out);
        $this->text($chatId, '🗑 دکمه حذف شد: <b>' . htmlspecialchars($label) . '</b>', $this->mainKeyboard());
    }

    private function cmdListButtons($chatId, $userId)
    {
        if (!$this->isAdminId($userId)) { $this->text($chatId, '⛔ این دستور فقط برای مدیر است.', $this->mainKeyboard()); return; }
        $list = $this->customButtons();
        if (!$list) { $this->text($chatId, "دکمهٔ دلخواهی ثبت نشده.\nبا <code>/addbtn برچسب | لینک</code> اضافه کنید.", $this->mainKeyboard()); return; }
        $t = "🧩 <b>دکمه‌های دلخواه</b>\n━━━━━━━━━━━━━━━━━━\n\n";
        foreach ($list as $b) {
            $t .= '• <b>' . htmlspecialchars($b['t']) . '</b> — ' . ($b['u'] !== '' ? htmlspecialchars($b['u']) : 'متن پاسخ') . "\n";
        }
        $t .= "\nحذف: <code>/delbtn برچسب</code>";
        $this->text($chatId, $t, $this->mainKeyboard());
    }

    private function cmdHelp($chatId)
    {
        $custom = $this->noTelegram($this->tx('bot_help_text', ''));
        if ($custom !== '') {
            $text = "❓ <b>راهنمای NetGozar</b>\n"
                . "━━━━━━━━━━━━━━━━━━\n\n"
                . $custom . "\n\n"
                . "🌐 " . $this->siteUrl();
        } else {
            $b = $this->btnLabels();
            $text = "❓ <b>راهنمای NetGozar</b>\n"
                . "━━━━━━━━━━━━━━━━━━\n\n"
                . "<b>🚀 شروع در ۴ قدم</b>\n"
                . "1️⃣ نرم‌افزار را از سایت دانلود و نصب کنید\n"
                . "2️⃣ سریال خود را از دکمهٔ «" . $b['serial'] . "» کپی کنید\n"
                . "3️⃣ سریال را در نرم‌افزار وارد کنید\n"
                . "4️⃣ دکمهٔ اتصال را بزنید ✅\n\n"
                . "<b>💳 خرید حجم یا تمدید</b>\n"
                . "«" . $b['shop'] . "» ← انتخاب پلن ← کارت‌به‌کارت ← ارسال عکس رسید در همین ربات\n"
                . "کد پیگیری سفارش در «" . $b['orders'] . "» دیده می‌شود.\n\n"
                . "<b>📊 وضعیت و مصرف</b>\n"
                . "«" . $b['status'] . "» حجم باقی‌مانده و روزهای مانده را نشان می‌دهد.\n\n"
                . "<b>⌨️ دستورات</b>\n"
                . "/start منوی اصلی • /serial سریال • /status وضعیت\n"
                . "/shop فروشگاه • /orders سفارش‌ها • /download دانلود\n"
                . "/support پشتیبانی • /cancel لغو\n\n"
                . "🌐 " . $this->siteUrl();
        }

        $b = $this->btnLabels();
        $rows = array(
            array(array('text' => $b['serial'], 'callback_data' => 'serial'), array('text' => $b['shop'], 'callback_data' => 'shop')),
            array(array('text' => $b['status'], 'callback_data' => 'status'), array('text' => $b['support'], 'callback_data' => 'support')),
            array(array('text' => '🏠 منوی اصلی', 'callback_data' => 'menu')),
        );
        $this->inline($chatId, $text, $rows);
    }

    /**
     * پیش‌نمایش آنچه کاربر در ربات می‌بیند — برای بررسی هماهنگی با سایت از پنل.
     * هیچ پیامی به بله نمی‌فرستد.
     */
    public function preview()
    {
        $site = $this->landingSupport();
        $hours = $this->tx('bot_support_hours', $site['hours'] !== '' ? $site['hours'] : '۹ صبح تا ۱۲ شب');
        $body = $this->noTelegram($this->tx('bot_support_text', $site['lines'] ? implode("\n", $site['lines']) : '—'));
        $note = $this->noTelegram($this->tx('bot_support_note', 'پاسخ‌گویی در ساعات کاری انجام می‌شود؛ خارج از آن، پیام شما در صف می‌ماند.'));
        $chatLink = $site['chatLink'] !== '' ? $site['chatLink'] : $this->baleLink();
        $helpCustom = trim((string)getSetting('bot_help_text', '')) !== '';

        return array(
            'ok' => true,
            'labels' => $this->btnLabels(),
            'customButtons' => $this->customButtons(),
            'showDownload' => $this->showSection('bot_show_download'),
            'showSupport' => $this->showSection('bot_show_support'),
            'ordersLimit' => max(3, min(15, (int)getSetting('bot_orders_limit', '8'))),
            'support' => array(
                'hours' => $hours,
                'body' => $body,
                'note' => $note,
                'chat' => $site['chat'],
                'chatLink' => $chatLink,
                'buttonLabel' => $site['chatLink'] !== '' ? '💬 چت مستقیم با پشتیبانی' : '💬 پشتیبانی در بله',
            ),
            'helpCustom' => $helpCustom,
            'siteUrl' => $this->siteUrl(),
        );
    }

    /* ==================== ADMIN NOTIFY ==================== */
    public static function notifyOrderResult($baleUserId, $orderId, $status, $detail = '')
    {
        try {
            $bot = new self();
            if ($status === 'approved') {
                $text = "✅ <b>سفارش #{$orderId} تأیید شد!</b>\n"
                    . "━━━━━━━━━━━━━━━━━━\n\n"
                    . "{$detail}\n\n"
                    . "🎉 حالا می‌توانید متصل شوید.";
                $btns = [
                    [['text' => '📊 وضعیت جدید', 'callback_data' => 'status'], ['text' => '🔑 سریال', 'callback_data' => 'serial']],
                    [['text' => '🏠 منو', 'callback_data' => 'menu']]
                ];
            } else {
                $text = "❌ <b>سفارش #{$orderId} رد شد.</b>\n"
                    . "━━━━━━━━━━━━━━━━━━\n\n"
                    . "📝 دلیل: {$detail}\n\n"
                    . "در صورت سؤال با پشتیبانی تماس بگیرید.";
                $btns = [
                    [['text' => '🛒 تلاش مجدد', 'callback_data' => 'shop'], ['text' => '💬 پشتیبانی', 'callback_data' => 'support']]
                ];
            }
            $bot->inline((string)$baleUserId, $text, $btns);
        } catch (Throwable $e) {}
    }
}
