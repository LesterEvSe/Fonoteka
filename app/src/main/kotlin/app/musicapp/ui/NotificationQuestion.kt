package app.musicapp.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable

/**
 * Asks once to show notifications. Downloads also work without them, only the progress is not shown.
 * Android itself does not show the question again after an answer.
 */
@Composable
fun rememberNotificationQuestion(): () -> Unit {
    val question = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    return { question.launch(Manifest.permission.POST_NOTIFICATIONS) }
}
