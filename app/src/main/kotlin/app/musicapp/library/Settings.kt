package app.musicapp.library

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private const val WIFI_ONLY = "wifiOnly"
private const val PASTED_TEXT = "pastedText"

class Settings(private val saved: SharedPreferences) {
    private val wifiOnlyState = MutableStateFlow(saved.getBoolean(WIFI_ONLY, true))

    /** Do not download over mobile data or a Wi-Fi that counts data. */
    val wifiOnly: StateFlow<Boolean> = wifiOnlyState

    /** Links that are not added yet. Kept here, so that they are not lost when Android stops the app. */
    var pastedText: String
        get() = saved.getString(PASTED_TEXT, null).orEmpty()
        set(value) = saved.edit { putString(PASTED_TEXT, value) }

    fun setWifiOnly(value: Boolean) {
        saved.edit { putBoolean(WIFI_ONLY, value) }
        wifiOnlyState.value = value
    }
}
