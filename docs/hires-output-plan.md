# Hi-res output: own sample rate, more than 16 bits, bit-perfect USB

Status: written 2026-12-23 against c7d4fa3. Step 1 was built the same day. Step 2 is next. Step 3 is deferred until there is
a USB DAC to test with, in February 2027 at the earliest. Sizes: S, M, L.

## Goal

A file reaches the headphones or DAC with no more loss than the settings in use call for. Today every file is converted to
44.1 kHz and cut to 16 bits, whatever the file and the output can do.

| Step | What | Size | Ships by itself |
|---|---|---|---|
| 1 | Each file plays at its own sample rate (Rockbox's Frequency setting) | M | yes |
| 2 | Samples stay wider than 16 bits all the way to Android | M | yes |
| 3 | Bit-perfect USB on Android 14 and later, where the phone supports it | L | yes, after a go/no-go check |

## How it worked before step 1

- The DSP's output rate is fixed: `DSP_OUT_MIN_HZ`, `DEFAULT` and `MAX` are all 44100 in Rockbox's
  `rbcodecconfig-example.h`, which the `warble` build uses. Other rates go through Rockbox's resampler.
- That resampler (`dsp/resample.c`) is a 4-point Hermite interpolator with no low-pass filter.
- The codecs and the DSP work in 32-bit integers. The DSP's last stage (`dsp/dsp_sample_output.c`) rounds to 16 bits.
- Everything after that is ours and 16-bit: `engine/sb_pcmbuf.c` (buffer, crossfade), `output_gains()` and `mix_beep()` in
  `engine/sb_engine.c`, the peak meters and output thread in `jni.c`, and `aaudio_sink.c`.
- The stream is shared AAudio in power-saving mode. Android converts it again to whatever rate the output runs at.

## What the trial showed

A scratch copy of the engine, built with `host/`'s flags against the normal `build-host` libraries. The Rockbox submodule was
not touched. Files were test tones; the DSP's output was measured before our own buffer.

**It can be done without editing Rockbox:**

- Our own copy of `dsp_sample_output.c` that writes float is linked instead of the library's, with no duplicate symbols.
- A `rbcodecconfig.h` of ours, found earlier on the include path, raises `DSP_OUT_MAX_HZ` to 192000. The three Rockbox files
  that use the limits (`dsp_sample_io.c`, `resample.c`, `crossfeed.c`) are compiled again from the submodule with it.
- With no effects on, a 24-bit 96 kHz FLAC and a 16-bit 44.1 kHz FLAC both came out **identical to the source**, sample for
  sample, when the output rate matched the file.
- 44.1, 48, 96 and 192 kHz output all ran. EQ with crossfeed ran at 96 kHz.

**The resampler is audibly weak, so the rate matters more than the bit depth:**

| Tone | Conversion | Loudest unwanted tone | Level against the tone |
|---|---|---|---|
| 5 kHz | 48 to 44.1 | 1.1 kHz | -50 dB |
| 10 kHz | 48 to 44.1 | 6.1 kHz | -29 dB |
| 15 kHz | 48 to 44.1 | 11.1 kHz | -17 dB |
| 10 kHz | 44.1 to 48 | 13.9 kHz | -27 dB |
| 15 kHz | 44.1 to 48 | 18.9 kHz | -14 dB |

Also, a 30 kHz tone in a 96 kHz file, which nobody can hear, comes out of today's 44.1 kHz output as a 14.1 kHz tone at
almost its original level (-15.4 dBFS from -14).

Two conclusions:

- **Every 48, 88.2, 96 and 192 kHz file gets this today.** Step 1 is a fix, not only an audiophile feature.
- **Don't run the DSP at the phone's 48 kHz.** The roadmap used to call that the likely form, but it would give every CD-rate
  file the 44.1-to-48 errors above. Give Android the file's own rate, and let Android convert it if it must.

Not tried: anything on Android, rate changes between tracks, and processor or battery use.

## Step 1: each file's own rate (M)

Rockbox already has this as **Playback Settings > Frequency** (`playback frequency` in `.cfg` files): Automatic, 44.1, 48,
88.2, 96, 176.4 or 192 kHz. It is compiled only for targets that define `HAVE_PLAY_FREQ`, so Folkbox doesn't show it.

**Behaviour, from Rockbox's `apps/playback.c`:**

- Automatic uses the file's rate when it is 44.1 kHz or more and the output supports it. Otherwise it uses 44.1 kHz for rates
  that aren't a multiple of 4000, and 48 kHz for the rest.
- When the next track needs another rate, buffering stops, the current track plays out, and playback restarts at the new rate.
  So there is no gapless join and no crossfade between tracks of different rates. Tracks of the same rate are unaffected.
- A fixed rate never switches. That is the choice for people who want crossfade across a mixed library.

**Default: Automatic**, as in Rockbox. Nothing changes for 44.1 kHz files.

**Work:**

1. The include-path override and the three recompiled files, in both `app/src/main/cpp/CMakeLists.txt` and `host/Makefile`.
2. `sb_engine.c`: replace each `DSP_OUT_DEFAULT_HZ` with the current rate (beep, fade ramp, `sb_output_rate()`,
   `DSP_SET_OUT_FREQUENCY`). Choose the rate in `sb_play_file()` once the metadata is read.
3. `sb_pcmbuf.c`: a rate change waits for the buffer to drain, then sets the new rate. Position marks and the reported time must
   stay right across it. The buffer is 32 s long, which at 192 kHz would be 25 MB in 16-bit and 49 MB in float, so size it
   from the crossfade settings instead of always for the maximum.
4. `jni.c` and `aaudio_sink.c`: the output thread closes the stream and opens it at the new rate, and reopens at the current rate
   after a disconnect. If Android refuses a rate, fall back to 44.1 or 48 kHz as Automatic does, and tell the engine.
5. The setting: `settings-gen/` and `rockbox_settings.json`, Classic's Playback Settings, `NativeSettingsMap`, the manual and its
   menu tree.
6. `docs/DIFFERENCES.md`: rewrite "Output rate". Record that the supported rates are those Android accepts, not the DAC's own.

**Check while there:** Surround's and Perceptual Bass Enhancement's delays are fixed numbers of samples, so they get shorter in
time at higher rates. Rockbox's own players do the same. Record it if Folkbox keeps it.

**Done when:** a host test decodes 44.1, 48, 88.2, 96 and 192 kHz files and gets the source back exactly. In the emulator, an
album at one rate stays gapless, a 44.1-to-96 change plays both tracks in full with the right times, and pause, seek and skip
work on each side of the change.

Built 2026-12-23. The override is `engine/rbconfig/rbcodecconfig.h`, the rate is chosen by `choose_rate()` in `sb_engine.c`, and
`make -C host test` runs the host test. Different from the plan: if Android refuses a rate above 48 kHz, playback pauses and
that rate isn't chosen again until Folkbox restarts, instead of falling back within the track. In Native the setting is under
Sound, Outputs. Changing it restarts the current track where it was. Found on the way: Rockbox's FLAC decoder refused
blocks over 8192 samples, which some 176.4 and 192 kHz files have (ffmpeg makes them by default). Rockbox fixed that on
2026-11-30 (dd228a7b70), and Folkbox has it since the submodule update of 2026-12-23. Versions up to 1.13.0 don't play
such files.

## Step 2: more than 16 bits (M)

**Float from the DSP to AAudio.** Float holds 24-bit samples exactly, AAudio has taken it since Android 8, and it leaves headroom
in the crossfade and gains. AAudio's 24- and 32-bit integer formats need Android 12.

1. `engine/sb_sample_output.c`, our copy of Rockbox's file with its GPL header, copyright holders and source named. It writes
   float instead of 16-bit samples. Rockbox's `dsp_buffer` steps its pointer by 4 bytes a frame, so the function works out its own
   position from `remcount`, as the trial did.
2. Widen what follows: PCM buffer, crossfade, gains, beep, output thread, sink. Meters keep their 0 to 32767 scale, because
   themes depend on it.
3. Clip once, at the very end. EQ went slightly over full scale in the trial, where the 16-bit stage used to clip it.
4. **Output Format** setting: 16-bit or High Resolution. It is a Folkbox addition, so it goes in `docs/DIFFERENCES.md`. In 16-bit
   mode the reduction, with Rockbox's dither, moves to the end of our chain, so the gains no longer add a second rounding.
   Dithering does nothing in High Resolution, and its help text says so.
5. If the float stream can't be opened, use 16-bit.

**Default: 16-bit until battery use is measured.** If High Resolution costs little, make it the default.

**An audio path line** (from the roadmap's audio path idea) comes with this step: the file's format, the DSP stages in use, the
stream's format and rate and, on Android 14 and later, the hardware's. Without it nobody can tell whether the setting did
anything. It must report what Android opened, not what we asked for.

**Done when:** the host test is exact for 24-bit files, 16-bit mode with dither off matches today's output at 44.1 kHz, and an
hour of screen-off playback has been compared for battery use in both modes.

**What it won't do:** Bluetooth still re-encodes everything, and most phones still mix at 48 kHz. The certain gains are step 1's
and wired or USB outputs whose hardware accepts more. The manual should say that plainly.

## Step 3: bit-perfect USB (L), deferred

Android 14 added `AudioManager.setPreferredMixerAttributes()` with `MIXER_BEHAVIOR_BIT_PERFECT`: no mixing, volume or effects
between the app and a USB device. Sources:
[developer guide](https://developer.android.com/media/platform/improve-audio-playback),
[platform documentation](https://source.android.com/docs/core/audio/preferred-mixer-attr).

### Go/no-go check first (S)

Bit-perfect support is optional for phone makers, and there is no official list. Before building anything, a throwaway debug
screen prints `getSupportedMixerAttributes()` for the connected USB device. It plays nothing. **If no phone we can test on
lists `BIT_PERFECT`, stop here** and keep steps 1 and 2.

The same screen then answers, with sound and the owner's permission:

- Does an AAudio stream attach to the bit-perfect mixer? Google's example uses `AudioTrack`, and nothing found says either
  way. If it doesn't, this step also needs an `AudioTrack` sink.
- What happens to other apps' sounds, alarms and calls while it is active?
- Does the API need the `MODIFY_AUDIO_SETTINGS` permission? One project says so. It has no prompt.

### Behaviour

- **USB Output** setting: Android Mixer (default) or Bit-Perfect. Shown only when the phone and the connected device support it.
- While active, the stream must match one of the device's listed formats and rates exactly. If none matches the file, that track
  plays through the Android mixer and the audio path line says so.
- **All processing is skipped:** EQ, ReplayGain, crossfade, speed and pitch, balance, fades and the key beep. The settings keep
  their values, and the sound screens say they are bypassed. Where another app would make Folkbox duck, it pauses.
- **Loudness is a safety matter.** Android's volume does nothing here, so playback starts at full level unless the DAC has its own
  control. Turning it on shows a warning, and the first play on each new device starts paused.
- The setting is dropped with `clearPreferredMixerAttributes()` on stop, unplug, or turning it off.
- Exact to 24 bits. 32-bit files lose their lowest bits in the codecs' own format.

**Done when:** the last buffer handed to Android matches the decoded file for 16- and 24-bit FLAC, `dumpsys media.audio_flinger`
shows the bit-perfect output in use, and unplugging mid-track pauses and then plays normally through the speaker.

## Test equipment

**Traktor Kontrol S2 MK2: usable, with one catch.** It is a standard USB Audio Class 2 device, so it needs no driver.
[Mixxx's dump of its USB descriptors](https://github.com/mixxxdj/mixxx/wiki/Native-Instruments-Traktor-Kontrol-S2-Mk2) shows 24-bit
output, and [retail specifications](https://www.musiciansfriend.com/pro-audio/native-instruments-traktor-kontrol-s2-mk2) list 44.1,
48, 88.2 and 96 kHz.

- **It has only a 4-channel output format**, no stereo one. Ordinary playback depends on Android filling four channels from two.
  Bit-perfect mode would need us to send four, with silence or a copy in the second pair, so it tests an odd case and not a
  typical DAC.
- It can draw up to 480 mA from the phone. If the phone refuses it, use a powered USB hub.
- It offers no volume control over USB, so set its own level knobs low first.
- None of this has been tried on Android.

**Motion Boom Plus: no.** Its USB-C port appears to be for charging only, going by reviews and shop listings. It works for
Bluetooth checks, and as a speaker on its AUX input.

**Before calling step 3 finished**, test a plain stereo USB DAC. A cheap USB-C headphone dongle is enough if it lists 24-bit and 96 kHz.

The test phone holds a real library: ask before playing or changing settings on it, and back up its state first. The emulator
covers steps 1 and 2 but has no USB audio.

## Not in this plan

- **Our own USB driver.** Not soon. It is the only way to reach phones without bit-perfect support, but it takes the DAC away from
  Android, including alarms and notifications. If it is ever wanted, start from existing work:
  - [usbdac](https://github.com/johnneerdael/usbdac): made as a library (Rust core, Kotlin API), version 0.1. Reports passing
    playback tests with eight DACs on one phone. GPL-3.0-only, so an app containing it is under GPL 3.
  - [tsrossa](https://github.com/yukaatsu/tsrossa): C++17 over libusb, Apache-2.0. A whole player, so the USB part would have to be
    taken out, and it lists no tested DACs. Apache-2.0 also needs GPL 3, not 2.
  - Folkbox's own files allow GPL 3 ("or later"). Check that every bundled Rockbox codec does too.
- **OpenSL ES output.** AAudio replaced it, and Folkbox needs Android 9 anyway.
- **Buffer size options.** They trade delay against dropouts, and a music player doesn't need short delay. Reconsider only if
  users report dropouts.
- **A better resampler.** With Automatic it runs only for files below 44.1 kHz, fixed rates and pitch changes. The right place to
  improve it is Rockbox itself.
- **DSD sent as DSD.** Rockbox's codec converts it to PCM.

## Fit with other plans

`docs/desktop-plan.md` D0 moves the output thread into `engine/sb_output.c` behind a sink interface. Steps 1 and 2 change the same
code. Whichever comes first should create that interface with the rate and format as arguments to `open`, so it is done once.
