# MusicApp

A personal Android app that downloads the songs of your YouTube and Spotify playlists
and plays them without internet. No server is needed.

For now it is only the empty app. The plan is in [music-sync-strategy.md](music-sync-strategy.md).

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

It runs the unit tests and Android lint.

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
| `spotify` | Plain Kotlin module that will read Spotify song lists |
| `scripts` | The scripts above |

## Licence

GPL-3.0, see [LICENSE](LICENSE).
