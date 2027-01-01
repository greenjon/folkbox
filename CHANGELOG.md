# Folkbox release history

Every release of Folkbox and its date, newest first. GitHub keeps only the 5 newest releases to download.
Folkbox was called SlopBox up to 1.3.3 and Sockhop in 1.4.0.

## Next release

- **Rockbox's newest decoders** (its code of 2026-12-30):
  - AAC files that carry volume data for quiet listening (dynamic range control) play properly. Many came out as noise.
  - A wrong constant in the MP3 decoder is fixed, which makes MP3s slightly more accurate.
  - Building the database reads FLAC, Ogg Vorbis, Opus and Speex tags with less work.
- **Recently Added** no longer loses albums when *Update Now* finds nothing new.
- **Themes with a small font**: list rows are at least as high as their icons, as in Rockbox. With *Line Padding* off the icons were cut.
- **Comments and works in the database.** The database now keeps each song's comment and grouping tags. Smart playlists can use them as *Comment* and *Work*, and so can your own database menus and *Export Modifications*. **Run *Update Now* once** to add them: it reads every file again and keeps your ratings and play counts.
- **Pasting over a file is safe.** The old file stays until the new one is completely on the card. Before, a full card could leave you with neither, or with a cut-off copy that looked fine.
- **Settings Folkbox doesn't use are no longer shown** in Classic, where they were dimmed. They're still kept in `.cfg` files. Five settings that were dimmed by mistake now show as normal: *Line Padding in Lists*, *Scroll Speed*, *Scroll Start Delay*, *Scroll Step Size* and *Bidirectional Scroll Limit*, which work with Rockbox themes.
- **Import Modifications** says how many songs it updated.
- **The first scan shows its progress on Native's Home** too, not only in Library.
- **Smoother in big libraries**: opening folders in Native's Files, opening a folder in *Automatic Resume*'s folder list, and track changes with Home on screen no longer wait for files to be read.
- **Android Auto.** Browse your music in the car: recently played and added, albums, artists, genres, composers, years, playlists, smart playlists and folders, with covers. Long lists are split by letter, shown as large letter tiles. You can also ask for an artist, album, playlist or song by voice.
- **Search finds the likely things first.** With *Any*, words that start with what you typed come before words that only contain it: *au* lists Autechre before *Beautiful*. Matches in the title and artist come first, and a song found by its album, composer or genre says so.
- **Songs without a cover** show a record on the lock screen, in the notification and in the car, not the last song's cover for a moment.
- **Carry on after Folkbox was closed.** The play button on a headset or Bluetooth device starts it again where you stopped, and Android's media card in Quick Settings stays for that, also after a restart of the phone.
- **Rockbox's newest translations.** Galician now covers most of Rockbox's own menus (it was all English), and Italian, French, Ukrainian, Romanian, Moldovan and Dutch are improved.
- **Closer to Rockbox**:
  - *Fade on Stop/Pause* fades on stop too.
  - *Add to Shortcuts* on a track or playlist makes a shortcut that plays it.
  - *Update Now* asks first in Classic.
  - `.cue` files that don't say their text encoding are read with *Default Codepage*.
  - A theme's bookmark button works.

## 1.15.0 (2026-12-29)

- **Duplicates in playlists.** Rockbox adds songs to a saved playlist without looking at what is already in it. Folkbox now checks:
  - **It asks when you add.** If the playlist already has some of the songs, you can add only the new ones, add them all, or cancel. There is one question however many songs you add, and the message afterwards says how many were added and how many skipped.
  - **Or it doesn't ask.** *Duplicates in Playlists* can be set to Ask (the default), Add (what Rockbox does) or Skip. It is in *Settings › General Settings › Playlists* in Classic and *Settings › Queue and playlists* in Native.
  - **It shows where a song already is.** When you add a single song, the list of playlists says *already here* beside each one that has it.
  - **Remove Duplicates** cleans up a playlist you already have. Open it from *Playlists*, hold any track and choose *Remove Duplicates*. It says how many it found and asks first, keeps the first copy of each song in the same order, and changes the file only when you save.
  - A duplicate is the same file. The same song as FLAC and as MP3, or on an album and a compilation, counts as two songs. The current playlist is never checked, so you can queue a song as often as you like.
- **Auto-Change Directory keeps the music going.** With this setting on (*Playback Settings*), Folkbox plays the next folder, or a random one, when a folder ends:
  - It now carries on after you add tracks. What you queued plays first, then the folder after the one you started with. It used to stop if the added tracks came from another folder. A folder you queued whole isn't played again straight after.
  - It also carries on after a folder played together with its subfolders, such as an artist with several albums, and after a whole album played from the database, even one split over disc folders.
  - A single song, or a list such as a genre, now stops at its end. One song from search used to lead into the next folder.
  - The next folder starts almost at once in a big library. Folkbox used to read the whole library first: 12 seconds of silence with 3000 folders in a test, now 0.1 to 0.2.
  - Tracks added just as it looks for the next folder are no longer lost: they play right away.
- **Your own database menus** (`tagnavi_custom.config`): a track name shorter than a `%strip` length now shows in full, as in Rockbox. It used to be an empty row.
- **Fixes**:
  - After an automatic folder change or loading a bookmark, Folkbox no longer asks to erase a "changed" playlist you haven't changed.
  - Adding a playlist to itself is refused, as in Rockbox. It used to double the playlist.
  - Tapping a playlist twice while adding to it no longer risks adding the songs twice.
- New strings are machine translations.

## 1.14.0 (2026-12-23)

- **Better sound from files that aren't 44.1 kHz.** Folkbox used to convert every file to 44.1 kHz, which added faint false tones to high notes. Now each file plays at its own sample rate, up to 192 kHz. Android may still convert it to suit the phone's speaker or headphones. Between two tracks of different rates there is a short pause, with no gapless join or crossfade; tracks of the same rate join as before. To choose one fixed rate instead, use Rockbox's **Frequency** setting: *Settings › Playback Settings* in Classic, *Settings › Sound › Outputs* in Native.
- **Newer Rockbox decoders** (Rockbox source of 2026-12-23):
  - FLAC files at 176.4 and 192 kHz that refused to play now do, as do 32-bit FLAC files, and 7.1-channel ones are mixed down to stereo.
  - Fixes for some MP3 files that played silently, and for low-sample-rate MP3s.
  - Better noise shaping when Dithering is on.
  - SID tunes (Commodore 64) play. They have no length of their own, so each plays until you skip it.
- **Chapters and cuesheets** are on by default: Next and Previous move between a file's chapters or cue tracks. To turn them off, use *Cuesheet Support* in *Playback Settings* (under *Folders* in Native). If you had turned it off yourself, turn it off again.
- **Shuffle By**: shuffle songs, whole albums, whole artists, or songs with the same artist spread out. In *Playback Settings*; in Native you can also hold the shuffle button.
- **Gestures** in Native:
  - Now Playing and its cover follow your finger. Swipe down to close it, or tap the title or artist to open the album or artist.
  - Swipe the mini-player up to open Now Playing, or sideways to change track.
  - Hold Previous or Next to rewind or fast-forward. Hold Repeat to choose its mode.
  - Swipe a song right for Play Next, left to add it to the queue, with Undo.
  - Drag the right edge of a long list to jump by letter. Pinch the album grid to change the cover size.
- **Customize** in Native (*Settings › Appearance*): hide and reorder Now Playing's buttons, Home's sections and Library's lists. There are also settings for the start tab, compact rows, what Now Playing shows, and opening it when a song starts. The layout stays as it was until you change it.
- **Fixes** in Native: Next and swipes now follow Minimum Stars, Skip Length and Prevent Track Skipping. Lists return to where you were, long menus scroll, landscape and large text fit, Haptic Feedback works, and queue rows can be dragged past the edge of the screen. TalkBack has more actions.
- The playing screens show the title of the chapter or cue track being heard, and no longer keep the last file's title when you open another from a file manager.
- Now Playing in Native fits small screens: the cover shrinks instead of covering the text.
- Installing a theme again under another name no longer leaves two entries for it.
- New strings are machine translations.

## 1.13.0 (2026-12-22)

- **Online Info** (off unless you turn it on): lyrics from LRCLIB, and information about the artist, album and song from MusicBrainz and Wikipedia. This is the first time Folkbox goes online, so it now has Android's Internet permission. Nothing is sent while the setting is off.
- **Smart playlists** in Native: build rules from rating, play count, genre, length and more, with "or" groups, rules that leave tracks out, Include Unrated, any sort order and a limit. They are written to `tagnavi_custom.config` as Rockbox database menus, so Classic and a Rockbox player see them too.
- **Search** in Native can look in one field: Artist, Album, Title, Composer, Genre, Year, Folder or File, and sort the songs it finds.
- **Menus** in Native: hold an album, artist, folder, genre, composer, year or smart playlist to play, shuffle, queue or insert it shuffled. The track menu gains Play Now, Insert Shuffled and star ratings.
- **Song rows** in Native: choose the second line and the right side of each song (Settings › Appearance › Song rows).
- **Back Up Everything** and **Restore From Backup**: one ZIP of your settings, ratings and play counts, playlists, smart playlists, bookmarks and shortcuts, all in Rockbox's own formats.
- **Sound Settings per Output**: a set of sound settings each for the speaker, wired, Bluetooth and USB, switched when the output changes. Off by default.
- **Play When Bluetooth Connects**: Off, Any Device, or This Device.
- **Headphones**: Rockbox's Pause on Headphone Unplug and Disable Resume on Startup If Phones Unplugged.
- **Sleep timer**: Sleep Timer Fade-Out, and Native's End of This Track.
- Native also gains Rating Mode on Now Playing, swipe to remove from the queue (with Undo), folder art in the Files tab, and one Colours choice (System, Album, Light or Dark).
- Browse EQ Presets reads AutoEq's `ParametricEQ.txt` files.
- Audit fixes, including a safer database file (kept one generation back) and many smaller ones.
- New strings are machine translations.

## 1.12.0 (2026-12-21)

**EXPERIMENTAL**

A second interface, **Native**: a plain Android look, with Rockbox's sound, codecs, settings, database and playlists underneath. The Rockbox-style interface is now called **Classic** and is unchanged. Native is new, so treat it as experimental and please report what goes wrong.

- **New installs start in Native.** If you are upgrading, Folkbox stays in Classic and offers Native once. Switch either way in *Settings › Theme Settings › Folkbox › Interface* (Classic) or *Settings › Appearance › Interface* (Native).
- **Tabs**: Home, Library, Files and Search, with a mini-player above them. On a tablet or a phone held sideways, the tabs move to the left side.
- **Home**: your recent bookmarks, recently played and added albums, your pinned folders, albums and shortcuts, and the plugins.
- **Library**: an album grid with covers, plus artists, songs, genres, composers, years, playlists, top rated and most played, all from the database.
- **Search** finds artists, albums, songs and folders, and offers to search the settings too.
- **Now Playing** takes its colours from the album art and has a seek bar, star ratings, the sleep timer, lyrics in place of the cover, and a bookmark button. The cover gestures follow the same settings as in Classic.
- **Queue**: hold a track's handle and drag to move it. Save the queue as a playlist, or clear it.
- **Settings** are in nine groups instead of Rockbox's deep menus. You can search them by name, including the Rockbox name. Native's own settings choose its colours (from your wallpaper or Folkbox green), dark mode and pure black.
- **Languages**: Native's own words are machine translations, as are Folkbox's other own words.

## 1.11.4 (2026-12-20)

A new logo and icon. Nothing else in the app has changed.

- **App icon**: look for a record with a bass clef on its gold label, on green. It replaces the black clef on amber.
- **Logo**: the System menu shows the new Folkbox logo, in a light or dark version to suit your theme's colors.

## 1.11.3 (2026-12-18)

Bug fixes, and Folkbox can now be built on a Mac.

- **Missing songs**: the playlist viewer marks a track that couldn't be played with `(ERR)`, as Rockbox does. Before, it was skipped without a word. The mark goes when the track plays again.
- **Renaming** a file or folder to change only its capitals ("Hard To" to "Hard to") works. It used to come out as "Hard to (1)".
- **Memory**: folder artwork no longer piles up in memory as you play through a large library.
- **Artwork** that couldn't be read once, such as while a card was being mounted, is tried again instead of staying blank until a restart.
- **Building on macOS**: the Rockbox build script runs on a Mac.

## 1.11.2 (2026-12-16)

Fixes from a full audit of the code.

- **Playlist viewer**: it opens at the track playing again. Since 1.9.0 it opened at the top of the list.
- **Rockbox themes on Android 9 to 12**: Folkbox now works out a theme's screen size as well as it does on newer phones.
- **Peak meters**: fixed a fault that would have left a theme's meter stuck at full from next spring. A theme with meters in both its status bar and its playing screen now draws both properly.
- **Your own database menus**: `tagnavi_user.config` can include Rockbox's own menus with `%include "/.rockbox/tagnavi.config"`, and works without a `%root_menu` line.
- **Theme files** with capitals in their endings (`.CFG`, `.WPS`) are now listed.

## 1.11.1 (2026-12-15)

Your own database menus now work, as in Rockbox.

- **`tagnavi_custom.config`** at the top of your music folder adds menus to the stock ones, under the Database's **Custom menu** item.
- **`tagnavi_user.config`** at the top of your music folder replaces the stock menus completely. Rockbox's own `tagnavi.config` makes a good starting point.
- **`%reload`**: a menu entry such as `"Reload menus" -> %reload` re-reads the files, so you can see an edit without restarting Folkbox.

Rockbox keeps these files in `/.rockbox/`; Folkbox looks for them in the music folder. See [Your own menus](https://folkbox.greenjon.com/manual/06-database/#your-own-menus) in the manual.

## 1.11.0 (2026-12-15)

Rockbox themes draw more faithfully, and there is now a [page of themes for Folkbox](https://greenjon.github.io/folkbox-themes/): 19 Rockbox themes, each with a portrait and a landscape layout in one download.

- **Missing artwork.** Some themes draw album art, buttons or frames onto their backdrop. These now appear even if the theme has no backdrop picture (Interpod, Nightpod, Orbit, bunnyPod and others).
- **Menus.** Themes that lay out their own lists show them in full. Before, wavy's were empty and medieval's had only the first letters.
- **Screen size.** Folkbox uses a theme's backdrop to work out which screen it was made for, so fewer themes load at the wrong size.
- **Playlist position.** The `%pP` tag works, as a number and as a bar.
- **After a restart,** themes show the resumed track's format, bitrate and sample rate straight away. They used to show "?" until the next track.
- **Themes in several sizes.** Switching size no longer leaves settings behind from the other size.

## 1.10.0 (2026-12-15)

Panels now work the same way in landscape as they do upright: a Rockbox theme takes the full height of the screen at its own shape, and the panel gets the rest. The shape of the theme decides how much room the panel gets:

| Theme | Upright | Landscape |
|---|---|---|
| Wide, such as 320×240 | large panel | small panel |
| Tall, such as 240×320 | small panel | large panel |

- **A size for each orientation.** For a theme that comes in several sizes, portrait and landscape each remember the size you chose. Both start at 320×240, if the theme has it.
- **Easier to change.** With a panel on, tap the theme in use in Browse Theme Files to choose its size. Long press still works too.
- **Large or small panel.** The theme lists now say which each theme leaves, for the way you're holding the phone.
- "Theme Sizes for This Screen" is now called "Theme Sizes to Download". It's a guide to what to look for on Rockbox's theme site.

## 1.9.0 (2026-12-14)

Introducing "Panels": Previous versions included an optional click wheel, which sat below the theme (or beside, in landscape). Now I've added a second panel, which shows the play queue. You can go to Theme Settings › Folkbox › Panels to put the click wheel, the current playlist, or both below the screen. With both, swipe the dots on the While Playing Screen to switch. With a Rockbox theme upright, the theme now takes the full width at its own shape and the panel gets the rest. A theme in several sizes now starts at 320×240, so cabbiev2 looks smaller: long press it in Browse Theme Files and choose Size to change that. Future versions of Folkbox will introduce a variety of panels, so that users can have the familiarity of the older Rockbox themes, plus new functionality that takes advantage of the longer screens found on most Android devices.

## 1.8.0 (2026-12-14)

**Finding and fitting Rockbox themes**
- **Theme Sizes for This Screen** (Theme Settings › Browse Theme Files) lists the Rockbox screen sizes that fill your phone best, as it is now (turned either way, with the click wheel on or off), with the players to look for on Rockbox's theme site and how many themes each has. The manual has a table to go with it.
- cabbiev2, the bundled theme, now comes in nine sizes (240×400, 360×400, 360×640 and 480×800 are new), so it fits more phones closely.
- Folkbox works out a theme's screen size better: from a size in the theme's or download's name, from images drawn at a fixed place, and from the theme's UI area. Themes such as Nightpod and Snappy Touch 480×800 now come out the right size.
- If a theme still comes out the wrong size, long press it and choose **Screen Size** to pick the screen it was made for. A size its layout doesn't fit is refused, with the reason. Delete Theme has moved into the same menu.

**More of Rockbox's theme features**
- **Peak meters** (`%pm`, `%pL`, `%pR`) are drawn, and the Peak Meter settings (release, hold, clip hold, scale and range) now apply.
- **Playlist viewers** (`%Vp`): themes that list the tracks around the current one show them, with each track's tags.
- Themes that use the iconset as an image (`__list_icons__`) draw their icons.

The new text is machine-translated into Folkbox's other 44 languages, as before.

## 1.7.3 (2026-12-13)

Skipping tracks in a long playlist no longer stutters: the resume point is now saved in the background, with much less work.

## 1.7.2 (2026-12-13)

Fixes from a full audit. Ratings and play counts can no longer be erased when the music folder can't be read, and Initialize Now asks first. Pasting a folder merges instead of deleting. Playlists, settings and logs are saved safely. Playing Next › Play keeps track order; bookmarks with Shuffle, Repeat One and A-B follow Rockbox; queued tracks survive a restart. Seeking while paused works. Album art on the lock screen. Fixed crashes in the LRC Player, Rater and file viewer.

## 1.7.1 (2026-12-13)

**Fix**
- Going back to the Artist list in the Database (or Genre, Year, Composer and Album Artist) now returns you to your place in it, as Album already did. Thanks to the user who reported it.

## 1.7.0 (2026-12-12)

**Rockbox themes across the whole app (experimental).** A Rockbox theme now themes more than the While Playing Screen. This is new and still rough in places: if a theme looks wrong, switch back to Folkbox's own look in Theme Settings › While Playing Screen (cabbiev2), and please report what you saw.
- The theme takes the whole screen: its status bar (`.sbs`) and UI viewport, with menus and lists drawn as Rockbox draws them, in the theme's fonts, colours and scroll bar.
- Themes that draw their own list items (`%Lb`) or Quick Screen (`%QT`) are supported, and messages and Yes/No questions appear in the theme's own splash box.
- **Theme Scaling** (Theme Settings › Folkbox): **Fill** (the default) scales a theme to fill the screen while keeping its pixels sharp; **Pixel Perfect** keeps whole-number scaling.
- A theme that comes in several sizes, like cabbiev2, is listed once, with how well it fits your screen. **Own Theme in Landscape** lets you pick different theme settings for landscape.
- Theme Settings › **Font** and **Base Skin** list the built-in fonts and installed ones to choose from.
- Pitch and the Graphical EQ turn the theme off while they're open, as in Rockbox.

The click wheel is still off by default, and Folkbox's own look stays the default, so nothing changes unless you pick a theme.

**Fixes and smaller changes**
- Going back to a Database list returns you to your place in it, and turning the phone or switching the click wheel on or off keeps the screen where it was.
- The app keeps its screen when it comes back to the front.
- Menus scroll on short screens; About has Website and Donate links.

The new text is machine-translated into Folkbox's other 44 languages, as before.

## 1.6.1 (2026-12-12)

**Fonts:** all of Rockbox's fonts are now built in. Themes that name a font no longer need it downloaded separately.

**More themes work.** We tested 32 published Rockbox themes and fixed what kept them from loading or drawing correctly:
- skins saved with Windows line endings no longer show box characters
- themes with older touch-area settings now load; an action Folkbox doesn't know is skipped instead of rejecting the whole theme
- transparent (32-bit) and two-colour (1-bit) icons are drawn correctly
- gradient boxes (`%dr`), the playlist name and the sleep-timer countdown are shown
- radio and recording parts of a skin are accepted and left blank
- theme settings whose file names leave out the extension are found

Status bar (.sbs) themes and themed menus are coming in a later release.

## 1.6.0 (2026-12-12)

**Click wheel.** Theme Settings › Folkbox › Click Wheel puts an iPod-style wheel under every screen, with Rockbox's iPod keymap: scroll to move the cursor, the centre to select, Menu to go back, and play/pause, previous and next around it. The Q and C keys beside it open the Quick Screen and the context menu (hold C for the WPS Hotkey). With the wheel on, Now Playing drops its own skip buttons.

**Rockbox themes on the While Playing Screen.** Folkbox can now draw a Rockbox theme's `.wps` skin, pixel for pixel and scaled up, using Rockbox's own skin parser.
- Rockbox's cabbiev2 comes built in at 320×240, 400×240 and 480×272 (to sit above the click wheel) and at 240×320 and 320×480 (full screen). Pick one in Theme Settings › Browse Theme Files.
- Install Theme Package… takes a theme `.zip` from Rockbox's theme site. Folkbox checks each skin and reports problems; long press an installed theme to delete its package.
- Touchscreen themes' buttons, progress bar and volume work.
- Only the While Playing Screen is themed so far: the status bar and themed menus come next. What's different from Rockbox is listed in the manual's Differences page.

**Fixes**
- A track restored or chosen while paused shows its length before it plays.
- A playlist whose tracks all fail to open no longer hangs the app.

The new text is machine-translated into Folkbox's other 44 languages, as before.

## 1.5.0 (2026-12-11)

Sockhop is now **Folkbox**. Before that it was SlopBox. I'm pretty sure I'm done with the name changes, sorry for that.

The app ID changed to `llm.slop.folkbox`, so Folkbox installs as a new app beside Sockhop/SlopBox. To bring your settings across, use Settings › Manage Settings › Save .cfg File in Sockhop/Slopbox, then Browse .cfg Files in Folkbox. Old SlopBox and Sockhop `.cfg` files still load.

## 1.4.0 (2026-12-10)

**SlopBox is now Sockhop.** Same player, new name.

- The app ID changed from `llm.slop.slopbox` to `llm.slop.sockhop`, so Android treats Sockhop as a new app: it installs beside SlopBox and doesn't update it.
- To bring your settings across: in SlopBox, Settings › Manage Settings › Save .cfg File; in Sockhop, Settings › Manage Settings › Browse .cfg Files. SlopBox's `.cfg` files load in Sockhop.
- Database statistics, ratings, bookmarks and the playlist don't carry over.
- Same signing key as SlopBox.

## 1.3.3 (2026-12-09)

Builds are now reproducible, so F-Droid can ship the same signed APK as GitHub.

## 1.3.2 (2026-12-01)

SlopBox 1.3.2 gives the app its own icon. It installs over 1.3.1 and keeps your settings, playlists, database and ratings.

**App icon**

- SlopBox now has a launcher icon: a click wheel with previous and next marks and an amber play button, in place of Android's generic default.
- On Android 13 and later it follows your home screen's themed icons when those are turned on.
- The playback notification's status-bar icon is the same wheel, in place of the stock media icon.

## 1.3.1 (2026-11-30)

SlopBox 1.3.1 makes headset buttons skip tracks. It installs over 1.3.0 and keeps your settings, playlists, database and ratings.

**Headset buttons**

- On a wired or Bluetooth headset with one button: press once to play or pause, twice for the next track, three times for the previous track. Next and previous follow the same rules as the ⏮/⏭ buttons, so three presses partway into a track start it again.
- New setting at the end of Playback Settings: **Headset Multi-Press Time**, Off or 300 to 800 ms (450 ms by default). Presses count together while each comes within this time of the last. Make it longer if two presses come out as pause and play, or shorter if one press is slow to pause. Off makes every press play/pause straight away.
- Before, double presses relied on Android's built-in 300 ms limit, which was too short for many people, and three presses did nothing.
- The setting's name is a machine-translated draft in the 45 other languages.

## 1.3.0 (2026-11-30)

SlopBox 1.3.0 adds Rockbox's languages, works with TalkBack, and speaks Rockbox's announcements. It installs over 1.2.0 and keeps your settings, playlists, database and ratings.

**Languages**

- SlopBox now has Rockbox's 48 languages, made from Rockbox's own translations. As in Rockbox, anything a language hasn't translated shows in English.
- It starts in your phone's language when Rockbox has it, and in English otherwise. To pick another, go to General Settings › Language; *Phone's language* at the top of that list goes back to following the phone. The choice is saved as Rockbox saves it, so `.cfg` files still work both ways.
- SlopBox's own words, the ones Rockbox doesn't have, are machine-translated drafts in 45 languages. They haven't been checked by native speakers yet; corrections are welcome. The licence notice stays in English.
- Arabic and Hebrew text reads right to left, but lists aren't mirrored as they are in Rockbox.

**TalkBack**

- Every screen works with TalkBack, Android's screen reader: lists, settings (each one reads its current value), the While Playing Screen and mini player, the equalizer, colour picker, pitch screen, Alarm Clock and Lrcplayer.
- Gestures TalkBack can't make are TalkBack actions instead:
  - in the playlist viewer, Remove and Move Item Up/Down;
  - on the While Playing Screen, the popup's Files, Quick Screen and Context Menu;
  - on grid screens, their taps.
- The progress bar and the volume bar are sliders. The track is read out when it changes.
- Say File Type has TalkBack say "folder", "playlist" or "audio" after names in the file browser.

**Spoken announcements**

- Rockbox's voice announcements are spoken with Android's text-to-speech, in the language in use, over the music:
  - **Announce Battery Level** says the level as it falls past 50, 30, 15 and 5% (not while charging).
  - A "talk" shortcut says the time and date when tapped (with Voice Menus on).
  - **Voice Prompt Volume** sets how loud they are.

**Fixes**

- Links from context menus to Sound Settings, Playback Settings, File View and the playlist settings now open the right page in any language.

## 1.2.0 (2026-11-22)

SlopBox 1.2.0 adds a star filter for what plays, sorting for the current playlist, and a single volume. It installs over 1.1.1 and keeps your settings, playlists, database and ratings.

**Minimum Stars**

- Playback Settings has two new settings: **Minimum Stars** (Off, or ★1 to ★5) and **Play Unrated Tracks**. With Minimum Stars on, ⏭, ⏮ and the move to the next track pass over tracks rated below it. With Play Unrated Tracks on (the default), unrated tracks still play, so ★4 mixes your four- and five-star tracks with ones you haven't rated yet.
- The playlist itself isn't changed: set Minimum Stars back to Off to hear everything again. A track you pick from a list always plays.
- While it's on, the playing screen shows it under the track number (for example "★4+"), and the Next Track line shows the track that will really play. Minimum Stars is also in the playing screen's context menu.
- On the Rater layout, Skip Rated Tracks takes precedence.

**Sort Playlist**

- Sort the current playlist by Artist, Album Artist, Album, Title, Year or File Path, from the playlist viewer's track menu or the playing screen's context menu › Current Playlist. The playing track keeps playing, queued tracks stay right after it, and shuffle goes off.

**Volume**

- Volume is now Android's media volume, as in Rockbox's own Android port, so the volume keys and the Volume setting are the same thing. Maximum Volume Limit is gone, and volume is no longer saved in `.cfg` files.

## 1.1.1 (2026-11-22)

SlopBox 1.1.1 turns the Track Rater into a playing-screen layout, fixes playlist files, and adds a manual. It installs over 1.1.0 and keeps your settings, playlists, database and ratings.

**Rating tracks: the Rater layout**

- The Track Rater plugin is now **Rater**, a layout in Theme Settings › While Playing Screen. It's Minimal with the track's stars, one key per star (1 to 5) and Undo, on the normal playing screen. Ratings are stored as before, and `database_changelog.txt` is still written after each rating.
- **Skip Rated Tracks** and **Next Track After Rating** are in the playing screen's context menu while Rater is the layout, and in Theme Settings › SlopBox. Both are on by default. With Skip Rated on, the player passes over rated tracks whenever it changes track: when a track ends, on ⏭, or on a swipe.
- To hear a track in steps, set Playback Settings › Skip Length; ⏮ and ⏭ then hop through the track, and a swipe still changes track.
- The plugin's Play Playlist, Order and Jump are gone. Play from the Playlist Catalogue, the file browser or the database instead, and use Shuffle and Skip Length. Sorting the playing queue by artist, album, year or title is on the roadmap. If your WPS hotkey opened the Track Rater, set it again.

**Playlists**

- A playlist file opens in the playlist viewer from the file browser too, not only from the catalogue, with a Play row at the top.
- Picking a track in a playlist file's viewer plays that track instead of jumping to the playlist's bookmark, and asks before replacing a changed playlist.
- The Playlist Catalogue and Add to Existing Playlist show subfolders and can open them.

**Manual**

- The SlopBox Manual, rewritten from the Rockbox manual, is in [docs/manual](https://github.com/greenjon/folkbox/tree/main/docs/manual) (GFDL 1.2).

## 1.1.0 (2026-11-21)

SlopBox 1.1.0 makes the interface work by touch instead of copying a player with buttons, and lets you change how it looks. Playback, settings and the database are unchanged. It installs over 1.0.x and keeps your settings, playlists and database.

**Getting around**

- **Mini-player** at the bottom of every list: art, title, artist, a progress line and play/pause. Tap it or swipe up from it to open the playing screen. Rockbox's Status Bar setting places it (Off, Top or Bottom; Bottom by default).
- **Playing screen gestures** over the art and track lines. Each one can be turned off in Theme Settings › SlopBox › Now Playing Gestures.
  - swipe left / right: next / previous track
  - swipe up: playlist
  - double-tap: play / pause
  - long-press: Context Menu
  - drag along the right edge: volume
- The Browse / Quick Screen / Context Menu pop-up now opens only from a tap on the track lines. Using the buttons or the progress bar no longer hides the track.
- **Scroll bar you can drag.** Rockbox's Scroll Bar setting works on every list. Drag the thumb and a bubble shows the letter you're at in Files, the Database and the Playlist Catalogue.
- **Files title:** with Show Path set to Full Path, tap any folder in the path to go back up to it. With Current Directory Only, tap the folder name for a list of the folders above it.
- **Playlist editing:** swipe a track left to remove it (with Undo), or drag it by its ≡ handle to move it.
- **Haptic feedback** on long-presses, gestures, held seeking, −/+ steps and Quick Screen changes.
- **Rotation:** SlopBox now turns with the phone. In landscape the playing screen puts the art on the left and the controls on the right.

**Looks**

- **Rockbox's theme colours now work:** foreground, background, the line selector colours, the separator colour and height, and Line Selector Type (Pointer, Inverse, Solid, Gradient). Theme `.cfg` files with colours load as they do in Rockbox.
- **Colour picker** in Theme Settings › Colours, with a preview. If the text and background end up too close to read, the colour screens fall back to the default colours so you can fix it.
- **Five bundled themes** in Browse Theme Files: Cabbie (the default), Ocean, OLED Black, Light and High Contrast. "Other theme file…" loads your own.
- **Four playing-screen layouts** in Theme Settings › While Playing Screen:
  - Cabbie
  - Big Art (the art across the screen on a blurred backdrop)
  - Large (big type and buttons)
  - Minimal
- **Other playing-screen changes:**
  - tap the time left to show the track's length instead
  - the progress bar thickens while you drag it
  - optional Album Art Colours take the bar and button colours from the cover
- **Theme Settings › SlopBox:** Flat Style, Text Size (Small to Huge), Navigation at Bottom (title bars above the mini-player, for one-handed use), Haptic Feedback.

**Also since 1.0.0** (in 1.0.1): the Track Rater plugin, and Open Plugin for the WPS hotkey and context menu.

## 1.0.1 (2026-11-20)

- **Track Rater plugin** (Plugins › apps › track_rater). SlopBox's own plugin, not a Rockbox port, for rating a big collection quickly. It shows the playing track with one big key per star, 1 to 5. A tap saves the rating, the same value Set Song Rating uses (stars × 2), and moves on to the next unrated track. It also has:
  - jump keys (5 to 30 s, 14 s by default)
  - Undo
  - Play Playlist, which plays a Playlist Catalogue playlist without its rated tracks, in playlist order, shuffled, or sorted by artist, album, year or title.

  After each rating it writes `database_changelog.txt` (Export Modifications) to the music folder, so other tools can read the ratings off the card. Tracks must be in the database to be rated.
- **Open Plugin works.** Setting the WPS hotkey or a context menu item to Open Plugin now asks which plugin to run, as in Rockbox. With the WPS hotkey set to Track Rater, a long press on the playing screen's "C" button opens it.

## 1.0.0 (2026-11-20)

The first release of SlopBox, a music player for Android that runs Rockbox's own codecs, sound processing and settings.

- Rockbox's codecs and DSP: equalizer, crossfeed, ReplayGain, crossfade, pitch and tempo, and the rest of Sound Settings.
- Rockbox's settings tree, saved in Rockbox's config.cfg format, with the Quick Screen and Shortcuts.
- File browser, the Rockbox database (tagnavi menus, runtime data, ratings), playlists, bookmarks, cuesheets, A-B repeat, sleep timer.
- Plugins: Random Folder Advance, LRC lyrics, Last.fm scrobbler log, alarm clock.
- A cabbiev2-style interface instead of Rockbox's skins.
