<?php
// api/middleware/auth.php — احراز هویت ادمین
require_once __DIR__ . '/../config.php';

function adminLogin(string $username, string $password): ?array {
    $stmt = getDb()->prepare('SELECT * FROM ng_admins WHERE username = ?');
    $stmt->execute([$username]);
    $admin = $stmt->fetch();
    if (!$admin || !password_verify($password, $admin['password_hash'])) return null;
    unset($admin['password_hash']);
    return $admin;
}

function createToken(array $admin): string {
    $payload = base64_encode(json_encode([
        'sub' => $admin['id'],
        'usr' => $admin['username'],
        'exp' => time() + ADMIN_SESSION_LIFETIME,
        'iat' => time()
    ]));
    $sig = hash_hmac('sha256', $payload, JWT_SECRET);
    return $payload . '.' . $sig;
}

function verifyToken(string $token): ?array {
    $parts = explode('.', $token);
    if (count($parts) !== 2) return null;
    [$payload, $sig] = $parts;
    $expected = hash_hmac('sha256', $payload, JWT_SECRET);
    if (!hash_equals($expected, $sig)) return null;
    $data = json_decode(base64_decode($payload), true);
    if (!$data || ($data['exp'] ?? 0) < time()) return null;
    return $data;
}

function requireAdmin(): array {
    $header = $_SERVER['HTTP_AUTHORIZATION'] ?? '';
    $token = str_starts_with($header, 'Bearer ') ? substr($header, 7) : '';
    if (!$token) $token = $_GET['token'] ?? '';
    $data = verifyToken($token);
    if (!$data) jsonResponse(['error' => 'احراز هویت لازم است'], 401);
    return $data;
}