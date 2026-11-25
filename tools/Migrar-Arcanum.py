#!/usr/bin/env python3
"""Cria um backup ZIP de uma instalação de teste do Arcanum pelo ADB."""
import argparse
import datetime as dt
import json
from pathlib import Path
import sqlite3
import subprocess
import sys
import tempfile
import zipfile

PACKAGE = "br.com.contasalfa"
TABLES = ("transactions", "monthly_budgets", "credit_statements", "shopping_items", "monthly_savings",
          "category_limits", "fixed_items", "monthly_payments", "recurring_statements")
MASCOT = ("confiante", "serio", "seis_olhos", "decepcionado", "machucado")
PREFS_FILE = "files/datastore/contas_alfa_settings.preferences_pb"
PREFS = {"light_theme": bool, "accent_seed": int, "mascot_enabled": bool, "private_home": bool}


def varint(data, pos):
    result = 0
    for shift in range(0, 70, 7):
        byte = data[pos]
        pos += 1
        result |= (byte & 127) << shift
        if byte < 128:
            return result, pos
    raise ValueError("Preferências inválidas.")


def protobuf_fields(data):
    pos = 0
    while pos < len(data):
        tag, pos = varint(data, pos)
        wire = tag & 7
        if wire == 0:
            value, pos = varint(data, pos)
        elif wire in (1, 5):
            size = 8 if wire == 1 else 4
            value = data[pos:pos+size]
            if len(value) != size:
                raise ValueError("Preferências truncadas.")
            pos += size
        elif wire == 2:
            size, pos = varint(data, pos)
            value = data[pos:pos+size]
            if len(value) != size:
                raise ValueError("Preferências truncadas.")
            pos += size
        else:
            raise ValueError("Formato de preferências desconhecido.")
        yield tag >> 3, value


def signed(value, bits):
    mod = 1 << bits
    low = value & (mod - 1)
    return low - mod if low >= mod // 2 else low


def decode_preferences(data):
    output = {}
    for field, entry in protobuf_fields(data):
        if field != 1:
            continue
        pair = dict(protobuf_fields(entry))
        key = pair[1].decode("utf-8")
        for kind, value in protobuf_fields(pair[2]):
            if kind == 1:
                output[key] = bool(value)
            elif kind == 3:
                output[key] = signed(value, 32)
            elif kind == 4:
                output[key] = signed(value, 64)
            elif kind == 5:
                output[key] = value.decode("utf-8")
    result = {key: value for key, value in output.items() if key in PREFS and type(value) is PREFS[key]}
    return output, result


def import_legacy_planning(tables, preferences):
    if preferences.get("planning_in_room") is True:
        return

    def add(table, id_keys, candidate):
        rows = tables.setdefault(table, [])
        if not any(all(row[key] == candidate[key] for key in id_keys) for row in rows):
            rows.append(candidate)

    for key, value in preferences.items():
        if key.startswith("category_limit_") and type(value) is int and value > 0:
            month, name = key.removeprefix("category_limit_").split("_", 1)
            add("category_limits", ("month", "name"), dict(month=month, name=name, cents=value, icon="GENERAL"))
        elif key.startswith("fixed_item_") and isinstance(value, str):
            fixed = json.loads(value)
            add("fixed_items", ("id",), dict(id=key.removeprefix("fixed_item_"), name=fixed["name"],
                cents=fixed["cents"], income=int(fixed["income"]), starts=fixed["month"],
                endsBefore=fixed.get("endsBefore") or None))
        elif key.startswith("fixed_paid_") and type(value) is bool:
            month, item = key.removeprefix("fixed_paid_").split("_", 1)
            add("monthly_payments", ("month", "id"), dict(month=month, id=item, paid=int(value)))


def make_backup(get, temporary, destination):
    db_path = temporary / "contas-alfa.db"
    data = get("databases/contas-alfa.db")
    if not data:
        raise RuntimeError("Banco do Arcanum não encontrado. Abra a versão antiga e confirme seus dados.")
    db_path.write_bytes(data)
    wal = get("databases/contas-alfa.db-wal")
    if wal:
        (temporary / "contas-alfa.db-wal").write_bytes(wal)
    with sqlite3.connect(db_path) as db:
        db.row_factory = sqlite3.Row
        if db.execute("PRAGMA integrity_check").fetchone()[0] != "ok":
            raise RuntimeError("A cópia do banco não passou na verificação. Mantenha o app instalado.")
        schema = db.execute("PRAGMA user_version").fetchone()[0]
        if schema not in range(1, 8):
            raise RuntimeError(f"Esquema {schema} não reconhecido.")
        names = {row[0] for row in db.execute("SELECT name FROM sqlite_master WHERE type='table'")}
        tables = {name: [dict(row) for row in db.execute(f"SELECT * FROM {name}")]
                  for name in TABLES if name in names}
    raw, preferences = decode_preferences(get(PREFS_FILE) or b"")
    import_legacy_planning(tables, raw)
    manifest = {"format": 1, "schema": schema, "createdAt": dt.datetime.now(dt.timezone.utc).isoformat(),
                "tables": tables, "preferences": preferences}
    images = {}
    for mood in MASCOT:
        name = f"gojo_{mood}.image"
        media = get(f"files/{name}")
        if media:
            images[f"mascot/{name}"] = media
    with zipfile.ZipFile(destination, mode="x", compression=zipfile.ZIP_DEFLATED) as archive:
        archive.writestr("arcanum.json", json.dumps(manifest, ensure_ascii=False))
        for name, content in images.items():
            archive.writestr(name, content)
    with zipfile.ZipFile(destination) as archive:
        if archive.testzip() is not None:
            raise RuntimeError("Falha verificando o ZIP gerado.")
    return len(tables.get("transactions", [])), len(tables.get("fixed_items", [])), len(images)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", default="adb", help="Caminho do adb (Platform Tools)")
    parser.add_argument("--serial", help="Identificador do aparelho se houver mais de um")
    parser.add_argument("--output", default="Arcanum-backup-antigo.zip", help="Caminho de saída. Nunca sobrescreve.")
    args = parser.parse_args()
    command = [args.adb] + (["-s", args.serial] if args.serial else [])
    destination = Path(args.output)
    if destination.exists():
        raise RuntimeError("O arquivo de saída já existe. Escolha outro nome com --output.")

    def adb(*parts, check=True):
        result = subprocess.run([*command, *parts], capture_output=True, check=False)
        if check and result.returncode:
            raise RuntimeError(result.stderr.decode("utf-8", errors="replace").strip() or "Falha ao falar com o ADB.")
        return result

    if adb("shell", "run-as", PACKAGE, "id", check=False).returncode:
        raise RuntimeError("O ADB não conseguiu abrir os dados dessa instalação de teste. Não desinstale o app.")
    adb("shell", "am", "force-stop", PACKAGE)

    def get(name):
        exists = adb("shell", "run-as", PACKAGE, "test", "-f", name, check=False)
        if exists.returncode == 1:
            return None
        if exists.returncode:
            raise RuntimeError(f"Não consegui verificar {name}.")
        return adb("exec-out", "run-as", PACKAGE, "cat", name).stdout

    with tempfile.TemporaryDirectory(prefix="arcanum-migracao-") as tmp:
        transactions, fixed, images = make_backup(get, Path(tmp), destination)
    print(f"ZIP verificado: {destination.resolve()}")
    print(f"{transactions} lançamentos, {fixed} fixos e {images} imagens.")
    print("Nenhum dado foi apagado no celular. Guarde o ZIP antes de trocar de versão.")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, IndexError, RuntimeError, sqlite3.Error) as error:
        print(f"Erro: {error}", file=sys.stderr)
        sys.exit(1)
