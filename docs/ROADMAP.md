# Roadmap

What's planned next comes first, then the older lists with what's done crossed out.

## 1.11 (frozen)

Bug fixes only. New features wait for 1.12.

## 1.12

- The big first letter while the click wheel is turned fast, as when dragging
  the scroll bar.
- AutoEq headphone presets: check that the Rockbox `.cfg` files AutoEq writes
  load through Browse EQ Presets and describe it in the manual, then read
  AutoEq's `ParametricEQ.txt` files too.
- Sound settings per output device (speaker, wired, Bluetooth, USB): a saved
  set for each device, loaded when the output changes. Off by default, with
  the active set shown on screen; a difference from Rockbox, so it goes in
  `docs/DIFFERENCES.md`.

## 2.0 (maybe)

Ideas that may or may not happen.

- Play History: a calendar shaded by how much was played each day. The
  playback log already has a time for every track played.
- A spectrum visualizer, fed from the engine's own output as the peak meters
  are, so it needs no microphone permission. Related: the VU meter /
  oscilloscope / FFT plugins under 1.2.
- Output at the device's own sample rate (usually 48 kHz) instead of always
  44.1 kHz, so Android doesn't resample again. Maybe more than 16 bits too.
- An audio path screen: the file's format, the DSP stages in use, and the
  output's rate and device.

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
- Home-screen widget and Quick Settings tile (docs/ui-plan.md step 16).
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
- Accept only content and file addresses from other apps' controllers
  (`PlaybackService.onAddMediaItems`).
- Polish: the mini-player height at large font sizes; Ocean's selector
  contrast; skin art scaling and theme-slot file work off the main thread;
  Interpret Numbers in database sorting; a backup of a damaged `tagdb.bin`;
  Export Modifications through the safe-save helper; Random Folder Advance
  skipping only `.rockbox` and its "back to back" duplicate rule; English-only
  theme install messages and the "Sort by" title; Filipino matching Tagalog;
  retrying a failed text-to-speech start; File I/O still on the main thread
  in some file operations; a `.m3u` named playlist written without a BOM;
  the AAudio stream kept open after the playlist ends.
- Automatic checks proposed in the audit (`docs/audit.md`, Automatic checks).
- ~~New store screenshots of the current UI~~ (1.7.2).

## From the 2026-12-16 audit

- F-Droid, shelved: it doesn't take apps under 3 months old. Before
  submitting, bring `docs/fdroid/llm.slop.folkbox.yml` (it stops at 1.7.1) up
  to the current release and run `scripts/fdroid_check.sh`.
- Polish: Screen Size loads the skin on the main thread to check it; the
  database menus keep the old folder's `tagnavi_*.config` after the music
  folder changes, until a restart or `%reload`; a theme in several sizes isn't
  picked again after Screen Size changes; the panel dots are 32 dp high, under
  the 48 dp touch target.
