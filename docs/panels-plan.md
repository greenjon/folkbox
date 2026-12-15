# Folkbox panels

Status: Phase 1 built 2026-12-14 (`ui/Panels.kt`), file references as of 1.8.0. Phase 2 agreed and
built 2026-12-15, file references as of 1.9.0.

## Goal

The space the click wheel takes (below the screen in portrait, beside it in landscape) becomes a **panel** slot.
The user ticks which panels they want and switches between them on the While Playing Screen. Panels sit beside
Rockbox themes: the theme keeps the screen, Folkbox owns the panel. ("Widget" is kept for the Android home screen.)

## Decided

- Theme Settings › Folkbox › **Panels**: any number ticked; none means no panel.
- First two panels: **Click Wheel** and **Playlist**.
- Switching is on the While Playing Screen only. Every other screen shows the wheel if it's ticked, otherwise no
  panel. There is never a playlist under the menus.
- A thin strip with one dot per panel, when two or more are ticked: tap or swipe it to switch.
- All panels get the same size.
- **In portrait, the theme sizes the panel** (agreed 2026-12-14): the theme takes the screen's width at its own
  shape, and the panel gets the rest. So the theme and size you pick set the panel to theme ratio. There's no
  separate ratio setting or drag handle.
- Landscape keeps today's split; a mockup showed almost no difference. (Phase 2 changes this: it's true of
  320x240, not of 240x320.)
- **Defaults guide, nothing is restricted** (agreed 2026-12-15): themes of any size work. Folkbox picks a size
  that leaves a good panel, and the user can override it.
- Combinations are fixed panels of their own, not a layout editor.

## Phase 1: the slot, the Playlist panel, switching

### 1. Settings

- `folkbox click wheel` keeps its name and now means "the Click Wheel panel is ticked", so nothing to migrate.
- New `folkbox panel playlist` (Bool, off).
- Panels submenu: Click Wheel, Playlist, Panel Side in Landscape (the `folkbox wheel side` key, retitled), Wheel
  Sensitivity. `addMenu` slices `FolkboxSettings.ALL` by index, so reorder with care (`RockboxSettings.kt:678-732`);
  add the key to the supported list (`RockboxSettings.kt:608`); strings in every language.
- The panel last shown is remembered in app preferences. It is state, not a setting.

### 2. The slot

`WheelFrame` (`ui/WheelHost.kt:216`) becomes the panel frame, in a new `ui/Panels.kt`:

- A pure function picks what to show from: ticked panels, the remembered one, whether the top screen is Now
  Playing, TalkBack (no wheel), landscape with side None (no panel). Unit-test it.
- Sizes, with a theme on. `today` is the current wheel size, `strip` is zero with one panel ticked.
  - Portrait: theme height is `min(w * lh / lw, h - strip - minSlot)`, where `lw` x `lh` is the theme's LCD.
    The slot gets the rest. `minSlot` is `min(today, 290dp)` plus the 16dp padding: below 290dp the Q and C keys
    drop under 48dp.
  - Landscape: `min(h*0.85, w*0.42)`, as now.
  - The wheel is `today`, or smaller when the slot is, and centred in the slot. The Playlist fills the slot.
- Without a theme, the slot is today's size.
- The theme sits at the top, with no letterbox above it.
- The frame takes the LCD size from the loaded theme. It must not be a value written while drawing, which
  would lay out one frame late.
- Menus use the same theme box and keep the strip's space, without dots, so the screen doesn't resize between
  Now Playing and menus. With only Playlist ticked, menus have no panel and get the whole space, as now.
- Strip: between screen and panel in portrait, under the panel in landscape. Each dot is a labelled, selectable
  item for TalkBack.
- `WheelHost.on` means **the wheel is showing now**, not "ticked". With the Playlist panel up, the While Playing
  Screen must get its own previous and next buttons back (`ui/NowPlaying.kt:492`), and no list cursor is drawn.

### 3. Which size of a theme

`ThemeArea` becomes the largest box the theme can have: the screen less `minSlot` and the strip. It doesn't
depend on the theme in use, so picking a size can't feed back into itself. The frame sets it, not `App.kt:214`,
so it's the same on menus and Now Playing.

A theme installed in several sizes is one row in Browse Theme Files, and Folkbox picks the size
(`ui/SettingsTree.kt:504-560`), so today there is no way to choose one. With a panel in portrait:

- The size is the one the user chose, remembered in app preferences for that family.
- With no choice made, it's 320x240 if the family has it, else the size that covers most of `ThemeArea`.
- Long press on the family's row offers **Size**: each size with its fit, plus Automatic to forget the choice.
  Bundled themes get this too (they have no long press now). Label it for TalkBack.
- `FollowThemeSize`, the family row and Theme Sizes all use this one rule.

Landscape and no panel keep the best fit, and turning back to portrait returns to the choice.

On upgrade, a family with several sizes moves to 320x240 in portrait; cabbiev2 gets much smaller than the
240x320 it uses now. Say so in What's New, with where to change it.

### 4. Playlist panel

Split `PlaylistScreen` (`ui/Menus.kt:80-238`) into the list (rows, swipe to remove with Undo, `≡` drag) and the
full screen around it (title bar, Back, track menu, Save). Both use the list. In the panel:

- Tap plays the track and stays.
- Long press opens the full viewer on that track's menu; Move and Save work there as now.
- No title bar. Folkbox colours, like the wheel, not the theme's list font.
- When the track changes, scroll to it if the previous one was in view; if the user has scrolled away, leave it.
- The list rebuilds on the player's timeline changes, not only on its own edits. This also fixes the full viewer
  going stale.

### 5. With the change

- `docs/DIFFERENCES.md` (panels are a Folkbox addition), manual `03-interface.md` and `07-settings.md`,
  regenerate `menu-tree.md`. Note in `docs/theme-fit-plan.md` that "the wheel gives way" is settled here.

### Proof

- Unit tests for the panel choice, the two heights and which size is used.
- On the phone, portrait and landscape, with and without a theme: each tick combination; switching; a 320x240
  and a 240x320 theme; choosing a size and turning the phone and back; no theme
  re-pick when entering a menu; TalkBack.
- The phone holds the real library and playlist: back them up before testing remove or move, and restore.

## Phase 2: landscape too, and two panel sizes

### Two sizes to design for

320x240 and 240x320 swap roles when the phone turns. On a 1080x2340 screen, before system bars and the strip:

| Theme | Portrait panel | Landscape panel |
|---|---|---|
| 320x240 | 1080 x 1530, **large** | about 960 x 1080, **small** |
| 240x320 | 1080 x 900, **small** | 1530 x 1080, **large** |

Every panel gets a design for large and for small. At any other size (other themes, tablets, foldables, split
screen) it must work, but needn't look its best.

A panel is large when it gets at least half of the screen's long side. One pure function decides this, for the
panels and the labels below.

### 1. The landscape split

- The theme takes the full height at its own shape, and the panel gets the rest of the width. The smallest slot is
  today's, `sideWheel + pad` (`ui/Panels.kt:169`).
- So 320x240 looks the same as now, and `ThemeArea` doesn't change. Only narrower themes give the panel more.
- The wheel keeps today's size, centred in the slot. The Playlist fills the slot.
- `portraitSplit` becomes one split for both orientations. Without a theme, nothing changes.
- The theme sits against the edge away from the panel, with no gap between them.

### 2. Choosing a size in landscape

Today the size the user picks for a theme counts only in portrait; landscape always takes the best fit
(`pickSize`, `ui/LcdScale.kt:112`). Without this step, nobody could pick cabbiev2's 240x320 in landscape.

- `ThemeSizeChoice` keeps one choice per orientation. The existing keys stay as portrait's, so nothing migrates.
- `ThemeArea.panel` is true in landscape too when there's a panel, so both orientations use the same rule: the
  user's choice, else 320x240, else the best fit.
- The Size page sets the choice for the way the phone is held, and its title says which.
- No panel: best fit, as now.

The landscape default stays 320x240. Look at 240x320 again once both have been tried on the phone.

### 3. Labels

With a panel, Browse Theme Files and the Size page add "large panel" or "small panel" to the fit, for the way the
phone is held. Check that the longest translation still fits on a row. Theme Sizes lists sizes to look for, so it
gets the label too. In Browse Theme Files the fit goes on a second line: beside the name it covered the name on a
240-wide theme.

### 3a. Finding Size (added 2026-12-15, after the phone trial)

Size was behind a long press, while Theme Sizes for This Screen, a guide that can't be tapped, looked like the
picker. So with a panel, tapping the theme in use opens its Size page when it has several sizes and its colours and
font are unchanged; otherwise the tap loads it again. The guide is now called Theme Sizes to Download.

### 4. With the change

`docs/DIFFERENCES.md` (Panels, and how the theme is placed), the manual's interface and settings chapters, strings
in every language, and the landscape note in `docs/theme-fit-plan.md`.

### Proof

- Unit tests: the split in landscape (320x240 as now, 240x320 larger, a very wide theme held to the smallest slot),
  large or small, and the size choice per orientation.
- On the phone: both sizes in both orientations, with each panel; Panel Side left and right; a size chosen in each
  orientation, then turning back and forth; Own Theme in Landscape on and off.

## Later, not planned in detail

- **Big buttons:** transport, shuffle, repeat, rating stars.
- **Playlist + buttons:** one fixed panel.
- **Level meters:** `Engine.peaks()` resets on each read, so the theme's meter and a panel meter need one shared
  reader first.
- Switching from a wheel corner key or a swipe up on the art, if the strip proves not enough.
