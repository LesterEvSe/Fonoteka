package app.musicapp

import android.content.ContentResolver
import android.content.Context
import android.net.ConnectivityManager
import app.musicapp.download.AudioDownloader
import app.musicapp.download.CoverDownloader
import app.musicapp.download.DailySync
import app.musicapp.download.DownloadQueue
import app.musicapp.download.MatchQueue
import app.musicapp.download.NetworkRule
import app.musicapp.download.PlaylistSync
import app.musicapp.download.SongDownloader
import app.musicapp.download.SyncPause
import app.musicapp.download.SyncRun
import app.musicapp.download.SyncScheduler
import app.musicapp.library.Library
import app.musicapp.library.LibraryBackup
import app.musicapp.library.LinkChecker
import app.musicapp.library.Matches
import app.musicapp.library.MusicDatabase
import app.musicapp.library.MusicFiles
import app.musicapp.library.Settings
import app.musicapp.library.SpotifyImport
import app.musicapp.match.SongMatcher
import app.musicapp.player.PlayerConnection
import app.musicapp.source.NewPipeReader
import app.musicapp.source.YouTubeAudio
import app.musicapp.source.YouTubeCovers
import app.musicapp.source.YouTubeOEmbed
import app.musicapp.source.YouTubeSearch
import app.musicapp.spotify.spotifyReaders
import java.time.Duration
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient

/** Creates the parts of the app and connects them. There is one object for the whole app. */
class AppParts(private val context: Context) {
    private val database = MusicDatabase.open(context)
    val files = MusicFiles(context.filesDir)
    val library = Library(database)
    val backup = LibraryBackup(context, database)
    val spotifyImport = SpotifyImport(database)
    val matches = Matches(database, library)
    val settings = Settings(context.getSharedPreferences("settings", Context.MODE_PRIVATE))
    val pause = SyncPause(context.getSharedPreferences("pause", Context.MODE_PRIVATE))
    val network = NetworkRule(context.getSystemService(ConnectivityManager::class.java), settings)
    val scheduler = SyncScheduler(context, settings, pause)
    val dailySync = DailySync(context, library, scheduler)
    val resolver: ContentResolver = context.contentResolver

    /** For links pasted by the user. It works on any network. */
    private val readingHttp = OkHttpClient.Builder()
        .connectTimeout(Duration.ofSeconds(20))
        .readTimeout(Duration.ofSeconds(30))
        .build()

    /** For songs and covers. It has its own connections, because it obeys the Wi-Fi setting. */
    private val downloadHttp = readingHttp.newBuilder()
        .connectionPool(ConnectionPool())
        .addNetworkInterceptor(network)
        .build()

    private val playlistReader = NewPipeReader(readingHttp)
    private val songs = SongDownloader(YouTubeAudio(downloadHttp), AudioDownloader(downloadHttp), files)
    private val covers = CoverDownloader(downloadHttp, YouTubeCovers, files)

    /** The screens release it when they are closed. */
    fun createPlayerConnection() = PlayerConnection(context.applicationContext)

    // The search and the playlists must have the same client: the library keeps only the last one.
    private val matcher = SongMatcher(YouTubeSearch(readingHttp))

    val spotify = spotifyReaders(readingHttp)
    val links = LinkChecker(library, YouTubeOEmbed(readingHttp), playlistReader)

    val syncRun = SyncRun(
        library = library,
        files = files,
        playlists = PlaylistSync(library, playlistReader),
        queue = DownloadQueue(library, songs, covers, network::isAllowedNow),
        matching = MatchQueue(matches, matcher),
        songs = songs,
        pause = pause,
    )
}
