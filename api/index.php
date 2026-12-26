<?php
/**
 * KRS Visuals: what players with the mod wear, so that others with the mod can see it.
 * Needs PHP 8.0+ with PDO. Settings: config.php (see config.example.php). Setup: README.md.
 *
 * Nobody's nick is here: an entry is found by a hash of the game server and the player's UUID, and disappears about a minute after the last word from its owner.
 */
declare(strict_types=1);

const LIVES = 60;         // seconds an entry lives without being confirmed
const MOST_ASKED = 80;
const MOST_BODY = 24000;
const MOST_LOOK = 2500;
const PER_MINUTE = 90;    // requests of one address

header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');
header('X-Content-Type-Options: nosniff');

function answer(int $code, array $what): never {
    http_response_code($code);
    echo json_encode($what, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function isId(mixed $s): bool { return is_string($s) && preg_match('/^[0-9a-f]{32}$/D', $s) === 1; }

/** Only settings of effects: short names with a number, a switch, a short word or a colour. Anything else is refused. */
function cleanLook(mixed $look): ?array {
    if (!is_array($look)) return null;
    $out = [];
    foreach ($look as $effect => $settings) {
        if (!in_array($effect, ['wings', 'hat', 'fatality'], true) || !is_array($settings) || count($settings) > 24) return null;
        $clean = [];
        foreach ($settings as $name => $v) {
            if (preg_match('/^[A-Za-z ]{1,32}$/D', (string) $name) !== 1) return null;
            if (is_array($v)) {
                foreach ($v as $k => $part) {
                    $good = in_array($k, ['argb', 'second'], true) ? is_string($part) && preg_match('/^[0-9a-f]{1,8}$/D', $part) === 1
                        : in_array($k, ['rainbow', 'gradient'], true) && is_bool($part);
                    if (!$good) return null;
                }
                if (!$v) return null;
            } elseif (!is_bool($v) && !is_int($v) && !(is_float($v) && is_finite($v)) && !(is_string($v) && preg_match('/^[A-Za-z0-9 \'-]{1,40}$/D', $v) === 1)) return null;
            $clean[$name] = $v;
        }
        $out[$effect] = (object) $clean;
    }
    return $out;
}

function db(array $config): PDO {
    $db = new PDO($config['dsn'], $config['user'] ?? null, $config['password'] ?? null,
        [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION, PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC, PDO::ATTR_EMULATE_PREPARES => false]);
    if ($db->getAttribute(PDO::ATTR_DRIVER_NAME) === 'sqlite') $db->exec('PRAGMA journal_mode=WAL; PRAGMA busy_timeout=3000');
    return $db;
}

function tables(PDO $db): void {
    $db->exec('CREATE TABLE IF NOT EXISTS krs_looks (id_a CHAR(32) NOT NULL PRIMARY KEY, id_b CHAR(32) NOT NULL, owner CHAR(64) NOT NULL, ver CHAR(12) NOT NULL, look TEXT NOT NULL, seen INTEGER NOT NULL)');
    $db->exec('CREATE TABLE IF NOT EXISTS krs_hits (who CHAR(32) NOT NULL, minute INTEGER NOT NULL, n INTEGER NOT NULL, PRIMARY KEY (who, minute))');
    foreach (['CREATE INDEX krs_looks_b ON krs_looks (id_b)', 'CREATE INDEX krs_looks_seen ON krs_looks (seen)'] as $sql)
        try { $db->exec($sql); } catch (PDOException) { /* it is there already */ }
}

/** Counts requests of one address in this minute. The address itself is never stored, only a hash with the secret of this page. */
function tooMany(PDO $db, string $secret): bool {
    $minute = intdiv(time(), 60);
    $who = substr(hash_hmac('sha256', gmdate('Y-m-d') . ($_SERVER['REMOTE_ADDR'] ?? ''), $secret), 0, 32);
    $up = $db->prepare('UPDATE krs_hits SET n = n + 1 WHERE who = ? AND minute = ?');
    $up->execute([$who, $minute]);
    if ($up->rowCount() === 0) {
        try { $db->prepare('INSERT INTO krs_hits (who, minute, n) VALUES (?, ?, 1)')->execute([$who, $minute]); }
        catch (PDOException) { $up->execute([$who, $minute]); }
        return false;
    }
    $q = $db->prepare('SELECT n FROM krs_hits WHERE who = ? AND minute = ?');
    $q->execute([$who, $minute]);
    return (int) $q->fetchColumn() > PER_MINUTE;
}

/** Writes down what the player wears. False when somebody else is using this entry right now. */
function wear(PDO $db, array $me, int $now): bool {
    $look = cleanLook($me['look'] ?? null);
    if ($look === null) answer(400, ['error' => 'look']);
    $text = json_encode((object) $look, JSON_UNESCAPED_SLASHES | JSON_PRESERVE_ZERO_FRACTION);
    if (strlen($text) > MOST_LOOK) answer(400, ['error' => 'look']);
    [$a, $b] = $me['id'];
    $owner = hash('sha256', $me['key']);
    $ver = substr(hash('sha256', $text), 0, 12);
    // one statement, so that two requests at once cannot both take a free entry
    $up = $db->prepare('UPDATE krs_looks SET id_b = ?, ver = ?, look = ?, seen = ?, owner = ? WHERE id_a = ? AND (owner = ? OR seen < ?)');
    $up->execute([$b, $ver, $text, $now, $owner, $a, $owner, $now - LIVES]);
    if ($up->rowCount() > 0) return true;
    try {
        $db->prepare('INSERT INTO krs_looks (id_a, id_b, owner, ver, look, seen) VALUES (?, ?, ?, ?, ?, ?)')->execute([$a, $b, $owner, $ver, $text, $now]);
        return true;
    } catch (PDOException) {
        // MySQL counts only rows that really changed: the same second and the same look give zero
        $q = $db->prepare('SELECT owner FROM krs_looks WHERE id_a = ?');
        $q->execute([$a]);
        return $q->fetchColumn() === $owner;
    }
}

/** For every question: null (nobody like that), 1 (the same as the asker knows) or the look. */
function looks(PDO $db, array $ask, int $now): array {
    if (!$ask) return [];
    $a = array_column($ask, 0);
    $b = array_column($ask, 1);
    $marks = implode(',', array_fill(0, count($ask), '?'));
    $q = $db->prepare("SELECT id_a, id_b, ver, look FROM krs_looks WHERE seen >= ? AND (id_a IN ($marks) OR id_b IN ($marks)) ORDER BY seen");
    $q->execute([$now - LIVES, ...$a, ...$b]);
    $byA = $byB = [];
    foreach ($q as $row) { $byA[$row['id_a']] = $row; $byB[$row['id_b']] = $row; }
    return array_map(function (array $one) use ($byA, $byB) {
        $row = $byA[$one[0]] ?? $byB[$one[1]] ?? null;
        if ($row === null) return null;
        return $row['ver'] === $one[2] ? 1 : ['ver' => $row['ver'], 'look' => json_decode($row['look'])];
    }, $ask);
}

$path = parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH) ?: '/';
if ($path === '/' && $_SERVER['REQUEST_METHOD'] === 'GET') answer(200, ['name' => 'KRS Visuals', 'v' => 1]);
if (!in_array($path, ['/v1/sync', '/v1/leave'], true)) answer(404, ['error' => 'path']);
if ($_SERVER['REQUEST_METHOD'] !== 'POST') answer(405, ['error' => 'method']);

$body = file_get_contents('php://input', false, null, 0, MOST_BODY + 1);
if ($body === false || strlen($body) > MOST_BODY) answer(413, ['error' => 'size']);
$in = json_decode($body, true, 8);
if (!is_array($in) || ($in['v'] ?? null) !== 1) answer(400, ['error' => 'json']);

$me = $in['me'] ?? null;
if ($me !== null && !(is_array($me) && is_array($me['id'] ?? null) && array_is_list($me['id']) && count($me['id']) === 2 && isId($me['id'][0]) && isId($me['id'][1]) && isId($me['key'] ?? null)))
    answer(400, ['error' => 'me']);
$ask = $in['ask'] ?? [];
if (!is_array($ask) || !array_is_list($ask) || count($ask) > MOST_ASKED) answer(400, ['error' => 'ask']);
foreach ($ask as $one)
    if (!is_array($one) || !array_is_list($one) || count($one) !== 3 || !isId($one[0]) || !isId($one[1]) || !is_string($one[2]) || strlen($one[2]) > 12) answer(400, ['error' => 'ask']);

try {
    $config = require __DIR__ . '/config.php';
    $db = db($config);
    try { $many = tooMany($db, $config['secret']); }
    catch (PDOException) { tables($db); $many = tooMany($db, $config['secret']); } // the first request ever
    if ($many) { header('Retry-After: 60'); answer(429, ['error' => 'slow down']); }
    $now = time();
    if ($path === '/v1/leave') {
        if ($me === null) answer(400, ['error' => 'me']);
        $db->prepare('DELETE FROM krs_looks WHERE id_a = ? AND owner = ?')->execute([$me['id'][0], hash('sha256', $me['key'])]);
        answer(200, ['ok' => true]);
    }
    $mine = $me === null ? null : (wear($db, $me, $now) ? 'ok' : 'taken');
    if (random_int(1, 200) === 1) {
        $db->prepare('DELETE FROM krs_looks WHERE seen < ?')->execute([$now - LIVES]);
        $db->prepare('DELETE FROM krs_hits WHERE minute < ?')->execute([intdiv($now, 60) - 2]);
    }
    answer(200, ['next' => (int) ($config['every'] ?? 10), 'mine' => $mine, 'looks' => looks($db, $ask, $now)]);
} catch (Throwable $e) {
    error_log('KRS api: ' . $e->getMessage()); // details stay in the log of the server
    answer(500, ['error' => 'server']);
}
