# Folkbox keypad control

Status: proposed 2026-12-18, nothing built. 32-bit phones are a separate question: `docs/32bit-plan.md`.

## Goal

Folkbox is fully usable with physical keys and no touchscreen: flip phones, players with buttons, and Bluetooth or USB
keyboards and remotes. The model phone is the Kyocera A202KC (3.4", 480x854, D-pad, OK, soft keys, number pad).

On its own this plan helps 64-bit devices only. The A202KC is 32-bit only (`armeabi-v7a`), so it can't install today's APK.

Rules:

- Keys become Rockbox buttons and go through the click wheel's code (`WheelHost.button()`, `Keymap`, `ListCursor`).
  No second navigation system, and no Compose focus for moving around (reasons in `docs/wheel-plan.md`, Approach).
- Touch, the click wheel, headset buttons and TalkBack behave as they do now.
- Differences from Rockbox go in `docs/DIFFERENCES.md` in the same change.

## What exists, and what's missing

The wheel already drives lists, menus, setting values, Now Playing, Quick Screen, Yes/No, Graphical EQ, Pitch, Colour
Picker, Bookmarks, Alarm Clock and the LRC player, with unit tests for the keymap. Missing:

- Nothing turns key events into buttons.
- `WheelHost.on` means both "the wheel is showing" and "the cursor drives the app". Keys need the second alone.
- Windows outside the main one: `Dialog` in `SettingsTree.kt` and the folder `Popup` in `Browser.kt` get their own key
  events, so a hook in the activity doesn't see them.
- `AskOverlay` (bookmark questions) and the "Initialize Now?" question are drawn in `MainActivity.kt` outside
  `SlopApp`, so they have no `WheelHost`. Keys would drive the screen hidden beneath them.
- Controls that aren't list lines, which the wheel can't reach either.

## Keys

| Key | Lists | Now Playing |
|---|---|---|
| Up / Down | move the cursor | volume |
| Left / Right | back / open | previous / next; held, seek |
| OK | select; held, context menu | play / pause; held, context menu |
| Back | back | back |
| Menu, left soft key | main menu; held, Quick Screen | same |
| Right soft key, `#` | context menu | context menu |
| `*` | Now Playing; held, stop | play / pause; held, stop |

Left alone: volume keys (Android's), and media and headset keys, which go to the media session so headset multi-press
keeps working.

Where a D-pad needs something other than the wheel's meaning:

- **OK on Now Playing plays / pauses.** Rockbox's Select goes back to browsing, but a phone with no Play key needs
  play / pause on its main button, and Back or Menu already leaves.
- **Yes/No:** Up / Down move between the Yes and No lines and OK picks one. On the wheel any turn means No, which on a
  D-pad would answer No as soon as you press Down to look.
- **Quick Screen:** Up / Down change the top and bottom items (Rockbox's Menu and Play there), not the volume.
- **Alarm Clock:** Up / Down change the value. Up must not be sent as Menu, which leaves the screen.

Soft keys vary by maker. Start with `KEYCODE_SOFT_LEFT`, `KEYCODE_SOFT_RIGHT` and `KEYCODE_MENU`, and add other codes
once seen on a real device. No key-remapping screen.

## Phase 1: keys drive what the wheel drives

1. **Key translation.** A pure Kotlin function from key code, context and press / repeat / release to a Rockbox button
   or hotkey, next to `Keymap` in `RbButtons.kt`, with unit tests.
    - Ignore Android's own key repeats and use Rockbox's timing (`RbRepeat`), as `ClickWheel` does.
    - Up / Down are sent as scroll events, which have no release.
    - End a held key when the window loses focus, so a seek can't run on.
2. **One entry point.** The activity's `dispatchKeyEvent` calls it before Compose sees the key. `Dialog` and the
   folder `Popup` pass their keys to the same function.
3. **Split `WheelHost.on`** into "wheel showing" and "keys in use"; the cursor shows for either.
   `NowPlaying.kt` hides its previous / next buttons for the wheel only. Check each use of `wheelOn()`.
4. **When keys are in use:** from the first navigation key, until the screen is touched. In a list, that first press
   only shows the cursor. On a device that reports no touchscreen, always. Off while TalkBack is exploring by touch.
   No setting.
5. **Overlays.** Give the two questions in `MainActivity.kt` the same `WheelHost`, so they take the keys.
6. **Text fields** (playlist names, database search, rename). The field takes focus when the screen opens. Digits,
   Left / Right and delete go to the field and the phone's input method; Down or Done goes to the OK line.

Done when, with keys only on the emulator: choose a music folder, start an album, seek, change a setting and a
setting value, answer every kind of question, name a playlist, and get back out of each screen.

## Phase 2: everything that isn't a list line

Audit every screen with keys only and fix what can't be reached. Known so far:

- Playlist: moving and removing tracks works through the context menu; Undo is tap only.
- Rater stars: number keys 1 to 5 rate the current track, 0 clears it, on the Rater layout only.
- Now Playing's other buttons (shuffle, repeat and so on): reachable through the context menu or Quick Screen, or add
  the missing ones there.
- A-B repeat, Graphical EQ mode and band, folder path in the browser, panel dots: check each.
- Lines above a scrolling list (`docs/DIFFERENCES.md` lists this as a wheel limit): let the cursor leave the top of
  the list for them. This fixes the wheel too.
- Theme touch regions (`%T`): nothing to do if the same actions have keys.

## Phase 3: small screens

Test at 480x854 at its likely density (about 320 dp wide) and at 240x320.

- Native list lines are at least 56 dp high, so few fit. Use shorter lines while keys are in use on a small screen.
- Check Now Playing's layouts, title bars, Quick Screen, Graphical EQ and Pitch for clipping.
- 240x320 themes: check that the default theme size suits the screen.

## Phase 4: low memory

- `TagReader.artCache` in `Files.kt` keeps every folder's picture with no limit. Bound it by size. Worth doing for all
  phones, at any time.
- Measure memory while playing and scanning a large library on a 1 GB device or emulator before changing anything else.
  The engine's 64 MB static buffer is scratch space for codecs, not the audio buffer (7 MB). Untouched pages cost no
  memory, so it probably needs no change.

## Testing

- Unit tests: key translation, repeats, each context in the table above.
- Emulator: a new AVD at 480x854 with a D-pad and no touchscreen, driven by `adb shell input keyevent` (and
  `--longpress`). Touch and the wheel checked again on the normal AVD.
- Real device, needed for: soft key codes, the folder picker by keys, behaviour with the lid closed, speed.

## Risks

- **Choosing the music folder** depends on Android's folder picker, which Folkbox doesn't control. If a phone has none,
  or it can't be worked by keys, Folkbox can't read music there without another storage route. Check this first on any
  real phone; plan a fallback only if it fails.
- Phones may use Menu or soft keys themselves and never pass them on. Held OK and `*` / `#` cover for them.

## Docs

`docs/DIFFERENCES.md`, a keypad section in the manual's interface chapter, `CHANGELOG.md`.

## Not doing

Key remapping, T9 search in lists, use of the outer display, a separate dumbphone app or build.

## To decide

- OK as play / pause on Now Playing (proposed), or Rockbox's "back to browsing".
- `*` and `#` as above, or left unused until someone asks.
