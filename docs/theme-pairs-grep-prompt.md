# Prompt for the P1a grep (for a Gemini agent)

Paste everything below the line.

---

You are doing a read-only audit of Rockbox theme zip files. Do not modify, move or delete anything, and do not
run any extracted file. Extract each zip into its own new, empty directory under a scratch directory you create
(for example `/tmp/pairscan/<zipname>/`), and write your report to `/tmp/pairscan/report.md`.

## Background

Rockbox themes are zips with a `.rockbox/` folder inside. Typical contents:

- `.rockbox/themes/<Name>.cfg`: a `name: value` settings file. Lines like `wps:`, `sbs:`, `fms:`, `backdrop:`,
  `font:` name the theme's files.
- `.rockbox/wps/<Name>.wps`, `.sbs`, `.fms` (skin files) and a folder `.rockbox/wps/<Name>/` with that skin's
  images.
- `.rockbox/backdrops/`, `.rockbox/fonts/`, `.rockbox/icons/`.

I will rename one half of a portrait/landscape pair by changing file names (for example `Orbit.wps` ->
`Orbit-L.wps` and the folder `wps/Orbit/` -> `wps/Orbit-L/`) and editing only the `.cfg` lines that name the
renamed files. That is safe only if the skin files do not name files from outside their own folder. Your job is to
find every place where that assumption fails.

## Input

Portrait zips: `/home/gj/projects/folkbox/temp-themes/fuze+/*.zip`
Landscape zips: `/home/gj/projects/folkbox/temp-themes/ipod-video/*.zip`

Only scan these 26 pairs (portrait zip name -> landscape zip name; match case-insensitively, and the exact file
name may carry a version suffix or `.zip` differences, so look for the closest match in the folder):

Aurora, BBL2 -> BBL2R, Crillum -> Crillum320x240, Elem -> Elem320V1.3, Fuzion+ Light -> FuzionLight,
Interpod, Nightpod, Orbit, Rhombic Green -> Rhombic-Green, Rhombic Red -> Rhombic-Red, Snappy,
SpartanBlack -> SpartanBlack_v1.2, UniCatcher, Widepod 2, arboxWidgets -> arboxWidgets_v10.1,
Carbon Plus -> carbon_plus_320x240, citrate -> Citrate320240, Contrast -> contrast,
cyan -> cyan-v1.0.1-320x240, Film, grunge -> Grunge320, iCatcher, lebellium Samsung-like ->
lebellium_Samsung-like-320x240, medieval, retroTape -> retroTape_v3.0, wavy -> wavy320.

If a zip is missing, say so in the report and carry on.

## What to search for, in every `.wps`, `.sbs` and `.fms` file (both halves)

1. Any occurrence of `/.rockbox`, `.rockbox/` or `ROCKBOX_DIR` (absolute paths into the root). List file, line,
   and the exact text.
2. Any path with a `/` in it inside a skin tag that loads a file: `%x(`, `%X(`, `%xl(`, `%Fl(`, `%Vl(` is a
   viewport label and does NOT load a file, `%Cl`, `%Cd`, `%T(`, `%Xl(`, `%ax(`, `%Sp`, includes, and anything
   that names a `.bmp`, `.png`, `.jpg`, `.fnt`, `.wps`, `.sbs`, `.fms`, `.cfg`, `.lng`. Flag any whose path is
   absolute (starts with `/`) or climbs out of the skin folder (`../`).
3. Any use of the skin's OWN file name or folder name inside the skin (for example a tag that builds
   `Orbit/...` or checks for `Orbit`). Search for the theme name inside its own `.wps/.sbs/.fms` files.
4. Fonts: for each `%Fl(` line, the font file name, and whether that font file exists in the zip under
   `.rockbox/fonts/`. Say which fonts are NOT in the zip (they come from the base install).
5. In each `.cfg`: list every line that names a file (`wps:`, `sbs:`, `fms:`, `rwps:`, `rsbs:`, `rfms:`,
   `backdrop:`, `font:`, `iconset:`, `viewers iconset:`, `statusbar:`, `lang:`, `ui viewport:`, `list viewport:`)
   with its value. Flag anything that is not one of the standard forms.

## Compare the halves

For each pair, list the file names (full relative paths inside `.rockbox/`) that exist in both zips with
DIFFERENT content (compare by hash). Also list files that exist in both with identical content. Do not list
files that exist in only one half.

## Report format (`/tmp/pairscan/report.md`)

1. A summary table: pair name; number of findings in items 1-3 (zero is the good case); fonts not in the zip;
   number of colliding-but-different files; number of identical shared files.
2. Under the table, a section per pair that has any finding in items 1-3, giving file, line and exact text.
3. A final section titled "Breaks the rename assumption" listing only the pairs where a skin names a file by
   absolute path, climbs out of its folder, or uses its own name. If none, write "None found" and say how many
   skin files you scanned in total, so I can tell the scan ran.
4. A section "Anything odd": zips that are not pairs, zips with no `.cfg`, skins that look generated or
   obfuscated, encoding problems.

Report only what you found in the files. Do not guess or fill gaps from knowledge of Rockbox. Quote evidence.
