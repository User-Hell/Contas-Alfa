"""Collect the screenshots sent by captureArcanumRoute in the isolated emulator."""
import base64
from pathlib import Path
import re
import struct

images = {}
for line in Path("features.txt").read_text().splitlines():
    match = re.search(r"ARC_ROUTE=(\d+) (\S+) (\d+) ([A-Za-z0-9+/=]+)", line)
    if not match:
        continue
    index, route, part, chunk = match.groups()
    if int(part) == 0:
        images[index] = (route, [])
    name, parts = images[index]
    if route != name or int(part) != len(parts):
        raise ValueError(f"Incomplete screenshot of {route}")
    parts.append(chunk)

out = Path("visual-review")
out.mkdir(exist_ok=True)
with (out / "rotas.tsv").open("w") as table:
    for index, (route, parts) in images.items():
        png = base64.b64decode("".join(parts), validate=True)
        if png[:8] != b"\x89PNG\r\n\x1a\n" or struct.unpack(">II", png[16:24]) != (390, 844):
            raise ValueError(f"Unexpected viewport in {route}")
        path = out / f"route-{index}.png"
        path.write_bytes(png)
        print(path.name, route, sep="\t", file=table)
if not {"120", "121", "122", "123"}.issubset(images):
    raise ValueError("Missing captures from Settings and Shopping")
