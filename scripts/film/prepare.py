"""Build a disposable recording project without editing the working source tree."""
import json
import re
import shutil
import sys
from pathlib import Path

MIXINS = ('QuietWindow', 'FilmClockMixin', 'FilmLoopMixin', 'FilmCameraMixin', 'FilmFovMixin', 'FilmHudMixin')
OPTIONS = {
    'pauseOnLostFocus': 'false', 'fullscreen': 'false', 'soundCategory_master': '0.0', 'bobView': 'false',
    'gamma': '1.0', 'renderClouds': '"true"', 'renderDistance': '14', 'maxFps': '260',
    'inactivityFpsLimit': '"minimized"', 'lang': 'pl_pl',
}


def copy_sources(source, target):
    if source.resolve() in target.resolve().parents:
        raise ValueError('Keep the recording copy outside its inputs')
    if source.is_symlink() or any(p.is_symlink() for p in source.rglob('*')):
        raise ValueError('Recording sources must consist of local files')
    shutil.copytree(source, target, dirs_exist_ok=True)


def prepare(stage, source, film, menu):
    if stage.parent != Path.cwd() or not stage.name.startswith('.film.') or stage.is_symlink() or any(stage.iterdir()):
        raise ValueError('Expected an empty, private recording directory')
    for name in ('gradle.properties', 'settings.gradle', 'build.gradle', 'PRIVACY.md', 'PRIVACY.en.md'):
        shutil.copyfile(source / name, stage / name)
    copy_sources(source / 'src', stage / 'src')
    main = stage / 'src/main'
    copy_sources(film, main / 'java')
    clock = re.compile(r'\bSystem\.(nanoTime|currentTimeMillis)\(\)')
    for folder in (main / 'java', stage / 'src/water/java'):
        for path in folder.rglob('*.java'):
            if 'dev' in path.relative_to(folder).parts:
                continue
            text = path.read_text(encoding='utf-8')
            updated = clock.sub(r'pl.krs.visuals.dev.Clock.\1()', text)
            if updated != text:
                path.write_text(updated, encoding='utf-8')

    client = main / 'java/pl/krs/visuals/KrsVisuals.java'
    init = 'pl.krs.visuals.dev.Showcase.init();'
    text = client.read_text(encoding='utf-8')
    if text.count(init) != 1:
        raise ValueError('Missing or ambiguous recording entry point')
    client.write_text(text.replace(init, init + ' pl.krs.visuals.dev.Film.init();'), encoding='utf-8')
    file = main / 'resources/krsvisuals.mixins.json'
    data = json.loads(file.read_bytes())
    at = data['client'].index('HideBodyMixin')
    data['client'][at:at] = MIXINS
    file.write_text(json.dumps(data, indent=2), encoding='utf-8')

    # Only the named filming copy shares its worlds and assets with the recording.
    run = Path('run')
    options = run / 'options.txt'
    lines = options.read_text(encoding='utf-8').splitlines()
    for i, line in enumerate(lines):
        key, sep, _ = line.partition(':')
        if sep and key in OPTIONS:
            lines[i] = key + ':' + OPTIONS[key]
    options.write_text('\n'.join(lines) + '\n', encoding='utf-8')
    if menu:
        settings = run / 'config/krsvisuals-menu.properties'
        if settings.is_symlink():
            raise ValueError('Expected a local recording configuration')
        text = settings.read_text(encoding='utf-8')
        settings.write_text(re.sub(r'^name=.*$', 'name=Dolina wisni', text, flags=re.M), encoding='utf-8')


if __name__ == '__main__':
    prepare(Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3]), sys.argv[4] == 'menu')
