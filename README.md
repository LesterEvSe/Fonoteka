<div align="center">

<img src="docs/icon.svg" width="220" alt="Fonoteka icon: two records on a shelf and a record that is also a musical note">

# Fonoteka

A personal Android app that keeps your music collection on the phone.<br>
It downloads the songs of your YouTube and Spotify playlists and plays them without internet.<br>
No server is needed.

</div>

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

![Library, player, Add and Sync screens](docs/screens.png)

1. In YouTube, press **Share** and choose **Fonoteka**, or paste links on the **Add** screen.
2. Press **Find**, then **Add and download**.
3. Open **Library** and tap a song. It plays without internet and with the screen off.

**Read the [user guide](docs/guide.md)** to learn everything else: Spotify playlists, daily sync,
backup, and what to do when something does not work.

**Do not uninstall the app to update it.** Install the new version over the old one, or all music is
deleted.

## Change the app

**Start with [docs/architecture.md](docs/architecture.md).** It explains in a few minutes how the app
works inside, which files to change for typical tasks, what must stay true and where the bottlenecks
are. You do not need to read the whole code first.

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
| `spotify` | Plain Kotlin module that reads Spotify's data file and links |
| `scripts` | The scripts above |

## Licence

GPL-3.0, see [LICENSE](LICENSE).
