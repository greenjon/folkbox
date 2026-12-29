# Duplicates in playlists

Status: agreed, written 2026-12-29 against 34ece66. All three steps were built the same day. Sizes: S, M, L.

## Goal

When songs are added to a saved playlist that already has them, Folkbox notices and asks what to do. Rockbox never checks:
`catalog_insert_into()` (`apps/playlist_catalog.c`) appends without reading the playlist. This is a deliberate difference
and goes in `docs/DIFFERENCES.md`.

| Step | What | Size | Ships by itself |
|---|---|---|---|
| 1 | Check when adding: ask, add or skip | M | yes |
| 2 | The playlist picker marks playlists that already have the song | S | yes, after step 1 |
| 3 | Remove Duplicates for a saved playlist | S | yes, after step 1 |

## Rules

1. **Saved playlists only.** The current playlist is never checked: queuing a song again is often intended.
2. **A duplicate is the same file.** Paths are compared after the clean-up `PlaylistFiles.load` already does (backslashes,
   drive letters, relative paths, `.` and `..`), ignoring case and Unicode form (NFC). The same song in two files, such as
   FLAC and MP3, is not a duplicate.
3. **Repeats among the songs being added count too**, so "Add only new" adds each song once.
4. **One question per add**, however many songs there are.
5. **The message says what happened**: "Added: 28, skipped: 12", never a plain "Inserted" when something was skipped.
6. **New playlists aren't checked.** Add to New Playlist, Create Playlist and Save Current Playlist write what they are given.
7. **Songs already in the playlist aren't touched** by adding. Only step 3 removes any.

## Step 1: check when adding

**Setting.** Duplicates in Playlists: Ask (default), Add, Skip. Add is Rockbox's behaviour. It goes with the playlist
settings in Classic, and in Native under the *Playlists* heading next to Sort Playlists.

**Question.** Shown after a playlist is picked, only if there are duplicates:

| Adding | Message | Choices |
|---|---|---|
| One song | "Already in Road Trip" | Add anyway, Cancel |
| Several, some new | "Already in Road Trip: 12 of 40" | Add only new, Add all, Cancel |
| Several, none new | "Already in Road Trip: 40 of 40" | Add anyway, Cancel |

Repeats among the songs being added get a line of their own: "Repeated songs: 12 of 40". The numbers come last so that no
language needs plural forms. Cancel and Back return
to the list of playlists, with nothing written. With Skip and nothing new, the message is "Already in Road Trip" and the
file isn't written.

**Code.**

- `PlaylistFiles`: move the line parsing out of `load` into a function that returns only paths, and use it in both places. Add
  a pure function that splits the songs being added into new and duplicate, using a set so long playlists stay fast.
- `AddToPlaylistScreen` (`ui/PlaylistsUi.kt`) is the only place that adds to an existing playlist, so the check goes there.
  Native opens the same screen, so both interfaces get the question from one piece of code.
- The question needs three choices and `YesNo` has two, so it is a small list screen. It must work with the click wheel and
  TalkBack.
- If the playlist can't be read, nothing is written and the usual error shows, as now.

**Two related fixes**, both found by reading the code and not yet reproduced:

- Tapping a playlist twice quickly looks able to add the songs twice. Ignore taps while an add is running.
- Rockbox refuses to add a playlist to itself; Folkbox doesn't. Refuse it whatever the setting is.

## Step 2: mark playlists in the picker

When one song is being added, each playlist that has it shows "already here". The list appears at once and the marks fill in
as the files are read. Picking a marked playlist still follows the setting. Adding several songs shows no marks.

Only lines ending in the song's file name are worked out in full. 100 playlists of 1,000 songs took 1.7 s on the emulator
with a debug build, from the top of the list down (5.4 s when every line was worked out), so nothing is remembered between
visits.

## Step 3: Remove Duplicates

A command in the track menu (hold a track) of an open playlist file, which is the viewer's only menu. It asks first
("Duplicates found: 12", Yes or No), keeps the first copy of each song
and leaves the order alone. It counts as an edit, so leaving the viewer asks "Save Changes?" as for any other, and answering
No keeps the file as it was.

## Tests

- Unit: absolute, relative and backslash entries that name the same file; case and accents; `.m3u` in ISO-8859-1; comments
  and blank lines; an empty playlist; repeats among the added songs; all three settings; adding a playlist to itself.
- Emulator: each question in Classic and Native, Cancel, a double tap, and the click wheel. Never the test phone's playlists.

## With each step

`docs/DIFFERENCES.md`, the manual, `CHANGELOG.md` and all translations (`scripts/strings_parity.py`). Step 1 also needs
`scripts/manual_menu_tree.py`, for the new setting.

## Not planned now

- **The same song in different files.** Matching by tags also catches live versions and remasters, so it would need a list to
  review before anything is removed. It would extend step 3, not the question in step 1.
- **The current playlist** (rule 1).
