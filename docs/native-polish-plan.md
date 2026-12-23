# Native polish: fixes, gestures, Customize

Status: written 2026-12-22 against 1.13.0. Steps 1 and 2 built the same day; step 3 is open. The order was agreed the same day: fixes, then gestures,
then Customize. Each step can ship by itself. Follows `docs/native-ui-plan.md`.

Names without a folder are in `app/src/main/java/llm/slop/folkbox/ui/nativeui/`. Sizes: S, M, L.

## Rules for all three steps

- **Defaults keep today's layout.** After an update, nothing is hidden or moved until the user asks for it.
- **Every gesture has a visible or TalkBack equivalent** (a button, a menu row or a custom action).
- **Gestures go through the player's own rules.** Rating filter, Rating Mode, Party Mode and Skip Length behave the
  same whether a track is changed by a button, a swipe or a headset.
- New settings are `folkbox ...` keys in `config.cfg`, listed in `FolkboxSettings.NATIVE_ONLY` and `PLAYER_SETTINGS`,
  and placed in `NativeSettingsMap` (`NativeSettingsMapTest` fails otherwise).
- Classic doesn't change, except for code moved out so both can share it.

## Step 1: fixes (M)

"Seen" was seen in the emulator. "Read" comes from the code only, so reproduce it before fixing it.

1. **Next and swipes skip the player's rules** (read, then reproduced in the emulator). Native's Next button, the mini-player's Next and the cover swipe
   call `seekToNextMediaItem()` / `seekToPreviousMediaItem()`. `SlopPlayer.handleSeek` sends only `seekToNext()` and
   `seekToPrevious()` through `playHop`, so Native looks like it ignores Minimum Stars, Skip Rated Tracks, Skip Length
   and Prevent Track Skipping. `docs/DIFFERENCES.md` says Next follows the filter.
   - Buttons: `seekToNext()` and `seekToPrevious()`, as Classic's.
   - Swipes: the same, but in Rating Mode `Rater.next` / `Rater.previous`, as Classic's Rater layout does.
   - Put this in one helper, `NativeSkip`, used by the buttons, the cover and the mini-player.
2. **Sheets don't scroll** (track menu seen, others read). In landscape the track menu ends at Show in Folder. Make the
   rows scroll in `TrackMenuSheet`, `GroupMenuSheet` and `SleepSheet`, through one shared `MenuSheet`.
3. **Landscape Now Playing cuts off the bottom buttons** (seen, 411dp high). In the compact layout, put the format line
   and the stars on one line and tighten the spacing. Keep the scrolling for Rating Mode and large text.
4. **Lists lose their place** (read). `TabContent` replaces a list with the page opened from it, and nothing saves its
   scroll position. Wrap tabs and pages in a `SaveableStateHolder` keyed by tab, depth and page, and drop a page's
   state when it's popped. Library keeps one position per chip.
5. **Large text** (seen at 1.5×). "Bookmark" is clipped: give the bottom buttons equal widths and drop the labels when
   they don't fit. Queue rows get a minimum height, not a fixed one; reordering must then measure rows instead of
   assuming 64dp.
6. **Card buttons are hard to read** (seen, with the emulator's wallpaper colours). `InfoCard` draws its button in
   `primary` on `primaryContainer`. Use `onPrimaryContainer`.
7. **Haptic Feedback does nothing** (read). Use Classic's `Haptics`: `press()` for long-presses and finished gestures,
   `tick()` for each step of a held seek, a reorder or a new letter in a scroller.
8. **Queue reordering.** Drag starts at once on the handle, and the list scrolls when a row is dragged to its edge.
   TalkBack gets Move Up and Move Down actions.
9. **Smaller TalkBack gaps.** The seek bar says the time, the stars say which one is set, and Sleep, Lyrics and Rate say
   when they're on.

**Done when:** a unit test covers the skip helper, and the emulator shows Minimum Stars respected by Next and by a
swipe, every sheet's last row reachable in landscape, and an album grid returning to its place.

## Step 2: gestures (L)

| # | Where | Gesture | Result | Switch |
|---|---|---|---|---|
| 1 | Now Playing cover | Swipe sideways | As now, but the cover follows the finger and springs back or leaves | Swipe Art (exists) |
| 2 | Now Playing header and cover | Swipe down | Closes, following the finger | none |
| 3 | Mini-player | Swipe up | Opens Now Playing | none |
| 4 | Mini-player | Swipe sideways | Next or previous track | Swipe Art |
| 5 | Previous, Next | Hold | Rewinds or fast-forwards until released | none |
| 6 | Repeat, Shuffle | Hold | A menu: Repeat's five modes, or the kinds of shuffle below | none |
| 7 | Artist, title | Tap | Opens the artist, or the album | none |
| 8 | Song rows | Swipe right, swipe left | Play Next, Add to Queue, with Undo | Swipe Songs (new, on) |
| 9 | Long lists | Drag the right edge | Fast scroller with a big letter | none |
| 10 | Album grid | Pinch | Small, medium or large covers | Album Covers (new) |

Built 2026-12-22 (`NativeGestures.kt`, `NativeFastScroller.kt`, `ui/HoldSeek.kt`). Different from the plan: a
swipe's speed is its average over the last tenth of a second, because Compose's estimate pointed the wrong way on the
first swipe after a cold start; the letter shows "#" for digits and signs, which sort first; Large covers are read at a
higher resolution. "Swipe Songs" is called Swipe Songs to Queue, and "Album Covers" Album Cover Size.

How:

- **One gesture handler for the cover and the mini-player (1-4).** Decide the direction once, after the touch slop, and
  keep it until release. The decision is a pure function of distance, speed and settings, so it can be unit-tested.
  - Only the current cover moves. A peek of the next one stays under "Not planned" in the ROADMAP.
  - While lyrics show, only the header closes Now Playing, since the lyrics scroll.
- **Now Playing slides (2, 3).** It becomes a layer whose position is 0 to 1, driven by the finger or an animation,
  and Back animates it too. With the system's animations off it appears at once.
- **Hold to seek (5).** Take `seekHold` and `seekRelease` out of `ui/NowPlaying.kt` into a shared class, so both
  interfaces use Rockbox's FF/RW Min Step and Seek Acceleration. The seek bar shows the target.
- **Row swipes (8).** Songs only, in Library, Search, Files and smart playlists; not folders or albums. A coloured
  background and icon show what will happen. The queue's swipe to remove gets the same background, and its rows get
  small covers.
  - Undo takes out exactly the entries that were added, found again by position and ID in case the queue has changed.
    If the queue was empty, there is no Undo.
  - Sheets are windows of their own, so the queue keeps its own Undo bar; other screens share one in `NativeApp`.
  - TalkBack: Play Next and Add to Queue as custom actions on the row.
- **Fast scroller (9).** For Albums, Artists, Songs, Genres and Composers, once a list is a few screens long. The letter
  uses the same key as the sort order ("The" is ignored). Share the letter logic with `ui/RockList.kt`.
- **Pinch (10)** changes a stored setting, `folkbox native grid size`, which is also in Appearance.

### Kinds of shuffle (M)

Built 2026-12-22 (`ShuffleBy.kt`), with both menus of row 6. The user's idea. A setting, `folkbox shuffle by`, says what Shuffle mixes. Holding Shuffle picks one and
turns Shuffle on; a tap still turns it on and off.

| Kind | What it does |
|---|---|
| Songs (default) | As now: Rockbox's shuffle |
| Albums | Albums in a random order, each played in disc and track order |
| Artists | Artists in a random order, each one's albums in year order and played through |
| Songs, Artists Spread Out | Random songs, but the same artist doesn't come up twice in a row when that can be avoided |

- It belongs in the player (`PlaylistRules.shuffledOrder`), so Repeat: Shuffle, Reshuffle and Classic follow it too.
  Rockbox has only the first kind, so it goes in `docs/DIFFERENCES.md`, and Rockbox ignores the setting.
- Turning Shuffle on mid-album with Albums or Artists keeps that album (or artist) first, with the song in its
  usual place in it, then mixes.
- Songs are grouped by album artist and album from the database. A song that isn't in it counts by its folder.
- Shuffle buttons then start with a random album or artist, not a random song.
- Rating filters still pass over songs inside an album.
- Left out: favouring high ratings or songs not heard lately. Smart playlists already choose by those.

Changes from the brainstorm: holding Sleep is dropped, because a tap already opens its choices. Swiping between tabs and edge volume stay out: the first conflicts with row
swipes, the second is easy to set off by accident.

**Done when:** each row of the table works in portrait and landscape, with TalkBack's equivalent, and with its switch
off. Check by hand that row swipes don't get in the way of scrolling or Android's back gesture. The emulator can't show
haptics, so the user tries those on the phone.

## Step 3: Customize (L)

### Storage

Three ordered lists, kept as text like Rockbox's `root menu order`:

- `folkbox native now playing buttons`
- `folkbox native home sections`
- `folkbox native library lists`

A hidden item keeps its place with a minus sign: `queue, sound, sleep, -lyrics, rate, bookmark`. Unknown names are
ignored, and items the text doesn't name are added at the end as visible. So a button added in a later version appears
for everyone, and old files still load. An empty value means the default.

This needs a new `FolkboxSettings.Extra` type, `Order`, stored as text, plus one pure parser with unit tests.

Ordinary settings:

| Setting | Values (default first) |
|---|---|
| Now Playing: Stars | on, off |
| Now Playing: Format Line | on, off |
| Now Playing: Playing From | on, off |
| Start Tab | Home, Library, Files, Search |
| List Rows | Normal, Compact |
| Open Now Playing When a Song Starts | on, off |

### Screens

- **One Customize page**, with a tab each for Now Playing, Home and Library: a handle to drag, a switch to show or
  hide, and Reset. TalkBack gets Move Up and Move Down. It uses the reordering from step 1.
- **Ways in:** Settings › Appearance › Customize, or hold a Now Playing button, a Home heading or a Library chip.
- The six ordinary settings are plain rows in Appearance.

### What can't be hidden

- **Now Playing:** cover, title, artist, seek bar, play controls, close and ⋮. Hidden buttons move into ⋮, so a running
  sleep timer, say, can always be reached. Rating Mode shows its keys even with Stars off.
- **Home:** the welcome card when no folder is chosen. With every section hidden, Home shows a Customize button.
- **Library:** at least one list. `NativeNav.libraryChip` is an index today and must become a name first. If the open
  list is hidden, the first visible one opens.
- **Tabs:** all four stay. Settings is only on Home's bar on phones, so Library, Files and Search get the gear too.
- **Start Tab and Back:** Back goes to the start tab, then leaves the app.

**Done when:** the parser's tests pass (unknown, missing, repeated and all-hidden items), the choices survive a restart
and a backup and restore, and the default screens match 1.13's apart from steps 1 and 2.

## With each step

- `docs/DIFFERENCES.md`: update Native's Now Playing, Queue, Song rows and gestures entries in the same change.
- The manual, and `scripts/manual_menu_tree.py` when settings change.
- Strings in every language (`scripts/strings_parity.py --strict` stops a release without them).
- `scripts/check.sh`, then the `verify` skill in portrait, landscape and at 1.5× text. The emulator is shared between
  sessions, so check that it's free first. Never test on the phone without asking.

## Later

- Now Playing growing out of the mini-player's cover, beyond the slide in step 2.
- Native versions of screens that still look like Classic: Playlists first, then Track Info and Shortcuts.
- Choosing what each gesture does, rather than only on or off.
- A player pane beside the list on tablets.
