package app.musicapp.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import app.musicapp.R

private enum class Page(@StringRes val title: Int, @DrawableRes val icon: Int) {
    LIBRARY(R.string.library, R.drawable.ic_library),
    ADD(R.string.add, R.drawable.ic_add),
    SYNC(R.string.sync, R.drawable.ic_sync),
}

@Composable
fun MainScreen(
    libraryModel: LibraryViewModel,
    addModel: AddViewModel,
    syncModel: SyncViewModel,
    backupModel: BackupViewModel,
    fileModel: SpotifyFileViewModel,
    reviewModel: ReviewViewModel,
) {
    var openPage by rememberSaveable { mutableStateOf(Page.LIBRARY) }
    var showsPlayer by rememberSaveable { mutableStateOf(false) }
    var showsReview by rememberSaveable { mutableStateOf(false) }
    var correctedTrack by rememberSaveable { mutableStateOf<Long?>(null) }

    val song by libraryModel.player.nowPlaying.collectAsState()
    val hasShared by addModel.hasShared.collectAsState()

    LaunchedEffect(hasShared) {
        if (hasShared) {
            openPage = Page.ADD
            showsPlayer = false
            showsReview = false
            correctedTrack = null
            addModel.sharedShown()
        }
    }

    val current = song

    Scaffold(
        bottomBar = {
            Column {
                if (current != null) {
                    PlayerBar(current, onPlayOrPause = libraryModel.player::playOrPause) { showsPlayer = true }
                }

                PageBar(openPage, onOpen = { openPage = it })
            }
        },
    ) { padding ->
        // The pages must not add space for the keyboard or the bars a second time.
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            when (openPage) {
                Page.LIBRARY -> LibraryScreen(libraryModel, onAdd = { openPage = Page.ADD })
                Page.ADD -> AddScreen(addModel, fileModel)
                Page.SYNC -> SyncScreen(syncModel, backupModel, onReview = { showsReview = true })
            }
        }
    }

    // It covers the page instead of replacing it, so that the list keeps its place.
    if (showsPlayer && current != null) {
        BackHandler { showsPlayer = false }
        NowPlayingScreen(current, libraryModel.player, onClose = { showsPlayer = false }) {
            current.trackId?.let { trackId ->
                WrongSongButton(reviewModel, trackId) { correctedTrack = trackId }
            }
        }
    }

    if (showsReview) {
        BackHandler { showsReview = false }
        ReviewScreen(reviewModel, onClose = { showsReview = false })
    }

    val corrected = correctedTrack

    if (corrected != null) {
        BackHandler { correctedTrack = null }
        CorrectMatchScreen(reviewModel, corrected, onClose = { correctedTrack = null })
    }
}

@Composable
private fun PageBar(openPage: Page, onOpen: (Page) -> Unit) {
    NavigationBar {
        for (page in Page.entries) {
            NavigationBarItem(
                selected = page == openPage,
                onClick = { onOpen(page) },
                icon = { Icon(painterResource(page.icon), contentDescription = null) },
                label = { Text(stringResource(page.title)) },
            )
        }
    }
}
