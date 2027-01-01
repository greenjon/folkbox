# Folkbox Native interface

Status: agreed 2026-12-20, released in 1.12.0. File references as of 1.11.4.
Mockup (private to the owner): https://claude.ai/artifact/YGZPP7RMVD2MPVoCACbmNu

## Goal

A second interface that is a plain Android app and makes no attempt to look like Rockbox: Material 3, bottom tabs,
two levels of settings at most. Today's interface becomes **Classic** and keeps the Rockbox look, themes and the
click wheel. Both run on the same engine, settings store, database, playlists and bookmarks, so switching between
them loses nothing.

## Decided

- **Native is the default for new installs.** Rockbox users can switch to Classic in Appearance › Interface.
- **Native has no Rockbox themes, skins, click wheel or panels.** Those settings live in one group, Classic interface,
  and only Classic reads them.
- **Tabs:** Home, Library, Files, Search. Files stays a main tab, because browsing by folder is what sets Folkbox
  apart. Settings sit behind a gear on each tab's top bar, and on the rail in landscape.
- **Mini-player** above the tabs. It opens a full-screen **Now Playing**, and the queue slides up over it.
- **Now Playing takes its colours from the album art.** It's on by default in Native, and a setting turns it off.
- **Rest of the app:** wallpaper colours on Android 12 and later, Folkbox green below that or when chosen. Dark mode
  follows the system, with a pure black option.
- **Settings:** 10 groups, each one page with headings. Only editors such as the graphical EQ open a page of their own.
  Two panes in landscape, a list and then a page in portrait. Search also matches the Rockbox names and paths.
- **Settings stay Rockbox's.** Native only regroups and renames them. Values, `config.cfg` and `.cfg` files are
  unchanged, so a `.cfg` saved in one interface loads in the other.
- **Settings Folkbox doesn't use yet are hidden in Native** (the 26 marked *not used yet* in `docs/manual/menu-tree.md`).
- **Landscape:** a side rail replaces the tabs. Now Playing puts the cover, the controls and the queue side by side.

## Rules

- `docs/ui-plan.md` says the default look stays cabbiev2. This plan overrides that on purpose. Record it in
  `docs/DIFFERENCES.md` in the first change, in a new **Native interface** section that lists what Native leaves out
  or does differently (Quick Screen, themes, the main menu, renamed settings, hidden settings).
- Never brand it as Rockbox. Native names Rockbox in two places only: "Classic brings back the Rockbox look", and the
  old names that search shows. Both say Folkbox is based on Rockbox, which is allowed.
- Classic doesn't change, except for code moved out of it so both interfaces can share it (state holders, actions).
- New features go into Native first. Classic gets them when they fit Rockbox's screens.

## Phase 0: foundations (M)

1. **Interface setting.** New `folkbox interface` (Choice: Native, Classic), added to `FolkboxSettings`
   (`RockboxSettings.kt:667`) like the other Folkbox keys, so it goes in `config.cfg`. The default is Native for new
   installs and Classic for upgrades (see Decided later).
2. **Root switch.** `MainActivity.setContent` (`MainActivity.kt:97`) picks `SlopApp` (Classic) or a new `NativeApp`.
   Switching redraws in place, as a language change does now.
3. **Package.** New code goes in `ui/native/`, so Classic files stay untouched.
4. **Theme.** `NativeTheme` builds a Material 3 `ColorScheme`: `dynamicLightColorScheme` and `dynamicDarkColorScheme`
   on API 31 and later (minSdk is 28, so guard it), otherwise a scheme seeded from Folkbox green. Adds three settings:
   `folkbox native colours` (Wallpaper or Folkbox green), `folkbox dark mode` (System, Light, Dark) and
   `folkbox pure black`. `material3` is already a dependency but no file uses it yet.
5. **Colours from a cover.** `ArtAccent.of(art)` already picks one accent colour (`NowPlaying.kt:216`). Extend it to a
   full tonal scheme from that seed, using Material's colour utilities or a small port of them. Choose and test this
   here, because Now Playing and the queue both need it.
   - New key `folkbox native art colours` (default on). Classic's `folkbox art colours` keeps its default of off, so
     Classic looks the same as before.
6. **Navigation.** A small hand-written state (`NativeNav`): one back stack per tab, plus the Now Playing and queue
   layers. It follows `Nav`'s approach (`App.kt:31`) and keeps the app free of a navigation library. Back pops the
   tab's stack, then goes to Home, then leaves the app. Unit-test it as a pure reducer.
7. **Layout rule.** Two panes and the rail when the window is at least 600dp wide. Most phones in landscape qualify,
   but they are only about 400dp tall, so landscape screens must work in that height (the mockup is drawn at 915×412).

## Phase 1: settings (L)

Ships first: it's the biggest win and needs no other Native screen. Until the rest of Native exists, the Classic
main menu can open it behind a flag, so it can be tested on its own.

1. **Settings map.** `NativeSettingsMap.kt`: a list of groups, each with sections, each with rows. A row is one of:
   - a `cfg` key, with an optional new title from a string resource
   - several keys combined in one row (crossfade fade-in delay and duration, compressor attack and release)
   - an action that names a `runFunction` function (`SettingsTree.kt`, about lines 165-260)
   - a Folkbox page (EQ, colours and so on)

   A row can depend on another row (`dep`). The grouping is the mockup's, which uses every setting in the current tree.
2. **Coverage test.** A unit test walks the catalog's menu tree and the Folkbox menu. Every used setting and action
   must appear exactly once in the map or in an explicit `hiddenInNative` list. When Rockbox or Folkbox adds a
   setting, the build fails until someone gives it a place.
3. **Rows.**
   - Bool: a switch.
   - Choice and table: the value under the title; tapping opens a dialog with radio buttons.
   - Int and sound: a slider. The labels are pre-computed, so the slider snaps to the label index.
   - Colour: the existing picker.
   - Action: a row with a chevron.

   Dependent rows are dimmed when their parent is off. A long-press keeps today's per-setting menu: Reset, Add to
   Shortcuts, Pin to Home (`SettingsTree.kt`, about 268-330).
4. **Special pages.** Make the `Page.*` editors in `SettingsTree.kt` hostable on their own: graphical EQ, simple and
   advanced EQ, presets, colours, fonts, languages, folder select, time and date. First pass: host them as they are
   inside a Material frame. Restyle them later, one at a time, starting with the EQ.
5. **Search.** Index each row's Native title, Rockbox title and Rockbox path (the path comes from the catalog walk).
   The Rockbox titles are already translated through `cat.str`. A result opens its group and scrolls to the row.
6. **Strings.** New and changed titles need string resources in every language, as `FolkboxSettings` titles do now.
   This is the largest piece of plain work in the phase: around 120 renamed rows. Where the Rockbox title reads
   well, keep it and its translations.
7. **Manual.** `scripts/manual_menu_tree.py` gains a Native output from the map. The manual describes Native first
   and gives Classic its own chapter.

## Phase 2: shell and playing (L)

1. **Tabs and rail.** Each tab's top bar has a gear that opens Settings. The rail also holds the gear.
2. **Mini-player.** Reuse the logic in `MiniPlayer.kt`: cover, title, play/pause, next, and a progress line.
3. **Now Playing.** Large cover, title, artist (opens the artist), rating stars, seek bar, transport, and a row of
   buttons: Queue, Sound (opens the Sound group), Sleep, Lyrics (shown in place of the cover), Bookmark. Format and
   ReplayGain line. Seek by holding next or previous uses Rockbox's FF/RW rule, as `NowPlaying.kt` does now.
   - The Folkbox gestures (swipe cover, swipe up for the queue, double-tap, right-edge volume) apply here.
4. **Queue.** A sheet over Now Playing: reorder by dragging, remove, Save as playlist, Clear. Shuffle, Repeat and
   Party mode as chips. It reads and writes through `Queue` and `Playback.peek`, as the Classic playlist viewer does.
5. **Track menu.** A sheet from ⋮ or a long-press. It contains a rating row, then:
   - Play next, Add to queue, Add to playlist
   - Go to album, Go to artist, Show in folder
   - Bookmark, Pin to Home, Track info, Delete file

   Take the actions out of `ContextMenus.kt` so both interfaces share them.
6. **Hold for options.** Holding Shuffle, Repeat or the sleep timer button opens its choices. This replaces Rockbox's
   Quick Screen in Native (record this in DIFFERENCES).
7. **Sleep timer** sheet with presets and the default length. It uses `PowerMgmt`.

## Phase 3: library, files, search, home (L)

1. **Library.** Fixed views built with `ui/db/Query.kt` over `TagDb`: Albums, Artists, Songs, Genres, Composers,
   Years, Playlists, Top rated, Most played. The Rockbox `tagnavi` tree stays Classic's. Album grid with sort.
   - Covers: decode them in the background into a size-limited thumbnail cache on disk (embedded art, then the
     folder's cover file, as `SessionArt` finds them). This is the main performance risk: measure it on the emulator
     with a library of a few thousand albums before building the grid.
2. **Album and artist pages.** Play, Shuffle, Pin, Add to queue, and a track list showing ratings.
3. **Files.** Phone and SD card, a folder path you can tap, and Play folder, Shuffle folder and Pin buttons. Playlists
   and cue sheets open as they do in Classic. Shares `FileOps` and the folder logic with `Browser.kt`; take the
   browsing state out of `BrowserState` so both use it.
4. **Search.** Database results grouped as artists, albums and songs. Folder and file names come from a walk with a
   time limit or from an index; choose after measuring. Chips filter the results.
5. **Home.**
   - **Continue listening:** the latest resume point and bookmarks (`PlaybackMemory`, `Bookmarks`).
   - **Recently played:** needs `Gather Runtime Data` on. When it's off, hide the row and say why in the editor.
     This overlaps with Play History, a 2.0 maybe in the ROADMAP.
   - **Recently added:** by file time in `TagDb`.
   - **Pinned:** `Shortcuts` as they are now (folder, file, setting, setting with a value). Edit and reorder in place.
6. **Plugins** (alarm, scrobbler, RFA): a row on Home, and a Plugins row in Settings.

## Phase 4: polish and accessibility (M)

- TalkBack: every control labelled, the rating as one adjustable control, the order of the sheets checked. The
  TalkBack work in 1.3.0 is the baseline.
- Key and D-pad focus order, following `docs/keypad-plan.md` (rows at least 56dp).
- Large screens: three panes on tablets (list, detail, Now Playing). Text size follows the system.
- Motion: sheets and Now Playing respect the system's reduce-animations setting.

## Phase 5: default and release (S)

- Switch the default to Native, record it in DIFFERENCES, update the manual, screenshots and store listing.
- A one-time card on Native's Home says Classic is in Appearance › Interface. Upgrades stay on Classic and get a
  one-time card offering Native (see Decided later).

## Testing

- Unit tests: map coverage, `NativeNav`, the scheme built from a cover (contrast passes at least 4.5:1), and the
  library queries.
- `scripts/check.sh` before each change is done. The `verify` skill on the emulator for every screen.
- Never on the phone with the real library: it holds the user's playlist. Use the emulator, which can hold a
  generated test library of several thousand albums for the performance work.

## Decided later (2026-12-20)

1. **Upgrades keep Classic.** When a `config.cfg` already exists, `folkbox interface` defaults to Classic, and a
   one-time card in Classic's main menu offers Native. New installs get Native.
2. **Search is music only.** The results end with a link, "Search settings for <text>", that opens Settings with the
   same text.
3. **Plugins are a row on Home** (and a Plugins row in Settings).
4. **Lyrics show inside Now Playing**, in place of the cover, when the track has an `.lrc` file. Tapping them goes back
   to the cover. Requires taking the LRC plugin's timing and drawing out of `LrcPlayerScreen.kt` so both screens use
   them.
