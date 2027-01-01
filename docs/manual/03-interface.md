# 3. The interface

Folkbox has two interfaces:

- **Native**, a plain Android interface with tabs, an album grid, a
  Now Playing screen coloured from the album art, and settings regrouped
  into a few pages. New installs start in Native.
- **Classic**, Rockbox's own screens and menus, driven by touch, with
  Rockbox themes and the click wheel. Folkbox started out with this
  interface, so if you are upgrading from 1.11 or earlier you stay in Classic.
  Folkbox offers Native once.

To switch, use *Settings › Appearance › Interface* in Native, or *Settings
› Theme Settings › Folkbox › Interface* in Classic. Both interfaces play the
same music with the same settings, playlists, bookmarks and database, so you
can switch whenever you like.

The first part of this chapter describes Native. The rest, from
[Classic](#classic) on, describes Classic, as does most of the next chapter.

## Native

### Tabs

The bar at the bottom has four tabs: **Home**, **Library**, **Files** and
**Search**. On a tablet, or a phone turned sideways, the tabs are down the
left side instead. While something is loaded, a **mini-player** sits above
the tabs: tap it or swipe it up to open Now Playing, swipe it sideways for
the next or previous track, or use its play and next buttons.
Android's Back gesture goes back one step, then to the tab Folkbox starts
on, which is Home unless you choose another in *Settings › Appearance ›
Start Tab*.

The gear at the top (at the top of the side bar on a wide screen) opens
Settings.

### Home

- **Continue listening**: your recent bookmarks. Tap one to resume it.
- **Recently played** and **Recently added**: albums, newest first.
  *Recently played* needs *Settings › Library and files › Gather Runtime
  Data*.
- **Pinned**: folders, files, albums and settings you pinned, and your
  Shortcuts. They are the same list as Classic's
  [Shortcuts](#shortcuts), so a pin made in one interface shows in the
  other.
- **Plugins**: opens the plugin list (see [Plugins](08-plugins.md)).

The first time, Home asks you to choose your music folder, and the
Library asks you to build the database (see [Getting started](02-getting-started.md#first-start)).

### Library

The Library is built from the [database](06-database.md). The chips along
the top choose what it lists: **Albums** (a grid of covers), **Artists**,
**Songs**, **Genres**, **Composers**, **Years**, **Playlists**, **Top
rated**, **Unrated**, **Most played** and **Smart**. Tap an album for its tracks, with **Play** and
**Shuffle** buttons; tap an artist for their albums and songs. **Unrated**
lists every track without a rating, album by album, with the count at the
top: play it to work through what's left to rate (see [Rating a lot of
tracks](#rating-a-lot-of-tracks)). **Smart** lists your [smart
playlists](06-database.md#smart-playlists).

Pinch the album grid for smaller or larger covers (also *Settings ›
Appearance › Album Cover Size*). In a long list of albums, artists, songs,
genres or composers, a handle shows at the right edge while you scroll:
drag it to move fast, by letter.

### Files

Your music folder, as Folkbox sees it. Tap a folder to go in, and the path
at the top to go back up. **Play folder** and **Shuffle** play everything
in the folder; tapping a track plays the folder from that track, as in
Rockbox. The buttons at the top right pin the folder to Home and change the
music folder.

Folders show the album art of a track in them, once the database has been
built (*Settings › Library and files*); before that they show a folder
icon.

### Search

Type to search your music. With **Any** chosen (the first chip under the
box) the results are grouped into artists, albums, songs and folders. Songs
match on title, artist, album, album artist, composer or genre. Words that
start with what you typed come before words that only contain it, and matches in the title and artist
come first. A song found by something else, such as its composer, shows that
on its second line. The last
line, **Search settings for …**, looks for the same words in Settings.

The other chips search one field and show one list:

- **Artist**, **Album**, **Composer** and **Genre** list the matching
  entries. Tap one to open it.
- **Title** lists the matching songs.
- **Year** lists the songs whose year starts with what you typed, so
  `199` finds the nineties.
- **Folder** lists matching folders, which open in Files.
- **File** matches anywhere in a song's path from the music folder, such
  as `live/` or `.opus`.

A one-field search that lists songs has **Sort** above them: *As found*,
title, artist, album, year, length, rating or play count, and a button for
ascending or descending. The chip and the sort stay until you close Folkbox.

### Playing tracks

Playing an album, a folder or a song replaces the queue, as in Rockbox. If
the queue holds changes you would lose, Folkbox asks first (see *Warn When
Erasing Dynamic Playlist*).

Hold a track, or tap its ⋮, for the **track menu**. Its stars set the
track's rating, as on Now Playing. Then come *Play now* (only this song),
*Play next*, *Add to queue*, *Insert shuffled* (at a random place after
the playing song), *Add to playlist…*, *Go to album*, *Go to artist*,
*Show in folder*, *Pin*, *Track info* and *Delete file*.

You can also swipe a song in a list: to the **right** to play it next, to
the **left** to add it to the end of the queue. **Undo** takes it out again
for a few seconds. *Settings › Appearance › Swipe Songs to Queue* turns
this off. With TalkBack, both are in the song's actions.

Hold an album, an artist, a folder, a genre, a composer, a year or a smart
playlist, or tap the ⋮ on an album's or artist's page, for the **group
menu**: *Play*, *Shuffle*, *Play next*, *Add to queue*, *Insert shuffled*
(each song at a random place after the playing one) and *Add to
playlist…*. An album also has *Go to artist*. When all of a group's songs
are in one folder, there are also *Show in folder* and *Pin* (which pins
the folder). A folder takes in its subfolders too, in the order Files
plays them.

### Now Playing

Now Playing shows the cover, the title and artist, the format (for example
"MP3 · 44.1 kHz · 320 kbps"), the star rating, a seek bar and the controls:
shuffle, previous, play/pause, next and repeat. The repeat button steps
through Off, All and One; hold it for repeat-and-shuffle and A-B repeat.
Hold the shuffle button to choose what is mixed: songs, whole albums or
whole artists (see [Shuffle By](07-settings.md#playback-settings)). With *Settings › Appearance › Colours* set to
**Album**, this screen and the rest of the app take their colours from the
album art.

- Hold ⏮ or ⏭ to rewind or fast-forward, faster the longer you hold; the
  seek bar shows where you'll land.
- Tap the title to open the album, or the artist's name to open their page.
- **Stars**: tap a star to rate the track (a track needs to be in the
  database to be rated). Tap the same star again to clear it.
- **Gestures on the cover**: swipe sideways for the next or previous
  track, swipe up for the queue, double-tap to play or pause, hold for the
  track menu. Each one can be turned off in *Settings › Appearance › Now
  Playing*, the same settings Classic uses. Swiping sideways on the
  mini-player goes by the same setting as on the cover.
- **To close it**, swipe the cover or the line at the top down, or use Back.
  While lyrics show, swipe the line at the top.
- The buttons below the controls:
  - **Queue** opens the queue.
  - **Sound** opens the sound settings.
  - **Sleep** sets the sleep timer, and shows the time left while it runs.
    **End of this track** pauses when the playing track ends instead. Only
    one of them runs at a time: choosing either replaces the other.
  - **Lyrics** shows the track's lyrics in place of the cover, from an
    `.lrc` or `.txt` file beside it or from its tags (or, with Online Info
    on, from LRCLIB). Timed lyrics follow the music, and tapping a line
    jumps there.
  - **Rate** turns Rating Mode on and off (below).
  - **Bookmark** saves a bookmark at this point.

With [Online Info](09-advanced.md#online-info) on, a globe button at the
top opens the artist, album and song information.

Turn the phone sideways and the cover sits beside the controls. If they
don't all fit, they scroll.

#### Rating a lot of tracks

**Rate** puts five large keys in place of the stars, one for each rating
from 1 to 5 stars (1 *remove*, 3 *revisit*, 5 *keep*), with **Undo**, which
puts the last rating back. This is the Classic [Rater
layout](04-while-playing-screen.md#the-rater-layout) in Native, and it uses
the same two settings, in *Settings › Playback › Ratings* under **Rating
Mode**, both on by default:

- **Skip Rated Tracks**: ⏭, a swipe and the end of a track pass over tracks
  that already have a rating, so only unrated ones play. ⏮ doesn't, so you
  can go back and rate a track again. While it's on, *Minimum Stars* is
  ignored.
- **Next Track After Rating**: a rating moves on to the next track.

Tapping the key that's already lit keeps the rating; the stars' tap again
to clear doesn't apply here. After each rating Folkbox writes
`database_changelog.txt` to your music folder, as the Rater layout does.
Tracks must be in the database to be rated.

A quick way through a collection: open **Library › Unrated**, tap
**Play**, turn on **Rate** and tap a key for each track. The queue dims the
tracks that will be passed over and shows each track's stars. Rating Mode
stays on until you turn it off. It applies only in Native; Classic goes by
whether Rater is its While Playing Screen.

### Customize

You can choose what Now Playing, Home and the Library show, and in what
order. Open *Settings › Appearance › Customize*, or hold a button under Now
Playing's controls, a heading on Home, or a chip in the Library. Drag a
handle to move something, and use its switch to hide or show it. **Reset to
default** puts the open tab back as it was. With TalkBack, moving up and
down are in each row's actions.

- **Now Playing**: the buttons below the controls. The ones you hide are in
  the ⋮ menu instead.
- **Home**: its sections.
- **Library**: its lists. One always stays (Playlists doesn't count, as it opens
  a screen of its own).

### The queue

The queue is the current playlist. The playing track is highlighted. Drag
the handle on the left of a track to move it; hold it near the top or
bottom to scroll. To remove a track,
swipe it to the left (**Undo** brings it back for a few seconds) or use its
menu. The playing track can't be removed. **Save as playlist** saves the queue to the Playlist
Catalogue, and **Clear queue** empties it (after asking).

A rated track shows its stars. Tracks that ⏭ and the end of a track will
pass over, because of *Minimum Stars* or Rating Mode's *Skip Rated
Tracks*, are dimmed; tapping one still plays it.

### Settings

Native shows Rockbox's settings in nine groups: Sound, Playback, Queue and
playlists, Library and files, Appearance, Sleep and resume, Language and
voice, Backup and system, and Classic interface. The search box at the top
finds a setting by its name, including its Rockbox name, and shows where it
lives in Rockbox's menus. Settings that have no effect with the current
choices are hidden, and a setting that depends on another is shown below
it.

Some screens, such as the equalizer, the colour pickers, the plugins and
the playlist catalogue, open in Classic's look.

Native has a few settings of its own, in *Appearance*:

- **Colours**:
  - **System** (the default): your wallpaper's colours (Android 12 and
    later; older phones get Folkbox green), light or dark as the system is.
  - **Album**: the colours of the playing track's album art, all through
    the app, changing with each album. Light or dark as the system is.
    Without a cover it looks like System.
  - **Light** and **Dark**: Folkbox green, always light or always dark.
    These don't change with the wallpaper or the music.
- **Pure black**: a black background in dark mode, for OLED screens.
- **Songs: second line**: what shows under a song's title in Search, the
  Songs list, smart playlists and the other song lists: *Artist · Album*
  (the default), *Artist*, *Artist · Year*, *Album · Year*, *Album artist ·
  Album*, *Composer · Album*, *Genre · Year* or *Artist · Album · Year*.
- **Songs: right side**: one more detail on the right of each song:
  *Nothing* (the default), *Length*, *Track number*, *Rating* (as stars),
  *Play count*, *Year* or *Bitrate*. An album's page keeps its own track
  numbers and lengths.
- **List Rows**: *Compact* makes song rows lower, so more of them fit.
- **Start Tab**: the tab Folkbox opens on.
- **Now Playing: Stars**, **Format Line** and **Playing From**: turn off
  what you don't want on Now Playing. Rating Mode's keys show even with
  the stars off, and the track menu always has the stars.
- **Open Now Playing When a Song Starts**: turn it off to stay in the list
  when you play something. The mini-player shows what's playing.

Classic's look settings, such as Rockbox themes, the click wheel and
panels, are under *Classic interface*. They have no effect in Native.

## Classic

Rockbox players are driven with buttons: up, down, select, back, menu.
Classic keeps Rockbox's screens and menus but drives them by touch.

## Touch basics

| Rockbox does this with a button | In Folkbox |
|---|---|
| Move the cursor and select | Tap the line |
| Open the context menu (*Context* button) | Hold the line |
| Go back | Android's Back gesture or button, or the ‹ in the title bar |
| Change a value | Tap the setting, then tap the new value |
| Repeat a step (+/−) | Hold the button; it repeats |
| Jump to the playing screen (*WPS* button) | The mini-player at the bottom of the screen |

The line you last chose stays highlighted with the gold bar (the *line
selector*). When *Haptic Feedback* is on (*Settings › Theme Settings ›
Folkbox*), the phone gives a short buzz on long-presses, gestures and each
step of a held button.

## The main menu

Classic opens on Rockbox's main menu:

- **Recent Bookmarks**: shown only when there are some (see
  [Bookmarks](05-playlists-and-bookmarks.md#bookmarks)).
- **Files**: the file browser.
- **Database**: browse by tags (see [The database](06-database.md)).
- **Now Playing** (or **Resume Playback** when nothing is loaded): the While
  Playing Screen. While something is loaded, the line also shows its title.
- **Settings**: Rockbox's settings menu (see [Settings](07-settings.md)).
- **Playlists**: the Playlist Catalogue.
- **Plugins** (see [Plugins](08-plugins.md)).
- **System**: Folkbox Info (version, music folder, storage and battery),
  Credits, Running Time, Legal Notices and About Folkbox (with links to
  the Folkbox website and to a donation page).
- **Shortcuts** (see [Shortcuts](#shortcuts)).

The order of these, and which are shown, can be changed in *Settings › Main
Menu*: tap an item to turn it on or off, hold it to move it up or down.
*Settings* is always shown.

## Lists

Every menu and browser is a list.

- **Scroll bar.** On a long list a thin bar on the right shows where you
  are. Drag its thumb to move quickly through the list. While you drag, a
  bubble shows the first letter of the top line in Files, the Database and
  the Playlist Catalogue, and the line number elsewhere. Turning the click
  wheel fast shows the same bubble for the selected line. *Settings › Theme
  Settings › Status-/Scrollbar › Scroll Bar* puts it on the left, on the
  right or turns it off; *Scroll Bar Width* sets how thick it is.
- **Icons.** *Theme Settings › Show Icons* turns the icons in front of each
  line on and off.

## Panels

*Settings › Theme Settings › Folkbox › Panels* puts a panel below the
screen (beside it in landscape, on the side *Panel Side in Landscape*
picks). Tick the panels you want:

- **Click Wheel**: see [The click wheel](#the-click-wheel) below.
- **Playlist**: the current playlist. Tap a track to play it; long press
  for its menu in the playlist viewer. Swipe a line left to remove it, or
  drag its ≡ handle to move it, as in the viewer. It follows the track
  playing, unless you've scrolled away.

With both ticked, a strip of dots sits between the screen and the panel on
the While Playing Screen: tap a dot or swipe the strip to switch. Folkbox
remembers the one you chose. Other screens show the click wheel if it's
ticked, otherwise no panel.

With a Rockbox theme, the theme's shape decides how much room the panel
gets. The theme takes the full width upright, or the full height in
landscape, and the panel gets what's left (never so little that the click
wheel's keys get hard to hit):

| Theme | Upright | Landscape |
|---|---|---|
| Wide, such as 320×240 | large panel | small panel |
| Tall, such as 240×320 | small panel | large panel |

*Browse Theme Files* says which each theme leaves, the way you're holding
the phone. For a theme that comes in several sizes, tap it there once
it's in use to choose its **Size** (or long press it at any time). Upright and landscape each remember their own choice, and
both start with 320×240, the iPod Video's size, if the theme has it.

## The click wheel

*Settings › Theme Settings › Folkbox › Panels › Click Wheel* puts a scroll
wheel below the screen (beside it in landscape), worked as Rockbox works an
iPod. Touch still works everywhere.

- **Turn the ring** to move the cursor through a list. Turn fast and it
  speeds up. On the While Playing Screen the ring sets the volume.
- **Select** (the middle): open the line under the cursor. Hold it for the
  line's context menu. On the While Playing Screen, Select goes back to
  browsing, and holding it opens the context menu.
- **Menu** (top): to the main menu; from the main menu, back where you
  were. Hold it for the Quick Screen.
- **Left**: back. On the While Playing Screen, the previous track; hold it
  to rewind.
- **Right**: open, like Select. On the While Playing Screen, the next track;
  hold it to fast-forward.
- **Play** (bottom): play or pause on the While Playing Screen; elsewhere it
  opens the While Playing Screen. Hold it to stop.
- **Q** and **C** (the corners above the wheel): the Quick Screen and the
  context menu, the same as holding Menu or Select.

With the wheel on, the While Playing Screen leaves out its own previous and
next buttons.

Other screens follow their Rockbox keys:

- **Setting values**: turn to the value, Select to keep it, Menu or Left to
  leave it as it was.
- **Quick Screen**: Menu, Left, Right and Play change the item on that
  side; the ring sets the volume; Select leaves; holding Select opens
  Shortcuts.
- **Yes/No questions**: Select is Yes; anything else is No.
- **Graphical EQ**: Left and Right pick the band, the ring changes it,
  Select switches between gain, frequency and Q, Menu leaves.
- **Colour Picker**: Left and Right pick red, green or blue, the ring
  changes it, Select keeps the colour, Menu leaves it as it was.
- **Pitch**: the ring changes the pitch (held turns in bigger steps), Left
  and Right nudge it while held (with Timestretch on they make it slower
  and faster instead), Play switches between percent and semitones, hold
  Select to reset, Select or Menu leaves.
- **Bookmarks**: hold Menu to delete the bookmark under the cursor (it asks
  first).
- **Playlist viewer**: hold Select on a track for Remove and Move; after
  Move, Select drops the track at the cursor and Left cancels.
- **Alarm Clock**: the ring and Play change the hours or minutes, Left and
  Right switch between them, Select sets the alarm, Menu leaves.
- **LRC Player**: as on the While Playing Screen; Menu opens its menu.

A touch on a button counts once you hold still for a moment or lift your
finger; if your thumb moves first, it turns the ring instead.
*Settings › General Settings › Display › Scrolling › List Wraparound*
decides whether a list goes round from the last line to the first.
With *Voice Menus* on, each line is spoken as the cursor reaches it.
The wheel is hidden while TalkBack is on.

## The mini-player

While something is loaded, a strip at the bottom of the list screens shows
the track's art, title and artist, a thin progress line and a play/pause
button. Tap the strip, or swipe up from it, to open the While Playing
Screen. Tap play/pause to pause or play, and hold it to stop.

Rockbox's *Status Bar* setting (*Theme Settings › Status-/Scrollbar*)
places it: **Bottom** (the default), **Top**, or **Off**. With it off, the
Files and Database title bars get a ▶ button that opens the playing screen.

It's hidden on screens that already show the track: the While Playing
Screen, the album art viewer and the LRC Player.

## The title bar

Each screen has a title bar with ‹ (back), the title, and sometimes buttons
on the right. *Theme Settings › Folkbox › Navigation at Bottom* moves it to
the bottom of the screen, just above the mini-player, so it can be reached
with one thumb.

## The file browser (Files)

**Files** shows your music folder as Rockbox's file browser does. Tap a
folder to open it and tap a track to play it. Playing a track plays its
folder from that track, replacing the current playlist (Rockbox asks first
if you've changed the current playlist; see *Warn When Erasing Dynamic
Playlist*).

What happens when you tap other files:

| File | What it does |
|---|---|
| Audio | Plays its folder from there |
| `.m3u`, `.m3u8` | Shows the playlist's tracks: *Play* plays it from the top, a track plays it from there |
| `.cue` | Shows the cuesheet's tracks |
| `.cfg` | Loads the settings in it |
| `.bmark` | Lists its bookmarks |
| `.lrc`, `.lrc8`, `.snc` | Opens the LRC Player |
| Anything else | Nothing (Rockbox's image and text viewers aren't ported) |

**The title** shows where you are, following *General Settings › File View
› Show Path*:

- **Current Directory Only** (the default): the folder's name with a ▾. Tap
  it for a list of the folders above, nearest first, and tap one to jump
  there.
- **Full Path**: every folder from the top down. Tap any of them to go
  back up to it.
- **Off**: just "Files".

**The menu button** in the title bar is Folkbox's own folder menu: Playing
Next on the whole folder, Paste, Create Directory, and Change Music Folder.

The other *File View* settings work as in Rockbox: sorting (case, folders,
files, numbers), *Show Files* (Music, Supported, All…), *Show Filename
Extensions*, *Follow Playlist* (the browser opens at the playing track) and
*Always remember last folder*.

## Context menus

Hold any track, folder or playlist to open its context menu, Rockbox's
`onplay` menu:

- **Playing Next…** (see [Playlists](05-playlists-and-bookmarks.md))
- **Add to Playlist…**
- **Bookmarks** (for a folder or playlist)
- **Rename, Cut, Copy, Paste, Delete, Create Directory** (file operations
  in your music folder)
- **Properties**, **Show Track Info**
- **Online Info** (for a track, with [Online
  Info](09-advanced.md#online-info) on)
- **Open With…** hands the file to another Android app.
- **Set As…** Start Directory or Playlist Directory
- **Add to Shortcuts**: a shortcut to a track or playlist plays it, one to
  anything else opens the folder it's in

Pasting a folder onto one with the same name merges the two, as in Rockbox;
it won't paste a folder into itself. Pasting over a file keeps the old one
until the new one is safely on the card, so there must be room for both.

Not every item appears for every kind of file, as in Rockbox.

Holding a **setting** in the Settings menu gives Rockbox's setting menu:
*Reset Setting*, put it on the Quick Screen (top, left, bottom or right),
*Add Current to Shortcuts* (a shortcut that sets this value) and *Add to
Shortcuts* (a shortcut to the setting).

## Quick Screen

The Quick Screen gives four settings at a touch: by default *Shuffle* on the
left and *Repeat* on the right. Open it from the While Playing Screen's
pop-up (the **Q** button). As with Rockbox's touchscreen Quick Screen, tap
the top, left, right or bottom third of the screen to step that setting
(top and right go to the next value, left and bottom to the previous). Tap
the middle to leave.

Any setting that can go on the Quick Screen can be put there by holding it
in the Settings menu. With *General Settings › System › Use Shortcuts Menu
Instead of Quick Screen* on, the **Q** button opens Shortcuts instead.

## Shortcuts

*Shortcuts* (main menu) is Rockbox's shortcuts menu, saved in Rockbox's
`shortcuts.txt` format. Add files and folders with *Add to Shortcuts* in
their context menu, and settings with a long-press in the Settings menu.
Tap a shortcut to use it; hold it to delete it.
