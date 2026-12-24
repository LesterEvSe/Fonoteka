# MusicApp: plan

Version 0.7, 23 December 2026. Replaces the server-based draft of 14 December.

This is the only planning document: what we build, why, where we are and what comes next.

## Progress

**Next:** the short test with real YouTube, then the first test on the phone.

- [x] Step 0. Test the risky parts
- [x] Step 1. Project and scripts
- [ ] Step 2. YouTube to phone (the code is ready and passes with a local test server, the test with real YouTube is left)
- [x] Step 3. Library and player (tested in the emulator, sound and headphones are tested on the phone)
- [ ] Step 4. Spotify import (the code is ready, the test with a real data file is left)
- [x] Step 5. Backup and automatic sync

Update this section at the end of every step.

## 1. Goal

An Android app for one person that:

1. takes songs from YouTube and Spotify playlists;
2. stores the music on the phone and plays it without internet;
3. shows a cover picture for every song;
4. gets new songs when you press **Sync**;
5. costs nothing and needs no server.

## 2. Decisions

| Topic | Decision | Why |
|---|---|---|
| Server | None. The phone does everything | Servers caused too much trouble, and the playlist itself already connects your devices |
| Storage | All songs are kept on the phone | Music must play without internet. A cache of 200 songs would fail offline |
| Audio quality | Best audio YouTube has, saved without conversion | About 4 GB per 1,000 songs, so compression is not needed |
| Sources | YouTube and Spotify | Nothing else is needed now. Other sites may come later |
| Language | Kotlin | It works directly with Android downloads, background work and media |
| Existing apps | Write our own small app, do not fork YTDLnis | YTDLnis has about 55,000 lines, and we need a small part of it |
| YouTube access | NewPipeExtractor library, used unchanged, for playlists, albums and search. YouTube's oEmbed address for single songs. Our own small code for audio | YouTube refuses NewPipeExtractor's audio links at random, and our code passed the test |
| Spotify access | A small separate module | Spotify changes its API and rules often. A change there must not affect the rest of the app |
| Adding music | One **Add** screen for all YouTube and Spotify links | There are many links, so you paste them together and the app decides what each one is |
| Player | Built into the app | Covers and offline playback work without a second app, tags or audio conversion |
| Licence | GPL-3.0, already in the repository | NewPipeExtractor uses the same licence |
| Testing | Android emulator on the laptop | The real phone is only for using the finished app |

Two of these are different from the 14 December draft. It said not to write an Android app or a player at first. Without a server the app is required, and a built-in player is the simplest way to show covers.

### Removed from the old draft

The Redmi Note 9 server, Termux, Syncthing, Tailscale, the HTTP API, the Telegram bot, rclone and yt-dlp.

## 3. How you will use it

**Adding music**

Open **Add** and paste one link or many, one per line. The app recognises each link and shows what it found before downloading.

| Link | What the app does |
|---|---|
| YouTube or YouTube Music song | Downloads it |
| YouTube or YouTube Music playlist, album | Adds it to Sync and downloads all songs |
| Spotify song | Finds it on YouTube Music, and you confirm the match |
| Spotify playlist or album | Explains that Spotify gives only the name, and how to get the data file. A YouTube Music link of the same album works |
| Spotify data file | Adds all your Spotify playlists at once, no links needed |
| Anything else, or a broken link | Shows a clear message. The other links continue |

Without Premium, a Spotify playlist link gives only the name and the cover, not the list of songs. That is why the data file is needed. It has all your playlists in one file.

**YouTube**

1. Set your playlist to *Public* or *Unlisted*. The app never signs in to Google, so it cannot read private playlists or Liked videos.
2. Paste the playlist link on the **Add** screen once.
3. Add songs to that playlist from any device, as you do now.
4. Press **Sync** on the phone. Only new songs are downloaded.

**Spotify, without Premium**

1. Request *Account data* on Spotify's privacy page. The file contains your playlists with song, artist and album names.
2. Open the file on the **Add** screen. The app finds each song on YouTube Music and downloads it.
3. Check the songs the app is not sure about and choose the right one.
4. For a new song, use **Share → MusicApp** in Spotify, or add it to your YouTube playlist.

This is an import, not automatic sync. Automatic sync needs Spotify's official API, which requires a Premium account. The unofficial reader from the old draft has failed its daily test since 1 November, and using it breaks Spotify's rules.

**Screens**

| Screen | Shows |
|---|---|
| Library | All songs with covers, search, playlists |
| Add | A field for links, a button for the Spotify file, and what was found |
| Now playing | Large cover, play, pause, next, position, shuffle |
| Sync | Playlists, **Sync** button, progress, errors |
| Review | Uncertain Spotify songs with possible matches |

## 4. How it works inside

This section is the original design with its reasons. The code as it is now is described in
[docs/architecture.md](docs/architecture.md). If they differ, that file is right.

```mermaid
flowchart LR
  YT[YouTube playlist] --> SYNC[Sync]
  SP[Spotify file or shared link] --> MATCH[Find on YouTube Music]
  MATCH -->|sure| SYNC
  MATCH -->|not sure| REVIEW[You choose]
  REVIEW --> SYNC
  SYNC --> DOWN[Download audio and cover]
  DOWN --> LIB[(Library on the phone)]
  LIB --> PLAY[Player, works offline]
```

### Code structure

The project has two modules:

- `spotify`: a small Kotlin module that reads song lists from Spotify. It has no Android code, so it is tested on the laptop.
- `app`: the Android app, split into packages by purpose.

| Package in `app` | Job |
|---|---|
| `source` | Reads songs from YouTube and from the `spotify` module. Another site can be added later |
| `match` | Finds a Spotify song on YouTube Music and decides: sure, not sure or nothing found |
| `download` | Saves audio and covers, continues after an interruption |
| `library` | Database and files |
| `player` | Playback, notification, lock-screen controls |
| `ui` | Screens |

All YouTube code stays behind one interface. Reading (playlists, search, covers) and audio links are separate parts, because audio breaks more often. Our code asks for audio as YouTube's TV app and waits until the ad before the song would have ended. The fallback is the iOS Producer app, which gives only AAC. The details of both apps are in one file, and the app does not switch by itself.

### The Spotify module

The app never talks to Spotify directly. It asks a **Spotify reader** for songs, and every reader returns the same simple data. Fields that a reader does not know stay empty.

```kotlin
interface SpotifyReader<Input> {
    suspend fun read(input: Input): List<SpotifyItem>
}

data class SpotifyItem(
    val type: SpotifyType, // SONG, ALBUM or PLAYLIST
    val name: String,
    val coverUrl: String?,
    val spotifyId: String?,
    val songs: List<SpotifySong>, // empty if the reader knows only the name
    val skipped: Int, // podcasts and other entries that are not songs
)

data class SpotifySong(
    val title: String,
    val artist: String?,
    val album: String?,
    val seconds: Int?,
    val coverUrl: String?,
    val spotifyId: String?,
)
```

This is all the app knows about Spotify. The input is a link or the data file, as the ZIP that Spotify sends.

| Reader | Needs | When |
|---|---|---|
| Data file | Your Spotify *Account data* file | Step 4 |
| Link | Internet, no account. Gives only the name and cover | Step 4 |
| Official API | Spotify Premium | Later, if you get Premium |
| Other service or unofficial reader | Depends on the service | Only if the others stop working |

Rules that keep this easy to change:

- **One place.** Spotify addresses, field names and file formats exist only in the `spotify` module. The database, matching, player and screens do not know them.
- **One reader, one file.** To fix or replace a reader, change that file and its line in the list of readers.
- **Readers are independent.** If one breaks, the app shows a clear message, and the other readers, YouTube sync and your music keep working.
- **Your library does not depend on the reader.** Matches are saved in the app, so changing a reader does not download songs again or lose your choices.
- **Each reader has its own test** with a saved example of Spotify's answer. When Spotify changes something, we save the new answer, and the test shows what to fix.

A fix still means building and installing a new version of the app (`scripts/release.sh`). An update keeps your music.

### Libraries

Versions checked on 23 December 2026.

| Purpose | Library | Version |
|---|---|---|
| Language and build | Kotlin, Android Gradle Plugin, Gradle | 2.5.0, 9.5.3, 9.9.4 |
| Screens | Jetpack Compose | 2026.12.00 |
| Database | Room (SQLite) | 2.8.5 |
| Player | Media3 | 1.11.2 |
| Background sync | WorkManager | 2.12.0 |
| Covers | Coil | 3.7.0 |
| Network | OkHttp | 5.5.1 |
| YouTube | NewPipeExtractor | 0.27.2 |

### Data

The old draft left this part for you to design. This is my proposal, so please check it.

| Table | Contains |
|---|---|
| `tracks` | Title, artist, album, length, audio file, cover file, state |
| `links` | Which YouTube video or Spotify song belongs to which track, and whether you chose it yourself |
| `playlists` | Name, source, link, last sync |
| `playlist_tracks` | Songs in each playlist and their position. The same song can be in a playlist twice |
| `imported_songs` | Every different Spotify song and its state: waiting, matched, needs review, failed, rejected |
| `possible_songs` | Search results for a Spotify song, best first |
| `imported_playlist_songs` | The full order of a Spotify playlist, also of songs without a match |

Rules:

- **A song is identified by its link** (source and ID). The same link is never downloaded twice.
- **Duplicates:** if a Spotify song matches a YouTube video already in the library, both links point to one file.
- **Your choices win.** Sync never changes a match you made by hand.
- **Nothing is deleted automatically.** If a song disappears from a playlist or from YouTube, the file stays on the phone.
- **Interruptions are safe.** A download goes to a temporary file and enters the library only when it is complete.
- **A backup has every table.** A new table must also be added to `BackupDao`.

Song states: `queued → downloading → ready`. A Spotify song gets a track only after it is matched. Until then its state is in `imported_songs`. A failed song is either retried later (no internet, too many requests, refused by YouTube) or marked unavailable (video removed or private). If YouTube refuses a download, the whole queue stops and continues later. A refused song is never marked unavailable.

### Files

- **Audio:** usually Opus in a WebM file at 140–160 kbps, or M4A if there is no Opus. The player supports both.
- **Covers:** a separate picture for each song. Square album art is preferred. A video thumbnail is cropped to a square.
- **Place:** the app's own folder. App updates keep it, but **uninstalling the app deletes the music**. This is why backup is part of the plan (step 5).
- **Other players:** the files will not contain title or cover tags, so other players will not show them properly. Export with tags is on the "later" list.

## 5. Steps

Each step ends with something you can check. The app becomes usable after step 3.

### Step 0. Test the risky parts

Small tests on the laptop, before any app code. Only freely licensed music is used.

- Read a YouTube playlist with more than 100 songs.
- Search YouTube Music, download three songs and check their quality and covers.
- Download 30 songs in a row and see whether YouTube blocks it.
- Look up a shared Spotify link.

**Done when:** results are written in `docs/checks.md`. If one way fails, another one is tested, and this plan is updated.

### Step 1. Project and scripts

- Android project, scripts (section 6) and README.
- An empty app that starts in the emulator.

**Done when:** one command builds the app, and another starts it in the emulator.

### Step 2. YouTube to phone

- First, move the tested audio code into the app and download a few songs in the emulator. Check memory and time.
- **Add** screen for YouTube links: one or many, songs and playlists. Links already added are skipped.
- Press **Sync**, download audio and covers.
- Progress, errors, retry, Wi-Fi only by default.

**Done when:** 20 links pasted together are recognised, including a repeated one and a broken one, a playlist is downloaded, a second sync downloads 0 songs, and turning Wi-Fi off in the middle leaves no broken or duplicate songs.

### Step 3. Library and player

- Song list with covers, search, playlists and the Now playing screen.
- Playback with the screen off, notification, lock-screen and headphone controls. Media3 provides most of this, so we write only the screens and the queue.
- **Share → MusicApp** from YouTube. The link opens the **Add** screen like a pasted link.

**Done when:** everything works in airplane mode, including covers, and a shared YouTube link is accepted in the emulator.

### Step 4. Spotify import

- The **Add** screen opens the Spotify data file and accepts links to single Spotify songs, also through **Share → MusicApp**.
- Find songs on YouTube Music, show uncertain ones for review.
- Compare title and artist with clear rules, without points or percentages. Only a few additions such as "Remastered 2011" are ignored. Any other word, such as "Live" or "Remix", means a different song.
- Names in Cyrillic and Latin letters are compared by sound: Океан Ельзи is Okean Elzy.
- Search does not return the album of a song. The album from Spotify is used only to notice concert albums, which always go to review.
- The data file has no song length, except for your own local files. If the length is known, it is compared too. If not, a song is accepted automatically only when title and artist clearly match an official YouTube Music song. Everything else goes to review.
- A Spotify song link gives the title and cover but not the artist, so you choose the right match.
- If the file has no Spotify IDs, a song is recognised by title, artist and album instead.
- Importing a newer file adds only what is new. It never removes songs or changes your choices. Songs missing from the newer file move to the end of the playlist.
- Playlists in the file have no ID. If several have the same name, those with the most common songs belong together. A renamed playlist is a new one, and the old one stays.

**Done when:** on 50 of your songs at least 90% are matched correctly without help, wrong matches can be corrected in the app, and a song with a known length is never accepted automatically if it differs by more than 10 seconds. The real share buttons are tried on the phone.

### Step 5. Backup and automatic sync

- **Save a copy** writes the app's own database to one file, and **Restore** reads it back. There is no separate backup format. You can put the file on Google Drive.
- After a restore, songs without a file go back into the download queue. The app already does this when a file is missing.
- Restore replaces the whole list at once. If it is stopped in the middle, the old list stays.
- Optional daily sync on Wi-Fi.
- One line with used and free space on the **Sync** screen.

**Done when:** the library is restored on a clean install.

The backup does not contain the audio, so a song already removed from YouTube cannot be restored from it.

### Later, only if needed

These are left out on purpose. We add one only when you miss it.

- Spotify album links, and connecting a Spotify playlist link to the data file
- Saved albums from the Spotify data file
- Information about songs, for example lyrics, year, genre or your own notes
- Automatic Spotify sync, if you get Premium
- Newgrounds and other sites
- Export with title and cover tags for other players
- Smaller files or freeing space, if the phone gets full
- Deleting one song, own playlists and repeat

## 6. Scripts and tools

These are written in step 1.

| File | Job |
|---|---|
| `scripts/setup.sh` | Prepares a new device: installs JDK 21 and the Android SDK into the home folder, without sudo |
| `scripts/check.sh` | Runs all tests and code checks |
| `scripts/install.sh` | Builds the app and starts it in the emulator |
| `scripts/release.sh` | Builds the APK file that you install on your phone |
| `scripts/try-matching.sh` | Tries the matching on your Spotify file and prints only counts |

## 7. How the work goes

1. One step at a time, in the order above.
2. Code is easy to read: small files with one purpose, clear names, blank lines between logical parts.
3. Sync, matching and download logic have automatic tests that work without internet. Real YouTube downloads are tested separately.
4. After each step you get a short report: what works, what does not, and what to try.
5. If a test shows that the plan is wrong, the plan is changed first and the code second.
6. After each step, the Progress section is updated.
7. Commit messages follow [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/): `type(scope): description`.

| Type | Use for | Example |
|---|---|---|
| `feat` | New function | `feat(player): show cover on lock screen` |
| `fix` | Bug fix | `fix(download): continue after lost connection` |
| `docs` | Plan, README | `docs: add project plan` |
| `test` | Tests only | `test(spotify): add data file example` |
| `refactor` | Code change without new behaviour | `refactor(match): split scoring` |
| `build` | Gradle, libraries | `build: update NewPipeExtractor` |
| `chore` | Scripts and other work | `chore: add setup script` |

The scope is optional. It is the module or package name: `spotify`, `source`, `match`, `download`, `library`, `player` or `ui`.

## 8. Rules

- Never take audio from Spotify. It gives only the song list.
- Never ask for your Google or Spotify password, and never store cookies.
- Never delete music without your confirmation.
- Never commit music, personal playlists, Spotify data files or keys.
- Use only freely licensed music in tests and examples.
- The app is for personal use. YouTube's terms do not allow downloading without permission, so it will not go to Google Play. Check the legal side before publishing it anywhere.

## 9. Risks

| Risk | Chance | What we do |
|---|---|---|
| YouTube changes and downloads stop | High | Update the TV app details, using yt-dlp as the example. The fallback is the iOS Producer app. Downloaded music keeps playing |
| YouTube limits requests | High | Download one song at a time, with pauses. Stop the queue when YouTube refuses, and continue later |
| Spotify changes its API, links or file format | High | Fix or replace one reader. Everything else keeps working |
| Wrong song matched from Spotify | Medium | Strict automatic matching, review screen, manual choice |
| The phone stops background sync. Xiaomi HyperOS is known for this, and Android slows down work that starts while the app is closed | High | Advise the charger for long imports. Show progress in a notification, continue from the same place, and guide you to the Autostart and battery settings |
| App removed or phone lost | Low | Backup file (step 5) |
| Android limits apps from outside Google Play in 2027 | Medium | Installing from the laptop over USB stays allowed |
| The emulator behaves differently from the real phone | Medium | After step 3, check background playback and sync on the phone |

## 10. What I need from you

| What | When |
|---|---|
| A few of your YouTube links, playlists must be public or unlisted | Step 2 |
| Spotify *Account data* file. Request it early, because Spotify needs time to prepare it | Step 4 |

### Putting the app on your phone

The phone is a POCO X8 Pro, 256 GB, Xiaomi HyperOS 3.0.304.0. It is not needed for development. After step 3:

1. `scripts/release.sh` builds one APK file.
2. Send the file to the phone, for example through Google Drive, and open it.
3. Allow the installation when Android asks.
4. Turn on **Autostart** and turn off battery limits for the app, so that HyperOS does not stop sync.

Later versions are installed the same way, over the old one. The music stays.

## 11. Sources

- NewPipeExtractor: https://github.com/TeamNewPipe/NewPipeExtractor
- yt-dlp, the example for our audio code: https://github.com/yt-dlp/yt-dlp and https://github.com/yt-dlp/ejs
- YTDLnis: https://github.com/deniscerri/ytdlnis
- Spotify access tiers, Premium requirement: https://developer.spotify.com/personal/documentation/web-api/concepts/access-tiers
- Spotify data file contents: https://support.spotify.com/us/article/understanding-my-data/
- Spotify link lookup (oEmbed): https://developer.spotify.com/documentation/embeds/reference/oembed
- SpotifyScraper, failing daily test: https://github.com/AliAkhtari78/SpotifyScraper/issues/166
- Media3 supported formats: https://developer.android.com/media/media3/exoplayer/supported-formats
- Android app storage: https://developer.android.com/training/data-storage/app-specific
- Android developer verification: https://support.google.com/android-developer-console/answer/16561738
