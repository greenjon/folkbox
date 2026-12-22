#!/usr/bin/env python3
"""Check Folkbox's translations against the English strings (docs/audit.md, A8).

For each values-*/ folder: no key English doesn't have, the same placeholders as English (per string, per plural
item "other", per array item), no unescaped apostrophe, and well-formed XML. Missing keys are listed; with --strict
they fail the check too (release.sh). values-en-rUS holds only US spellings, so its missing keys are fine.

Usage: scripts/strings_parity.py [--strict]
"""
# SPDX-License-Identifier: GPL-2.0-or-later
import glob
import os
import re
import sys
import xml.etree.ElementTree as ET

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res")
PARTIAL = {"values-en-rUS"}
FALLBACK = {"app_name"}  # left to fall back to English on purpose
PH = re.compile(r"%(?:(\d+)\$)?[-#+ 0,(]*\d*(?:\.\d+)?([sdfxXc])")


def placeholders(text):
    out = []
    for i, m in enumerate(PH.finditer((text or "").replace("%%", ""))):
        out.append((m.group(1) or str(i + 1), m.group(2)))
    return sorted(out)


def raw_texts(path):
    """Each string's raw XML text, for the apostrophe check."""
    src = open(path, encoding="utf-8").read()
    return re.findall(r"<(?:string|item)\b[^>]*>(.*?)</(?:string|item)>", src, re.S)


def load(folder, errors):
    """name -> list of (part, text): one part for a string, one per array item, the "other" item of a plural."""
    out = {}
    for path in sorted(glob.glob(os.path.join(folder, "strings*.xml"))):
        rel = os.path.relpath(path, RES)
        try:
            root = ET.parse(path).getroot()
        except ET.ParseError as e:
            errors.append(f"{rel}: not well-formed XML: {e}")
            continue
        for raw in raw_texts(path):
            body = re.sub(r"<[^>]+>", "", raw)
            if body.startswith('"') and body.endswith('"'):
                continue
            if re.search(r"(?<!\\)'", body):
                errors.append(f"{rel}: unescaped apostrophe in: {body[:60]}")
        for el in root:
            name = el.get("name")
            if name is None or el.get("translatable") == "false":
                continue
            if el.tag == "string":
                out[name] = [("", "".join(el.itertext()))]
            elif el.tag == "string-array":
                out[name] = [(str(i), "".join(it.itertext())) for i, it in enumerate(el.findall("item"))]
            elif el.tag == "plurals":
                other = [it for it in el.findall("item") if it.get("quantity") == "other"]
                out[name] = [("other", "".join(other[0].itertext()))] if other else []
    return out


def main():
    strict = "--strict" in sys.argv[1:]
    errors, missing = [], {}
    base = load(os.path.join(RES, "values"), errors)
    for folder in sorted(glob.glob(os.path.join(RES, "values-*"))):
        loc = os.path.basename(folder)
        if not glob.glob(os.path.join(folder, "strings*.xml")):
            continue
        have = load(folder, errors)
        for name, parts in have.items():
            if name not in base:
                errors.append(f"{loc}: {name} is not in values/")
                continue
            eng = dict(base[name])
            for part, text in parts:
                if part in eng and placeholders(text) != placeholders(eng[part]):
                    errors.append(f"{loc}: {name}{'[' + part + ']' if part else ''} placeholders "
                                  f"{placeholders(text)} differ from English {placeholders(eng[part])}")
        if loc not in PARTIAL:
            gone = sorted(set(base) - set(have) - FALLBACK)
            if gone:
                missing[loc] = gone
    for e in errors:
        print("error:", e)
    if missing:
        keys = sorted({k for v in missing.values() for k in v})
        print(f"{'error' if strict else 'note'}: {len(keys)} English strings are untranslated in "
              f"{len(missing)} languages: {', '.join(keys[:12])}{' ...' if len(keys) > 12 else ''}")
    if errors or (strict and missing):
        sys.exit(1)
    print("strings_parity: OK")


if __name__ == "__main__":
    main()
