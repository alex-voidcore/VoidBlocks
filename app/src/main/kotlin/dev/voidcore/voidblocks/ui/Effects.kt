package dev.voidcore.voidblocks.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import dev.voidcore.voidblocks.engine.CELLS
import dev.voidcore.voidblocks.engine.Move
import dev.voidcore.voidblocks.engine.SIZE
import dev.voidcore.voidblocks.engine.Undone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** A short-lived visual. Positions are in cells from the board's corner. */
sealed class Effect(val millis: Int) {
    internal var start = -1L

    /** 0 at the start, 1 at the end. */
    fun progress(now: Long): Float =
        if (start < 0) 0f else ((now - start) / 1e6f / millis).coerceIn(0f, 1f)
}

/** The placed piece gives a small bounce. */
class Bounce(val mask: Long, val color: Int) : Effect(170)

class ClearedCell(val index: Int, val color: Int, val delay: Float)

/** Cleared cells flash and shrink, rippling out from the placed piece. */
class Clear(val cells: List<ClearedCell>, millis: Int) : Effect(millis) {
    companion object { const val CELL_MILLIS = 300f }
}

class Particle(val from: Offset, val speed: Offset, val size: Float, val spin: Float, val color: Int)
class Burst(val particles: List<Particle>) : Effect(750)

class Praise(val title: String, val detail: String?, val at: Offset, val moving: Boolean) : Effect(1150)

/** Undo: the piece flies back to its tray slot and any cleared cells pop back in. */
class Rewind(val move: Undone) : Effect(300) {
    /** Cells growing back, each with its delay as a fraction of the effect. */
    val delays: Map<Int, Float> = run {
        val middle = Offset(move.col + move.held.piece.cols / 2f, move.row + move.held.piece.rows / 2f)
        val placed = move.held.piece.at(move.row, move.col)
        (0 until CELLS).filter { (move.clearedMask and placed.inv()) ushr it and 1L != 0L }.associateWith {
            hypot(it % SIZE + 0.5f - middle.x, it / SIZE + 0.5f - middle.y) * 0.05f
        }
    }
}

/** New pieces grow into the tray. */
class Dealt : Effect(260)

class Shake(val strength: Float) : Effect(330)

class Effects {
    private val list = mutableStateListOf<Effect>()

    /** Read while drawing, so only the drawing repeats each frame, not the layout. */
    var now by mutableLongStateOf(0L)
        private set

    val running: Boolean get() = list.isNotEmpty()
    val all: List<Effect> get() = list
    inline fun <reified T : Effect> last(): T? = all.lastOrNull { it is T } as T?

    fun frame(time: Long) {
        list.forEach { if (it.start < 0) it.start = time }
        list.removeAll { it.progress(time) >= 1f }
        now = time
    }

    fun clear() = list.clear()

    fun rewind(move: Undone?, animate: Boolean) {
        list.clear()
        if (animate && move != null) list += Rewind(move)
    }

    fun play(move: Move, animate: Boolean, intensity: Float, shake: Boolean) {
        list.removeAll { it !is Burst }
        if (move.linesCleared > 0) list += praise(move, animate)
        if (animate) {
            if (move.linesCleared > 0) {
                list += clear(move)
                list += burst(move, intensity)
            }
            val left = move.placedMask and move.clearedMask.inv()
            if (left != 0L) list += Bounce(left, move.color)
            if (move.dealtNewTray) list += Dealt()
        }
        if (shake && move.linesCleared > 0) {
            list += Shake((0.05f + 0.035f * move.linesCleared + 0.01f * move.after.combo).coerceAtMost(0.28f) * intensity)
        }
    }

    private fun cells(mask: Long) = (0 until CELLS).filter { mask ushr it and 1L != 0L }
    private fun center(index: Int) = Offset(index % SIZE + 0.5f, index / SIZE + 0.5f)
    private fun center(mask: Long): Offset =
        cells(mask).map(::center).let { all -> all.fold(Offset.Zero, Offset::plus) / all.size.toFloat() }

    private fun clear(move: Move): Clear {
        val origin = center(move.placedMask)
        val cells = cells(move.clearedMask).map {
            val d = center(it) - origin
            ClearedCell(it, move.colorAt(it), hypot(d.x, d.y) * 22f)
        }
        return Clear(cells, (cells.maxOf { it.delay } + Clear.CELL_MILLIS).toInt())
    }

    private fun burst(move: Move, intensity: Float): Burst {
        val each = (1 + 4 * intensity).toInt()
        return Burst(cells(move.clearedMask).flatMap { cell ->
            List(each) {
                val angle = Random.nextFloat() * 2 * PI.toFloat()
                val speed = (1f + Random.nextFloat() * 3.2f) * (0.5f + intensity / 2)
                Particle(
                    center(cell), Offset(cos(angle) * speed, sin(angle) * speed - 1.5f),
                    0.08f + Random.nextFloat() * 0.13f, Random.nextFloat() * 540 - 270, move.colorAt(cell),
                )
            }
        })
    }

    private fun praise(move: Move, animate: Boolean): Praise {
        val combo = move.after.combo
        val word = when (move.linesCleared) {
            1 -> "Nice!"
            2 -> "Great!"
            3 -> "Excellent!"
            4 -> "Amazing!"
            else -> "Legendary!"
        }
        val points = "+${move.clearPoints}"
        val (title, detail) = when {
            move.boardCleared -> "Board clear!" to points
            combo >= 2 -> "Combo x$combo" to if (move.linesCleared > 1) "$word $points" else points
            move.linesCleared > 1 -> word to points
            else -> points to null
        }
        return Praise(title, detail, center(move.placedMask), animate)
    }
}
