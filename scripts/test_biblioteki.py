"""Safety check of the bundled mods and libraries, with answers made up here and no network."""
import datetime
import io
import json
from pathlib import Path
import sys
import unittest
from unittest.mock import patch
import urllib.error
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parent / 'paczka'))
import paczka
import sprawdz_biblioteki as check

TODAY = datetime.date(2027, 1, 1)


def jar(files, mod='sodium'):
    data = io.BytesIO()
    with zipfile.ZipFile(data, 'w') as archive:
        for name, content in {'fabric.mod.json': json.dumps({'id': mod}), **files}.items():
            archive.writestr(name, content)
    return data.getvalue()


class LibrariesTest(unittest.TestCase):
    def setUp(self):
        self.s = paczka.sources()
        self.versions, self.projects = {}, []
        for m in self.s['mods']:
            _, project, _, version, _ = m['url'].split('/', 3)[3].split('/')
            self.versions[m['sha512']] = {'project_id': project, 'id': version, 'version_number': m['version'], 'status': 'listed',
                                          'date_published': '2026-11-01T10:00:00Z', 'loaders': ['fabric'], 'game_versions': [self.s['minecraft']]}
            self.projects.append({'id': project, 'slug': m['project'], 'status': 'approved'})

    def modrinth(self):
        def answer(url, body=None, missing=False):
            return json.dumps(self.versions if url.endswith('/version_files') else self.projects)
        with patch.object(check, 'ask', side_effect=answer):
            return check.modrinth(self.s, TODAY)

    def test_every_bundled_mod_has_an_expected_id(self):
        self.assertEqual({slug for _, slug, _, _ in paczka.MODS}, check.IDS.keys())

    def test_listed_mods_pass_and_a_fresh_one_is_only_a_remark(self):
        self.assertEqual(([], []), self.modrinth())
        next(iter(self.versions.values()))['date_published'] = '2026-12-30T10:00:00Z'
        found, remarks = self.modrinth()
        self.assertEqual(([], 1), (found, len(remarks)))

    def test_a_withdrawn_or_replaced_mod_is_a_problem(self):
        first = self.s['mods'][0]['sha512']
        for change in [lambda: self.versions.pop(first), lambda: self.versions[first].update(status='draft'),
                       lambda: self.versions[first].update(project_id='other'), lambda: self.versions[first].update(loaders=['forge']),
                       lambda: self.projects[0].update(status='withheld'), lambda: self.projects[0].update(slug='fabric-apii'),
                       lambda: self.projects.pop(0)]:
            self.setUp()
            change()
            self.assertEqual(1, len(self.modrinth()[0]))

    def test_library_sums_are_compared_with_both_repositories(self):
        sums = {lib['path']: lib['sha1'] for lib in self.s['libraries']}

        def answer(url, body=None, missing=False):
            path = url.split('/', 3)[3].removeprefix('maven2/').removesuffix('.sha1').replace('%2B', '+')
            return changed.get(url.split('/')[2], sums[path].encode())
        for changed, problems in [({}, 0), ({'maven.fabricmc.net': b'0' * 40}, len(sums)), ({'maven.fabricmc.net': None}, len(sums)),
                                  ({'repo1.maven.org': b'0' * 40}, sum(not lib['name'].startswith('net.fabricmc:') for lib in self.s['libraries']))]:
            with patch.object(check, 'ask', side_effect=answer):
                self.assertEqual(problems, len(check.maven(self.s)))

    def test_programs_and_a_different_mod_are_found_also_in_nested_jars(self):
        self.assertEqual(([], set()), check.inside(jar({'a/B.class': ''}), 'sodium', 'sodium'))
        bad = [jar({'run.exe': ''}), jar({'natives/linux-x64/libopus4j.so': ''}), jar({}, 'other'), b'not an archive',
               jar({'META-INF/jars/a.jar': jar({'x.PS1': ''})})]
        for data in bad:
            self.assertEqual(1, len(check.inside(data, 'sodium', 'sodium')[0]))
        codec = {'natives/linux-x64/libopus4j.so': ''}
        self.assertEqual([], check.inside(jar(codec, 'voicechat'), 'simple-voice-chat', 'voicechat')[0])
        self.assertEqual(1, len(check.inside(jar({'natives/linux-x64/libother.so': ''}, 'voicechat'), 'simple-voice-chat', 'voicechat')[0]))

    def test_archives_inside_archives_have_a_limit(self):
        data = jar({})
        for _ in range(5):
            data = jar({'a.jar': data})
        self.assertEqual(1, len(check.inside(data, 'sodium', 'sodium')[0]))

    def test_libraries_hidden_in_a_mod_are_checked_for_vulnerabilities(self):
        pom = 'META-INF/maven/a/b/pom.properties'
        found, libraries = check.inside(jar({'META-INF/jars/a.jar': jar({pom: '#x\r\ngroupId=a\r\nartifactId=b\r\nversion=1\r\n'})}), 'sodium', 'sodium')
        self.assertEqual(([], {('a:b', '1')}), (found, libraries))
        answer = json.dumps({'results': [{'vulns': [{'id': 'GHSA-x'}]}]})
        with patch.object(check, 'ask', return_value=answer):
            self.assertEqual(1, len(check.vulnerabilities(libraries, TODAY)[0]))
            with patch.dict(check.EXCEPTIONS, {'GHSA-x': ('not used', '2027-01-01')}):
                self.assertEqual(([], 1), (lambda f, r: (f, len(r)))(*check.vulnerabilities(libraries, TODAY)))
                self.assertEqual(1, len(check.vulnerabilities(libraries, TODAY + datetime.timedelta(1))[0]))

    def test_a_failed_check_is_never_a_good_result(self):
        with patch.object(check, 'ask', return_value='{"results": []}'), self.assertRaises(check.Unknown):
            check.vulnerabilities({('a:b', '1')}, TODAY)
        with patch.object(check.urllib.request, 'build_opener') as opener, patch.object(check.time, 'sleep'), patch('builtins.print'):
            opener.return_value.open.side_effect = urllib.error.URLError('offline')
            self.assertEqual(2, check.main())
            self.assertEqual(3, opener.return_value.open.call_count)
            for address in ['http://api.osv.dev/', 'https://example.org/', 'https://user@api.osv.dev/']:
                with self.assertRaises(ValueError):
                    check.ask(address)
