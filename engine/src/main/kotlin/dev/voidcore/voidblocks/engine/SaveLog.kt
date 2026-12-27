package dev.voidcore.voidblocks.engine

import java.io.File

/**
 * Saves the full undo history. Each move appends one short line, so saving stays instant however
 * long the game gets, and a crash can cost at most the line being written.
 */
class SaveLog(private val file: File) {

    /** The saved history, oldest first. Empty if there is none. */
    fun load(): List<GameState> {
        if (!file.exists()) return emptyList()
        val history = ArrayList<GameState>()
        var needsRewrite = false
        for (line in file.readLines()) {
            if (line == UNDO) {
                if (history.size > 1) history.removeAt(history.lastIndex)
                needsRewrite = true
                continue
            }
            val state = GameState.decode(line)
            if (state == null) {
                needsRewrite = true
                break
            }
            history += state
        }
        if (needsRewrite && history.isNotEmpty()) write(history)
        return history
    }

    fun append(state: GameState) = file.appendText(state.encode() + "\n")

    fun undo() = file.appendText(UNDO + "\n")

    fun restart(state: GameState) = write(listOf(state))

    private fun write(history: List<GameState>) {
        val temp = File(file.path + ".tmp")
        temp.writeText(history.joinToString("") { it.encode() + "\n" })
        if (!temp.renameTo(file)) {
            temp.copyTo(file, overwrite = true)
            temp.delete()
        }
    }

    private companion object {
        const val UNDO = "U"
    }
}
