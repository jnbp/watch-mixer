package io.github.jnbp.watchmixer.wear

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ChildButton
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SET_ACTIVE = "com.google.wear.permission.SET_PUSHED_WATCH_FACE_AS_ACTIVE"

/** The colours of the icon. */
private val colors = ColorScheme(
    primary = Color(0xffffbe2e), onPrimary = Color(0xff0c1e3e), primaryContainer = Color(0xff1c3f86), onPrimaryContainer = Color(0xffeaf1ff),
    secondary = Color(0xffa9c6fa), onSecondary = Color(0xff0c1e3e), secondaryContainer = Color(0xff1b2c4d), onSecondaryContainer = Color(0xffdbe7ff),
    surfaceContainer = Color(0xff16223a), surfaceContainerHigh = Color(0xff1e2d4b), onSurface = Color(0xfff2f5fa), onSurfaceVariant = Color(0xffb4c0d4),
)

class MainActivity : ComponentActivity() {
    /** The look a tap on the tile asks for. */
    private var wanted by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) wanted = intent.getStringExtra(LOOK)
        setContent { MaterialTheme(colorScheme = colors) { AppScaffold { FaceScreen(wanted) { wanted = null } } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        wanted = intent.getStringExtra(LOOK)
    }

    companion object {
        const val LOOK = "look"
    }
}

/** The current face large, and below it all looks to switch to. [wanted] is a look to switch to right away. */
@Composable
private fun FaceScreen(wanted: String?, onSwitched: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val arrived by PhoneLink.changes.collectAsState()
    val shared by FieldValues.changes.collectAsState()
    var refresh by remember { mutableStateOf(0) }
    var state by remember { mutableStateOf<FaceStore.State?>(null) }
    var unsupported by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
    var opening by remember { mutableStateOf(false) }
    var switching by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf(false) }
    val values = remember { FieldValues(context.applicationContext) }
    val looks = remember(shared) { values.looks }
    var current by remember(shared) { mutableStateOf(values.current) }
    val store = remember { context.getSharedPreferences("activation", Context.MODE_PRIVATE) }
    // The permission can be refused only once and the call works only once, so this is kept.
    var byHand by remember { mutableStateOf(store.getBoolean("byHand", false)) }
    fun switchToByHand() {
        byHand = true
        store.edit { putBoolean("byHand", true) }
    }

    LaunchedEffect(arrived, refresh) {
        try {
            // Gives the system time to finish the swap, see FaceStore.install.
            if (arrived > 0) delay(3_000)
            state = FaceStore(context.applicationContext).state()
            unsupported = false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("WatchMixer", "Watch Face Push not usable", e)
            unsupported = true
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
            PhoneApp(context.applicationContext).activated()
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) activate() else switchToByHand()
    }

    fun openPhone() {
        opening = true
        message = null
        scope.launch {
            message = when (PhoneApp(context.applicationContext).open()) {
                PhoneApp.Result.OPENED -> R.string.look_at_phone
                PhoneApp.Result.NO_PHONE -> R.string.no_phone
                PhoneApp.Result.FAILED -> R.string.phone_failed
            }
            opening = false
        }
    }

    suspend fun show(look: String) {
        switching = look
        message = null
        message = when (PhoneApp(context.applicationContext).show(look)) {
            PhoneApp.Result.OPENED -> R.string.look_sent.also { current = look }
            PhoneApp.Result.NO_PHONE -> R.string.no_phone
            PhoneApp.Result.FAILED -> R.string.look_failed
        }
        switching = null
    }
    LaunchedEffect(wanted) {
        if (wanted == null) return@LaunchedEffect
        show(wanted)
        onSwitched()
    }

    val list = rememberTransformingLazyColumnState()
    val now = state
    val waiting = now?.slotId != null && !now.active
    ScreenScaffold(
        scrollState = list,
        edgeButton = {
            if (waiting && !byHand) {
                EdgeButton(onClick = { if (context.checkSelfPermission(SET_ACTIVE) == PackageManager.PERMISSION_GRANTED) activate() else permission.launch(SET_ACTIVE) }) { Text(stringResource(R.string.activate)) }
            } else {
                EdgeButton(onClick = ::openPhone, enabled = !opening) { Text(stringResource(R.string.open_on_phone)) }
            }
        },
    ) { padding ->
        TransformingLazyColumn(Modifier.fillMaxWidth(), list, padding, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                    Face(values, current, 96.dp)
                    Text(looks.firstOrNull { it.first == current }?.second ?: stringResource(R.string.app_name), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                    val text = when {
                        message != null -> message
                        unsupported -> R.string.unsupported
                        switching != null -> R.string.look_coming
                        now == null -> null
                        now.slotId == null -> if (looks.isEmpty()) R.string.none_installed else R.string.pick_look
                        waiting && byHand -> R.string.activate_help
                        waiting -> R.string.installed
                        else -> null
                    }
                    if (text != null) {
                        Text(
                            stringResource(text), Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            // A tap also brings the face back after it was removed.
            if (!unsupported && looks.size > (if (now?.slotId == null) 0 else 1)) {
                item { ListHeader { Text(stringResource(R.string.looks)) } }
                items(looks) { (id, name) ->
                    FilledTonalButton(
                        onClick = { scope.launch { show(id) } }, enabled = switching == null, modifier = Modifier.fillMaxWidth(),
                        icon = { if (switching == id) CircularProgressIndicator(Modifier.size(ButtonDefaults.LargeIconSize)) else Face(values, id, ButtonDefaults.LargeIconSize) },
                        label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        secondaryLabel = if (id == current && now?.slotId != null) ({ Text(stringResource(R.string.current)) }) else null,
                    )
                }
            }
            if (now?.slotId != null) {
                item {
                    // The second tap does it.
                    if (removing) {
                        Button(onClick = { removing = false; act { remove(now.slotId) } }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.remove_sure)) })
                    } else {
                        ChildButton(onClick = { removing = true }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.remove)) })
                    }
                }
            }
        }
    }
}

/** The picture of a look, or the icon as long as the phone has sent none. */
@Composable
private fun Face(values: FieldValues, look: String?, size: Dp) {
    val shared by FieldValues.changes.collectAsState()
    val picture = remember(look, shared) { look?.let(values::picture)?.asImageBitmap() }
    if (picture != null) Image(picture, null, Modifier.size(size).clip(CircleShape)) else Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(size))
}
