# Folkbox: helping people choose a Rockbox theme

Status: T1, T2 and T3 done 2026-12-14 (as built, below); T4 and T5 not started. Goes with `docs/theme-fit-plan.md` (F1 Fill scaling, F2 sizes and Own Theme in Landscape)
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
- **Landscape, no wheel:** 480×272 or 400×240 by shape, but the site has no 480×272 player and only 4 themes at 400×240, so 320×240 (62%) in practice.
- **Landscape with the wheel:** 320×240, the iPod Video's size and the size most themes are made for.

On a 16:9 phone the wheel layouts change: the space left is nearly square, so 360×400 suits it better. The advice
depends on the phone's shape, which is why the app should give it (T2) and the manual should only give a summary (T1).

## Which players to look for

Checked on themes.rockbox.org's front page, 2026-12-14. The names are the site's; the counts are what it showed
for each player. Players with the same screen show about the same count, so the site pools themes by screen size.

| Size    | Players on the site                                                               | Themes |
|---------|-----------------------------------------------------------------------------------|--------|
| 320×240 | iPod Video, iPod Classic, AIGO EROS Q / K (747); Cowon D2 (712); iPod Nano 3rd Gen (478); iBasso DX50/DX90 (441) | 747 |
| 240×320 | Toshiba Gigabeat F/X, Toshiba Gigabeat S, SanDisk Sansa Fuze+, FiiO M3K, Samsung YP-R0, xDuoo X3ii | 83–84 |
| 360×640 | Hidizs AP80 PRO MAX                                                               | 12     |
| 480×800 | Hiby R1                                                                           | 12     |
| 360×400 | Shanling Q1                                                                       | 6      |
| 240×240 | Anbernic RG Nano                                                                  | 6      |
| 240×400 | Samsung YP-R1, Sony NWZ-A860, Creative Zen X-Fi2                                  | 4      |
| 400×240 | Onda VX747, Onda VX777                                                            | 4      |
| 480×720 | Hiby R3 Pro II                                                                    | 1      |
| 480×272 | none (Onda VX767 isn't listed)                                                    | –      |
| 320×480 | none (Surfans F28 isn't listed)                                                   | –      |

The lower counts for some 320×240 players are probably themes that need controls the player lacks, filtered out
by the site. The site can also search by "Lcd size" (front page, bottom). So in practice: 320×240 and 240×320 have
plenty; everything bigger has a dozen or fewer. Full-screen layouts on a tall phone are the thin case. Bundling
cabbiev2 at 360×640 and 480×800 (T3) matters more for that reason.

### Every theme on the site

`docs/theme-site-2026-12-14.tsv` lists all 1,734 themes on the site as of 2026-12-14, one per line: name, LCD size,
votes, downloads, date submitted, submitter, download size, description. It was parsed from a dump of the site's
pages. The site gave a vote count but no average score. By LCD size: 320×240 775, 176×220 180, 220×176 167,
128×64 129, 160×128 108, 96×96 94, 240×320 90, 176×132 75; 480×800 12, 360×640 12, 240×400 10, 360×400 6,
240×240 6, 480×720 1.

- The big portrait sizes are new and growing: all 12 at 360×640 are from Sep–Oct 2026 and all 12 at 480×800 are
  from Dec 2025 onward. The 240×400 ones are from 2009–2011, apart from one.
- Most downloaded at 320×240: iClassic (120k), iVideo (87k), iClassic Square, retroTape, Rockflow, iPod reFresh
  Four, Terminal, Pen&Paper_Plus. Most votes: bunnyPod (814, from 2026), iVideo (665), xhibition, Walkman Sports,
  iClassic, redux.
- Most downloaded at 240×320, about 10k each: Rayboradio_ypr0, CabbieBB, SpartanBlack, gigaWidgets, arboxWidgets,
  retroTape, Pen&Paper. Most votes: Medieval (49) and Rayboradio_ypr0 (47).
- Most downloaded at 480×800: ROneBitMono (1,054), ONI-AA (930), Snappy Touch (506), Cupertino, Ulmiz, NeoTokyo.
  Most of these are already in the `temp-themes/` test themes.

## T1. Manual: fix the advice and add the four-layout guide (done)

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

## T2. In the app: Theme Sizes for This Screen (done; now Theme Sizes to Download)

As built: a row near the end of Browse Theme Files (`SettingsTree.kt` `Page.Themes`, shown once `ThemeArea` is
measured) opens `Page.ThemeSizes`: a line saying the theme site lists themes by player, then every size worth
looking for, best first, each with its scale and cover (`fitLabel`) and its players. It's the space as it is now
(orientation, wheel), and updates when that changes.

- The sizes and players are `skin/RockboxScreens.kt`, which `SkinLoader` also rounds a skin's size up with (what
  was `SkinLoader.SIZES`, plus 480×720).
- Ranking (`RockboxScreens.forScreen`): sizes a colour player has, 240 pixels or more each way, by cover to the
  whole percent, then the bigger LCD first. The plan's "within 5 points, the bigger first" was dropped: it either
  put tiny sizes (128×160 at 94%) near the top or let 480×800 beat 360×640 by a hair. Below 240 pixels a theme is
  scaled 5× or more and looks blocky on a phone.
- On a 16:9 phone with the wheel, 240×240 (Anbernic RG Nano) comes first, as the space is nearly square.
- After checking the site: sizes it has no player for (480×272, 320×480) are left out, the players are named as
  the site names them, and each line shows the site's theme count (December 2026), since 12 themes against 747
  matters when choosing.
- Three strings, in every language. Tested by `RockboxScreensTest`.

## T3. Bundle more of cabbiev2's sizes (done)

As built: `scripts/bundle_cabbiev2.sh` now bundles 240×400, 360×400, 360×640 and 480×800 as well (nine sizes);
F2 picks among them. `scripts/debrand_cabbiev2.py` has their logo boxes; 360×640 and 480×800 get the logo taken
out with no wordmark, as their skins draw buttons over its place. The unpacked assets went from 4.6 MB to 12 MB
(about 2.3 MB zipped). 480×720 and 800×480 were left out: no phone layout they suit better, and about 4 MB each.

## T4 (later, gated). Native rebuilds of popular themes

What we did for Cabbie: a Compose layout drawn at the phone's real resolution. It is about 1,200 lines (`NowPlaying.kt` +
`NowPlayingLayouts.kt`) plus upkeep, and each new layout feature has to work in every native theme.

Do one only when all three of these hold:

1. **Licence:** the theme's licence allows a derivative, or the author agrees. Check each package; where it states no licence,
   the author must be asked. Credit them in the app and in `docs/DIFFERENCES.md`.
2. **Demand:** download counts on the site (checked by hand), and whether people ask for it, show it's wanted.
3. **Need:** T2 and T3 don't already make it look good. Fill scaling is close to sharp at 3× and above, so a
   rebuild mostly helps large themes (480×800) that end up below 2×.

The first candidate would be a large-screen theme, whose scale suffers most. From the site data, that means
ROneBitMono, ONI-AA or Snappy Touch at 480×800. For the most popular themes overall, it means iVideo, iClassic or
bunnyPod at 320×240. Several of the old favourites are by one author (Humberto Santana: iClassic, iVideo,
retroTape, Pen&Paper), so one permission could cover a few of them. This plan doesn't choose one.

## T5 (later). A queue beside the theme

An idea from a theme made for a FiiO on Rockbox: the theme in the top half of the screen and, below it, the queue:
the two tracks before, the one playing and the next seven. Like the click wheel, an optional thing that takes
part of the screen and leaves the theme the rest, so it fits `WheelFrame`'s pattern (and a theme's size choice,
via `ThemeArea`, follows for free). Open questions: does it replace the wheel or stack with it; tap a line to
jump to it; what it shows in landscape. Not designed yet.

Related, done 2026-12-14: themes' own `%Vp` playlist viewers now draw (Terminal, retroTape_G, BigInfoAA), with
the tracks' tags read as they're shown (`Playback.peek` in `NowPlaying.kt`). A native queue could share that.

## Order

T1, T2 and T3 are done. Decide on T4 only after T2 and T3 have been used on the phone; T5 is separate.

## Not planned

- **Downloading from themes.rockbox.org inside the app:** the site refuses scripts (`skin-plan.md`).
- **Stretching the LCD:** ruled out in `theme-fit-plan.md`.
- **Previewing a .zip before installing:** installing and deleting with a long press is already cheap. Reconsider
  if T2 shows people install many themes to try them.
