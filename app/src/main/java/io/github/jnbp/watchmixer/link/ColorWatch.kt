package io.github.jnbp.watchmixer.link

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import io.github.jnbp.watchmixer.apk.FaceMaker
import io.github.jnbp.watchmixer.data.DeviceNotes
import io.github.jnbp.watchmixer.data.LibraryStore
import io.github.jnbp.watchmixer.face.PhoneColors
import io.github.jnbp.watchmixer.ui.phonePalette
import io.github.jnbp.watchmixer.widget.LookWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Sends the watch face again when the colours of the phone have changed. Android wakes this job when
 * the setting with the colours of the system changes, so nothing runs and nothing is asked in between.
 */
class ColorWatch : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onStartJob(params: JobParameters): Boolean {
        scope.launch {
            try {
                follow(applicationContext)
            } catch (e: Exception) {
                // The watch is out of reach. The next occasion tries again, because the old colours stay noted.
                Log.i("WatchMixer", "New colours not sent: $e")
            }
            jobFinished(params, false)
            if (params.jobId == WAIT) wait(applicationContext)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val WAIT = 1
        private const val NOW = 2

        /** Where Android keeps the choice of colours that belongs to the wallpaper. */
        private const val SETTING = "theme_customization_overlay_packages"

        fun wait(context: Context) {
            val uri = JobInfo.TriggerContentUri(Settings.Secure.getUriFor(SETTING), 0)
            // The colours change in several steps, so wait until it is quiet.
            schedule(context, JobInfo.Builder(WAIT, ComponentName(context, ColorWatch::class.java)).addTriggerContentUri(uri).setTriggerContentUpdateDelay(4_000).setTriggerContentMaxDelay(30_000))
        }

        /** Another occasion to look: the watch asked for something and is in reach. */
        fun check(context: Context) {
            LookWidget.refresh(context)
            if (changed(context)) schedule(context, JobInfo.Builder(NOW, ComponentName(context, ColorWatch::class.java)).setOverrideDeadline(0))
        }

        private fun schedule(context: Context, job: JobInfo.Builder) {
            context.getSystemService(JobScheduler::class.java).schedule(job.build())
        }

        fun colors(context: Context): String = phonePalette(context).toString()

        /** The watch shows colours of the phone, and they are not those of now. */
        private fun changed(context: Context): Boolean {
            val sent = DeviceNotes(context).sentColors ?: return false
            return sent != colors(context) && LibraryStore(context).load().looks.any { it.design.phoneColors != PhoneColors.OFF }
        }

        private suspend fun follow(context: Context) {
            LookWidget.refresh(context)
            if (!changed(context)) return
            val link = WatchLink(context)
            val watch = link.watch() ?: return
            val colors = colors(context)
            link.send(watch.node, FaceMaker(context).make(LibraryStore(context).load()))
            DeviceNotes(context).sentColors = colors
        }
    }
}

/** Android forgets the job when the phone restarts. */
class ColorWatchStart : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) ColorWatch.wait(context)
    }
}
