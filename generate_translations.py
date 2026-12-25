#!/usr/bin/env python3
# -*- coding: utf-8 -*-

import os
import re
import shutil
import sys
import xml.etree.ElementTree as ET

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "scripts"))

from i18n_b1 import LANGS_B1, DATA_B1
from i18n_b2 import LANGS_B2, DATA_B2
from i18n_b3 import LANGS_B3, DATA_B3
from i18n_b4 import LANGS_B4, DATA_B4

BASE_STRINGS_PATH = "app/src/main/res/values/strings.xml"
RES_DIR = "app/src/main/res"

TARGET_LOCALES = list(LANGS_B1 + LANGS_B2 + LANGS_B3 + LANGS_B4)
PLACEHOLDER_RE = re.compile(r"%(?:\d+\$)?[-#+ 0,(]*(?:\d+)?(?:\.\d+)?[a-zA-Z]|%%")


def parse_base_strings():
    tree = ET.parse(BASE_STRINGS_PATH)
    root = tree.getroot()
    base = {}
    for elem in root.findall("string"):
        name = elem.get("name")
        base[name] = elem.text or ""
    return base


def escape_xml(s):
    if s is None:
        return ""
    s = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    # Protect already escaped quotes before normalizing raw quotes
    s = s.replace('\\"', '"').replace("\\'", "'")
    s = s.replace("'", "\\'").replace('"', '\\"')
    return s


def build_lang_maps():
    lang_maps = {code: {} for code in TARGET_LOCALES}
    for langs, data in (
        (LANGS_B1, DATA_B1),
        (LANGS_B2, DATA_B2),
        (LANGS_B3, DATA_B3),
        (LANGS_B4, DATA_B4),
    ):
        for key, vals in data.items():
            if len(vals) != len(langs):
                raise ValueError(f"Key '{key}' expected {len(langs)} entries for {langs}, got {len(vals)}")
            for idx, code in enumerate(langs):
                lang_maps[code][key] = vals[idx]
    return lang_maps


def prune_unused_value_dirs():
    keep = {"values"} | {f"values-{code}" for code in TARGET_LOCALES}
    removed = []
    for entry in os.listdir(RES_DIR):
        if entry.startswith("values") and entry not in keep:
            path = os.path.join(RES_DIR, entry)
            if os.path.isdir(path):
                shutil.rmtree(path)
                removed.append(entry)
    if removed:
        print("Pruned unused resource dirs:", ", ".join(sorted(removed)))


def validate_and_write():
    base_strings = parse_base_strings()
    lang_maps = build_lang_maps()

    base_keys = set(base_strings.keys())
    errors = []

    for code in TARGET_LOCALES:
        tmap = lang_maps[code]
        tkeys = set(tmap.keys())
        missing = sorted(base_keys - tkeys)
        extra = sorted(tkeys - base_keys)
        if missing:
            errors.append(f"[{code}] missing keys ({len(missing)}): {missing[:10]}")
        if extra:
            errors.append(f"[{code}] extra keys ({len(extra)}): {extra[:10]}")

        for key, base_val in base_strings.items():
            if key not in tmap:
                continue
            trans_val = tmap[key]
            base_ph = sorted(PLACEHOLDER_RE.findall(base_val))
            trans_ph = sorted(PLACEHOLDER_RE.findall(trans_val))
            if base_ph != trans_ph:
                errors.append(
                    f"[{code}] placeholder mismatch for '{key}': base={base_ph} vs trans={trans_ph} ('{trans_val}')"
                )
            if key == "dl_status_speed_threads" and "• %2$d" not in trans_val:
                errors.append(f"[{code}] dl_status_speed_threads missing '• %2$d': {trans_val}")
            if key == "dl_status_speed_single" and "• 1" not in trans_val:
                errors.append(f"[{code}] dl_status_speed_single missing '• 1': {trans_val}")

    if errors:
        for e in errors:
            print("ERROR:", e)
        raise SystemExit(1)

    prune_unused_value_dirs()

    for code in TARGET_LOCALES:
        dir_path = os.path.join(RES_DIR, f"values-{code}")
        os.makedirs(dir_path, exist_ok=True)
        out_file = os.path.join(dir_path, "strings.xml")

        lines = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>"]
        for key in base_strings:
            val = lang_maps[code][key]
            escaped = escape_xml(val)
            lines.append(f'    <string name="{key}">{escaped}</string>')
        lines.append("</resources>")
        lines.append("")

        with open(out_file, "w", encoding="utf-8") as f:
            f.write("\n".join(lines))

        # Re-parse written XML to guarantee valid Android resource XML
        parsed = ET.parse(out_file).getroot().findall("string")
        assert len(parsed) == len(base_strings), f"{out_file} parsed {len(parsed)} != {len(base_strings)}"
        print(f"Generated {out_file} with {len(parsed)} strings (validated).")

    print(f"Successfully generated and validated all {len(TARGET_LOCALES)} language files!")


if __name__ == "__main__":
    validate_and_write()
