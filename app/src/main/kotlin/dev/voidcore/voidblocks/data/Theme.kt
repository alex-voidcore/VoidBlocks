package dev.voidcore.voidblocks.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/** Everything that can be recolored. [key] is used in saved themes, so never rename one. */
enum class Slot(val key: String, val label: String, val group: Group) {
    BLOCK_1("b1", "Red block", Group.BLOCKS),
    BLOCK_2("b2", "Orange block", Group.BLOCKS),
    BLOCK_3("b3", "Yellow block", Group.BLOCKS),
    BLOCK_4("b4", "Green block", Group.BLOCKS),
    BLOCK_5("b5", "Light blue block", Group.BLOCKS),
    BLOCK_6("b6", "Blue block", Group.BLOCKS),
    BLOCK_7("b7", "Purple block", Group.BLOCKS),
    OUTLINE("outline", "Block outline", Group.BLOCKS),

    BACKGROUND_TOP("bg1", "Background, top", Group.BOARD),
    BACKGROUND_BOTTOM("bg2", "Background, bottom", Group.BOARD),
    BOARD("board", "Grid background", Group.BOARD),
    GRID("grid", "Grid lines", Group.BOARD),

    TEXT("text", "Text", Group.TEXT),
    SCORE("score", "Score", Group.TEXT),
    COMBO("combo", "Combo effects", Group.TEXT),

    BUTTON("button", "Buttons", Group.MENUS),
    BUTTON_TEXT("buttonText", "Button text", Group.MENUS),
    PANEL("panel", "Menu background", Group.MENUS),
    ;

    enum class Group(val label: String) { BLOCKS("Blocks"), BOARD("Background and grid"), TEXT("Text"), MENUS("Buttons and menus") }
}

/** Block shape sliders. Values are fractions of a cell, so they look the same on any screen. */
enum class Dial(val key: String, val label: String, val max: Float) {
    CORNERS("corners", "Corner roundness", 0.5f),
    SPACING("spacing", "Block spacing", 0.2f),
    BEVEL("bevel", "3D edge", 0.28f),
    OUTLINE("outlineWidth", "Outline thickness", 0.14f),
    GRID("gridWidth", "Grid line thickness", 0.12f),
}

data class GameTheme(
    val name: String,
    /** The built-in theme this one started from: what the per-color reset goes back to. */
    val base: String,
    val colors: Map<Slot, Color>,
    val dials: Map<Dial, Float>,
) {
    operator fun get(slot: Slot): Color = colors.getValue(slot)
    operator fun get(dial: Dial): Float = dials.getValue(dial)
    fun block(color: Int): Color = this[Slot.entries[color - 1]]

    fun with(slot: Slot, color: Color) = copy(colors = colors + (slot to color))
    fun with(dial: Dial, value: Float) = copy(dials = dials + (dial to value))

    val original: GameTheme get() = Presets.all.firstOrNull { it.name == base } ?: Presets.classic
    fun looksLike(other: GameTheme) = colors == other.colors && dials == other.dials

    /** A single line of text that can be saved, copied and shared. */
    fun encode(): String = buildList {
        add(PREFIX)
        add("name=" + name.filterNot { it in ";=\n\r" })
        add("base=$base")
        Slot.entries.forEach { add("${it.key}=${hex(this@GameTheme[it])}") }
        Dial.entries.forEach { add("${it.key}=${this@GameTheme[it]}") }
    }.joinToString(";")

    companion object {
        private const val PREFIX = "voidblocks1"
        const val NAME_LIMIT = 24

        /** Returns null if [text] isn't a theme. Missing or odd values fall back to the base theme. */
        fun decode(text: String): GameTheme? {
            val parts = text.trim().split(';')
            if (parts.first() != PREFIX) return null
            val values = parts.drop(1).mapNotNull { p ->
                p.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0].trim() to it[1].trim() }
            }.toMap()
            val base = Presets.all.firstOrNull { it.name == values["base"] } ?: Presets.classic
            return GameTheme(
                name = values["name"]?.take(NAME_LIMIT)?.ifBlank { null } ?: "Shared theme",
                base = base.name,
                colors = Slot.entries.associateWith { s -> values[s.key]?.let(::parseHex) ?: base[s] },
                dials = Dial.entries.associateWith { d ->
                    values[d.key]?.toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(0f, d.max) ?: base[d]
                },
            )
        }

        fun hex(color: Color): String = "%06X".format(color.toArgb() and 0xFFFFFF)

        fun parseHex(text: String): Color? {
            var h = text.trim().removePrefix("#")
            if (h.length == 3) h = h.map { "$it$it" }.joinToString("")
            if (h.length != 6 || h.any { it.digitToIntOrNull(16) == null }) return null
            return Color(0xFF000000 or h.toLong(16))
        }
    }
}

object Presets {
    private fun preset(
        name: String, blocks: List<Long>, outline: Long, bg1: Long, bg2: Long, board: Long, grid: Long,
        text: Long, score: Long, combo: Long, button: Long, buttonText: Long, panel: Long,
        corners: Float, spacing: Float, bevel: Float, outlineWidth: Float = 0f, gridWidth: Float = 0.03f,
    ): GameTheme {
        val all = blocks + listOf(outline, bg1, bg2, board, grid, text, score, combo, button, buttonText, panel)
        return GameTheme(
            name, name,
            Slot.entries.zip(all.map { Color(0xFF000000 or it) }).toMap(),
            Dial.entries.zip(listOf(corners, spacing, bevel, outlineWidth, gridWidth)).toMap(),
        )
    }

    val classic = preset(
        "Classic",
        listOf(0xE0403D, 0xF47C2C, 0xF6BE2E, 0x4DB748, 0x3FBDEB, 0x3C68E0, 0x9256D8),
        outline = 0x18224E, bg1 = 0x4C68BA, bg2 = 0x3C5199, board = 0x222E60, grid = 0x1A2450,
        text = 0xFFFFFF, score = 0xFFFFFF, combo = 0xFFC93C, button = 0x5F7DD4, buttonText = 0xFFFFFF, panel = 0x2E3F80,
        corners = 0.04f, spacing = 0.03f, bevel = 0.15f,
    )
    val dark = preset(
        "Dark",
        listOf(0xD9534F, 0xE0813F, 0xE0B341, 0x5BAA5E, 0x4BA9C8, 0x5478D6, 0x8D66C9),
        outline = 0x0E1014, bg1 = 0x1C1F26, bg2 = 0x14161B, board = 0x262A33, grid = 0x1A1D24,
        text = 0xE6E8EC, score = 0xFFFFFF, combo = 0xFFB84D, button = 0x3B4252, buttonText = 0xF2F4F8, panel = 0x232730,
        corners = 0.12f, spacing = 0.05f, bevel = 0.10f,
    )
    val amoled = preset(
        "AMOLED",
        listOf(0xFF3B3B, 0xFF8A1F, 0xFFD21F, 0x2BD94F, 0x1FC8FF, 0x3D6BFF, 0xA94DFF),
        outline = 0x000000, bg1 = 0x000000, bg2 = 0x000000, board = 0x000000, grid = 0x262626,
        text = 0xF0F0F0, score = 0xFFFFFF, combo = 0xFFD21F, button = 0x2A2A2A, buttonText = 0xFFFFFF, panel = 0x121212,
        corners = 0.16f, spacing = 0.07f, bevel = 0.0f,
    )
    val pastel = preset(
        "Pastel",
        listOf(0xF49AA2, 0xF9BC8F, 0xF7DE8B, 0xA5D9A7, 0x9ADCEB, 0xA3B8F2, 0xCBAAF0),
        outline = 0xFFFFFF, bg1 = 0xFBEFF6, bg2 = 0xE9ECFB, board = 0xFFFFFF, grid = 0xE7E3F2,
        text = 0x5B5475, score = 0x4B4468, combo = 0xD9578F, button = 0x8E7CC3, buttonText = 0xFFFFFF, panel = 0xFFFFFF,
        corners = 0.28f, spacing = 0.06f, bevel = 0.06f,
    )
    val neon = preset(
        "Neon",
        listOf(0xFF2D6F, 0xFF7A1A, 0xF5F21B, 0x2BFF88, 0x18F0FF, 0x3F6CFF, 0xC63DFF),
        outline = 0xFFFFFF, bg1 = 0x180833, bg2 = 0x07021A, board = 0x0C0524, grid = 0x33186B,
        text = 0xE9DDFF, score = 0x18F0FF, combo = 0xFF3DDB, button = 0x6A2BE0, buttonText = 0xFFFFFF, panel = 0x1B0B3D,
        corners = 0.20f, spacing = 0.07f, bevel = 0.08f, outlineWidth = 0.03f,
    )

    val all = listOf(classic, dark, amoled, pastel, neon)
}
