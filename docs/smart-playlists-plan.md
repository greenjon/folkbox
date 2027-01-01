# Smart playlists editor

Agreed 2026-12-22. A Native form for Rockbox's database filters, so a smart playlist is an ordinary `tagnavi` entry that
Classic and a real Rockbox player both show.

## Where they live

- Smart playlists are written to `tagnavi_custom.config` at the top of the music folder. Rockbox's stock `tagnavi.config`
  includes that file (`%include "/.rockbox/tagnavi_custom.config"`), and its root menu has a **Custom menu** entry that
  opens the menu with id `custom`.
- Folkbox writes inside one block, between `# >>> Folkbox smart playlists` and `# <<< Folkbox smart playlists`. Lines
  outside the block are kept byte for byte, so hand-written entries survive. The block goes at the end of the file.
- Each playlist is one `%format "fmt_folkbox_N"` line (order and limit) plus one entry in the `custom` menu:
  `"Name" -> title = "fmt_folkbox_N" ? rating >= "8" & playcount < "3"`.
- Native reads the block back to list and edit the playlists. There is no second copy elsewhere.
- After a save, the database menus are read again the next time Classic's database opens (as if `%reload` had run).

## Rules

- Text fields: title, artist, album artist, album, genre, composer, file path. Operators: is, is not, contains, does not
  contain, starts with, ends with, is one of (values separated by `|`). A file type is "file path ends with .flac".
- Number fields: rating (stars, written as Rockbox's 0–10), play count, autoscore, year, length in minutes (`lm`), bitrate,
  scans since added (`entryage`). Operators: is, is not, more than, at least, less than, at most.
- Match all rules (`&`) or any rule (`|`). Rockbox can mix the two, but the form doesn't. (Replaced on 2026-12-22 by
  include groups, leave-out rules and Include Unrated: see `docs/search-and-menus-plan.md`, Phase 4.)
- Values can't be empty: in tagnavi an empty value means "ask the user". Double quotes are removed, because tagnavi has
  no way to escape them.

## Order and limit

`%format` sorts by the formatted line, so the order is a zero-padded number in front of the line, removed with `%strip`:
the same trick as the stock "Recently played tracks". Orders: artist and title, highest rated, most played, least
played, recently played, least recently played, highest autoscore, newest year, oldest year, most recently added.
A limit is `%limit`. Random (added 2026-12-22) is a Shuffle Songs entry (`~>`); Native draws the limit at random from
all matches.

## Native

- A **Smart** chip in the Library lists the playlists, with **New smart playlist** at the top.
- A playlist's page lists its tracks, with Play and Shuffle, **Edit**, and **Save as Playlist** (Classic's Add to
  Playlist screen, with the name filled in).
- The editor has the name, all or any, the rules, order and limit, a live count of matching songs, Save and Delete.

## Later (in the roadmap)

- Date rules ("played in the last 30 days", "added this month"): `lastplayed` is a serial number and `entryage` counts
  scans, not days.
- The `comment` and `grouping` tags: built 2026-12-31 (*Comment* and *Work* in the editor).
- Editing hand-written entries. (Mixing all and any came with include groups, 2026-12-22.)
