"""Synthetic statistics only, inside test_local.py's disposable sandbox."""
import csv
import http.client
import json
import sqlite3
import subprocess
import sys
import time
from contextlib import closing

ROUTE = '/v1/performance'
SAMPLE = b'{"v":1,"release":"1.0.5","limited":0,"group":"threads","tier":1,"fps":4,"p99":2}'


def check_metrics(php, tmp, serve):
    checks = 0

    def check(ok, label):
        nonlocal checks
        if not ok:
            raise RuntimeError('Performance test: ' + label)
        checks += 1

    def configure(options):
        (tmp / 'config.php').write_text(
            "<?php return ['dsn'=>'sqlite:'.__DIR__.'/metrics.sqlite','performance'=>[" + options + "]];",
            encoding='ascii')

    def command(action, data=b'', fail=False):
        result = subprocess.run([php, 'metrics_cli.php', action], input=data, capture_output=True, timeout=12, cwd=tmp)
        check(result.returncode == (1 if fail else 0), 'CLI ' + action)
        check(not result.stderr or result.stderr.startswith(b'Performance command failed.'), 'safe command error')
        return result.stdout.decode('ascii')

    def post(addr, expected, body=SAMPLE, path=ROUTE, method='POST', **headers):
        with closing(http.client.HTTPConnection(addr, timeout=5)) as client:
            client.request(method, path, body, {'Content-Type': 'application/json', **headers})
            reply = client.getresponse()
            raw = reply.read()
            check(reply.status == expected, 'expected %d, received %d' % (expected, reply.status))
            check(reply.getheader('Cache-Control') == 'no-store' and not reply.getheader('Set-Cookie'), 'no tracking')
            check(not raw if expected == 204 else list(json.loads(raw)) == ['error'], 'no echo')

    # Only this throwaway router simulates the HTTPS variable set by a trusted web server.
    router = 'test_tls.php'
    (tmp / router).write_text("<?php $_SERVER['HTTPS']='on'; require __DIR__.'/index.php';", encoding='ascii')
    # The offline path must ignore even an unusable deployment configuration.
    offline = tmp / 'local'
    offline.mkdir(mode=0o700)
    (tmp / 'config.php').write_text("<?php throw new RuntimeException();", encoding='ascii')

    def offline_command(action, data=b'', fail=False):
        result = subprocess.run([php, str(tmp / 'metrics_cli.php'), action, '--local', '1.0.5'], input=data,
                                capture_output=True, timeout=6, cwd=offline)
        check(result.returncode == (1 if fail else 0), 'private CLI ' + action)
        return result.stdout

    offline_command('init')
    local_file = offline / 'performance.sqlite'
    check(local_file.is_file(), 'private database created')
    check(len(offline_command('report').splitlines()) == 1, 'empty private report')
    offline_command('import', (SAMPLE + b'\n') * 21)
    check(len(offline_command('report').splitlines()) == 3, 'two private counters')
    offline_command('purge')
    if sys.platform != 'win32':
        check(local_file.stat().st_mode & 0o077 == 0, 'private database permissions')
        path = offline / 'performance.sqlite-journal'
        path.symlink_to(local_file)
        offline_command('report', fail=True)
        path.unlink()

    file = tmp / 'metrics.sqlite'
    allowed = "'releases'=>['1.0.5','1.0.5-classic']"
    for disabled in ('', "'enabled'=>true," + allowed, "'enabled'=>true,'logs_reviewed'=>true"):
        configure(disabled)
        with serve(php, tmp, router) as addr:
            post(addr, 503)
        check(not file.exists(), 'disabled without DB access')

    configure("'enabled'=>true,'logs_reviewed'=>true," + allowed)
    with serve(php, tmp) as addr:
        post(addr, 403, **{'X-Forwarded-Proto': 'https'})
    with serve(php, tmp, router) as addr:
        post(addr, 405, method='GET')
        post(addr, 400, path=ROUTE + '?ref=test')
        post(addr, 415, **{'Content-Type': 'text/plain'})
        post(addr, 415, **{'Content-Encoding': 'gzip'})
        post(addr, 413, b'x' * 129)
        for key in ('Authorization', 'Cookie', 'Referer', 'Origin'):
            post(addr, 400, **{key: 'test'})
        for bad in (b'null', b'[]', b'{}', b'\xff', b'{"v":1,' + SAMPLE[1:], SAMPLE + b' ',
                    SAMPLE[:-1] + b',"uuid":"no"}', SAMPLE[:-1] + b',"nick":"no"}',
                    SAMPLE.replace(b'"limited":0', b'"limited":false'), SAMPLE.replace(b'"fps":4', b'"fps":-1'),
                    SAMPLE.replace(b'"p99":2', b'"p99":7'), SAMPLE.replace(b'"v":1', b'"v":2'),
                    SAMPLE.replace(b'"tier":1', b'"tier":3'), SAMPLE.replace(b'"tier":1', b'"tier":1.0'),
                    SAMPLE.replace(b'"threads"', b'"model"'), SAMPLE.replace(b'1.0.5', b'1.0.6')):
            post(addr, 400, bad)
    check(not file.exists(), 'validation before DB access')
    command('init')
    command('init')
    with closing(sqlite3.connect(file)) as db:
        def rows(sql):
            return list(db.execute(sql))

        def totals():
            return rows('SELECT metric, bucket, total FROM krs_performance ORDER BY metric, bucket')

        check(rows("SELECT name FROM sqlite_master WHERE type='table' ORDER BY name") ==
              [('krs_performance',), ('krs_performance_rate',)], 'no account or caller data')
        check([r[1] for r in rows('PRAGMA table_info(krs_performance)')] ==
              ['period', 'build', 'limited', 'dimension', 'tier', 'metric', 'bucket', 'total'], 'only coarse counters')
        check([r[1] for r in rows('PRAGMA table_info(krs_performance_rate)')] == ['slot', 'minute', 'n'], 'global limit only')
        with serve(php, tmp, router) as addr:
            post(addr, 204)
            post(addr, 204, SAMPLE.replace(b'"fps":4', b'"fps":5'))
            check(totals() == [('fps', 4, 1), ('fps', 5, 1), ('p99', 2, 2)], 'histograms kept separately')
            db.execute("CREATE TRIGGER broken BEFORE INSERT ON krs_performance WHEN NEW.metric='p99' "
                       "BEGIN SELECT RAISE(FAIL, 'synthetic'); END")
            db.commit()
            post(addr, 503)
            check(totals() == [('fps', 4, 1), ('fps', 5, 1), ('p99', 2, 2)], 'rollback both histograms')
            db.execute('DROP TRIGGER broken')
            db.commit()
            # Boundaries are deterministic even if the wall clock crosses a minute during the test.
            rate = subprocess.run([php, '-r', """
                require 'metrics.php';
                $db = db(require 'config.php');
                $s = json_decode(stream_get_contents(STDIN), true);
                $now = 946684800; // A past minute cannot accidentally match the next live request.
                $db->prepare('UPDATE krs_performance_rate SET n=120, minute=?')->execute([intdiv($now, 60)]);
                exit(addPerformance($db, [$s], $now, true) ? 1 : 0);
            """], input=SAMPLE, cwd=tmp, timeout=5)
            check(rate.returncode == 0, 'global rate limit refused')
            check(totals() == [('fps', 4, 1), ('fps', 5, 1), ('p99', 2, 2)], 'rate rejection is atomic')
            post(addr, 204)
        command('import', (SAMPLE + b'\n') * 16)
        check(len(command('report').splitlines()) == 1, 'suppress every cell below 20')
        command('import', SAMPLE + b'\n{}\n', fail=True)
        check(totals() == [('fps', 4, 18), ('fps', 5, 1), ('p99', 2, 19)], 'bad batch rejected together')
        command('import', (SAMPLE + b'\n') * 1001, fail=True)
        command('import', (SAMPLE + b'\n') * 2)
        report = list(csv.DictReader(command('report').splitlines()))
        check([(r['metric'], r['range'], r['samples']) for r in report] ==
              [('fps', '90..120', '20'), ('p99', '12..17', '21')], 'only populated buckets exported')
        check(len(rows('SELECT * FROM krs_performance_rate')) == 1, 'one shared rate row')
        for group, last in (('water', 1), ('threads', 2), ('pixels', 2), ('view', 2)):
            changes = dict(group=group, tier=last, release='1.0.5-classic', limited=1, fps=6, p99=0)
            for accepted in (True, False):
                data = {**json.loads(SAMPLE), **changes, 'tier': last if accepted else last + 1}
                command('import', json.dumps(data, separators=(',', ':')).encode(), fail=not accepted)
        db.execute("INSERT INTO krs_performance VALUES (200101,'1.0.5',0,'threads',1,'fps',0,30)")
        db.execute("UPDATE krs_performance_rate SET minute=?, n=1", (int(time.time() // 60) - 2,))
        db.commit()
        command('purge')
        check(not rows('SELECT * FROM krs_performance WHERE period=200101'), 'expiry without new samples')
        check(rows('SELECT minute,n FROM krs_performance_rate') == [(0, 0)], 'remove stale rate count')
    boundary = subprocess.check_output([php, '-r', """
        require 'metrics.php';
        echo json_encode(performancePeriods(strtotime('2026-01-31 23:59:59 UTC')));
    """], cwd=tmp, timeout=5)
    check(json.loads(boundary) == [202511, 202601], 'three calendar months across New Year')
    print(f'OK  performance statistics: {checks} checks (synthetic only)', flush=True)
