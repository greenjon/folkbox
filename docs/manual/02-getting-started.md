# 2. Getting started

## What you need

- An Android phone or tablet running Android 9 or later. The app is built
  for arm64 (nearly every phone) and x86_64.
- Music files on the phone's storage or SD card, in folders. Folkbox plays
  what it finds in the folder you give it; it doesn't use Android's media
  library.

## Installing

Folkbox isn't on Google Play. Download the APK from the
[Releases page](https://github.com/greenjon/folkbox/releases) (the file
called `folkbox-v….apk`), open it on the phone, and allow your browser or
file manager to install apps when Android asks.

**Updating:** install the new APK over the old one. Your settings,
playlists, bookmarks and database are kept. Every release is signed with
the same key, so Android accepts it as an update. A build you made yourself
is signed with a different key; Android won't install it over a release (or
the other way round) until the old one is uninstalled, and uninstalling
deletes Folkbox's data.

## First start

The first time Folkbox opens, it shows the Native interface's Home tab and
nothing is playing. (Folkbox also has a Classic interface with Rockbox's own
menus: see [The interface](03-interface.md). Where the steps below differ
in Classic, they say so.) Android 13 and later ask whether Folkbox may post
notifications. Allow it if you want the playback notification with its
controls.

### Choosing your music folder

Folkbox can only see the folder you give it, because Android doesn't let
apps read your storage freely. On Home, tap **Choose music folder** (in
Classic: open **Files** from the main menu and tap **Choose music
folder**). Android's folder picker opens. Go to the folder
that holds your music, for example `Music` on the SD card, tap **Use this
folder**, then **Allow**.

That folder becomes the top of Folkbox's file browser, the place the
database scans, and the home of the `Playlists` folder (the Playlist
Catalogue) and the files plugins write, such as `.scrobbler.log` and
`database_changelog.txt`. Choose a folder that holds all your music, since
Folkbox can't see anything outside it.

To change it later: in Native, the menu at the top of the Files tab ›
*Change music folder*. In Classic, *Settings › General Settings › Database ›
Select directories to scan*, or the menu button in the file browser's title
bar › *Change Music Folder*.

### Playing something

Open **Files** (the tab in Native, the main menu item in Classic), go into
a folder and tap a track. Folkbox plays that folder starting from the track
you tapped, and opens Now Playing (in Classic, the While Playing Screen). Like
Rockbox, playing a file replaces the current playlist with the files in its
folder.

### Building the database

To browse by artist, album, genre and so on, Folkbox needs to read your
tags. In Native, open the **Library** tab and tap **Build the database**. In
Classic, open **Database** from the main menu and tap **Initialize Now** (it
asks first, since it erases ratings and play counts). The
first scan reads every file. It shows its progress, keeps going if you leave
the screen, and carries on where it stopped if Folkbox is closed. A library
of about 5,600 tracks on an SD card takes a few minutes. After that, use
*Update Now* (or turn on *Auto Update*) to pick up new files. See
[The database](06-database.md).

## Playing in the background

Music keeps playing when you leave the app or turn the screen off. Android
shows a notification with the track and its controls, and the same controls
appear on the lock screen. Headset buttons, Bluetooth controls and car
stereos work through Android's media controls. On a headset with one
button, press once to play or pause, twice for the next track and three
times for the previous one (see Headset Multi-Press Time in
[Settings](07-settings.md)). Playback pauses when
headphones are unplugged, and pauses or ducks for calls and other apps'
sounds.

After Folkbox was closed, a headset's or Bluetooth device's play button
starts it again where you stopped. So does the media card Android keeps in
Quick Settings, also after the phone was restarted.

**In the car:** Folkbox works with Android Auto. Home, Library, Playlists and
Files are there as in the Native interface; Home and Library need the
database. Choose a song to play its whole list from there, or ask for an
artist, album, playlist or song by voice. If Folkbox isn't shown and you
didn't install it from an app store, turn on *Unknown sources* in Android
Auto's developer settings.


To stop completely, pause and swipe the notification away, or hold the play
button on the While Playing Screen (stop).

## Opening files from other apps

File managers can open an audio file with Folkbox (*Open with › Folkbox*).
The track plays straight away. Android's permission for such a file lasts
only until it's closed, so these tracks may be skipped when Folkbox restarts
and resumes.
