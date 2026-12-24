# Architecture

For somebody who sees this code for the first time and wants to change something. It says where
things are, what must stay true, what is fragile, and which files a change touches. Details are in
the comments of the code.

- What the app does for the user: [guide.md](guide.md)
- Decisions, their reasons and the current state: [music-sync-strategy.md](../music-sync-strategy.md)
- Test results with real YouTube: [checks.md](checks.md)

**Find your task in [Where to change what](#where-to-change-what), then read
[What must stay true](#what-must-stay-true) and [Traps](#traps). You rarely need more than one package.**

## In short

One Android app in Kotlin, without a server or an account. It reads playlists, downloads one song at
a time into its own folder, writes everything into a Room database, and plays from there offline.

```mermaid
flowchart LR
  ADD[Add screen: links] --> DB[(Database: the queue is in it)]
  FILE[Spotify file or song link] --> DB
  DB --> SYNC[Sync: one song at a time]
  SYNC -->|read playlists, search, audio| YT[YouTube]
  SYNC -->|song is saved| DB
  SYNC -->|audio, cover| DISK[Files]
  DB --> UI[Screens]
  DB --> PLAY[Player]
  DISK --> PLAY
```

The parts do not call each other to report progress. **Sync writes to the database, and the screens
watch the database.** So everything also works after the app or the phone was restarted.

## Packages

The code is in `app/src/main/kotlin/app/musicapp`, and Spotify's formats are in their own module `spotify`.

| Package | Job | Start reading at |
|---|---|---|
| (root) | Creates all objects and connects them, by hand | [AppParts](../app/src/main/kotlin/app/musicapp/AppParts.kt) |
| `source` | Everything that YouTube can change: links, playlists, search, audio, covers | [AudioSource](../app/src/main/kotlin/app/musicapp/source/AudioSource.kt), [PlaylistReader](../app/src/main/kotlin/app/musicapp/source/PlaylistReader.kt) |
| `match` | Decides if a YouTube song is the same as a Spotify song. No Android, no internet | [Decision](../app/src/main/kotlin/app/musicapp/match/Decision.kt) |
| `library` | Database, files, settings, link check, Spotify import, backup | [Tables](../app/src/main/kotlin/app/musicapp/library/Tables.kt), [Library](../app/src/main/kotlin/app/musicapp/library/Library.kt) |
| `download` | Sync: when it runs, in which order, what happens after an error | [SyncRun](../app/src/main/kotlin/app/musicapp/download/SyncRun.kt) |
| `player` | Playback in the background, the saved queue | [PlaybackService](../app/src/main/kotlin/app/musicapp/player/PlaybackService.kt) |
| `ui` | Compose screens. Each screen has a view model with its state | [MainScreen](../app/src/main/kotlin/app/musicapp/ui/MainScreen.kt) |
| module `spotify` | Reads Spotify's data file and links. Plain Kotlin | [SpotifyReader](../spotify/src/main/kotlin/app/musicapp/spotify/SpotifyReader.kt) |

There is no dependency injection library. A class gets what it needs in its constructor, so tests can
give it a fake. New objects are created in `AppParts` and, for screens, in `ui/ViewModels.kt`.

## Main flows

**Add links.** `AddViewModel` → `LinkChecker` recognises each line without internet (`PastedText`,
`YouTubeLinks`), then asks YouTube for the name, one link per second. **Add** saves songs with the
state `QUEUED`, saves playlists as "must be read", and starts Sync. A shared link goes the same way.

**Sync.** `SyncScheduler` gives WorkManager one unique job. `SyncWorker` runs it and shows the
notification. The logic is in `SyncRun`, which repeats until nothing is left:

1. Read the playlists that must be read (`PlaylistSync`). New songs become `QUEUED`.
2. Download the next queued song (`DownloadQueue`).
3. If no song is queued, search for the next Spotify song (`MatchQueue`).
4. Wait 5 to 10 seconds.

At the end it reads the playlists that could not be read last time, and gets missing covers.

**Download one song.** `YouTubeAudio` asks YouTube as a Samsung TV app → `PlayerAnswer` chooses the
best audio, Opus first → `PlayerScript` unlocks the link by running YouTube's own script in Rhino →
`AudioDownloader` waits until the ad would have ended (`AdBreak`), saves parts of 10 MB to a `.part`
file and renames it when it is complete.

**Spotify.** The file or link → `spotify` module → `SpotifyImport` saves songs as `WAITING` → Sync
searches YouTube Music → `decide()` says `Sure`, `NotSure` or `NothingFound` → a sure song is queued,
the others wait on the Review screen → `Matches` saves the result and the user's choice.

**Play.** `LibraryViewModel` → `PlayerConnection` → `PlaybackService` (Media3). The player reads only
local files. A song changes its form on the way: `Track` → `toMediaItem` (`QueueSongs.kt`) →
`NowPlaying` for the screen. A new detail on the player screen must pass through all three.
`QueueSaver` and `QueueLoader` keep the list and the position while the app is closed.

**Backup.** `LibraryBackup` writes a copy of the database. Restore reads and checks it, replaces all
rows in one transaction, and `Library.repair()` puts songs without a file back into the queue.

## Data

| Table | One row is |
|---|---|
| `tracks` | A song in the library, with its state and file names |
| `links` | A YouTube video or Spotify song that belongs to a track. The key is source and ID |
| `playlists`, `playlist_tracks` | A playlist, and a song at one position in it |
| `imported_songs` | A Spotify song and the state of its match |
| `possible_songs` | A search result, for the Review screen |
| `imported_playlist_songs` | A position in a Spotify playlist, also for songs without a match |

```text
Track:         QUEUED → DOWNLOADING → READY        → QUEUED if its file is missing
                                    → FAILED       → QUEUED by the Sync button, daily sync or Retry
                                    → UNAVAILABLE  → QUEUED only by Retry

Spotify song:  WAITING → MATCHED
                       → NEEDS_REVIEW → MATCHED or REJECTED by the user
                       → FAILED       → WAITING by the Sync button or daily sync
```

**The Sync button does more than start Sync.** It also marks all YouTube playlists for reading, gives
failed songs a new chance and ends a pause. Daily sync does the same but respects a pause. Every other
start (`scheduler.start()`, for example after **Add**) only continues with what is waiting.

- **Files:** `files/audio/VIDEO_ID.webm` or `.m4a`, and `files/covers/VIDEO_ID.jpg`, in the app's private folder.
- **Settings outside the database:** `settings` (Wi-Fi only, links not added yet), `pause` (until when
  Sync waits), `queue` (the player's list). They are not in the backup.

## What must stay true

These rules protect the user's music. The tests check most of them.

1. A file without `.part` is complete. It gets its final name only by an atomic move.
2. The file is saved first, and the state becomes `READY` after it. `Library.repair()` corrects a
   difference at the start of every Sync.
3. The app never deletes a finished song. There is no code for it today.
4. One video is one track. If a Spotify song matches a video that is in the library, it gets a second link to the same track.
5. The search never changes a choice of the user (`Matches.saveIfWaiting`).
6. Only one Sync runs at a time: one unique job and a lock in `SyncRun`. Restore uses the same lock.
7. A refused song is not a bad song. It must never become `UNAVAILABLE`.
8. YouTube's formats are known only in `source`, Spotify's only in `spotify`.
9. No sign-in, passwords or cookies. The log has no links, internet addresses or lists of songs (`describeError`).
10. `applicationId` and the signing key never change, or Android sees another app without the music.

## Errors

The type of an exception decides what happens to the whole queue. Choose it carefully.

| Exception | Meaning | What Sync does |
|---|---|---|
| `YouTubeRefusedException` | 403, 429, "not a bot", CAPTCHA | Puts the song at the end, pauses 30 minutes, then 1 hour, up to 8 hours |
| `NoSpaceException` | Less than 500 MB would stay free | The same pause |
| `IOException`, also `NetworkNotAllowedException` | Connection lost, or no Wi-Fi while only Wi-Fi is allowed | Tries again soon. After 5 times the song is `FAILED`. A missing or not allowed network is not counted |
| `SongUnavailableException` | Private or removed | Song `UNAVAILABLE`, continues |
| `AudioNotFoundException`, others | This song did not work | Song `FAILED`, continues |
| `ReadingException` | A playlist, title or search is not readable | Notes the problem, continues |
| `SpotifyException` | A Spotify link or file is not readable | Not in Sync: the Add screen shows the reason |
| `BadCopyException`, `NewerCopyException` | The backup file is damaged, or from a newer version | Not in Sync: the library is not changed |

Ten failed songs in a row also start a pause, because then the problem is not in the songs.

Follow Sync in the log with the tag `Sync`: `adb logcat -s Sync`. Other tags: `Add`, `Spotify`, `Backup`, `Player`.

## Bottlenecks

| Where | Why | What to know before "improving" it |
|---|---|---|
| **Audio from YouTube** (`source`) | The most fragile part. YouTube changes it without notice and sometimes refuses everything with "not a bot" | A refusal is usually not a bug in our code. More requests make it worse |
| Speed: about 15 seconds per song, 4 to 6 hours for 1,000 | The ad time (about 6 s) and the pause between songs, not the internet speed | Without the ad time YouTube answers 403. Parallel downloads or shorter pauses risk a block |
| Memory: about 180 MB for a moment | `PlayerScript` runs a script of YouTube in an interpreter. Android cannot run Rhino's faster mode | One script is kept for a whole Sync and freed at the end. That is why the manifest has `largeHeap` |
| Long work in the background | Android stops it after 6 hours, or earlier if it started while the app was closed. Xiaomi HyperOS can be stricter | Sync can stop at any point and continues from the database |
| Playlists with many pages | 1.5 seconds between pages of about 100 songs | On purpose, for the same reason as above |
| Large libraries | The song list is loaded whole and searched in memory. `repair()` looks at every song at the start of Sync. While the Sync screen is open, all files are measured after every change | Tried with 1,000 songs in the emulator. More is not measured |

## Where to change what

| Task | Files | Remember |
|---|---|---|
| Downloads stopped working | See [When YouTube changes something](#when-youtube-changes-something) | Read the log before the code |
| Change a text | `app/src/main/res/values/strings.xml` | All texts are there. Only English exists |
| Colors, icon | `ui/Theme.kt`, `res/drawable/ic_launcher_*`, [design.md](design.md) | Text needs a contrast of 4.5 |
| New button or setting in Sync | `ui/SyncScreen.kt`, `ui/SyncViewModel.kt`, `library/Settings.kt` | |
| New information about a song, for example the year | A nullable field in `Track`, `FoundSong` or `SongDetails`, `Library.insertSong`, `TrackDao.addMissingDetails`. For the player also `toMediaItem` and `NowPlaying` | First find out where it comes from: nothing reads a year today. Then [change the database](#change-the-database) |
| Repeat | `player/PlayerConnection.kt`, `ui/NowPlayingScreen.kt`, `player/SavedQueue.kt`, `player/QueueSaver.kt`, `player/PlaybackService.kt` | Media3 has `repeatMode`. Do the same as for shuffle: the button, the event that saves it, and setting it again in the service |
| Delete one song | See [Delete one song](#delete-one-song) | It is less simple than it looks |
| Own playlists | A new value in `Source`, `library/PlaylistDao.kt`, the Library screen | Sync reads only `YOUTUBE` playlists. `sourceId` must be unique, use a UUID like `SpotifyImport` |
| Music files that the user already has | A new value in `Source`, `library/MusicFiles.kt`, an import next to `SpotifyImport` | Sync and `repair()` look only at tracks with a `YOUTUBE` link, so they leave such songs alone. A backup has no audio: decide what happens to them after a restore |
| Better matching | `match/Decision.kt`, `match/SongTitle.kt`, `match/Names.kt` | Add an example to the test first. A wrong song is worse than one more question |
| Spotify changed its file | `SpotifyDataFileReader.kt` in `spotify` | Nothing outside that module |
| Automatic Spotify sync (needs Premium) | A new `SpotifyReader`, one line in `SpotifyReaders.kt` | `SpotifyImport.save()` already adds only what is new |
| Another music site | New `AudioSource`, `SongReader` and `PlaylistReader`, a value in `Source`, `PastedLink` | The biggest change. `TrackDao` and `PlaylistDao` have `YOUTUBE` in their queries, and files are named only by the video ID |

### When YouTube changes something

Read the line "Did not save" or "The queue stops" in the log.

| The log says | Look at |
|---|---|
| "not a bot", CAPTCHA, 429 | Not at the code. Stop all tests and wait a day. See [checks.md](checks.md) |
| `HTTP 403 for the audio file` | `AdBreak.kt`: was the waiting time right? Then `PlayerScript.kt`: a link that is not unlocked is refused too. Then `YouTubeClients.kt` |
| "No link function", "could not unlock", "No signature timestamp" | `PlayerScript.kt`. Compare with [yt-dlp/ejs](https://github.com/yt-dlp/ejs) |
| "No player script on YouTube's page" | `findScriptId` in `YouTubeAudio.kt` |
| `ReadingException` for playlists or search | A new version of NewPipeExtractor in `gradle/libs.versions.toml`, together with the versions of nanojson and Rhino that it uses |

Let the pause run while you read. The Sync button and **Try now** skip it, and every new refusal makes
the next pause longer.

The values in `YouTubeClients.kt` are the same as in
[yt-dlp](https://github.com/yt-dlp/yt-dlp/blob/master/yt_dlp/extractor/youtube/_base.py), which is
usually repaired within days. That file also has the iOS Producer app as a second way. **The app does
not switch to it by itself**: give it to `YouTubeAudio` in `AppParts`. It has only AAC audio.

### Delete one song

This does not exist yet, and it changes rule 3, so the user must agree first. A plan that works with the rest:

1. **Keep the track and its links, with a new state such as `REMOVED`.** If the rows are deleted, the Sync button adds the song again from its YouTube playlist.
2. **Save the state first, then delete the files.** The other way round, a crash leaves `READY` without a file, and Sync downloads the song again.
3. **`Library.repairSong`** must leave removed songs alone. Today a song with a file becomes `READY`. It also works with a list read earlier, so a song deleted during `repair()` can return: let the query check the old state too.
4. **`Library.addSong` and `LinkChecker`** know the song. Decide what happens if the user adds it again: probably it should return to `QUEUED` instead of "already added".
5. **`PlaylistDao.watchAll`** would count it as not downloaded.
6. **The player:** remove it from the current list. The saved queue already skips songs that are not `READY`.
7. **An older backup** brings it back. That is probably what the user expects.

Queue, Retry, failed songs, song lists and progress ask for exact states, so they need no change. Do not
wait for the lock in `SyncRun`: a Sync can hold it for hours.

### Change the database

1. Change the table and increase `MusicDatabase.VERSION`.
2. Add a migration. Room writes it itself (`AutoMigration`) for new tables and nullable columns. Never use a destructive migration.
3. A new table also goes into `MusicList` and `BackupDao`, or backups miss it. A new column needs nothing.
4. Build once, and commit the new file in `app/schemas`.
5. Add the old version to `MigrationTest`.

The names of enum values are saved in the database, so never rename them. For a new value also increase
the version, with an empty migration. Otherwise an older app calls a newer backup damaged, not newer.

## Traps

- `NewPipe.init` is global, and the last call wins. So `NewPipeReader` and `YouTubeSearch` must get the same `OkHttpClient`.
- There are two HTTP clients in `AppParts`. `downloadHttp` obeys "Only on Wi-Fi" for every request. `readingHttp` does not, because a pasted link may be checked on mobile data. Audio and covers must use the first one. Reading playlists and searching during Sync use the second one, so only WorkManager stops them when Wi-Fi is lost.
- Blocking code runs inside `runInterruptible`, or **Stop** does not work. After an error first check if the work was only stopped (`ensureActive`). A stopped download says nothing about the song.
- File names are video IDs, where upper and lower case differ. They must stay in the app's internal storage.
- A Spotify playlist in the file has no ID. `SpotifyImport.pairUp` finds the old one by name and common songs.
- A Spotify song link gives the title but no artist, so it always goes to Review.
- The player's saved queue has track IDs. After restoring a backup with other IDs it can show other songs.
- Sync wakes up by itself after a pause. For tests without YouTube, stop it or remove the app.

## Build and test

| Command | Does |
|---|---|
| `scripts/setup.sh` | Installs the JDK and the Android SDK into the home folder |
| `scripts/check.sh` | All tests and lint, about 1.5 minutes. Needs no internet and no emulator |
| `scripts/install.sh` | Builds the app and starts it in the emulator |
| `scripts/release.sh` | The signed APK for the phone |

One test class: `bash -c '. scripts/env.sh && run_gradle :app:testDebugUnitTest --tests "*SyncRunTest"'`

The tests have the same packages as the code. Robolectric gives them a real database, and a local web
server plays YouTube. The most useful ones to read:

| Test | Shows |
|---|---|
| `download/SyncRunTest` | How Sync reacts to every kind of error |
| `download/AudioDownloaderTest` | Interrupted and damaged downloads |
| `library/MatchesTest`, `library/SpotifyImportTest` | Decisions of the user and repeated imports |
| `match/UsualCases`, `match/AsideCases` | Examples of songs that are the same or not |
| `library/MigrationTest`, `library/RestoreTest` | Updates and backups |

They prove our own logic, not that YouTube still answers the same way. After a change in `source`,
download one freely licensed song in the emulator, then three. Do not start with a whole playlist.

## Keep this file true

Change it in the same commit if you add or remove a package, a table, a state, a flow, an exception,
a rule or a bottleneck. Do not describe single functions here: the code does that better.
