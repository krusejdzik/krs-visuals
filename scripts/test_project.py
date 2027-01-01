"""Offline checks for the public entry points and repository instructions."""
import re
import unittest
from pathlib import Path
from urllib.parse import unquote, urlsplit

ROOT = Path(__file__).resolve().parents[1]
SKILLS = ROOT / '.agents' / 'skills'


def read(path):
    return (ROOT / path).read_text(encoding='utf-8')


class ProjectTest(unittest.TestCase):
    def test_instruction_routes_resolve(self):
        instructions = read('AGENTS.md')
        skills = sorted(SKILLS.glob('*/SKILL.md'))
        names = {path.parent.name for path in skills}
        self.assertTrue({'krs-zadanie', 'krs-modul', 'krs-render', 'krs-bezpieczenstwo', 'krs-github'} <= names)
        for path in skills:
            name = path.parent.name
            with self.subTest(skill=name):
                self.assertIn(path.relative_to(ROOT).as_posix(), instructions)
                body = read(path)
                self.assertTrue(body.startswith(f'---\nname: {name}\ndescription: '))
                self.assertIn('\n---\n', body)
                self.assertNotIn('[TODO', body)
                self.assertIn('$' + name, read(path.parent / 'agents' / 'openai.yaml'))
        for path in ['CLAUDE.md', '.github/copilot-instructions.md', '.cursor/rules/krs.mdc']:
            with self.subTest(adapter=path):
                self.assertIn('AGENTS.md', read(path))
                self.assertIn('krs-zadanie/SKILL.md', read(path))
        for path in (ROOT / '.claude/skills').glob('*/SKILL.md'):
            links = re.findall(r'\.agents/skills/([\w-]+)/SKILL\.md', read(path))
            self.assertIn('krs-zadanie', links)
            self.assertTrue(set(links) <= names)

    def test_local_document_links(self):
        docs = [*ROOT.glob('*.md'), *(ROOT / 'docs').glob('*.md'), *(ROOT / '.github').glob('*.md'),
                ROOT / 'api/README.md', *SKILLS.glob('*/SKILL.md')]
        for doc in docs:
            content = re.sub(r'^```.*?^```', '', read(doc), flags=re.S | re.M)
            for link in re.findall(r'\]\(([^)\s]+)\)|<img [^>]*?src="([^"]+)"', content):
                target = urlsplit(link[0] or link[1])
                if target.scheme or target.netloc:
                    continue
                path = (doc.parent / unquote(target.path)).resolve() if target.path else doc
                with self.subTest(doc=doc.name, link=target.geturl()):
                    self.assertIn(ROOT, path.parents)
                    self.assertTrue(path.exists(), 'Missing local link: ' + str(path.relative_to(ROOT)))
                    if target.fragment and path.suffix == '.md':
                        heads = re.findall(r'^#+\s+(.+)$', read(path), re.M)
                        slugs = {re.sub(r'[^\w -]', '', head.lower()).replace(' ', '-') for head in heads}
                        self.assertIn(unquote(target.fragment), slugs)

    def test_readmes_agree_with_the_module_catalog(self):
        table = read('docs/moduly.md').split('<!-- krs-catalog -->')[1].split('<!-- /krs-catalog -->')[0]
        keys = re.findall(r'`([A-Z]\w*)`', table)
        self.assertTrue(keys)
        self.assertEqual(len(keys), len(set(keys)))
        for path in ['README.md', 'README.en.md']:
            with self.subTest(readme=path):
                content = read(path)
                groups = re.findall(r'<summary><strong>[^<]+ — (\d+) [^<]+</strong></summary>(.*?)</details>', content, re.S)
                self.assertEqual(4, len(groups))
                names = []
                for declared, body in groups:
                    features = re.findall(r'^\| \*\*(.+?)\*\* \|', body, re.M)
                    self.assertEqual(int(declared), len(features))
                    names.extend(features)
                self.assertEqual(len(names), len(set(names)))
                self.assertEqual(len(keys), len(names))
                self.assertIn('**' + str(len(names)) + ' ', content)

    def test_external_actions_are_pinned(self):
        for workflow in (ROOT / '.github/workflows').glob('*.yml'):
            for ref in re.findall(r'^\s*(?:-\s*)?uses:\s+([^\s#]+)', read(workflow), re.M):
                with self.subTest(workflow=workflow.name, action=ref):
                    if ref.startswith('./'):
                        self.assertTrue((ROOT / ref).exists())
                    else:
                        self.assertRegex(ref, r'^[\w.-]+/[\w./-]+@[0-9a-f]{40}$')
