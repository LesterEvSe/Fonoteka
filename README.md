# MusicApp

A personal Android app that downloads the songs of your YouTube and Spotify playlists
and plays them without internet. No server is needed.

Now it can download songs, playlists and albums from YouTube links. The player and Spotify come
later. The plan is in [music-sync-strategy.md](music-sync-strategy.md).

## Use

1. **Add**: paste YouTube or YouTube Music links, one per line, and press **Find**. Check what was
   found and press **Add and download**. Playlists must be public or unlisted.
2. **Sync**: press **Sync** to get the new songs of your playlists. The screen also shows the
   progress and the songs that did not work.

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
