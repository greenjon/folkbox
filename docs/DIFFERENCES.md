# Where Folkbox differs from Rockbox

Folkbox aims to behave like Rockbox. This file records every known place where
it doesn't, whether it's a shortcut, an Android limitation or something not
built yet. Each entry says what Rockbox does and what Folkbox does instead.
Anything new goes here in the same change that introduces it.

## Newer in Rockbox, not followed yet

The Rockbox submodule was updated on 2026-12-31 (3911cef to 5ea96e8). The codecs, DSP, metadata
and skin parser are Rockbox's code as of that commit. These changes in the parts Folkbox ports aren't
followed yet:

- **Cuesheet Support.** Rockbox removed the setting; cuesheets are always read. Folkbox keeps
  the setting on purpose, on by default (it was off up to 1.13.0), so this one stays different.
  `settings-gen/` adds it to the settings table, with the titles Rockbox's languages had.
- **EQ Optimizer.** A new plugin and Equalizer menu item. Folkbox doesn't have the plugin and
  leaves the item out.
- **Edit Menus.** Rockbox's Database has an entry that opens a new menu editor plugin
  (`%edit_menus` in `tagnavi.config`). Folkbox leaves the entry out. `%hide_special`, which hides
  the [All tracks], [Random] and [By album] rows of a menu item, is read but has no effect.
- **Add to Shortcuts on a file.** As in Rockbox, a "file" shortcut, which opens it, but only for audio
  files and playlists. Rockbox makes one for every file type it knows; for the rest Folkbox makes a
  "browse" shortcut, which shows the file in its folder.
- **Update Now.** Classic asks before it, as Rockbox now does. Native starts at once: an update loses nothing.

## Playback engine

- **Sound-menu low latency.** Rockbox lowers its buffering while you're in
  the sound menus (`lowlatency_callback`), so EQ and other DSP changes are
  heard at once. Folkbox doesn't. With crossfade on, DSP changes are heard
  only after the audio already buffered has played, which can be up to the
  fade-out delay + duration + 1 s.
- **Buffer size without crossfade.** Rockbox buffers far ahead (file buffer
  plus PCM buffer watermark). Folkbox decodes only 1/4 s ahead when crossfade
  is off, to keep settings changes quick.
- **Seeking while the next track is already decoding.** Rockbox re-buffers
  the current track. Folkbox restarts the current file at the seek position.
- **Output rate.** Folkbox has Rockbox's Frequency setting, which Rockbox
  offers only on players whose hardware has several rates (its hosted builds
  stay at 44.1 kHz). The choices are the rates Android accepts, 44.1 to
  192 kHz, not those of the headphones or DAC: Android resamples when the
  output runs at another rate, and Folkbox can't tell. The output is 16-bit.
- **Rate changes between tracks.** As in Rockbox, a track that needs another
  rate starts after the last one has played out, with no gapless join or
  crossfade. Rockbox restarts its buffering then; Folkbox reopens the output,
  so the length of the pause depends on the phone.
- **Surround and Perceptual Bass Enhancement at high rates.** Their delays are
  a fixed number of samples in Rockbox's DSP, so above 48 kHz they are
  shorter in time. Rockbox's players do the same.
- **Volume.** Volume is Android's media volume, as in Rockbox's own Android
  port: the Volume setting, the Quick Screen item, the volume keys, the
  volume bar and the right-edge drag all move it, in Android's steps
  (shown as "7 / 15") rather than in dB. Rockbox's software volume stays at
  0 dB. Volume isn't written to or read from `.cfg` files, and it has no
  Reset Setting (Reset Settings leaves it alone).
- **Back Up Everything and Restore From Backup.** Folkbox additions at the end of Manage
  Settings (English titles only); Rockbox has no backup of its own. The `.zip` holds
  Rockbox-format files only: `config.cfg`, the theme-size and per-output `.cfg` files, the
  plugins' `.cfg` files, `shortcuts.txt`, bookmarks, the playback log, a freshly exported
  `database_changelog.txt`, the Playlist Catalogue's playlists, `tagnavi_custom.config` and
  the playing queue as `current_playlist.m3u8`. Folkbox's own files (the database, the
  resume state, the Online Info cache) aren't in it. Restore replaces settings (every
  setting from `config.cfg`, the rest at defaults, as Reset Settings then loading it would),
  bookmarks and shortcuts, imports the changelog as Import Modifications does, and adds
  playlists, smart playlists (from Folkbox's block only) and logs only where none of that
  name exist. After a restore the active output's sound settings come from its restored
  per-output set, and Play When Bluetooth Connects: This Device goes back to Off if no
  device is remembered on this phone.
- **Maximum Volume Limit.** Dropped: Android's media volume can't be capped,
  since the phone's volume keys go past any limit. It isn't in Sound
  Settings and isn't saved or loaded.
- **Track skip beep.** Rockbox mixes the beep on its own mixer channel,
  scaled by master volume, and it can sound while playback is paused. Folkbox
  mixes it into the output after volume and balance, and it isn't heard while
  paused.
- **Fade on Stop/Pause.** Folkbox fades on pause, resume and stop, as Rockbox
  does. Rockbox waits for a stop's fade to end; in Folkbox the player counts as
  stopped at once, and starting something else cuts the fade short.
- **Codecs.** `ape` is missing on x86_64 only (MMX inline assembly); phones are
  arm64 and have it.
- **Files over 2 GB.** Rockbox's players can't read past 2 GB (2^31 - 1 bytes) of a file: their
  file offsets are signed 32-bit. Folkbox runs only on 64-bit Android, where they are 64-bit, so
  larger files open. What works then depends on Rockbox's codecs, some of which still keep sizes
  in 32 bits (tested with the host build, not on a phone):
  - WAV, FLAC and ALAC in `.m4a` play and seek normally between 2 and 4 GB.
  - MP3 over 2 GB plays from the start, but any seek or resume ends the track.
  - FLAC over 4 GB plays from the start, but a seek to a point further into the file than its
    size less 4 GB goes back to the start.
  - `.m4a` over 4 GB is refused (its tags can't be read).
- **Position.** The position shown is interpolated from stamps taken as audio
  is buffered, so it can drift slightly from Rockbox's codec-reported elapsed
  time, especially with timestretch.

## Settings

- **Target.** The settings tree is extracted from Rockbox's hosted app
  (`sdlapp`) configuration. Settings that exist only for other targets, such
  as recording, radio or hardware EQ, are absent.
- **Menu callbacks** (e.g. `lowlatency_callback`, `eq_setting_callback`,
  item-hiding callbacks) aren't run.
- **Items left out.** Rockbox settings that Folkbox doesn't act on aren't in
  its menus, in either interface. They keep their values in `config.cfg` and
  `.cfg` files. They are Volume Display, Volume Adjustment Mode, Number of
  Volume Steps, Advanced Key Lock, Screen Scrolls Out of View, Disable main
  menu scrolling, Screen Scroll Step Size, Paged Scrolling, List Order, the
  two List Acceleration settings, Voice Directories, Voice Filenames, the two
  .talk clip settings, Glyphs To Cache, Keyclick, Keyclick Repeats, Touchscreen
  Mode and Touchscreen Flick Shortcuts. Time & Date, Clear Backdrop,
  touchscreen calibration and the File Browser Hotkey are left out too.
- **Settings for themes only.** Line Padding in Lists, Scroll Speed, Scroll
  Start Delay, Scroll Step Size and Bidirectional Scroll Limit work when a
  Rockbox theme is on, and do nothing in Folkbox's own look.
- **Value screens.** In Rockbox you scroll through values and the setting
  changes as you go (live for sound settings), then you confirm or cancel. In
  Folkbox you tap a value, which applies it and goes back.
- **Graphical EQ.** The same screen, ranges and steps as Rockbox's. Touch
  is direct: tap a band, tap its type, gain, cutoff or Q to edit that, and
  step with −/+ (−−/++ for big steps), which repeat while held. Rockbox's
  touchscreen keymap for this screen is a 3x3 grid instead.
- **Not editable yet.** Custom-type settings other than the EQ
  bands, the While Playing Screen items and the
  Quick Screen items.
- **Automatic Resume custom folders.** "In custom directories only" opens a
  port of Rockbox's db_folder_select plugin over the music folder, and the
  list is matched as Rockbox's autoresumable() does.
- **Browse actions.** Fonts and skins can't be picked from Browse Theme
  Files' file list: a theme's `.cfg` sets them. Theme Settings › Font and
  Base Skin list them instead: Font lists the built-in font pack and the
  fonts packages installed, and stays open after a pick; Base Skin has an
  Inbuilt Status Bar row first (`sbs: -`), which Rockbox's file browser
  can't offer.
- **Language.** Rockbox's 48 languages are built in, made from its own
  `.lang` files the way Rockbox builds `.lng` files, so strings a language
  doesn't translate stay English as in Rockbox. General Settings ›
  Language lists them by file name with each one's own name (from Rockbox
  Utility's table) instead of browsing `/.rockbox/langs`; the setting is
  saved as Rockbox saves it (`lang: /.rockbox/langs/deutsch.lng`). With no
  language chosen Rockbox uses English; Folkbox uses the phone's language
  when Rockbox has it (matched on Rockbox Utility's locales), else English,
  and the list's first line, Phone's language, goes back to that. Picking
  a language redraws every screen and returns to the top of Settings.
  Folkbox's own text (its settings, notes and messages, and TalkBack words
  Rockbox has no string for) is in Android string resources
  (`app/src/main/res/values/strings*.xml`), looked up in the language
  Rockbox's strings are in rather than the phone's. Its translations
  (`values-<language>/`) are unreviewed machine-translation drafts that use
  each language's Rockbox terms; the licence notice in About Folkbox and the
  skin checker's per-line notes for theme authors ("line N: %x isn't
  supported here") stay in English. Right-to-left languages
  show their text right to left, but lists aren't mirrored as Rockbox
  mirrors them.
  Browse .cfg Files and Browse EQ Presets open Android's file picker. There is
  no bundled EQ preset folder. Both also take AutoEq's `ParametricEQ.txt`
  (Equalizer APO's format), which Rockbox doesn't read: Preamp becomes Precut
  (a positive Preamp gives 0), the first ten switched-on shelf and peak
  filters become the ten bands, other filters (pass, notch) are left out,
  values are held to Rockbox's ranges, unused bands are flat, and the EQ is
  turned on. Browse Theme Files lists Folkbox's own themes
  (Cabbie, Ocean, OLED Black, Light, High Contrast; colours, Line Selector
  Type and Line Separator only) rather than Rockbox's, marks the one in use,
  and stays open so several can be tried; "Other theme file…" opens
  Android's file picker for themes of your own.
- **`.cfg` header.** Saved files say they were created by Folkbox, and give
  the Rockbox revision the settings were taken from.
- **`.cfg` values.** Numbers are clamped to each setting's range and unknown
  choice names are ignored, as in Rockbox. Folkbox also clamps sound
  settings, which Rockbox doesn't, and leaves a setting alone when its
  number can't be read (Rockbox stores 0). Picking a Rockbox theme from
  Theme Settings resets the theme settings first, as Rockbox does for files
  in its themes folder; a theme `.cfg` opened with Browse .cfg Files is
  loaded on top of the current settings.

- **File View.** Sorting, Show Files, Show Filename Extensions, Show Path,
  Follow Playlist and Always Remember Last Folder work as in Rockbox.
  "Supported" files are the ones Folkbox can do something with: audio,
  playlists, `.cfg` (loads the settings), `.cue` (shows its tracks), `.bmark`
  (lists its bookmarks) and `.lrc`/`.lrc8`/`.snc` (open the LRC Player).
  Other files, such as images and text, do nothing when opened, since their
  Rockbox viewer plugins aren't ported. Sort By Type orders playlists, then
  audio, then the other known types, then unknown ones.

- **Default Codepage.** Tags without an encoding are read through Rockbox's
  own codepage tables, made at build time by Rockbox's `tools/codepages` and
  kept in Folkbox's storage rather than `/.rockbox/codepages`.

## Playback settings

- **Shuffle.** Tracks added to a playlist go to the end when shuffle is turned
  off, in the order they were added. Rockbox's sort does the same
  (`sort_compare_fn()`), except that tracks inserted before the first one
  go to the front there.
- **Repeat from the player buttons.** The playing screen's repeat button
  steps through all five Rockbox modes (Off, All, One, Shuffle, A-B), as
  cabbiev2's does. The notification and lock screen know only Media3's
  Off/All/One.
- **A-B repeat.** Rockbox sets A and B with hardware buttons; cabbiev2's
  touch screen has none for it. In Folkbox, with Repeat set to A-B, a row of
  A, B and A-B ✕ (clear) buttons appears above the controls. The markers are
  drawn on the progress bar as Rockbox does. The B marker is checked every
  50 ms against Rockbox's 200 ms window. Previous on the first track beeps
  instead of replaying it.
- **Party Mode.** Rockbox's playing screen also refuses Play while paused.
  Folkbox lets a paused player resume, and locks pause, stop, seek and skip
  only while music plays. Playing from the database or a playlist file
  queues the tracks last; Rockbox refuses with a "Party Mode" message (and
  does nothing for a track picked in a playlist file's viewer).
- **Single Mode "Playlist".** Only an automatic folder change counts as a new
  playlist.
- **Auto-Change Directory.** Android grants only the chosen music folder, so
  folder changes always stay inside it. "Constrain Auto-Change" therefore has
  no further effect. "Random" picks from `folder_advance_list.dat`, made by
  the Random Folder Advance plugin, as in Rockbox; without it, it moves to
  the next folder. A "folder playlist"
  is one started from a folder, with or without its subfolders, or with a
  whole album from the database (every track the database has in the
  album's folder or folders). A song played by itself and any other
  database list stop at their end. Rockbox's `dirplay` flag is set only by
  picking a file in the file browser, never by the database or by "Play"
  in the Playing Next menu. Rockbox stops at the end of a playlist that was edited
  (tracks inserted, queued, removed, moved or reshuffled). Folkbox goes on
  from the folder the playlist started with, passing over folders whose
  tracks were all in the playlist; Previous on the first track changes
  folder only if nothing was added (`docs/auto-change-plan.md`).
  Next folder wraps round the whole music folder, so it can reach folders
  Rockbox's search never visits.
- **FF/RW.** The acceleration follows Rockbox's `ffwd_rew()`, but steps
  repeat every 150 ms of holding (the UI's rate), not at Rockbox's button
  repeat rate.
- **Cuesheets.** Rockbox also looks in `/.rockbox/cue/`. Folkbox doesn't,
  and checks only the embedded cuesheet or chapters, `<name>.cue` beside the
  file, and `<file>.cue`. Cuesheets without a BOM are read with the Default
  Codepage setting, as in Rockbox, but through Android's own character tables.
- **Automatic Resume.** Resume points are kept per file in Folkbox. Rockbox
  keeps them in the database (`tagcache`), so there only database tracks get
  them.
- **Resume.** The saved playlist is restored when the app starts, not at
  boot. Tracks opened with "Open with" from another app may be unreadable
  after a restart, because Android's temporary permission expires; they are
  skipped.
- **Start Screen.** If music is already playing when the app opens, it shows
  the playing screen whatever the setting says. Recent Bookmarks and Open
  Plugin open the Main Menu.
- **Shuffle By.** Rockbox's Shuffle mixes songs. Folkbox's setting after it (`folkbox shuffle
  by`, in both interfaces; Songs by default) can mix whole albums (each in disc and track
  order), whole artists (each one's albums by year), or songs with the same artist kept apart
  where that's possible. It applies wherever the playlist is shuffled: Shuffle, Reshuffle,
  Repeat: Shuffle and bookmarks. Turned on while a track plays, Albums and Artists start with
  that track's album or artist, with the track in its usual place in it. Songs are grouped by
  their database tags, or by folder when they have none. Insert Shuffled and the database's
  Shuffle Songs still mix songs.
- **Minimum Stars and Play Unrated Tracks.** Folkbox additions at the end
  of Playback Settings (and Minimum Stars in the WPS context menu). Next,
  previous and automatic track changes pass over playlist entries rated
  below the minimum (stars are Rockbox ratings ÷ 2, rounded up), and over
  unrated ones with Play Unrated off. The playlist isn't changed, and a
  track picked from a list still plays. The playing screen shows the filter
  under "3 of 12", and its *Next:* line skips filtered tracks. The Rater
  layout's Skip Rated Tracks (in Native, Rating Mode's) takes precedence while it's on (previous then
  isn't filtered, so you can go back and rate a track again).
- **Headphone Unplug.** Rockbox has these two settings only on players that detect headphones,
  so its settings list for Folkbox's build lacks them. Folkbox adds them under Rockbox's names
  (`pause on headphone unplug`, `disable autoresume if phones not present`), after Cuesheet
  Support rather than in a Headphone Unplug submenu, with English titles only. Any output
  that isn't the phone's speaker counts as headphones: wired, USB and Bluetooth. Pause on
  Headphone Unplug defaults to Pause (Rockbox: Off), since on a phone the speaker would
  take over.
- **Play When Bluetooth Connects.** A Folkbox addition after the Headphone Unplug settings
  (Off, Any Device, This Device; English titles only): playback starts about 1.5 s after a
  Bluetooth output connects, if Folkbox is paused with a playlist. This Device keeps the
  device's name in Folkbox's preferences, not in `config.cfg`. Only while Folkbox runs; it
  doesn't start Folkbox.
- **Sound Settings per Output.** A Folkbox addition (off by default) after Timestretch in
  Sound Settings: Rockbox keeps one set of sound settings. When it's on, Folkbox keeps a set
  for each kind of output (speaker, wired, Bluetooth, USB; HDMI and line out count as wired,
  anything else as the speaker), each an ordinary Rockbox `.cfg` (`sound-<output>.cfg`
  beside `config.cfg`) holding Save Sound Settings' settings and the EQ. Changes go into
  the set in use, and a change of output loads its set (a new output starts from the
  settings in use) with a splash naming it. Volume and Channel Configuration aren't in the
  sets. All Bluetooth devices share one set. The output is noticed only while the player
  runs. English titles only.
- **Android Auto and resuming from Android.** Folkbox additions. A car (or
  another media browser Android trusts) can browse Home, Library, Playlists and
  Files, and search. Choosing a song queues its whole list; a song found by
  searching plays alone, as in Native. Lists over 100 rows are split by letter
  (drawn as large tiles) or into hundreds. It replaces a changed playlist without the *Warn When
  Erasing Dynamic Playlist* question, which a car can't show. A play button or
  Android's media card starts a closed Folkbox at the saved position, whatever
  *Start Screen* says; that setting acts only when the app itself is opened, and not after music was
  already played or paused from outside it.
- **No album art.** For a track without art, Android (notification, lock screen, car) gets a
  picture of a record, also with *Album Art* off. Rockbox has no such screens.
- **Headset Multi-Press Time.** A Folkbox addition at the end of Playback
  Settings. The headset button (KEYCODE_HEADSETHOOK or MEDIA_PLAY_PAUSE)
  plays/pauses with one press, skips to the next track with two and the
  previous track with three, using Rockbox's skip rules like the ⏮/⏭
  buttons. Presses group while each follows the last within the set time
  (450 ms by default, instead of Android's fixed 300 ms double-press);
  Off makes every press play/pause at once. Separate Play and Pause keys
  aren't counted.
- **Playback log.** The log is the app's `files/playback.log`, not
  `/.rockbox/playback.log`. Paths are storage paths ("/Music/…") for library
  files, and full paths for app-local files.

## General settings

- **Power off.** Rockbox's sleep timer and Idle Poweroff turn the player off.
  Folkbox does what the clean shutdown does to playback: stop (with the stop
  fade), save the resume point and end the playback service, which removes
  the notification. The app's screen, if open, stays.
- **Sleep Timer Fade-Out.** Folkbox's own setting, after Restart Sleep Timer on Keypress (off by
  default). Over the timer's last 10 s, 30 s or minute the output falls evenly to −60 dB, then
  the timer stops playback as Rockbox's does. Rockbox's timer stops without a fade (apart from
  Fade on Stop/Pause).
- **End of this track.** Native's Sleep sheet can pause playback when the playing track ends,
  as Single Mode: Track would, once. Rockbox has no such choice, and Classic doesn't offer it.
  It replaces a running sleep timer, and starting the timer turns it off. Chosen in a track's
  last seconds, after the next track is already decoded, the next track's first moment (up to
  a fraction of a second, longer with crossfade) is heard before the pause.
- **Boot.** What Rockbox does at boot (the "Started" line in the playback
  log, Start Sleep Timer on Boot) happens once each time the app's process
  starts.
- **On the charger.** Rockbox checks for USB and the charger. Folkbox asks
  Android whether the phone is charging (USB charging counts).
- **Key presses.** For the sleep timer and Idle Poweroff, any player command
  (screen, notification, headset, lock screen) and any touch on Folkbox's
  screens counts as a key press. Touches in other apps don't.
- **Show Shutdown Message** shows a toast ("Shutting down...").
- **Bookmark files.** Rockbox writes `<folder>.bmark` beside the music and
  `/.rockbox/most-recent.bmark`. Folkbox keeps the same lines in its own
  storage (`files/bookmarks/`, `files/most-recent.bmark`), which works without
  write access to the music folder. `bookmark.ignore` and
  `bookmark.unignore` files aren't checked.
- **What can be bookmarked.** Folder playlists and playlist files, as in
  Rockbox. A playlist built by inserting tracks is bookmarked by its folder
  only when all its tracks share one.
- **Shuffled bookmarks.** Rockbox stores its shuffle seed and rebuilds the
  same order. Folkbox stores the track's place in natural order; loading
  reshuffles with that track first.
- **Bookmark details.** The byte offset is written as 0, and Folkbox resumes
  by time. Pitch and speed are saved and restored as in Rockbox.
- **Bookmark list actions.** Rockbox offers Resume or Delete from a context
  menu. In Folkbox you tap to resume and hold to delete; deleting asks first,
  as Rockbox does.
- **Long bookmark names.** A bookmark file is named after its folder's full
  path. If that name is longer than 255 bytes, "Bookmark Failed" is shown;
  Rockbox fails at its own path-length limit instead.
- **"Ask" prompts.** They appear only when Folkbox's screen is connected to
  the player. Stopping from the notification or a headset doesn't ask.

## Playlists

- **Play Last after a mid-playlist start.** When a playlist was started
  partway through, Rockbox rotates it and "Play Last" inserts at
  `first_index`, which is the end of the rotated playlist. Folkbox doesn't
  rotate, so "Play Last" always appends to the end of the list.
- **Catalog folder.** The Playlist Catalog is `Playlists/` inside the chosen
  music folder, not `/Playlists` at the root of the storage. Android only
  grants Folkbox the folder you picked. Absolute paths in playlist files are
  still storage paths (`/Music/...`), as in Rockbox.
- **Duplicates.** Rockbox adds songs to a saved playlist without checking what it holds. Folkbox
  has a setting after Sort Playlists (`folkbox playlist duplicates`), Duplicates in Playlists: Ask
  (default), Add (as Rockbox) or Skip. A duplicate is the same file: paths are compared ignoring
  case and how accents are stored, and songs repeated among those being added count too. Songs
  already in the playlist aren't changed, and new playlists and the current playlist aren't
  checked. When one song is being added, the list of playlists says which already have it.
  An open playlist file's track menu has Remove Duplicates, which keeps the first of each song.
- **Adding a playlist to itself.** Both refuse. Rockbox does nothing; Folkbox says why.
- **"Inserted N tracks".** Adding to a playlist shows the count when it is done,
  without Rockbox's "(OFF to abort)": there is no progress to cancel.
- **Write access.** Saving or adding to a playlist needs write permission for
  the music folder. A folder picked before playlists existed was granted
  read-only, so you have to pick it again (General Settings › Database ›
  Select directories to scan).
- **Saving with queued tracks.** Rockbox asks "Remove Queued Tracks?". Folkbox
  doesn't ask: it saves without the queued tracks and leaves them in the
  current playlist, which is what Rockbox does when you answer No.
- **Playlist viewer.** A long press opens Rockbox's track menu (Playing
  Next, Add to Playlist, Remove, Move, Show Track Info, Shuffle, Save,
  Playlist Viewer Settings) without PictureFlow. Move is "tap a track, then
  tap where it goes" rather than Rockbox's move-cursor mode. Shuffling a
  playlist file in the viewer uses Android's random order rather than
  Rockbox's seeded one.
- **Opening a playlist file.** Rockbox's file browser plays a playlist file
  as soon as you pick it, while its Playlist Catalogue opens the same file in
  the playlist viewer. Folkbox opens it in the viewer from both places, with
  a Play row at the top that plays it from the start (checking for a
  bookmark, as Rockbox's file browser does, unless the list has unsaved
  edits). Why: a playlist is like a folder, and tapping a folder shows its
  contents, so a playlist file now does the same, and it behaves the same
  wherever you open it. Rockbox's split looks like two code paths that grew
  apart rather than a design choice. Playing Next › Play, and a file
  shortcut, still play it straight away.
- **Catalogue subfolders.** Rockbox's catalogue lists only the playlists in
  the catalog folder itself; its filter hides folders. Folkbox lists
  subfolders too (folders first, by name), and you can open them in the
  catalogue and Add to Existing Playlist.
  Why: grouping many playlists into folders is useful, and showing folders
  doesn't stop the list from being playlists only. Folders in the catalogue
  have no context menu; make, rename or delete them in the file browser.
- **Catalogue and bookmarks.** Rockbox checks for a bookmark when you pick a
  playlist in the catalogue, before the viewer opens, and the next visit
  reopens the playlist you last played from. Folkbox opens the viewer
  without checking (Play checks) and always starts at the catalogue list.
- **Catalog folder from Set As.** "Set As... › Playlist Directory" works only
  for a folder inside the music folder.
- **Create Playlist.** It collects every track in the music folder, not from
  `/`.
- **Search in Playlist.** The number found is shown above the results rather
  than in a splash, and there's no limit on the number of results.
- **Playlist names.** You type a name in a text field rather than Rockbox's
  on-screen keyboard. The suggested name is the playlist file's name, the
  folder's name or "PlaylistN", following Rockbox's rules.
- **Playing time.** Durations come from each track's tags (read by Rockbox's
  metadata parser). Rockbox uses the lengths it already has in its playlist
  buffer.
- **Tracks that can't be played.** The playlist viewer and the Playlist panel
  put Rockbox's `(ERR)` before a track that was missing or wouldn't play when
  it was tried. Rockbox never tries a marked track again until the playlist is
  reloaded. Folkbox does, and the mark goes when the track opens, so a
  playlist recovers when its card comes back. TalkBack reads the mark as
  written rather than saying "Bad track".
- **Queued tracks in the viewer.** They aren't drawn with Rockbox's separate
  queued icon.
- **Sort Playlist.** A Folkbox addition, in the playlist viewer's track menu
  and in WPS context menu › Current Playlist. Rockbox can only put a
  playlist back in its file order (unshuffle); Folkbox sorts it by Artist,
  Album Artist, Album, Title, Year or File Path, using the database's tags
  (or the file's, for tracks not in it). The playing track keeps playing
  where it lands, queued tracks still waiting stay right after it, shuffle
  goes off, and the sorted order becomes the natural order that unshuffling
  returns to. A bookmark made afterwards still names the folder or playlist
  file, so loading it plays that in its own order, starting at the
  bookmarked track.
  Why: Rockbox keeps the playlist on disk to fit small players, where
  sorting by tags would be slow; an Android phone has the memory and the
  database to do it at once.

## Context menus and files

- **WPS hotkey.** The first "context_wps" item is the WPS hotkey. Rockbox's
  touchscreen keymap fires it with a tap in the bottom-right cell of its 3x3
  grid, but cabbiev2's touch regions replace that grid and leave it unbound.
  In Folkbox a long press on the "C" button of the playing screen's pop-up
  runs it.
- **Set Song Rating.** You pick 0 to 10 from a list rather than Rockbox's
  number spinner.
- **Open With.** Rockbox lists its viewer plugins. Folkbox hands the file to
  another Android app through the system chooser.
- **Open Plugin.** Choosing it for the WPS hotkey or a context item asks
  which plugin, as Rockbox's open_plugin_browse does, but from Folkbox's
  plugin list rather than a file browser over `.rock` files. The choice is
  kept in Folkbox's preferences, not `open_plugin.dat`.
- **Not offered.** PictureFlow, Set as Backdrop, and
  Set As › Database Directory or Recording Directory. Rockbox's Show in Files
  is offered from the playing screen and the database, as in Rockbox.
- **Folder menu.** The menu button in the file browser's title bar is
  Folkbox's own. It offers Playing Next on the folder, Paste, Create
  Directory and Change Music Folder, so an empty folder can still be pasted
  into. Rockbox shows Paste and Create Directory only in an item's context
  menu (Folkbox does too).
- **File operations.** They go through Android's storage framework. Moving
  tries a direct move first and then copy and delete, as Rockbox tries rename
  first. There's no "Copying..." or "Deleting..." progress and no way to
  cancel. A failure shows "Paste Failed" (and so on) without Rockbox's error
  number. Pasting a folder over one with the same name merges into it, as in
  Rockbox. A file being replaced is renamed to `<name>.tmp` until the new one
  is safely on the card, and gets its name back if the paste fails, so the
  card needs room for both. Rockbox writes over it.
- **Safe saving.** Settings, shortcuts, bookmarks and theme files in Folkbox's
  own storage are written to a temporary file that then replaces the old one,
  as Rockbox does for `config.cfg`. Playlists and `.scrobbler.log` on the card
  are written the same way through Android's storage framework, which has no
  atomic replace: a crash between removing the old file and renaming the new
  one leaves the new contents in `<name>.tmp`. Add to Existing Playlist keeps
  the file's lines as they were and adds the new tracks at the end, in the
  playlist's own line endings, encoding and path style.
- **Large text files.** Only the first 1 MiB of a `.cfg`, `.cue` or `.bmark`
  file is read. (Which files open at all: File View, under Settings.)
- **Names.** Rename and Create Directory use a text field rather than
  Rockbox's on-screen keyboard. Rename refuses a name another file has in
  different capitals, since Android's storage treats them as the same.
- **Properties.** Selecting a line doesn't open it full screen. For a folder,
  the "[Show Track Info]" line (the number of audio files) doesn't open
  Rockbox's combined track info.
- **Track info.** Fields can't be opened full screen. ReplayGain is shown in
  dB worked out from the gain Rockbox's parser stores, so the last digit can
  differ from the tag's text.
- **Pitch screen.** It has the touchscreen layout of Rockbox's pitch screen
  plugin. A held cell repeats after 0.5 s and then every 0.1 s, which may
  differ from Rockbox's touchscreen timing. It has no voice. Pitch and speed
  are kept like Rockbox's resume pitch and speed and restored when Folkbox
  starts.
- **Start Directory.** "Set As... › Start Directory" takes effect the next
  time Folkbox starts, which is Rockbox's equivalent of booting.

## Database and tags

- **Database.** The database is Folkbox's own (`ui/db`), not Rockbox's
  `tagcache`. Tags are read with Rockbox's metadata parser.
- **Track numbers.** Rockbox reports "no track number" as -1; the database
  stores 0.
- **Comment and grouping.** Kept as in Rockbox, up to 520 bytes each, and a
  file with no grouping has its title there. A database made before Folkbox
  kept them (up to 1.15.0) has neither until the next Update Now, which reads
  every file once more; ratings, play counts and Recently Added stay.
- **Scans.** As in Rockbox, the old database stays in use until a scan
  finishes. A scan saves its progress every 250 newly read files; if
  Folkbox is closed mid-scan, the scan carries on at the next start without
  reading those files again. "Auto Update" updates the database each time
  Folkbox starts (Rockbox: at boot). If a folder can't be read (the card is
  missing or the folder permission was lost), the scan stops and the old
  database and its statistics are kept unchanged; the Database screen says
  so.
- **Initialize Now.** Its question warns that ratings and play counts will be
  erased. Rockbox asks too, but shows only the item's name.
- **All tracks sorted by album.** Album lists offer it as in Rockbox, but the
  tracks use the track list's own format and order within each album, so
  discs may not be grouped exactly as Rockbox groups them.
- **Runtime data.** Play count, rating, play time and last played follow
  Rockbox's rules (Gather Runtime Data, the 15 s rule, autoscore, the
  last-played serial, kept on Update Now and lost on Initialize Now). A file
  that moved gets its statistics back as in Rockbox, but Folkbox compares the
  file name, artist, album and title themselves rather than their CRC32
  hashes. A Rockbox theme shows them where its skin does; of Folkbox's own
  layouts only the Rater shows the rating.
- **Your own menus.** `tagnavi_user.config` and `tagnavi_custom.config`
  (and any other file a `%include` names) are looked for at the top of the
  music folder, by file name only, not in `/.rockbox/`. They are read the
  first time the Database is opened after Folkbox starts (Rockbox: at boot),
  and again by a `%reload` entry, or after Native's smart playlist editor
  saves.
- **`%format` on lists other than tracks.** Rockbox applies a `%format`
  (its text, `%sort`, `%limit` and `%strip`) to any list, such as
  `album = "fmt"`. Folkbox applies it to track lists only: other lists show
  the plain values in name order.
- **Menu file header.** Rockbox refuses a menu file whose first line isn't
  `#! rockbox/tagbrowser/2.0`. Folkbox doesn't check that line, so a file
  that works in Folkbox may not load on a player.
- **Smart playlist editor.** Rockbox has no editor for its database menus.
  Native's Smart chip writes each smart playlist as an ordinary entry in
  the `custom` menu of `tagnavi_custom.config`, inside a block marked with
  `# >>> Folkbox smart playlists` comments, and reads that block back to
  list and edit them; lines outside it are kept. The form covers a subset of
  `tagnavi`: groups of rules joined by "or" (Rockbox's `&` groups joined by
  `|`), leave-out rules written negated into every group, Include Unrated
  written as a copy of each rated group with `rating = "0"`, the fields and
  tests the manual lists, lengths as `length` in milliseconds, and an order
  made with `%format` (a number padded and `%strip`ped, or a text field first
  in the line; descending is `%sort = "inverse"`). A comment line
  (`# folkbox "Name" exclude N unrated`) records which clauses are
  leave-outs, because the condition alone doesn't say. The editor refuses
  more than Rockbox's 32 clauses an entry. Older blocks' `lm` (whole
  minutes) rules still read back.
  Rockbox has no date rules, so neither does the editor. Its random order is
  written as a Shuffle Songs entry (`~>`); with a limit, Native picks that
  many tracks at random from all that match, while Classic (like Rockbox)
  shuffles the first ones by artist and title.
- **Export and Import Modifications.** `database_changelog.txt` is written
  to and read from the top of the music folder, not Rockbox's database
  directory. Its file names are storage paths (`/Music/...`), so a changelog
  from a Rockbox player matches when the music sits at the same path.
  Imported ratings above 10 are lowered to 10. After an import Folkbox says how
  many tracks it updated; Rockbox says nothing.
  `lastoffset` is 0, and `lastelapsed` comes from
  Folkbox's Automatic Resume points (and goes back into them on import).

## Plugins

- **Plugins are ports.** Rockbox plugins are C programs written against
  Rockbox's plugin API and screen. Folkbox ports them one by one in Kotlin
  (Plugins › apps, …) and keeps their files and formats. Only music-related
  plugins are ported.
- **Random Folder Advance.** `folder_advance_list.dat` is kept in Folkbox's
  own storage in Rockbox's binary format. The text files it exports and
  imports (`folder_advance_list.txt`) and the optional
  `folder_advance_dir.txt` sit at the top of the music folder, not in
  `/.rockbox/`. Scanning covers the music folder rather than the whole disk.
- **LRC Player.** Lyrics files are looked for as Rockbox does (the track's
  folder and its parents, each one's "Lrc Directory" subfolder, then the
  same under "Lrc Directory"), but only inside the music folder. It looks
  straight away rather than waiting up to 3 s for the track's tags. The
  wipe moves a character at a time rather than a pixel at a time, lines
  wrap where Android's text layout breaks them, and the list moves a line
  at a time. The current line is drawn in the text colour and the rest
  dimmed, rather than with "Inactive Colour". UTF-16 lyrics files are read
  but not rewritten as UTF-8. Not ported yet: the Timetag Editor (so the
  Time Offset isn't saved into the file), Playback Control, Show Statusbar,
  Inactive Colour. With Online Info on, a track with no lyrics file and no
  lyrics tag gets lyrics from LRCLIB (see Online Info).
- **Last.fm Logger.** `.scrobbler.log` goes at the top of the music folder
  (Rockbox: the top of the player's disk), and the playback logs it reads
  are Folkbox's own. Its `#CLIENT` line names Folkbox and its version. View
  log shows the playback log as a plain list rather than through the
  separate lastfm_scrobbler_viewer plugin. With Remove Duplicates on
  Resume Playback, only the copy right after a play (or one overlapping it in
  time) counts as a resume. In Rockbox, once one copy follows right after,
  every later copy of that track counts too, so a resumed track played again
  hours later is dropped; Folkbox keeps that later play.
- **Alarm Clock.** It counts down only while its screen is showing, so it
  keeps the phone's screen on while it waits (a Rockbox player sits in the
  plugin the same way). If the screen is turned off, Android may stop the
  app before the alarm time, and the alarm then doesn't sound. Touch uses
  the plugin library's 3x3 grid.

## Interface

- **Voice and TalkBack.** Rockbox speaks its own menus because a player
  has no screen reader. On Android that's TalkBack's job, so Folkbox
  describes its screens to TalkBack instead of voicing them. List lines
  are read with their state: a setting's value (which Rockbox lists don't
  show), "selected" for the current choice or track. Holding a line is announced as Context Menu. Gestures
  TalkBack can't make have actions: in the playlist viewer, Remove (with
  Undo) and Move Item Up and Down replace swiping a line away and dragging
  its handle; each Quick Screen item steps its setting as a tap on it
  would. On the While Playing Screen the buttons are named for what they do
  (Play or Pause, Previous Track, Next Track, Volume, Shuffle and Repeat
  with their state); holding Play is Stop Playback. The progress bar and
  the volume bar are sliders TalkBack can move, the progress bar reading
  "elapsed of length"; TalkBack skips through the track with it instead of
  holding a skip button. The track is one item, read again when the track
  changes; activating it opens the playlist, as a tap on the art does, and
  the popup's Files, Quick Screen and Context Menu are its actions.
  Elsewhere: the graphical EQ's fields say which is being edited and its −
  and + keys take one step per activation; the colour picker's red, green
  and blue bars are sliders; each pitch screen cell does what a tap does,
  with Big step up and down for holding the pitch cells, and the reading
  is announced as it changes (the ±2% nudge, which lasts only while held,
  is left to TalkBack's double-tap-and-hold); the Alarm Clock and the
  Lrcplayer take their grid's taps as actions.
- **Voice settings.** Say File Type works through TalkBack: the file
  browser says "folder", "playlist" or "audio" after the name. Rockbox
  says the type for files only and "folder" only when spelling names.
  Voice Directories, Voice Filenames and the .talk clip settings aren't
  used: TalkBack reads names.
- **Spoken announcements.** Rockbox speaks with prerecorded `.voice` clips;
  Folkbox uses Android's text-to-speech, saying Rockbox's `<voice>` words in
  the language in use (in English when the phone has no voice for it) and
  leaving numbers, times and dates to the speech engine. It is mixed over the
  music at Voice Prompt Volume without pausing it, as Rockbox's voice is.
  Announce Battery Level says the level as it falls past 50, 30, 15 and 5%,
  none while charging, as Rockbox does, but only while Folkbox's player is
  running, and again each time it starts. A "talk" shortcut says the time and
  date (Voice Menus on): Rockbox says them when the line is voiced, Folkbox
  when it's tapped, and TalkBack reads them as the line's state. The time is
  12- or 24-hour as the phone is set (Folkbox has no Time Format setting).

- **Theme engine.** Folkbox draws its own cabbiev2-style menus and lists.
  With a Rockbox skin as the While Playing Screen (below), the space above
  the click wheel is that theme's virtual screen: its status bar (`.sbs`,
  or Rockbox's inbuilt bar from the Status Bar and UI viewport settings)
  is drawn there, and the menus and lists go in its UI viewport. List
  lines are drawn as Rockbox draws them, in the viewport's font and
  colours, the line selector and the `iconset:` (Rockbox's inbuilt icons
  for `-`), at the theme's pixels; the line height is Rockbox's touchscreen
  one (Line Padding Auto: a third of an inch). Differences: a long
  selected line is cut off rather than scrolled; a line with a second line
  (Now Playing's track, Track Info's label and value) draws both in one
  item; the screens that aren't lists (the While Playing Screen's own
  layouts, dialogs, the Pitch and EQ screens) are still Folkbox's. The
  scroll bar is Rockbox's, in the theme's pixels beside the lines; the
  lines are narrowed for it even when the list doesn't scroll (Rockbox
  then only indents them, on the left). Folkbox's list icons stand for Rockbox's nearest
  (folder, audio, playlist, wrench for submenus and config files, the
  menu-setting icon for other items), not each menu item's own. The title
  is the list's first line with the screen's menu icon, and tapping it goes
  back, as in Rockbox; the title bar's other buttons (▶, the Playlists
  context button) aren't there. When the status bar shows the screen's
  title (`%Lt`), there's no title line; Back, the wheel's Menu key and the
  theme's touch regions remain.
- **Theme-drawn list items (`%Lb`).** A status bar that draws list items
  with its labelled viewports draws Folkbox's list lines, as Rockbox's
  skinned lists do; as there, outside an item `%LT`, `%LI` and `%LN` give
  the selected item's. Lines with more than one line of text or a value
  (Track Info, Properties, bookmarks, Folkbox's lines with a second line)
  are drawn the usual way, as Rockbox doesn't skin multi-line lists; so
  are lines showing a value at the right, which Rockbox's lists don't
  have. The main menu's Now Playing leaves out the track under it, so
  it's one item, as in Rockbox. Differences: `%LT` and `%LI` give only the item's own (or the
  selected item's) text and icon (a neighbour's, `%LT(-1)` and the like,
  gives nothing, since a line doesn't know the others); a tiled list
  (`%Lb(…, tile)`) has its items one to a line rather than in a grid;
  `%LR` is the item's place in the list rather than its line on the
  screen; the `%LB` scroll bar isn't drawn (Folkbox's own is). Items are
  drawn once, not redrawn for scrolling text, and each starts from its
  viewports' own colours: a `%Vf` or `%Vb` one item sets doesn't carry to
  the next, as it can in Rockbox. Disabled lines aren't greyed. A `%Lb`
  with no height (`-`) uses the list's line height; Rockbox draws no
  items. TalkBack's focus and explore-by-touch use the lines as drawn,
  however short (Android's usual 48 dp minimum touch area isn't applied
  inside a theme). `%Li` gives the icon Rockbox's matching
  menu has, by screen. `%cs` gives the screen as Rockbox's nearest one.
- **Theme-drawn Quick Screen (`%QT`).** A status bar with `%QT` draws the
  Quick Screen itself, as in Rockbox: Folkbox draws nothing over it, taps
  that miss the status bar's touch regions change items by where they land
  on the theme's screen (taps beside it do nothing), and the wheel works
  as usual. An item with no
  setting reads "ERR", as in Rockbox. For TalkBack, the four items are
  still there, unseen, where Folkbox would draw them.
- **Splashes and Yes/No in a theme.** Messages Rockbox shows as a splash
  are Android toasts, except with a theme on: then, while Folkbox is in
  front, they're Rockbox's splash box (the UI viewport's font and colours,
  bordered, centred; over the whole screen on the While Playing Screen),
  for two seconds or three and a half for longer ones, rather than until
  the next screen update. Rockbox keeps a splash box from shrinking
  between splashes on one screen; each of Folkbox's is its own size.
  TalkBack reads the message. A Yes/No question's message lines are the
  theme's text too; Yes and No are list lines to tap, as elsewhere.
- **Pitch and the Graphical EQ in a theme.** As in Rockbox, they turn the
  theme off: the whole theme screen, no status bar, title or backdrop, in
  the Foreground and Background colours and the UI font, and the status
  bar's touch regions off. Back or the
  wheel's Menu leaves the EQ. Folkbox's extras stay, in the theme's
  colours: the EQ's step buttons, and each band's line being tappable.
  The pitch screen's small arrow icons aren't drawn.
- **Theme packages.** Theme Settings › Browse Theme Files › Install Theme
  Package… takes a Rockbox theme `.zip` and unpacks its `.rockbox/` folder
  into the app's own storage, keeping Rockbox's paths (`/.rockbox/wps/…`).
  Rockbox has no installer: themes are copied to the player by hand. A
  package may not be over 64 MB or 4,000 files, may not write outside
  `.rockbox/`, and may not replace a bundled file. Every `.wps` is checked as
  checkwps does; the report lists parse errors and tags Folkbox doesn't
  draw, and a theme whose skin doesn't load isn't listed. Long press an
  installed theme to delete the package it came in (Rockbox has no delete);
  files another package also brought stay. The same menu's *Screen Size*
  sets the screen a theme is drawn for, where Folkbox's guess is wrong
  (Rockbox needs none: a theme is drawn on the player's own screen).
- **Theme preference files.** A skin reads them (`%ft`) as in Rockbox, but
  they're in the app's own storage, where you can't edit them: a theme shows
  its author's choices.
- **Bundled cabbiev2.** cabbiev2 comes in nine sizes: 240×320, 320×240,
  240×400, 320×480, 360×400, 360×640, 400×240, 480×272 and 480×800, the
  ones that best fill a phone in one of its layouts (portrait or
  landscape, with a panel or without). A Rockbox build installs one. The
  Rockbox logo in its backdrops is replaced by a "folkbox" wordmark, or
  just taken out where the skin draws over its place (360×640, 480×800).
- **Theme colours.** Foreground, background, line selector start / end /
  text colour, list separator colour, Line Separator and Line Selector Type
  work and are read from `.cfg` files as Rockbox writes them (`rrggbb`).
  The defaults are cabbiev2's colours and its touchscreen Line Separator
  (Auto), the theme Rockbox installs by default, not the values compiled
  into Rockbox's settings table. With no
  bitmaps to recolour, Folkbox derives the rest: the backdrop runs from a
  lighter shade of the background at the top to the background, dim text
  and the greys of bars and panels are mixes of foreground and background,
  and the glossy controls and lit icons take the line selector colours.
  Line Selector Type Pointer draws a cursor in front of the line; Bar
  (Inverse) uses the foreground colour for the bar and the background
  colour for its text. The system bar icons turn dark on a light
  background.
- **Colour picker.** Theme Settings › Colours has Rockbox's items and
  picker: red, green and blue sliders, refusing a foreground equal to the
  background ("Invalid colour") as Rockbox does. Components run 0–255
  instead of the LCD's 5/6/5 bits. Touch: drag or tap a slider or step it
  with −/+ (repeat while held), then OK or Cancel. The picker shows a sample
  list in the new colour, and the Colours menu shows each colour's hex value.
  Reset Colours returns to cabbiev2's colours, Folkbox's defaults, rather
  than the LCD defaults. When the chosen text and background are too close
  to read (under WCAG's 3:1), the screens on the way to the colours
  (Settings, Theme Settings, Colours, the picker, Browse Theme Files) draw
  in cabbiev2's colours so the choice can be undone; the picker warns
  before such a colour is saved.
- **Playing screen popup.** cabbiev2 shows its Browse / Quick Screen /
  Context Menu popup on any touch, over the track lines. Folkbox shows it
  only for a tap on the track lines or the space around the art, so using
  the progress bar, the buttons or a gesture doesn't hide what's playing.
- **Playing screen gestures.** Folkbox adds gestures over the art and
  track lines, each switchable in Theme Settings › Folkbox › Now Playing
  Gestures (all on by default): swipe left / right for the next / previous
  track, swipe up for the playlist, double-tap to play or pause,
  long-press for the Context Menu, and a vertical drag along the right
  edge for the volume. With Double-Tap on, a single tap waits a moment to
  be sure it isn't a double one.
- **Folkbox settings.** Settings Rockbox doesn't have sit in Theme Settings
  › Folkbox and are saved in `config.cfg` under `folkbox ...` names, which
  Rockbox ignores. `.cfg` files saved under the app's earlier names,
  SlopBox and Sockhop, with `slopbox ...` or `sockhop ...` names, still load.
- **Haptic feedback.** In place of a player's button clicks, Folkbox
  vibrates briefly on long-presses, gestures, each step of a held seek or
  −/+ button, Quick Screen changes, edge volume steps, moving a line in
  Native's queue and each new letter
  while dragging the scroll bar (Theme Settings › Folkbox › Haptic
  Feedback, on by default; Android's own touch vibration setting applies
  too). With the click wheel it also ticks for each step of the wheel and
  each button press, in place of Rockbox's Keyclick, which Folkbox doesn't
  play.
- **Panels.** A Folkbox addition (Theme Settings › Folkbox › Panels): a
  panel below the screen, beside it in landscape, holding the click wheel
  or the current playlist (Playlist, off by default). With both ticked the
  While Playing Screen switches between them with a strip of dots; other
  screens show only the wheel. The Playlist panel plays a track on a tap
  and stays; a long press opens Rockbox's playlist viewer on its menu.
- **Click wheel.** A Folkbox addition (Theme Settings › Folkbox › Panels ›
  Click Wheel, off by default): an on-screen scroll wheel driven as Rockbox
  drives an iPod. The buttons follow Rockbox's iPod keymap
  (`keymap-ipod.c`) and its action lookup, including the pre-button rules,
  so a short press and a hold do different things. Presses repeat at
  Rockbox's timing. Scrolling steps every 15° as the iPod's driver does,
  and lists accelerate on fast turns with its curve. Wheel Sensitivity
  changes the step: Low is 22.5° (the iPod nano's), High 10°. Panel Side in
  Landscape puts the wheel right, left or nowhere. Where it differs:
  - The wheel can't be clicked, so a touch on a button counts as a press
    once it has stayed still for a moment (0.12 s, 0.06 s for Select) or is
    lifted. A touch that moves first turns the wheel. Holds therefore take
    that much longer than on a player.
  - Select+Play (the hotkey) isn't available: the wheel takes one touch at a
    time.
  - Two keys sit in the corners beside the wheel: Q does what holding Menu
    does (the Quick Screen) and C what holding Select does (the context
    menu), at once. The iPod has no such keys; they make up for holds
    being slower on a touchscreen.
  - With the wheel on, the While Playing Screen hides its previous / next
    buttons, which the wheel's Left and Right do. Play / pause stays as
    the status icon.
  - Every list uses the file browser's keymap, where Play opens the While
    Playing Screen and holding it stops playback. Rockbox's setting value
    lists use the standard keymap, where holding Play goes back. Stop
    pauses and returns to the start of the track, as holding Folkbox's Play
    button does.
  - Lines outside a screen's scrolling list (a button above it, say) can't
    be reached with the wheel; tap them.
  - Menu from the main menu returns to the screens it came from, but a
    settings submenu reopens at the top of Settings (with the cursor on
    the submenu you were in).
  - No beep at the end of a list.
  - The cursor (the line selector) is drawn only with the wheel on; with it
    off, lines highlight as before. A list keeps its cursor while you're
    in a screen below it, as Rockbox's do.
  - Setting value screens are lists as in Rockbox, but the value changes
    only when Select keeps it, not live as the cursor moves, and holding
    Select doesn't reset it to the default.
  - Yes/No questions take Select as Yes and anything else, even a turn
    of the ring, as No, as Rockbox does; the wheel can't reach the
    on-screen Yes and No lines.
  - In the LRC Player, holding Select does nothing: Folkbox has no lyrics
    editor.
  - The Alarm Clock and other plugins use the plugin library's iPod keys,
    where the combinations (Select+Menu to cancel, Select+Play to exit)
    can't be pressed; Menu leaves the Alarm Clock, as on an iPod.
  - The Rater's star keys are touch only: the While Playing Screen keeps
    its Rockbox keys.
  - The wheel is hidden while TalkBack is on.
- **Rockbox skins (`.wps`).** A `wps:` setting naming a skin file draws
  it as Rockbox does, into a virtual screen of the skin's size: its
  backdrop's, else a size in its file name, else its theme's `backdrop:`
  picture's if the viewports fit it, else one in its theme's or
  package's name (`Snappy-Touch-480x800`) that holds what it draws, else
  the smallest Rockbox screen that holds its viewports, its `%x` images and
  the theme's "ui viewport". It's scaled to fill the space
  beside the panel, or the screen without one, and centred. With a panel,
  the theme takes the phone's short side (the width upright, the height in
  landscape) at its own shape and the panel the rest, down to a smallest
  panel: upright one that keeps the click wheel's keys at 48 dp, in
  landscape the wheel's usual size. Of a theme in several sizes, Folkbox
  uses the one chosen with Size for that orientation, else 320×240. The
  theme list says whether a theme leaves a large panel (half the screen or
  more) or a small one. Rockbox
  draws 1:1 on its own LCD. Folkbox's Theme Scaling setting chooses how:
  Fill (the default) scales by the largest factor that fits, keeping a
  whole number when one is within 4%, and draws a fractional scale "sharp
  bilinear" (nearest neighbour up to the next whole number, then filtered
  down), so only the screen pixel at each LCD pixel's edge is blended;
  Pixel Perfect scales by a whole number only. A screen smaller than the
  theme is filtered down in both modes.
  - Text in a skin is drawn with the theme's bitmap font at the theme's
    scale, as on a Rockbox player, so Android's font size setting doesn't
    change it; Fill scaling is the way to make it bigger. TalkBack still
    reads every line.
  - Theme `.cfg` files whose names differ only in a screen size
    ("cabbiev2 320x240", "x.240x320x16") are one theme, listed once in
    Browse Theme Files with its scale and coverage. Folkbox uses the size
    that covers the most of the space (one that needn't shrink, if any),
    and switches when the space changes shape; the new size's settings
    load except those changed since the old size loaded, and a theme
    setting only the old size's file had goes back to its default. A
    Rockbox player has one screen and one size.
  - Browse Theme Files › Theme Sizes to Download lists the screen
    sizes Rockbox's theme site has players for (240 pixels each way or
    more), ordered by how much of the theme's space each would cover just
    now, with those players as the site names them and its theme count
    (December 2026), to look for there.
    Rockbox has no such list: a player takes its own size.
  - Theme Settings › Folkbox › Own Theme in Landscape (off by default)
    keeps Rockbox's theme settings (those Save Theme Settings writes)
    apart for portrait and landscape: turning the phone saves the
    outgoing set and loads the other (filesDir/theme-portrait.cfg,
    theme-landscape.cfg). Landscape starts as a copy of portrait. Turned
    off, the settings in use stay; turned back on, each orientation's
    last set comes back.
  Rockbox's own skin parser reads the file. Differences:
  - With the status bar showing on the While Playing Screen (`%we`, or the
    Status Bar setting when the skin has neither `%we` nor `%wd`), the skin
    draws over it, and its default viewport is the whole virtual screen,
    where Rockbox makes it the UI viewport.
  - A skin without `%X`, or with `%X(d)`, shows the theme's `backdrop:`,
    as Rockbox does.
  - Rockbox's inbuilt status bar (`%wi`) shows battery, plug, volume, play
    state, repeat, shuffle, the skin's touch lock and the clock; the
    volume is the phone's, put on Rockbox's -74…+6 dB scale, and a
    charging battery doesn't animate.
  - `%Sx` gives the English text for strings outside Rockbox's settings
    table.
  - A skin saved with Windows line ends (CR LF) draws its lines without
    the CR, which Rockbox keeps and draws as the font's glyph 13 (a box in
    most fonts).
  - A touch region with an action Folkbox hasn't (the radio's `presets`,
    `mode`, `record`) does nothing, where Rockbox refuses the skin; themes
    for players without a touchscreen carry them unused. The actions'
    old prefixes (`&action` for `repeat_press`, `*` long press, `!` reverse
    bar, `^` allow while locked) are read as Rockbox before 3.8 did.
  - Radio and recording tags (`%tp`, `%Rp`, `%tf`, `%Tn` and the like) are
    those of a player without them. `%VB` viewports draw on the backdrop,
    which later viewports' clears show, as in Rockbox; since Folkbox redraws
    the whole screen each time, what they drew is gone from the backdrop
    once they're hidden. Over a backdrop picture, a `%VB` viewport's own
    clear shows the picture, where Rockbox fills the background colour.
  - `%Vp` (the playlist viewer) lists tracks in playlist order. With
    Repeat One, Rockbox shows the current track on every line; Folkbox
    shows the playlist. The line after the current track is the next one
    Folkbox will play, which skips tracks below *Minimum Stars*. Until a
    listed file's tags have been read, its line shows what the playlist
    knows (title and path).
  - Peak meters (`%pm`, `%pL`, `%pR`) measure the decoded audio before
    Folkbox's volume and before Android's output buffer, so they move a
    little ahead of what you hear and don't drop when the volume is
    turned down. A theme with a meter redraws 10 times a second while
    playing. The bar's own hold-time mark isn't drawn on `%pL`/`%pR`
    bars; `%pm` draws its peak hold and clip marks as Rockbox does.
  - A-B and cue markers aren't drawn on `%pb` bars.
  - `%bv` (battery voltage) and `%bt` (battery time) show "?"; `%lh` (disk
    LED) and `%mr` (remote hold) are always off.
  - `%St` gives a setting's value as Rockbox's settings table words it;
    settings Folkbox doesn't have give nothing.
  - `%T` regions: `hotkey` runs WPS Hotkey through the context menu, as
    the C key's long press does; `lock`
    locks the skin's other regions until it's pressed again (`%mh` shows
    it), as Rockbox's touch lock does.
  - Rockbox's whole font pack is built in (a player needs it installed
    separately), so themes find the fonts they name; a theme's own fonts
    take precedence. When the theme's `font:` isn't found, the skin's UI
    font is Rockbox's system font. A missing `%Fl` font or image stops the skin
    loading, as in Rockbox; the screen then says which line failed.
  - TalkBack reads the skin area as one item (title, artist, album) with
    play/pause, previous, next and the pop-up's actions.
- **While Playing Screen layouts.** Besides Rockbox skins,
  Theme Settings › While Playing Screen picks one of Folkbox's own layouts,
  saved in the `wps` setting under a skin name: Cabbie (`cabbiev2`, the
  default), Big Art (`slop-bigart`: the art across the screen with the
  track over it, on a blurred copy of the art on Android 12 and later),
  Large (`slop-large`: no art, big type and buttons), Minimal
  (`slop-minimal`: no art, only skip and play/pause) and Rater
  (`slop-rater`, below). On every layout the time left can be tapped to show the track's length instead, the progress
  bar thickens while it's dragged, and the Cabbie layout shows the codec
  line under the artist when there is art. Theme Settings › Folkbox ›
  Album Art Colours on While Playing Screen (off by default) takes the
  line selector colours, and so the bars and buttons, from the art while
  that screen is showing.
- **Rater layout** (`slop-rater`). Folkbox's own, for rating a big
  collection quickly; a Rockbox skin can show a rating (`%rr`) but has no
  way to set one. It is Minimal with the track's stars under it and one key
  per star (1 to 5), stored as the Rockbox rating stars × 2, the same value
  Set Song Rating sets, plus Undo. Each rating exports
  `database_changelog.txt` (Export Modifications) to the music folder, so
  the ratings reach the card without a trip to the Database menu. Tracks
  must be in the database to be rated. While it's the While Playing Screen
  the context menu has two items Rockbox doesn't, also in Theme Settings ›
  Folkbox, both on by default: Skip Rated Tracks (the player passes over
  rated tracks when it changes track, whether a track ends, Next is
  pressed or a hop runs past the end) and Next Track After Rating. On this
  layout a swipe across the track always changes track (to the next unrated one
  with Skip Rated on), while the buttons keep Rockbox's skip rules, so with
  Skip Length set they hop through the track. It replaces the Track Rater
  plugin of 1.1.0: its Play Playlist is the Playlist Catalogue or the file
  browser, and its Order is Shuffle, the database's views or Sort Playlist.
- **Look.** Theme Settings › Folkbox › Flat Style (off by default) drops
  the gloss from bars, buttons and icons. Text Size (Small, Normal, Large,
  Huge) scales the type and line heights; it's Folkbox's own setting, and
  Rockbox's Font setting is used only by Rockbox skins.
- **Navigation at Bottom.** Theme Settings › Folkbox › Navigation at Bottom
  (off by default) moves each screen's title bar (back, title, buttons) to
  the bottom, above the mini-player, for one-handed use.
- **Playlist viewer editing.** Besides Rockbox's context menu (Remove,
  Move), a line can be swiped left to remove it, with Undo for a few
  seconds, and dragged by its ≡ handle to move it.
- **Rotation.** Rockbox's screens have one fixed size. Folkbox follows the
  phone's rotation; in landscape the While Playing Screen puts the art and
  track on the left and the bar and controls on the right.
- **File browser title.** With Show Path set to Full Path, each folder in
  the path can be tapped to go back up to it. With Current Directory Only,
  tapping the folder's name lists the folders above it to jump to.
- **Status Bar.** Rockbox's status bar shows battery, volume and play
  state icons. With a Rockbox theme on, the setting places that bar, as in
  Rockbox (see Theme engine). Otherwise Folkbox has Android's for that, and
  uses the Status Bar setting to place a mini-player instead: a strip with a progress line,
  album art, title, artist and play/pause (hold: stop). Tapping it, or
  swiping from it into the screen, opens the While Playing Screen. It is
  hidden on screens that already show the track (While Playing Screen,
  album art, LRC Player). The default is Bottom (Rockbox's is
  Top), so a `.cfg` without a Status Bar line gives Bottom. The Files and
  Database title bars' ▶ button appears only with the Status Bar off.
- **Scroll bar.** Scroll Bar (Off, Left, Right) and Scroll Bar Width work
  on every list, with the width in dp (at least 4) rather than pixels
  outside a theme (a theme's are its own pixels). On
  a touchscreen the thumb can be dragged; a touch must start on the thumb,
  so taps elsewhere along the edge still reach the list. While dragging, a
  bubble shows the first letter of the top line in Files, the Database's
  value lists and the Playlist Catalogue (digits as #), and the line
  number elsewhere. The same bubble shows the selected line's letter while
  the click wheel is turned fast (accelerating), even with the scroll bar
  off. Rockbox's scroll bar only shows position, and it has no such bubble.
- **Main menu.** It has Rockbox's order and Settings > Main Menu
  customisation (a port of the main_menu_config plugin), but only the items
  Folkbox has: no Recording or FM Radio. Folkbox doesn't use the Rockbox name
  or logo for itself.
- **System menu.** Folkbox's logo as a banner at the top, then Rockbox's
  Rockbox Info, Credits, Running Time and Legal Notices, plus About Folkbox; no Debug (Keep Out) menu, since its screens
  are about player hardware. Rockbox Info is "Folkbox Info": battery, the
  music folder, version (with the Rockbox revision), date, time and free
  space on internal storage and the SD card. It has no buffer line (Folkbox
  decodes as it plays rather than filling a big buffer) and no battery time
  estimate. Running Time counts while Folkbox's playback service is running,
  not while the phone is on; it resets when the charger is unplugged, as in
  Rockbox.
- **About screen links.** About Folkbox has two lines Rockbox's doesn't: Website
  (folkbox.greenjon.com) and Donate (the maintainer's PayPal page). Each opens
  the link in the browser. Apart from Online Info (below), which is off by
  default, nothing else in Folkbox goes online.
- **Quick Screen.** It shows Rockbox's four configurable items and uses
  Rockbox's touchscreen rule (a tap in the top, left, right or bottom third
  changes that item; anywhere else leaves), drawn as text rather than with
  Rockbox's arrows.
- **Setting context menu.** A long press on a setting gives Rockbox's menu.
  A long press on a submenu just opens it.
- **Shortcuts.** `shortcuts.txt` is kept in Folkbox's own storage, not
  `/.rockbox/`. Its format is Rockbox's. "debug" shortcuts and "reboot" only
  say they aren't available, "shutdown" closes Folkbox as Idle Poweroff does,
"talk" time shortcuts say the time (see Spoken announcements), and the `icon:` number is kept
  but Folkbox picks the icon by type. A "browse" shortcut to a file opens its
  folder with the file selected; a "file" shortcut plays it.

## Native interface

Folkbox has two interfaces (Settings › Appearance › Interface, or Interface at the top of
the Folkbox menu in Classic). **Classic** is the Rockbox-style interface the rest of this file
describes. **Native** is a plain Android one that doesn't try to look like Rockbox. It's new
installs' default; an install that upgrades keeps Classic and is offered Native once. The
player, settings and files are the same in both. Native differs from Rockbox in these ways:

- **No main menu, Quick Screen, themes or click wheel.** Native has four tabs (Home, Library,
  Files, Search), a mini-player and its own Now Playing screen. Rockbox themes, the panels and
  edge-swipe volume apply only to Classic. The cover on Native's Now Playing takes the While
  Playing Screen's other gestures (swipe for tracks, swipe up for the queue, double-tap, hold),
  switched by the same settings. Native adds its own: swiping the cover or the top line down
  closes Now Playing, and on the mini-player a swipe up opens it and a swipe sideways changes
  track (with Swipe Art to Change Track).
- **Settings are regrouped.** Rockbox's menus become nine groups, at most two levels deep, with
  a search box that finds a setting by its title, its Rockbox menu path or its value. Settings
  keep Rockbox's names. A setting that depends on another is shown under it. Some
  settings change at once with a switch or slider where Rockbox opens a list.
- **Native-only settings.** Colours (System: wallpaper colours on Android 12 and later; Album:
  the playing cover's; Light or Dark: Folkbox green), Pure Black, Rating Mode, Swipe Songs to
  Queue and Album Cover Size are Native's own; Classic ignores them.
- **Customize.** Now Playing's lower buttons, Home's sections and the Library's lists can be hidden
  and reordered (Settings › Appearance › Customize, or by holding one). Rockbox has this only for the
  main menu (`root menu order`, which Native doesn't use). Each list is one text setting in
  `config.cfg`, a hidden item marked with a minus sign: `queue, sound, -lyrics`. Hidden buttons
  move to Now Playing's ⋮ menu, and the Library keeps at least one list. Now Playing's stars, format line and
  Playing From can be turned off. Start Tab chooses the tab Native opens on, where Rockbox's Start
  Screen has its own choices; List Rows makes song rows compact; and with Open Now Playing When a Song Starts off,
  playing a song leaves you in the list (Rockbox always goes to the While Playing Screen).
- **Editors are Classic's.** The equalizer, colour picker, font and language lists, plugins,
  shortcuts, playlist catalogue, Track Info and Add to Playlist open their Classic screens.
- **Library is built from the database.** Albums, Artists, Songs, Genres, Composers, Years, Top
  Rated, Unrated (every track with no rating, in album order) and Most Played are lists Native makes from the database rather than Rockbox's
  `tagnavi.config` views (Classic's Database keeps those). An album is grouped by album artist
  (or artist) and album name.
- **Search.** Search looks through the database's songs, albums and artists and folder names
  at once (Any), or through one field chosen with a chip: artist, album, title, composer,
  genre, year, folder or file path. Rockbox's database search asks for one tag at a time and
  has no every-field search. Native's Year matches the start of the year, and Any shows at most
  50 songs, 30 albums, 5 artists and 20 folders (one field: 500), those with a word that
  starts with the query first, then by field, title before artist before the rest; a song found by
  another field shows it. Searching settings is in
  Settings; Search ends with a link to it.
- **Song rows.** Native's own settings Songs: Second Line and Songs: Right Side choose what a
  song row shows besides its title (Rockbox lists have no such setting; their database lines
  come from `%format`). A one-field search's songs can be sorted by title, artist, album, year,
  length, rating or play count, either way. Swiping a song right plays it next and swiping it
  left adds it to the end of the queue (Swipe Songs to Queue, on by default), with Undo for a
  few seconds unless the queue was empty. TalkBack has both as actions, whatever the setting.
- **Long lists.** Albums, Artists, Songs, Genres and Composers have a handle to drag, which shows
  the letter it has reached. Pinching the album grid changes Album Cover Size.
- **Track and group menus.** Native's menus are bottom sheets of its own, not Rockbox's
  context menu. The track menu has Play Now (the song alone replaces the queue), the star
  rating, and Insert Shuffled, which Rockbox offers only for folders and playlists. Albums,
  artists, folders, genres, composers, years and smart playlists have a group menu (Play,
  Shuffle, Play Next, Add to Queue, Insert Shuffled, Add to Playlist, Go to Artist, Show in
  Folder, Pin) where Rockbox's database lists have Playing Next and Add to Playlist. Play Next puts
  the songs straight after the playing one and Add to Queue at the end (Rockbox's Play Next and
  Play Last). A folder is always taken with its subfolders (Rockbox asks).
- **Now Playing.** Repeat steps through Off, All and One; holding it offers all five modes.
  Holding Shuffle offers Shuffle By's kinds and turns Shuffle on. Stars set the database rating (two Rockbox points a star). Lyrics show in place of
  the cover, found as the Lyrics plugin finds them; tapping a synced line seeks to it. Bookmark
  makes a bookmark as Classic's context menu does. With the controls beside the cover
  (landscape), they scroll when they don't fit. The bottom buttons drop their labels when those
  don't fit side by side. ⏮, ⏭ and the cover's swipes follow the player's skip rules (Skip
  Length, Prevent Track Skipping, the rating filter) as Classic's do; in Rating Mode a swipe
  always changes track, as on the Rater layout. Holding ⏮ or ⏭ seeks as in Classic, by FF/RW
  Min Step and Seek Acceleration. Tapping the title opens the album, and the artist's name
  their page.
- **Rating Mode.** Now Playing's Rate button (also *Settings › Playback › Ratings*, off by
  default) swaps the stars for the Rater layout's keys, 1 to 5 stars and Undo; tapping the lit
  key doesn't clear the rating. It is Native's version of the Classic Rater layout: Skip Rated
  Tracks and Next Track After Rating apply in Native only while it's on, and each rating
  exports `database_changelog.txt`. Classic still goes by its layout alone, so a Rater layout
  left on in Classic doesn't skip tracks in Native, and Rating Mode doesn't in Classic. Rockbox
  has neither.
- **Queue.** Lines are moved by dragging their handle (the list scrolls when one is held at its
  edge), and removed by swiping them left (with Undo for a few seconds) or from their menu.
  TalkBack has Move Up, Move Down and Remove as actions. The playing track can't be removed.
  Saving opens Classic's Current Playlist menu. Lines show their tracks' stars, and the ones
  the rating filter will pass over (Minimum Stars, or Skip Rated in Rating Mode) are dimmed;
  Rockbox's playlist viewer shows neither.
- **Pinned.** Home's pins are Rockbox's shortcuts (`shortcuts.txt`). A setting shortcut opens
  Settings searching for that setting.
- **Languages.** Native's own words (tabs, headings, buttons) are Folkbox text like the rest:
  looked up in the Rockbox language, with unreviewed machine-translation drafts. Settings'
  names are Rockbox's strings, as in Classic.
- **Shuffle buttons.** Native's Shuffle buttons (album, folder, artist) turn Rockbox's Shuffle
  setting on and start at a random track (or, by Shuffle By, at the start of a random album or
  artist); Rockbox has no such button. A plain play leaves Shuffle
  as it is, as Rockbox's browser does.
- **Files tab.** Show Files, Show Filename Extensions, the sort settings and Max Entries apply as
  in Classic, but the tab lists only folders, tracks and playlists, since it has no viewers for
  other files.
- **The player's questions** (create a bookmark? which bookmark to resume?) are Material dialogs
  with the same answers as Rockbox's: "Don't resume" is the dialog's button instead of the first
  line of the list.

## Online Info

Rockbox never goes online. Folkbox has one setting that does, **Online Info** (the last item of
the Folkbox menu; Settings › Library and files in Native), **off by default**. The `INTERNET`
permission is in every build, because the F-Droid and GitHub APKs are the same build, but
nothing is sent while the setting is off. The plan is in `docs/online-info-plan.md`.

- **Lyrics from LRCLIB.** When lrcplayer's own search (lyrics files, then ID3 SYLT/USLT) finds
  nothing, the LRC Player plugin and Native's lyrics pane ask lrclib.net by artist, title, album
  and length, preferring timed lyrics. The answer is kept in Folkbox's storage, not written into
  the music folder, so Rockbox on the same card won't see it. Online lyrics say "Lyrics from
  LRCLIB".
- **Artist, album and song information.** A screen Rockbox doesn't have: facts from MusicBrainz
  and the introduction of the Wikipedia article (found through Wikidata, in Folkbox's language
  or else English). Classic opens it from the While Playing context menu and from the file and
  playlist viewer context menus, as an extra item shown only while the setting is on. Native
  opens it from Now Playing, the track menu, and artist and album pages.
- **Caching.** Answers are cached in the app's cache folder (`cache/online/`, left out of Android's
  backups) for 30 days (misses for 7), at most 4 MB with the oldest dropped first, and cleared with
  Clear Online Cache on the info screen. MusicBrainz is asked at most once a second.
