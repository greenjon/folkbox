# Folkbox: desktop app

Status: plan agreed 2026-12-13; D0 next. Linux first; Windows and macOS later (see the end).

## Goal

A desktop Folkbox built from the same Rockbox engine: the same codecs, DSP, gapless playback, tag database, cue
sheets, playlists and lyrics. The interface is new and made for the desktop, a simple but capable multi-pane
layout in the spirit of Cantata. Rockbox themes (`.cfg`, `.wps`, `.sbs`) are not used on the desktop. It gets
its own theme or themes instead.

Non-goals: sharing UI code with Android, running Rockbox themes, and a Rockbox-style LCD interface on the
desktop.

## Shape

One repo. A new desktop app sits beside the Android app, and code moves into a shared module only when the desktop
needs it.

```
engine/          C engine (shared, already plain C)
app/             Android app (unchanged apart from depending on core/)
core/            shared Kotlin: plain Kotlin/JVM library, no Android imports
desktop/         Compose for Desktop app: its own Gradle build, UI, native build and packaging
```

- **`core/` is a plain Kotlin/JVM module, not Kotlin Multiplatform.** Android can depend on a JVM library, and
  Compose for Desktop runs on the JVM, so that covers both. Platform differences go behind ordinary interfaces
  that each app implements. There is no expect/actual and no KMP plugin in the Android build.
- **`desktop/` is its own Gradle build** (its own `settings.gradle.kts`, which brings in `core/` with
  `includeBuild` or as a project path). The Android build never sees the JetBrains Compose plugin, so F-Droid
  and `scripts/release.sh` are unaffected. The only change on the Android side is `include(":core")`.
- **JNI is shared as is.** The desktop keeps the class name `llm.slop.folkbox.Engine`, so the
  `Java_llm_slop_folkbox_Engine_*` symbols in `jni.c` work unchanged on both platforms.

## Phases

Each phase ends with something that runs. Android behaviour must not change in any of them. Run the unit tests
and do a phone check after any phase that touches `engine/`, `app/src/main/cpp/` or moves Kotlin into `core/`.

### D0: Native engine on Linux with sound

The output thread lives in `app/src/main/cpp/jni.c` and writes to AAudio (`aaudio_sink.c`). The host build
(`host/Makefile`, `sb_cli`) already decodes on Linux, but only writes WAV.

1. Move the output thread out of `jni.c` into `engine/sb_output.c`, behind a small sink interface
   (open/write/pause/abort/close/xruns), with the logic kept the same. `aaudio_sink.c` becomes the Android
   sink.
2. Add a desktop sink using [miniaudio](https://miniaud.io) (one vendored header, public domain or MIT-0, so it
   works with GPL). It uses PulseAudio/PipeWire or ALSA on Linux, and WASAPI and CoreAudio later. That means one
   sink for all three desktops and no runtime library to bundle.
3. `jni.c`: make `LOG` conditional (`__android_log_print` on Android, `fprintf(stderr)` otherwise). Add
   path-based calls next to the fd ones (`nativePlayPath`, `nativeSkipToPath`, `nativeQueueNextPath`,
   `nativeReadTagsPath`) because the JVM has no clean way to get a file descriptor. `sb_play_file()` already
   exists.
4. `desktop/native/`: a CMake build of `libfolkbox.so` (engine, `jni.c`, `skin_jni.c` left out, the miniaudio sink)
   against the host Rockbox build (`make -C host rockbox`). Codecs stay as `.codec` files, and their path pattern
   is passed to `sb_engine_init()`.

Done when `sb_cli` (switched to the new sink) plays a FLAC, an MP3 and a gapless album to the speakers, and the
phone plays and skips as before.

### D1: Desktop skeleton and `core/`

1. Create `core/` and move `Engine.kt` into it. The Android-only `prepare(ctx)` (copying codepages from assets)
   stays in `app/` as an extension or helper. Each platform calls `System.loadLibrary("folkbox")`
   (desktop: from the app's own lib folder).
2. `desktop/`: a Compose for Desktop window. Choose a music folder, list its folders and files, and provide
   play/pause, seek, previous/next and a play queue that uses `queueNext` for gapless playback. Save the window
   size and the last folder to `$XDG_CONFIG_HOME/folkbox/`.

Done when `./gradlew -p desktop run` plays an album gaplessly from a chosen folder and the Android build still
passes.

### D2: Shared library code

Move the format and logic code into `core/` behind a small file-access interface (`MusicStore`: list children,
open for reading/writing, name, parent, last modified). Android implements it with SAF (`DocumentsContract`,
`Files.kt`). The desktop implements it with `java.nio.file`.

Candidates, roughly in order of need:

| File | Android ties now |
|------|------------------|
| `plugins/Lrc.kt`, `plugins/Scrobbler.kt`, `ui/db/Query.kt`, `ui/db/TagNavi.kt` | none: move as is |
| `RockboxTagFile.kt`, `Cuesheet.kt`, `Bookmarks.kt`, `Pitch.kt` | a few Uri/Context uses |
| `ui/db/TagDb.kt`, `PlaylistFiles.kt` | many: needs `MusicStore` |
| `RockboxSettings.kt` | some: the sound settings (EQ, ReplayGain, crossfade) |

The tag database stays Rockbox's format, so desktop and phone can read the same database on a shared card or
synced folder. The settings file stays Rockbox-compatible for the sound settings. Desktop-only settings go in
the desktop's own config file.

Done when the Android unit tests pass with these files in `core/`, a phone check of Database, playlists, cue
sheets and lyrics passes, and the desktop builds and browses a tag database for a music folder.

### D3: The desktop interface (Cantata-style)

```
┌──────────────────────────────────────────────────────────────────────┐
│ ◀◀  ▶  ▶▶   [cover] Title — Artist — Album      ━━━━●━━━━  3:12/5:40 │ 🔊 │
├────────────┬───────────────────────────────────┬─────────────────────┤
│ Artists    │ search…                           │ Play queue          │
│ Albums     │                                   │  1 Track …          │
│ Folders    │  browser for the chosen view      │ ▶2 Track …          │
│ Playlists  │  (tree / album grid / list)       │  3 Track …          │
│ Lyrics     │                                   │                     │
│ Settings   │                                   │ save · clear · shuf │
└────────────┴───────────────────────────────────┴─────────────────────┘
```

- On the left is a sidebar of views. In the middle is the browser for the chosen view, with search. On the right
  is the play queue, which supports drag to reorder, delete, and saving it as a playlist. The top bar holds the
  transport, cover, track text, a seek bar and the volume.
- Add or play items by double-clicking or dragging them, or from a context menu.
- Keyboard first: space, arrows, / for search, Delete in the queue. All of it is reachable by keyboard and
  labelled for screen readers. Compose Desktop's accessibility support works with Orca on Linux only partly, so
  test this and note the gaps.
- The panes can be resized and hidden. Their layout is saved.
- Settings is a page in that window, not a menu tree. It holds the music folder, the sound settings from
  `RockboxSettings`, and the theme.

### D4: Desktop integration (Linux)

- MPRIS over D-Bus (media keys, the desktop's now-playing widget), using `dbus-java`. This is the only new
  dependency and is worth adding, because it provides media keys on GNOME and KDE.
- Allow a single instance: a second launch with files passes them to the running instance.
- Resume where you left off: the queue, track and position on start.
- No tray icon for now.

### D5: Desktop themes

- A small set of themes made for this layout, for example Light, Dark and an amber one from the app icon. They
  are Compose colour schemes plus type scale, kept in `desktop/` and chosen in Settings.
- There is no theme-file format yet. Add one only if people ask for user themes.

### D6: Packaging and release (Linux)

- Compose's `nativeDistributions` builds `.deb`, `.rpm` and an app image. These bundle a trimmed JRE (about
  60–80 MB).
- `scripts/release-desktop.sh` builds the native library and codecs, runs the tests and packages the result,
  like `scripts/release.sh`.
- Flatpak/Flathub comes later. It is the usual place for Linux desktop apps, but its sandbox and manifest add
  their own work.
- The version number is shared with Android, but each app has its own "What's New".

## Docs

- `docs/DIFFERENCES.md`: add a Desktop section in the same change as each deviation (no Rockbox themes, a
  different interface, settings that exist only on the desktop).
- The manual: a short desktop chapter once D3 is done.

## Windows and macOS (later)

- **Native build:** Rockbox's `sdlapp` target builds on MinGW and on macOS clang. The miniaudio sink already
  covers WASAPI and CoreAudio.
- **Codec loading:** this tree has only `firmware/target/hosted/lc-unix.c` (`dlopen`). Windows needs an
  `lc-win32` (`LoadLibrary`) or codecs linked statically into `libfolkbox`. Static linking is probably simpler.
- **Signing:** macOS needs a paid Apple Developer account ($99/yr) for signing and notarization. Unsigned
  Windows installers show a SmartScreen warning.
- **Integration:** SMTC (Windows) and MPNowPlayingInfoCenter (macOS) take the place of MPRIS. Both need a small
  native shim.
- **CI:** one build machine per OS (GitHub Actions has all three).

## Decisions (2026-12-13)

1. **Tag database:** both. The desktop builds its own database for a local music folder and can also open the
   phone's database from the card. Both use the same Rockbox format.
2. **Packaging:** `.deb`/`.rpm` first. Flatpak comes later.
3. **Identity:** the app ID stays `llm.slop.folkbox` and the name stays Folkbox.
