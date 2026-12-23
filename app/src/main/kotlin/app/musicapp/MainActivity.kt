package app.musicapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import app.musicapp.ui.AddViewModel
import app.musicapp.ui.BackupViewModel
import app.musicapp.ui.LibraryViewModel
import app.musicapp.ui.MainScreen
import app.musicapp.ui.SyncViewModel
import app.musicapp.ui.createViewModels

class MainActivity : ComponentActivity() {
    private val parts by lazy { (application as MusicApp).parts }
    private val libraryModel: LibraryViewModel by viewModels { createViewModels(parts) }
    private val addModel: AddViewModel by viewModels { createViewModels(parts) }
    private val syncModel: SyncViewModel by viewModels { createViewModels(parts) }
    private val backupModel: BackupViewModel by viewModels { createViewModels(parts) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()

            MaterialTheme(colors) {
                MainScreen(libraryModel, addModel, syncModel, backupModel)
            }
        }
    }
}
