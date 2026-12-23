# Folkbox on 32-bit phones

Status: not committed to, written 2026-12-18. A trial build works (below); nothing has run on a device.
Independent of `docs/keypad-plan.md`, and only worth doing if there's a phone that needs it.

## Goal

An `armeabi-v7a` build beside `arm64-v8a` and `x86_64`, so Folkbox installs on phones running 32-bit Android. Many
phones with 1 to 2 GB of RAM do, even with a 64-bit processor. `x86` (32-bit) is not included.

## Go / no-go

Do this only when both are true:

1. A phone someone wants to use reports `armeabi-v7a` and no `arm64-v8a`:
   `adb shell getprop ro.product.cpu.abilist`. The A202KC answers `armeabi-v7a,armeabi` (reported 2026-12-22, with
   Android 10 and 862 MB of RAM, about 380 MB free), and 1.11.2 fails to install with `INSTALL_FAILED_NO_MATCHING_ABIS`.
2. That person, or we, can test releases on it.

## Trial build, 2026-12-18

In a scratch copy, with NDK 29:

- Two edits to `android-native/build_rockbox.sh` were enough: the ABI's triple, and dropping `-masm-syntax-unified`,
  a GCC flag clang rejects.

  ```sh
  armeabi-v7a) TRIPLE=armv7a-linux-androideabi ;;
  # and in the gcc wrapper:  -lgcc|--print-sysroot|-masm-syntax-unified) continue;;
  ```

- All 40 codecs expected then built, `ape` included. Only `sid` was missing, as on every ABI. Since the Rockbox update of
  2026-12-23 `sid` builds for arm64-v8a and x86_64; it hasn't been tried for `armeabi-v7a`.
- `libfolkbox.so` and a debug APK built with `abiFilters` set to `armeabi-v7a`.
- No codec has text relocations (which Android refuses to load) or needs symbols from outside libc.
- The ABI adds about 2.8 MB to the 44 MB APK.

Not shown: that it runs, sounds right, or is fast enough. Rockbox picks its ARM assembly for this build, which
Folkbox's other builds don't use, so this is new code for us even though Rockbox has long used it.

## Step 1: prove it runs

1. Run the trial APK on a 32-bit phone. Without one, try an Android 11 x86_64 emulator image, which can run ARM apps
   (not tried; not installed here). Emulation says nothing about speed.
2. Play one file per codec in both builds and compare the decoded output with arm64's. Small rounding differences are
   expected where Rockbox uses different maths; noise, wrong speed or silence are not.
3. Check the DSP: EQ, crossfade, replaygain, pitch and timestretch, compressor.
4. On the phone: skips and processor use with EQ and timestretch on, for FLAC, MP3, AAC, Opus and APE.

Stop here if it needs changes to Rockbox's own source.

## Step 2: 32-bit correctness

- `off_t` is 32-bit by default in the NDK, so `fstat` and `lseek` in `engine/sb_engine.c` fail on files over 2 GB.
  Building with `_FILE_OFFSET_BITS=64` must match between the engine and Rockbox's libraries. Either do that or
  refuse such files cleanly.
- Build with clang's warnings for lost bits (`-Wshorten-64-to-32`) and review `long` in `jni.c` and
  `sb_pcmbuf.c`. Times in ms fit 32 bits for 24 days, so those are fine.
- The codecs' 64 MB static buffer takes address space, not memory. Check that the library loads on a 1 GB phone.

## Step 3: ship it

- `build_rockbox.sh`: add the ABI to the cases and the default list. `app/build.gradle.kts`: add it to `abiFilters`.
- **One APK for all ABIs.** 2.8 MB more is simpler than several APKs, and the release script, update check and F-Droid
  recipe all expect one.
- CI and `scripts/release.sh` build the default list, so they follow. Check the F-Droid recipe (`docs/fdroid`) and that
  two builds still give the same bytes.
- `README.md`, `docs/audit.md` and `docs/DIFFERENCES.md` name the ABIs; the manual's requirements too.

## Lasting cost

- A third codec set for every release and Rockbox update, with its own assembly that can break alone.
- A 32-bit device in the release check. Without one we'd ship a build nobody has run.
- Bug reports from slow phones with 1 GB of RAM.

## If not

Nothing else depends on this. 32-bit phones can't install Folkbox, and `README.md` already says arm64 or x86_64.
