<img src="docs/icon.svg" width="120" alt="Fonoteka icon: two records on a shelf and a record that is also a musical note">

# Fonoteka

A personal Android app that keeps your music collection on the phone. It downloads the songs of
your YouTube and Spotify playlists and plays them without internet. No server is needed.

The project folder and the code use the working name MusicApp. The plan is in
[music-sync-strategy.md](music-sync-strategy.md).

## Why this name and icon

A *fonoteka* (фонотека) is a collection of recordings that somebody keeps, puts in order and
listens to. The app does the same: it loads music, sorts it into playlists and plays it.

The icon shows both sides of it. The records on the shelf are the collection. The record in front
has a stem and a flag, so it is also a musical note: the collection is there to be played.

The colors are a city in the evening: a calm dark violet sky with bright pink, coral and gold
lights. The dark background lets the covers stand out, and pink marks what you can press.

More about the design is in [docs/design.md](docs/design.md).

## Use

1. **Add**: paste links to YouTube songs, albums and playlists or to Spotify songs, one per line,
   and press **Find**. Check what was found and press **Add and download**. You can also use
   **Share** in YouTube or Spotify. YouTube playlists must be public or unlisted.
2. **Spotify playlists**: request your *Account data* on Spotify's privacy page. When the ZIP file
   arrives, press **Open Spotify file** on the **Add** screen. The app looks for the songs on
   YouTube Music and asks you when it is not sure.
3. **Sync**: press **Sync** to get the new songs of your YouTube playlists. The screen also shows
   the progress, the songs that did not work and the songs that need your decision.
4. **Library**: tap a song to play it. It works without internet and with the screen off.
5. **Backup**: **Save a copy** on the **Sync** screen writes your list of songs and playlists to a
   file, without the music. Removing the app deletes the music. After **Restore**, the app
   downloads the songs again.

Songs are downloaded only on Wi-Fi, unless you change the switch on the **Sync** screen. One song
takes about 15 seconds. For hundreds of songs, connect the charger: if the phone restarts or loses
Wi-Fi while the app is closed, Android otherwise continues the work with long breaks.

## Prepare a computer

You need Linux (x86_64), about 12 GB of free disk space and internet.

```sh
scripts/setup.sh
```

It puts JDK 21 in `~/.jdks` and the Android SDK in `~/Android/Sdk`, and creates the virtual
device `musicapp`. `sudo` is not used. It asks you to accept the Android SDK licences.
You can run it again at any time.

## Run

```sh
scripts/install.sh
```

It builds the app, starts the emulator if needed, installs the app and opens it.

## Test

```sh
scripts/check.sh
```

It runs the unit tests and Android lint. The tests do not need internet or the emulator.

If you change a table of the database, increase its version, add a migration and commit the new
file in `app/schemas`. Without a migration an update cannot keep the music list.

## Build for your phone

```sh
scripts/release.sh
```

The signed file is `app/build/outputs/apk/release/musicapp.apk`. Send it to the phone,
open it and allow the installation. The app needs Android 13 or newer.

**Back up `~/.config/musicapp`.** The first run creates your signing key there. Android
accepts an update only if it is signed with the same key. If the key is lost, you must
uninstall the app before installing a new version, and that deletes all downloaded music.

## Folders

| Folder | Contains |
|---|---|
| `app` | The Android app |
| `spotify` | Plain Kotlin module that reads Spotify's data file and links. The app does not use it yet |
| `scripts` | The scripts above |

## Licence

GPL-3.0, see [LICENSE](LICENSE).
