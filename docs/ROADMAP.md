# Roadmap

What's planned next comes first, then the older lists with what's done crossed out.

## 1.13

No feature freeze: features keep coming until the next plateau. Changes to
files Rockbox shares (`config.cfg` and `.cfg` files, `database_changelog.txt`,
`tagnavi*.config`, playlists, `.scrobbler.log`) need extra thought; changes
inside Folkbox's own database don't affect Rockbox.

- Online Info (built 2026-12-21, `docs/online-info-plan.md`), not released yet.
  Its cache moved to the app's cache folder, capped at 4 MB (audit 2026-12-22).
- Native Colours as one choice: System (wallpaper, system dark mode), Album
  (the playing cover's colours, all through the app), Light, Dark (Folkbox
  green, fixed). Replaces 1.12's Colours, Dark Mode and Album Art Colours on
  Now Playing; an old `folkbox dark mode` of light or dark becomes Light or
  Dark. Built 2026-12-21.
- ~~The big first letter while the click wheel is turned fast, as when
  dragging the scroll bar~~ (built 2026-12-21).
- ~~AutoEq headphone presets: check that the Rockbox `.cfg` files AutoEq writes
  load through Browse EQ Presets and describe it in the manual, then read
  AutoEq's `ParametricEQ.txt` files too~~ (built 2026-12-21).
- ~~Sound settings per output device (speaker, wired, Bluetooth, USB): a saved
  set for each device, loaded when the output changes. Off by default, with
  the active set shown on screen; a difference from Rockbox, so it goes in
  `docs/DIFFERENCES.md`. Save each set as an ordinary Rockbox `.cfg` file so
  they stay readable by Rockbox. No volume limit per device: Android's media
  volume can't be capped~~ (built 2026-12-21, `docs/output-sets-plan.md`).
- Sound settings per output, later: a set for each Bluetooth device (by
  name) rather than one for all of them, maybe together with "play when this
  Bluetooth device connects"; a lasting display of the set in use (today
  only a splash when it changes), for example in Native's Sound sheet.
- ~~Translations of the strings added in 1.13 (Headphone Unplug, Sleep Timer
  Fade-Out, Sound Settings per Output and others are English only)~~
  (machine drafts, 2026-12-22; `scripts/strings_parity.py --strict` now
  stops a release with untranslated strings).
- ~~Smart playlist editor: a Native form that builds rules (rating, play count,
  last played, genre, format...) and writes them to `tagnavi_custom.config`,
  so Classic and Rockbox see the same views. Only rules Rockbox's `tagnavi`
  can express; it has no "date added"~~ (built 2026-12-22,
  `docs/smart-playlists-plan.md`).
- ~~Smart playlists: a random order~~ (built 2026-12-22, as a Shuffle Songs
  entry).
- Smart playlists, later: date rules ("played in the last 30
  days", "added this month"), which need real dates beside `lastplayed`'s
  serial and `entryage`'s scan count; the `comment` and `grouping` tags (the
  scanner doesn't read them yet); editing hand-written entries; a Classic way
  to make them. (Mixing all and any: built 2026-12-22 as include groups and
  leave-out rules, `docs/search-and-menus-plan.md`.)
- ~~Backup and restore in one step: a ZIP of `config.cfg`,
  `database_changelog.txt` (ratings, play counts), playlists, bookmarks and
  `shortcuts.txt`. Only the existing Rockbox-format files, no format of our
  own~~ (built 2026-12-22, `docs/backup-plan.md`).
- Backup, later: an automatic backup now and then (to a folder the user
  picks); restoring the playing queue as the queue rather than as a
  playlist; a choice of what to restore; ratings for tracks changed since the
  last scan (Import Modifications skips them, as Rockbox does).
- ~~Headphones: Rockbox's Pause on Headphone Unplug (Off / Pause / Pause and
  Resume) and Disable Resume on Startup If Phones Unplugged, under Rockbox's
  names~~ (built 2026-12-21).
- ~~An optional "play when this Bluetooth device connects", even when it
  wasn't an unplug that paused (`folkbox ...` setting)~~ (built 2026-12-22,
  Play When Bluetooth Connects).
- Play When Bluetooth Connects, later: start Folkbox when it's closed (needs
  the Bluetooth permission and a start from the background, which Android
  limits); more than one chosen device; keep the chosen device in
  `config.cfg` so backups carry it (today This Device restored on another
  phone goes back to Off with a message).
- ~~Sleep timer: Sleep Timer Fade-Out (off, 10 s, 30 s, 1 min) and Native's
  "End of this track"~~ (built 2026-12-21).
- ~~Native queue: swipe a line away with Undo, as Classic's queue does~~
  (built 2026-12-21).
- ~~Folder art thumbnails in Native's Files tab, from the database~~ (built
  2026-12-21).
- From the audit of 2026-12-22 (`.planning/audit-2026-12-22.md`), before 1.13:
  - Read the drafted release notes (CHANGELOG `## 1.13.0`, `changelogs/28.txt`).
  - Phone tests: a restore on the phone, Sound Settings per Output and Play
    When Bluetooth Connects with real devices, End of This Track near a
    track's end.
  - Decide: Sound Settings per Output reads the route 300 ms after a device
    change, but Bluetooth can take about 1.5 s to move (check on a real
    device); new Native screenshots for the store; whether F-Droid wants a
    note about Online Info's services.
  - Later: Native Home reads bookmarks and shortcuts on the main thread at
    each track change; the first `TagDb.coverTrack` call sorts every track on
    the main thread.
- From the phone test (2026-12-22), notes to look at:
  - Native's Home shows nothing while the first scan runs (about 5 minutes
    for 5,600 tracks); only the Library tab shows the progress.
  - Import Modifications says nothing when it finishes. Rockbox only shows
    "Wait" while it works, but here it looks as if nothing happened.
  - Android logged "A resource failed to call close" once during Import
    Modifications; where the unclosed stream is hasn't been found.
- Home-screen widget and Quick Settings tile (moved from 1.2; docs/ui-plan.md
  step 16). In Native, the widget follows Native's colours.

## 1.14

- Native polish (`docs/native-polish-plan.md`), built 2026-12-22: fixes
  (skip rules, sheets that don't scroll, landscape, large text, haptics),
  gestures, and a Customize page for Now Playing, Home and Library.
- Each file at its own sample rate, with Rockbox's Frequency setting
  (`docs/hires-output-plan.md` step 1), built 2026-12-23. It also ends the
  distortion Rockbox's resampler added to files that aren't 44.1 kHz.

## 1.15

- Duplicates in saved playlists: a question when adding, marks in the list of
  playlists, and Remove Duplicates (`docs/playlist-duplicates-plan.md`), built
  2026-12-29.
- Auto-Change Directory carries on after the playlist was edited, after a
  folder played with its subfolders and after a whole album played from the
  database; a single song stops (`docs/auto-change-plan.md`), built
  2026-12-29.

## 2.0 (maybe)

Ideas that may or may not happen.

- Play History: a calendar shaded by how much was played each day. The
  playback log already has a time for every track played.
- A spectrum visualizer, fed from the engine's own output as the peak meters
  are, so it needs no microphone permission. Related: the VU meter /
  oscilloscope / FFT plugins under 1.2.
- Hi-res output, steps 2 and 3 of `docs/hires-output-plan.md`: more than 16
  bits, then Android 14's bit-perfect USB mode where the phone supports it.
  Step 3 waits for a USB DAC to test with (February 2027 at the earliest).
- An audio path screen: the file's format, the DSP stages in use, and the
  output's rate and device.
- Multi-value tags in Native's Library: `Artist A; Artist B` listed under
  both artists (likewise genres and composers). Needs a database schema
  change and rescan that keeps ratings and play counts;
  `database_changelog.txt` must still export the original, unsplit string;
  Classic's `tagnavi` views keep Rockbox's unsplit behaviour (or it's a new
  `docs/DIFFERENCES.md` entry).
- Android Auto: a `MediaLibraryService` browse tree (artists, albums,
  playlists, folders). The manifest already declares the browse action but
  nothing answers it. The same work likely fixes the audit's open playback
  resumption item below.

## Not planned

Considered on 2026-12-21 and left out, with the reason.

- Several independent queues: Rockbox has one current playlist and resumes
  from it; bookmarks and Automatic Resume already keep a place per folder or
  audiobook.
- A waveform seek bar: a second decode pass of every track for little gain.
  Fine scrubbing alone (slower when the finger moves away from the bar) could
  come back if asked for.
- Built-in Last.fm scrobbling: needs an API key, which the open-services rule
  (`docs/online-info-plan.md`) and F-Droid rule out. `.scrobbler.log` and
  apps like Pano Scrobbler (reading the media session) cover it. ListenBrainz
  (open, no key) only if someone asks.
- A live peek of the next cover while swiping on Now Playing: cosmetic; the
  swipe already works.

## 1.0

- Fixes from testing against a full music library (thousands of tracks).
- ~~A-B repeat buttons on the playing screen~~ (done).
- ~~Settings gaps: the graphical EQ, string and filename settings such as
  Automatic Resume's custom directories, and the remaining custom-type
  settings~~ (done).
- ~~System menu: Folkbox Info, Credits, Running Time, Legal Notices~~ (done).
- ~~Database scans save their progress as they go~~ (done).
- ~~A signed release build~~ (1.0.0).

## 1.1

- ~~Touch-first interface and themes (docs/ui-plan.md steps 1-15)~~ (1.1.0).

## 1.2

- ~~Voice (Rockbox's talk support): TalkBack for the screens, Android's
  text-to-speech for announcements~~ (1.3.0).
- ~~Languages other than English (Rockbox's `.lang` files)~~ (1.3.0).
- Reviewed translations of Folkbox's own text (1.3.0 has machine drafts; still open).
- Faster database scans (5,648 tracks scan acceptably for 1.0).
- More music plugins: metronome, VU meter / oscilloscope / FFT, pitch
  detector, cue_playlist, vbrfix.
- Home-screen widget and Quick Settings tile (moved to 1.13).
- ~~Sort the playing queue by artist, album, year or title, keeping the
  current track (the old Track Rater's Order, as a playlist feature)~~
  (1.2.0).

## From the 2026-12-13 audit

Open items from the first full audit (`docs/audit.md`); the fixed ones are in
changelog 17.

- Restart from the system's media "resume" card and from a headset or
  Bluetooth play button after Folkbox was closed (Media3 playback
  resumption). Tried in the audit: the card needs a library service that
  answers SystemUI's "recent" query, and neither that nor a media-button
  receiver worked on the emulator, so it was left out.
- ~~Accept only content and file addresses from other apps' controllers
  (`PlaybackService.onAddMediaItems`)~~ (done 2026-12-22).
- ~~Polish: the mini-player height at large font sizes; Ocean's selector
  contrast; skin art scaling and theme-slot file work off the main thread;
  Interpret Numbers in database sorting; a backup of a damaged `tagdb.bin`;
  Export Modifications through the safe-save helper; Random Folder Advance
  skipping only `.rockbox` and its "back to back" duplicate rule; English-only
  theme install messages and the "Sort by" title; Filipino matching Tagalog;
  retrying a failed text-to-speech start; File I/O still on the main thread
  in some file operations; a `.m3u` named playlist written without a BOM;
  the AAudio stream kept open after the playlist ends~~ (done 2026-12-22;
  the skin checker's per-line notes stay English, in DIFFERENCES.md).
- Polish still open: Folder Select's expand lists a folder on the main thread.
- ~~Automatic checks proposed in the audit (`docs/audit.md`, Automatic
  checks)~~ (2026-12-22: `strings_parity.py`, `repo_checks.py`, the changelog
  check in `release.sh`).
- Automatic checks, later: `rockbox_settings.json` and `langs/*` freshness
  (needs the `settings_dump` host build); from the audit's findings, StrictMode
  in debug builds for main-thread I/O, and a grep that card writes go through
  the safe-save helper.
- ~~New store screenshots of the current UI~~ (1.7.2).

## From the 2026-12-16 audit

- F-Droid, shelved: it doesn't take apps under 3 months old. Before
  submitting, bring `docs/fdroid/llm.slop.folkbox.yml` (it stops at 1.7.1) up
  to the current release and run `scripts/fdroid_check.sh`.
- ~~Polish: Screen Size loads the skin on the main thread to check it; a
  theme in several sizes isn't picked again after Screen Size changes; the
  database menus keep the old folder's `tagnavi_*.config` after the music
  folder changes~~ (fixed 2026-12-22).
- The panel dots are 32 dp high, under the 48 dp touch target. Undecided:
  a taller strip takes 16 dp from the theme in portrait.

## From the 2026-12-31 audit

- Opus files end a few milliseconds early (312 frames, 6.5 ms, in a 5 s test
  file): Rockbox's `opus.c` skips the packet marked end-of-stream and returns
  an error at a normal end. Report it on the Rockbox forum.
- MP3 precision: a patch went to the Rockbox forum on 2026-12-31. If Rockbox
  takes it, it comes with the next submodule update.
