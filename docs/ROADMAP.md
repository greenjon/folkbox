# Roadmap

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
- New store screenshots of the current UI.
