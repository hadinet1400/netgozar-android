<?php
/**
 * PanelService — لایهٔ اتصال به پنل‌های مدیریت سرور (مرزبان / 3x-ui)
 *
 * بدون این لایه، «یک گیگ رایگان» فقط یک عدد در دیتابیس بود و کاربر با همان
 * لینک مشترک تا بی‌نهایت مصرف می‌کرد. اینجا برای هر کاربر یک کلاینت واقعی
 * روی پنل ساخته می‌شود که سهمیه و انقضایش را خود پنل اعمال می‌کند.
 */
require_once __DIR__ . '/../config.php';

class PanelException extends Exception {}

abstract class PanelAdapter
{
    protected $srv;

    public function __construct(array $server) { $this->srv = $server; }

    /** اتصال و اعتبارسنجی اطلاعات پنل */
    abstract public function test(): array;

    /** ساخت کلاینت؛ خروجی: ['client_id'=>string,'links'=>string[],'sub_url'=>string] */
    abstract public function create(string $username, int $quotaBytes, int $expireTs): array;

    /** تغییر سهمیه/انقضا/فعال‌بودن */
    abstract public function update(string $clientId, ?int $quotaBytes, ?int $expireTs, ?bool $enable): void;

    abstract public function remove(string $clientId): void;

    /** مصرف واقعی؛ خروجی: ['used'=>int,'quota'=>int,'expire'=>int,'enabled'=>bool,'links'=>string[]] */
    abstract public function usage(string $clientId): array;

    /* ---------- ابزار مشترک ---------- */
    protected function base(): string
    {
        $u = trim((string)($this->srv['panel_url'] ?? ''));
        if ($u === '') throw new PanelException('آدرس پنل برای این سرور ثبت نشده است.');
        if (!preg_match('#^https?://#i', $u)) $u = 'http://' . $u;
        return rtrim($u, '/');
    }

    protected function http(string $method, string $url, $body = null, array $headers = []): array
    {
        if (!function_exists('curl_init')) throw new PanelException('cURL روی هاست فعال نیست.');
        $ch = curl_init($url);
        $h = array_merge(['Accept: application/json'], $headers);
        $opt = [
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_HEADER         => true,
            CURLOPT_TIMEOUT        => 25,
            CURLOPT_CONNECTTIMEOUT => 8,
            CURLOPT_SSL_VERIFYPEER => true,
            CURLOPT_SSL_VERIFYHOST => 2,
            CURLOPT_FOLLOWLOCATION => false,
            CURLOPT_CUSTOMREQUEST  => strtoupper($method),
        ];
        if ($body !== null) {
            if (is_array($body) || is_object($body)) $body = json_encode($body, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
            $opt[CURLOPT_POSTFIELDS] = $body;
        }
        $opt[CURLOPT_HTTPHEADER] = $h;
        curl_setopt_array($ch, $opt);
        $raw = curl_exec($ch);
        $err = curl_error($ch);
        $code = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
        $hsize = (int)curl_getinfo($ch, CURLINFO_HEADER_SIZE);
        curl_close($ch);

        if ($raw === false) throw new PanelException('ارتباط با پنل برقرار نشد: ' . $err);

        $head = substr($raw, 0, $hsize);
        $text = substr($raw, $hsize);
        $json = json_decode($text, true);
        return ['code' => $code, 'body' => $text, 'json' => is_array($json) ? $json : null, 'headers' => $head];
    }

    protected function cookieFrom(string $headers): string
    {
        $out = [];
        foreach (preg_split('/\r?\n/', $headers) as $line) {
            if (stripos($line, 'set-cookie:') === 0) {
                $c = trim(substr($line, 11));
                $out[] = trim(explode(';', $c)[0]);
            }
        }
        return implode('; ', $out);
    }

    protected function fail(array $res, string $what): void
    {
        $msg = $what . ' (HTTP ' . $res['code'] . ')';
        if (is_array($res['json'])) {
            foreach (['detail', 'msg', 'message', 'error'] as $k) {
                if (!empty($res['json'][$k]) && is_string($res['json'][$k])) { $msg .= ': ' . mb_substr($res['json'][$k], 0, 200); break; }
            }
        }
        throw new PanelException($msg);
    }
}

/* =======================================================================
 *  پنل استاتیک — رفتار قبلی: یک لینک مشترک برای همه (بدون سهمیهٔ واقعی)
 *  فقط برای سازگاری نگه داشته شده؛ برای تست رایگان مناسب نیست.
 * ======================================================================= */
class StaticPanel extends PanelAdapter
{
    public function test(): array { return ['ok' => true, 'message' => 'سرور استاتیک — سهمیه روی سرور اعمال نمی‌شود.']; }
    public function create(string $username, int $quotaBytes, int $expireTs): array
    {
        $link = trim((string)($this->srv['link'] ?? ''));
        if ($link === '') throw new PanelException('لینک سرور خالی است.');
        return ['client_id' => '', 'links' => [$link], 'sub_url' => ''];
    }
    public function update(string $clientId, ?int $quotaBytes, ?int $expireTs, ?bool $enable): void {}
    public function remove(string $clientId): void {}
    public function usage(string $clientId): array { return ['used' => 0, 'quota' => 0, 'expire' => 0, 'enabled' => true, 'links' => []]; }
}

/* =======================================================================
 *  مرزبان (Marzban / Marzneshin)
 * ======================================================================= */
class MarzbanPanel extends PanelAdapter
{
    private static $tokens = [];

    private function token(): string
    {
        $base = $this->base();
        $stored = trim((string)($this->srv['panel_token'] ?? ''));
        if ($stored !== '') return $stored;

        $key = $base . '|' . (string)($this->srv['panel_user'] ?? '');
        if (!empty(self::$tokens[$key])) return self::$tokens[$key];

        $user = trim((string)($this->srv['panel_user'] ?? ''));
        $pass = (string)($this->srv['panel_pass'] ?? '');
        if ($user === '' || $pass === '') throw new PanelException('نام کاربری/رمز پنل مرزبان ثبت نشده است.');

        $res = $this->http('POST', $base . '/api/admin/token',
            http_build_query(['username' => $user, 'password' => $pass, 'grant_type' => 'password']),
            ['Content-Type: application/x-www-form-urlencoded']);
        if ($res['code'] !== 200 || empty($res['json']['access_token'])) $this->fail($res, 'ورود به مرزبان ناموفق بود');
        self::$tokens[$key] = $res['json']['access_token'];
        return self::$tokens[$key];
    }

    private function auth(): array { return ['Authorization: Bearer ' . $this->token()]; }

    public function test(): array
    {
        try {
            $res = $this->http('GET', $this->base() . '/api/users?limit=1', null, $this->auth());
            if ($res['code'] === 200) return ['ok' => true, 'message' => 'اتصال به مرزبان برقرار است.'];
            $this->fail($res, 'تست مرزبان ناموفق بود');
        } catch (Throwable $e) {
            return ['ok' => false, 'message' => $e->getMessage()];
        }
        return ['ok' => false, 'message' => 'نامشخص'];
    }

    public function create(string $username, int $quotaBytes, int $expireTs): array
    {
        $inbound = trim((string)($this->srv['panel_inbound'] ?? ''));
        $flow = trim((string)($this->srv['panel_flow'] ?? ''));
        $body = [
            'username' => $username,
            'proxies' => ['vless' => ['flow' => $flow]],
            'expire' => $expireTs,
            'data_limit' => $quotaBytes,
            'data_limit_reset_strategy' => 'no_reset',
            'status' => 'active',
            'note' => 'NetGozar',
        ];
        if ($inbound !== '') $body['inbounds'] = ['vless' => [$inbound]];

        $res = $this->http('POST', $this->base() . '/api/user', $body,
            array_merge(['Content-Type: application/json'], $this->auth()));
        if ($res['code'] !== 200 && $res['code'] !== 201) $this->fail($res, 'ساخت کاربر در مرزبان ناموفق بود');

        $j = $res['json'] ?: [];
        $links = self::linksOf($j);
        if (!$links) throw new PanelException('مرزبان کاربر را ساخت ولی لینکی برنگرداند؛ inbound را بررسی کنید.');
        return [
            'client_id' => (string)($j['username'] ?? $username),
            'links'     => $links,
            'sub_url'   => (string)($j['subscription_url'] ?? ''),
        ];
    }

    public function update(string $clientId, ?int $quotaBytes, ?int $expireTs, ?bool $enable): void
    {
        $body = [];
        if ($quotaBytes !== null) $body['data_limit'] = $quotaBytes;
        if ($expireTs !== null) $body['expire'] = $expireTs;
        if ($enable !== null) $body['status'] = $enable ? 'active' : 'disabled';
        if (!$body) return;
        $res = $this->http('PUT', $this->base() . '/api/user/' . rawurlencode($clientId), $body,
            array_merge(['Content-Type: application/json'], $this->auth()));
        if ($res['code'] !== 200) $this->fail($res, 'ویرایش کاربر در مرزبان ناموفق بود');
    }

    public function remove(string $clientId): void
    {
        $res = $this->http('DELETE', $this->base() . '/api/user/' . rawurlencode($clientId), null, $this->auth());
        if ($res['code'] !== 200 && $res['code'] !== 404) $this->fail($res, 'حذف کاربر از مرزبان ناموفق بود');
    }

    public function usage(string $clientId): array
    {
        $res = $this->http('GET', $this->base() . '/api/user/' . rawurlencode($clientId), null, $this->auth());
        if ($res['code'] === 404) throw new PanelException('کاربر روی پنل پیدا نشد.');
        if ($res['code'] !== 200) $this->fail($res, 'دریافت وضعیت از مرزبان ناموفق بود');
        $j = $res['json'] ?: [];
        return [
            'used'    => (int)($j['used_traffic'] ?? 0),
            'quota'   => (int)($j['data_limit'] ?? 0),
            'expire'  => (int)($j['expire'] ?? 0),
            'enabled' => (($j['status'] ?? 'active') === 'active'),
            'links'   => self::linksOf($j),
        ];
    }

    private static function linksOf(array $j): array
    {
        $out = [];
        if (!empty($j['links']) && is_array($j['links'])) {
            foreach ($j['links'] as $l) if (is_string($l) && $l !== '') $out[] = $l;
        }
        if (!$out && !empty($j['subscription_url'])) $out[] = (string)$j['subscription_url'];
        return array_values(array_unique($out));
    }
}

/* =======================================================================
 *  3x-ui / x-ui
 * ======================================================================= */
class XuiPanel extends PanelAdapter
{
    private static $cookies = [];

    private function cookie(): string
    {
        $base = $this->base();
        if (!empty(self::$cookies[$base])) return self::$cookies[$base];

        $user = trim((string)($this->srv['panel_user'] ?? ''));
        $pass = (string)($this->srv['panel_pass'] ?? '');
        if ($user === '' || $pass === '') throw new PanelException('نام کاربری/رمز 3x-ui ثبت نشده است.');

        $res = $this->http('POST', $base . '/login',
            http_build_query(['username' => $user, 'password' => $pass]),
            ['Content-Type: application/x-www-form-urlencoded']);
        $ck = $this->cookieFrom($res['headers']);
        if ($ck === '' || (is_array($res['json']) && isset($res['json']['success']) && !$res['json']['success'])) {
            $this->fail($res, 'ورود به 3x-ui ناموفق بود');
        }
        self::$cookies[$base] = $ck;
        return $ck;
    }

    private function auth(): array { return ['Cookie: ' . $this->cookie()]; }

    public function test(): array
    {
        try {
            $res = $this->http('GET', $this->base() . '/panel/api/inbounds/list', null, $this->auth());
            if ($res['code'] === 200 && is_array($res['json'])) return ['ok' => true, 'message' => 'اتصال به 3x-ui برقرار است.'];
            $this->fail($res, 'تست 3x-ui ناموفق بود');
        } catch (Throwable $e) {
            return ['ok' => false, 'message' => $e->getMessage()];
        }
        return ['ok' => false, 'message' => 'نامشخص'];
    }

    public function create(string $username, int $quotaBytes, int $expireTs): array
    {
        $inboundId = (int)($this->srv['panel_inbound'] ?? 0);
        if ($inboundId <= 0) throw new PanelException('شناسهٔ inbound برای این سرور ثبت نشده است.');

        $uuid = self::uuid4();
        $subId = substr(bin2hex(random_bytes(8)), 0, 16);
        $client = [
            'id'         => $uuid,
            'flow'       => (string)($this->srv['panel_flow'] ?? ''),
            'email'      => $username,
            'limitIp'    => 0,
            'totalGB'    => $quotaBytes,
            'expiryTime' => $expireTs * 1000,
            'enable'     => true,
            'tgId'       => '',
            'subId'      => $subId,
            'reset'      => 0,
        ];
        $res = $this->http('POST', $this->base() . '/panel/api/inbounds/addClient',
            ['id' => $inboundId, 'settings' => json_encode(['clients' => [$client]], JSON_UNESCAPED_UNICODE)],
            array_merge(['Content-Type: application/json'], $this->auth()));
        if (empty($res['json']['success'])) $this->fail($res, 'ساخت کلاینت در 3x-ui ناموفق بود');

        $links = $this->buildLinks($inboundId, $uuid, $username);
        if (!$links) {
            // کلاینت ساخته شده ولی لینک قابل ساخت نیست؛ پاکش کن تا کلاینت یتیم نماند
            try { $this->remove($uuid . '|' . $username); } catch (Throwable $e) {}
            throw new PanelException('کلاینت ساخته شد ولی لینک از inbound ساخته نشد؛ شناسهٔ inbound و streamSettings را بررسی کنید.');
        }

        return [
            'client_id' => $uuid . '|' . $username,
            'links'     => $links,
            'sub_url'   => $this->base() . '/sub/' . $subId,
        ];
    }

    public function update(string $clientId, ?int $quotaBytes, ?int $expireTs, ?bool $enable): void
    {
        [$uuid, $email] = array_pad(explode('|', $clientId, 2), 2, '');
        $inboundId = (int)($this->srv['panel_inbound'] ?? 0);
        if ($uuid === '') throw new PanelException('شناسهٔ کلاینت نامعتبر است.');

        // وضعیت فعلی را از پنل بخوان تا فیلدهای دیگر حفظ شوند
        $cur = $this->rawClient($uuid, $email);
        if (!$cur) throw new PanelException('کلاینت روی پنل 3x-ui پیدا نشد؛ ابتدا همگام‌سازی کنید.');
        $client = [
            'id'         => $uuid,
            'flow'       => (string)($cur['flow'] ?? ($this->srv['panel_flow'] ?? '')),
            'email'      => $email,
            'limitIp'    => (int)($cur['limitIp'] ?? 0),
            'totalGB'    => $quotaBytes !== null ? $quotaBytes : (int)($cur['totalGB'] ?? 0),
            'expiryTime' => $expireTs !== null ? $expireTs * 1000 : (int)($cur['expiryTime'] ?? 0),
            'enable'     => $enable !== null ? $enable : (bool)($cur['enable'] ?? true),
            'tgId'       => (string)($cur['tgId'] ?? ''),
            'subId'      => (string)($cur['subId'] ?? ''),
            'reset'      => 0,
        ];
        $res = $this->http('POST', $this->base() . '/panel/api/inbounds/updateClient/' . rawurlencode($uuid),
            ['id' => $inboundId, 'settings' => json_encode(['clients' => [$client]], JSON_UNESCAPED_UNICODE)],
            array_merge(['Content-Type: application/json'], $this->auth()));
        if (empty($res['json']['success'])) $this->fail($res, 'ویرایش کلاینت در 3x-ui ناموفق بود');
    }

    public function remove(string $clientId): void
    {
        [$uuid] = explode('|', $clientId, 2);
        $inboundId = (int)($this->srv['panel_inbound'] ?? 0);
        $res = $this->http('POST', $this->base() . '/panel/api/inbounds/' . $inboundId . '/delClient/' . rawurlencode($uuid),
            null, array_merge(['Content-Type: application/json'], $this->auth()));
        if (isset($res['json']['success']) && !$res['json']['success']) $this->fail($res, 'حذف کلاینت از 3x-ui ناموفق بود');
    }

    public function usage(string $clientId): array
    {
        [$uuid, $email] = array_pad(explode('|', $clientId, 2), 2, '');
        $res = $this->http('GET', $this->base() . '/panel/api/inbounds/getClientTraffics/' . rawurlencode($email), null, $this->auth());
        if ($res['code'] !== 200) $this->fail($res, 'دریافت وضعیت از 3x-ui ناموفق بود');
        $j = $res['json']['obj'] ?? null;
        if (!is_array($j)) throw new PanelException('کاربر روی پنل 3x-ui پیدا نشد.');
        $used = (int)($j['up'] ?? 0) + (int)($j['down'] ?? 0);
        return [
            'used'    => $used,
            'quota'   => (int)($j['total'] ?? 0),
            'expire'  => (int)floor(((int)($j['expiryTime'] ?? 0)) / 1000),
            'enabled' => !empty($j['enable']),
            'links'   => [],
        ];
    }

    /* ---------- ساخت لینک از تنظیمات inbound ---------- */
    private function rawClient(string $uuid, string $email): array
    {
        $inboundId = (int)($this->srv['panel_inbound'] ?? 0);
        $res = $this->http('GET', $this->base() . '/panel/api/inbounds/get/' . $inboundId, null, $this->auth());
        if ($res['code'] !== 200) return [];
        $obj = $res['json']['obj'] ?? [];
        $settings = json_decode((string)($obj['settings'] ?? '{}'), true) ?: [];
        foreach ((array)($settings['clients'] ?? []) as $c) {
            if (($c['id'] ?? '') === $uuid || ($c['email'] ?? '') === $email) return (array)$c;
        }
        return [];
    }

    private function buildLinks(int $inboundId, string $uuid, string $email): array
    {
        $res = $this->http('GET', $this->base() . '/panel/api/inbounds/get/' . $inboundId, null, $this->auth());
        if ($res['code'] !== 200 || empty($res['json']['obj'])) return [];
        $ib = $res['json']['obj'];

        $host = trim((string)($this->srv['panel_host'] ?? ''));
        if ($host === '') $host = (string)parse_url($this->base(), PHP_URL_HOST);
        $port = (int)($ib['port'] ?? 0);
        $proto = strtolower((string)($ib['protocol'] ?? 'vless'));
        $remark = trim((string)($ib['remark'] ?? 'NetGozar'));
        $stream = json_decode((string)($ib['streamSettings'] ?? '{}'), true) ?: [];

        $net = strtolower((string)($stream['network'] ?? 'tcp'));
        $sec = strtolower((string)($stream['security'] ?? 'none'));
        $q = ['type' => $net, 'security' => $sec];
        $sni = $host;

        if ($sec === 'reality') {
            $r = $stream['realitySettings'] ?? [];
            $sni = (string)($r['serverNames'][0] ?? ($r['dest'] ?? $host));
            $q['pbk'] = (string)($r['settings']['publicKey'] ?? ($r['publicKey'] ?? ''));
            $q['fp']  = (string)($r['settings']['fingerprint'] ?? 'chrome');
            $q['sni'] = $sni;
            if (!empty($r['shortIds'][0])) $q['sid'] = (string)$r['shortIds'][0];
            if (!empty($r['settings']['spiderX'])) $q['spx'] = (string)$r['settings']['spiderX'];
        } elseif ($sec === 'tls') {
            $t = $stream['tlsSettings'] ?? [];
            $sni = (string)($t['serverName'] ?? $host);
            $q['sni'] = $sni;
            $q['fp'] = (string)($t['settings']['fingerprint'] ?? 'chrome');
            if (!empty($t['alpn'][0])) $q['alpn'] = (string)$t['alpn'][0];
        }

        if ($net === 'ws') {
            $w = $stream['wsSettings'] ?? [];
            $q['path'] = (string)($w['path'] ?? '/');
            if (!empty($w['headers']['Host'])) $q['host'] = (string)$w['headers']['Host'];
        } elseif ($net === 'grpc') {
            $g = $stream['grpcSettings'] ?? [];
            $q['serviceName'] = (string)($g['serviceName'] ?? '');
            $q['mode'] = (string)($g['multiMode'] ?? 'gun');
        } elseif ($net === 'tcp' && (($stream['tcpSettings']['header']['type'] ?? '') === 'http')) {
            $q['headerType'] = 'http';
            $q['path'] = (string)($stream['tcpSettings']['header']['request']['path'][0] ?? '/');
            $q['host'] = (string)($stream['tcpSettings']['header']['request']['headers']['Host'][0] ?? $host);
        } elseif ($net === 'httpupgrade' || $net === 'xhttp') {
            $x = $stream[$net . 'Settings'] ?? [];
            if (!empty($x['path'])) $q['path'] = (string)$x['path'];
            if (!empty($x['host'])) $q['host'] = (string)$x['host'];
        }

        $label = rawurlencode($remark . '-' . $email);
        $qs = http_build_query(array_filter($q, function ($v) { return $v !== '' && $v !== null; }), '', '&', PHP_QUERY_RFC3986);

        if ($proto === 'vless') {
            return ['vless://' . $uuid . '@' . $host . ':' . $port . '?' . $qs . '#' . $label];
        }
        if ($proto === 'trojan') {
            return ['trojan://' . $uuid . '@' . $host . ':' . $port . '?' . $qs . '#' . $label];
        }
        if ($proto === 'vmess') {
            $v = [
                'v' => '2', 'ps' => $remark . '-' . $email, 'add' => $host, 'port' => (string)$port,
                'id' => $uuid, 'aid' => '0', 'scy' => 'auto', 'net' => $net, 'type' => 'none',
                'host' => (string)($q['host'] ?? ''), 'path' => (string)($q['path'] ?? ''),
                'tls' => $sec === 'tls' ? 'tls' : '', 'sni' => $sni,
            ];
            return ['vmess://' . base64_encode(json_encode($v, JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE))];
        }
        return [];
    }

    private static function uuid4(): string
    {
        $b = random_bytes(16);
        $b[6] = chr((ord($b[6]) & 0x0f) | 0x40);
        $b[8] = chr((ord($b[8]) & 0x3f) | 0x80);
        return vsprintf('%s%s-%s-%s-%s-%s%s%s', str_split(bin2hex($b), 4));
    }
}

/* ======================================================================= */
class PanelService
{
    public static function make(array $server): PanelAdapter
    {
        $type = strtolower(trim((string)($server['panel_type'] ?? 'static')));
        if ($type === '' || $type === 'static') return new StaticPanel($server);
        if ($type === 'marzban' || $type === 'marzneshin') return new MarzbanPanel($server);
        if ($type === 'xui' || $type === 'x-ui' || $type === '3x-ui') return new XuiPanel($server);
        throw new PanelException('نوع پنل پشتیبانی نمی‌شود: ' . $type);
    }

    public static function isReal(array $server): bool
    {
        $t = strtolower(trim((string)($server['panel_type'] ?? 'static')));
        return $t === 'marzban' || $t === 'marzneshin' || $t === 'xui' || $t === 'x-ui' || $t === '3x-ui';
    }
}
