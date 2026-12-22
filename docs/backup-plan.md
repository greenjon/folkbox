# Backup and restore

Status: built 2026-12-22. Roadmap item under 1.13.

## Goal

One step that saves everything a user would hate to lose (settings, ratings
and play counts, playlists, bookmarks) to a file they keep off the phone,
and one step that brings it back. The test phone once lost a 374-track
playlist for good; a backup would have saved it.

## Decisions

- **Only Rockbox's formats.** The `.zip` holds `config.cfg`, the theme-size
  (`theme-*.cfg`) and per-output (`sound-*.cfg`) settings, the plugins'
  `.cfg` files, `shortcuts.txt`, `most-recent.bmark` and `bookmarks/*.bmark`,
  the playback logs, a `database_changelog.txt` exported at backup time, the
  Playlist Catalogue's playlists under `Playlists/` (with subfolders), and the
  playing queue as `current_playlist.m3u8`. Folkbox's own files (the tag
  database, `resume_playlist.json`) stay out: the changelog and the playlist
  cover what's in them that matters.
- **Restore never overwrites a playlist.** Settings, bookmarks and shortcuts
  are replaced by the backup's (they are a snapshot). Playlists and playback
  logs are only added where there's none of that name. Ratings and play
  counts go through Import Modifications, which keeps tracks changed since
  the last scan as they are, as Rockbox does.
- **Settings restore = Reset Settings, then load the backup's `config.cfg`**,
  since `config.cfg` lists only changed settings.
- **It asks first**, then the file picker. Afterwards a message says how many
  tracks got ratings and play counts and how many playlists were added, and
  says to scan first when there's no database yet.
- **Where:** the end of Settings › Manage Settings in Classic, and System ›
  Manage Settings in Native. English text only for now.
- Restore reads only the names Folkbox writes (`Backup.restorable`), so a
  hand-made or damaged ZIP can't write outside Folkbox's folders.

## Later (in the roadmap)

Automatic backups; restoring the queue as the queue; choosing what to
restore; ratings for tracks changed since the last scan.
