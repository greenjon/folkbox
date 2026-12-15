# Folkbox: fitting themes to the screen

Status: F1 done 2026-12-12 (`ui/LcdScale.kt`), approved on the phone; Fill stays the default. F2 done (`ui/ThemeSizes.kt`): sizes of one theme, the fit in the picker, Own Theme in Landscape. Goes with `docs/skin-plan.md` ("Screen size: no fixed target").

## Problem

A theme is drawn on a virtual LCD at its own size and scaled up by the largest whole number that fits the screen
area. That keeps the pixels exact, but a lot of the screen can go unused. On a 1080×2340 phone (app area, wheel
sizes as in `WheelFrame`), the share of the area a theme covers is:

| Theme LCD | Portrait | Portrait + wheel | Landscape | Landscape + wheel |
|-----------|----------|------------------|-----------|-------------------|
| 320×240   | 3× 27%   | 3× 45%           | 4× 49%    | 4× 83%            |
| 240×320   | 4× 49%   | 4× 80%           | 3× 27%    | 3× 47%            |
| 360×400   | 3× 51%   | 3× 84%           | 2× 23%    | 2× 39%            |
| 480×800   | 2× 61%   | **1× 25%**       | 1× 15%    | 1× 26%            |

The same table with the scale allowed to be fractional ("Fill" below):

| Theme LCD | Portrait   | Portrait + wheel | Landscape  | Landscape + wheel |
|-----------|------------|------------------|------------|-------------------|
| 320×240   | 3.38× 35%  | 3.38× 57%        | 4.50× 62%  | 4.30× 96%         |
| 240×320   | 4.50× 62%  | 4.47× 99%        | 3.38× 35%  | 3.38× 59%         |
| 360×400   | 3.00× 51%  | 3.00× 84%        | 2.70× 42%  | 2.70× 71%         |
| 480×800   | 2.25× 77%  | **1.79× 79%**    | 1.35× 28%  | 1.35× 47%         |

There are two separate losses:

- **Rounding down.** This is worst for large themes at low scales: a 480×800 theme drops from 1.79× to 1×.
  Fractional scaling fixes it.
- **Wrong shape.** A landscape theme in a portrait area stays below about 60% at any scale. Only a theme of the
  right shape fixes this.

## Ruled out: stretching the virtual LCD

The idea was to keep the whole-number scale and grow the LCD to fill the area, so that viewports anchored to the
right or bottom edge, `-` fills and percentages would spread into the extra space. Our parser already sizes
viewports against the LCD exactly as Rockbox's `skin_parser.c` does (negative x/y from the far edge, `-` and
negative widths to the edge, `%` of the LCD).

The theme corpus says no. In the 33 surveyed packages (55 `.wps`/`.sbs` files), viewports use:

| Viewport coordinates | Count |
|----------------------|-------|
| Absolute             | 4,081 |
| `-` fill widths      | 82    |
| Negative widths      | 17    |
| Negative x/y         | 34    |
| Percentages          | 0     |

Only Interpod, lebellium, iPod-reFresh-three and Ulmiz adapt at all. Backdrops and `%x` images are fixed bitmaps.
For almost every theme, a bigger LCD would just move the empty space to the right and bottom edges, outside the
backdrop. Centring is better.

The corpus sizes are 320×240 (13 themes), 240×320 (8), 480×800 (4), 360×400 (3) and 480×720 (1).

## F1. Fill scaling

A Theme Settings choice, **Theme Scaling**:

- **Pixel Perfect**: today's behaviour, scaled by a whole number.
- **Fill**: scaled by the largest factor that fits, fractional.

Fill uses "sharp bilinear" scaling:

1. Scale the LCD up by nearest neighbour to `m = ceil(f)`.
2. Filter it down to `f` bilinearly.

Only about one screen pixel at each LCD-pixel edge is blended, so at 3× and up on a 400 dpi phone the result should
be hard to tell from exact pixels. Plain bilinear scaling would blur each edge across a whole LCD pixel. When the
area is smaller than the theme (`f < 1`), `m` is 1, so the step is a plain smooth downscale. That is better than
today's nearest-neighbour downscale, which drops whole rows of pixels.

When `f` is within about 4% of a whole number, use the whole number: the fill is nearly the same and the pixels
stay exact.

### Where it goes

The scale has one owner, and there are three draw sites:

- **`fit()`** (`ui/SkinWps.kt`) already returns a `Float` scale and the offset. It takes the mode and returns `f`
  instead of `floor(f)`. `ThemeFrame`, the touch mapping and `ThemeLists.scale` all read their scale from it, so
  the UI viewport placement, `%T` hits and the list DPI (`lcdDpi`) follow without changes.
- **One draw helper** replaces the three `drawImage(…, FilterQuality.None)` calls: `SkinView` (the WPS and the
  status bar), `themedLine` and `themedItem` (`ui/Lists.kt`). For a fractional scale it does the integer pre-scale
  on the pixel array the renderer already returns, then draws with `FilterQuality.Low`. For a whole-number scale it
  keeps `FilterQuality.None`. The cost is one `w·m × h·m` buffer per redraw: 1.5 M pixels for 480×800 at 2×. The
  WPS redraws only on a state change or a scroll tick. If this shows up on a profile, an AGSL shader (API 33+, with
  the CPU path below that, since minSdk is 28) does the same in one GPU pass.

### Risk: list rows

List rows are separate Compose rows, each `h·k` tall. With a fractional `k`, row heights round to whole screen
pixels, so after N rows a list can be up to about N/2 pixels off the LCD grid of the status bar behind it.
Selector bars and separators may then not line up with a backdrop that draws its own list lines.

Check this on cabbiev2 and on a theme with a drawn list background (AF_Metal, iClassic). If it shows, round `k` so
that `lineHeight·k` is a whole number of pixels in Fill mode. That costs at most a pixel or two of fill.

### Proof

- A JVM test for `fit()` in both modes, including the snap to a whole number.
- A JVM test that the helper's pre-scale matches nearest neighbour exactly at integer `m`.
- Emulator screenshots of bundled cabbiev2 at 480×800 (portrait + wheel, 1× → 1.79×) and 320×240 (3.38×), in both
  modes.
- The judgement that matters is by eye on a real phone, which only you can make. Screenshots on the phone don't
  touch the library or the playlist.

### Docs

- DIFFERENCES.md: Fill scaling (Rockbox draws 1:1 on its own LCD).
- The manual's theme section: the setting.

## F2. A theme size per orientation

- **Same theme, several sizes.** Treat installed `.cfg` files whose names differ only in the
  `.WIDTHxHEIGHTxDEPTH` part (cabbiev2 ships five) as one theme. For the current area, use the size that covers
  the most of it in the current scaling mode. This works immediately for the bundled cabbiev2, which is where most
  people start.
- **Different themes per orientation, optional.** A "Landscape Theme" choice, default "Same as Portrait".
  Orientation changes all the time and the wheel setting rarely does, so we use two slots, not four. The
  same-theme rule above already handles the wheel's change of shape within an orientation.
- **The picker shows the fit.** Each theme in Browse Theme Files gets a line like "3× · fills 84%" or "Fill 1.79× ·
  79%", for the current area. People can find a theme that suits their phone without trying each one.
- **Each slot keeps its own theme settings** (decided 2026-12-12): a snapshot of the `THEME_SETTINGS` group per
  slot, not a reload of the slot's `.cfg` on rotation, so colour or font changes made after loading a theme
  survive. Design the storage when F1 is done.

## Later, maybe: the wheel gives way

Settled for portrait in `docs/panels-plan.md` (2026-12-14): the theme takes the width at its own shape and the
panel the rest. Phase 2 there (2026-12-15) does the same in landscape with the height.

In landscape with the wheel, a fill-scaled theme could take a little more width if the wheel shrank toward a
minimum (320×240: 96% → 100%, wheel 918 → 854 px). In portrait the wheel is limited by the screen width, so it can't
take the space a short theme leaves. The payoff is small, so this waits until F1 and F2 are in use.

## Decided

- **Fill is the default** (2026-12-12), because people expect edge to edge. Pixel Perfect stays as an option.
  Most current phones are 400 dpi or more. If Fill looks bad on the on-device check, revisit this.
- **Own Theme in Landscape** (2026-12-12, built): the "Landscape Theme" choice became an On/Off setting.
  With it on, whatever theme or colours you choose while in landscape is landscape's; there's no
  separate picker. The slots are Rockbox's theme group (what Save Theme Settings writes), stored as
  `theme-portrait.cfg` and `theme-landscape.cfg` in the app's files. The slot swap runs before the size
  pick in one effect, so a turn never stores the wrong size in a slot.
