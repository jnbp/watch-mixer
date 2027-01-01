package io.github.jnbp.watchmixer.data

import android.content.Context
import androidx.core.content.edit
import io.github.jnbp.watchmixer.face.Change
import io.github.jnbp.watchmixer.face.ColorSet
import io.github.jnbp.watchmixer.face.ColorSets
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.Field
import io.github.jnbp.watchmixer.face.FieldSource
import io.github.jnbp.watchmixer.face.FieldValues
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.Info
import io.github.jnbp.watchmixer.face.Palette
import org.json.JSONArray
import org.json.JSONObject

/** A look the user keeps. [template] names the ready-made look it still equals or came from. */
data class SavedLook(val id: Long, val template: String?, val name: String?, val design: Design)

/**
 * Which look "Automatic" shows when, by the ids of the looks. [weather] and [lowBattery] come before
 * the hours and also work without them; 0 turns them off.
 */
data class TimePlan(
    val on: Boolean = false, val work: Long = 0, val weekend: Long = 0, val otherwise: Long = 0, val from: Int = 8, val to: Int = 18,
    val weather: Long = 0, val lowBattery: Long = 0,
)

/** Everything the app remembers. The order of [looks] is the order on the watch. */
data class Library(
    val looks: List<SavedLook> = emptyList(),
    val fields: Fields = Fields(mapOf(Field.LEFT to FieldSource.STEPS, Field.RIGHT to FieldSource.PHONE_BATTERY)),
    val plan: TimePlan = TimePlan(),
    /** Colours the user has mixed and kept, to use them in any look. */
    val colors: List<ColorSet> = emptyList(),
    /** How one look gives way to the next on the watch. */
    val change: Change = Change.IRIS,
    /** Plays it at every look at the watch, and not only after a change. */
    val changeAlways: Boolean = false,
)

/** Keeps the [Library] as JSON in the preferences, which Android includes in its backup. */
class LibraryStore(context: Context) {
    private val preferences = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    fun load(): Library = try {
        preferences.getString("library", null)?.let { LibraryJson.read(it) } ?: Library()
    } catch (e: Exception) {
        // Unreadable data is set aside, not overwritten.
        preferences.edit { putString("unreadable", preferences.getString("library", null)) }
        Library()
    }

    fun save(library: Library) = preferences.edit { putString("library", LibraryJson.write(library)) }
}

object LibraryJson {
    fun write(library: Library): String = JSONObject()
        .put("version", 1)
        .put("looks", JSONArray().apply { library.looks.forEach { put(look(it)) } })
        .put(
            "fields",
            JSONObject().put("size", library.fields.size).put("gap", library.fields.gap).put("resting", library.fields.resting).put(
                "sources", sources(library.fields.sources),
            ).put(
                "values",
                with(library.fields.values) {
                    JSONObject().put("text", text).putOpt("countdown", countdown).put("zone", zone).put("date", date.name).put("goal", goal)
                },
            ),
        )
        .put(
            "plan",
            with(library.plan) {
                JSONObject().put("on", on).put("work", work).put("weekend", weekend).put("otherwise", otherwise).put("from", from).put("to", to)
                    .put("weather", weather).put("lowBattery", lowBattery)
            },
        )
        .put("colors", JSONArray().apply { library.colors.forEach { put(colors(it)) } })
        .put("change", library.change.name).put("changeAlways", library.changeAlways)
        .toString()

    fun read(text: String): Library {
        val json = JSONObject(text)
        val looks = json.getJSONArray("looks")
        val fields = json.getJSONObject("fields")
        val sources = fields.getJSONObject("sources")
        val plan = json.getJSONObject("plan")
        return Library(
            looks = List(looks.length()) { look(looks.getJSONObject(it)) },
            fields = Fields(
                sources = sources(sources),
                size = fields.getInt("size").coerceIn(Fields.SIZES),
                gap = fields.getInt("gap").coerceIn(Fields.GAPS),
                resting = fields.optBoolean("resting"),
                values = fields.optJSONObject("values")?.let(::values) ?: FieldValues(),
            ),
            plan = TimePlan(
                plan.getBoolean("on"), plan.getLong("work"), plan.getLong("weekend"), plan.getLong("otherwise"), plan.getInt("from"), plan.getInt("to"),
                plan.optLong("weather"), plan.optLong("lowBattery"),
            ),
            colors = json.optJSONArray("colors")?.let { list -> List(list.length()) { colors(list.getJSONObject(it)) } }.orEmpty(),
            change = json.choice("change", Change.IRIS),
            changeAlways = json.optBoolean("changeAlways"),
        )
    }

    private fun values(json: JSONObject): FieldValues {
        val standard = FieldValues()
        return FieldValues(
            text = json.optString("text").take(FieldValues.MAX_TEXT),
            countdown = if (json.has("countdown")) json.getLong("countdown") else null,
            zone = json.optString("zone", standard.zone),
            date = json.choice("date", standard.date),
            goal = json.optInt("goal", standard.goal).coerceIn(FieldValues.GOALS),
        )
    }

    fun writeLook(look: SavedLook): String = look(look).toString()
    fun readLook(text: String): SavedLook = look(JSONObject(text))

    private fun sources(sources: Map<Field, FieldSource>) = JSONObject().apply { sources.toSortedMap().forEach { (field, source) -> put(field.name, source.name) } }

    private fun sources(json: JSONObject): Map<Field, FieldSource> =
        Field.entries.mapNotNull { field -> FieldSource.entries.firstOrNull { it.name == json.optString(field.name) }?.let { field to it } }.toMap()

    private fun look(look: SavedLook) = JSONObject()
        .put("id", look.id).putOpt("template", look.template).putOpt("name", look.name).put("design", design(look.design))

    private fun look(json: JSONObject) = SavedLook(
        json.getLong("id"), json.optString("template").ifEmpty { null }, json.optString("name").ifEmpty { null }, design(json.getJSONObject("design")),
    )

    private fun design(design: Design) = with(design) {
        JSONObject()
            .put("display", display.name).put("numerals", numerals.name).put("font", font.name).put("markers", markers.name)
            .put("hands", hands.name).put("seconds", seconds.name).put("surface", surface.name).put("date", date.name)
            .put("rim", rim.name).put("extra", extra.name).put("bezel", bezel.name).put("inscription", inscription).put("inscriptionSize", inscriptionSize.name).putOpt("inscriptionFont", inscriptionFont?.name).putOpt("valuesFont", valuesFont?.name)
            .putOpt("fields", ownFields?.let(::sources)).put("numeralSize", numeralSize.name).put("handLength", handLength.name).put("handWidth", handWidth.name)
            .put("alwaysOn", alwaysOn.name).put("mode", mode.name)
            .put("colors", colors(colors))
            .put("phoneColors", phoneColors.name).put("black", black).put("glide", glide).put("depth", depth)
            .put("digitLook", digitLook.name).put("timePlace", timePlace.name).put("timeSize", timeSize.name).put("around", around.name).put("infoStyle", infoStyle.name).put("infos", JSONArray(infos.map { it.name })).put("showFields", showFields)
            .put("photo", photo).put("photos", photos)
    }

    /** Values this version does not know fall back to the standard, so a newer backup still opens. */
    private fun design(json: JSONObject): Design {
        val standard = Design()
        return Design(
            display = json.choice("display", standard.display),
            numerals = json.choice("numerals", standard.numerals),
            font = json.choice("font", standard.font),
            markers = json.choice("markers", standard.markers),
            hands = json.choice("hands", standard.hands),
            seconds = json.choice("seconds", standard.seconds),
            surface = json.choice("surface", standard.surface),
            date = json.choice("date", standard.date),
            rim = json.choice("rim", standard.rim),
            extra = json.choice("extra", standard.extra),
            bezel = json.choice("bezel", standard.bezel),
            inscription = Design.inscription(json.optString("inscription")),
            inscriptionSize = json.choice("inscriptionSize", standard.inscriptionSize),
            inscriptionFont = FaceFont.entries.firstOrNull { it.name == json.optString("inscriptionFont") },
            valuesFont = FaceFont.entries.firstOrNull { it.name == json.optString("valuesFont") },
            ownFields = json.optJSONObject("fields")?.let(::sources),
            numeralSize = json.choice("numeralSize", standard.numeralSize),
            handLength = json.choice("handLength", standard.handLength),
            handWidth = json.choice("handWidth", standard.handWidth),
            alwaysOn = json.choice("alwaysOn", standard.alwaysOn),
            mode = json.choice("mode", standard.mode),
            colors = colors(json.getJSONObject("colors")),
            phoneColors = json.choice("phoneColors", standard.phoneColors),
            black = json.optBoolean("black"),
            glide = json.optBoolean("glide"),
            depth = json.optBoolean("depth"),
            digitLook = json.choice("digitLook", standard.digitLook),
            timePlace = json.choice("timePlace", standard.timePlace),
            timeSize = json.choice("timeSize", standard.timeSize),
            around = json.choice("around", standard.around),
            infoStyle = json.choice("infoStyle", standard.infoStyle),
            infos = json.optJSONArray("infos")?.takeIf { it.length() == Design.INFOS.size }?.let { list -> List(list.length()) { index -> Info.entries.firstOrNull { it.name == list.optString(index) } ?: Info.NONE } } ?: standard.infos,
            showFields = json.optBoolean("showFields", true),
            photo = json.optInt("photo").coerceIn(0, Design.MAX_PHOTOS - 1),
            photos = json.optInt("photos", 1).coerceIn(1, Design.MAX_PHOTOS),
        )
    }

    private fun colors(colors: ColorSet) = JSONObject().put("id", colors.id).put("light", palette(colors.light)).put("dark", palette(colors.dark))

    private fun colors(json: JSONObject): ColorSet = ColorSets.byId(json.getString("id"))
        ?: ColorSet(json.getString("id"), palette(json.getJSONArray("light")), palette(json.getJSONArray("dark")))

    private fun palette(palette: Palette) = JSONArray().put(palette.dial).put(palette.ink).put(palette.accent).apply { palette.hands?.let { put(it) } }
    private fun palette(json: JSONArray) = Palette(json.getString(0), json.getString(1), json.getString(2), json.optString(3).ifEmpty { null })

    private inline fun <reified T : Enum<T>> JSONObject.choice(key: String, standard: T): T =
        enumValues<T>().firstOrNull { it.name == optString(key) } ?: standard
}
