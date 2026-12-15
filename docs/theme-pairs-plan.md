# Folkbox: curated portrait and landscape theme pairs

Status: draft 2026-12-15, nothing built. P0 done by hand. P1 direction: **A, rename at build time** (chosen 2026-12-15 after the code
check below). Next: P1a grep, then the BBL2/Elem pilot. Goes with `docs/theme-guide-plan.md` (T4 licence rules),
`docs/theme-fit-plan.md` (F2 slots, built) and `docs/theme-pairs-2026-12-15.md` (the name-matched list).

## Problem

Folkbox has a slot per orientation (`theme-portrait.cfg`, `theme-landscape.cfg`; "Own Theme in Landscape" is
built). Using one theme in both orientations today means finding a 240×320 theme and a 320×240 theme on
themes.rockbox.org, downloading two zips, installing both with "Install Theme Package…", then picking each in its
own orientation. Most people won't do that. Only 31 of the 90 portrait themes even have a same-named landscape
one, so the user can't tell which themes work as a pair.

## Idea

Publish a short, checked list of themes as **pair packages**. One download, one "Install Theme Package…", and
both orientations are set up.

## Licence (settles what we may ship)

Themes carry their licence inside the package, in the `.cfg` header, so it travels with them. A sample
(OneBit_OLED):

    # CC BY-SA 3.0 ... Credits ... reused under CC-BY-SA and GPL V3 respectively.

CC BY-SA and GPL both allow redistribution, including commercially, with credit, a link to the licence and no
change to the notices. That gives these rules:

1. **Change only names.** The only edit is renaming the landscape half's files (see P0 result below). Content
   isn't touched. CC BY-SA and GPL allow adaptations if the licence stays and the change is stated; the pair
   package says so in a notice. A pair whose licence doesn't allow adaptations isn't renamed, so isn't shipped.
2. **Keep every header and licence file** as the author wrote them.
3. **Add no licence of ours to the theme.** Credit goes in a `CREDITS` list in the repo and in the manual:
   name, author, licence, link to the themes.rockbox.org page.
4. **Include a pair only if its licence is stated and allows redistribution** (CC BY, CC BY-SA, GPL, public
   domain) in both halves. If a half states nothing, ask the author, as T4 says; if they don't answer, leave it out.
   CC BY-NC would need a second look (a free app can usually use it, but check).
5. Combinations that mix licences (CC BY-SA assets next to a GPL theme) are fine as separate files in one
   download. We don't merge them.

I have seen one header. Step 0 finds out how typical it is before any other work.

## Plan

### P0. Survey (no code)

Download the 31 matched pairs from themes.rockbox.org and read the `.cfg` headers and any licence files.
The TSV has no URLs, so these are fetched by hand from the site. Record the result in a `licence` column
added to `docs/theme-pairs-2026-12-15.tsv`.

Open each pair's two `.cfg` files and the previews to check that it is a real pair: same look, two shapes.
Keep the pairs that pass. I expect around 10 to 15; the same-author ones are most likely
(Cyan, Orbit, Snappy, Nightpod, Interpod, Widepod 2, Amarok). Then add the portrait themes with differently
named ports, which the name matching missed.

### P0 result (2026-12-15): halves collide, so they can't be installed as they are

Checked the 24 portrait zips in `temp-themes/fuze+` against their landscape zips in `temp-themes/ipod-video`.
Of the 21 real pairs, **19 use the same file names for different content**: the same `themes/X.cfg`,
`wps/X.wps`, `wps/X/` folder and `backdrops/X.bmp` in both. Orbit, for example, has 9 shared paths that differ.
Only BBL2 (`BBL2.cfg` vs `BBL2R.cfg`) and Elem (`Elem.cfg` vs `Elem3.cfg`, 4 shared files, all identical)
install together unchanged. Two of 24 aren't pairs (the landscape `rockbox.zip` is another theme, `bayer`; there
is no landscape Rockboxed). The app has one fixed root (`filesDir/rockbox`, and `ROCKBOX_DIR` is compiled into
the native code), so a per-half root would be a native change.

Licences found in the `.cfg` header or a top-level file: CC-BY-SA for BBL2, Rhombic Green/Red, Cyan, Contrast,
Film, citrate, Snappy, Orbit, Interpod, Nightpod, Widepod 2, Carbon Plus, SpartanBlack, arboxWidgets, retroTape
and Aurora (landscape half; GPLv2+ / CC-BY-SA); medieval (landscape half only). **None found** for Crillum, Elem,
Fuzion+ Light, grunge, iCatcher, UniCatcher, lebellium Samsung-like, wavy: those need the author's answer
(or a look inside the `.wps` files) before shipping.

### P1. Pair package: how to avoid the collisions (A chosen)

What the code check (2026-12-15) found:

- The installer (`ThemeFiles.install`) keeps only zip entries containing `.rockbox/`, overwrites silently
  (`copyTo(overwrite = true)`, l.260-266) and does no collision detection between packages. A pair built with
  distinct names installs unchanged.
- Skin images resolve relative to the `.wps` name: `wps/X.wps` loads from `wps/X/`, and wps backdrops use the same
  folder (`skin_parser.c:2732-2737`). Renaming the `.wps` and its folder is therefore self-consistent. Only the
  `.cfg` lines `wps:`, `sbs:`, `backdrop:` (absolute) and `font:` (bare name) name files from outside.
- The engine has one global `rockbox_dir` (`engine/sb_engine.c:98-115`, set by `nativeSetRockboxDir`). A second
  root per slot would mean switching it and reloading skins and fonts on every rotation.
- The `.cfg` has no include or relative-path mechanism (`settings_load_config`, `settings.c:417`).

**A. Rename at build time (chosen).** A script (in the themes repo) builds each pair package:

1. Rename the landscape half's files whose names collide with a differing file in the portrait half, using an `-L`
   suffix (`Orbit.cfg` -> `Orbit-L.cfg`, `wps/Orbit.wps` -> `wps/Orbit-L.wps`, `wps/Orbit/` -> `wps/Orbit-L/`).
   The landscape half always gets its own `.cfg`, even when the two halves' `.cfg` files are identical
   (UniCatcher, iCatcher).
2. Rewrite only the `.cfg` lines that name renamed files. **Skin files (`.wps`, `.sbs`, `.fms`) are not edited**,
   unless P1a finds absolute `/.rockbox/` paths inside them. This keeps the modification to names alone.
3. Identical files in both halves (Inter fonts, icons) are kept once. Fonts are renamed only if they collide with
   different content.
4. Add the adaptation notice from the licence section, and a pair marker `.rockbox/themes/<Name>.pair` naming the
   two `.cfg` files. It has to sit under `.rockbox/` because the installer drops anything else, and there it is
   recorded in the package file list and deleted with the package.
5. Self-check after each build: every path a `.cfg` names exists in the zip; the app's installer reports no
   failures for the package.

Why not in the app: one script run per pair, checked once, instead of a path rewriter running on every phone.
The cost is that the landscape half is a modified copy, so it follows the licence rules above.

**App work** (new, small):

- **A slot helper in `ui/ThemeSizes.kt`.** Setting a slot is not one call today. It means writing
  `theme-<slot>.cfg`, setting `LANDSCAPE_THEME` to 1, and handling the `theme-slot` marker so `swapThemeSlot`
  doesn't overwrite the new file with the live settings. Wrap that in one function and test it.
- **Confirm before using the pair.** The slots hold the user's current theme. After install, ask "Use this pair
  now?" and set the slots only on yes. Never replace them silently.
- Per-package delete (`packageOf`, `delete`): the pair is one package with two `themes/*.cfg`, so it deletes as
  one item, and shared files are protected by the existing check.
- Known, not fixed here: installing two separate colliding themes still overwrites silently. Record it in
  `docs/DIFFERENCES.md` if it isn't there already.

**Rejected**

- **B. Native root per slot.** Nothing modified, so no licence question, but the largest change, with the most
  ways to break existing themes (see the `rockbox_dir` finding).
- **D. Rename at install time, in the app.** Same renaming as A, repeated on every phone, plus a path rewriter.
- **E. Separate downloads and a "use these together" page.** Fine as a stopgap, but the user still installs twice
  and sets two slots.
- **C. Pairs only where nothing collides** is not a strategy (about 2 pairs) but it is the **pilot**: BBL2
  (`BBL2.cfg` vs `BBL2R.cfg`) and Elem (`Elem.cfg` vs `Elem3.cfg`) need no renaming, so they test the pair marker,
  the slot helper and the confirm prompt with no licence or rename risk.

**P1a. Grep (before the script).** Search every candidate pair's skin files for absolute `/.rockbox` paths and
any other reference that names a file from outside the skin folder (`skin_parser.c:1401` takes root-prefixed
paths). Prompt: `docs/theme-pairs-grep-prompt.md`. If nothing turns up, the script never touches skin content.

**Acceptance (for A):**

- Install one pair from a file; the confirm prompt appears; on yes, portrait and landscape each show the right
  theme with no further choices.
- Rotate on the emulator: each orientation keeps its theme, and nothing falls back to the default.
- The install report lists no failures.
- Deleting the pair removes both halves and leaves unrelated themes alone.
- The user's existing slots are untouched if they answer no.

### P2. Hosting and finding them

No network in the app (no INTERNET permission today; this keeps it that way). Host the pair zips as assets of a
GitHub release in this repo, with a `docs/` page (and a manual section) listing each pair: preview, author,
licence, link. The user downloads one file in the phone's browser and picks it with "Install Theme Package…".

Release size: a few MB per pair; ten pairs is well under the GitHub limit. F-Droid builds the app, not the
hosted zips, so the metadata is unaffected.

### P3 (only if people use it). In-app catalogue

An in-app list with downloads needs INTERNET, a catalogue file, and care about a privacy stance the app has
today (nothing leaves the phone). I'd skip it until P1 and P2 show that finding the file is the sticking point.

## Not doing

- Changing any author's design (renaming files for a pair is the only edit). Re-theming is T4 (native rebuilds), a separate gate.
- Mirroring the whole site, or pairs with no verified licence.
- Matching by name alone. Every pair is looked at first.

## Decisions

1. P0 is by hand: the user downloads, we check (2026-12-15).
2. **Pairs live in a separate `folkbox-themes` repo** (decided 2026-12-15). Zips are large binaries, and a
   separate repo keeps them out of the app's history and tags. It holds the zips as release assets, the build
   script (if A), `CREDITS` and the pairs page. The app repo links to it from the manual.
3. Mixed-author pairs are allowed if both licences pass (2026-12-15). If they look too different in
   testing, prune.
4. **How the two halves avoid colliding: A, rename at build time** (2026-12-15, after the code check in P1).
   B, D and E are rejected; C is the pilot. Nothing is built yet.

## Next steps

1. P1a: run the grep (`docs/theme-pairs-grep-prompt.md`) and read the result. It decides whether skin files are
   ever edited.
2. Pilot with BBL2 and Elem: slot helper, `.pair` marker, install-time confirm prompt, manual section. Test on the
   emulator first; back up the phone's playlist and settings before touching the phone.
3. Create `folkbox-themes` and add the licence-clear pairs from the P0 table.
4. Build the first renamed pair (Orbit: same author, CC-BY-SA, 9 colliding files), then the rest.
5. Compare previews for each pair to check they are one design.
6. Ask the authors of the eight no-licence themes (or find the licence in their `.wps` files).

## Appendix: P0 table (2026-12-15)

Portrait zips from `temp-themes/fuze+`, landscape zips from `temp-themes/ipod-video` (local only, not in git).
"Clash" = file names present in both halves with different content. "Licence" = what the `.cfg` header or a
top-level file says; blank means none found, not none exists.

| Theme | Landscape zip | Clash | Licence |
|-------|---------------|-------|---------|
| Aurora | Aurora | 2 | landscape: GPLv2+ / CC-BY-SA |
| BBL2 | BBL2R | none (names differ) | CC-BY-SA |
| Crillum | Crillum320x240 | 12 | |
| Elem | Elem320V1.3 | none (Elem3.cfg) | |
| Fuzion+ Light | FuzionLight | 3 | |
| Interpod | Interpod | 19 | CC-BY-SA (+ Inter font licence) |
| Nightpod | Nightpod | 20 | CC-BY-SA (+ Inter) |
| Orbit | Orbit | 9 | CC-BY-SA (+ Inter) |
| Rhombic Green | Rhombic-Green | 15 | CC-BY-SA 3.0 |
| Rhombic Red | Rhombic-Red | 13 | CC-BY-SA 3.0 |
| Snappy | Snappy | 11 | CC-BY-SA |
| SpartanBlack | SpartanBlack_v1.2 | 7 | CC-BY-SA 3.0, attribution text required |
| UniCatcher | UniCatcher | 1 (`wps/UniCatcher.wps`) | |
| Widepod 2 | Widepod 2 | 7 | CC-BY-SA (+ Inter) |
| arboxWidgets | arboxWidgets_v10.1 | 11 | CC-BY-SA 3.0, attribution text required |
| Carbon Plus | carbon_plus_320x240 | 7 | CC-BY-SA 3.0 (+ icon licence file) |
| citrate | Citrate320240 | 3 | CC-BY-SA |
| Contrast | contrast | 7 | CC-BY-SA 3.0 |
| cyan | cyan-v1.0.1-320x240 | 4 | CC-BY-SA 3.0 |
| Film | Film | 4 | CC-BY-SA 3.0 |
| grunge | Grunge320 | 7 | |
| iCatcher | iCatcher | 1 (`wps/iCatcher.wps`) | |
| lebellium Samsung-like | lebellium_Samsung-like-320x240 | 10 | |
| medieval | medieval | 5 | landscape only: CC-BY-SA |
| retroTape | retroTape_v3.0 | 21 | CC-BY-SA 3.0, attribution text required |
| wavy | wavy320 | 7 | |
| RBx | none (local `rockbox.zip` is `bayer`) | | CC-BY-SA 3.0 (portrait) |
| Rockboxed | none | | |

Notes: UniCatcher and iCatcher have an identical `.cfg` in both halves and differ only in the `.wps`, so a
rename would also need a second `.cfg`. SpartanBlack, arboxWidgets and retroTape ask that "Modified/Derived
from ... by Humberto Santana" attribution text goes with any modified copy: a rename counts, so the notice must
use that wording.
