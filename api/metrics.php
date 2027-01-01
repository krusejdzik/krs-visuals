<?php
/** Independent performance histograms. Do not call caller(), wear() or the effects limiter here. */
declare(strict_types=1);

require_once __DIR__ . '/storage.php';

const METRIC_BYTES = 128;
const METRIC_MIN = 20;
const METRIC_PER_MINUTE = 120;
const METRIC_TIERS = ['threads' => 3, 'pixels' => 3, 'view' => 3, 'water' => 2];
const METRIC_BINS = [
    'fps' => ['0..30', '30..45', '45..60', '60..90', '90..120', '120..180', '180+'],
    'p99' => ['0..8', '8..12', '12..17', '17..25', '25..34', '34..50', '50+'],
];

/** Accept exactly the canonical, compact v1 payload. This also rejects duplicate JSON keys. */
function performanceSample(string $raw, array $approved): ?array {
    if (strlen($raw) > METRIC_BYTES || count($approved) > 32) return null;
    $s = json_decode($raw, true, 3);
    if (!is_array($s) || array_keys($s) !== ['v', 'release', 'limited', 'group', 'tier', 'fps', 'p99']
        || $s['v'] !== 1 || !is_string($s['release']) || !in_array($s['release'], $approved, true)
        || preg_match('/^[0-9]{1,3}\.[0-9]{1,3}\.[0-9]{1,3}(-classic)?$/D', $s['release']) !== 1
        || !in_array($s['limited'], [0, 1], true) || !is_string($s['group'])
        || !is_int($s['tier']) || $s['tier'] < 0 || $s['tier'] >= (METRIC_TIERS[$s['group']] ?? 0)
        || !is_int($s['fps']) || !isset(METRIC_BINS['fps'][$s['fps']])
        || !is_int($s['p99']) || !isset(METRIC_BINS['p99'][$s['p99']])
        || json_encode($s) !== $raw) return null;
    return $s;
}

/** One row per public bucket, never one per submission. DDL is restricted to the setup command. */
function preparePerformance(PDO $db): void {
    $mysql = $db->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql';
    $engine = $mysql ? ' ENGINE=InnoDB' : '';
    $db->exec('CREATE TABLE IF NOT EXISTS krs_performance (
        period INTEGER NOT NULL, build VARCHAR(20) NOT NULL, limited INTEGER NOT NULL,
        dimension VARCHAR(8) NOT NULL, tier INTEGER NOT NULL, metric VARCHAR(3) NOT NULL,
        bucket INTEGER NOT NULL, total BIGINT NOT NULL,
        PRIMARY KEY (period, build, limited, dimension, tier, metric, bucket))' . $engine);
    $db->exec('CREATE TABLE IF NOT EXISTS krs_performance_rate (
        slot INTEGER NOT NULL PRIMARY KEY, minute INTEGER NOT NULL, n INTEGER NOT NULL)' . $engine);
    $db->exec('INSERT INTO krs_performance_rate (slot, minute, n) VALUES (1, 0, 0)' .
        ($mysql ? ' ON DUPLICATE KEY UPDATE slot=1' : ' ON CONFLICT(slot) DO NOTHING'));
}

function performancePeriods(int $now): array {
    $month = new DateTimeImmutable(gmdate('Y-m-01', $now), new DateTimeZone('UTC'));
    return [(int) $month->modify('-2 months')->format('Ym'), (int) $month->format('Ym')];
}

function purgePerformance(PDO $db, int $now): void {
    [$first] = performancePeriods($now);
    $db->prepare('DELETE FROM krs_performance WHERE period < ?')->execute([$first]);
    $db->prepare('UPDATE krs_performance_rate SET minute=0, n=0 WHERE slot=1 AND minute < ? AND n>0')
        ->execute([intdiv($now, 60)]);
}

/** The one global rate counter has no source key. Updating it also serializes concurrent writers. */
function addPerformance(PDO $db, array $samples, int $now, bool $online): bool {
    if (!$samples) return false;
    $db->beginTransaction();
    try {
        if ($online) {
            $minute = intdiv($now, 60);
            $gate = $db->prepare('UPDATE krs_performance_rate SET n=CASE WHEN minute=? THEN n+1 ELSE 1 END, minute=?
                WHERE slot=1 AND (minute<>? OR n<?)');
            $gate->execute([$minute, $minute, $minute, METRIC_PER_MINUTE]);
            if ($gate->rowCount() !== 1) {
                $db->rollBack();
                return false;
            }
        }
        [$first, $period] = performancePeriods($now);
        $db->prepare('DELETE FROM krs_performance WHERE period < ?')->execute([$first]);
        $mysql = $db->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql';
        $update = $db->prepare('INSERT INTO krs_performance (period, build, limited, dimension, tier, metric, bucket, total)
            VALUES (?, ?, ?, ?, ?, ?, ?, 1)' .
            ($mysql ? ' ON DUPLICATE KEY UPDATE total=total+1' : ' ON CONFLICT(period, build, limited, dimension, tier, metric, bucket) DO UPDATE SET total=total+1'));
        foreach ($samples as $s) {
            // Marginal histograms only. A row cannot associate a frame time with a specific FPS result.
            foreach (['fps', 'p99'] as $metric) {
                $update->execute([$period, $s['release'], $s['limited'], $s['group'], $s['tier'], $metric, $s[$metric]]);
            }
        }
        $db->commit();
        return true;
    } catch (Throwable $e) {
        if ($db->inTransaction()) $db->rollBack();
        throw $e;
    }
}

function receivePerformance(): never {
    if (($_SERVER['HTTPS'] ?? '') !== 'on') answer(403, ['error' => 'tls']);
    if ($_SERVER['REQUEST_METHOD'] !== 'POST') answer(405, ['error' => 'method']);
    if ($_SERVER['REQUEST_URI'] !== '/v1/performance' || isset($_SERVER['HTTP_ORIGIN']) || isset($_SERVER['HTTP_COOKIE'])
        || isset($_SERVER['HTTP_AUTHORIZATION']) || isset($_SERVER['HTTP_REFERER'])) answer(400, ['error' => 'metadata']);
    if (strtolower($_SERVER['CONTENT_TYPE'] ?? '') !== 'application/json' || isset($_SERVER['HTTP_CONTENT_ENCODING']))
        answer(415, ['error' => 'type']);
    $length = $_SERVER['CONTENT_LENGTH'] ?? '';
    if (isset($_SERVER['HTTP_TRANSFER_ENCODING']) || !preg_match('/^[1-9][0-9]{0,2}$/D', $length) || (int) $length > METRIC_BYTES)
        answer(413, ['error' => 'size']);

    $config = require __DIR__ . '/config.php';
    $policy = $config['performance'] ?? [];
    if (($policy['enabled'] ?? false) !== true || ($policy['logs_reviewed'] ?? false) !== true || empty($policy['releases']))
        answer(503, ['error' => 'disabled']);
    $raw = file_get_contents('php://input', false, null, 0, METRIC_BYTES + 1);
    if (!is_string($raw) || strlen($raw) !== (int) $length) answer(400, ['error' => 'size']);
    $sample = performanceSample($raw, $policy['releases']);
    if ($sample === null) answer(400, ['error' => 'sample']);
    if (!addPerformance(db($config), [$sample], time(), true)) {
        header('Retry-After: 60');
        answer(429, ['error' => 'busy']);
    }
    http_response_code(204);
    exit;
}
