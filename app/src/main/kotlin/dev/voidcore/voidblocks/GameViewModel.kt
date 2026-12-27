package dev.voidcore.voidblocks

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import dev.voidcore.voidblocks.audio.Feedback
import dev.voidcore.voidblocks.data.GameTheme
import dev.voidcore.voidblocks.data.Presets
import dev.voidcore.voidblocks.data.Settings
import dev.voidcore.voidblocks.data.Stats
import dev.voidcore.voidblocks.data.Store
import dev.voidcore.voidblocks.engine.Game
import dev.voidcore.voidblocks.engine.GameState
import dev.voidcore.voidblocks.engine.Move
import dev.voidcore.voidblocks.engine.SaveLog
import dev.voidcore.voidblocks.engine.Undone
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors
import kotlin.random.Random

class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val log = SaveLog(File(app.filesDir, "game.log"))

    /** One thread, so saves always land in the order the moves were made. */
    private val disk = Executors.newSingleThreadExecutor()

    /** Every state since the game began. Undo has no limit. */
    private val history = ArrayList<GameState>()

    var settings by mutableStateOf(store.settings())
        private set
    var theme by mutableStateOf(store.theme())
        private set
    var savedThemes by mutableStateOf(store.savedThemes())
        private set
    private var finished by mutableStateOf(store.stats())

    val feedback = Feedback(app, settings)

    var state: GameState by mutableStateOf(restore())
        private set
    private var undosAvailable by mutableIntStateOf(history.size - 1)

    val canUndo: Boolean get() = undosAvailable > 0

    /** Includes the current game. Because it's worked out live, undo rolls it back too. */
    val stats: Stats get() = finished + state
    val previousBest: Int get() = finished.best

    private fun restore(): GameState {
        val saved = try {
            log.load()
        } catch (_: IOException) {
            emptyList()
        }
        if (saved.isEmpty()) {
            val fresh = Game.new(Random.nextLong(), settings.mix)
            history += fresh
            save { log.restart(fresh) }
        } else {
            history += saved
        }
        return history.last()
    }

    private fun save(write: () -> Unit) = disk.execute {
        try {
            write()
        } catch (_: IOException) {
            // Storage is full. Keep playing: only the autosave is affected.
        }
    }

    private fun show(next: GameState) {
        state = next
        undosAvailable = history.size - 1
    }

    fun place(slot: Int, row: Int, col: Int): Move? {
        val move = Game.place(state, slot, row, col, settings.mix) ?: return null
        history += move.after
        show(move.after)
        save { log.append(move.after) }
        feedback.moved(move)
        return move
    }

    /** Returns what was taken back, so the board can show it. */
    fun undo(): Undone? {
        if (history.size < 2) return null
        val after = history.removeAt(history.lastIndex)
        show(history.last())
        save { log.undo() }
        feedback.undone()
        return Game.retrace(history.last(), after)
    }

    fun newGame() {
        finished = stats
        store.save(finished)
        val fresh = Game.new(Random.nextLong(), settings.mix)
        history.clear()
        history += fresh
        show(fresh)
        save { log.restart(fresh) }
    }

    fun change(new: Settings) {
        settings = new
        store.save(new)
        feedback.settings = new
    }

    fun change(new: GameTheme) {
        theme = new
        store.save(new)
    }

    val themeIsSaved: Boolean get() = (Presets.all + savedThemes).any { it.looksLike(theme) }

    /** Saves the current look, replacing any saved theme with the same name. */
    fun saveThemeAs(name: String) {
        val named = theme.copy(name = name.trim().take(GameTheme.NAME_LIMIT).ifBlank { "My theme" })
        change(named)
        val at = savedThemes.indexOfFirst { it.name == named.name }
        savedThemes = if (at < 0) savedThemes + named else savedThemes.toMutableList().also { it[at] = named }
        store.save(savedThemes)
    }

    fun deleteTheme(theme: GameTheme) {
        savedThemes = savedThemes - theme
        store.save(savedThemes)
    }

    override fun onCleared() {
        feedback.release()
        disk.shutdown()
    }
}
