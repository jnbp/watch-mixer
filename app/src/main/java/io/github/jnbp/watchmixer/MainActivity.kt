package io.github.jnbp.watchmixer

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import io.github.jnbp.watchmixer.data.LookCode
import io.github.jnbp.watchmixer.ui.FacePainter
import io.github.jnbp.watchmixer.ui.LocalFacePainter
import io.github.jnbp.watchmixer.ui.LocalPhonePalette
import io.github.jnbp.watchmixer.ui.Pages
import io.github.jnbp.watchmixer.ui.WatchMixerTheme
import io.github.jnbp.watchmixer.ui.phonePalette

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openShared(intent)
        enableEdgeToEdge()
        setContent {
            // A new wallpaper changes the colours and with them the configuration.
            val configuration = LocalConfiguration.current
            val painter = remember { FacePainter(this) }
            val phone = remember(configuration) { phonePalette(this) }
            CompositionLocalProvider(LocalFacePainter provides painter, LocalPhonePalette provides phone) {
                WatchMixerTheme { Pages(model) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openShared(intent)
    }

    /** A link with a look, from a message or a QR code. */
    private fun openShared(intent: Intent) {
        val link = intent.dataString ?: return
        val look = LookCode.read(link) ?: return
        if (!model.openShared(look)) Toast.makeText(this, R.string.full_title, Toast.LENGTH_LONG).show()
    }

    override fun onResume() {
        super.onResume()
        model.checkWatch()
    }
}
