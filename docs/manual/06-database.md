# 6. The database

The database lets you browse your music by its tags instead of by folder:
by artist, album, genre, year and so on. Its menus are Rockbox's own,
read from Rockbox's `tagnavi.config`, and the tags are read with Rockbox's
metadata parser, so the menus match what a Rockbox player shows.

## Building it

The database starts empty. Open **Database** from the main menu and tap
**Initialize Now** (also in *Settings › General Settings › Database*).
Folkbox reads every audio file in your music folder. The scan:

- shows its progress at the top of the Database screen,
- keeps running if you leave the screen,
- saves as it goes, so if Folkbox is closed partway it carries on at the
  next start without reading the same files again,
- leaves the old database in use until it finishes.

Afterwards, **Update Now** reads only new and changed files and drops
missing ones. Turn on **Auto Update** to update the database each time
Folkbox starts. **Initialize Now** starts again from nothing and loses the
runtime data (below), so it asks for confirmation first; Update Now keeps
it. If a folder can't be read during a scan (for example the card was
removed), the scan stops, the old database is kept and the Database screen
says so.

## Browsing

The Database menu is Rockbox's:

- **Album Artist**, **Artist**, **Album**, **Genre**, **Year**,
  **Composer**: each opens a list of values, then albums, then tracks.
- **First Letter**: album artists, artists, albums or tracks by their first letter.
- **Tracks by**, **Search**: ask for a value (type it), then show the
  matches.
- **Shuffle Songs**: every track, shuffled.
- **User Rating**, **Recently Added**, **Playback History** (most played,
  recently played, never played, favourite artists and albums, forgotten
  favourites and more), **Same as currently played
  track**.

At the top of every list of values are **[All tracks]** (everything in the
list) and **[Random]** (a random value). Album lists also have **All
tracks sorted by album**. Tap a track to play the list it's
in from there. Hold anything for its context menu, including *Playing
Next…* to add a whole artist or album to the current playlist, and *Show in
Files*.

Tags without a text encoding are read with *General Settings › Display ›
Default Codepage*.

## Runtime data and ratings

With **Gather Runtime Data** on (*General Settings › Database*), the
database keeps Rockbox's statistics for each track:

- **play count**: a play counts after 15 seconds,
- **rating**: 0 to 10,
- **play time**, **last played**,
- **autoscore**: how much of the track you usually listen to.

These fill the *Playback History* and *User Rating* menus. Set a track's
rating with **Set Song Rating** in its context menu (WPS or browser), or
quickly, a star at a time, with the [Rater layout](04-while-playing-screen.md#the-rater-layout)
of the While Playing Screen.

If a file moves or is renamed, *Update Now* finds it again by its file name
and tags and keeps its statistics, as Rockbox does.

## Export and Import Modifications

*Export Modifications* writes the runtime data to `database_changelog.txt`
at the top of your music folder, in Rockbox's format: one line per track
with its file name, rating, play count, last played and so on. *Import
Modifications* reads such a file back.

Use them to carry ratings and play counts between Folkbox and a Rockbox
player (the paths match when the music sits at the same path on both, such
as `/Music/...`), or for your own scripts to read. The Rater layout writes
this file after every rating.

## Your own menus

The database menus are written in Rockbox's `tagnavi` language, and you can
add your own as in Rockbox. Rockbox keeps these files in `/.rockbox/`;
Folkbox looks for them at the top of your music folder:

- **`tagnavi_custom.config`** adds menus to the stock ones. Start it with
  `%menu_start "custom" "My menus"` and it appears as the **Custom menu**
  item of the Database's main menu. The item is hidden while the file is
  missing.
- **`tagnavi_user.config`** replaces the stock menus completely. Copy
  Rockbox's own `tagnavi.config` as a starting point, or add to it with
  `%include "/.rockbox/tagnavi.config"`.

Folkbox reads them the first time you open the Database after it starts.
To see an edit without restarting Folkbox, add a menu entry such as
`"Reload menus" -> %reload` and pick it, as in Rockbox.

## Smart playlists

A smart playlist is a list of tracks picked by rules, such as "rating at
least 4 stars and play count less than 3". In Native, open the Library's
**Smart** chip and tap **New smart playlist**:

- Give it a **name**, and choose whether a track must pass **all rules**
  or **any rule**.
- Each rule is a field, a test and a value. Text fields (title, artist,
  album artist, album, genre, composer, file path) can be tested with *is*,
  *is not*, *contains*, *does not contain*, *starts with*, *ends with* and
  *is one of* (values separated by `|`, such as `Folk|Jazz`). Number fields
  (rating in stars, play count, autoscore, year, length in minutes, bitrate,
  scans since added) can be tested with *is*, *is not*, *more than*, *at
  least*, *less than* and *at most*. For one file type, use "file path ends
  with `.flac`".
- **Order** sorts the list (artist and title, highest rated, most played,
  least played, recently played, least recently played, highest autoscore,
  newest or oldest year, recently added, random), and **Limit** keeps only
  the first so many tracks. With **random**, the limit picks that many tracks
  at random from everything that matches, drawn again each time you open
  the playlist.

The editor shows how many songs match as you go. A smart playlist's page has
**Play** and **Shuffle**, **Edit**, and the save button, which writes the
tracks as they are now to an ordinary playlist.

Smart playlists are saved as ordinary database menu entries in
`tagnavi_custom.config` at the top of your music folder, so Classic's
**Database › Custom menu** lists them too, and so does a Rockbox player that
has the same file in `/.rockbox/`. Folkbox only changes the lines between
`# >>> Folkbox smart playlists` and `# <<< Folkbox smart playlists`; menus you
wrote yourself in the same file are kept. Edit smart playlists in Folkbox,
because changes made by hand inside those lines are lost at the next save.

Rockbox's database has no dates, so there are no rules such as "played in the
last month": *recently played* is an order, and *scans since added* counts
database updates, not days. A random smart playlist is written as Rockbox's
*Shuffle Songs* kind of entry, so picking it in Classic's Custom menu plays
it shuffled at once; there the limit takes the first tracks by artist and
title before shuffling, as in Rockbox.
If you use your own `tagnavi_user.config`, it needs
`%include "/.rockbox/tagnavi_custom.config"` for Classic to show them.
