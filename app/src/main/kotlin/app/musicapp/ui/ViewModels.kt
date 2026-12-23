package app.musicapp.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.musicapp.AppParts

fun createViewModels(parts: AppParts): ViewModelProvider.Factory = viewModelFactory {
    initializer { LibraryViewModel(parts.library, parts.files, parts.createPlayerConnection()) }
    initializer { AddViewModel(parts.links, parts.scheduler, parts.settings) }
    initializer {
        SyncViewModel(
            parts.library,
            parts.files,
            parts.scheduler,
            parts.dailySync,
            parts.pause,
            parts.network,
            parts.settings,
        )
    }
    initializer { BackupViewModel(parts.library, parts.backup, parts.syncRun, parts.scheduler, parts.resolver) }
}
