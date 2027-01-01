package io.github.jnbp.watchmixer.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.withTranslation
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.Opened
import io.github.jnbp.watchmixer.Page
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.SendState
import io.github.jnbp.watchmixer.WatchApp
import io.github.jnbp.watchmixer.data.SavedLook
import io.github.jnbp.watchmixer.data.TimePlan
import io.github.jnbp.watchmixer.face.Field
import io.github.jnbp.watchmixer.face.FieldSource
import io.github.jnbp.watchmixer.face.FieldValues
import io.github.jnbp.watchmixer.face.Fields
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What applies to the watch as a whole: the fields, the time plan and how the last transfer went. */
@Composable
fun WatchPage(model: AppModel, onSettings: () -> Unit) {
    val library = model.library
    var field by rememberSaveable { mutableStateOf(Field.LEFT) }
    BoxWithConstraints {
        val room = (maxHeight * 0.42f).coerceIn(250.dp, 420.dp)
        val scroll = rememberScrollState()
        ToTop(model) { scroll.animateScrollTo(0) }
        Column(Modifier.verticalScroll(scroll).padding(pagePadding()), Arrangement.spacedBy(14.dp)) {
            PageTitle(stringResource(R.string.page_watch), onSettings)
            // The page is long, so these lead right to what stands further down.
            val scope = rememberCoroutineScope()
            val places = remember { mutableStateMapOf<Int, Float>() }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (title in listOf(R.string.plan, R.string.change)) FilledTonalButton(
                    { places[title]?.let { y -> scope.launch { scroll.animateScrollTo(y.roundToInt()) } } }, Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 10.dp),
                ) { Text(stringResource(title), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            WatchChoice(model)
            val look = model.shown
            if (library.looks.size > 1) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(library.looks, key = { it.id }) { some -> Pill(some.title(), some.id == look?.id) { model.show(some) } }
            }
            val roomy = look == null || look.design.copy(showFields = true).fieldsShown
            Text(
                stringResource(if (look == null) R.string.fields_first_look else if (roomy) R.string.fields_tap else R.string.fields_no_room),
                Modifier.padding(start = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val sources = if (look == null) library.fields.sources else if (look.design.showFields) look.design.chosenFields(library.fields) else emptyMap()
            HeroSpace(Page.WATCH, Modifier.fillMaxWidth().height(room)) { if (roomy) Spots(library.fields.copy(sources = sources), field) { field = it } }
            if (roomy) {
                if (look != null && field == look.design.timeField) Text(stringResource(R.string.time_aside_note), Modifier.padding(horizontal = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Places(field) { field = it }
                Sources(sources[field], library.fields.values, { model.setField(field, it) }) { FieldEditor(model, sources[field]) }
                if (library.looks.size > 1) FilledTonalButton({ model.fieldsForAll(sources) }, Modifier.fillMaxWidth(), enabled = library.looks.any { it.design.chosenFields(library.fields) != sources || !it.design.showFields }) {
                    Text(stringResource(R.string.fields_for_all))
                }
            }
            OtherApp(model, model.sending)
            Card(stringResource(R.string.fields), stringResource(R.string.fields_text)) { FieldSettings(library.fields) { fields -> model.change { it.copy(fields = fields) } } }
            Box(Modifier.onGloballyPositioned { places[R.string.plan] = it.positionInParent().y }) {
                Card(stringResource(R.string.plan), stringResource(R.string.plan_text)) { PlanSettings(model) }
            }
            Box(Modifier.onGloballyPositioned { places[R.string.change] = it.positionInParent().y }) {
                Card(stringResource(R.string.change), stringResource(R.string.change_text)) { ChangeSettings(model) }
            }
            if (model.log.isNotEmpty()) Card(stringResource(R.string.log), null) { LogText(model.log) }
            // Room for the hint above the page bar.
            Spacer(Modifier.height(72.dp))
        }
    }
}

/** Only for those who wear one of several watches. */
@Composable
fun WatchChoice(model: AppModel) {
    if (model.watches.isEmpty()) return
    Column(Modifier.padding(horizontal = 6.dp), Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.which_watch), style = MaterialTheme.typography.titleMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(model.watches, key = { it.first }) { (id, name) -> Pill(name, id == model.watch) { model.pickWatch(id) } }
        }
    }
}

/** The four places on the dial, right on the large watch. */
@Composable
private fun Spots(fields: Fields, chosen: Field, onChoose: (Field) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) {
    val dial = minOf(maxWidth * HERO_WIDTH, maxHeight * HERO_FILL)
    // The measures of the fields are those of a dial 450 wide.
    val size = dial * (fields.size / 225f)
    val distance = dial * ((fields.edge - fields.size / 2f) / 225f)
    for (field in Field.entries) {
        val source = fields.sources[field]
        val name = stringResource(R.string.field_state, stringResource(field.label), source?.let { stringResource(it.label) } ?: stringResource(R.string.off))
        val ring by animateDpAsState(if (field == chosen) 4.dp else 0.dp, spring(dampingRatio = 0.5f, stiffness = 400f), label = "ring")
        val x = if (field == Field.LEFT) -distance else if (field == Field.RIGHT) distance else 0.dp
        val y = if (field == Field.TOP) -distance else if (field == Field.BOTTOM) distance else 0.dp
        val ink = MaterialTheme.colorScheme.onBackground
        Box(
            Modifier.offset(x, y).size(maxOf(size, 48.dp)).clip(CircleShape).selectable(field == chosen, role = Role.RadioButton) { onChoose(field) }.semantics { contentDescription = name },
            Alignment.Center,
        ) {
            val look = if (source == null) {
                Modifier.drawBehind { drawCircle(ink, this.size.minDimension / 2 - 2.dp.toPx(), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())))) }
            } else {
                Modifier
            }
            Box(look.size(size).border(ring, if (ring > 0.dp) MaterialTheme.colorScheme.tertiary else Color.Transparent, CircleShape), Alignment.Center) {
                if (source == null) Icon(painterResource(R.drawable.ic_plus), null, Modifier.size(size * 0.45f))
            }
        }
    }
}

/** The places by name, for those who do not tap on the dial. */
@Composable
fun Places(chosen: Field, onChoose: (Field) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    for (field in listOf(Field.LEFT, Field.RIGHT, Field.TOP, Field.BOTTOM)) {
        val colors = MaterialTheme.colorScheme
        val back by animateColorAsState(if (field == chosen) colors.primary else colors.surfaceVariant, label = "back")
        val ink by animateColorAsState(if (field == chosen) colors.onPrimary else colors.onSurface, label = "ink")
        Box(
            Modifier.weight(1f).clip(CircleShape).background(back).selectable(field == chosen, role = Role.RadioButton) { onChoose(field) }.height(48.dp),
            Alignment.Center,
        ) { Text(stringResource(field.label), color = ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** What the chosen field can show, drawn like on the watch. The [editor] opens below the subject of the chosen source. */
@Composable
fun Sources(current: FieldSource?, values: FieldValues, onPick: (FieldSource?) -> Unit, editor: @Composable () -> Unit) = BoxWithConstraints {
    val columns = (maxWidth / 96.dp).toInt().coerceIn(4, 7)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (group in SourceGroup.entries) {
            Text(stringResource(group.title), Modifier.padding(start = 6.dp, top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            for (some in group.sources.toList().chunked(columns)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (source in some) SourceChoice(source, values, source == current, Modifier.weight(1f)) { onPick(source) }
                    repeat(columns - some.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (current != null && current in group.sources) editor()
        }
    }
}

@Composable
private fun SourceChoice(source: FieldSource?, values: FieldValues, chosen: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val painter = LocalFacePainter.current
    val files = LocalOwnFiles.current
    val ink = MaterialTheme.colorScheme.onBackground
    val ring by animateDpAsState(if (chosen) 3.dp else 0.dp, spring(dampingRatio = 0.5f, stiffness = 400f), label = "ring")
    val name = stringResource(source?.label ?: R.string.off)
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).selectable(chosen, role = Role.RadioButton, onClick = onPick).semantics { contentDescription = name }.padding(vertical = 4.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(74.dp)) {
            // Another own photo has to be drawn anew.
            files
            val width = 64.dp.toPx()
            if (ring > 0.dp) drawCircle(ink, (size.minDimension - ring.toPx()) / 2, style = Stroke(ring.toPx()))
            if (source == null) {
                drawCircle(ink, width / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))))
            } else {
                drawIntoCanvas {
                    it.nativeCanvas.withTranslation(size.width / 2, size.height / 2) {
                        scale(width / 88, width / 88)
                        painter.complication(this, source, values)
                    }
                }
                // On a dark page the field would have no edge.
                drawCircle(ink.copy(alpha = 0.25f), width / 2, style = Stroke(1.dp.toPx()))
            }
        }
        Text(
            stringResource(source?.shortLabel ?: R.string.off), Modifier.clearAndSetSemantics {}.padding(horizontal = 2.dp), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Stays in sight above the page bar as long as the watch does not show what was chosen, and tells how sending went. */
@Composable
fun SendHint(model: AppModel, here: Boolean, modifier: Modifier) {
    val state = model.sendState
    var fresh by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        fresh = state == SendState.DONE || state == SendState.INSTALLED
        if (fresh) delay(if (state == SendState.DONE) 4_000 else 10_000)
        fresh = false
    }
    val text = when {
        model.sending -> R.string.sending
        fresh && !model.unsent -> stateText(state)
        !model.unsent -> null
        state == SendState.NO_WATCH || state == SendState.NO_ANSWER || state == SendState.FAILED -> stateText(state)
        else -> R.string.unsent
    }
    // Keeps its words while it leaves.
    var last by remember { mutableIntStateOf(R.string.unsent) }
    if (text != null) last = text
    val bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    AnimatedVisibility(here && text != null, modifier, enter = fadeIn(tween(200)), exit = fadeOut(tween(200)), label = "hint") {
        val colors = MaterialTheme.colorScheme
        Surface(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = bottom + 90.dp).widthIn(max = 460.dp).fillMaxWidth(),
            shape = RoundedCornerShape(30.dp), color = colors.surfaceContainerHigh, contentColor = colors.onSurface, shadowElevation = 8.dp,
        ) {
            Row(Modifier.heightIn(min = 60.dp).padding(start = 22.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Text(stringResource(last), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleSmall)
                if (model.unsent && !model.sending) Button(model::send, Modifier.height(48.dp)) { Text(stringResource(R.string.send)) }
            }
        }
    }
}

@StringRes
private fun stateText(state: SendState): Int? = when (state) {
    SendState.IDLE -> null
    SendState.BUSY -> R.string.state_busy
    SendState.WAITING -> R.string.state_waiting
    SendState.DONE -> R.string.state_done
    SendState.INSTALLED -> R.string.state_installed
    SendState.NO_WATCH -> R.string.state_no_watch
    SendState.NO_ANSWER -> R.string.state_no_answer
    SendState.FAILED -> R.string.state_failed
}

/** The button that sends all looks, with what became of it. */
@Composable
fun SendBox(model: AppModel) {
    val busy = model.sending
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SendButton(stringResource(R.string.send_all), busy, Modifier.fillMaxWidth()) { model.retry() }
        val shown = model.library.looks.firstOrNull { it.id == model.pinned }
        if (model.library.plan.on && shown != null && !busy) {
            Text(stringResource(R.string.plan_waits, shown.title()), Modifier.padding(horizontal = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        if (model.fieldsCrowded) Text(stringResource(R.string.fields_crowded, Fields.MOST), Modifier.padding(horizontal = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        AnimatedContent(stateText(model.sendState), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, label = "state") {
            if (it != null) Text(stringResource(it), Modifier.fillMaxWidth().padding(horizontal = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OtherApp(model, busy)
    }
}

/** A button that fills up while something is on its way to the watch. */
@Composable
fun SendButton(text: String, busy: Boolean, modifier: Modifier, onClick: () -> Unit) {
    // The real end is unknown, so the bar slows down and never quite gets there.
    val done by animateFloatAsState(if (busy) 0.92f else 0f, if (busy) tween(9000, easing = LinearOutSlowInEasing) else tween(250), label = "progress")
    val colors = MaterialTheme.colorScheme
    Button(
        onClick, modifier.height(64.dp), enabled = !busy, shape = RoundedCornerShape(32.dp), contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(disabledContainerColor = colors.primary, disabledContentColor = colors.onPrimary),
    ) {
        Box(Modifier.fillMaxSize().drawBehind { drawRect(colors.tertiary.copy(alpha = 0.55f), size = Size(size.width * done, size.height)) }, Alignment.Center) {
            Text(if (busy) stringResource(R.string.sending) else text, style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** Leads to the watch app: to the Play Store on the watch if it is missing or old, or right into it. */
@Composable
private fun OtherApp(model: AppModel, busy: Boolean) {
    val installed = model.sendState == SendState.INSTALLED
    val missing = model.watchApp == WatchApp.MISSING && !installed && !busy && model.sendState != SendState.DONE
    val old = model.watchOld && !missing && !installed && !busy
    val store = missing || old
    if (!installed && !store) return
    if (store) Text(stringResource(if (old) R.string.watch_app_old else R.string.watch_app_missing), Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    FilledTonalButton(onClick = { model.openOnWatch(store) }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(if (old) R.string.update_on_watch else if (missing) R.string.install_on_watch else R.string.open_on_watch))
    }
    val result = when (model.opened) {
        Opened.NO -> return
        Opened.YES -> R.string.look_at_watch
        Opened.FAILED -> if (store) R.string.install_failed else R.string.open_failed
    }
    Text(
        stringResource(result), Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun Card(title: String, text: String?, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(34.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), Arrangement.spacedBy(6.dp)) {
            Text(title, Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.titleLarge)
            text?.let { Note(it) }
            content()
        }
    }
}

@Composable
private fun FieldSettings(fields: Fields, onChange: (Fields) -> Unit) {
    if (fields.sources.isNotEmpty()) {
        Amount(stringResource(R.string.field_size), fields.size, Fields.SIZES) { onChange(fields.copy(size = it)) }
        Amount(stringResource(R.string.field_gap), fields.gap, Fields.GAPS) { onChange(fields.copy(gap = it)) }
        Option(stringResource(R.string.fields_resting), stringResource(R.string.fields_resting_text), fields.resting) { onChange(fields.copy(resting = it)) }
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
    val never = stringResource(R.string.plan_never)
    @Composable
    fun occasion(title: Int, id: Long, set: (Long) -> Unit) =
        Pick(stringResource(title), looks.firstOrNull { it.id == id }?.title() ?: never, listOf(null) + looks, { it?.title() ?: never }) { set(it?.id ?: 0) }
    occasion(R.string.plan_weather, plan.weather) { id -> model.change { it.copy(plan = it.plan.copy(weather = id)) } }
    occasion(R.string.plan_low_battery, plan.lowBattery) { id -> model.change { it.copy(plan = it.plan.copy(lowBattery = id)) } }
    if (!plan.on) return
    @Composable
    fun row(title: Int, id: Long, set: (Long) -> Unit) {
        val current = looks.firstOrNull { it.id == id } ?: looks.first()
        Pick(stringResource(title), current.title(), looks, { it.title() }) { set(it.id) }
    }
    DayBar(looks, plan)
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

/** A working day from midnight to midnight, in the colours of its looks. */
@Composable
private fun DayBar(looks: List<SavedLook>, plan: TimePlan) {
    val phone = LocalPhonePalette.current
    val time = sampleTime()
    fun look(id: Long) = looks.firstOrNull { it.id == id } ?: looks.first()
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).height(60.dp), Arrangement.spacedBy(4.dp)) {
        for ((id, hours) in listOf(plan.otherwise to plan.from, plan.work to plan.to - plan.from, plan.otherwise to 24 - plan.to)) {
            val part by animateFloatAsState(hours.toFloat(), label = "hours")
            if (part < 0.1f) continue
            val colors = look(id).design.lookColors(phone, time.hour)
            Box(Modifier.weight(part).fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(colors.dial), Alignment.Center) {
                Text(look(id).title(), Modifier.padding(horizontal = 4.dp), color = colors.ink, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A line with a title and the current value, which opens the list of values. */
@Composable
fun <T> Pick(title: String, value: String, values: List<T>, name: @Composable (T) -> String, onPick: (T) -> Unit) {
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
fun Amount(title: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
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
