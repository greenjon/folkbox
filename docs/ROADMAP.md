# Roadmap

What may come next, by size. What's done is in `CHANGELOG.md`, and each bigger feature has its own plan in `docs/`.
Differences from Rockbox that are on purpose are only in `docs/DIFFERENCES.md`; the ones worth closing are here too.

Reviewed 2026-12-31, after 1.15.0: done items were taken out, and the gaps in `docs/DIFFERENCES.md` were added.

Changes to files Rockbox shares (`config.cfg` and `.cfg` files, `database_changelog.txt`, `tagnavi*.config`,
playlists, `.scrobbler.log`) need extra thought; changes inside Folkbox's own database don't affect Rockbox.

## Small

- Import Modifications says nothing when it finishes. Show how many tracks it updated (the code already counts them).
- Native's Home shows nothing while the first scan runs (about 5 minutes for 5,600 tracks); only Library shows the
  progress.
- File reads still on the main thread: Native Home's bookmarks and shortcuts at each track change, Folder Select's
  expand, and the sort in the first `TagDb.coverTrack` call. StrictMode in debug builds would catch new ones.
- Cuesheets in `/.rockbox/cue/`, as Rockbox looks for them (Folkbox: a folder in the music folder).
- `bookmark.ignore` and `bookmark.unignore` files.
- `%hide_special` in database menus: read, but has no effect.
- `%format` on lists other than tracks in database menus.
- A-B and cue markers on a theme's `%pb` bar.
- Properties of a folder: open Rockbox's combined track info.
- Android logged "A resource failed to call close" once during Import Modifications; the unclosed stream hasn't
  been found.
- The panel dots are 32 dp high, under the 48 dp touch target. Undecided: a taller strip takes 16 dp from the
  theme in portrait.
- Automatic checks: `rockbox_settings.json` and `langs/*` are fresh (needs the `settings_dump` host build), and card
  writes go through the safe-save helper.

## Medium

- Paste and delete with progress and a way to cancel, as in Rockbox.
- Regenerate `rockbox_settings.json` and `langs/` from the current Rockbox (they're from 3a299f5). `settings-gen/` has
  to add Cuesheet Support back first. It gets harder the longer it waits.
- Long selected lines scroll in themed lists; then a theme's `%LB` scroll bar and tiled `%Lb` lists.
- EQ and other sound changes heard at once with crossfade on (Rockbox's `lowlatency_callback`).
- Home-screen widget and Quick Settings tile (`docs/ui-plan.md` step 16). In Native, the widget follows its colours.
- Hi-res output step 2, more than 16 bits, with a line that shows the audio path: the file's format, the DSP stages
  in use, and the output's rate and device (`docs/hires-output-plan.md`).
- Rockbox's visualizers: VU meter, oscilloscope, spectrum (`docs/visuals-plan.md`, a draft). They're fed from the
  engine's own output, so they need no microphone permission.
- Other music plugins: metronome, pitch detector, cue_playlist, vbrfix, EQ Optimizer (new in Rockbox).
- LRC Player: the Timetag Editor, which also saves the time offset into the file.
- Smart playlists: date rules ("played in the last 30 days", "added this month"), which need real dates beside
  `lastplayed`'s serial and `entryage`'s scan count; editing hand-written entries; a Classic way to make them.
- Sound settings per output: a set for each Bluetooth device by name; a lasting display of the set in use.
- Play When Bluetooth Connects: start Folkbox when it's closed (needs the Bluetooth permission and a start from the
  background, which Android limits); more than one device; keep the device in `config.cfg` so backups carry it.
- Backup: an automatic one now and then, to a folder the user picks; restore the queue as the queue; choose what to
  restore; ratings for tracks changed since the last scan (Import Modifications skips them, as Rockbox does).
- Native versions of screens that still look like Classic: Playlists first, then Track Info and Shortcuts
  (`docs/native-polish-plan.md`, Later).
- Faster database scans.

## Large

- Android Auto: a `MediaLibraryService` browse tree (artists, albums, playlists, folders). The manifest declares the
  browse action, but nothing answers it. The same work likely fixes playback resumption: starting from the system's
  media card, or from a headset or Bluetooth play button, after Folkbox was closed. Neither worked on the emulator in
  the 2026-12-13 audit without such a service.
- Keys only, for flip phones and players with buttons (`docs/keypad-plan.md`).
- A desktop app, Linux first (`docs/desktop-plan.md`, agreed 2026-12-13).
- Multi-value tags in Native's Library: `Artist A; Artist B` listed under both (likewise genres and composers). Needs a
  database change and rescan that keeps ratings and play counts; `database_changelog.txt` must still export the
  unsplit string, and Classic's `tagnavi` views keep it.
- PictureFlow.
- Rockbox's database menu editor (`%edit_menus`).

## Maybe

- Play History: a calendar shaded by how much was played each day. The playback log already has a time for every track.
- Liquid LSD visuals (`docs/visuals-plan.md` step 2), only after Rockbox's visualizers are in use.
- 32-bit phones (`docs/32bit-plan.md`): a trial build works, but only if there's a phone that needs it.
- An update check (`docs/update-check-plan.md`, parked).
- Native rebuilds of popular themes (`docs/theme-guide-plan.md` T4), and a buttons or level-meter panel
  (`docs/panels-plan.md`, Later).

## Waiting for something

- Phone tests by the owner: a restore from backup, Sound Settings per Output and Play When Bluetooth Connects with
  real devices, End of This Track near a track's end. Sound Settings per Output reads the route 300 ms after a device
  change, but Bluetooth can take about 1.5 s to move.
- Reviewed translations of Folkbox's own text: all are machine drafts.
- F-Droid, shelved: it doesn't take apps under 3 months old. Before submitting, bring
  `docs/fdroid/llm.slop.folkbox.yml` up to the current release, run `scripts/fdroid_check.sh`, and see whether it wants
  a note about Online Info's services. The store also lacks screenshots of Native.
- Bit-perfect USB output on Android 14 (`docs/hires-output-plan.md` step 3): needs a USB DAC to test with, February
  2027 at the earliest.
- To report to Rockbox: Opus files end a few milliseconds early (312 frames, 6.5 ms, in a 5 s test file). `opus.c`
  skips the packet marked end-of-stream and returns an error at a normal end.
- MP3 precision: a patch went to the Rockbox forum on 2026-12-31. If Rockbox takes it, it comes with the next
  submodule update.

## Not planned

Left out, with the reason.

- Several independent queues: Rockbox has one current playlist and resumes from it; bookmarks and Automatic Resume
  already keep a place per folder or audiobook.
- A waveform seek bar: a second decode pass of every track for little gain. Fine scrubbing alone (slower when the
  finger moves away from the bar) could come back if asked for.
- Built-in Last.fm scrobbling: needs an API key, which the open-services rule (`docs/online-info-plan.md`) and F-Droid
  rule out. `.scrobbler.log` and apps like Pano Scrobbler (reading the media session) cover it. ListenBrainz (open, no
  key) only if someone asks.
- A live peek of the next cover while swiping on Now Playing: cosmetic; the swipe already works.
- Seeking in MP3 files over 2 GB and opening `.m4a` files over 4 GB: limits in Rockbox's codecs, and very rare.
- The player-hardware settings that Folkbox's menus leave out (`docs/DIFFERENCES.md`, Items left out).
