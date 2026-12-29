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
            val again = try {
                follow(applicationContext)
                false
            } catch (e: Exception) {
                Log.i("WatchMixer", "New colours not sent: $e")
                true
            }
            val notes = DeviceNotes(applicationContext)
            notes.colorTries = if (again) notes.colorTries + 1 else 0
            if (params.jobId == WAIT) {
                if (again) soon(applicationContext)
                // To wait for the next change takes the place of the end of this job.
                wait(applicationContext)
            } else {
                // With every try the pause becomes longer. After some the next occasion has to do.
                jobFinished(params, again && notes.colorTries < TRIES)
            }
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
        private const val TRIES = 6

        /** Where Android keeps the choice of colours that belongs to the wallpaper. */
        private const val SETTING = "theme_customization_overlay_packages"

        fun wait(context: Context) {
            val uri = JobInfo.TriggerContentUri(Settings.Secure.getUriFor(SETTING), 0)
            // The colours change in several steps, so wait until it is quiet.
            schedule(context, JobInfo.Builder(WAIT, ComponentName(context, ColorWatch::class.java)).addTriggerContentUri(uri).setTriggerContentUpdateDelay(4_000).setTriggerContentMaxDelay(30_000))
        }

        /** Another occasion to look: the watch asked for something or the app was opened. */
        fun check(context: Context) {
            if (!changed(context)) return
            DeviceNotes(context).colorTries = 0
            soon(context)
        }

        private fun soon(context: Context) =
            schedule(context, JobInfo.Builder(NOW, ComponentName(context, ColorWatch::class.java)).setMinimumLatency(1).setBackoffCriteria(5 * 60_000, JobInfo.BACKOFF_POLICY_EXPONENTIAL))

        private fun schedule(context: Context, job: JobInfo.Builder) {
            try {
                context.getSystemService(JobScheduler::class.java).schedule(job.build())
            } catch (e: RuntimeException) {
                // Following the colours is a comfort. Nothing else may fail because of it.
                Log.w("WatchMixer", "Job not accepted", e)
            }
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
            val library = LibraryStore(context).load()
            FaceSender.send(context, library, DeviceNotes(context).nowLook?.takeIf { id -> library.looks.any { it.id == id } })
        }
    }
}

/** Android forgets the job when the phone restarts. */
class ColorWatchStart : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) ColorWatch.wait(context)
    }
}
