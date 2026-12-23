package app.musicapp.download

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.impl.WorkManagerImpl
import org.junit.rules.ExternalResource

/** Every test needs its own WorkManager, because each one gets a new app folder. */
class WorkManagerRule : ExternalResource() {
    private val context by lazy { ApplicationProvider.getApplicationContext<Context>() }

    override fun before() = WorkManager.initialize(context, Configuration.Builder().build())

    override fun after() = WorkManagerImpl.setDelegate(null)

    fun unfinished(name: String): List<WorkInfo> {
        val manager = WorkManager.getInstance(context)

        // WorkManager saves in the background, in order. An empty command waits for its turn.
        manager.cancelAllWorkByTag("no such work").result.get()

        return manager.getWorkInfosForUniqueWork(name).get().filter { !it.state.isFinished }
    }
}
