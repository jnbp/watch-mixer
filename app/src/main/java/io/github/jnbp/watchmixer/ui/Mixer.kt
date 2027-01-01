package io.github.jnbp.watchmixer.ui

import android.animation.ValueAnimator
import android.graphics.Canvas
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.Draft
import io.github.jnbp.watchmixer.Page
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.data.OwnFont
import io.github.jnbp.watchmixer.face.Around
import io.github.jnbp.watchmixer.face.ColorSet
import io.github.jnbp.watchmixer.face.ColorSets
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Display
import io.github.jnbp.watchmixer.face.Extra
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.Field
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.Info
import io.github.jnbp.watchmixer.face.InfoStyle
import io.github.jnbp.watchmixer.face.Numerals
import io.github.jnbp.watchmixer.face.PhoneColors
import io.github.jnbp.watchmixer.face.Rim
import io.github.jnbp.watchmixer.face.Scale
import io.github.jnbp.watchmixer.face.Surface
import io.github.jnbp.watchmixer.face.TimePlace
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Names the mixer as the page of the large watch. */
const val MIXER = "mixer"

/** The last entry of the bar, which holds switches instead of a reel. */
private const val MOTION = "motion"

/** One of the variants in the reel. */
private val OPTION = 74.dp

/** What the user can bring along. */
private class Loaders(val font: (String) -> Unit, val photo: (Int) -> Unit, val colors: () -> Unit)

/** The live watch above, and below it one part after the other with all its variants. */
@Composable
fun Mixer(model: AppModel, draft: Draft) {
    var full by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var solid by rememberSaveable { mutableStateOf(false) }
    // Up here it survives a turn of the phone while the file picker is open.
    var lettered by rememberSaveable { mutableStateOf("font") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { model.loadOwnFont(it, lettered) } }
    val load = { part: String ->
        lettered = part
        model.ownFontFailed = false
        picker.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/font-sfnt", "application/vnd.ms-opentype", "application/octet-stream"))
    }
    var place by rememberSaveable { mutableIntStateOf(0) }
    val dial = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { model.loadOwnPhoto(it, place) } }
    val colors = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(model::loadColors) }
    val loaders = Loaders(
        font = load,
        photo = { model.ownPhotoFailed = false; place = it; dial.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        colors = { model.ownPhotoFailed = false; colors.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
    )
    if (solid) return Preview3d(model, draft) { solid = false }
    fun save(then: () -> Unit) = if (model.save()) then() else full = true
    val leave = { if (model.changed) leaving = true else model.close() }
    val hour = sampleTime().hour
    val keep = { if (model.mixingTrial) model.keepForAll(hour) else save { model.close(); model.page = Page.MINE } }
    val send = { if (!model.sendDraft()) full = true }
    // While the page fades out there is no draft to leave.
    GestureBack(enabled = model.draft != null, onBack = leave)
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (maxWidth > maxHeight) {
            Row {
                Column(Modifier.weight(1f)) {
                    MixerTop(model, draft, leave, keep)
                    LiveWatch(model, draft.design, Modifier.weight(1f).fillMaxWidth()) { solid = true }
                }
                Column(Modifier.weight(1.1f).fillMaxHeight(), Arrangement.Center) { Controls(model, draft.design, Modifier.weight(1f, fill = false), loaders, send) }
            }
        } else {
            // With large letters or in a low window the choices scroll, and the watch stays in sight.
            val choices = (maxHeight - 56.dp - 250.dp - 160.dp).coerceAtLeast(150.dp)
            Column {
                MixerTop(model, draft, leave, keep)
                LiveWatch(model, draft.design, Modifier.weight(1f).fillMaxWidth()) { solid = true }
                Controls(model, draft.design, Modifier.heightIn(max = choices), loaders, send)
            }
        }
    }
    if (leaving) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            confirmButton = { TextButton(onClick = { leaving = false; keep() }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { leaving = false; model.close() }) { Text(stringResource(R.string.discard)) } },
            title = { Text(stringResource(R.string.leave_title)) },
        )
    }
    if (full) {
        AlertDialog(
            onDismissRequest = { full = false },
            confirmButton = { TextButton(onClick = { full = false }) { Text(stringResource(android.R.string.ok)) } },
            title = { Text(stringResource(R.string.full_title)) },
            text = { Text(stringResource(R.string.full_text)) },
        )
    }
}

@Composable
private fun MixerTop(model: AppModel, draft: Draft, onBack: () -> Unit, onSave: () -> Unit) {
    var naming by rememberSaveable { mutableStateOf(false) }
    val title = if (model.mixingTrial) stringResource(R.string.own_for_all) else draft.name ?: stringResource(templateName(draft.template))
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        TopButton(R.drawable.ic_back, stringResource(R.string.back), onClick = onBack)
        TextButton(onClick = { naming = true }, Modifier.weight(1f), enabled = !model.mixingTrial) {
            Text(title, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        TopButton(R.drawable.ic_undo, stringResource(R.string.undo), enabled = model.canUndo, onClick = model::undo)
        TopButton(R.drawable.ic_check, stringResource(R.string.save), onClick = onSave)
    }
    if (naming) {
        var text by rememberSaveable { mutableStateOf(draft.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = { naming = false },
            confirmButton = { TextButton(onClick = { model.rename(text); naming = false }) { Text(stringResource(R.string.save)) } },
            title = { Text(stringResource(R.string.rename)) },
            text = { OutlinedTextField(text, onValueChange = { text = it.take(30) }, placeholder = { Text(title) }, singleLine = true) },
        )
    }
}

@Composable
private fun TopButton(@DrawableRes icon: Int, name: String, enabled: Boolean = true, onClick: () -> Unit) =
    IconButton(onClick, enabled = enabled) { Icon(painterResource(icon), name) }

/** The running watch. A tap on a part opens its variants, dragging turns the watch, and a new part drops into its place. */
@Composable
private fun LiveWatch(model: AppModel, design: Design, modifier: Modifier, onSolid: () -> Unit) {
    val name = stringResource(R.string.preview)
    val resting = model.part == "alwaysOn"
    val rocking = design.depth && model.part == MOTION
    val phone = LocalPhonePalette.current
    val looks by rememberUpdatedState(design)
    val fields by rememberUpdatedState(model.library.fields)
    val message = restingFace(design, model.library.fields)
    // Only an own look begins like this, and only once.
    var open by remember { mutableStateOf(model.fresh && ValueAnimator.areAnimatorsEnabled()) }
    LaunchedEffect(Unit) {
        model.fresh = false
        delay(850)
        open = false
    }
    HeroSpace(
        MIXER,
        modifier.semantics { contentDescription = name }.pointerInput(Unit) {
            detectTapGestures { point ->
                val radius = minOf(size.width * HERO_WIDTH, size.height * HERO_FILL)
                val distance = hypot(point.x - size.width / 2f, point.y - size.height / 2f) / radius
                val wanted = if (distance < 0.5f) "hands" else if (distance < 0.82f) "numerals" else "markers"
                if (distance < 1.15f) model.part = if (parts.first { it.id == wanted }.matters(looks) { it.scene(phone, fields, 10) }) wanted else "display"
            }
        },
        { seconds ->
            if (open) apart()
            // Rocks a little, so that the depth can be seen where it is switched on.
            else if (rocking) Pose(pitch = 0.2f * sin(seconds * 1.3f), yaw = 0.4f * sin(seconds * 0.9f)).deep(true)
            else Pose(pitch = -0.05f, screen = if (resting) 1f else 0f)
        },
        alive = rocking,
        turnable = true,
        message = message,
    ) {
        FilledTonalIconButton(onSolid, Modifier.align(Alignment.BottomEnd).padding(end = 14.dp).size(48.dp)) { Icon(painterResource(R.drawable.ic_solid), stringResource(R.string.solid)) }
    }
}

/** Draws the always-on display in the measures of a dial. */
@Composable
private fun restingFace(design: Design, fields: Fields): (Canvas) -> Unit {
    val painter = LocalFacePainter.current
    val phone = LocalPhonePalette.current
    val time = sampleTime()
    return remember(design, fields, phone, painter) {
        val scene = design.scene(phone, fields, time.hour)
        val draw: (Canvas) -> Unit = { canvas ->
            painter.fields(canvas, scene.fields, resting = true)
            scene.alwaysOn.forEach { painter.layer(canvas, it, time) }
        }
        draw
    }
}

@Composable
private fun Controls(model: AppModel, design: Design, choices: Modifier, loaders: Loaders, onSend: () -> Unit) {
    val phone = LocalPhonePalette.current
    Column(choices.verticalScroll(rememberScrollState())) {
        val part = parts.firstOrNull { it.id == model.part }
        Heading(model, part, design)
        AnimatedContent(
            model.part,
            transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(80)) },
            label = "reel",
        ) { id ->
            val shown = parts.firstOrNull { it.id == id }
            if (shown == null) Motion(model, design) else key(id) {
                Column {
                    if (shown.choices.isNotEmpty()) Reel(model, shown, design, loaders)
                    More(model, id, design, loaders)
                }
            }
        }
    }
    PartBar(model, design)
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp), Arrangement.spacedBy(10.dp)) {
        DiceButton(stringResource(R.string.shuffle)) {
            model.shuffleDraft()
            // The new mix may have no use for the open part.
            val open = parts.firstOrNull { it.id == model.part }
            val mixed = model.draft?.design
            if (open != null && mixed != null && !open.matters(mixed) { it.scene(phone, model.library.fields, 10) }) model.part = "display"
        }
        SendButton(stringResource(R.string.to_watch), busy = false, Modifier.weight(1f), onSend)
    }
}

/** The part at hand, its variant in words, and the lock that keeps it when shuffling. */
@Composable
private fun Heading(model: AppModel, part: Part?, design: Design) {
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(part?.title ?: R.string.part_motion), style = MaterialTheme.typography.headlineMedium)
            val locked = part != null && part.id in model.locked
            val value = when {
                part == null -> ""
                part.id == "inscription" -> design.inscription
                part.id == "font" && design.font == FaceFont.OWN -> stringResource(R.string.font_own)
                part.id == "surface" && design.surface == Surface.PHOTO -> stringResource(R.string.surface_photo)
                part.id == "surface" && design.surface == Surface.PHOTOS -> stringResource(R.string.photos_turns)
                part.id == "colors" && design.phoneColors != PhoneColors.ALL && design.colors.isOwn -> stringResource(R.string.colors_own)
                part.id == "colors" && design.phoneColors == PhoneColors.ALL -> ""
                else -> part.choices.firstOrNull { it.isIn(design) }?.let { stringResource(it.labelFor(design)) }.orEmpty()
            }
            AnimatedContent(
                listOf(value, if (locked) stringResource(R.string.locked) else "").filter { it.isNotEmpty() }.joinToString(" · "),
                Modifier.weight(1f).padding(start = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                transitionSpec = { (fadeIn() + slideInVertically { it / 2 }) togetherWith (fadeOut() + slideOutVertically { -it / 2 }) },
                label = "value",
            ) { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            if (part != null && part.choices.isNotEmpty()) {
                IconToggleButton(locked, onCheckedChange = { model.locked = if (it) model.locked + part.id else model.locked - part.id }) {
                    Icon(painterResource(if (locked) R.drawable.ic_lock else R.drawable.ic_lock_open), stringResource(R.string.lock, stringResource(part.title)), Modifier.size(22.dp))
                }
            }
        }
        val note = when (part?.id) {
            "font" -> if (model.ownFontFailed) R.string.font_failed else null
            "inscription" -> if (model.ownFontFailed) R.string.font_failed else R.string.inscription_note
            "surface", "colors" -> if (model.ownPhotoFailed) R.string.photo_failed else null
            "display" -> if (design.display.ownsDial) R.string.whole_dial_note else if (design.timeAt != TimePlace.MIDDLE) R.string.time_aside_note else R.string.no_hands_note.takeIf { design.display != Display.ANALOG && design.display != Display.BOTH }
            "digitLook" -> R.string.digits_note.takeIf { design.display !in setOf(Display.DIGITAL, Display.STACKED, Display.SIDE, Display.QUARTET, Display.STEP, Display.BANNER, Display.CARDS) }
            "around" -> if (design.ring != design.around) R.string.ring_note else when (design.around) {
                Around.APPS, Around.APPS_COLORFUL -> R.string.apps_note
                Around.WEATHER -> R.string.weather_note
                else -> null
            }
            "bezel" -> R.string.bezel_note.takeIf { design.bezel != design.bezelShown }
            "infos" -> if (model.ownFontFailed) R.string.font_failed else if (design.infoPlaces == 0) R.string.infos_ring_note else R.string.infos_note
            "rim" -> R.string.rim_note.takeIf { design.rim == Rim.STEPS || design.rim == Rim.BOTH }
            "extra" -> if (design.extra == Extra.WEATHER || design.extra == Extra.FORECAST) R.string.weather_note else null
            "date" -> R.string.date_note
            "phoneColors" -> R.string.phone_colors_note
            "alwaysOn" -> R.string.always_on_note
            else -> null
        }
        note?.let { Text(stringResource(it), Modifier.padding(end = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
    }
}

/** All variants of a part. The chosen one is the largest. */
@Composable
private fun Reel(model: AppModel, part: Part, design: Design, loaders: Loaders) {
    // Colours the user has kept stand before the ready-made ones.
    val kept = if (part.id == "colors") model.library.colors.map { set -> Choice(R.string.colors_kept, { it.colors == set }) { it.copy(colors = set, phoneColors = if (it.phoneColors == PhoneColors.ALL) PhoneColors.OFF else it.phoneColors) } } else emptyList()
    val phone = LocalPhonePalette.current
    val fields = model.library.fields
    val choices = kept + remember(part, design, phone, fields) { part.different(design) { it.scene(phone, fields, 10) } }
    // Something of one's own comes first, so the others move on by one.
    val before = if (part.id in setOf("font", "surface", "colors")) 1 else 0
    val own = when (part.id) {
        "font" -> design.font == FaceFont.OWN
        "surface" -> design.surface == Surface.PHOTO || design.surface == Surface.PHOTOS
        "colors" -> design.colors.isOwn && design.colors !in model.library.colors && design.phoneColors != PhoneColors.ALL
        else -> false
    }
    val selected = when {
        own -> 0
        part.id == "colors" && design.phoneColors == PhoneColors.ALL -> -1
        else -> choices.indexOfFirst { it.isIn(design) }.let { if (it < 0) -1 else it + before }
    }
    val touch = LocalHapticFeedback.current
    // Index -1 is the own one.
    val variant: @Composable (Int) -> Unit = { index ->
        if (index < 0) {
            when (part.id) {
                "font" -> OwnOption(
                    stringResource(if (model.hasOwnFont && !own) R.string.font_own else R.string.font_load), own, model.hasOwnFont,
                    onClick = { if (model.hasOwnFont && !own) model.edit(design.copy(font = FaceFont.OWN)) else loaders.font("font") },
                ) { Digits(FaceFont.OWN) }
                "surface" -> OwnOption(
                    stringResource(if (model.hasOwnPhoto) R.string.surface_photo else R.string.photo_load), own, model.hasOwnPhoto,
                    // Another photo comes from the row below, so that no tap replaces one by accident.
                    onClick = { if (!model.hasOwnPhoto) loaders.photo(0) else if (!own) model.edit(design.copy(surface = Surface.PHOTO).withPhotos(model.photoCount)) },
                ) { FaceView(if (own) design else design.copy(surface = Surface.PHOTO).withPhotos(model.photoCount), Modifier.fillMaxSize()) }
                else -> {
                    val phone = LocalPhonePalette.current
                    val hour = sampleTime().hour
                    OwnOption(stringResource(R.string.colors_own), own, own, onClick = { if (!own) model.edit(design.asOwnColors(phone, hour)) }) { Swatch(design.colors) }
                }
            }
        } else {
            val choice = choices[index]
            Variant(stringResource(choice.labelFor(design)), index + before == selected, onClick = { touch.performHapticFeedback(HapticFeedbackType.SegmentTick); model.edit(choice.apply(design)) }) {
                val changed = choice.apply(design)
                when (part.id) {
                    "font" -> Digits(changed.font)
                    "colors" -> Swatch(changed.colors)
                    else -> FaceView(changed, Modifier.fillMaxSize(), ambient = part.id == "alwaysOn")
                }
            }
        }
    }
    val indices = (-before..choices.lastIndex).toList()
    Variants(indices, selected, variant)
}

/** Two rows of variants, and a glimpse of the third if there are more. */
@Composable
private fun Variants(indices: List<Int>, selected: Int, variant: @Composable (Int) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val columns = ((maxWidth - 24.dp) / OPTION).toInt().coerceAtLeast(1)
    val state = rememberLazyGridState()
    LaunchedEffect(selected) {
        val seen = state.layoutInfo.let { layout -> layout.visibleItemsInfo.any { it.index == selected && it.offset.y >= 0 && it.offset.y + it.size.height <= layout.viewportSize.height } }
        if (selected >= 0 && !seen) state.animateScrollToItem(selected / columns * columns)
    }
    LazyVerticalGrid(
        GridCells.Fixed(columns), Modifier.fillMaxWidth().padding(vertical = 6.dp).heightIn(max = OPTION * 2.35f), state,
        contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly,
    ) { gridItems(indices, key = { it }) { Box(contentAlignment = Alignment.Center) { variant(it) } } }
}

/** A round variant. Chosen, it grows and gets a ring. */
@Composable
private fun Variant(name: String, chosen: Boolean, onClick: () -> Unit, across: Dp = OPTION, content: @Composable () -> Unit) {
    val scale by animateFloatAsState(if (chosen) 1f else 0.8f, tween(120), label = "size")
    val ring by animateDpAsState(if (chosen) 3.dp else 0.dp, label = "ring")
    val color = MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(across).graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (chosen) 1f else 0.82f }
            .drawBehind { if (ring > 0.dp) drawCircle(color, size.minDimension / 2 - ring.toPx() / 2, style = Stroke(ring.toPx())) }
            .clip(CircleShape).selectable(chosen, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = name }.padding(6.dp),
    ) { content() }
}

@Composable
private fun Digits(font: FaceFont, sample: String = "12") {
    val painter = LocalFacePainter.current
    val version = LocalOwnFiles.current
    val colors = LocalLookColors.current
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize().clip(CircleShape).background(colors.dial)) {
        version
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        paint.typeface = painter.font(font)
        paint.textSize = size.minDimension * 0.46f
        paint.textAlign = android.graphics.Paint.Align.CENTER
        paint.color = android.graphics.Color.argb(255, (colors.ink.red * 255).toInt(), (colors.ink.green * 255).toInt(), (colors.ink.blue * 255).toInt())
        drawIntoCanvas { it.nativeCanvas.drawText(sample, center.x, center.y - (paint.ascent() + paint.descent()) / 2, paint) }
    }
}

/** Half the dial, the rest its ink and accent. */
@Composable
fun Swatch(colors: ColorSet) {
    val phone = LocalPhonePalette.current
    val dark = LocalLookColors.current.dark
    val look = remember(colors, dark, phone) { Design(colors = colors, mode = if (dark) io.github.jnbp.watchmixer.face.Mode.DARK else io.github.jnbp.watchmixer.face.Mode.LIGHT).lookColors(phone, 12) }
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize().clip(CircleShape)) {
        drawArc(look.dial, 90f, 180f, true)
        drawArc(look.ink, -90f, 110f, true)
        drawArc(look.accent, 20f, 70f, true)
    }
}

/** Shows [content] once there is something of one's own, and a plus until then. */
@Composable
private fun OwnOption(name: String, chosen: Boolean, there: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Variant(name, chosen, onClick) {
        if (there) {
            content()
        } else {
            Plus()
        }
    }
}

@Composable
private fun Plus() {
    val ink = MaterialTheme.colorScheme.onBackground
    Box(
        Modifier.fillMaxSize().drawBehind {
            drawCircle(ink, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))))
        },
        Alignment.Center,
    ) { Icon(painterResource(R.drawable.ic_plus), null, Modifier.size(28.dp)) }
}

/** What else can be set for a part, below its variants. */
@Composable
private fun More(model: AppModel, part: String, design: Design, loaders: Loaders) = when (part) {
    // Without numerals the row folds away, and the watch above takes its room.
    "numerals" -> AnimatedVisibility(design.numerals != Numerals.NONE) {
        Sizes(R.string.numeral_size, design.numeralSize, R.string.size_small, R.string.size_large) { model.edit(design.copy(numeralSize = it)) }
    }
    "hands" -> Column {
        Sizes(R.string.hand_length, design.handLength, R.string.length_short, R.string.length_long) { model.edit(design.copy(handLength = it)) }
        Sizes(R.string.hand_width, design.handWidth, R.string.width_slim, R.string.width_wide) { model.edit(design.copy(handWidth = it)) }
    }
    "colors" -> Column {
        if (design.colors.isOwn && design.phoneColors != PhoneColors.ALL) {
            OwnColors(model, design, loaders.colors)
        } else {
            val phone = LocalPhonePalette.current
            val hour = sampleTime().hour
            MoreButton(R.drawable.ic_colors, R.string.colors_mix) { model.edit(design.asOwnColors(phone, hour)) }
        }
        Option(stringResource(R.string.black_dial), stringResource(R.string.black_text), design.black) { model.edit(design.copy(black = it)) }
    }
    "display" -> TimeSettings(model, design)
    "surface" -> Photos(model, design, loaders.photo)
    "inscription" -> Inscription(model, design) { loaders.font("inscription") }
    "infos" -> Infos(model, design) { loaders.font("infos") }
    "fields" -> LookFields(model, design)
    else -> Unit
}

/** Where the time stands, and how large it is. */
@Composable
private fun TimeSettings(model: AppModel, design: Design) = Column {
    val phone = LocalPhonePalette.current
    val fields = model.library.fields
    val places = design.timePlaces
    if (places.isNotEmpty()) {
        val at = if (design.display == Display.BOTH) (if (design.timePlace == TimePlace.BOTTOM) TimePlace.BOTTOM else TimePlace.TOP) else design.timeAt
        LazyRow(Modifier.padding(bottom = 8.dp), contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(places) { (place, name) ->
                Pill(stringResource(name), place == at) {
                    // Aside, the time leaves room for values.
                    val aside = place != TimePlace.MIDDLE && design.display != Display.BOTH && design.infoStyle == InfoStyle.NONE && design.timeAt == TimePlace.MIDDLE
                    model.edit(design.copy(timePlace = place, infoStyle = if (aside) InfoStyle.CIRCLES else design.infoStyle))
                }
            }
        }
    }
    // Only sizes that differ on this dial are worth a choice.
    val sizes = remember(design, phone, fields) { Scale.entries.distinctBy { design.copy(timeSize = it).scene(phone, fields, 10) } }
    if (sizes.size == Scale.entries.size || design.display == Display.QUARTET) Sizes(R.string.time_size, design.timeSize, R.string.size_small, R.string.size_large, sizes) { model.edit(design.copy(timeSize = it)) }
}

/** The photos of the user. A tap puts one on the dial, and all together they can take turns. */
@Composable
private fun Photos(model: AppModel, design: Design, load: (Int) -> Unit) {
    val count = model.photoCount
    val shown = design.surface == Surface.PHOTO || design.surface == Surface.PHOTOS
    var removing by remember { mutableStateOf(false) }
    if (count == 0 || !shown) return MoreButton(R.drawable.ic_photo, if (count == 0) R.string.photo_load else R.string.surface_photo) {
        if (count == 0) load(0) else model.edit(design.copy(surface = Surface.PHOTO).withPhotos(count))
    }
    Column {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), Arrangement.spacedBy(4.dp)) {
            for (place in 0 until count) {
                Variant(stringResource(R.string.photo_number, place + 1), design.surface == Surface.PHOTO && design.photo == place, onClick = { model.edit(design.copy(surface = Surface.PHOTO, photo = place)) }) {
                    FaceView(design.copy(surface = Surface.PHOTO, photo = place), Modifier.fillMaxSize())
                }
            }
            if (count < Design.MAX_PHOTOS) OwnOption(stringResource(R.string.photo_more), chosen = false, there = false, onClick = { load(count) }) {}
        }
        if (count > 1) Option(stringResource(R.string.photos_turns), stringResource(R.string.photos_turns_text), design.surface == Surface.PHOTOS) { turns ->
            model.edit(design.copy(surface = if (turns) Surface.PHOTOS else Surface.PHOTO).withPhotos(count))
        }
        if (design.surface == Surface.PHOTO) Row {
            MoreButton(R.drawable.ic_photo, R.string.photo_other) { load(design.photo) }
            TextButton(onClick = { removing = true }) { Text(stringResource(R.string.photo_remove)) }
        }
    }
    if (removing) AlertDialog(
        onDismissRequest = { removing = false },
        confirmButton = { TextButton(onClick = { removing = false; model.removeOwnPhoto(design.photo) }) { Text(stringResource(R.string.photo_remove)) } },
        dismissButton = { TextButton(onClick = { removing = false }) { Text(stringResource(android.R.string.cancel)) } },
        title = { Text(stringResource(R.string.photo_remove_title)) },
        text = { Text(stringResource(R.string.photo_remove_text)) },
    )
}

/** The words on the dial. They are written in a window of their own, which the keyboard does not cover. */
@Composable
private fun Inscription(model: AppModel, design: Design, onLoad: () -> Unit) = Column {
    var writing by rememberSaveable { mutableStateOf(false) }
    MoreButton(R.drawable.ic_inscription, if (design.inscription.isEmpty()) R.string.inscription_add else R.string.inscription_change) { writing = true }
    AnimatedVisibility(design.inscription.isNotEmpty()) {
        Column {
            Fonts(design.inscriptionFont, "Aa", onLoad) { model.edit(design.copy(inscriptionFont = it)) }
            Sizes(R.string.numeral_size, design.inscriptionSize, R.string.size_small, R.string.size_large) { model.edit(design.copy(inscriptionSize = it)) }
        }
    }
    if (writing) {
        var text by rememberSaveable { mutableStateOf(design.inscription) }
        AlertDialog(
            onDismissRequest = { writing = false },
            confirmButton = { TextButton(onClick = { model.edit(design.copy(inscription = text.trim())); writing = false }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { writing = false }) { Text(stringResource(android.R.string.cancel)) } },
            title = { Text(stringResource(R.string.part_inscription)) },
            text = { OutlinedTextField(text, onValueChange = { text = Design.inscription(it) }, placeholder = { Text(stringResource(R.string.inscription_hint)) }, singleLine = true) },
        )
    }
}

/** What the four places of a look show. */
@Composable
private fun Infos(model: AppModel, design: Design, onLoad: () -> Unit) = Column {
    var place by rememberSaveable { mutableIntStateOf(0) }
    val places = design.infoPlaces
    if (places > 0 && (design.infoStyle != InfoStyle.NONE || design.display == Display.LINES || design.display == Display.INSTRUMENT)) {
        val chosen = place.coerceAtMost(places - 1)
        val names = if (design.display.ownsDial) List(places) { "${it + 1}" } else listOf(R.string.field_top, R.string.field_right, R.string.field_bottom, R.string.field_left).map { stringResource(it) }
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(names.size) { index ->
                val name = names[index]
                val value = stringResource(design.infos[index].label)
                Pill("$name: $value", index == chosen) { place = index }
            }
        }
        LazyRow(Modifier.padding(vertical = 8.dp), contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Info.entries) { info ->
                FilterChip(design.infos[chosen] == info, onClick = { model.edit(design.copy(infos = design.infos.mapIndexed { index, old -> if (index == chosen) info else old })) }, label = { Text(stringResource(info.label)) })
            }
        }
    }
    if (design.infoStyle != InfoStyle.NONE || design.display == Display.LINES || design.display == Display.INSTRUMENT) Fonts(design.valuesFont, "12", onLoad) { model.edit(design.copy(valuesFont = it)) }
}

/** The fields of this look alone. */
@Composable
private fun LookFields(model: AppModel, design: Design) = Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
    var field by rememberSaveable { mutableStateOf(Field.LEFT) }
    val usual = model.library.fields
    val source = design.takeIf { it.showFields }?.chosenFields(usual)?.get(field)
    Places(field) { field = it }
    if (field == design.timeField) Text(stringResource(R.string.time_aside_note), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    Sources(source, usual.values, { model.edit(design.withField(usual, field, it)) }) { FieldEditor(model, source) }
}

/** Another font for a few words. The first one leaves them in the font of the look, and the second one is a file of the user. */
@Composable
private fun Fonts(chosen: FaceFont?, sample: String, onLoad: () -> Unit, onPick: (FaceFont?) -> Unit) = Column {
    val own = LocalOwnFiles.current
    val context = LocalContext.current
    val (there, offered) = remember(own) { OwnFont.exists(context) to listOf(null, FaceFont.OWN) + FaceFont.entries.filter { it.writes && it != FaceFont.OWN } }
    val names = remember { parts.first { it.id == "font" }.choices }
    Text(stringResource(R.string.part_font), Modifier.padding(start = 24.dp, top = 6.dp), style = MaterialTheme.typography.titleSmall)
    LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        items(offered) { font ->
            // The chosen one can be exchanged with another tap.
            val load = font == FaceFont.OWN && (!there || chosen == font)
            val name = if (font == null) stringResource(R.string.font_like_look) else if (font == FaceFont.OWN) stringResource(if (load) R.string.font_load else R.string.font_own) else stringResource(names.first { it.isIn(Design(font = font)) }.label)
            Variant(name, font == chosen, onClick = { if (load) onLoad() else onPick(font) }, across = 62.dp) {
                if (font == FaceFont.OWN && !there) Plus()
                else if (font != null) Digits(font, sample)
                else Box(Modifier.fillMaxSize().clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), Alignment.Center) { Icon(painterResource(R.drawable.ic_watch), null, Modifier.size(24.dp)) }
            }
        }
    }
}

/** Leads to something that is easily missed at the start of a long row. */
@Composable
private fun MoreButton(@DrawableRes icon: Int, @StringRes text: Int, onClick: () -> Unit) =
    FilledTonalButton(onClick, Modifier.padding(start = 20.dp, bottom = 8.dp)) {
        Icon(painterResource(icon), null, Modifier.size(20.dp))
        Text(stringResource(text), Modifier.padding(start = 8.dp))
    }

@Composable
private fun Sizes(@StringRes title: Int, value: Scale, @StringRes small: Int, @StringRes large: Int, offered: List<Scale> = Scale.entries, onPick: (Scale) -> Unit) {
    val shown = listOf(Scale.SMALL to small, Scale.NORMAL to R.string.size_normal, Scale.LARGE to large).filter { it.first in offered || it.first == value }
    // The mark glides from one size to the next.
    val places = remember(shown.size) { mutableStateMapOf<Scale, Rect>() }
    val calm = spring<Float>(dampingRatio = 0.8f, stiffness = 420f)
    val left = remember(shown.size) { Animatable(0f) }
    var placed by remember(shown.size) { mutableStateOf(false) }
    val wide = remember(shown.size) { Animatable(0f) }
    val goal = places[value]
    LaunchedEffect(goal) {
        if (goal == null) return@LaunchedEffect
        if (!placed) {
            left.snapTo(goal.left)
            wide.snapTo(goal.width)
            placed = true
        } else {
            launch { left.animateTo(goal.left, calm) }
            wide.animateTo(goal.width, calm)
        }
    }
    val mark = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Row(
            Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).drawBehind {
                if (placed) drawRoundRect(mark, Offset(left.value, 0f), Size(wide.value, size.height), CornerRadius(size.height / 2))
            },
        ) {
            for ((scale, label) in shown) {
                Box(
                    Modifier.onPlaced { places[scale] = it.boundsInParent() }.clip(CircleShape).selectable(scale == value, role = Role.RadioButton) { onPick(scale) }.heightIn(min = 44.dp).padding(horizontal = 14.dp),
                    Alignment.Center,
                ) { Text(stringResource(label), style = MaterialTheme.typography.labelLarge, maxLines = 1) }
            }
        }
    }
}

/** Where the row goes on, its end fades, so that nobody misses the rest. */
private fun Modifier.fadedEnds(state: LazyListState) = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    val wide = 36.dp.toPx()
    val ltr = layoutDirection == LayoutDirection.Ltr
    if (if (ltr) state.canScrollBackward else state.canScrollForward) drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, wide), size = Size(wide, size.height), blendMode = BlendMode.DstIn)
    if (if (ltr) state.canScrollForward else state.canScrollBackward) {
        drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - wide, size.width), Offset(size.width - wide, 0f), Size(wide, size.height), blendMode = BlendMode.DstIn)
    }
}

/** The parts that change something on this watch, with their names below the icons. */
@Composable
private fun PartBar(model: AppModel, design: Design) {
    val phone = LocalPhonePalette.current
    val fields = model.library.fields
    fun useful(design: Design) = parts.filter { part -> part.matters(design) { it.scene(phone, fields, 10) } }.map { it.id }.toSet()
    var useful by remember { mutableStateOf(useful(design)) }
    // Many dials are drawn for this, so the screen does not wait for them.
    LaunchedEffect(design, phone, fields) { useful = withContext(Dispatchers.Default) { useful(design) } }
    val entries = parts.filter { it.id in useful || it.id == model.part }.map { Triple(it.id, it.icon, it.title) } + Triple(MOTION, R.drawable.ic_motion, R.string.part_motion)
    fun place() = maxOf(0, entries.indexOfFirst { it.first == model.part } - 1)
    val state = rememberLazyListState(place())
    LaunchedEffect(model.part, entries.size) { state.animateScrollToItem(place()) }
    LazyRow(
        Modifier.padding(horizontal = 14.dp).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(MaterialTheme.colorScheme.surfaceVariant).fadedEnds(state),
        state, contentPadding = PaddingValues(6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(entries, key = { it.first }) { (id, icon, title) ->
            val chosen = id == model.part
            val back by animateColorAsState(if (chosen) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent, label = "back")
            Column(
                Modifier.animateItem().clip(RoundedCornerShape(26.dp)).background(back).selectable(chosen, role = Role.Tab) { model.part = id }
                    .widthIn(min = 72.dp).heightIn(min = 58.dp).padding(horizontal = 12.dp, vertical = 7.dp),
                Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                Alignment.CenterHorizontally,
            ) {
                Icon(painterResource(icon), null, Modifier.size(23.dp))
                Text(stringResource(title), style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Motion(model: AppModel, design: Design) = Column(Modifier.padding(vertical = 6.dp)) {
    val phone = LocalPhonePalette.current
    val fields = model.library.fields
    fun scene(glide: Boolean) = design.copy(glide = glide).scene(phone, fields, 10)
    val glides = remember(design, phone, fields) { scene(true) != scene(false) }
    if (glides) Option(stringResource(R.string.glide), stringResource(R.string.glide_text), design.glide) { model.edit(design.copy(glide = it)) }
    Option(stringResource(R.string.depth), stringResource(R.string.depth_text), design.depth) { model.edit(design.copy(depth = it)) }
}

@Composable
fun Option(title: String, text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(horizontal = 20.dp, vertical = 4.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
fun Note(text: String) =
    Text(text, Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
