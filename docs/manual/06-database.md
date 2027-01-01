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

Afterwards, **Update Now** (it asks first in Classic) reads only new and changed files and drops
missing ones. After updating Folkbox from 1.15.0 or
older, one *Update Now* reads every file again, to add comments and works
(the grouping tag); ratings and play counts stay. Turn on **Auto Update** to update the database each time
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

- Give it a **name**.
- **Include songs that match** holds one or more groups. A song is in the
  playlist when it passes every condition of at least one group, so two
  groups mean "this or that". **Add condition** adds to a group, and **Add
  another group** starts a new one.
- Each condition is a field, a test and a value. Text fields (title, artist,
  album artist, album, genre, composer, comment, work, file path) can be tested with *is*,
  *is not*, *contains*, *does not contain*, *starts with*, *does not start
  with*, *ends with*, *does not end with*, *is one of* and *is not one of*
  (values separated by `|`, such as `Folk|Jazz`). Number fields (rating in
  stars, play count, autoscore, year, bitrate, scans since added) can be
  tested with *is*, *is not*, *more than*, *at least*, *less than* and *at
  most*. Length takes minutes and seconds, such as `3:30`. For one file
  type, use "file path ends with `.flac`". *Work* is the grouping tag, or the
  title for a song without one, as in Rockbox.
- When a group has a rating condition, **Include unrated songs** lets in
  songs with no rating too, as long as they pass the group's other
  conditions.
- **Leave out songs that match any of these** takes out songs that pass any
  one of its rules, whichever group let them in.
- **Order** sorts by a field (artist, album artist, album, title, genre,
  composer, year, length, rating, play count, autoscore, last played, when
  added) in either direction, or **Random**. **Limit** keeps only the first
  so many tracks. With **Random**, the limit picks that many tracks at
  random from everything that matches, drawn again each time you open the
  playlist.

Rockbox allows 32 rules in one entry, counting each "or". Leave-out rules
count once per group, and *Include unrated songs* repeats each group that
has a rating, so the editor shows a warning and won't save past 32.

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
