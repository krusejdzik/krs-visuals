"""Run the API contract checks in a temporary directory on loopback with an empty SQLite database."""
import argparse
import contextlib
import http.client
import json
import os
from pathlib import Path
import secrets
import shutil
import socket
import subprocess
import sys
import tempfile
import time

from test_metrics import check_metrics

ROOT = Path(__file__).resolve().parent
HOST = '127.0.0.1'


@contextlib.contextmanager
def serve(php, tmp, router='index.php'):
    with socket.socket() as sock:
        sock.bind((HOST, 0))
        port = sock.getsockname()[1]
    addr = f'{HOST}:{port}'
    with (tmp / 'test.log').open('w') as log:
        proc = subprocess.Popen([php, '-S', addr, router], cwd=tmp, stdout=log, stderr=log)
        try:
            for _ in range(100):
                if proc.poll() is not None:
                    raise RuntimeError('PHP did not start')
                try:
                    with socket.create_connection((HOST, port), timeout=.2):
                        break
                except OSError:
                    time.sleep(.04)
            else:
                raise RuntimeError('PHP did not start in time')
            yield addr
        finally:
            proc.terminate()
            try:
                proc.wait(5)
            except subprocess.TimeoutExpired:
                proc.kill()
                proc.wait()


def check_defaults(php, tmp):
    # A missing secret must stop synchronization before any database connection.
    with serve(php, tmp) as addr:
        connection = http.client.HTTPConnection(addr, timeout=5)
        try:
            connection.request('POST', '/v2/sync', b'{"v":2}', {'Content-Type': 'application/json'})
            response = connection.getresponse()
            if response.status != 500 or json.load(response) != {'error': 'server'} or (tmp / 'test.sqlite').exists():
                raise RuntimeError('The API must reject the example secret and withhold internal errors')
        finally:
            connection.close()
    print('OK  example configuration refused before opening the database', flush=True)


def run(php, limit):
    subprocess.run([php, '-r', 'exit(PHP_VERSION_ID >= 80100 && extension_loaded("pdo_sqlite") ? 0 : 1);'], check=True)
    with tempfile.TemporaryDirectory(prefix='krs-api-') as name:
        tmp = Path(name)
        for source in ('index.php', 'storage.php', 'metrics.php', 'metrics_cli.php'):
            shutil.copyfile(ROOT / source, tmp / source)
            subprocess.run([php, '-l', source], cwd=tmp, check=True)
        check_metrics(php, tmp, serve)
        for example in (True, False):
            secret = 'WPISZ_LOSOWY_TEKST' if example else secrets.token_hex(32)
            (tmp / 'config.php').write_text("<?php return ['dsn'=>'sqlite:'.__DIR__.'/test.sqlite','secret'=>'" + secret + "'];", encoding='ascii')
            if example:
                check_defaults(php, tmp)
                continue
            with serve(php, tmp) as addr:
                cmd = [sys.executable, str(ROOT / 'sprawdz.py'), 'http://' + addr]
                if limit:
                    cmd.append('--limit')
                subprocess.run(cmd, cwd=tmp, env=dict(os.environ, no_proxy='*', NO_PROXY='*'), check=True, timeout=90)


if __name__ == '__main__':
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument('--php', default='php', help='PHP CLI 8.1+ with pdo_sqlite')
    args.add_argument('--limit', action='store_true', help='Also check the request limit on the local copy')
    options = args.parse_args()
    binary = shutil.which(options.php)
    if not binary:
        args.error('PHP CLI 8.1+ with pdo_sqlite is required')
    run(str(Path(binary).resolve()), options.limit)
