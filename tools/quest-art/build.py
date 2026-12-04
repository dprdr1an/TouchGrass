"""Render the quest illustrations and write the WebP files the Android app bundles.

    python3 tools/quest-art/build.py            # all scenes
    python3 tools/quest-art/build.py stargazing # just one

Needs: Python 3, Pillow, and rsvg-convert (librsvg). Output goes to
app/src/main/res/drawable-nodpi/quest_<key>.webp (960x540, WebP quality 80).
Everything is drawn from code in scenes.py: no stock photos, remote images, text or logos.
"""
import os
import subprocess
import sys
import tempfile

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from lib import grain_vignette  # noqa: E402
from scenes import ALL  # noqa: E402

OUT = os.path.join(HERE, '..', '..', 'app', 'src', 'main', 'res', 'drawable-nodpi')


def main(keys):
    with tempfile.TemporaryDirectory() as tmp:
        for key in keys:
            scene = ALL[key]()
            grain_vignette(scene)
            svg = os.path.join(tmp, key + '.svg')
            png = os.path.join(tmp, key + '.png')
            with open(svg, 'w') as f:
                f.write(scene.svg())
            subprocess.run(['rsvg-convert', '-w', '960', '-h', '540', svg, '-o', png], check=True)
            Image.open(png).convert('RGB').save(os.path.join(OUT, f'quest_{key}.webp'), 'WEBP', quality=80, method=6)
            print('wrote', f'quest_{key}.webp')


if __name__ == '__main__':
    main(sys.argv[1:] or list(ALL))
