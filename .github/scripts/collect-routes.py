"""Collect the screenshots sent by captureArcanumRoute in the isolated emulator."""
import base64
from pathlib import Path
import re
import struct

images = {}
for line in (Path("results.txt").read_text() + "\n" + Path("features.txt").read_text()).splitlines():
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
if not {"143", "115", "116", "120", "121", "122", "123", "124", *map(str, range(130, 142))}.issubset(images):
    raise ValueError("Missing captures from route inventory")

# An Android capture is evidence of a state, never a visual approval.
# Resolve destinations by name because the navigation graph can change order.
targets = {
    "home": "13-r5-home.png",
    "extrato": "rev2-extrato-navegacao.png",
    "cartoes": "cards-filled",
    "parcelas": "installments",
    "histcartoes": "annual-invoices",
    "planejar": "16-r5-planejar.png",
    "editarplano": "26-editar-plano.png",
    "limites": "planning-limits",
    "metas": "17-r5-metas.png",
    "meta": "goal-detail",
    "reserva": "reserve",
    "despesasesc": "essential-costs",
    "objreserva": "reserve-136",
    "recomposicao": "reserve-137",
    "histreserva": "reserve-135",
    "listas": "21-carbon-compras.png",
    "fichaitem": "23-carbon-produto.png",
    "checkout": "22-carbon-carrinho.png",
    "confirmacompra": "checkout-carbon-confirm",
    "aquisicoes": "acquisition-history",
    "filtroscompras": "shopping-filters",
    "colecoescompras": "collections",
    "visao": "14-r5-analises.png",
    "gastos": "spending-analysis",
    "evolucao": "24-evolucao.png",
    "diagnostico": "monthly-diagnostics",
    # Route 124 keeps the real data path. Route 143 uses the HTML sample times.
    "habitos": "habits-html-clock",
    "planorealidade": "plan-comparison",
    "projecao": "tool-projection",
    "simulador": "general-simulator",
    "agenda": "calendar",
    "fixos": "fixed-center",
    "assinaturas": "fixed-subscriptions",
    "histfixos": "fixed-realization-history",
    "ajustes": "settings",
    "aparencia": "appearance",
    "layout": "layout-options",
    "kyu": "kyu",
    "expressao": "kyu-expression",
    "graficos": "chart-preview",
    "navegacao": "navigation-settings",
    "notificacoes": "notices",
    "prefs": "preferences",
    "backup": "backup-settings",
    "dados": "storage-settings",
}
captured = {route.split("/")[0]: f"route-{index}.png" for index, (route, _) in images.items()}
missing = []
with (out / "matriz.tsv").open("w", encoding="utf-8") as table:
    print("HTML", "Android", "Captura", "Paridade", sep="\t", file=table)
    for destination, source in targets.items():
        filename = source if source.endswith(".png") else captured.get(source)
        if not filename or not (out / filename).is_file():
            missing.append(destination)
        print(destination, source, filename or "", "pendente", sep="\t", file=table)
if len(targets) != 45 or missing:
    raise ValueError(f"Incomplete route matrix: {missing}")
