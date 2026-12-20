---
name: verify
description: Check a Folkbox change in the running app on the Android emulator and show evidence. Use after a change to UI, playback, themes or settings, before calling it done.
---

# Verify a change

1. Run `scripts/check.sh`. Stop and fix if it fails.
2. Start the emulator headless and wait for `adb shell getprop sys.boot_completed` to print 1:
   `~/Android/Sdk/emulator/emulator -avd lsd_test -no-window -no-audio -no-snapshot -gpu host`
3. Run `adb devices`. If the user's phone is connected too, pass `-s <emulator serial>` to every `adb` command. The phone holds
   their real library and playlist, so never install, play or change settings there without asking.
4. Install the debug APK from `app/build/outputs/apk/debug/` with `adb install -r --user 0`, and launch it with
   `adb shell monkey -p <package> -c android.intent.category.LAUNCHER 1`.
5. Exercise the changed part, plus one case that should fail or do nothing (empty folder, unplayable file, missing theme).
6. Take a screenshot with `adb exec-out screencap -p`, look at it yourself, and show it in the report.
7. Stop the emulator you started with `adb -s <emulator serial> emu kill`.

For codec and DSP changes, `host/sb_cli` checks the sound path without a device.

Say what the emulator can't show (haptics, Bluetooth, a large SD-card library) and leave that for the user.
