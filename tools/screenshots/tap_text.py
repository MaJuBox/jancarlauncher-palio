#!/usr/bin/env python3
"""Toca num elemento da tela pelo texto (best-effort: nunca falha o job).

Uso: tap_text.py "OBD"
- Despeja a hierarquia com `uiautomator dump`, procura um nó cujo `text` ou
  `content-desc` contenha o texto (sem diferenciar maiúsculas), toca no centro
  dele e imprime FOUND/MISS. Sem o texto na tela, só imprime MISS e sai 0.
"""
import subprocess
import sys
import xml.etree.ElementTree as ET

PKG_DUMP = "/sdcard/window_dump.xml"


def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True)


def main():
    if len(sys.argv) < 2:
        print("uso: tap_text.py <texto>")
        return 0
    needle = sys.argv[1].lower()
    adb("shell", "uiautomator", "dump", PKG_DUMP)
    adb("pull", PKG_DUMP, "/tmp/window_dump.xml")
    try:
        root = ET.parse("/tmp/window_dump.xml").getroot()
    except Exception as e:  # noqa: BLE001 - sem dump, sem toque
        print(f"MISS {sys.argv[1]} (sem dump: {e})")
        return 0
    for node in root.iter("node"):
        text = (node.get("text") or "") + " " + (node.get("content-desc") or "")
        if needle in text.lower():
            bounds = node.get("bounds", "")
            try:
                (x1, y1), (x2, y2) = (
                    tuple(map(int, p.strip("[]").split(",")))
                    for p in bounds.replace("][", "|").split("|")
                )
            except Exception:  # noqa: BLE001 - bounds inválido, tenta o próximo
                continue
            x, y = (x1 + x2) // 2, (y1 + y2) // 2
            adb("shell", "input", "tap", str(x), str(y))
            print(f"FOUND {sys.argv[1]} em {x},{y}")
            return 0
    print(f"MISS {sys.argv[1]}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
