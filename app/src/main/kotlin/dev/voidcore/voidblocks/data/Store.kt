package dev.voidcore.voidblocks.data

import android.content.Context
import androidx.core.content.edit
import dev.voidcore.voidblocks.engine.GameState
import dev.voidcore.voidblocks.engine.PieceMix

data class Settings(
    val sounds: Boolean = true,
    val soundVolume: Float = 0.8f,
    val placeSounds: Boolean = true,
    val clearSounds: Boolean = true,
    val comboSounds: Boolean = true,
    val undoSounds: Boolean = true,
    val music: Boolean = false,
    val musicVolume: Float = 0.5f,
    val vibration: Boolean = false,
    val shake: Boolean = true,
    val animations: Boolean = true,
    val intensity: Float = 1f,
    val mix: PieceMix = PieceMix.CLASSIC,
    /** How far a piece travels for each bit of finger movement. */
    val dragSpeed: Float = 1.6f,
)

val DRAG_SPEEDS = 1f..3f

/** Totals over games, on this device only. */
data class Stats(
    val games: Int = 0,
    val totalScore: Long = 0,
    val best: Int = 0,
    val maxCombo: Int = 0,
    val lines: Long = 0,
    val placed: Long = 0,
) {
    val average: Long get() = if (games == 0) 0 else totalScore / games

    /** Counts [game] in. A game with no moves yet isn't a game. */
    operator fun plus(game: GameState): Stats = if (game.placed == 0) this else Stats(
        games + 1, totalScore + game.score, maxOf(best, game.score),
        maxOf(maxCombo, game.maxCombo), lines + game.lines, placed + game.placed,
    )
}

/** Small on-device storage. The game itself lives in SaveLog. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("voidblocks", Context.MODE_PRIVATE)

    fun settings(): Settings {
        val d = Settings()
        return Settings(
            sounds = prefs.getBoolean("sounds", d.sounds),
            soundVolume = prefs.getFloat("soundVolume", d.soundVolume),
            placeSounds = prefs.getBoolean("placeSounds", d.placeSounds),
            clearSounds = prefs.getBoolean("clearSounds", d.clearSounds),
            comboSounds = prefs.getBoolean("comboSounds", d.comboSounds),
            undoSounds = prefs.getBoolean("undoSounds", d.undoSounds),
            music = prefs.getBoolean("music", d.music),
            musicVolume = prefs.getFloat("musicVolume", d.musicVolume),
            vibration = prefs.getBoolean("vibration", d.vibration),
            shake = prefs.getBoolean("shake", d.shake),
            animations = prefs.getBoolean("animations", d.animations),
            intensity = prefs.getFloat("intensity", d.intensity),
            mix = PieceMix.entries.firstOrNull { it.name == prefs.getString("mix", null) } ?: d.mix,
            dragSpeed = prefs.getFloat("dragSpeed", d.dragSpeed).coerceIn(DRAG_SPEEDS),
        )
    }

    fun save(s: Settings) = prefs.edit {
        putBoolean("sounds", s.sounds)
        putFloat("soundVolume", s.soundVolume)
        putBoolean("placeSounds", s.placeSounds)
        putBoolean("clearSounds", s.clearSounds)
        putBoolean("comboSounds", s.comboSounds)
        putBoolean("undoSounds", s.undoSounds)
        putBoolean("music", s.music)
        putFloat("musicVolume", s.musicVolume)
        putBoolean("vibration", s.vibration)
        putBoolean("shake", s.shake)
        putBoolean("animations", s.animations)
        putFloat("intensity", s.intensity)
        putString("mix", s.mix.name)
        putFloat("dragSpeed", s.dragSpeed)
    }

    fun theme(): GameTheme = prefs.getString("theme", null)?.let(GameTheme::decode) ?: Presets.classic
    fun save(theme: GameTheme) = prefs.edit { putString("theme", theme.encode()) }

    fun savedThemes(): List<GameTheme> =
        prefs.getString("savedThemes", null)?.lines()?.mapNotNull(GameTheme::decode).orEmpty()

    fun save(themes: List<GameTheme>) =
        prefs.edit { putString("savedThemes", themes.joinToString("\n") { it.encode() }) }

    fun stats() = Stats(
        prefs.getInt("games", 0), prefs.getLong("totalScore", 0), prefs.getInt("best", 0),
        prefs.getInt("maxCombo", 0), prefs.getLong("lines", 0), prefs.getLong("placed", 0),
    )

    fun save(s: Stats) = prefs.edit {
        putInt("games", s.games)
        putLong("totalScore", s.totalScore)
        putInt("best", s.best)
        putInt("maxCombo", s.maxCombo)
        putLong("lines", s.lines)
        putLong("placed", s.placed)
    }
}
