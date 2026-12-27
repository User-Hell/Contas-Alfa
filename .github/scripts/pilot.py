"""Compare synthetic Android captures. No external services."""
from pathlib import Path
from PIL import Image, ImageChops

approved = Path('docs/piloto/aprovadas')
review = Path('review')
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
        changed = sum(max(pixel) > 12 for pixel in diff.getdata()) / (cur.width * cur.height)
        print(f'- {path.stem} × {label} — {changed:.2%} dos pixels mudaram')
        if label == 'aprovada' and changed > 0.005:
            failed.append(str(ref))
for ref in approved.glob('*.png'):
    if not (review / 'after' / ref.name).exists():
        failed.append(str(ref))
if failed:
    raise SystemExit('Revisar: ' + ', '.join(failed))
