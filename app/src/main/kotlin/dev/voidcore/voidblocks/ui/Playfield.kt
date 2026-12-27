package dev.voidcore.voidblocks.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.voidcore.voidblocks.GameViewModel
import dev.voidcore.voidblocks.data.Dial
import dev.voidcore.voidblocks.data.GameTheme
import dev.voidcore.voidblocks.data.Slot
import dev.voidcore.voidblocks.engine.Bits
import dev.voidcore.voidblocks.engine.CELLS
import dev.voidcore.voidblocks.engine.Piece
import dev.voidcore.voidblocks.engine.SIZE
import dev.voidcore.voidblocks.engine.TrayPiece
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Where everything sits, in pixels. The tray goes below the board, or beside it on wide screens. */
class PlayGeometry(private val width: Float, private val height: Float) {
    private val wide = width > height * 1.1f
    private val side = if (wide) min(height, width * 0.62f) else min(width, height * 0.72f)
    private val pad = side * 0.018f
    val cell = floor((side - 2 * pad) / SIZE)
    val boardSize = cell * SIZE + 2 * pad
    val frame = Rect(
        if (wide) Offset((width * 0.64f - boardSize) / 2, (height - boardSize) / 2)
        else Offset((width - boardSize) / 2, 0f),
        Size(boardSize, boardSize),
    )
    val origin = frame.topLeft + Offset(pad, pad)
    val slots: List<Rect> = List(3) { i ->
        if (wide) Rect(Offset(width * 0.64f, i * height / 3), Size(width * 0.36f, height / 3))
        else {
            val top = boardSize + height * 0.015f
            val trayWidth = min(width, boardSize * 1.15f)
            Rect(Offset((width - trayWidth) / 2 + i * trayWidth / 3, top), Size(trayWidth / 3, height - top))
        }
    }
    val trayCell = min(min(slots[0].width, slots[0].height) / 5.3f, cell * 0.62f)

    fun corner(index: Int) = origin + Offset(index % SIZE * cell, index / SIZE * cell)

    fun home(slot: Int, piece: Piece): Offset =
        slots[slot].center - Offset(piece.cols * trayCell / 2, piece.rows * trayCell / 2)

    /**
     * Keeps a held piece on the playfield. Without this a fast drag could overshoot the edge and
     * you'd have to drag all that way back before the piece moved again.
     */
    fun keepInside(at: Offset, piece: Piece, raise: Float): Offset {
        val w = piece.cols * cell
        val h = piece.rows * cell
        return Offset(
            at.x.coerceIn((w - cell) / 2, maxOf((w - cell) / 2, width - (w - cell) / 2)),
            at.y.coerceIn(raise + h - cell, maxOf(raise + h - cell, height + raise)),
        )
    }

    /** The closest spot the piece fits, if it's being held near enough to one. */
    fun snap(board: Long, piece: Piece, at: Offset): IntOffset? {
        val col = (at.x - origin.x) / cell
        val row = (at.y - origin.y) / cell
        var best: IntOffset? = null
        var distance = 0.85f
        for (r in row.roundToInt() - 1..row.roundToInt() + 1) for (c in col.roundToInt() - 1..col.roundToInt() + 1) {
            val d = hypot(r - row, c - col)
            if (d < distance && Bits.fits(board, piece, r, c)) {
                best = IntOffset(c, r)
                distance = d
            }
        }
        return best
    }
}

private class Drag(val slot: Int, val held: TrayPiece, start: Offset) {
    /** The point the piece hangs above. Runs ahead of the real finger when drag speed is over 1x. */
    var point by mutableStateOf(start)
    var target by mutableStateOf<IntOffset?>(null)

    /** 0 in the tray, 1 held above the finger. */
    val lift = Animatable(0f)
}

@Composable
fun Playfield(game: GameViewModel, effects: Effects, modifier: Modifier = Modifier) {
    val theme = game.theme
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer()
    val raise = with(LocalDensity.current) { 64.dp.toPx() }
    var drag by remember { mutableStateOf<Drag?>(null) }

    LaunchedEffect(effects.running) {
        while (effects.running) withFrameNanos(effects::frame)
    }
    // Undo or a new game while something is moving: drop it and show the board as it is.
    LaunchedEffect(game.state) {
        if (drag?.let { game.state.tray[it.slot] !== it.held } == true) drag = null
    }

    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val geo = remember(width, height) { PlayGeometry(width, height) }
        val blocks = remember(theme, geo) { BlockImages(theme, geo.cell) }
        val smallBlocks = remember(theme, geo) { BlockImages(theme, geo.trayCell) }

        fun heldAt(d: Drag) = d.point - Offset(
            d.held.piece.cols * geo.cell / 2, raise + d.held.piece.rows * geo.cell,
        )

        val pointer = Modifier.pointerInput(geo) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val slot = geo.slots.indexOfFirst { it.contains(down.position) }
                val held = game.state.tray.getOrNull(slot) ?: return@awaitEachGesture
                down.consume()
                val d = Drag(slot, held, geo.keepInside(down.position, held.piece, raise))
                val speed = game.settings.dragSpeed
                drag = d
                game.feedback.picked()
                scope.launch { d.lift.animateTo(1f, tween(if (game.settings.animations) 60 else 0)) }

                var dropped = false
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    d.point = geo.keepInside(d.point + change.positionChange() * speed, held.piece, raise)
                    d.target = geo.snap(game.state.board, held.piece, heldAt(d))
                    change.consume()
                    if (!change.pressed) {
                        dropped = true
                        break
                    }
                }

                val target = d.target
                // The same piece must still be in the slot: undo can change the tray mid-drag.
                val move = if (dropped && target != null && game.state.tray[slot] === held) {
                    game.place(slot, target.y, target.x)
                } else null
                d.target = null
                if (move != null) {
                    if (drag === d) drag = null
                    val s = game.settings
                    effects.play(move, s.animations, s.intensity, s.shake)
                } else {
                    scope.launch {
                        d.lift.animateTo(0f, tween(if (game.settings.animations) 160 else 0))
                        if (drag === d) drag = null
                    }
                }
            }
        }

        Canvas(
            Modifier
                .fillMaxSize()
                .testTag("playfield")
                .semantics { contentDescription = "Game board. Drag pieces from the tray onto the grid." }
                .then(pointer)
        ) {
            val state = game.state
            val now = effects.now
            val shake = effects.last<Shake>()?.let {
                val t = it.progress(now)
                val size = it.strength * geo.cell * (1 - t) * (1 - t)
                Offset(sin(t * 38f) * size, sin(t * 47f + 1f) * size)
            } ?: Offset.Zero

            translate(shake.x, shake.y) {
                drawBoard(geo, theme)

                val d = drag
                val target = d?.target
                val ghost = if (d != null && target != null) d.held.piece.at(target.y, target.x) else 0L
                val willClear = if (ghost != 0L) Bits.fullLines(state.board or ghost) else 0L
                val bounce = effects.last<Bounce>()
                val rewind = effects.last<Rewind>()

                for (i in 0 until CELLS) {
                    val bit = 1L shl i
                    val color = state.cells[i].toInt()
                    val at = geo.corner(i)
                    when {
                        ghost and bit != 0L -> block(blocks, d!!.held.color, at, geo.cell, if (willClear and bit != 0L) 0.85f else 0.45f)
                        color == 0 -> Unit
                        rewind != null && i in rewind.delays -> {
                            val t = ((rewind.progress(now) - rewind.delays.getValue(i)) / 0.6f).coerceIn(0f, 1f)
                            block(blocks, color, at, geo.cell, scale = t + 0.25f * sin(t * Math.PI.toFloat()))
                        }
                        // Lines about to clear light up in the color of the piece you're holding.
                        willClear and bit != 0L -> block(blocks, d!!.held.color, at, geo.cell)
                        bounce != null && bounce.mask and bit != 0L -> {
                            val t = bounce.progress(now)
                            block(blocks, color, at, geo.cell, scale = 1f + 0.12f * sin(t * Math.PI.toFloat()))
                        }
                        else -> block(blocks, color, at, geo.cell)
                    }
                }

                for (effect in effects.all) when (effect) {
                    is Clear -> drawClear(effect, now, geo, blocks)
                    is Burst -> drawBurst(effect, now, geo, theme)
                    else -> Unit
                }
            }

            val flying = effects.last<Rewind>()
            val dealt = effects.last<Dealt>()?.progress(now) ?: 1f
            for (slot in state.tray.indices) {
                val held = state.tray[slot] ?: continue
                if (drag?.slot == slot || flying?.move?.slot == slot) continue
                val grow = 1 - (1 - dealt) * (1 - dealt)
                val fits = Bits.fitsAnywhere(state.board, held.piece)
                scale(grow, geo.slots[slot].center) {
                    piece(smallBlocks, held, geo.home(slot, held.piece), geo.trayCell, if (fits) 1f else 0.35f)
                }
            }

            if (flying != null && drag?.slot != flying.move.slot) {
                val t = flying.progress(now).let { it * it * (3 - 2 * it) }
                val from = geo.corner(flying.move.row * SIZE + flying.move.col)
                val at = lerp(from, geo.home(flying.move.slot, flying.move.held.piece), t)
                piece(blocks, flying.move.held, at, geo.cell + (geo.trayCell - geo.cell) * t)
            }

            drag?.let { d ->
                val lift = d.lift.value
                val at = lerp(geo.home(d.slot, d.held.piece), heldAt(d), lift)
                piece(blocks, d.held, at, geo.trayCell + (geo.cell - geo.trayCell) * lift)
            }

            effects.last<Praise>()?.let { drawPraise(it, now, geo, theme, measurer) }
        }
    }
}

fun DrawScope.drawBoard(geo: PlayGeometry, theme: GameTheme) {
    drawRoundRect(theme[Slot.BOARD], geo.frame.topLeft, geo.frame.size, CornerRadius(geo.cell * 0.18f))
    drawGrid(geo.origin, geo.cell, SIZE, SIZE, theme)
}

fun DrawScope.drawGrid(origin: Offset, cell: Float, rows: Int, cols: Int, theme: GameTheme) {
    val line = theme[Dial.GRID] * cell
    if (line < 0.3f) return
    for (i in 0..cols) {
        val x = origin.x + i * cell
        drawLine(theme[Slot.GRID], Offset(x, origin.y), Offset(x, origin.y + rows * cell), line)
    }
    for (i in 0..rows) {
        val y = origin.y + i * cell
        drawLine(theme[Slot.GRID], Offset(origin.x, y), Offset(origin.x + cols * cell, y), line)
    }
}

private fun DrawScope.block(
    images: BlockImages, color: Int, at: Offset, size: Float, alpha: Float = 1f, scale: Float = 1f,
) {
    if (scale <= 0f || alpha <= 0f) return
    val shift = size * (1 - scale) / 2
    val px = (size * scale).roundToInt().coerceAtLeast(1)
    drawImage(
        images[color],
        dstOffset = IntOffset((at.x + shift).roundToInt(), (at.y + shift).roundToInt()),
        dstSize = IntSize(px, px),
        alpha = alpha,
    )
}

private fun DrawScope.piece(images: BlockImages, held: TrayPiece, at: Offset, cell: Float, alpha: Float = 1f) {
    val piece = held.piece
    for (r in 0 until piece.rows) for (c in 0 until piece.cols) {
        if (piece.has(r, c)) block(images, held.color, at + Offset(c * cell, r * cell), cell, alpha)
    }
}

private fun DrawScope.drawClear(clear: Clear, now: Long, geo: PlayGeometry, blocks: BlockImages) {
    val elapsed = clear.progress(now) * clear.millis
    for (cell in clear.cells) {
        val t = ((elapsed - cell.delay) / Clear.CELL_MILLIS).coerceIn(0f, 1f)
        if (t >= 1f) continue
        val at = geo.corner(cell.index)
        val scale = if (t < 0.25f) 1f + t * 0.5f else 1.125f * (1 - (t - 0.25f) / 0.75f)
        block(blocks, cell.color, at, geo.cell, scale = scale)
        val flash = (1 - t * 2.2f).coerceAtLeast(0f) * 0.65f
        if (t > 0f && flash > 0f) {
            val size = geo.cell * scale
            drawRoundRect(
                Color.White, at + Offset((geo.cell - size) / 2, (geo.cell - size) / 2), Size(size, size),
                CornerRadius(size * 0.1f), alpha = flash,
            )
        }
    }
}

private fun DrawScope.drawBurst(burst: Burst, now: Long, geo: PlayGeometry, theme: GameTheme) {
    val t = burst.progress(now)
    val seconds = t * burst.millis / 1000f
    for (p in burst.particles) {
        val at = geo.origin + (p.from + p.speed * seconds + Offset(0f, 6.5f * seconds * seconds)) * geo.cell
        val size = p.size * geo.cell * (1 - t * 0.6f)
        rotate(p.spin * t, at) {
            drawRoundRect(
                theme.block(p.color), at - Offset(size / 2, size / 2), Size(size, size),
                CornerRadius(size * 0.2f), alpha = 1 - t * t,
            )
        }
    }
}

private fun DrawScope.drawPraise(praise: Praise, now: Long, geo: PlayGeometry, theme: GameTheme, measurer: TextMeasurer) {
    val t = praise.progress(now)
    val color = theme[Slot.COMBO]
    val shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, geo.cell * 0.05f), geo.cell * 0.16f)
    fun style(cells: Float) = TextStyle(
        color = color, fontFamily = Fredoka, fontWeight = FontWeight(700),
        fontSize = (geo.cell * cells).toSp(), shadow = shadow,
    )
    val title = measurer.measure(praise.title, style(if (praise.detail == null) 0.95f else 1.15f), softWrap = false)
    val detail = praise.detail?.let { measurer.measure(it, style(0.72f), softWrap = false) }
    val width = maxOf(title.size.width, detail?.size?.width ?: 0)
    val height = title.size.height + (detail?.size?.height ?: 0)

    val frame = geo.frame
    val wanted = geo.origin + praise.at * geo.cell
    val x = wanted.x.coerceIn(frame.left + width / 2f, maxOf(frame.left + width / 2f, frame.right - width / 2f))
    val rise = if (praise.moving) t * geo.cell * 0.7f else 0f
    val y = wanted.y.coerceIn(frame.top + height / 2f + geo.cell * 0.7f, frame.bottom - height / 2f) - rise

    val alpha = ((1 - t) / 0.3f).coerceIn(0f, 1f)
    val pop = if (!praise.moving) 1f else (t / 0.13f).coerceAtMost(1f).let { p -> 0.5f + p * 0.5f + 0.22f * sin(p * Math.PI.toFloat()) }
    scale(pop, Offset(x, y)) {
        drawText(title, topLeft = Offset(x - title.size.width / 2f, y - height / 2f), alpha = alpha)
        if (detail != null) {
            drawText(detail, topLeft = Offset(x - detail.size.width / 2f, y - height / 2f + title.size.height), alpha = alpha)
        }
    }
}
