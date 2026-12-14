# Folkbox: helping people choose a Rockbox theme

Status: plan, 2026-12-13. Goes with `docs/theme-fit-plan.md` (F1 Fill scaling, F2 sizes and Own Theme in Landscape)
and `docs/skin-plan.md`.

## Problem

themes.rockbox.org lists themes by player. To find a theme that fills the phone, a user has to know which Rockbox
player has the right screen shape for the layout they use. There are four layouts: portrait or landscape, each
with or without the click wheel. Nothing in Folkbox tells them this, and the manual's advice is wrong. It says to
choose wide themes (320×240, 400x240, 480x272) to go above the wheel in portrait. On a tall phone, the space above
the wheel is taller than it is wide.

## The numbers

These are Fill scaling figures from `ui/LcdScale.kt` `fit()`. The space comes from `WheelFrame` (the wheel's diameter
plus 16 dp) and ignores the system bars. Each cell gives the four best Rockbox screen sizes. The colour players
with each size are listed in the next section.

| Phone       | Portrait                 | Portrait + wheel          | Landscape                 | Landscape + wheel         |
|-------------|--------------------------|---------------------------|---------------------------|---------------------------|
| 1080×2340 (19.5:9) | 360×640 82%, 480×800 77%, 240×400 77%, 480×720 69% | **240×320 100%**, 176×220 90%, 320×480 89%, 480×720 89% | 480×272 81%, 400×240 77%, 320×240 62% | **320×240 96%**, 220×176 94%, 400×240 77% |
| 1080×2400 (20:9)   | 360×640 80%, 480×800 75%, 240×400 75% | 240×320 96%, 176×220 86%, 320×480 86% | 480×272 79%, 400×240 75%, 320×240 60% | 320×240 100%, 220×176 90%, 400×240 80% |
| 1080×1920 (16:9)   | 360×640 100%, 480×800 94%, 240×400 94% | **360×400 89%**, 220×176 81%, 176×220 79% | 480×272 99%, 400×240 94% | 360×400 91%, 176×220 81%, 220×176 79% |

In short, on today's tall phones:

- **Portrait, no wheel:** a tall, narrow screen, so 360×640 or 480×800. No Rockbox size fills more than about 80%.
- **Portrait with the wheel:** 240×320, the most common size there is. It fills the space almost exactly.
- **Landscape, no wheel:** 480×272 or 400×240.
- **Landscape with the wheel:** 320×240, the iPod Video's size and the size most themes are made for.

On a 16:9 phone the wheel layouts change: the space left is nearly square, so 360×400 suits it better. The advice
depends on the phone's shape, which is why the app should give it (T2) and the manual should only give a summary (T1).

## Which players to look for

Colour targets (16 bits or more) by screen size, from `third_party/rockbox/firmware/export/config/*.h`
(`MODEL_NAME`, `LCD_WIDTH`, `LCD_HEIGHT`). Only the sizes that matter on a phone are listed:

| Size    | Players                                                                                   |
|---------|-------------------------------------------------------------------------------------------|
| 240×320 | Toshiba Gigabeat F/S, Sansa Fuze+, FiiO M3K, iPod Nano 4G, Samsung YP-R0, xDuoo X3ii/X20, Sony NWZ-E3xx/E4xx/A10 |
| 320×240 | iPod Video, iPod Classic/6G, iPod Nano 3G, Cowon D2, iBasso DX50/DX90, AIGO Eros Q, Creative Zen |
| 220×176 | iPod Color/Photo, iriver H300, Sansa Fuze/Fuze v2                                          |
| 176×220 | Sansa e200, Creative Zen X-Fi3                                                             |
| 240×400 | Samsung YP-R1, Sony NWZ-A860, Creative Zen X-Fi2                                           |
| 400×240 | Onda VX747+/VX777, Samsung YP-CP3                                                          |
| 480×272 | Onda VX767 (and PSP)                                                                       |
| 320×480 | Surfans F28                                                                                |
| 360×400 | Shanling Q1                                                                                |
| 360×640 | Hidizs AP80 Pro Max                                                                        |
| 480×720 | HiBy R3 Pro II                                                                             |
| 480×800 | HiBy R1                                                                                    |

How many themes each player has also matters. The 33-theme corpus in `temp-themes/` contains 13 themes at 320×240,
8 at 240×320 and 4 at 480×800. The newer players' sizes (360×640, 480×720) have very few themes. The guide should
say so, not just send people to an empty list. **Check by hand:** the counts per player on themes.rockbox.org, and
the names the site uses for each player. The site refuses scripts.

## T1. Manual: fix the advice and add the four-layout guide (docs only)

`docs/manual/04-while-playing-screen.md`, "Rockbox themes":

- Fix the **Bundled** bullet:
  - cabbiev2's sizes are one theme now (F2), and Folkbox picks the size itself.
  - Say this instead of listing sizes to pick.
- Replace "Choose a theme made for a screen like the phone's…" with a short **Choosing a theme to download**
  table. It has the four layouts, the best one or two sizes for each and two or three well-known players for
  each size, taken from the tables above.
- Add one line: the theme list shows how much of the screen each theme fills, so try one and compare.
- Add one line: with *Own Theme in Landscape* on, portrait and landscape can use different themes. A 240×320 theme
  for portrait with the wheel and a 320×240 one for landscape with the wheel is a good pair.

Proof: the manual builds (`scripts/manual_menu_tree.py` if the menu tree is touched), and the numbers match `fit()`.

## T2. In the app: "Sizes for this screen"

The theme list (`SettingsTree.kt` `Page.Themes`, ~L476) already measures the space (`ThemeArea.size`) and gives
each theme's fit. Add one row at the top of the list (or of the Install Theme Package screen):

> **Sizes for this screen:** 240×320 (fills 100%) · 320×480 (89%) · 176×220 (90%)
> tap: the players with each size

- **Sizes:** reuse `SkinLoader.SIZES` (`skin/Skin.kt:167`), which is already "LCD sizes Rockbox has targets for".
  Make it `internal` and give each size its players, from the table above, in one place.
  - Remove the sizes no colour player has, or leave them without players and don't show them.
- **Ranking:** `coverage()` from `LcdScale.kt`, with the current Theme Scaling.
  - When two sizes are within 5 points of each other, the larger LCD goes first: more detail and a smaller scale.
  - This keeps 128×160 (94% at 8×) below 240×320.
  - Show the top three.
- **Tapping** opens a plain list: size, fit, players. No links, since the site can't be reached from the app
  anyway. The text says to search themes.rockbox.org for one of these players.
- **Layouts:** it covers the layout in use now (orientation, wheel). The row says "for this layout", and turning
  the phone updates it, since `ThemeArea` is state.
  - Don't work out the other three layouts from a copy of `WheelFrame`'s sizes: two copies of the wheel layout would drift.
- **Strings:** translated like the other settings strings. TalkBack reads the row as text. (The wheel is hidden
  under TalkBack, so the sizes are right for that case without extra work.)
- **Tests:**
  - a unit test of the ranking on the three phone shapes above (matching this plan's table);
  - a test that each listed size is in `SIZES`.

## T3. Bundle the rest of cabbiev2's colour sizes

Rockbox's `wps/WPSLIST` builds cabbiev2 for 360×400, 360×640, 240×400, 480×800 and 800×480 too. We ship five sizes.
F2 already treats the sizes as one theme and picks the best fit, so adding files is enough:

- Full portrait on a 19.5:9 phone goes from 320×480 (69%) to 360×640 (82%).
- A 16:9 phone with the wheel goes from 76% to 360×400 (89%).

Copy each size's `.wps`, its folder and its backdrop into `app/src/main/assets/rockbox/` the way the existing five
were copied, and write a `.cfg` from WPSLIST's settings.

- **Check:** the fonts and iconsets they name are in the bundled font pack.
- **Check:** each new skin passes install's checkwps-style validation. The corpus survey test can cover it.
- **Size:** about 5 backdrops. Measure the APK change.
- **Upgrades:** the bundle stamp re-unpacks on upgrade, so existing installs get the new sizes.

## T4 (later, gated). Native rebuilds of popular themes

What we did for Cabbie: a Compose layout drawn at the phone's real resolution. It is about 1,200 lines (`NowPlaying.kt` +
`NowPlayingLayouts.kt`) plus upkeep, and each new layout feature has to work in every native theme.

Do one only when all three of these hold:

1. **Licence:** the theme's licence allows a derivative, or the author agrees. Check each package; where it states no licence,
   the author must be asked. Credit them in the app and in `docs/DIFFERENCES.md`.
2. **Demand:** download counts on the site (checked by hand), and whether people ask for it, show it's wanted.
3. **Need:** T2 and T3 don't already make it look good. Fill scaling is close to sharp at 3× and above, so a
   rebuild mostly helps large themes (480×800) that end up below 2×.

The first candidate would be a large-screen theme, whose scale suffers most. This plan doesn't choose one.

## Order

T1 and T3 are small and independent: do them first. Then T2. Decide on T4 only after T2 and T3 have been used on
the phone.

## Not planned

- **Downloading from themes.rockbox.org inside the app:** the site refuses scripts (`skin-plan.md`).
- **Stretching the LCD:** ruled out in `theme-fit-plan.md`.
- **Previewing a .zip before installing:** installing and deleting with a long press is already cheap. Reconsider
  if T2 shows people install many themes to try them.
