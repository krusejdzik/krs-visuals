"""Exercise the recording copy with in-memory frames and a stand-in for Gradle."""
import io
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from film import fakeservers

ROOT = Path(__file__).resolve().parents[1]
SCRIPT = ROOT / 'scripts/film/run.sh'


class Fragments(io.BytesIO):
    def recv(self, count):
        return self.read(min(3, count))


class FrameTest(unittest.TestCase):
    def test_fragmented_frame(self):
        message = b'x' * 256
        with Fragments(fakeservers.vi(len(message)) + message) as frame:
            self.assertEqual(fakeservers.read_frame(frame), message)

    def test_invalid_length_or_incomplete_frame_stops_reading(self):
        for data in (b'', b'\x03a', b'\x80', b'\x00', b'\x80' * 5, fakeservers.vi(4097)):
            with self.subTest(data=data), Fragments(data) as frame:
                with self.assertRaises((ValueError, EOFError)):
                    fakeservers.read_frame(frame)


@unittest.skipUnless(os.name == 'posix' and shutil.which('bash'), 'The filming tool targets Bash')
class RecordingTest(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.work = Path(work.name).resolve()
        self.copy = self.work / 'take'
        (self.copy / 'src').mkdir(parents=True)
        self.original = self.copy / 'src/private'
        self.original.write_bytes(b'keep')
        (self.copy / 'run').mkdir()
        (self.copy / 'run/options.txt').write_bytes(b'fullscreen:true\n')
        shutil.copytree(ROOT / 'scripts/film/java', self.work / 'film/java')
        runner = self.copy / 'gradlew'
        runner.write_text("""#!/bin/bash
set -eu
test "$1" = --project-dir
test -e "$2/run/options.txt"
test -s "$2/PRIVACY.md"
test -s "$2/PRIVACY.en.md"
grep -q 'Film.init()' "$2/src/main/java/pl/krs/visuals/KrsVisuals.java"
grep -q 'FilmClockMixin' "$2/src/main/resources/krsvisuals.mixins.json"
grep -q 'dev.Clock.nanoTime()' "$2/src/water/java/pl/krs/visuals/water/LivingWater.java"
test -e src/private
exit 43
""", encoding='utf-8')
        runner.chmod(0o700)
        timeout = self.work / 'timeout'
        timeout.write_text('#!/bin/bash\nshift\nexec "$@"\n', encoding='utf-8')
        timeout.chmod(0o700)

    def invoke(self, name):
        env = dict(PATH=str(self.work) + os.pathsep + os.environ['PATH'], FILM_WORK=str(self.work))
        result = subprocess.run(['bash', str(SCRIPT), name, 'river'], cwd=self.work, env=env,
                                stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=30)
        self.assertEqual(b'keep', self.original.read_bytes())
        self.assertFalse(list(self.copy.glob('.film.*')), result.stdout)
        return result

    def test_failed_film_build_does_not_replace_sources(self):
        result = self.invoke('take')
        self.assertEqual(43, result.returncode, result.stdout)
        self.assertEqual(b'fullscreen:false\n', (self.copy / 'run/options.txt').read_bytes())

    def test_refuse_nonlocal_or_linked_working_directories(self):
        (self.work / 'other').symlink_to(self.copy)
        for name in ('../take', 'other', '.', ''):
            with self.subTest(name=name):
                self.assertEqual(2, self.invoke(name).returncode)
        target = self.work / 'private'
        target.write_bytes(b'do not change')
        options = self.copy / 'run/options.txt'
        options.unlink()
        options.symlink_to(target)
        self.assertEqual(2, self.invoke('take').returncode)
        self.assertEqual(b'do not change', target.read_bytes())
