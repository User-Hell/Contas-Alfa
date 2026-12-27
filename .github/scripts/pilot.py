"""Compare synthetic Android captures. No external services."""
from pathlib import Path
from PIL import Image, ImageChops

approved = Path('docs/piloto/aprovadas')
review = Path('review')
scenes = Path('.github/scripts/pilot-scenes.txt').read_text().splitlines()
for phase in ('before', 'after'):
    if {p.stem for p in (review / phase).glob('*.png')} != set(scenes):
        raise SystemExit(f'Cenas ausentes ou inesperadas em {phase}')
failed = []
print('### Comparação visual — aprovação estética manual pendente')
for path in sorted((review / 'after').glob('*.png')):
    cur = Image.open(path).convert('RGB')
    for label, folder in [('base', review / 'before'), ('aprovada', approved)]:
        ref = folder / path.name
        if label == 'aprovada' and not ref.exists():
            print(f'- {path.stem} sem referência aprovada')
            continue
        old = Image.open(ref).convert('RGB')
        if old.size != cur.size:
            failed.append(str(ref))
            continue
        diff = ImageChops.difference(cur, old)
        if path.name.startswith("rev2-extrato-"):
            # UiAutomation captures the Android status bar, including the real system clock.
            diff = diff.crop((0, 24, diff.width, diff.height))
        red, green, blue = diff.split()
        peak = ImageChops.lighter(red, ImageChops.lighter(green, blue))
        changed = sum(peak.histogram()[13:]) / (diff.width * diff.height)
        print(f'- {path.stem} × {label} — {changed:.2%} dos pixels mudaram')
        if label == 'aprovada' and changed > 0.005:
            failed.append(str(ref))
for ref in approved.glob('*.png'):
    if not (review / 'after' / ref.name).exists():
        failed.append(str(ref))
if failed:
    raise SystemExit('Revisar: ' + ', '.join(failed))
