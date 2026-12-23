# Step 0: test results

Tests were run on 23 December 2026 on the laptop, from a home connection in Ukraine, without signing in.

Versions: NewPipeExtractor 0.27.2 (the newest official release), OkHttp 5.5.1, Kotlin 2.5.0, Gradle 9.9.4, JDK 21.

## Result in short

**Reading playlists, search, covers and downloading work. For downloading we use our own small code, because YouTube refuses NewPipeExtractor at random.**

| Question | Result |
|---|---|
| 1. Playlist with more than 100 songs | Works |
| 2. Search in YouTube Music | Works, but the library does not return the album of a song |
| 3. Download three songs with covers | Works, 3 of 3 |
| 4. Download 30 songs in a row | Works, 30 of 30. The first try with NewPipeExtractor failed |
| 5. Spotify link | Works, gives only name and cover |

## 1. Playlists

| Playlist | YouTube says | Read | Without a title | Pages |
|---|---|---|---|---|
| Kevin MacLeod, Creative Commons | 286 | 280 | 6 | 3 |
| All Kevin MacLeod music | 1,555 | 1,501 | 54 | 12 |
| Album "Light Electronic" | 19 | 19 | 0 | 1 |

- Songs read plus items without a title always equals the number YouTube gives. Nothing was lost.
- The order is the same as in YouTube's own answer.
- Items without a title seem to be private or removed videos. Four of the 60 were opened one by one: three are private, one was removed by YouTube. The library reports such items as errors and does not say which videos they are.
- The big playlist has 4 songs that appear twice, one directly after the other. They are really in the playlist twice, it is not a paging mistake.

## 2. Search in YouTube Music

| Search for | Fields we get |
|---|---|
| Songs | Title, first artist, length, link, square cover |
| Videos | Title, channel, length, views, link, wide picture |
| Albums | Name, artist, link, square cover. The album link opens the full song list |

- **The album of a song is missing.** YouTube sends it, but the library drops it. It also drops the second and later artists.
- After a song is opened, its description contains the album. This worked for both official songs we opened, but it costs extra requests for every song.
- **Official songs can be recognised.** Search with the "songs" filter returned only official recordings: 20 of 20 in the answer we checked. When a song is opened, its channel name ends with "- Topic". Ordinary videos do not have this.
- "Official" does not mean "the right one". The same search also returned official remixes, a sped-up version and versions by other artists. Title and artist must still be compared.
- Lengths can differ by one second between search and the song page.

## 3. Three songs

| Song | Type | Codec | Average bitrate | Size | Speed |
|---|---|---|---|---|---|
| Chipper Doodle | Official song | Opus in WebM | 158 kbps | 3.41 MB | 2.7 MB/s |
| Fluffing a Duck | Official song | Opus in WebM | 142 kbps | 1.20 MB | 3.2 MB/s |
| Carefree | Ordinary video | Opus in WebM | 149 kbps | 3.83 MB | 3.1 MB/s |

- All files have exactly the size YouTube announced, and all were decoded from start to end without errors.
- M4A (AAC, 128 kbps) was offered for every song we opened. It was not downloaded.
- At these bitrates, 1,000 songs of 3.5 minutes need about 4.0 GB, as the plan says.

Covers:

- The picture of a song page is 1280×720. The library says 1920×1080, which is wrong.
- For an official song, the middle 720×720 part of this picture is the square album art. We checked one by eye.
- Search gives a small square cover (120×120), but the same address with a larger size returned up to 1400×1400 for a song and 1500×1500 for an album.

## 4. Thirty songs in a row

**The first try failed.** With NewPipeExtractor, YouTube refused the 4th audio file of the day with HTTP 403. YouTube puts every visitor into random test groups. In one group (52227522) it refused 4 of 5 songs, in other groups 0 of 6. The browser name in the request and waiting did not help. NewPipe has the same problem open since September ([issue 13824](https://github.com/TeamNewPipe/NewPipe/issues/13824)). The test group is our best explanation, not a proven one.

**The second try works.** Our own small code asks for the audio as YouTube's Samsung TV app, without signing in. YouTube refuses this audio too if we ask before the ad in front of the song would have ended. The same link gave 403 at once and worked 8 seconds later. So the code waits for that time, usually about 6 seconds.

| Test | Result |
|---|---|
| 30 songs in a row | 30 of 30 |
| 10 songs in a new process, 17 minutes later | 10 of 10 |
| 10 songs in the test group where NewPipeExtractor was refused | 10 of 10 |
| Fallback: iOS Producer app, only AAC at about 130 kbps | 3 of 3 |

- Files in the first two tests have the exact size and were decoded from start to end without errors.
- All songs from the TV app are Opus, 145 kbps on average.
- One song takes about 15 seconds, including pauses. That is about 25 minutes for 100 songs and 4 hours for 1,000.
- There was no CAPTCHA and no "too many requests" answer.

## 5. Spotify link

Address: `https://open.spotify.com/oembed?url=<link>`, no account needed.

| Link | Answer |
|---|---|
| Song, album, playlist | HTTP 200: `title`, `thumbnail_url` (300×300), `html`, `iframe_url`, `type`, `version`, `width`, `height`, `thumbnail_width`, `thumbnail_height`, `provider_name`, `provider_url` |
| Song that does not exist | HTTP 404, empty answer |

- There is **no artist, album name, length or song list**, as the plan expected. This is also true for albums.
- `type` is always `rich`. Whether it is a song, album or playlist must be read from the link.
- Links with `?si=`, with a language (`/intl-de/`) and in the form `spotify:track:...` also work.

## What this means for the plan

- NewPipeExtractor 0.27.2 is used for playlists, search and covers. Audio links come from our own code.
- YouTube will change this again. The details of the TV app are in one file, so they are quick to update.
- A 403 is a new kind of failure. The app must stop all downloads and try later, not mark the song as unavailable.
- The same song can be in one playlist twice, so the position must be saved, not only the song.
- Matching in step 4 cannot use the album from search.

## Not tested

- Anything on Android. YouTube's script needs 120-150 MB of memory for a moment, and may take several seconds on a phone.
- More than 30 songs in one session, files over 10 MB, and ads longer than about 6 seconds.
- Downloading and playing M4A files.
- Playing WebM files in the Android player.
- Short Spotify links (`spotify.link`).
- Mobile internet and the real phone.

## Music used

The first tests used these songs. The later tests used other songs of the same author under the same licence. All are by Kevin MacLeod ([incompetech.com](https://incompetech.com)), licensed under [Creative Commons: By Attribution 4.0](https://creativecommons.org/licenses/by/4.0/).

| Song | Source |
|---|---|
| Chipper Doodle | https://music.youtube.com/watch?v=5X7H8QntGjE |
| Fluffing a Duck | https://music.youtube.com/watch?v=CJeGZaKESQs |
| Carefree | https://www.youtube.com/watch?v=owrhKIN3Y90 |
