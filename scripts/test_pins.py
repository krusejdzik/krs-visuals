"""Pin dependencies using in-memory metadata and temporary output only."""
import hashlib
import io
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parent / 'paczka'))
import paczka
import przypnij


class PinTest(unittest.TestCase):
    def test_existing_mod_and_loader_pins_stay_byte_identical(self):
        old = paczka.sources()
        with tempfile.TemporaryDirectory() as folder, patch.object(przypnij, 'HERE', Path(folder)), \
                patch.object(przypnij, 'get', side_effect=AssertionError('unexpected network request')), \
                patch('builtins.print'):
            przypnij.main({'loader': old['loader']})
            self.assertEqual((Path(folder) / 'zrodla.json').read_bytes(), (paczka.HERE / 'zrodla.json').read_bytes())

    def test_one_upgrade_only_replaces_the_selected_mod(self):
        old = paczka.sources()
        mod = next(m for m in old['mods'] if m['project'] == 'sodium')
        response = [{'version_number': 'new', 'files': [
            dict(primary=True, filename=mod['name'], url=mod['url'], hashes=dict(sha1=mod['sha1'], sha512=mod['sha512']), size=mod['size'])]}]
        with tempfile.TemporaryDirectory() as folder, patch.object(przypnij, 'HERE', Path(folder)), \
                patch.object(przypnij, 'get', return_value=json.dumps(response)) as read, patch('builtins.print'):
            przypnij.main({'sodium': 'new'})
            read.assert_called_once()
            self.assertIn('/project/sodium/', read.call_args.args[0])
            self.assertEqual('api.modrinth.com', read.call_args.args[1])
            mod['version'] = 'new'
            self.assertEqual(old, json.loads((Path(folder) / 'zrodla.json').read_bytes()))

    def test_library_location_must_match_its_name_and_loader(self):
        old = paczka.sources()
        for changed in [dict(loader='0.0.1'), dict(dataVersion=False), dict(libraries=old['libraries'] * 2)]:
            with self.assertRaises(ValueError):
                paczka.validate_sources(dict(old, **changed))
        old['libraries'][0]['path'] = 'other.jar'
        with self.assertRaises(ValueError):
            paczka.validate_sources(old)
        with self.assertRaises(ValueError):
            paczka.maven('group:artifact:../version')

    def test_a_failed_refresh_preserves_the_previous_manifest(self):
        old = paczka.sources()
        with tempfile.TemporaryDirectory() as folder:
            current = Path(folder) / 'zrodla.json'
            current.write_bytes(b'original')
            next(m for m in old['mods'] if m['linkOnly'])['linkOnly'] = False
            with self.assertRaises(ValueError):
                przypnij.save_sources(current, old)
            self.assertEqual(b'original', current.read_bytes())

    def test_only_the_expected_https_origin_and_size_are_accepted(self):
        with patch.object(przypnij.urllib.request, 'build_opener') as opener:
            for endpoint in ['http://example.org/a', 'https://other.invalid/b', 'https://user@example.org/c']:
                with self.assertRaises(ValueError):
                    przypnij.get(endpoint, 'example.org')
            opener.assert_not_called()
            opener.return_value.open.return_value = io.BytesIO(b'abcd')
            with self.assertRaises(ValueError):
                przypnij.get('https://example.org/a', 'example.org', 3)
            opener.return_value.open.return_value = io.BytesIO(b'abc')
            self.assertEqual(przypnij.get('https://example.org/a', 'example.org', 3), b'abc')
        with self.assertRaises(ValueError):
            przypnij.NoRedirects().redirect_request(None, None, 301, '', {}, 'https://example.org/')

    def test_game_metadata_is_checked_before_reading_version(self):
        def entry(name, data):
            return dict(url=name, size=len(data), sha1=hashlib.sha1(data).hexdigest())
        data = io.BytesIO()
        with zipfile.ZipFile(data, 'w') as archive:
            archive.writestr('version.json', '{"world_version":123}')
        jar = data.getvalue()
        meta = json.dumps({'downloads': {'client': entry('client', jar)}}).encode()
        versions = json.dumps({'versions': [dict(id='1.0', **entry('metadata', meta))]}).encode()
        with patch.object(przypnij, 'get', side_effect=[versions, meta, jar]):
            self.assertEqual(123, przypnij.data_version('1.0'))
        with patch.object(przypnij, 'get', side_effect=[versions, meta, jar + b'.']):
            with self.assertRaises(ValueError):
                przypnij.data_version('1.0')

    def test_classic_jar_is_not_a_full_distribution(self):
        with tempfile.TemporaryDirectory() as folder:
            jar = Path(folder) / 'test.jar'
            with zipfile.ZipFile(jar, 'w') as archive:
                archive.writestr('fabric.mod.json', json.dumps({'id': 'krsvisuals', 'version': '1.2.3',
                                                               'custom': {'krsvisuals:edition': 'classic'}}))
            with self.assertRaises(ValueError):
                paczka.mod_version(jar)
