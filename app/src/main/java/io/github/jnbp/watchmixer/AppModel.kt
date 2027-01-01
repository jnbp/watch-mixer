package io.github.jnbp.watchmixer

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.jnbp.watchmixer.data.DeviceNotes
import io.github.jnbp.watchmixer.data.Library
import io.github.jnbp.watchmixer.data.LibraryJson
import io.github.jnbp.watchmixer.data.LibraryStore
import io.github.jnbp.watchmixer.data.OwnFont
import io.github.jnbp.watchmixer.data.OwnPhoto
import io.github.jnbp.watchmixer.data.SavedLook
import io.github.jnbp.watchmixer.face.ColorSet
import io.github.jnbp.watchmixer.face.ColorSets
import io.github.jnbp.watchmixer.face.Colors
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Display
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.FaceSpec
import io.github.jnbp.watchmixer.face.Field
import io.github.jnbp.watchmixer.face.FieldSource
import io.github.jnbp.watchmixer.face.FieldValues
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.Mode
import io.github.jnbp.watchmixer.face.PhoneColors
import io.github.jnbp.watchmixer.face.Surface
import io.github.jnbp.watchmixer.face.Template
import io.github.jnbp.watchmixer.ui.isDark
import io.github.jnbp.watchmixer.link.ColorWatch
import io.github.jnbp.watchmixer.link.FaceSender
import io.github.jnbp.watchmixer.link.WatchLink
import io.github.jnbp.watchmixer.ui.Mood
import io.github.jnbp.watchmixer.ui.shuffle
import io.github.jnbp.watchmixer.widget.LookWidget
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Page { DISCOVER, MINE, WATCH }

/** A look in the mixer. [id] is null until it is saved for the first time. */
data class Draft(val id: Long?, val template: String?, val name: String?, val design: Design)

enum class SendState { IDLE, BUSY, WAITING, DONE, INSTALLED, NO_WATCH, NO_ANSWER, FAILED }

/** Whether a watch is in reach and has the watch app, as far as the phone knows. */
enum class WatchApp { UNKNOWN, NO_WATCH, MISSING, READY }

/** The steps of the setup guide. */
enum class GuideStep { START, CONNECT, LOOK, ACTIVATE, DONE }

/** Other colours for a look: a set of them, or without one only a black dial. */
data class Trial(val colors: ColorSet?)

fun Design.tried(trial: Trial?): Design = when {
    trial == null -> this
    trial.colors == null -> copy(black = true)
    // Colours that are the same by day and night bring their own brightness along.
    trial.colors.light == trial.colors.dark -> copy(
        colors = trial.colors, phoneColors = PhoneColors.OFF, mode = if (Colors.readable(trial.colors.dark.dial) == "#ffffff") Mode.DARK else Mode.LIGHT,
    )
    else -> copy(colors = trial.colors, phoneColors = PhoneColors.OFF)
}

private const val TRIAL_BLACK = "black"
private const val TRIAL_COLORS = "colors"

/** What became of opening something on the watch. */
enum class Opened { NO, YES, FAILED }

class AppModel(application: Application, private val handle: SavedStateHandle) : AndroidViewModel(application) {
    private val store = LibraryStore(application)
    private val link = WatchLink(application)

    var library by mutableStateOf(store.load())
        private set
    private val pageState = mutableStateOf(Page.entries.getOrElse(handle.get<Int>("page") ?: 0) { Page.DISCOVER })
    var page: Page
        get() = pageState.value
        set(value) {
            pageState.value = value
            handle["page"] = value.ordinal
        }

    private val categoryState = mutableStateOf(handle.get<Int>("category")?.let { Mood.entries.getOrNull(it) })

    /** The subject whose looks the first page shows, or null for the overview. */
    var category: Mood?
        get() = categoryState.value
        set(value) {
            categoryState.value = value
            handle["category"] = value?.ordinal ?: -1
        }

    /** The ready-made look the first page shows large. The app takes its colours. */
    var picked by mutableStateOf<Template?>(null)

    /** An own look has just begun, so its parts come together once. */
    var fresh by mutableStateOf(false)

    /** Rises with every tap on the page that is already open, which then scrolls to its top. */
    var toTop by mutableIntStateOf(0)

    private val device = DeviceNotes(application)
    private val guideState = mutableStateOf(
        handle.get<Int>("guide")?.let { GuideStep.entries.getOrNull(it) } ?: if (device.guideSeen) null else GuideStep.START,
    )

    /** Where the setup guide is, or null while it is closed. */
    var guide: GuideStep?
        get() = guideState.value
        private set(value) {
            guideState.value = value
            handle["guide"] = value?.ordinal ?: -1
        }

    // The draft also survives if Android ends the app in the background.
    private val draftState = mutableStateOf(
        handle.get<String>("draft")?.let { LibraryJson.readLook(it) }?.let { Draft(it.id.takeIf { id -> id != 0L }, it.template, it.name, it.design) },
    )
    var draft: Draft?
        get() = draftState.value
        private set(value) {
            draftState.value = value
            handle["draft"] = value?.let { LibraryJson.writeLook(SavedLook(it.id ?: 0, it.template, it.name, it.design)) }
        }

    private val changedState = mutableStateOf(handle.get<Boolean>("changed") ?: false)

    /** The draft holds changes that would be lost. */
    var changed: Boolean
        get() = changedState.value
        private set(value) {
            changedState.value = value
            handle["changed"] = value
        }
    /** The part whose choices the mixer shows, by its id. */
    private val partState = mutableStateOf(handle.get<String>("part") ?: "hands")
    var part: String
        get() = partState.value
        set(value) {
            partState.value = value
            handle["part"] = value
        }
    var locked by mutableStateOf(emptySet<String>())
    var sendState by mutableStateOf(SendState.IDLE)
        private set
    var watchApp by mutableStateOf(WatchApp.UNKNOWN)
        private set
    /** The watch app is there, but older than this app needs it. */
    var watchOld by mutableStateOf(false)
        private set
    var opened by mutableStateOf(Opened.NO)
        private set
    val log = mutableStateListOf<String>()
    /** The day the app came to the front. */
    var today: LocalDate by mutableStateOf(LocalDate.now())
        private set
    private var sentContents by mutableStateOf(device.sentContents)

    /** The watch does not show yet what the user has chosen here. */
    val unsent: Boolean by derivedStateOf {
        ownFilesVersion
        library.looks.isNotEmpty() && FaceSender.contents(application, library) != sentContents
    }
    private var waiting: Job? = null
    private var opening: Job? = null
    private var sendAgain = false

    /** What the watch said to the current transfer. It can come before sending returns. */
    private var answer: SendState? = null

    /** Earlier versions of the draft, for undo. */
    private val history = mutableStateListOf<Design>()
    val canUndo: Boolean get() = history.isNotEmpty()

    init {
        viewModelScope.launch {
            link.results().collect { (from, result) ->
                pinned = device.nowLook
                // Another watch than the picked one has answered to a wish of its own.
                if (from != watch && from != device.pendingWatch) return@collect
                note("Watch: $result")
                waiting?.cancel()
                val state = when {
                    result.startsWith("failed") -> SendState.FAILED
                    "active: true" in result -> SendState.DONE
                    else -> SendState.INSTALLED
                }
                answer = state
                watchApp = WatchApp.READY
                FaceSender.answered(getApplication(), from, result)
                sentContents = device.sentContents
                if (sendState != SendState.BUSY) sendState = state
            }
        }
    }

    // ---- looks ----

    fun change(change: (Library) -> Library) {
        library = change(library)
        store.save(library)
        LookWidget.refresh(getApplication())
    }

    private var sharing: Job? = null

    /** Changes what the fields show. The watch gets it a moment later, without a new watch face. */
    fun changeValues(values: FieldValues) {
        change { it.copy(fields = it.fields.copy(values = values)) }
        sharing?.cancel()
        sharing = viewModelScope.launch {
            delay(1_000)
            FaceSender.share(getApplication(), library)
        }
    }

    /** The set of colours that comes back when the user goes from the original ones to a colour. */
    var trialColors by mutableStateOf(colorsOf(device.trialColors) ?: ColorSets.petrol)
        private set

    private val trialState = mutableStateOf(when (device.trial) {
        TRIAL_BLACK -> Trial(null)
        TRIAL_COLORS -> colorsOf(device.trialColors)?.let(::Trial)
        else -> null
    })

    /** The colours all ready-made watches show themselves in, until the user goes back to their own ones. */
    var trial: Trial?
        get() = trialState.value
        set(value) {
            trialState.value = value
            value?.colors?.let {
                trialColors = it
                device.trialColors = it.id
            }
            device.trial = if (value == null) null else if (value.colors == null) TRIAL_BLACK else TRIAL_COLORS
        }

    private fun colorsOf(id: String?): ColorSet? = id?.let { ColorSets.byId(it) ?: library.colors.firstOrNull { own -> own.id == it } }

    /** Colours are being mixed for all watches, not only for the look in the mixer. */
    private val mixingState = mutableStateOf(handle.get<Boolean>("mixingTrial") ?: false)
    var mixingTrial: Boolean
        get() = mixingState.value
        private set(value) {
            mixingState.value = value
            handle["mixingTrial"] = value
        }

    /** Takes the colours of the draft for all watches and leads back to them. Every dial gets just what was mixed. */
    fun keepForAll(hour: Int) {
        val design = draft?.design ?: return
        var colors = design.colors
        if (colors.isOwn && colors !in library.colors) {
            val seen = if (design.isDark(hour)) colors.dark else colors.light
            colors = ColorSet("${ColorSets.OWN}_${System.currentTimeMillis()}", seen, seen)
            change { it.copy(colors = listOf(colors) + it.colors) }
        }
        trial = if (design.black) Trial(null) else Trial(colors)
        close()
    }

    /** Leads to the mixing of own colours. Once they are kept, the first page shows all watches in them. */
    fun mixTrial(design: Design) {
        openNew(design)
        fresh = false
        part = "colors"
        mixingTrial = true
    }

    /** What stands large on the first page once something was picked. */
    val onStage: Design? get() = (picked ?: category?.face)?.design?.tried(trial)

    fun open(template: Template, trial: Trial? = null) = open(Draft(null, template.id, null, template.design.tried(trial)))
    fun open(look: SavedLook) = open(Draft(look.id, look.template, look.name, look.design))

    private fun open(new: Draft) {
        draft = new
        changed = false
        fresh = false
        mixingTrial = false
        // Without hands there would be nothing to see in their choices.
        part = if (new.design.display == Display.ANALOG || new.design.display == Display.BOTH) "hands" else "display"
        ownFontFailed = false
        ownPhotoFailed = false
        adjusting = false
        locked = emptySet()
        history.clear()
    }

    /** A finger is moving a slider. The watch follows at once, and undo goes back to before it. */
    var adjusting by mutableStateOf(false)
        private set

    fun adjust(design: Design) {
        val current = draft ?: return
        if (current.design == design) return
        if (!adjusting) return edit(design).also { adjusting = true }
        draft = current.copy(design = design)
    }

    fun adjusted() {
        adjusting = false
    }

    fun edit(design: Design) {
        val current = draft ?: return
        adjusting = false
        if (current.design == design) return
        history += current.design
        if (history.size > 50) history.removeAt(0)
        draft = current.copy(design = design)
        changed = true
    }

    /** Keeps the colours of the draft for other looks. */
    fun keepColors() {
        val design = draft?.design ?: return
        val kept = design.colors.copy(id = "${ColorSets.OWN}_${System.currentTimeMillis()}")
        change { it.copy(colors = listOf(kept) + it.colors) }
        edit(design.copy(colors = kept))
    }

    /** The looks that use them keep their colours. */
    fun forgetColors(colors: ColorSet) {
        change { it.copy(colors = it.colors - colors) }
        if (trial?.colors == colors) trial = null
        if (trialColors == colors) trialColors = ColorSets.petrol
        draft?.let { edit(it.design.copy(colors = it.design.colors.copy(id = ColorSets.OWN))) }
    }

    fun undo() {
        val previous = history.removeLastOrNull() ?: return
        draft = draft?.copy(design = previous)
    }

    fun shuffleDraft() {
        draft?.let { edit(shuffle(it.design, locked)) }
    }

    /** The looks on the watch change without the wearer: by the plan, or from day to night. */
    val changesByItself: Boolean get() {
        fun known(id: Long) = library.looks.firstOrNull { it.id == id } ?: library.looks.firstOrNull()
        val sent = library.looks.firstOrNull { it.id == pinned }
        val planned = library.plan.run { if (on) listOf(known(work), known(weekend), known(otherwise)) else listOf(library.looks.firstOrNull()) }
        val looks = (if (sent != null) listOf(sent) else planned).filterNotNull().distinct()
        return looks.size > 1 || looks.any { it.design.mode == Mode.DAY_NIGHT && !it.design.black }
    }

    /** An own look from scratch, beginning with [design]. */
    fun openNew(design: Design) {
        open(Draft(null, null, null, design))
        fresh = true
    }

    /** Keeps a ready-made look as it is and sends it. False if there is no room for it. */
    fun take(template: Template): Boolean {
        open(template, trial)
        val kept = save()
        val id = draft?.id
        close()
        if (!kept) return false
        // It may have been there before, somewhere behind the others.
        library.looks.firstOrNull { it.id == id }?.let {
            moveToFront(it)
            show(it)
        }
        page = Page.MINE
        send(id)
        return true
    }

    /** A look from somebody else. It is only kept when the user saves it. False if unsaved changes have no room. */
    fun openShared(look: SavedLook): Boolean {
        // What is in the mixer right now is not thrown away.
        if (changed && !save()) return false
        if (guide != null) closeGuide(Page.MINE)
        page = Page.MINE
        open(Draft(null, look.template, look.name, look.design))
        changed = true
        return true
    }

    fun openRandom() {
        open(Draft(null, null, null, shuffle(Design(), emptySet()).tried(trial)))
        changed = true
    }

    var hasOwnFont by mutableStateOf(OwnFont.exists(application))
        private set

    /** So many photos of the user are there. */
    var photoCount by mutableIntStateOf(OwnPhoto.count(application))
        private set
    val hasOwnPhoto: Boolean get() = photoCount > 0
    var ownPhotoFailed by mutableStateOf(false)

    /** Another number with every loaded font or photo, so that all drawings of them start over. */
    var ownFilesVersion by mutableIntStateOf(ownFiles())
        private set
    var ownFontFailed by mutableStateOf(false)

    private fun ownFiles() = 31 * OwnFont.version(getApplication()) + OwnPhoto.version(getApplication())

    /** Puts the photo behind [uri] on the dial and keeps it in [place]. */
    /** With [onDial] the look in the mixer shows it, otherwise only a field does. */
    fun loadOwnPhoto(uri: Uri, place: Int = 0, onDial: Boolean = true) = fromPhoto({ OwnPhoto.load(getApplication(), uri, place) }) {
        photoCount = OwnPhoto.count(getApplication())
        ownFilesVersion = ownFiles()
        // Looks whose photos take turns get the new one, too.
        if (library.looks.any { it.design.withPhotos(photoCount) != it.design }) change { all -> all.copy(looks = all.looks.map { it.copy(design = it.design.withPhotos(photoCount)) }) }
        if (onDial) draft?.let { draft ->
            edit(if (draft.design.surface == Surface.PHOTOS) draft.design.withPhotos(photoCount) else draft.design.copy(surface = Surface.PHOTO, photo = place))
        }
        // The first one is also the one for the field.
        if (place == 0) changeValues(library.fields.values)
    }

    /** Every look keeps the photo it shows. The ones with the removed photo take the first. */
    fun removeOwnPhoto(place: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { OwnPhoto.remove(getApplication(), place) }
            photoCount = OwnPhoto.count(getApplication())
            ownFilesVersion = ownFiles()
            fun moved(design: Design) = design.copy(photo = if (design.photo > place) design.photo - 1 else if (design.photo == place) 0 else design.photo).withPhotos(photoCount)
            change { all -> all.copy(looks = all.looks.map { it.copy(design = moved(it.design)) }) }
            draft?.let { edit(moved(it.design)) }
            // Earlier versions would point to the wrong photos.
            history.clear()
            changeValues(library.fields.values)
        }
    }

    /** Takes only the colours of the photo behind [uri]. */
    fun loadColors(uri: Uri) = fromPhoto({ Colors.ofPhoto(OwnPhoto.points(getApplication(), uri)) }) { palette ->
        draft?.let { draft ->
            val dark = Colors.contrast(palette.dial, "#ffffff") > Colors.contrast(palette.dial, "#000000")
            edit(draft.design.copy(colors = ColorSets.own(palette, dark), mode = if (draft.design.mode == Mode.DAY_NIGHT) Mode.DAY_NIGHT else if (dark) Mode.DARK else Mode.LIGHT, phoneColors = PhoneColors.OFF))
        }
    }

    private fun <T : Any> fromPhoto(read: () -> T, use: (T) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    read()
                } catch (e: Exception) {
                    Log.w(TAG, "Photo not loaded", e)
                    null
                }
            }
            ownPhotoFailed = result == null
            result?.let(use)
        }
    }

    /** The part "font", "inscription" or "infos" of the look in the mixer takes the new font. */
    fun loadOwnFont(uri: Uri, part: String = "font") {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                try {
                    OwnFont.load(getApplication(), uri)
                } catch (e: Exception) {
                    Log.w(TAG, "Font not loaded", e)
                    false
                }
            }
            ownFontFailed = !loaded
            if (!loaded) return@launch
            hasOwnFont = true
            ownFilesVersion = ownFiles()
            draft?.design?.let { design ->
                edit(
                    when (part) {
                        "inscription" -> design.copy(inscriptionFont = FaceFont.OWN)
                        "infos" -> design.copy(valuesFont = FaceFont.OWN)
                        else -> design.copy(font = FaceFont.OWN)
                    },
                )
            }
        }
    }

    fun rename(name: String) {
        draft = draft?.copy(name = name.trim().ifEmpty { null })
        changed = true
    }

    fun close() {
        draft = null
        mixingTrial = false
        changed = false
    }

    val isFull: Boolean get() = library.looks.size >= FaceSpec.MAX_LOOKS

    /** Keeps the draft. False if there is no room for another look. */
    fun save(): Boolean {
        val current = draft ?: return false
        if (current.id == null) {
            // A ready-made look that is already there as it is does not come in twice.
            val same = library.looks.firstOrNull { it.template == current.template && it.name == current.name && it.design == current.design }
            if (same != null) {
                draft = current.copy(id = same.id)
                return true
            }
            if (isFull) return false
        }
        val look = SavedLook(current.id ?: System.currentTimeMillis(), current.template, current.name, current.design)
        change { library ->
            library.copy(looks = if (current.id == null) listOf(look) + library.looks else library.looks.map { if (it.id == look.id) look else it })
        }
        draft = current.copy(id = look.id)
        show(look)
        return true
    }

    /** Puts a copy right after the original. */
    fun duplicate(look: SavedLook, name: String) {
        if (isFull) return
        change { library ->
            val copy = look.copy(id = System.currentTimeMillis(), name = name)
            library.copy(looks = library.looks.flatMap { if (it.id == look.id) listOf(it, copy) else listOf(it) })
        }
    }

    /** The look the page with the own looks shows large. */
    private var shownId by mutableStateOf<Long?>(null)
    val shown: SavedLook? get() = library.looks.firstOrNull { it.id == shownId } ?: library.looks.firstOrNull()

    fun show(look: SavedLook) {
        shownId = look.id
    }

    /** Puts the looks into the order of [ids]. The watch starts with the first one. */
    fun order(ids: List<Long>) {
        if (ids != library.looks.map { it.id }) change { library -> library.copy(looks = library.looks.sortedBy { ids.indexOf(it.id) }) }
    }

    fun remove(look: SavedLook) = change { it.copy(looks = it.looks - look) }

    /** The first look is the one the watch starts with. */
    fun moveToFront(look: SavedLook) = change { it.copy(looks = listOf(look) + (it.looks - look)) }

    /** Keeps the draft, puts it to the front and sends it, so that the watch shows it. False if there is no room for it. */
    fun sendDraft(): Boolean {
        if (!save()) return false
        val id = draft?.id
        close()
        library.looks.firstOrNull { it.id == id }?.let(::moveToFront)
        page = Page.MINE
        send(id)
        return true
    }

    // ---- fields ----

    /** Fills a field of the shown look alone. Before the first look it is the start for all. */
    fun setField(field: Field, source: FieldSource?) {
        val look = shown
        change { library ->
            if (look == null) library.copy(fields = library.fields.copy(sources = if (source == null) library.fields.sources - field else library.fields.sources + (field to source)))
            else library.copy(looks = library.looks.map { if (it.id == look.id) it.copy(design = it.design.withField(library.fields, field, source)) else it })
        }
    }

    /** From now on these are the usual fields, and every look has them. */
    fun fieldsForAll(sources: Map<Field, FieldSource>) = change { library ->
        library.copy(fields = library.fields.copy(sources = sources), looks = library.looks.map { it.copy(design = it.design.copy(ownFields = null, showFields = true)) })
    }

    /** All looks together have more different fields than the watch can hold. */
    val fieldsCrowded: Boolean by derivedStateOf { Fields.together(library.looks.map { it.design.fieldsOn(library.fields) }).size > Fields.MOST }

    // ---- watch ----

    /** Looks whether the watch app is there. Called whenever the app comes to the front. */
    fun checkWatch() {
        opened = Opened.NO
        today = LocalDate.now()
        // New colours and wishes from the watch are also sent while the app is closed.
        sentContents = device.sentContents
        pinned = device.nowLook
        viewModelScope.launch {
            findWatch()
            withContext(Dispatchers.Default) { ColorWatch.check(getApplication()) }
        }
    }

    /** The watches in reach by id and name, if there are several. */
    var watches by mutableStateOf(emptyList<Pair<String, String>>())
        private set

    /** The one of them that gets everything, by its id. */
    var watch by mutableStateOf<String?>(null)
        private set

    fun pickWatch(id: String) {
        if (sending) return
        device.watch = id
        if (id == watch) return
        watch = id
        device.pendingContents = null
        // What the other one has says nothing about this one.
        device.sentContents = null
        sentContents = null
        sendState = if (sending) sendState else SendState.IDLE
        viewModelScope.launch { findWatch() }
    }

    suspend fun findWatch() {
        watchApp = try {
            watches = link.watches().map { it.id to it.displayName }.takeIf { it.size > 1 }.orEmpty()
            val watch = link.watch(device.watch)
            watchOld = watch != null && watch.announced && !watch.current
            this.watch = watch?.node?.id
            when {
                watch == null -> WatchApp.NO_WATCH
                watch.announced -> WatchApp.READY
                else -> WatchApp.MISSING
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Watch not checked", e)
            WatchApp.NO_WATCH
        }
    }

    // ---- setup guide ----

    fun guideTo(step: GuideStep) {
        // What an earlier transfer said would skip the step.
        if (step == GuideStep.LOOK && !sending) sendState = SendState.IDLE
        opening?.cancel()
        opened = Opened.NO
        guide = step
    }

    fun closeGuide(next: Page) {
        device.guideSeen = true
        guide = null
        page = next
    }

    /** What the guide offers: the first own looks, and ready-made ones as long as there is room. */
    fun guideLooks(starters: List<Template>): List<SavedLook> {
        val looks = library.looks
        if (isFull) return looks.take(6)
        val new = starters.filter { starter -> looks.none { it.template == starter.id && it.name == null && it.design == starter.design } }
        // The negative numbers mark what is not saved yet.
        return (looks.take(2) + new.mapIndexed { index, template -> SavedLook(-1L - index, template.id, null, template.design) }).take(6)
    }

    /** Puts a look of [guideLooks] first, where the watch starts. */
    fun use(look: SavedLook): Long? {
        val known = library.looks.firstOrNull { it.id == look.id || (it.template == look.template && it.name == look.name && it.design == look.design) }
        if (known != null) moveToFront(known) else if (!isFull) moveToFront(look.copy(id = System.currentTimeMillis())) else return null
        return library.looks.first().id
    }

    val sending: Boolean get() = sendState == SendState.BUSY || sendState == SendState.WAITING

    /** Opens the watch app on the watch, or the Play Store there if [store]. */
    fun openOnWatch(store: Boolean) {
        opening?.cancel()
        opening = viewModelScope.launch {
            opened = try {
                val watch = link.watch(device.watch)
                if (watch == null) {
                    Opened.FAILED
                } else {
                    link.open(watch.node, store)
                    Opened.YES
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Nothing opened on the watch", e)
                Opened.FAILED
            }
        }
    }

    /** The look the watch shows whatever the plan says, by its id. */
    var pinned by mutableStateOf(device.nowLook)
        private set
    private var wanted: Long? = null

    /** Sends all looks. After a failure it is once more the look that was meant. */
    fun retry() = send(if (sendState in setOf(SendState.NO_WATCH, SendState.NO_ANSWER, SendState.FAILED)) wanted else null)

    /** Sends all looks. The watch shows the one with the id [show], or without it the first one or the one of the plan. */
    fun send(show: Long? = null) {
        if (library.looks.isEmpty()) return
        wanted = show
        // What is on its way does not hold the latest changes, so another round follows.
        if (sendState == SendState.BUSY) {
            sendAgain = true
            return
        }
        waiting?.cancel()
        sendAgain = false
        answer = null
        opened = Opened.NO
        sendState = SendState.BUSY
        viewModelScope.launch {
            sendState = try {
                val sent = transfer()
                answer ?: sent
            } catch (e: TimeoutCancellationException) {
                note("The watch does not answer")
                SendState.NO_ANSWER
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sending failed", e)
                note(e.toString())
                SendState.FAILED
            }
            if (sendAgain) {
                send(wanted)
            } else if (sendState == SendState.WAITING) {
                waiting = launch {
                    delay(45_000)
                    sendState = SendState.NO_ANSWER
                }
            }
        }
    }

    private suspend fun transfer(): SendState = try {
        val show = wanted
        note(FaceSender.send(getApplication(), reset = true) { library -> show?.takeIf { id -> library.looks.any { it.id == id } } })
        pinned = device.nowLook
        // Another one may have taken the place of a picked watch.
        watch = device.pendingWatch
        SendState.WAITING
    } catch (_: FaceSender.NoWatch) {
        note("No watch in reach. It has to be paired with this phone, and Bluetooth has to be on.")
        SendState.NO_WATCH
    }

    private fun note(line: String) {
        Log.i(TAG, line)
        log += line
    }

    private companion object {
        const val TAG = "WatchMixer"
    }
}
