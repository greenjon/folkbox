# Online Info: plan

Status: **agreed and built 2026-12-21** (phases 1–6), checked on the emulator. Not released yet.

Cantata-style information about what is playing: an artist's biography, an album's story, a song's background, and
lyrics fetched when none are on the phone. Rockbox has none of this (it never goes online), so the whole feature is a
difference from Rockbox and goes in `docs/DIFFERENCES.md`.

## Decisions

- **One setting, Online Info, off by default.** Nothing goes online until it is turned on. Its help text says what is
  sent (artist, album and track names, and the track's length) and to whom. With it off, Folkbox behaves exactly as it
  does today. The `INTERNET` permission ships to everyone, because the F-Droid and GitHub APKs are the same build
  (`docs/update-check-plan.md`).
- **Open services only:**
  - [LRCLIB](https://lrclib.net) for lyrics, synced where it has them.
  - [MusicBrainz](https://musicbrainz.org) to identify the artist, album and song. The track's MusicBrainz ID is used
    when its tags have one.
  - [Wikidata](https://www.wikidata.org) to go from a MusicBrainz entry to its Wikipedia article in the app's
    language, falling back to English.
  - [Wikipedia](https://www.wikipedia.org) for the text: an article's introduction, as plain text.
  - No Last.fm, Discogs or lyrics sites that need keys or scraping. That keeps us clear of F-Droid's NonFreeNet
    anti-feature, and no API keys go in the source.
- **Credit every source on screen.** Wikipedia text is CC BY-SA, so it shows "From Wikipedia" with a link to the
  article. The other sources get a line each: "Data from MusicBrainz" and "Lyrics from LRCLIB".
- **Lyrics found on the phone win.** Online lyrics are used only when lrcplayer's own search (files next to the track,
  then tags) finds nothing. Fetched lyrics are cached in Folkbox's own storage as `.lrc` text. Nothing is written into
  the music folder.
- **Cache everything,** misses too, in `files/online/`, so a track is looked up once. Entries last 30 days, and misses
  last 7 days. Clear Online Cache, at the bottom of the info screen, empties it.
- **Be polite:** at most one MusicBrainz request a second (their rule), a User-Agent naming Folkbox, its version and
  its website, HTTPS only, and a 10 s timeout. Lookups happen only when a screen asks for them (the Info screen, or
  lyrics shown), never in the background.
- **No new libraries.** `HttpURLConnection` and a small JSON reader of our own. That keeps the build reproducible and
  the code plain JVM for the desktop port (`docs/desktop-plan.md`).

## Phases

1. **Foundation.**
   - The Online Info setting: `folkbox online info`. It goes in the Classic Folkbox menu and in Native Settings ›
     Library › Online Info.
   - The `INTERNET` permission.
   - `online/Http.kt` (requests, User-Agent, MusicBrainz rate limit), `online/Json.kt` (reader) and
     `online/OnlineCache.kt`.
   - Clear Online Cache (on the info screen: Native Settings has no place for an action that isn't Rockbox's).
2. **Lyrics.**
   - `online/Lrclib.kt`: `/api/get` with artist, title, album and duration, then `/api/search` if that finds nothing.
     Synced lyrics are preferred, plain lyrics are the fallback.
   - `findLyrics()` asks it last, so the LRC Player plugin and Native's lyrics pane both get it.
   - The pane says where the lyrics came from.
3. **Info data.** `online/MusicInfo.kt` returns artist, album and track info. Each part is optional:
   - **Artist:** MusicBrainz (type, area, active years, tags), then the Wikipedia introduction.
   - **Album:** release group (first release date, type), then the Wikipedia introduction.
   - **Track:** recording (first release, length), then its work (composers, lyricists), then the work's Wikipedia
     introduction.
4. **Native interface.**
   - A globe button in Now Playing's header (the row of extras had no room for a sixth).
   - Info in the track menu.
   - An About line on artist and album pages.
   - All of these open an Info sheet with Artist, Album and Track tabs.
   - When the setting is off, these entry points are hidden.
5. **Classic interface.**
   - Online Info in the While Playing context menu and in the file context menu for audio files.
   - It opens a Rockbox-style list screen with wrapped text in three sections.
   - It shows only when the setting is on.
6. **Docs and strings.**
   - `docs/DIFFERENCES.md`.
   - The manual (settings, the Info screen, LRC Player), and regenerate the menu tree.
   - README privacy line.
   - Machine translations of the new strings into every language the app has.

## Later (not in this plan)

- A "Save to music folder" action that writes fetched lyrics next to the track as `.lrc`, where Rockbox would find
  them too.
- Album art from the Cover Art Archive, when a track has none.
- Similar artists (MusicBrainz relationships) as links into the library.

## Built notes

- Titles with bracketed notes ("Song (Live)", "The Killing Moon (Originally Performed by …)") are searched again
  without them, for lyrics and for the song.
- Names are compared without case, accents or punctuation, so "Bande A' Part" matches "Bande à Part".
- MusicBrainz's search answered 503 ("busy") on and off on 2026-12-21; lookups by ID kept working. Folkbox retries
  once after 2 s, then shows "Couldn't connect" with Try Again. Failures are not cached.

## Risks

- **Matching.** Name searches can pick the wrong artist (a common name) or album. Mitigations:
  - Use MusicBrainz IDs from tags when present.
  - Require a high search score.
  - Prefer the match whose name equals the tag's name, ignoring case.
- **F-Droid review.** The listing will show the new permission. All the services are free and open, so no
  anti-feature is expected, but the reviewer decides. Mention it in the release notes.
