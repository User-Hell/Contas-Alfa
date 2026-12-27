"""Recupera somente as cenas PNG emitidas pelo piloto, sem depender de artefatos."""
import base64
import io
from pathlib import Path
import re
import sys

from PIL import Image

parts = {}
for line in sys.stdin:
    m = re.search(r'PILOT ((?:before|after)/[a-z0-9-]+) ([A-Za-z0-9+/=]+)\s*$', line)
    if m:
        parts.setdefault(m[1], []).append(m[2])
for name, chunks in parts.items():
    data = base64.b64decode(''.join(chunks), validate=True)
    with Image.open(io.BytesIO(data)) as photo:
        assert photo.format == 'PNG' and photo.size == (390, 844), name
        photo.verify()
    path = Path('review') / (name + '.png')
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)
print(len(parts), 'capturas recuperadas')
scenes = Path('.github/scripts/pilot-scenes.txt').read_text().splitlines()
if set(parts) != {f'{phase}/{name}' for phase in ['before', 'after'] for name in scenes}:
    raise SystemExit('Lote incompleto')
