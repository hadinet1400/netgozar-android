<?php
// GET /routes/rules.php — دریافت قوانین عمومی
require_once __DIR__ . '/../config.php';

$stmt = getDb()->prepare('SELECT rules_json FROM ng_rules WHERE is_default = 1 LIMIT 1');
$stmt->execute();
$row = $stmt->fetch();

if (!$row) jsonResponse(['direct' => [], 'proxy' => [], 'block' => []]);
jsonResponse(json_decode($row['rules_json'], true) ?: ['direct' => [], 'proxy' => [], 'block' => []]);