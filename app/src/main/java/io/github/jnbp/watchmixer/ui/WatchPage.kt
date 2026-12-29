package io.github.jnbp.watchmixer.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.Opened
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.SendState
import io.github.jnbp.watchmixer.WatchApp
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Field
import io.github.jnbp.watchmixer.face.FieldSource
import io.github.jnbp.watchmixer.face.Fields
import kotlin.math.roundToInt

/** What applies to the watch as a whole: the fields, the time plan and how the last transfer went. */
@Composable
fun WatchPage(model: AppModel) {
    val library = model.library
    Column(Modifier.verticalScroll(rememberScrollState()).padding(pagePadding()), Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.page_watch), Modifier.padding(start = 4.dp), style = MaterialTheme.typography.headlineMedium)
        FaceView(library.looks.firstOrNull()?.design ?: Design(), Modifier.size(200.dp).align(Alignment.CenterHorizontally), library.fields)
        if (library.looks.isNotEmpty()) SendBox(model)
        Card(stringResource(R.string.fields), stringResource(R.string.fields_text)) { FieldSettings(library.fields) { fields -> model.change { it.copy(fields = fields) } } }
        Card(stringResource(R.string.plan), stringResource(R.string.plan_text)) { PlanSettings(model) }
        if (model.log.isNotEmpty()) Card(stringResource(R.string.log), null) { LogText(model.log) }
    }
}

/** The button that sends all looks, with what became of it. */
@Composable
fun SendBox(model: AppModel) {
    val busy = model.sendState == SendState.BUSY || model.sendState == SendState.WAITING
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = model::send, enabled = !busy, modifier = Modifier.fillMaxWidth().height(56.dp), shape = MaterialTheme.shapes.medium) {
            if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp) else Text(stringResource(R.string.send_all), style = MaterialTheme.typography.titleMedium)
        }
        val message = when (model.sendState) {
            SendState.IDLE -> null
            SendState.BUSY -> R.string.state_busy
            SendState.WAITING -> R.string.state_waiting
            SendState.DONE -> R.string.state_done
            SendState.INSTALLED -> R.string.state_installed
            SendState.NO_WATCH -> R.string.state_no_watch
            SendState.NO_ANSWER -> R.string.state_no_answer
            SendState.FAILED -> R.string.state_failed
        }
        message?.let {
            Text(
                stringResource(it), Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OtherApp(model, busy)
    }
}

/** Leads to the watch app: to the Play Store on the watch if it is missing, or right into it. */
@Composable
private fun OtherApp(model: AppModel, busy: Boolean) {
    val installed = model.sendState == SendState.INSTALLED
    val missing = model.watchApp == WatchApp.MISSING && !installed && !busy && model.sendState != SendState.DONE
    if (!installed && !missing) return
    if (missing) Text(stringResource(R.string.watch_app_missing), Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    FilledTonalButton(onClick = { model.openOnWatch(store = missing) }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(if (missing) R.string.install_on_watch else R.string.open_on_watch))
    }
    val result = when (model.opened) {
        Opened.NO -> return
        Opened.YES -> R.string.look_at_watch
        Opened.FAILED -> if (missing) R.string.install_failed else R.string.open_failed
    }
    Text(
        stringResource(result), Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Card(title: String, text: String?, content: @Composable () -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), Arrangement.spacedBy(6.dp)) {
            Text(title, Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.titleLarge)
            text?.let { Note(it) }
            content()
        }
    }
}

@Composable
private fun FieldSettings(fields: Fields, onChange: (Fields) -> Unit) {
    for (field in listOf(Field.TOP, Field.LEFT, Field.RIGHT, Field.BOTTOM)) {
        Pick(
            stringResource(field.label), fields.sources[field]?.let { stringResource(it.label) } ?: stringResource(R.string.off),
            listOf<FieldSource?>(null) + FieldSource.entries, { source -> source?.let { stringResource(it.label) } ?: stringResource(R.string.off) },
        ) { source -> onChange(fields.copy(sources = if (source == null) fields.sources - field else fields.sources + (field to source))) }
    }
    if (fields.sources.isNotEmpty()) {
        Amount(stringResource(R.string.field_size), fields.size, Fields.SIZES) { onChange(fields.copy(size = it)) }
        Amount(stringResource(R.string.field_gap), fields.gap, Fields.GAPS) { onChange(fields.copy(gap = it)) }
        val standard = Fields()
        TextButton(
            onClick = { onChange(fields.copy(size = standard.size, gap = standard.gap)) },
            modifier = Modifier.padding(horizontal = 8.dp),
            enabled = fields.size != standard.size || fields.gap != standard.gap,
        ) { Text(stringResource(R.string.reset)) }
    }
}

@Composable
private fun PlanSettings(model: AppModel) {
    val looks = model.library.looks
    val plan = model.library.plan
    if (looks.size < 2) return Note(stringResource(R.string.plan_needs_two))
    Option(stringResource(R.string.plan_on), stringResource(R.string.plan_on_text), plan.on) { on ->
        // A plan that names no existing look yet starts with the first ones.
        fun known(id: Long, index: Int) = if (looks.any { it.id == id }) id else looks[index % looks.size].id
        model.change { it.copy(plan = plan.copy(on = on, work = known(plan.work, 0), weekend = known(plan.weekend, 1), otherwise = known(plan.otherwise, 2))) }
    }
    if (!plan.on) return
    @Composable
    fun row(title: Int, id: Long, set: (Long) -> Unit) {
        val current = looks.firstOrNull { it.id == id } ?: looks.first()
        Pick(stringResource(title), current.title(), looks, { it.title() }) { set(it.id) }
    }
    row(R.string.plan_work, plan.work) { id -> model.change { it.copy(plan = it.plan.copy(work = id)) } }
    row(R.string.plan_weekend, plan.weekend) { id -> model.change { it.copy(plan = it.plan.copy(weekend = id)) } }
    row(R.string.plan_otherwise, plan.otherwise) { id -> model.change { it.copy(plan = it.plan.copy(otherwise = id)) } }
    val hours = stringResource(R.string.plan_hours, plan.from, plan.to)
    Column(Modifier.padding(horizontal = 20.dp)) {
        Text(hours)
        RangeSlider(
            value = plan.from.toFloat()..plan.to.toFloat(),
            onValueChange = { range ->
                val from = range.start.roundToInt()
                val to = range.endInclusive.roundToInt()
                if (from < to && (from != plan.from || to != plan.to)) model.change { it.copy(plan = it.plan.copy(from = from, to = to)) }
            },
            modifier = Modifier.semantics { contentDescription = hours },
            valueRange = 0f..24f,
        )
    }
}

/** A line with a title and the current value, which opens the list of values. */
@Composable
private fun <T> Pick(title: String, value: String, values: List<T>, name: @Composable (T) -> String, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(title)
        Box {
            TextButton(onClick = { open = true }) {
                Text(value, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(painterResource(R.drawable.ic_expand), null, Modifier.padding(start = 4.dp).size(18.dp))
            }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                values.forEach { DropdownMenuItem(text = { Text(name(it)) }, onClick = { open = false; onPick(it) }) }
            }
        }
    }
}

@Composable
private fun Amount(title: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(title)
            Text("$value", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { if (it.roundToInt() != value) onChange(it.roundToInt()) },
            modifier = Modifier.semantics { contentDescription = title; stateDescription = "$value" },
            valueRange = range.first.toFloat()..range.last.toFloat(),
        )
    }
}

@Composable
private fun LogText(log: List<String>) {
    val context = LocalContext.current
    Column(Modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(4.dp)) {
        log.takeLast(12).forEach { Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
        TextButton(onClick = {
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Watch Mixer", log.joinToString("\n")))
        }) { Text(stringResource(R.string.copy)) }
    }
}
