# Sound settings per output

Status: agreed 2026-12-21, built the same day. Roadmap item under 1.13.

## Goal

Headphones, a car's Bluetooth and the phone's speaker want different EQ and
effects. With **Sound Settings per Output** on, Folkbox keeps one set of sound
settings for each kind of output and switches to it when the output changes,
so a headphone EQ never plays through the speaker.

## Decisions

- **Four sets, by output type:** Speaker, Wired, Bluetooth, USB. Two pairs of
  Bluetooth headphones share the Bluetooth set (see Later).
- **The set follows the output by itself.** With the setting on, any change to
  a sound setting is saved into the set of the output in use; when the output
  changes, that output's set is loaded. There is no "save set" step. The first
  time an output type is seen, its set starts as a copy of the settings in use.
- **What a set holds:** what Rockbox's Save Sound Settings writes (settings
  flagged `F_SOUNDSETTING`: bass, treble, balance, width, crossfeed,
  crossfade, ReplayGain, surround, PBE, AFR, timestretch, compressor, pitch
  and speed) plus the EQ (`F_EQSETTING`). Volume is left out: it is Android's
  media volume, which Android already keeps per output. Channel Configuration
  isn't a sound setting in Rockbox and stays global.
- **Files:** `sound-speaker.cfg`, `sound-wired.cfg`, `sound-bluetooth.cfg`,
  `sound-usb.cfg` in the app's files folder beside `config.cfg`, ordinary
  Rockbox `.cfg` text. `config.cfg` still holds the values in use, so it reads
  as it always has.
- **Off by default.** Turning it on starts the current output's set from the
  settings in use; turning it off keeps the settings in use and stops
  switching. The sets stay on disk.
- **Shown on screen:** a splash names the set ("Bluetooth sound settings")
  whenever it changes, including at start when the output changed while
  Folkbox was closed.

## How it works

- `OutputSets.kt` watches outputs with an `AudioDeviceCallback` (added and
  removed), registered by `SlopPlayer` for the player's lifetime, and checks
  again 300 ms after a change so routing has settled.
- The output in use: `AudioManager.getAudioDevicesForAttributes()` for media
  on Android 13 and later; before that, the first present of Bluetooth, wired,
  USB, speaker (the order Android's media routing prefers).
- Types: Bluetooth A2DP, BLE headset and broadcast are Bluetooth; wired
  headset and headphones, analogue and digital line, and HDMI are Wired; USB
  headset, device and accessory are USB; anything else (the built-in speaker,
  earpiece, casting) is Speaker.
- The set in use is kept in a small preference so a change while Folkbox was
  closed is noticed at start.
- Saving: a `SettingsStore` listener writes the active set's file after each
  change (only when its text changed). Loading uses `SettingsStore.loadCfg`,
  which pushes every setting to the engine and saves `config.cfg`.

## Later (in the roadmap)

- A set per Bluetooth device (by name), alongside "play when this Bluetooth
  device connects".
- A lasting display of the set in use, for example in Native's Sound sheet.
- Translations of the new strings.
