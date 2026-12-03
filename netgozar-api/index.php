<?php
/**
 * NetGozar API Router
 * https://netgozar.top/netgozar-api/
 */

// جلوگیری از هرگونه خروجی ناخواسته قبل از JSON
if (ob_get_level()) ob_end_clean();
ob_start();

// Error handler: همه خطاها → JSON
set_error_handler(function($severity, $message, $file, $line) {
    throw new ErrorException($message, 0, $severity, $file, $line);
});
set_exception_handler(function(Throwable $e) {
    @error_log('NG: ' . $e->getMessage() . ' @ ' . basename($e->getFile()) . ':' . $e->getLine());
    ob_end_clean();
    http_response_code(500);
    header('Content-Type: application/json; charset=utf-8');
    header('Access-Control-Allow-Origin: *');
    echo json_encode([
        'error' => 'خطای داخلی سرور'   // جزئیات فقط در لاگ سرور
    ], JSON_UNESCAPED_UNICODE);
    exit;
});

// CORS headers
header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS');
header('Access-Control-Allow-Headers: Content-Type, Authorization');

// OPTIONS preflight
if ($_SERVER['REQUEST_METHOD'] === 'OPTIONS') {
    http_response_code(204);
    exit;
}

// بارگذاری config
try {
    require_once __DIR__ . '/config.php';
} catch (Throwable $e) {
    ob_end_clean();
    http_response_code(500);
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode(['error' => 'Config load failed: ' . $e->getMessage()], JSON_UNESCAPED_UNICODE);
    exit;
}

// Parse path
$uri = parse_url($_SERVER['REQUEST_URI'], PHP_URL_PATH);
$basePath = '/netgozar-api';
// مسیر نصب را از محل خود index.php هم حساب کن تا روی دامنهٔ ریشه یا زیرپوشه کار کند
$autoBase = rtrim(str_replace('\\', '/', dirname($_SERVER['SCRIPT_NAME'] ?? '')), '/');
$path = $uri;
foreach (array_unique(array_filter([$autoBase, $basePath], function ($b) { return $b !== '' && $b !== '.'; })) as $b) {
    if (stripos($path, $b) === 0) { $path = substr($path, strlen($b)); break; }
}
$path = trim(explode('?', $path)[0], '/');

// پاک کردن بافر
ob_end_clean();

// Routing
try {
    if ($path === '' || $path === '/') {
        jsonResponse(['app' => APP_NAME, 'version' => API_VERSION, 'status' => 'ok', 'php' => phpversion()]);
    }
    elseif ($path === 'routes/serial.php' || str_starts_with($path, 'routes/serial')) {
        require __DIR__ . '/routes/serial.php';
    }
    elseif ($path === 'routes/subscription.php' || str_starts_with($path, 'routes/subscription')) {
        require __DIR__ . '/routes/subscription.php';
    }
    elseif ($path === 'routes/sub-link.php' || str_starts_with($path, 'routes/sub-link')) {
        require __DIR__ . '/routes/sub-link.php';
    }
    elseif ($path === 's.php' || $path === 's') {
        require __DIR__ . '/s.php';
    }
    elseif ($path === 'routes/usage.php' || str_starts_with($path, 'routes/usage')) {
        require __DIR__ . '/routes/usage.php';
    }
    elseif ($path === 'routes/panel-sync.php' || str_starts_with($path, 'routes/panel-sync')) {
        require __DIR__ . '/routes/panel-sync.php';
    }
    elseif ($path === 'routes/app-order.php' || str_starts_with($path, 'routes/app-order')) {
        require __DIR__ . '/routes/app-order.php';
    }
    elseif ($path === 'routes/notices.php' || str_starts_with($path, 'routes/notices')) {
        require __DIR__ . '/routes/notices.php';
    }
    elseif ($path === 'routes/site.php' || str_starts_with($path, 'routes/site.php')) {
        require __DIR__ . '/routes/site.php';
    }
    elseif ($path === 'routes/admin.php' || str_starts_with($path, 'routes/admin')) {
        require __DIR__ . '/routes/admin.php';
    }
    elseif ($path === 'routes/bale-bot.php' || str_starts_with($path, 'routes/bale-bot')) {
        require __DIR__ . '/routes/bale-bot.php';
    }
    elseif (preg_match('#^(routes/)?(core|devices|app-config|brand)\.php$#', $path, $m)) {
        require __DIR__ . '/routes/' . $m[2] . '.php';
    }
    elseif (str_starts_with($path, 'panel')) {
        $panelFile = $path === 'panel' || $path === 'panel/'
            ? __DIR__ . '/panel/index.html'
            : __DIR__ . '/' . $path;
        
        if (file_exists($panelFile) && is_file($panelFile)) {
            $ext = strtolower(pathinfo($panelFile, PATHINFO_EXTENSION));
            if ($ext === 'php') { require $panelFile; exit; }   // اسکریپت باید اجرا شود، نه متن خام
            $mimeTypes = [
                'html' => 'text/html', 'css' => 'text/css', 'js' => 'application/javascript',
                'json' => 'application/json', 'png' => 'image/png', 'svg' => 'image/svg+xml',
                'ico' => 'image/x-icon'
            ];
            header('Content-Type: ' . ($mimeTypes[$ext] ?? 'application/octet-stream'));
            readfile($panelFile);
            exit;
        }
        // SPA fallback
        header('Content-Type: text/html; charset=utf-8');
        readfile(__DIR__ . '/panel/index.html');
        exit;
    }
    else {
        jsonResponse(['error' => 'Route not found: ' . $path, 'available' => [
            '/', 'routes/serial.php', 'routes/subscription.php', 'routes/rules.php',
            'routes/admin.php', 'routes/bale-bot.php', 'panel/'
        ]], 404);
    }
} catch (PDOException $e) {
    jsonResponse(['error' => 'Database error: ' . $e->getMessage(), 'code' => $e->getCode()], 500);
} catch (Throwable $e) {
    jsonResponse(['error' => $e->getMessage(), 'file' => basename($e->getFile()), 'line' => $e->getLine()], 500);
}