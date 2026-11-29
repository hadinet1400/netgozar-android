<?php
/**
 * NetGozar fast layer — require AFTER config.php.
 * Settings persistence is identity-based on key_name (no `id` dependency).
 */
error_reporting(E_ALL);
ini_set('display_errors', '0');

function fcDb(): PDO {
    static $db = null;
    if ($db === null) {
        $db = getDb();
        $db->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
        $db->setAttribute(PDO::ATTR_DEFAULT_FETCH_MODE, PDO::FETCH_ASSOC);
        if (defined('PDO::MYSQL_ATTR_USE_BUFFERED_QUERY')) {
            @ $db->setAttribute(PDO::MYSQL_ATTR_USE_BUFFERED_QUERY, true);
        }
    }
    return $db;
}

function fcBody(): array {
    static $b = null;
    if ($b !== null) return $b;
    $raw = file_get_contents('php://input');
    $j = $raw !== '' ? json_decode($raw, true) : null;
    $b = is_array($j) ? $j : (is_array($_POST) ? $_POST : []);
    return $b;
}

function fcNoStore(): void {
    if (headers_sent()) return;
    header('Content-Type: application/json; charset=utf-8');
    header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');
    header('Pragma: no-cache');
    header('Expires: 0');
    header('X-Content-Type-Options: nosniff');
    header('Vary: Authorization');
}

function fcJson($data, int $code = 200): void {
    fcNoStore();
    http_response_code($code);
    echo json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_INVALID_UTF8_SUBSTITUTE);
    exit;
}

function fcJsonPublic($data, int $ttl = 60): void {
    $json = json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_INVALID_UTF8_SUBSTITUTE);
    $etag = '"n' . md5($json) . '"';
    if (!headers_sent()) {
        header('Content-Type: application/json; charset=utf-8');
        header('Cache-Control: public, max-age=' . (int)$ttl . ', stale-while-revalidate=120');
        header('ETag: ' . $etag);
        header('Access-Control-Allow-Origin: *');
        header('X-Content-Type-Options: nosniff');
    }
    $inm = isset($_SERVER['HTTP_IF_NONE_MATCH']) ? trim($_SERVER['HTTP_IF_NONE_MATCH']) : '';
    if ($inm === $etag) { http_response_code(304); exit; }
    http_response_code(200);
    echo $json;
    exit;
}

/* ---------------- settings ---------------- */

function fcSettings(bool $fresh = false): array {
    static $cache = null;
    if ($cache !== null && !$fresh) return $cache;
    try {
        $rows = fcDb()->query('SELECT key_name, value FROM ng_settings')->fetchAll(PDO::FETCH_KEY_PAIR);
        $cache = is_array($rows) ? $rows : [];
    } catch (Throwable $e) { $cache = []; }
    return $cache;
}

function fcGet(string $key, string $default = ''): string {
    $all = fcSettings();
    return array_key_exists($key, $all) && $all[$key] !== null ? (string)$all[$key] : $default;
}

function fcGetInt(string $key, int $default = 0): int {
    $v = fcGet($key, (string)$default);
    return is_numeric($v) ? (int)$v : $default;
}

function fcGetFloat(string $key, float $default = 0.0): float {
    $v = fcGet($key, (string)$default);
    return is_numeric($v) ? (float)$v : $default;
}

function fcGetJson(string $key, $default) {
    $raw = fcGet($key, '');
    if ($raw === '') return $default;
    $d = json_decode($raw, true);
    return (is_array($d) || is_object($d)) ? $d : $default;
}

function fcNormValue($v): string {
    if (is_array($v) || is_object($v)) return json_encode($v, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    if (is_bool($v)) return $v ? '1' : '0';
    if ($v === null) return '';
    return (string)$v;
}

/** Removes extra rows for a key without needing an `id` column. */
function fcDedupeKey(PDO $db, string $key): int {
    $c = $db->prepare('SELECT COUNT(*) FROM ng_settings WHERE key_name = ?');
    $c->execute([$key]);
    $n = (int)$c->fetchColumn();
    if ($n <= 1) return 0;
    $limit = $n - 1;
    $d = $db->prepare('DELETE FROM ng_settings WHERE key_name = ? LIMIT ' . $limit);
    $d->execute([$key]);
    return $limit;
}

/** Duplicate-safe upsert keyed by key_name. Works with or without UNIQUE / id. */
function fcSave(array $pairs): array {
    $db = fcDb();
    $saved = []; $skipped = [];
    $cnt = $db->prepare('SELECT COUNT(*) FROM ng_settings WHERE key_name = ?');
    $upd = $db->prepare('UPDATE ng_settings SET value = ? WHERE key_name = ?');
    $ins = $db->prepare('INSERT INTO ng_settings (key_name, value) VALUES (?, ?)');

    $own = !$db->inTransaction();
    if ($own) $db->beginTransaction();
    try {
        foreach ($pairs as $k => $v) {
            $k = trim((string)$k);
            if ($k === '' || strlen($k) > 96) { $skipped[] = (string)$k; continue; }
            if (is_resource($v)) { $skipped[] = $k; continue; }
            $val = fcNormValue($v);
            if (strlen($val) > 1000000) { $skipped[] = $k; continue; }

            fcDedupeKey($db, $k);
            $cnt->execute([$k]);
            $exists = (int)$cnt->fetchColumn() > 0;
            if ($exists) $upd->execute([$val, $k]);
            else $ins->execute([$k, $val]);
            $saved[] = $k;
        }
        if ($own) $db->commit();
    } catch (Throwable $e) {
        if ($own && $db->inTransaction()) $db->rollBack();
        throw $e;
    }
    fcSettings(true);
    fcCacheFlush();
    return ['saved' => $saved, 'skipped' => $skipped];
}

/* ---------------- file cache ---------------- */

function fcCacheDir(): string {
    static $dir = null;
    if ($dir !== null) return $dir;
    $dir = __DIR__ . '/cache';
    if (!is_dir($dir)) @mkdir($dir, 0775, true);
    $ht = $dir . '/.htaccess';
    if (!is_file($ht)) @file_put_contents($ht, "Require all denied\nDeny from all\n");
    return $dir;
}

function fcCacheGet(string $key, int $ttl) {
    $f = fcCacheDir() . '/' . md5($key) . '.json';
    if (is_file($f) && (time() - (int)filemtime($f)) < $ttl) {
        $raw = @file_get_contents($f);
        if ($raw !== false) { $j = json_decode($raw, true); if (is_array($j)) return $j; }
    }
    return null;
}

function fcCacheSet(string $key, array $data): void {
    @file_put_contents(fcCacheDir() . '/' . md5($key) . '.json',
        json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES), LOCK_EX);
}

function fcCacheFlush(): void {
    foreach ((glob(fcCacheDir() . '/*.json') ?: []) as $f) @unlink($f);
}

/* ---------------- schema helpers ---------------- */

function fcTables(): array {
    static $t = null;
    if ($t !== null) return $t;
    $t = [];
    try {
        foreach (fcDb()->query('SHOW TABLES')->fetchAll(PDO::FETCH_NUM) as $r) $t[$r[0]] = true;
    } catch (Throwable $e) {}
    return $t;
}

function fcHasTable(string $name): bool { $t = fcTables(); return isset($t[$name]); }

function fcCols(string $table): array {
    static $c = [];
    if (isset($c[$table])) return $c[$table];
    $c[$table] = [];
    if (!fcHasTable($table)) return $c[$table];
    try {
        foreach (fcDb()->query('SHOW COLUMNS FROM `' . $table . '`')->fetchAll() as $r) {
            $c[$table][$r['Field']] = true;
        }
    } catch (Throwable $e) {}
    return $c[$table];
}

function fcHasCol(string $table, string $col): bool { $c = fcCols($table); return isset($c[$col]); }

function fcSettingsUnique(): bool {
    try {
        $st = fcDb()->query("SHOW INDEX FROM ng_settings WHERE Non_unique = 0 AND Column_name = 'key_name'");
        return (bool)$st->fetch();
    } catch (Throwable $e) { return false; }
}

function fcSettingsDupes(): int {
    try {
        $r = fcDb()->query('SELECT COUNT(*) c FROM (SELECT key_name FROM ng_settings GROUP BY key_name HAVING COUNT(*) > 1) x')->fetch();
        return (int)($r['c'] ?? 0);
    } catch (Throwable $e) { return 0; }
}

/** One-click repair from the panel. */
function fcOptimize(): array {
    $db = fcDb();
    $report = ['deduped' => 0, 'unique' => false, 'indexes' => [], 'cache' => false, 'idColumn' => false, 'errors' => []];

    if (!fcHasTable('ng_settings')) {
        $report['errors'][] = 'جدول ng_settings وجود ندارد.';
        return $report;
    }

    if (!fcHasCol('ng_settings', 'id')) {
        try {
            $db->exec('ALTER TABLE ng_settings ADD COLUMN id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT UNIQUE FIRST');
        } catch (Throwable $e) { /* optional — persistence works without it */ }
    }
    $report['idColumn'] = fcHasCol('ng_settings', 'id');

    try {
        $rows = $db->query('SELECT key_name, COUNT(*) c FROM ng_settings GROUP BY key_name HAVING COUNT(*) > 1')->fetchAll();
        foreach ($rows as $r) $report['deduped'] += fcDedupeKey($db, (string)$r['key_name']);
    } catch (Throwable $e) { $report['errors'][] = 'dedupe: ' . $e->getMessage(); }

    $plan = [
        ['ng_settings',        'uniq_key_name',    '`key_name`',               'UNIQUE'],
        ['ng_users',           'idx_status',       '`status`',                 'INDEX'],
        ['ng_users',           'idx_created',      '`created_at`',             'INDEX'],
        ['ng_users',           'idx_bale',         '`bale_user_id`',           'INDEX'],
        ['ng_users',           'idx_serial',       '`serial_key`',             'INDEX'],
        ['ng_servers',         'idx_enabled_sort', '`enabled`,`sort_order`',   'INDEX'],
        ['ng_user_servers',    'idx_server',       '`server_id`',              'INDEX'],
        ['ng_user_servers',    'idx_user',         '`user_id`',                'INDEX'],
        ['ng_orders',          'idx_status_time',  '`status`,`created_at`',    'INDEX'],
        ['ng_orders',          'idx_user',         '`user_id`',                'INDEX'],
        ['ng_plans',           'idx_enabled_sort', '`enabled`,`sort_order`',   'INDEX'],
        ['ng_logs',            'idx_created',      '`created_at`',             'INDEX'],
        ['ng_logs',            'idx_action',       '`action`',                 'INDEX'],
        ['ng_devices',         'idx_last_seen',    '`last_seen`',              'INDEX'],
        ['ng_devices',         'idx_version',      '`app_version`',            'INDEX'],
        ['ng_devices',         'idx_serial',       '`serial_key`',             'INDEX'],
        ['ng_devices',         'idx_first_seen',   '`first_seen`',             'INDEX'],
        ['ng_device_sessions', 'idx_install_time', '`install_id`,`created_at`','INDEX'],
    ];
    foreach ($plan as [$t, $n, $cols, $kind]) {
        if (!fcHasTable($t)) continue;
        try {
            $st = $db->prepare('SELECT COUNT(*) c FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = ? AND index_name = ?');
            $st->execute([$t, $n]);
            if ((int)$st->fetch()['c'] > 0) { $report['indexes'][] = "$t.$n (موجود)"; continue; }
            $db->exec("ALTER TABLE `$t` ADD $kind INDEX `$n` ($cols)");
            $report['indexes'][] = "$t.$n (ساخته شد)";
        } catch (Throwable $e) { $report['errors'][] = "$t.$n: " . $e->getMessage(); }
    }

    $defaults = [
        'bot_username' => 'netgozar_bot', 'bot_token' => '', 'site_url' => 'https://netgozar.top',
        'support_telegram' => '', 'support_email' => '', 'admin_bale_ids' => '',
        'app_version' => '1.4.0', 'app_download_url' => '', 'app_release_notes' => '',
        'free_serial_days' => '30', 'default_traffic_gb' => '1',
        'enforce_quota' => '1', 'usage_report_interval' => '120', 'maintenance_mode' => '0',
        'card_number' => '', 'card_holder' => '', 'price_per_gb' => '50000',
        'min_custom_gb' => '1', 'auto_approve_under' => '0',
        'app_brand' => '{}', 'app_about' => '{}', 'app_support' => '{}', 'app_payment' => '{}',
        'app_buy_steps' => '[]', 'app_plans_override' => '[]', 'app_sanction_sites' => '[]',
    ];
    $missing = [];
    $all = fcSettings(true);
    foreach ($defaults as $k => $v) if (!array_key_exists($k, $all)) $missing[$k] = $v;
    if ($missing) { try { fcSave($missing); } catch (Throwable $e) { $report['errors'][] = 'seed: ' . $e->getMessage(); } }

    $report['unique'] = fcSettingsUnique();
    fcCacheFlush();
    $report['cache'] = is_writable(fcCacheDir());
    fcSettings(true);
    return $report;
}

/* ---------------- misc ---------------- */

function fcIp(): string {
    foreach (['HTTP_CF_CONNECTING_IP', 'HTTP_X_FORWARDED_FOR', 'REMOTE_ADDR'] as $k) {
        if (!empty($_SERVER[$k])) return trim(explode(',', $_SERVER[$k])[0]);
    }
    return '';
}

function fcLog($userId, string $action, string $detail = ''): void {
    try { logAction($userId, $action, $detail); } catch (Throwable $e) {}
}

function fcCors(): void {
    if (headers_sent()) return;
    header('Access-Control-Allow-Origin: *');
    header('Access-Control-Allow-Headers: Content-Type, Authorization');
    header('Access-Control-Allow-Methods: GET, POST, OPTIONS');
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'OPTIONS') { http_response_code(204); exit; }
}

function fcInt($v, int $def = 0): int { return is_numeric($v) ? (int)$v : $def; }
function fcFloat($v, float $def = 0.0): float { return is_numeric($v) ? (float)$v : $def; }
function fcStr($a, string $k, string $def = ''): string { return isset($a[$k]) ? trim((string)$a[$k]) : $def; }