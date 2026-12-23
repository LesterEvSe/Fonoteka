package app.musicapp.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import app.musicapp.R

private enum class Page(@StringRes val title: Int, @DrawableRes val icon: Int) {
    ADD(R.string.add, R.drawable.ic_add),
    SYNC(R.string.sync, R.drawable.ic_sync),
}

@Composable
fun MainScreen(addModel: AddViewModel, syncModel: SyncViewModel, backupModel: BackupViewModel) {
    var openPage by rememberSaveable { mutableStateOf(Page.ADD) }

    Scaffold(
        bottomBar = { PageBar(openPage, onOpen = { openPage = it }) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (openPage) {
                Page.ADD -> AddScreen(addModel)
                Page.SYNC -> SyncScreen(syncModel, backupModel)
            }
        }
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
