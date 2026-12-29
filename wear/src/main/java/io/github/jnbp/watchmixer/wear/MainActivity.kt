package io.github.jnbp.watchmixer.wear

import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SET_ACTIVE = "com.google.wear.permission.SET_PUSHED_WATCH_FACE_AS_ACTIVE"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { FaceScreen() } }
    }
}

@Composable
private fun FaceScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val changes by PhoneLink.changes.collectAsState()
    var refresh by remember { mutableStateOf(0) }
    var state by remember { mutableStateOf<FaceStore.State?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var opening by remember { mutableStateOf(false) }
    var opened by remember { mutableStateOf<PhoneApp.Result?>(null) }
    val store = remember { context.getSharedPreferences("activation", Context.MODE_PRIVATE) }
    // The permission can be refused only once and the call works only once, so this is kept.
    var byHand by remember { mutableStateOf(store.getBoolean("byHand", false)) }
    fun switchToByHand() {
        byHand = true
        store.edit { putBoolean("byHand", true) }
    }

    LaunchedEffect(changes, refresh) {
        try {
            // Gives the system time to finish the swap, see FaceStore.install.
            if (changes > 0) delay(3_000)
            state = FaceStore(context.applicationContext).state()
            problem = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("WatchMixer", "Watch Face Push not usable", e)
            problem = e.toString()
        }
    }

    fun act(onFailure: () -> Unit = {}, action: suspend FaceStore.() -> Unit) {
        scope.launch {
            try {
                FaceStore(context.applicationContext).action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("WatchMixer", "Not possible", e)
                onFailure()
            }
            refresh++
        }
    }

    fun activate() {
        val slot = state?.slotId ?: return
        act(::switchToByHand) {
            this.activate(slot)
            switchToByHand()
        }
    }
    fun openPhone() {
        opening = true
        scope.launch {
            opened = PhoneApp(context.applicationContext).open()
            opening = false
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) activate() else switchToByHand()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 44.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
        problem?.let { Line(stringResource(R.string.unsupported, it)) }
        state?.let { now ->
            Line(
                stringResource(
                    when {
                        now.slotId == null -> R.string.none_installed
                        now.active -> R.string.active
                        else -> R.string.installed
                    },
                ),
            )
            // Without a face the phone is the next step, so it comes first and stands out.
            if (now.slotId == null) {
                Button(onClick = ::openPhone, enabled = !opening, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.open_on_phone)) })
                PhoneResult(opened)
            }
            if (now.slotId != null) {
                if (!now.active) {
                    if (byHand) {
                        Line(stringResource(R.string.activate_help))
                    } else {
                        Button(
                            onClick = {
                                if (context.checkSelfPermission(SET_ACTIVE) == PackageManager.PERMISSION_GRANTED) activate() else permission.launch(SET_ACTIVE)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.activate)) },
                        )
                    }
                }
                FilledTonalButton(onClick = ::openPhone, enabled = !opening, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.open_on_phone)) })
                PhoneResult(opened)
                FilledTonalButton(
                    onClick = { act { remove(now.slotId) } },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.remove)) },
                )
            }
            Line(stringResource(R.string.slots, now.freeSlots))
        }
    }
}

@Composable
private fun PhoneResult(result: PhoneApp.Result?) {
    val text = when (result) {
        null -> return
        PhoneApp.Result.OPENED -> R.string.look_at_phone
        PhoneApp.Result.NO_PHONE -> R.string.no_phone
        PhoneApp.Result.FAILED -> R.string.phone_failed
    }
    Line(stringResource(text))
}

@Composable
private fun Line(text: String) = Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
