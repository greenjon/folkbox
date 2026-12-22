# Search, song rows, menus and smart playlists: plan for 1.13

Status: **agreed 2026-12-22**. All four phases built the same day and checked on the emulator. These are ideas from Cantata (a desktop client for MPD, the Music Player
Daemon), fitted to a phone. Everything here is **Native only**. Classic keeps Rockbox's look and menus. The one exception
is smart playlists: they are still written as tagnavi entries, so Classic and Rockbox see the same playlists.

## Phase 1: search fields

Today Native search has one box. It matches songs on title or artist, albums on album name or artist, artists on name and
folders on folder name (`ui/nativeui/NativeSearch.kt`).

- **Scope chips** under the box, in one scrolling row: Any · Artist · Album · Title · Composer · Genre · Year · Folder ·
  File.
  - Any is the default and shows today's sections.
  - Any other chip searches that one field and shows one list. Artist, Album, Genre and Composer show matching
    entries. Title, Year and File show songs. Folder shows folders.
  - The chip is remembered for the session, not saved.
- **Any matches more fields.** Songs also match album, album artist, composer and genre. Albums also match album artist.
- **Year** matches the start of the year ("199" finds the nineties), not anywhere in it.
- **File** matches the whole path relative to the music folder, so "live/" or ".opus" work.
- The section caps (50 songs, 30 albums and so on) stay for Any. A single-field search shows up to 500, in a lazy list.
- TalkBack: each chip is a selectable item and says its state.
- DIFFERENCES: rewrite the search entry (around line 954). Rockbox asks for one tag at a time. Folkbox offers both one
  field and every field at once.

## Phase 2: song row fields

A grid of columns doesn't fit a phone in portrait. The useful part of Cantata's columns is choosing what each row shows.

- New setting **Song Rows** (`folkbox native song rows`) on the Native settings page. It has two parts:
  - **Second line:** any of artist, album, album artist, composer, genre and year, in a fixed order, joined with " · ".
    The default is artist and album, which is today's row.
  - **Right side:** one of None, Length, Track Number, Rating, Play Count, Year and Bitrate. The default is None.
- `TrackRow` (`ui/nativeui/NativeParts.kt`) reads the setting. Album and playlist pages keep their own layout: track
  number on the left, length on the right. The setting applies to search results, the Songs list, smart playlists and
  the queue.
- Rating and Play Count come from `Stats`, which is kept apart from `Track`. Look them up once per list, not per row.
- **Sort in search results:** a sort button on the single-field song list. It offers Relevance (matches at the start
  first), Title, Artist, Album, Year, Length, Rating and Play Count, each ascending or descending. This stands in for
  Cantata's clickable column headers.
- Later, not in 1.13: a real table with columns in landscape on wide screens.
- As built: the second line is one choice from eight combinations (Songs: Second Line), not a free pick of fields,
  because Native's settings have no multi-select kind; the right side is Songs: Right Side. Both are Native-only
  settings in Appearance › Song rows. The queue keeps its own lines (they are playing items, not database tracks),
  and Relevance became *As found* (the search's own order).

## Phase 3: menus on albums, artists and folders

Native has a track menu (`TrackMenuSheet`), but long-pressing an album tile, an artist row or a folder row does nothing.

- **One group menu** (a bottom sheet with a header of cover or icon, name and song count). It has these items:
  - Play (replaces the queue)
  - Shuffle
  - Play Next
  - Add to Queue
  - Insert Shuffled
  - Add to Playlist
  - Go to Artist (for albums)
  - Show in Folder (for albums whose songs are all in one folder)
  - Pin
- It opens from a long press on album tiles, artist rows, folder rows, genre and composer entries, and smart playlists in
  the Library list. It also opens from the "⋮" button on album and artist pages.
- Folders are added recursively, in the order the file browser shows them, as Rockbox's Playing Next does with a folder.
- **Track menu additions:**
  - **Play Now:** replace the queue with this one song.
  - **Insert Shuffled:** add the song at a random place in the queue. This is Rockbox's Insert Shuffled, which Classic
    already has.
  - **Rating:** a row of five stars, written to the database the same way the Now Playing stars are.
- Insert Shuffled and Play Now use the playlist calls Classic already uses (`insertNext` / `insertLast` and their
  shuffled variant). There is no new queue logic.
- DIFFERENCES: Native's menus differ from Rockbox's onplay menu. Note the group menu, and rating in the track menu.

## Phase 4: smart playlist gaps

Rockbox evaluates a tagnavi condition as groups joined by `|`, where each group is joined by `&`. `&` binds tighter, so
`a & b | c & d` means (a and b) or (c and d) (`tagcache.c`, `check_clauses`). Cantata's model maps onto this, so the
form can be richer without hand-editing tagnavi.

### Include and exclude

- The editor gets two lists, as Cantata has: **Include** and **Exclude**.
  - **Include:** a song matches if it matches *any* include rule.
  - **Exclude:** a song is dropped if it matches *any* exclude rule.
  - Each rule is one or more conditions that must all hold, for example "genre is one of Reggae|Dub" and "year at least
    1975".
- Written as tagnavi, every include rule gets the negation of each exclude condition, then the include rules are joined
  with `|`. For example: `genre @ "Reggae|Dub" & artist != "X" | genre ~ "Dub" & artist != "X"`.
  - An exclude rule with several conditions can't be negated into one `&` group, because `!(a & b)` is `!a | !b`.
    Exclude rules are therefore **one condition each**. Several exclude rules are fine.
  - Every operator has a negation in tagnavi (`!=`, `!~`, `!^`, `!$`, `!@`, and number operators flip), so a single
    condition can always be negated.
- **Limit:** Rockbox allows 32 clauses per entry (`TAGCACHE_MAX_CLAUSES`). The editor counts the clauses as you build
  and refuses to save past 32 with a short message.
- Existing playlists (all or any) read back as follows:
  - An All playlist becomes one include rule.
  - An Any playlist becomes one include rule per condition.
  - The "all or any" switch goes away.
- Reading back: the parser turns the `|` groups into include rules. As built, a comment line before the entry
  (`# folkbox "Name" exclude N unrated`) says how many clauses at the end of each group are leave-outs, and whether
  Include Unrated is on, because the condition alone can't tell an exclude from an "is not" rule. Hand-written
  entries outside the block stay read-only, as today.

### Include unrated

- A checkbox, **Include Unrated**, appears under any rating condition. It adds one more include group: the same
  conditions, with the rating condition replaced by `rating = "0"`.
- This counts against the 32 clauses.

### Length in seconds

- Length conditions take minutes and seconds (m:ss) and are written as Rockbox's `length` tag, in milliseconds.
  (Rockbox's `ls` is only the seconds part, 0 to 59, not the whole length in seconds.) Old `lm` rules still read
  back, as a field no longer offered for new rules.

### Order by any field

- Replace the fixed order list with a **field** and a **direction**:
  - Fields: artist, album artist, album, title, genre, composer, year, length, rating, play count, autoscore, last
    played, recently added, and Random.
  - Number fields keep the zero-padded `%format` and `%strip` trick.
  - Text fields put the field first in the format, for example `"%s · %s" album title`. Classic shows that line.
  - Descending is `%sort = "inverse"`, which Rockbox's `tagtree.c` already supports.
- Old orders read back as their field and direction. For example, "least played" is play count ascending.

### Not doable through tagnavi (stays in the roadmap)

- **Files added in the last N days** and **file modified:** tagnavi has no file-modified-time (mtime) match, and `entryage` counts
  scans.
- **Performer, original date and comment:** the scanner doesn't read these tags. Comment and grouping are already in the
  roadmap.
- **An "Any field" rule:** this could be written as an OR across fields. It costs one clause per field per include rule,
  so it is left out.

## Each phase

- Strings in `res/values` (English, with translations later, as the roadmap's 1.13 note says).
- Manual pages in `docs/manual/`. Run `scripts/manual_menu_tree.py` after Phase 2's setting.
- DIFFERENCES entries in the same change.
- Unit tests:
  - Phase 1: field matching.
  - Phase 2: building the second line.
  - Phase 4: writing and reading back include/exclude, negation, the clause count, and old files read back.
- `scripts/check.sh`, then `verify` on the emulator.

## Order

1 → 3 → 4 → 2. Search fields and the group menus are small and useful on their own. Smart playlists change how
`tagnavi_custom.config` is written, so they need the most testing. Song Rows is the least urgent and could slip past 1.13.
