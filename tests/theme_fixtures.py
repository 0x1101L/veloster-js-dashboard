"""Bundled themes joined with the retired ones that the tests still use as fixtures."""
import atexit
import json
from pathlib import Path
import shutil
import struct
import tempfile
import zlib

ROOT = Path(__file__).resolve().parents[1]
RETIRED = ROOT / 'tests/fixtures/theme_assets'
_built = None


def gradient_png(size, tint):
    """A picture that brightens from top to bottom, so a crop or a blur still changes pixels."""
    width, height = size
    rows = b''.join(b'\0' + bytes(int(part * (.6 + .4 * y / height)) for part in tint) * width for y in range(height))
    def chunk(kind, body):
        return struct.pack('>I', len(body)) + kind + body + struct.pack('>I', zlib.crc32(kind + body))
    return (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', width, height, 8, 2, 0, 0, 0))
            + chunk(b'IDAT', zlib.compress(rows, 1)) + chunk(b'IEND', b''))


def fixture_assets():
    """Asset folder shared by one test process. Copy it before changing a file."""
    global _built
    if _built is None:
        holder = tempfile.mkdtemp(prefix='theme-fixtures-')
        atexit.register(shutil.rmtree, holder, True)
        assets = Path(holder) / 'assets'
        shutil.copytree(ROOT / 'themes/assets', assets)
        themes = assets / 'themes'
        catalog = json.loads((themes / 'catalog.json').read_text(encoding='utf-8'))
        retired = ['original', 'aurora_focus', 'f1_2', 'f1_2_flat', 'f1_2_optics', 'material_auto_cowork']
        for name in retired:
            shutil.copytree(RETIRED / name, themes / name)
        shutil.copytree(themes / 'glass_dock/fonts', themes / 'f1_2/fonts')
        for folder, size in (('backgrounds', (1920, 1152)), ('backgrounds/thumbnails', (480, 288))):
            (themes / 'f1_2' / folder).mkdir()
            for name, tint in (('blue', (150, 200, 255)), ('red', (255, 170, 160)), ('green', (160, 235, 180)), ('mono', (215, 215, 220))):
                (themes / 'f1_2' / folder / (name + '.png')).write_bytes(gradient_png(size, tint))
        catalog['themeIds'] = retired + catalog['themeIds']
        (themes / 'catalog.json').write_text(json.dumps(catalog, indent=2) + '\n', encoding='utf-8')
        _built = assets
    return _built
