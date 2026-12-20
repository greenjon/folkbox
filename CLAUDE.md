# Folkbox

Android music player in Kotlin (Compose, Media3) on Rockbox's own codec and DSP library, built with the NDK.
`docs/ROADMAP.md` has the plans, and `docs/manual/` is the user manual.

## Checks

- `scripts/check.sh` runs the unit tests, the release lint and a debug build, the same as CI. Run it before calling work done.
- It needs Rockbox's codecs: run `android-native/build_rockbox.sh` once per checkout.
- Skill `verify`: look at a change in the running app.

## Rules

- **Record every difference from Rockbox** in `docs/DIFFERENCES.md` in the same change, including Android limits and things
  not built yet. The goal is to behave like Rockbox, so each gap must be known and deliberate.
- **Never brand the app as Rockbox.** We have no permission to use the name. Saying it is based on Rockbox and not endorsed
  by it is fine.
- **Don't edit `third_party/rockbox`.** It is an unmodified submodule; fixes go upstream.
- **New source files get the GPL-2.0-or-later header.** If the code ports or derives from Rockbox, name the Rockbox files and
  their copyright holders.
- **The test phone holds the user's real library and playlist.** A test once replaced a 374-track playlist for good. Use the
  emulator, unit tests or `host/sb_cli`. Ask before playing anything or changing settings on the phone, and back up its state
  first.
- When settings change, regenerate the manual's menu tree with `scripts/manual_menu_tree.py`.
