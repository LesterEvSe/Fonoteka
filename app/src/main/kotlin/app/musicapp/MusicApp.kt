package app.musicapp

import android.app.Application

class MusicApp : Application() {
    val parts: AppParts by lazy { AppParts(this) }
}
