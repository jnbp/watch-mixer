package io.github.jnbp.watchmixer.link

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.jnbp.watchmixer.apk.FaceMaker
import io.github.jnbp.watchmixer.data.Library
import io.github.jnbp.watchmixer.data.SavedLook
import io.github.jnbp.watchmixer.face.FaceSpec
import io.github.jnbp.watchmixer.face.Field
import io.github.jnbp.watchmixer.face.FieldSource
import io.github.jnbp.watchmixer.face.Templates
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking

/**
 * Builds and checks watch faces with all templates, without a watch. For tools/store/smoke.py: no other
 * app can reach this, only adb with root on an emulator.
 */
class FaceCheck : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        thread {
            try {
                for (some in Templates.all.chunked(FaceSpec.MAX_LOOKS)) {
                    val looks = some.mapIndexed { index, template -> 
                        // Every look with another field, so that some share the watch and some find no room.
                        val fields = mapOf(Field.LEFT to FieldSource.entries[index], Field.RIGHT to FieldSource.STEPS)
                        SavedLook(index + 1L, template.id, null, template.design.copy(ownFields = fields))
                    }
                    val face = runBlocking { FaceMaker(context).make(Library(looks), now = 2, round = 3) }
                    Log.i(TAG, "${looks.size} looks: ${face.file.length() / 1024} KB, built in ${face.buildMillis} ms, checked in ${face.validateMillis} ms")
                }
                Log.i(TAG, "all faces fine")
            } catch (e: Throwable) {
                Log.e(TAG, "no face", e)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "FaceCheck"
    }
}
