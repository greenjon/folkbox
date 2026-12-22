#!/usr/bin/env python3
"""Repository checks from docs/audit.md's Automatic checks, run by scripts/check.sh.

  source_headers      every first-party source file carries the GPL-2.0-or-later notice (A9)
  rockbox_unmodified  nothing changed inside third_party/rockbox, and it is at the recorded commit (A1, A9)
  version_pins        the NDK and CMake versions agree between Gradle, CI and the F-Droid metadata (A10)
  menu_tree_fresh     docs/manual/menu-tree.md is what scripts/manual_menu_tree.py writes now (A3, A11)
  permissions         the merged manifest asks for no permission outside the list below (A9); needs a build

Usage: scripts/repo_checks.py [CHECK ...]   (all by default)
"""
# SPDX-License-Identifier: GPL-2.0-or-later
import glob
import os
import re
import shutil
import subprocess
import sys
import tempfile

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))

# What the app may ask for, and why. A new one is a decision: add it here with its reason.
PERMISSIONS = {
    "android.permission.FOREGROUND_SERVICE": "playback service",
    "android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK": "playback service type",
    "android.permission.WAKE_LOCK": "playback with the screen off",
    "android.permission.INTERNET": "Online Info (opt-in)",
    "android.permission.ACCESS_NETWORK_STATE": "added by a dependency (in the merged manifest before Online Info too)",
    "llm.slop.folkbox.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION": "added by AndroidX for its own receivers",
}

SOURCE = re.compile(r"\.(kt|kts|java|c|h|cpp|py|sh)$")
NO_HEADER_NEEDED = {"build.gradle.kts", "settings.gradle.kts", "app/build.gradle.kts"}


def git(*args, cwd=ROOT):
    return subprocess.run(["git", *args], cwd=cwd, capture_output=True, text=True, check=True).stdout


def source_headers():
    bad = []
    for path in git("ls-files").splitlines():
        if path.startswith("third_party/") or not SOURCE.search(path) or path in NO_HEADER_NEEDED:
            continue
        full = os.path.join(ROOT, path)
        if not os.path.isfile(full):
            continue
        head = "".join(open(full, encoding="utf-8", errors="replace").readlines()[:45])
        if "GPL-2.0-or-later" not in head and "GNU General Public License" not in head:
            bad.append(path)
    return [f"no GPL-2.0-or-later notice in the first lines: {p}" for p in bad]


def rockbox_unmodified():
    out = []
    status = git("status", "--porcelain", cwd=os.path.join(ROOT, "third_party/rockbox"))
    if status.strip():
        out.append("third_party/rockbox has local changes (fixes go upstream):\n" + status.rstrip())
    sub = git("submodule", "status", "third_party/rockbox").strip()
    if sub.startswith("+"):
        out.append(f"third_party/rockbox is not at the commit the repo records: {sub}")
    return out


def version_pins():
    gradle = open(os.path.join(ROOT, "app/build.gradle.kts")).read()
    ndk = re.search(r'ndkVersion = "([^"]+)"', gradle).group(1)
    cmake = re.search(r'version = "(\d+\.\d+\.\d+)"', gradle[gradle.find("cmake"):]).group(1)
    out = []
    for f in sorted(glob.glob(os.path.join(ROOT, ".github/workflows/*.yml")) + glob.glob(os.path.join(ROOT, "docs/fdroid/*.yml"))):
        text = open(f).read()
        rel = os.path.relpath(f, ROOT)
        for v in set(re.findall(r"ndk[;:]\s*([\d.]+)", text)) - {ndk}:
            out.append(f"{rel}: NDK {v}, Gradle has {ndk}")
        for v in set(re.findall(r"cmake;([\d.]+)", text)) - {cmake}:
            out.append(f"{rel}: CMake {v}, Gradle has {cmake}")
    return out


def menu_tree_fresh():
    rel = "docs/manual/menu-tree.md"
    with tempfile.TemporaryDirectory() as tmp:
        saved = os.path.join(tmp, "menu-tree.md")
        shutil.copy(os.path.join(ROOT, rel), saved)
        try:
            subprocess.run([sys.executable, os.path.join(ROOT, "scripts/manual_menu_tree.py")], cwd=ROOT,
                           capture_output=True, check=True)
            fresh = open(os.path.join(ROOT, rel)).read()
        finally:
            shutil.copy(saved, os.path.join(ROOT, rel))
        if fresh != open(saved).read():
            return [f"{rel} is out of date: run scripts/manual_menu_tree.py"]
    return []


def permissions():
    found = sorted(glob.glob(os.path.join(ROOT, "app/build/intermediates/merged_manifest*/*/*/AndroidManifest.xml")))
    if not found:
        print("permissions: no merged manifest yet (build first); skipped")
        return []
    out = []
    for f in found:
        for p in re.findall(r'<uses-permission[^>]*android:name="([^"]+)"', open(f).read()):
            if p not in PERMISSIONS:
                out.append(f"{os.path.relpath(f, ROOT)}: {p} is not in scripts/repo_checks.py's PERMISSIONS")
    return sorted(set(out))


CHECKS = {f.__name__: f for f in (source_headers, rockbox_unmodified, version_pins, menu_tree_fresh, permissions)}


def main():
    names = sys.argv[1:] or list(CHECKS)
    failed = False
    for n in names:
        problems = CHECKS[n]()
        for p in problems:
            print(f"error: {n}: {p}")
        failed |= bool(problems)
    if failed:
        sys.exit(1)
    print("repo_checks: OK (" + ", ".join(names) + ")")


if __name__ == "__main__":
    main()
