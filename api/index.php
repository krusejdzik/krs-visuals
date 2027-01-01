<?php
/**
 * KRS Visuals: what players with the mod wear, so that others with the mod can see it.
 * Needs PHP 8.1+ with PDO. Settings: config.php (see config.example.php). Setup: README.md.
 *
 * Nobody's nick is here: an entry is found by a hash of the game server and the player's UUID, and disappears about a minute after the last word from its owner.
 * This page only passes looks on. Whether a look really comes from the owner of the account is checked by the game of the one who
 * watches, with Mojang's signature, so even somebody who took over this page could not dress another player.
 */
declare(strict_types=1);

const LIVES = 60;            // seconds an entry lives without being confirmed
const MOST_ASKED = 80;
const MOST_BODY = 32000;
const MOST_LOOK = 6000;
const MOST_ANSWER = 600000;
const PER_MINUTE = 240;      // requests of one address
const MOST_OF_ADDRESS = 12;  // entries of one address at once
const MOST_OF_PLAYER = 4;    // entries under one name; the watching game takes the true one
const OF_ONE = 2;            // of these from one address, so that nobody alone can take all the places of another player
const MOST_ENTRIES = 20000;
const PACE = 25;             // about so many requests in a second in all, however many players there are (up to 750; then every 30 seconds each)
const EFFECTS = ['wings', 'hat', 'halo', 'aura', 'cape', 'pet', 'trail', 'jump', 'sword', 'ride', 'emote', 'fatality'];

ini_set('display_errors', '0');
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');
header('X-Content-Type-Options: nosniff');
header('Strict-Transport-Security: max-age=31536000');
header("Content-Security-Policy: default-src 'none'; frame-ancestors 'none'");

function answer(int $code, array $what): never {
    http_response_code($code);
    echo json_encode($what, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function isId(mixed $s): bool { return is_string($s) && preg_match('/^[0-9a-f]{32}$/D', $s) === 1; }

/** Only settings of effects: short names with a number, a switch, a short word or a colour. Anything else is refused. */
function isLook(mixed $look): bool {
    if (!is_array($look)) return false;
    foreach ($look as $effect => $settings) {
        if (!in_array($effect, EFFECTS, true) || !is_array($settings) || count($settings) > 24) return false;
        foreach ($settings as $name => $v) {
            if (preg_match('/^[A-Za-z ]{1,32}$/D', (string) $name) !== 1) return false;
            if (is_array($v)) {
                if (!$v) return false;
                foreach ($v as $k => $part) {
                    $good = in_array($k, ['argb', 'second'], true) ? is_string($part) && preg_match('/^[0-9a-f]{1,8}$/D', $part) === 1
                        : in_array($k, ['rainbow', 'gradient'], true) && is_bool($part);
                    if (!$good) return false;
                }
            } elseif (!is_bool($v) && !is_int($v) && !(is_float($v) && is_finite($v)) && !(is_string($v) && preg_match('/^[A-Za-z0-9 \'-]{1,40}$/D', $v) === 1)) return false;
        }
    }
    return true;
}

/** A signature: when the key ends, the key, Mojang's signature under it, when it was signed, and the player's signature. */
function isProof(mixed $p): bool {
    if ($p === null) return true;
    if (!is_array($p) || !array_is_list($p) || count($p) !== 5 || !is_int($p[0]) || !is_int($p[3])) return false;
    foreach ([1, 2, 4] as $i) if (!is_string($p[$i]) || preg_match('/^[A-Za-z0-9+\/=]{40,1000}$/D', $p[$i]) !== 1) return false;
    return true;
}

require_once __DIR__ . '/storage.php';

function tables(PDO $db): void {
    $db->exec('CREATE TABLE IF NOT EXISTS krs_worn (id_a CHAR(32) NOT NULL, id_b CHAR(32) NOT NULL, owner CHAR(64) NOT NULL, who CHAR(32) NOT NULL, ver CHAR(12) NOT NULL, look TEXT NOT NULL, proof TEXT NOT NULL, since BIGINT NOT NULL, seen INTEGER NOT NULL, PRIMARY KEY (id_a, owner))');
    $db->exec('CREATE TABLE IF NOT EXISTS krs_calls (who CHAR(32) NOT NULL, minute INTEGER NOT NULL, n INTEGER NOT NULL, PRIMARY KEY (who, minute))');
    foreach (['CREATE INDEX krs_worn_b ON krs_worn (id_b)', 'CREATE INDEX krs_worn_seen ON krs_worn (seen)', 'CREATE INDEX krs_worn_who ON krs_worn (who)'] as $sql)
        try { $db->exec($sql); } catch (PDOException) { /* it is there already */ }
}

/** The address is never stored, only a hash with the secret of this page that changes every day. One home has a whole /64 of IPv6. */
function caller(string $secret): string {
    $ip = $_SERVER['REMOTE_ADDR'] ?? '';
    $raw = @inet_pton($ip);
    if ($raw !== false && strlen($raw) === 16) $ip = bin2hex(substr($raw, 0, 8));
    return substr(hash_hmac('sha256', gmdate('Y-m-d') . $ip, $secret), 0, 32);
}

function tooMany(PDO $db, string $who): bool {
    $minute = intdiv(time(), 60);
    $up = $db->prepare('UPDATE krs_calls SET n = n + 1 WHERE who = ? AND minute = ?');
    $up->execute([$who, $minute]);
    if ($up->rowCount() === 0) {
        try {
            $db->prepare('INSERT INTO krs_calls (who, minute, n) VALUES (?, ?, 1)')->execute([$who, $minute]);
            return false;
        } catch (PDOException $error) {
            $up->execute([$who, $minute]);
            if ($up->rowCount() === 0) throw $error;
        }
    }
    return number($db, 'SELECT n FROM krs_calls WHERE who = ? AND minute = ?', [$who, $minute]) > PER_MINUTE;
}

function number(PDO $db, string $sql, array $with): int {
    $q = $db->prepare($sql);
    $q->execute($with);
    return (int) $q->fetchColumn();
}

/** Writes down what the player wears; everybody changes only their own entry. False when there is no room for a new one. */
function wear(PDO $db, array $me, string $who, int $now): bool {
    $text = $me['text'] ?? null;
    $proof = $me['proof'] ?? null;
    if (!is_string($text) || strlen($text) > MOST_LOOK || !str_starts_with(ltrim($text), '{') || !isLook(json_decode($text, true, 5)) || !isProof($proof)) answer(400, ['error' => 'look']);
    $signed = json_encode($proof, JSON_UNESCAPED_SLASHES);
    [$a, $b] = $me['id'];
    $owner = hash('sha256', $me['key']);
    $ver = substr(hash('sha256', $text . $signed), 0, 12);
    $change = function () use ($db, $a, $b, $owner, $who, $ver, $text, $signed, $now): void {
        $db->prepare('UPDATE krs_worn SET id_b = ?, who = ?, ver = ?, look = ?, proof = ?, seen = ? WHERE id_a = ? AND owner = ?')->execute([$b, $who, $ver, $text, $signed, $now, $a, $owner]);
    };
    if (number($db, 'SELECT COUNT(*) FROM krs_worn WHERE id_a = ? AND owner = ?', [$a, $owner]) > 0) { $change(); return true; }
    $old = $now - LIVES;
    if (number($db, 'SELECT COUNT(*) FROM krs_worn WHERE who = ? AND seen >= ?', [$who, $old]) >= MOST_OF_ADDRESS) return false;
    if (number($db, 'SELECT COUNT(*) FROM krs_worn WHERE (id_a = ? OR id_b = ?) AND seen >= ?', [$a, $b, $old]) >= MOST_OF_PLAYER) return false;
    if (number($db, 'SELECT COUNT(*) FROM krs_worn WHERE (id_a = ? OR id_b = ?) AND who = ? AND seen >= ?', [$a, $b, $who, $old]) >= OF_ONE) return false;
    if (number($db, 'SELECT COUNT(*) FROM krs_worn', []) >= MOST_ENTRIES) { tidy($db, $now); return false; }
    try { $db->prepare('INSERT INTO krs_worn (id_a, id_b, owner, who, ver, look, proof, since, seen) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)')->execute([$a, $b, $owner, $who, $ver, $text, $signed, (int) (microtime(true) * 1000), $now]); }
    catch (PDOException $error) {
        // Only a concurrent insert for this same owner can be treated as an update.
        if (number($db, 'SELECT COUNT(*) FROM krs_worn WHERE id_a = ? AND owner = ?', [$a, $owner]) === 0) throw $error;
        $change();
    }
    return true;
}

/** For every question: null (nobody like that), 1 (the same as the asker knows), 0 (ask again, this answer is full) or up to four looks, the oldest first. */
function looks(PDO $db, array $ask, int $now): array {
    if (!$ask) return [];
    $a = array_column($ask, 0);
    $b = array_column($ask, 1);
    $marks = implode(',', array_fill(0, count($ask), '?'));
    $q = $db->prepare("SELECT id_a, id_b, ver, look, proof FROM krs_worn WHERE seen >= ? AND (id_a IN ($marks) OR id_b IN ($marks)) ORDER BY since, owner");
    $q->execute([$now - LIVES, ...$a, ...$b]);
    $byA = $byB = [];
    foreach ($q as $row) { $byA[$row['id_a']][] = $row; $byB[$row['id_b']][] = $row; }
    // Reserve room for the envelope, empty results and separators. Count escaped strings on the wire.
    $size = 128 + 6 * count($ask);
    return array_map(function (array $one) use ($byA, $byB, &$size) {
        $found = $byA[$one[0]] ?? [];
        foreach ($byB[$one[1]] ?? [] as $row) if ($row['id_a'] !== $one[0]) $found[] = $row;
        if (!$found) return null;
        foreach ($found as $row) if ($row['ver'] === $one[2]) return 1;
        $out = [];
        foreach (array_slice($found, 0, MOST_OF_PLAYER) as $row) {
            $out[] = ['id' => [$row['id_a'], $row['id_b']], 'ver' => $row['ver'], 'text' => $row['look'], 'proof' => json_decode($row['proof'])];
        }
        $length = strlen(json_encode($out, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_THROW_ON_ERROR));
        if ($size + $length > MOST_ANSWER) return 0;
        $size += $length;
        return $out;
    }, $ask);
}

function tidy(PDO $db, int $now): void {
    $db->prepare('DELETE FROM krs_worn WHERE seen < ?')->execute([$now - LIVES]);
    $db->prepare('DELETE FROM krs_calls WHERE minute < ?')->execute([intdiv($now, 60) - 2]);
}

$path = parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH) ?: '/';
if ($path === '/v1/performance') {
    // Separate from account effects and their address-based limiter, including error handling.
    try {
        require_once __DIR__ . '/metrics.php';
        receivePerformance();
    } catch (Throwable) {
        answer(503, ['error' => 'unavailable']);
    }
}
if ($path === '/' && $_SERVER['REQUEST_METHOD'] === 'GET') answer(200, ['name' => 'KRS Visuals', 'v' => 2]);
if (!in_array($path, ['/v2/sync', '/v2/leave'], true)) answer(404, ['error' => 'path']);
if ($_SERVER['REQUEST_METHOD'] !== 'POST') answer(405, ['error' => 'method']);
// other websites cannot send this without asking first, so nobody's browser can be used against the page
$media = trim(explode(';', $_SERVER['CONTENT_TYPE'] ?? '', 2)[0]);
if (strcasecmp($media, 'application/json') !== 0) answer(415, ['error' => 'type']);
if (isset($_SERVER['CONTENT_LENGTH']) && (int) $_SERVER['CONTENT_LENGTH'] > MOST_BODY) answer(413, ['error' => 'size']);

$body = file_get_contents('php://input', false, null, 0, MOST_BODY + 1);
if ($body === false || strlen($body) > MOST_BODY) answer(413, ['error' => 'size']);
$in = json_decode($body, true, 6);
if (!is_array($in) || ($in['v'] ?? null) !== 2) answer(400, ['error' => 'json']);

$me = $in['me'] ?? null;
if ($me !== null && !(is_array($me) && is_array($me['id'] ?? null) && array_is_list($me['id']) && count($me['id']) === 2 && isId($me['id'][0]) && isId($me['id'][1]) && isId($me['key'] ?? null)))
    answer(400, ['error' => 'me']);
$ask = $in['ask'] ?? [];
if (!is_array($ask) || !array_is_list($ask) || count($ask) > MOST_ASKED) answer(400, ['error' => 'ask']);
foreach ($ask as $one)
    if (!is_array($one) || !array_is_list($one) || count($one) !== 3 || !isId($one[0]) || !isId($one[1]) || !is_string($one[2]) || ($one[2] !== '' && preg_match('/^[0-9a-f]{12}$/D', $one[2]) !== 1)) answer(400, ['error' => 'ask']);

try {
    $config = require __DIR__ . '/config.php';
    if (!is_string($config['secret'] ?? null) || strlen($config['secret']) < 32)
        throw new RuntimeException('Set a private random secret of at least 32 bytes in config.php');
    $db = db($config);
    $who = caller($config['secret']);
    try { $many = tooMany($db, $who); }
    catch (PDOException) { tables($db); $many = tooMany($db, $who); } // the first request ever
    if ($many) { header('Retry-After: 60'); answer(429, ['error' => 'slow down']); }
    $now = time();
    if ($path === '/v2/leave') {
        if ($me === null) answer(400, ['error' => 'me']);
        $db->prepare('DELETE FROM krs_worn WHERE id_a = ? AND owner = ?')->execute([$me['id'][0], hash('sha256', $me['key'])]);
        answer(200, ['ok' => true]);
    }
    $mine = $me === null ? null : (wear($db, $me, $who, $now) ? 'ok' : 'full');
    if (random_int(1, 100) === 1) tidy($db, $now);
    $looks = looks($db, $ask, $now);
    // somebody with the mod is around: ask often, so that emotes come in time. The more players there are, the slower everybody asks, so the hosting has the same work.
    $company = count(array_filter($looks, fn($l) => $l !== null)) > 0;
    $crowd = intdiv(number($db, 'SELECT COUNT(*) FROM krs_worn WHERE seen >= ?', [$now - LIVES]), PACE);
    $next = min(30, max($company ? (int) ($config['near'] ?? 2) : (int) ($config['every'] ?? 10), $crowd));
    answer(200, ['next' => $next, 'mine' => $mine, 'looks' => $looks]);
} catch (Throwable $e) {
    error_log('KRS api: ' . $e->getMessage()); // details stay in the log of the server
    answer(500, ['error' => 'server']);
}
