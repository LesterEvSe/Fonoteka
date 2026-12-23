# Step 0: test results

Tests were run on 23 December 2026 on the laptop, from a home connection in Ukraine, without signing in.

Versions: NewPipeExtractor 0.27.2 (the newest official release), OkHttp 5.5.1, Kotlin 2.5.0, Gradle 9.9.4, JDK 21.

## Result in short

**Reading playlists, search and covers work. Downloading is not reliable: YouTube refused the 4th song.**

| Question | Result |
|---|---|
| 1. Playlist with more than 100 songs | Works |
| 2. Search in YouTube Music | Works, but the library does not return the album of a song |
| 3. Download three songs with covers | Works, 3 of 3 |
| 4. Download 30 songs in a row | **Failed.** The first song got HTTP 403, and the test was stopped |
| 5. Spotify link | Works, gives only name and cover |

Step 2 should not start with NewPipeExtractor 0.27.2 as the only way to download.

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

**0 of 30 downloaded.** The test was set to stop at the first sign of a block, and it stopped at the first song.

- All 6 requests for information about the song returned HTTP 200.
- The request for the audio file returned **HTTP 403** (refused).
- This was the 4th audio file requested that day, about one minute after the first three.
- The test did not try again and did not try another way to get the file.

This is a known problem. NewPipe has had it open since 14 September 2026 as "poToken enforcement on VISIONOS client" ([issue 13824](https://github.com/TeamNewPipe/NewPipe/issues/13824)). YouTube wants a proof that the request comes from its own app. The library downloads through only one type of YouTube client, and this is the one YouTube now checks. On 23 December the NewPipe team [wrote](https://github.com/TeamNewPipe/NewPipe/issues/14172#issuecomment-7988428991) that they are writing support for YouTube's new download method (SABR), and that it takes time. There is no release date.

We think this is the cause of our 403, because the error and the client are the same. We could not prove it.

We do not know:

- how often it happens, and whether it goes away after some time;
- whether pauses help;
- the speed over many downloads.

One difference from the real app: the test asked for audio files with a browser name in the request. The first three songs worked in the same way.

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

- **Decision needed before step 2:** how to download. NewPipeExtractor 0.27.2 is good enough for playlists, search and covers, but not proven for audio.
- Step 1 does not depend on this.
- A 403 is a new kind of failure. The app must stop all downloads and try later, not mark the song as unavailable.
- The same song can be in one playlist twice, so the position must be saved, not only the song.
- Matching in step 4 cannot use the album from search.

## Not tested

- `youtubedl-android`, the fallback from the plan. It is an Android library and needs an emulator, which is not on the laptop yet. It uses yt-dlp, and we do not know whether YouTube refuses it too. Its last release is from November 2025.
- 30 songs in a row, because of the block.
- Downloading and playing M4A files.
- Playing WebM files in the Android player.
- Short Spotify links (`spotify.link`).
- Mobile internet and the real phone.

## Music used

Only these songs were downloaded. All are by Kevin MacLeod ([incompetech.com](https://incompetech.com)), licensed under [Creative Commons: By Attribution 4.0](https://creativecommons.org/licenses/by/4.0/).

| Song | Source |
|---|---|
| Chipper Doodle | https://music.youtube.com/watch?v=5X7H8QntGjE |
| Fluffing a Duck | https://music.youtube.com/watch?v=CJeGZaKESQs |
| Carefree | https://www.youtube.com/watch?v=owrhKIN3Y90 |

"Deliberate Thought" (https://www.youtube.com/watch?v=g2M30iivWvU), same author and licence, was refused by YouTube.
