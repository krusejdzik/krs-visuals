<?php
/** Private console only. Keep outside the public directory in production. */
declare(strict_types=1);

if (PHP_SAPI !== 'cli') { http_response_code(404); exit; }
ini_set('display_errors', '0');
require_once __DIR__ . '/metrics.php';

$action = $argv[1] ?? '';
$offline = $argc === 4 && $argv[2] === '--local' && preg_match('/^[0-9]{1,3}\.[0-9]{1,3}\.[0-9]{1,3}$/D', $argv[3]);
if (($argc !== 2 && !$offline) || !in_array($action, ['init', 'import', 'report', 'purge'], true)) {
    fwrite(STDERR, "Usage: php metrics_cli.php init|import|report|purge [--local X.Y.Z]\n");
    exit(2);
}
try {
    if ($offline) {
        // Work in a private local directory. Never evaluate the deployment configuration here.
        umask(0077);
        $directory = getcwd();
        if ($directory === false || $directory === __DIR__) throw new RuntimeException();
        $file = $directory . '/performance.sqlite';
        foreach (['', '-shm', '-wal', '-journal'] as $suffix) {
            $path = $file . $suffix;
            if (is_link($path) || (file_exists($path) && !is_file($path))) throw new RuntimeException();
        }
        $config = ['dsn' => 'sqlite:' . $file, 'performance' => ['releases' => [$argv[3], $argv[3] . '-classic']]];
    } else {
        $config = require __DIR__ . '/config.php';
    }
    $now = time();
    if ($action === 'init') {
        preparePerformance(db($config));
    } elseif ($action === 'import') {
        // Validate the whole bounded input before changing a single counter. No raw submissions on disk.
        $batch = [];
        while (($line = fgets(STDIN, METRIC_BYTES + 3)) !== false) {
            $sample = performanceSample(rtrim($line, "\r\n"), $config['performance']['releases'] ?? []);
            if ($sample === null || count($batch) >= 1000) throw new InvalidArgumentException();
            $batch[] = $sample;
        }
        if (!feof(STDIN) || !addPerformance(db($config), $batch, $now, false)) throw new InvalidArgumentException();
    } else {
        $db = db($config);
        purgePerformance($db, $now);
        if ($action === 'report') {
            $rows = $db->query('SELECT period, build, limited, dimension, tier, metric, bucket, total
                FROM krs_performance WHERE total >= ' . METRIC_MIN . '
                ORDER BY period, build, limited, dimension, tier, metric, bucket');
            fputcsv(STDOUT, ['month_utc', 'release', 'limited', 'group', 'tier', 'metric', 'range', 'samples'], ',', '"', '');
            foreach ($rows as $row) {
                $row['bucket'] = METRIC_BINS[$row['metric']][$row['bucket']];
                fputcsv(STDOUT, array_values($row), ',', '"', '');
            }
        }
    }
} catch (Throwable) {
    fwrite(STDERR, "Performance command failed. Check the configuration, schema and input.\n");
    exit(1);
}
