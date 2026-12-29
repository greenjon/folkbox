# Auto-Change Directory: carry on after the queue is edited

Status: written 2026-12-29 against 34ece66. All three steps were built the same day. Sizes: S, M, L.

## Goal

With Auto-Change Directory on, music that started from a folder keeps going when the playlist runs out, even if tracks were
queued, removed, moved or reshuffled on the way. What counts is how playback started, not what the queue holds at the end.

Rockbox stops in these cases: any edit sets the playlist's "modified" flag, and `playlist_allow_dirplay()` then refuses
(`apps/playlist.c`). This is a deliberate difference and goes in `docs/DIFFERENCES.md`.

| Step | What | Size | Ships by itself |
|---|---|---|---|
| 1 | Remember the starting folder; edits no longer stop the folder change | M | yes |
| 2 | A folder played with its subfolders carries on too | S | yes, after step 1 |
| 3 | Database: albums carry on, single songs and mixed lists stop | S | yes, after step 2 |

## How it worked before step 1

`SlopPlayer.folderPlaylist()` looks at the queue when it ends. If every track is from the same folder and the queue isn't a
playlist file, `changeFolder()` moves on. So the answer depends on what is left in the queue:

| Case | Before | Planned |
|---|---|---|
| Folder, then another album added with Queue Last | stops | carries on (step 1) |
| Folder, then a track from another folder with Queue Next | carries on, as the track is dropped once played | carries on |
| Folder, then tracks removed, moved or reshuffled | carries on | carries on |
| Playlist file, then a track from the same folder added | carries on if all its tracks share that folder | stops (step 1) |
| Artist folder played with its album subfolders | stops | carries on (step 2) |
| Database album kept in one folder | carries on | carries on |
| Database album split over disc folders | stops | carries on (step 3) |
| One song from search | carries on with the next folder, skipping the rest of the song's own | stops (step 3) |

## Rules

1. **The starting folder is set when a playlist starts and kept through edits.** It is cleared when the playlist is emptied,
   replaced by something that isn't a folder, or saved as a playlist file.
2. **Next means the first folder after the starting one that has music not already heard here.** A folder is passed over
   when all its tracks are in the queue, or were queued and dropped after playing. After album A with all of B queued, C is
   next. After A with F queued, B is next. If every folder is passed over, playback stops.
3. **Random picks from its list as now.** Rule 2 doesn't apply to it.
4. **Previous on the first track beeps if tracks were added since the start.** Changing folder there would throw away tracks
   that haven't been heard. Without additions it goes to the previous folder, as now.
5. **Repeat wins**, as now.
6. **A new folder is a clean start:** it becomes the starting folder, and the notes about edits are reset.

A folder change replaces the queue, so a queue edited by hand is gone once it has finished, unless it was saved. That is the
cost of this plan. Auto-Change Directory has to be on for it to happen.

## Step 1: remember the starting folder

In `SlopPlayer.kt`:

- Three new fields: the starting folder (tree and folder ID), the IDs of queued tracks dropped after playing, and whether
  tracks were added since the start.
- Set the starting folder with today's `folderPlaylist()` test in `handleSetMediaItems()`, `playBookmark()`, `changeFolder()`
  and `addToPlaylist()`. In the last, do it when replacing or when the queue was empty, and test the new tracks only: Keep
  Current Track When Replacing Playlist leaves an old track in front.
- `changeFolder()` uses the starting folder instead of `folderPlaylist()`.
- `dropIfQueued()` notes the dropped track's ID.
- `handleAddMediaItems()` and `addToPlaylist()` note that tracks were added.
- `namePlaylist()`, and removing the last track, clear the starting folder.
- `folderPlaylist()` stays for bookmarks. They reload a folder from disk, so they still need every track to be from it.

In `FolderWalk.kt`, `find()` takes the IDs already in the queue or dropped, and `nextWithMusic()` passes over folders they
cover completely.

In `PlaybackMemory.kt`, the new fields are saved in `resume_playlist.json`. For a file without them, the starting folder comes
from today's test, so an update doesn't change a playlist in progress.

Two existing problems to fix along the way:

- `changeFolder()` and `playBookmark()` don't reset `playlistModified`, so a fresh folder can still be treated as edited: a
  needless "erase playlist?" question. `changeFolder()` doesn't reset `lastInsertPos` either, so the next insert can land in
  the wrong place.
- The folder search runs in the background, and tracks added meanwhile are lost when the queue is replaced. If tracks were
  added during an automatic change, play them instead of changing folder.

## Step 2: folders with subfolders

Native's Play button on a folder, and Playing Next with Recursively Insert Directories, take in the subfolders. The queue then
spans several folders, and step 1's test can't tell it from a mixed list.

- The callers that play a folder pass its ID with the first item, the way `EXTRA_NO_AUTOLOAD` is passed: `NativeFiles.kt`
  (`playFolder`), `NativeGroupMenu.kt` (`GroupRef.folder`), `Browser.kt` (Playing Next) and `ShortcutsUi.kt`.
- The player takes that as the starting folder. Rule 2 already passes over the subfolders, as their tracks are in the queue.
- If Max Playlist Size cut the folder short, the first subfolder that didn't fit completely comes next, from its first track.
- Previous goes to the folder before the one that was played.

## Step 3: the database

Rockbox never changes folder for a database playlist (`tagtree_play_folder()` creates it without a folder), and its manual
says the setting only works from the file browser. Folkbox does it by accident, because database tracks carry their folder.

- **Carry on** when the tracks are one album and include every track of the folder or folders they are in. The next *folder*
  follows, not the next album in the database's order.
- **Stop** for one song out of a larger folder, and for artist, genre, search and smart playlist lists.
- The test (`wholeAlbumFolder()`) runs where database tracks are played, and passes the folder as in step 2. It looks at the
  tracks, not the screen: a genre or artist list that is exactly one whole album counts as that album.
- Every start from a folder now passes its folder, single folders too, and the player no longer guesses from the tracks. A
  playlist without a passed folder stops at its end.
- A single file started with "Play" in the Files tab's Playing Next menu also stops: one song was asked for. Tapping a file
  still plays its whole folder.

## Tests

- Unit tests for the choice of next folder: one queued album, the next album queued, part of the next album queued, all
  folders covered, wrap-round, subfolders, and the Previous direction.
- Unit tests for the database test in step 3: whole album, two discs, one song, a genre list.
- A saved playlist with and without the new fields, on the emulator: `PlaybackMemory` needs Android, so no unit test.
- On the emulator, with Repeat off: the reported case for both Yes and Random; a restart in mid-queue; Previous on the first
  track before and after adding tracks; tracks added while the folder search runs.
- `scripts/check.sh`.

## Documents

- `docs/DIFFERENCES.md`: rewrite the Auto-Change Directory entry with each step.
- `docs/manual/07-settings.md`: say that queued tracks play first and the folders then carry on.
- `CHANGELOG.md`: a line under Next release.
- `docs/ROADMAP.md`: link this plan.

## Search time

Measured on the emulator from Next on the last track to the new folder. The search used to list every folder in the library
first: 2.3 s with 500 folders, 12 to 13 s with 3000. Since 2026-12-29 it lists folders only as it gets to them, in the same
order, and Random lists only the folders it picks: 0.1 to 0.2 s with 3000 folders. A long run of folders without music still
takes time (4 s for 2500 of them). Tracks added meanwhile end the search and play.

An SD card in a phone has not been measured. If a gap is heard there, the search could start during the last track.

## Decided

A single song from search stops at its end (2026-12-29). It used to lead into the next folder. If that turns out to be missed,
the song could carry on with the rest of its own folder.
