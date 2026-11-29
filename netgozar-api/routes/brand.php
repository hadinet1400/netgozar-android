<?php
error_reporting(E_ALL);
ini_set('display_errors', '0');
require_once __DIR__ . '/../config.php';

header('Content-Type: application/json; charset=utf-8');
header('Access-Control-Allow-Origin: *');
header('Cache-Control: no-store');

$keys = ['site_url','bot_username','support_telegram','support_email'];
$out = [
    'website'        => getSetting('site_url', 'https://netgozar.top'),
    'bot_username'   => getSetting('bot_username', 'netgozar_bot'),
    'support_telegram' => getSetting('support_telegram', ''),
    'support_email'  => getSetting('support_email', '')
];
$out['bot_link'] = 'https://ble.ir/' . ltrim($out['bot_username'], '@');
$out['telegram'] = $out['support_telegram'];
$out['email']    = $out['support_email'];

jsonResponse($out);