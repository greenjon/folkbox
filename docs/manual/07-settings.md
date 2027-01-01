# 7. Settings

*Settings* in the main menu is Rockbox's settings menu. Every item, with
Rockbox's names, values and defaults, comes from Rockbox's own settings
table. The [appendix](menu-tree.md) lists the whole tree.

**Changing a setting:** tap it to see its values, then tap one. It takes
effect at once and is saved. Hold a setting for *Reset Setting* and to put
it on the Quick Screen or in Shortcuts (see [The
interface](03-interface.md#context-menus)).

**Missing settings**: Rockbox settings that Folkbox doesn't act on, mostly for
hardware a phone doesn't have (keyclick, key lock), aren't shown. A `.cfg`
file you load keeps its values for them, for a Rockbox player.

This chapter goes through the menus, concentrating on what each setting
does on a phone. Rockbox's manual has more detail on the sound processing.

## Sound Settings

Everything here runs through Rockbox's DSP before the sound reaches
Android, so it applies to headphones, speaker and Bluetooth alike.

- **Volume**: the phone's media volume, in its own steps. It's the same
  volume the volume keys, the volume bar and the right-edge drag change.
- **Bass**, **Treble** (−24 to +24 dB): tone controls. 0 dB is flat.
- **Balance**: left/right balance.
- **Channel Configuration**: Stereo, Mono, Custom (uses *Stereo Width*),
  Mono Left, Mono Right, Karaoke (removes sound panned to the centre, often
  the vocals), Swap Left & Right.
- **Stereo Width** (0–250 %): with Channel Configuration set to Custom,
  narrows (below 100 %) or widens (above) the stereo image.
- **Crossfeed**: mixes a little of each channel into the other, as
  loudspeakers do, so headphone listening is less tiring. *Simple (Meier)*
  is a preset; *Custom* uses *Direct Gain*, *Cross Gain*,
  *High-Frequency Attenuation* and *High-Frequency Cutoff*.
- **Equalizer**: a 10-band parametric equalizer.
  - *Enable EQ* turns it on.
  - *Graphical EQ* shows the bands: tap a band, tap its type, gain, cutoff
    or Q, then step it with − and + (−− and ++ for big steps), which repeat
    while held.
  - *Precut* lowers the overall level to leave room for boosts (avoids
    clipping).
  - *Simple EQ Settings* gives just the gains; *Advanced EQ Settings* every
    parameter.
  - *Save EQ Preset* and *Browse EQ Presets* save and load `.cfg` files with
    only the EQ in them.
  - **Headphone presets from AutoEq.** [AutoEq](https://autoeq.app) has
    corrections for thousands of headphones. Choose your headphones there
    and pick Rockbox as the equalizer app; load the `.cfg` it gives you with
    *Browse EQ Presets*. *Browse EQ Presets* also takes AutoEq's
    `ParametricEQ.txt` (the Equalizer APO format) as it is: its Preamp
    becomes Precut and its first ten shelf and peak filters become the
    bands. Filters past the tenth, switched off, or of other kinds (high and
    low pass) are left out, and values beyond the EQ's limits (±24 dB gain,
    Q up to 6.4) are held at the limit. Loading either one turns the EQ on.
- **Dithering**: adds a little noise when reducing the bit depth, for
  smoother quiet passages.
- **Haas Surround**: a delay-based stereo widening effect.
- **Perceptual Bass Enhancement**: makes bass more audible on small
  speakers and earbuds.
- **Auditory Fatigue Reduction**: gently tames harsh high frequencies.
- **Timestretch**: lets the pitch screen change speed and pitch separately.
- **Sound Settings per Output** (after Timestretch; in Native, *Sound ›
  Outputs*): keeps a separate set of sound settings for the speaker, wired
  headphones, Bluetooth and USB, and switches to the right one when the
  output changes. A message such as "Bluetooth sound settings" says which
  set is in use. Any change you make is kept in the set in use; an output
  you haven't used yet starts with the settings in use when it first
  appears. A set holds what *Save Sound Settings* saves, plus the EQ, but
  not the volume (Android keeps a volume for each output itself) or
  *Channel Configuration*. Off by default.
- **Compressor**: evens out loud and quiet passages (*Threshold*,
  *Makeup Gain*, *Ratio*, *Knee*, *Attack Time*, *Release Time*).

Changes to sound settings are heard after the audio already decoded has
played: about a quarter of a second, or longer with crossfade on.

## Playback Settings

- **Shuffle**: plays the playlist in random order. Turning it off returns
  to the original order.
- **Shuffle By**: what Shuffle mixes.
  - *Songs* (the default): every song on its own.
  - *Albums*: albums in random order, each played through in track order.
  - *Artists*: artists in random order, each one's albums by year.
  - *Songs, Artists Spread Out*: random songs, but the same artist doesn't
    come up twice in a row if that can be avoided.

  If a track is already playing, *Albums* and *Artists* carry on with its
  album or artist first. Songs with no tags in the database go by their
  folder. In Native, you can also hold the shuffle button on Now Playing.
- **Repeat**: Off, All, One, Shuffle (reshuffle and play again at the end),
  A-B (see [A-B repeat](04-while-playing-screen.md#a-b-repeat)).
- **Play Selected First**: with Shuffle on, the track you tapped plays
  first.
- **Fast-Forward/Rewind**: *FF/RW Min Step* (the first step) and *FF/RW
  Accel* (how quickly the steps grow while you hold the button).
- **Fade on Stop/Pause**: fades out on pause and stop, and in on resume.
- **Single Mode**: stop when the track, album, album artist, artist,
  composer, work, genre or playlist changes.
- **Party Mode**: new tracks are queued instead of replacing the playlist,
  and pause, stop, seek and skip are locked while music plays.
- **Crossfade**: mixes the end of one track into the start of the next.
  *Enable Crossfade* chooses when (Automatic Track Change Only, Manual
  Track Skip Only, Shuffle, Shuffle or Manual Track Skip, Always), the fade-in and fade-out delays and
  durations shape the fade, and *Fade-Out Mode* chooses crossfading or
  mixing.
- **Replaygain**: evens out loudness between tracks using their ReplayGain
  tags. *Replaygain Type*: Track Gain, Album Gain, Track Gain if Shuffling,
  or Off. *Prevent Clipping* and *Pre-amp* adjust it.
- **Track Skip Beep**: a beep when you skip.
- **Auto-Change Directory**: at the end of a folder, carry on with the
  next folder (or a random one from the Random Folder Advance plugin's
  list). Tracks you add to the playlist play first; then it goes on from
  the folder you started with. This works for folders and for whole
  albums played from the database. A single song, a playlist or a list
  such as a genre stops at its end. The new folder replaces the playlist, so
  save one you want to keep.
- **Cuesheet Support** (on by default): read cuesheets (embedded or `.cue`
  files) and the chapters in MP3 and MP4 files, and treat their sub-tracks
  as tracks.
- **Pause on Headphone Unplug**: what happens when wired, USB or Bluetooth
  headphones disconnect: *Off* (keep playing, out of the phone's speaker),
  *Pause* (the default) or *Pause and Resume* (pause, and play again when
  headphones connect).
- **Disable resume on startup if phones unplugged**: with *Start Screen* set
  to *Resume Playback*, playback starts by itself only when headphones are
  connected.
- **Play When Bluetooth Connects**: start playing when a Bluetooth device
  connects while Folkbox is paused with something in the playlist, for
  example when the phone joins the car. *Any Device*, or *This Device*: the
  Bluetooth device connected when you choose it (a message names it;
  connect it first). Off by default. It works while Folkbox is running,
  even in the background, but doesn't start Folkbox when it's closed.
- **Skip Length**: what next/previous do: skip a track, jump a set time
  inside the track, or skip to the outro.
- **Prevent Track Skipping**: next/previous only work inside the track.
- **Rewind Across Tracks**: holding ⏮ at the start of a track continues
  into the previous one.
- **Rewind Before Resume**, **Rewind on Pause**: go back a few seconds when
  resuming.
- **Frequency**: the sample rate Folkbox plays at. *Auto* (the default)
  plays each file at its own rate, which sounds best: 44.1, 48, 88.2, 96,
  176.4 or 192 kHz, and files below 44.1 kHz are raised to 44.1 or 48.
  Between two tracks of different rates there is a short pause, with no
  gapless join or crossfade. Choose a fixed rate if you'd rather have those
  between all your tracks; files of other rates are then converted, which
  adds a little distortion to high notes. Android may still convert the
  sound to what the headphones, speaker or DAC use. In Native it is in
  *Settings › Sound*, under *Outputs*. With Sound Settings per Output on,
  each kind of output keeps its own.
- **Album Art**: Off, Prefer Embedded, or Prefer Image File (a picture in
  the folder such as `cover.jpg` or `folder.jpg`).
- **Logging**: writes a playback log (used by the Last.fm Logger plugin).
- **Minimum Stars** (Folkbox): Off, or ★1 to ★5. Next, previous and the
  move to the next track pass over tracks rated below this. The playlist
  isn't changed, so set it back to Off to hear everything again. A track
  you pick from a list always plays. The While Playing Screen shows the
  setting (for example "★4+") under the track number while it's on, and
  the *Next:* line shows the track that will really play next.
- **Play Unrated Tracks** (Folkbox): with Minimum Stars on, whether tracks
  without a rating play too. On by default, so ★4 plays your four- and
  five-star tracks mixed with ones you haven't rated yet.
- **Headset Multi-Press Time** (Folkbox): Off, or 300 to 800 ms (450 ms
  by default). The button on a wired or Bluetooth headset plays or pauses
  with one press, goes to the next track with two and the previous track
  with three. Presses count together while each comes within this time of
  the last; make it longer if two presses come out as pause and play, or
  shorter if one press takes too long to pause. A single press waits this
  long before it acts. Off makes every press play/pause straight away.

## General Settings

- **While Playing Screen**: the *WPS Hotkey* (held **C** button) and the
  four *Set Context Item* entries added to the WPS context menu. *Reset
  Settings* puts them back.
- **Playlists**: *Sort Playlists* in the catalogue, *Duplicates in Playlists*
  (see [Adding to a saved
  playlist](05-playlists-and-bookmarks.md#adding-to-a-saved-playlist)), *Playlist Viewer
  Settings* (icons, numbers, what each line shows), *Recursively Insert
  Directories*, and *Current Playlist* (warn before erasing, keep the
  current track when replacing, show the shuffled and queue options).
- **File View**: sorting, *Show Files*, *Show Filename Extensions*,
  *Follow Playlist*, *Show Path*, *Always remember last folder*, and *Start
  File Browser at /*. See [The file
  browser](03-interface.md#the-file-browser-files).
- **Database**: *Auto Update*, *Initialize Now*, *Update Now*, *Gather
  Runtime Data*, *Export/Import Modifications* and *Select directories to
  scan* (which chooses your music folder). See [The
  database](06-database.md).
- **Display**: *Default Codepage* (for tags and `.cue` files that don't say
  their text encoding), *List Wraparound*, and settings for Rockbox themes:
  *Scrolling* (how long lines scroll on the While Playing Screen), *Line
  Padding in Lists*, and *Peak Meter* (how fast it falls, how long it holds
  peaks and clips, and its scale and range).
- **System**: *Limits* (*Max Entries in File Browser*, *Max Playlist Size*)
  and *Use Shortcuts Menu Instead of Quick Screen*.
- **Startup/Shutdown**:
  - *Start Screen*: what Folkbox opens on: Previous Screen, Main Menu,
    Files, Database, Resume Playback or Settings. Recent Bookmarks and Open
    Plugin open the main menu. If music is already playing, Folkbox opens
    the playing screen.
  - *Idle Poweroff*: stops playback and closes the playback service after
    this long paused or stopped (not while charging).
  - *Sleep Timer*: starts or cancels the sleep timer, which stops playback
    after *Default Sleep Timer Duration*. *Start Sleep Timer on Boot* and
    *Restart Sleep Timer on Keypress* work as in Rockbox; a touch on
    Folkbox or any player control counts as a key press.
  - *Sleep Timer Fade-Out* (Folkbox's own, off by default): over the sleep
    timer's last 10 seconds, 30 seconds or minute, the music fades out
    before it stops.
  - *Show Shutdown Message*.
- **Bookmarking**: see [Bookmarks](05-playlists-and-bookmarks.md#bookmarks).
- **Automatic Resume**: see
  [Automatic Resume](05-playlists-and-bookmarks.md#automatic-resume).
- **Language**: the languages Rockbox has, listed by file name with each
  language's own name. Folkbox starts in your phone's language when Rockbox
  has it, and in English otherwise; *Phone's language* at the top of the
  list goes back to that after you pick one. Folkbox's own words (the ones
  Rockbox doesn't have) are machine-translated drafts, not yet checked by
  speakers of each language.
- **Voice**: Folkbox works with TalkBack, Android's screen reader, rather
  than speaking its own menus. *Say File Type* has TalkBack say "folder",
  "playlist" or "audio" after each name in the file browser. Folkbox's
  own announcements use Android's text-to-speech: *Announce Battery Level*
  says the battery level as it falls past 50, 30, 15 and 5% while music is
  playing, a "talk" shortcut says the time and date when tapped (with
  *Voice Menus* on), and *Voice Prompt Volume* sets how loud they are over
  the music. The other voice settings aren't used. The menus, lists, While Playing Screen,
  equalizer, colour picker, pitch screen, Alarm Clock and Lrcplayer work
  with TalkBack; where a screen takes taps by position, its choices are
  TalkBack actions.

## Theme Settings

Rockbox's themes are skins and fonts drawn for a player's screen. Folkbox
draws its own menus, and can draw a Rockbox theme's While Playing Screen
(see [Rockbox themes](04-while-playing-screen.md#rockbox-themes)). Theme
Settings set the colours and layout.

- **Browse Theme Files**: Folkbox's bundled themes, then the Rockbox themes:
  cabbiev2 and any you've installed. Tap one to load it; the one in use is
  highlighted, and the list stays open so you can try several. Each Rockbox
  theme shows how it fits the screen just now: its scale and how much of
  the screen it covers, such as "3× · 84%", and with a panel, whether it
  leaves a large or a small one. *Theme Sizes to Download*, near
  the end, lists the Rockbox screen sizes that would fit best, with the
  players that have them (see [Choosing a theme to
  download](04-while-playing-screen.md#choosing-a-theme-to-download)).

  A theme made in several screen sizes (cabbiev2 comes in nine) is one
  line. With a panel, Folkbox uses the size you chose for the way you're
  holding the phone (tap the theme once it's in use, or long press it and
  choose **Size**), else 320×240 if
  the theme has it; the theme's shape then sets [how much room the panel
  gets](03-interface.md#panels). Otherwise it uses whichever
  size covers the most of the screen, and changes size when you turn the
  phone or show or hide the panels. Colours and the font you've changed
  since loading the theme stay as you set them.

  | Theme | Look |
  |---|---|
  | Cabbie | Rockbox's cabbiev2 colours: light grey on black, gold bar (the default) |
  | Ocean | pale blue on navy, blue bar |
  | OLED Black | grey on pure black, flat amber bar |
  | Light | dark text on off-white, gold bar |
  | High Contrast | white on black, solid yellow bar, thicker separators |

  *Install Theme Package…* installs a Rockbox theme `.zip`; long press an
  installed theme for *Screen Size* (see [The While Playing
  Screen](04-while-playing-screen.md)) or *Delete Theme*. *Other theme file…* loads a theme `.cfg` of
  your own, such as one saved with *Manage Settings › Save Theme Settings*.
- **While Playing Screen**: the playing screen's layout: Cabbie, Big Art,
  Large, Minimal or Rater, then the Rockbox skins installed. See
  [Layouts](04-while-playing-screen.md#layouts).
- **Show Icons**: icons in front of list lines.
- **Status-/Scrollbar**: *Scroll Bar* (Off, Left, Right), *Scroll Bar
  Width*, and *Status Bar*, which places the mini-player (Off, Top, Bottom).
- **Line Selector Type**: how the chosen line is marked: *Pointer* (an
  arrow), *Bar (Inverse)* (a bar in the text colour), *Bar (Solid Colour)*,
  or *Bar (Gradient Colour)* (the default).
- **Line Separator**: the lines between list rows: Auto, Off, or a
  thickness.
- **Colours**: the colour picker for each colour (below).
- **Font**: lists Rockbox's fonts by height (the number in each name is
  its height in the theme's pixels). Choosing one makes it the theme's
  menu font at once, and the list stays open so you can try sizes one
  after another. A theme that names its own menu font in its skin
  (Cupertino does) keeps it, as in Rockbox.
- **Base Skin**: the theme's status bar skin (`.sbs`), or the *Inbuilt
  Status Bar* made from the Status Bar and UI Viewport settings.
- *Clear Backdrop* isn't available.

### Colours

*Theme Settings › Colours* has Rockbox's colour items: *Line Selector
Colours* (*Primary*, *Secondary* and *Text Colour*: the bar's gradient and
the text on it), *Line Separator Colour*, *Background Colour* and
*Foreground Colour* (the text). Each shows its current value in hex.

Tap one for the colour picker: red, green and blue sliders with − and +
buttons (hold to repeat), the hex value, and a sample list drawn in the new
colour. **OK** keeps it and **Cancel** leaves the colour as it was. As in
Rockbox, the foreground and background can't be set to the same colour.

The rest of Folkbox's look follows these colours: the background gradient,
dim text, bars and panels come from the foreground and background, and the
progress bar, buttons and lit icons take the line selector colours.

**Reset Colours** returns to the Cabbie colours.

If you choose a text colour too close to the background to read, the
screens on the way back (Settings, Theme Settings, Colours, the picker and
the theme list) are drawn in the Cabbie colours so you can fix it. The
picker warns before you save such a colour.

### Folkbox

The last item in Theme Settings holds Folkbox's own settings, which Rockbox
doesn't have:

- **Interface**: **Native** or **Classic** (see [The
  interface](03-interface.md)). In Native it is under *Settings ›
  Appearance*, with Native's own settings.
- **Now Playing Gestures**: each gesture on the playing screen can be
  turned off. See [Touch and
  gestures](04-while-playing-screen.md#touch-and-gestures).
- **Haptic Feedback**: short vibrations for long-presses, gestures and held
  buttons. On by default. Android's own *Touch vibration* setting must be
  on too.
- **Album Art Colours on While Playing Screen**: the playing screen takes
  its bar and button colours from the album art. Off by default.
- **Flat Style**: drops the gloss from bars, buttons and icons.
- **Text Size**: Small, Normal, Large or Huge. Lines get taller with the
  text.
- **Navigation at Bottom**: moves each screen's title bar to the bottom of
  the screen.
- **Theme Scaling**: how a Rockbox theme, drawn for a small screen, is
  enlarged. **Fill** (the default) makes it as large as the space allows,
  softening the pixel edges very slightly; **Pixel Perfect** enlarges it
  only by whole steps (2×, 3×…), so every pixel stays exact but more of the
  screen can be left empty.
- **Own Theme in Landscape**: when on, landscape keeps theme settings of
  its own: the theme, its colours, font and the rest of what *Save Theme
  Settings* saves. Turn the phone and choose a theme or colours: the other
  orientation keeps what it had. Landscape starts as a copy of portrait.
  Off by default.
- **Panels**: what goes below the screen (beside it in landscape). See
  [Panels](03-interface.md#panels).
  - **Click Wheel**: a scroll wheel for one-thumb use, driven as Rockbox
    drives an iPod. Off by default. See [The click
    wheel](03-interface.md#the-click-wheel).
  - **Playlist**: the current playlist. Off by default.
  - **Panel Side in Landscape**: Right, Left, or None (no panel in
    landscape).
  - **Wheel Sensitivity**: how far to turn the wheel for each step: Low,
    Normal or High.
- **Rater: Skip Rated Tracks**, **Rater: Next Track After Rating**: the
  [Rater layout](04-while-playing-screen.md#the-rater-layout)'s two
  settings, also in its context menu. On by default. Native has them in
  *Settings › Playback › Ratings*, under its own **Rating Mode** switch.
- **Online Info**: lyrics, and artist, album and song information, looked
  up online. Off by default; while it's off, Folkbox never goes online. In
  Native it is under *Settings › Library and files*. See [Online
  Info](09-advanced.md#online-info).

## Time & Date

Not available: the phone keeps the time.

## Main Menu

Chooses which items the main menu shows and in what order. See [The main
menu](03-interface.md#the-main-menu).

## Manage Settings

Folkbox saves your settings as you change them, in Rockbox's `config.cfg`
format. *Manage Settings* works with `.cfg` files you keep yourself:

- **Browse .cfg Files**: load a `.cfg` file. Only the settings it contains
  change. You can also tap a `.cfg` file in the file browser.
- **Save .cfg File**: every setting.
- **Save Sound Settings**, **Save Theme Settings**: only those settings.
- **Reset Settings**: every setting back to its default (asks first).
- **Back Up Everything**: one `.zip` file with your settings (including
  theme sizes and Sound Settings per Output), ratings and play counts
  (`database_changelog.txt`), the playlists in your Playlist Catalogue, your
  smart playlists (`tagnavi_custom.config`), the playing queue (`current_playlist.m3u8`), bookmarks, shortcuts, the
  plugins' settings and the playback log. Everything in it is in Rockbox's
  own formats, so you can open it and use the files elsewhere. Save it
  somewhere off the phone, for example in a cloud folder.
- **Restore From Backup**: loads such a file (asks first).
  - Settings, bookmarks and shortcuts are replaced by the backup's.
  - Ratings and play counts are taken as *Import Modifications* takes
    them: only for tracks in the database whose ratings haven't changed
    since your last scan. If there's no database yet, scan your music folder
    first, then restore again.
  - Playlists are only added: one with the same name as a playlist you
    already have is left alone, so nothing of yours is overwritten. The
    playing queue comes back as the playlist `current_playlist.m3u8`.
  - Smart playlists are only added too, by name. Other lines in the
    backup's `tagnavi_custom.config` (database menus you wrote yourself)
    aren't restored; the file is in the backup if you want them.
  - The playback log is restored only if there's none.

Files saved here can be loaded by a Rockbox player, and Rockbox's `.cfg`
files load in Folkbox. Settings one side doesn't have are ignored. Android's
file picker chooses where to save and what to load. See [Advanced
topics](09-advanced.md#settings-files) for the format.
