"""Capture the same three app surfaces on both versions in the CI emulator."""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path


PACKAGE = "br.com.contasalfa"
OUTPUT = Path("arcanum-ui")
PHASE = sys.argv[1]


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=35)


def node(label, field=False):
    for _ in range(6):
        adb("shell", "uiautomator", "dump", "/sdcard/arcanum-ui.xml")
        tree = ET.fromstring(adb("shell", "cat", "/sdcard/arcanum-ui.xml"))
        for item in tree.iter("node"):
            if label in (item.attrib.get("text"), item.attrib.get("content-desc")) or (
                field and item.attrib.get("class") == "android.widget.EditText"
            ):
                return item
        time.sleep(.4)
    raise RuntimeError("Visible control missing: " + label)


def tap(label, field=False):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node(label, field).attrib["bounds"]))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(.35)


def capture(name):
    with (OUTPUT / f"{PHASE}-{name}.png").open("wb") as target:
        target.write(adb("exec-out", "screencap", "-p"))


OUTPUT.mkdir(exist_ok=True)
adb("shell", "pm", "clear", PACKAGE)
adb("shell", "am", "start", "-W", "-n", PACKAGE + "/.MainActivity")
node("Arcanum")
tap("Planejar")
tap("+ Novo fixo")
node("Novo fixo mensal" if PHASE == "antes" else "Novo fixo")
capture("novo-fixo")
adb("shell", "input", "keyevent", "KEYCODE_BACK")
tap("Compras" if PHASE == "antes" else "Listas")
tap("+ Novo item")
node("Novo item")
capture("novo-item")
tap("Nome", field=True)
adb("shell", "input", "text", "Filtro%sde%scafe")
adb("shell", "input", "keyevent", "KEYCODE_BACK")
tap("Salvar item")
node("Filtro de cafe")
capture("listas")

