# Visuals: plan

Status: **draft 2026-12-21**, not agreed, nothing built. File references are as of 1.12.0.

Pictures that move with the music. This comes in two steps:

1. **Rockbox's own visualizers** (spectrum, oscilloscope, VU meter), ported like the other plugins. They are cheap,
   they are what Rockbox does, and they are on the roadmap already (`docs/ROADMAP.md`, 1.2 and 2.0).
2. **Liquid LSD**, optional. These are the full-screen GPU visuals from `~/projects/liquid-lsd` that spazradio uses.
   They give Folkbox the Winamp/MilkDrop effect, but they cost app size, battery and a licence decision. They are not
   Rockbox, so step 2 goes in `docs/DIFFERENCES.md` as an addition.

Step 2 is worth starting only once step 1 has shipped and been used.

## What already exists

### Folkbox

- **Audio.** In `app/src/main/cpp/jni.c`, `output_main()` reads 1024-frame blocks from the PCM buffer. The blocks are
  int16 interleaved stereo at 44.1 kHz. The Rockbox DSP (EQ, crossfeed, and the rest) has already run when the decoder
  wrote them (`dsp_process` in `engine/sb_engine.c`). The loop then calls `note_peaks()`, then `sb_output_process()`
  (volume, balance, ducking, fades and the beep), then `sb_aaudio_write()`.
- **Peak meters.** `note_peaks()` keeps two atomics, and `Engine.peaks()` polls them about 10 times a second. Two
  numbers are enough for a VU meter, but a spectrum or a scope needs the samples themselves.
- **Plugins.** These are Kotlin ports listed in `ui/PluginsUi.kt` (alarm clock, scrobbler, LRC player, Random Folder
  Advance). `DIFFERENCES.md` › Plugins says only music-related plugins are ported. Visualizers count as music-related.

### Rockbox

These are in `third_party/rockbox/apps/plugins/`. They read the playback mixer's buffer, which is after the DSP.

| Plugin | Modes | Copyright, from the file header |
|---|---|---|
| `fft/fft.c` | Lines, Bars, Spectrogram. Log or linear amplitude, log or linear frequency, Hamming or Hann window | 2009 Delyan Kratunov (uses kiss_fft, BSD) |
| `oscilloscope.c` | Filled, Line or Pixel. Scroll or Wrap. Horizontal or Vertical. Waveform or Peaks graph | 2004–2006 Jens Arnold |
| `vu_meter.c` | Analogue and digital meters, with settings for decay and scale | 2003 Lee Pilgrim |

When porting, read each file's whole header, because later contributors are listed there too. The demo toys
(`starfield`, `plasma`, `fire` and others) don't react to the music and stay out.

### Spazradio and Liquid LSD

I checked what spazradio actually uses, not just what the library offers:

- **The library.** liquid-lsd's `android/lsd-visuals` module is copied into spazradio by
  `scripts/sync_lsd_visuals.sh`. It runs the web TV (`web/`, in `?embed` mode) in a WebView with WebGL2. The assets
  are about 16 MB. `PcmTap.kt` takes PCM from a Media3 `TeeAudioProcessor`, mixes it to mono 40 ms chunks and sends
  them to the page. The page then does the FFT, beat tracking and gain control in JavaScript.
- **What the spazradio user can control:** only the settings in `VisualsSettingsSection.kt`:
  - quality: auto, low or high
  - reactivity
  - reduced motion
  - sync delay
  - follow the desktop broadcast live
  - content updates
  - auto-hide controls

  A header button turns the visuals on and off. When WebGL fails, a Canvas `Oscilloscope.kt` with a Lissajous mode
  takes over.
- **What the library offers but spazradio doesn't use.** `LsdControl` has:
  - `next`, `prev`, `random` and `channel(n)` (pick a scene)
  - `roll`, `hold` and `time(bars)` (how long a scene lasts)
  - `autoRoll`
  - `effects`, `chain`, `nextChain` and `lockChain` (FX chains)
  - `lockTransition`
  - `skip`, `restore` and `setSkipped` (a list of scenes never to show)
  - background modes
  - `catalog()` (the 43 scenes, with names and GPU cost) and `state()`

  spazradio calls `LsdVisuals(...)` without a `control`, so **none of this has a user interface yet.** The scene
  choice that step 2 promises has to be built from scratch on top of `LsdControl`, either in Folkbox or, better, in
  `lsd-visuals` so that spazradio gets it too.

## Decisions (proposed)

- **One PCM tap, read only while something is drawing.** The tap sits next to `note_peaks()`, so it gets the audio
  after the DSP and before the volume, the same audio the peak meters see. That matches Rockbox's plugins, which read
  the mixer buffer. Turning the volume down doesn't shrink the picture. When no visualizer is on screen, the tap costs
  one atomic load per block.
- **Line the picture up with the sound.** The tap sees audio before it is played, by about the AAudio buffer (see
  `DIFFERENCES.md` on peak meters). Each snapshot carries the frame count written so far.
  `AAudioStream_getTimestamp` gives the frame being played now, so the reader can choose the block you are actually
  hearing. That way Folkbox needs no sync-delay setting like spazradio's. Peak meters could use the same thing later.
- **Visualizer code is plain Kotlin,** with no Android types in the FFT, scope or VU code, so that the desktop port
  (`docs/desktop-plan.md`) can reuse it. The FFT is a small radix-2 of our own. kiss_fft isn't needed for 2048 points
  at 30 frames a second.
- **Draw only while on screen and playing.** Stop at once when the screen turns off. After a pause, run about 3 s more
  so the picture fades rather than freezes (as spazradio's oscilloscope does).
- **No microphone, no Android `Visualizer` API.** The tap is Folkbox's own output, so no permission is needed.

## Phases

### Step 1: Rockbox's visualizers

1. **PCM tap.**
   - `jni.c`: a lock-free ring of the latest ~8192 stereo frames, written by `output_main()` only while a reader flag
     is set, plus the total number of frames written.
   - `aaudio_sink.c`: return the frame being played, from `AAudioStream_getTimestamp`.
   - `Engine.kt`: `pcm(dst: ShortArray, frames: Int): Int`, which copies the latest frames aligned to what is being
     heard, and `visualsListening(on: Boolean)`.
   - `host/sb_cli`: a `--pcm-dump` option, so the tap can be tested without a phone.
   - Unit test: a sine through the tap shows up as one FFT bin.
2. **Ports.** Spectrum, Oscilloscope and VU Meter in Plugins › apps, keeping Rockbox's modes and settings (table
   above), saved under their Rockbox names (`fft.cfg` and so on), as the other plugins keep their files. They draw in
   theme colours on Classic. The buttons follow Rockbox's keymaps where the wheel has them. Taps on screen cycle the
   modes, as on touchscreen targets.
3. **Native interface.** A Visuals pane in Now Playing, next to the lyrics pane, with Spectrum, Scope, VU and Off. It
   shares settings with the plugins.
4. **Docs.**
   - `DIFFERENCES.md`: the tap reads before the volume, the ports draw at the phone's resolution, the FFT size
     differs, and anything else left out.
   - The manual's plugins chapter.
   - The menu tree, if settings change (`scripts/manual_menu_tree.py`).
   - Mark the roadmap items done.

### Step 2: Liquid LSD, optional

5. **Scene controls in `lsd-visuals`,** in liquid-lsd and not in Folkbox. Add a Compose overlay or a set of building
   blocks on top of `LsdControl`:
   - a scene list from `catalog()`, with cost badges
   - Hold and Next
   - a list of scenes to skip
   - bars per scene
   - effects on or off

   spazradio can then use them too.
6. **Folkbox Visuals screen.** Full screen, reached from the Visuals pane and from the plugin list. It feeds
   `lsd-visuals` from the same tap through a small adapter in place of `PcmTap`'s Media3 hook. The settings are
   quality, reactivity, reduced motion and the scene controls. Live follow is left out, because it belongs to the
   radio. `LsdPresentation` gives a second display, if wanted.
7. **Measure on the test phone** before shipping: battery drain per hour and heat at Low, Auto and High, compared with
   the Rockbox spectrum. This only displays visuals. It doesn't play anything or change any settings, but ask first
   anyway (`CLAUDE.md`).

## Open questions

- **Licence.** liquid-lsd is GPL-3.0, and Folkbox is GPL-2.0-or-later, so the two can be combined. Leaning towards
  keeping GPL-3. The APK already bundles Apache-2.0 libraries (AndroidX, Media3, Compose). Apache-2.0 works with
  GPL-3 but not GPL-2, so in practice the APK is already GPL-3, and adding liquid-lsd changes nothing there. Folkbox's
  own files keep their GPL-2.0-or-later headers, so code can still go back to Rockbox. Relicensing liquid-lsd as
  GPL-2.0-or-later would only matter if someone wanted liquid-lsd code in a GPL-2-only project.
- **The 16 MB.** Three ways to ship it:
  - (a) Bundle it for everyone: simplest, but the APK roughly doubles.
  - (b) A separate build flavor: two APKs to release.
  - (c) Download it on first use: small APK, but it downloads executable web code, which F-Droid would flag, and
    it needs the network (`INTERNET` is already there for Online Info).

  Leaning towards (a), if the measurements in phase 7 are acceptable.
- **Content updates.** spazradio's `ContentUpdater` downloads signed scene packs. In Folkbox this would be off unless
  Online Info is on, or it would be left out.
- **Theme tags.** Rockbox themes have no spectrum tag. Should a Folkbox theme be able to place a spectrum (an addition,
  recorded in `DIFFERENCES.md`), or does the visualizer stay a plugin or pane?
