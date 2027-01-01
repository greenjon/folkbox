# Post-process settings_dump output into the app asset:
#  - "@0x..." function addresses -> symbol names (from nm)
#  - LANG_* names for every language string (from lang_enum.h)
#  - Cuesheet Support, which Rockbox removed (cuesheets are always read there) and
#    Folkbox keeps: the setting as it was in 3a299f5, last in the table, and its menu
#    item after Constrain Auto-Change. Its titles are in cuesheet_titles.json.
#
# SPDX-License-Identifier: GPL-2.0-or-later
import json, os, re, subprocess, sys

exe, raw, rb, out = sys.argv[1:5]
build = os.path.dirname(exe)

syms = {}
for line in subprocess.run(["nm", exe], capture_output=True, text=True).stdout.splitlines():
    p = line.split()
    if len(p) == 3:
        syms[int(p[0], 16)] = p[2]

text = open(raw).read()
text = text.replace('"@(nil)"', "null")
text = re.sub(r'"@0x([0-9a-f]+)"',
              lambda m: json.dumps(syms.get(int(m.group(1), 16), "?" + m.group(1))), text)
data = json.loads(text)

# lang_enum.h lists LANG_* in index order.
names = []
for line in open(os.path.join(build, "lang_enum.h")):
    m = re.match(r"\s*(LANG_[A-Z0-9_]+|VOICE_[A-Z0-9_]+)\s*,", line)
    if m:
        names.append(m.group(1))
strings = data.pop("lang_strings")
data["lang"] = {n: strings[i] for i, n in enumerate(names) if i < len(strings) and strings[i]}
# The LANG_* name of each id, for the {"lang": id} texts in settings and menus.
data["lang_names"] = names[:len(strings)]

CUE = "LANG_CUESHEET_ENABLE"
if any(s["cfg"] == "cuesheet support" for s in data["settings"]):
    sys.exit("Rockbox has Cuesheet Support again: take it out of gen_settings.py")
titles = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "cuesheet_titles.json"), encoding="utf-8"))
data["lang"][CUE] = titles["english"]


def text(name):
    return {"lang": names.index(name), "text": data["lang"][name]}


F_BANFROMQS_BOOL = 2147483667  # OFFON_SETTING(F_BANFROMQS, ...) as settings_dump printed it
data["settings"].append({
    "index": len(data["settings"]), "cfg": "cuesheet support", "flags": F_BANFROMQS_BOOL, "var_type": 3,
    "offset": -1, "title": text(CUE), "default": False, "kind": "bool",
    "bool": {"callback": None, "yes": text("LANG_SET_BOOL_YES"), "no": text("LANG_SET_BOOL_NO"), "cfg_vals": "off,on"}})


def add_cuesheet(menu):
    """Put the item after Constrain Auto-Change; returns how many places it went."""
    n, items = 0, []
    for item in menu.get("items", []):
        n += add_cuesheet(item)
        items.append(item)
        i = item.get("setting", -1)
        if i >= 0 and data["settings"][i]["cfg"] == "constrain next folder":
            items.append({"type": 1, "flags": 1, "callback": None, "setting": len(data["settings"]) - 1})
            n += 1
    if items:
        menu["items"] = items
    return n


if add_cuesheet(data["menu"]) != 1:
    sys.exit("no single place for Cuesheet Support in the menus")

rev = subprocess.run(["git", "-C", rb, "rev-parse", "--short", "HEAD"],
                     capture_output=True, text=True).stdout.strip()
data["rockbox_revision"] = rev

os.makedirs(os.path.dirname(out), exist_ok=True)
with open(out, "w") as f:
    json.dump(data, f, separators=(",", ":"))
print(f"{len(data['settings'])} settings, {len(data['lang'])} strings, rockbox {rev} -> {out}")
