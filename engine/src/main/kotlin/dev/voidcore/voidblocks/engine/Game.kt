package dev.voidcore.voidblocks.engine

/** One moment of a game. Immutable, so undo is just going back to an earlier one. */
class GameState(
    /** Color 1..7 for each filled cell, 0 when empty. Never modified after creation. */
    val cells: ByteArray,
    val tray: List<TrayPiece?>,
    val score: Int = 0,
    val combo: Int = 0,
    val movesSinceClear: Int = 0,
    val lines: Int = 0,
    val maxCombo: Int = 0,
    val placed: Int = 0,
    val rng: Long,
) {
    val board: Long = run {
        var b = 0L
        for (i in 0 until CELLS) if (cells[i] != 0.toByte()) b = b or (1L shl i)
        b
    }

    fun canPlace(slot: Int): Boolean = tray[slot]?.let { Bits.fitsAnywhere(board, it.piece) } ?: false

    val isOver: Boolean get() = tray.indices.none { canPlace(it) }

    /** Placements left before the combo is lost. */
    val comboMovesLeft: Int get() = if (combo == 0) 0 else Game.COMBO_GRACE - movesSinceClear

    fun encode(): String = buildString {
        cells.forEach { append(it.toInt()) }
        append('|')
        append(tray.joinToString(",") { if (it == null) "-" else "${it.pieceId}:${it.color}" })
        for (n in listOf(score, combo, movesSinceClear, lines, maxCombo, placed)) append('|').append(n)
        append('|').append(rng).append(";")
    }

    companion object {
        /** Returns null for anything damaged, such as a line cut short by a crash. */
        fun decode(text: String): GameState? = try {
            require(text.endsWith(";"))
            val p = text.dropLast(1).split('|')
            require(p.size == 9 && p[0].length == CELLS)
            val cells = ByteArray(CELLS) { i -> (p[0][i] - '0').also { require(it in 0..Dealer.COLORS) }.toByte() }
            val tray = p[1].split(',').map { t ->
                if (t == "-") null else t.split(':').let { (id, color) ->
                    require(id.toInt() in Pieces.all.indices && color.toInt() in 1..Dealer.COLORS)
                    TrayPiece(id.toInt(), color.toInt())
                }
            }
            require(tray.size == Dealer.TRAY)
            GameState(
                cells, tray, p[2].toInt(), p[3].toInt(), p[4].toInt(),
                p[5].toInt(), p[6].toInt(), p[7].toInt(), p[8].toLong(),
            )
        } catch (_: RuntimeException) {
            null
        }
    }
}

/** What a placement did, for the UI to animate and make noise about. */
class Move(
    val before: GameState,
    val after: GameState,
    val color: Int,
    val placedMask: Long,
    val clearedMask: Long,
    val linesCleared: Int,
    val clearPoints: Int,
    val boardCleared: Boolean,
    val dealtNewTray: Boolean,
) {
    /** Color of a cell just before the lines were cleared. */
    fun colorAt(index: Int): Int =
        if (placedMask ushr index and 1L != 0L) color else before.cells[index].toInt()
}

/** The placement an undo takes back, and the cells it had cleared. */
class Undone(val slot: Int, val held: TrayPiece, val row: Int, val col: Int, val clearedMask: Long)

object Game {
    /** A combo survives until this many placements in a row clear nothing. */
    const val COMBO_GRACE = 3
    const val BOARD_CLEAR_BONUS = 300

    fun new(seed: Long, mix: PieceMix = PieceMix.CLASSIC): GameState {
        val rng = Rng(seed)
        val tray = Dealer.deal(0L, rng, mix)
        return GameState(cells = ByteArray(CELLS), tray = tray, rng = rng.state)
    }

    /** 10, 30, 60, 100, 150, 210: each extra line in one move is worth more than the last. */
    fun linePoints(lines: Int): Int = 10 * lines * (lines + 1) / 2

    /**
     * Works out which placement led from [before] to [after]. Derived rather than saved, so it
     * also works for moves made before the app was last closed.
     */
    fun retrace(before: GameState, after: GameState): Undone? {
        val lastOfTray = before.tray.count { it != null } == 1
        for (slot in before.tray.indices) {
            val held = before.tray[slot] ?: continue
            if (!lastOfTray && after.tray[slot] != null) continue
            val piece = held.piece
            for (r in 0..SIZE - piece.rows) for (c in 0..SIZE - piece.cols) {
                if (!Bits.fits(before.board, piece, r, c)) continue
                val full = before.board or piece.at(r, c)
                val cleared = Bits.fullLines(full)
                if (full and cleared.inv() == after.board) return Undone(slot, held, r, c, cleared)
            }
        }
        return null
    }

    /** Returns null if the piece doesn't fit there. */
    fun place(state: GameState, slot: Int, row: Int, col: Int, mix: PieceMix = PieceMix.CLASSIC): Move? {
        val held = state.tray.getOrNull(slot) ?: return null
        val piece = held.piece
        if (!Bits.fits(state.board, piece, row, col)) return null

        val placedMask = piece.at(row, col)
        val full = state.board or placedMask
        val cleared = Bits.fullLines(full)
        val lines = Bits.fullRows(full).size + Bits.fullCols(full).size
        val left = full and cleared.inv()

        val cells = ByteArray(CELLS) { i ->
            when {
                left ushr i and 1L == 0L -> 0
                placedMask ushr i and 1L != 0L -> held.color.toByte()
                else -> state.cells[i]
            }
        }

        var combo = state.combo
        var since = state.movesSinceClear
        if (lines > 0) {
            combo++
            since = 0
        } else if (++since >= COMBO_GRACE) {
            combo = 0
            since = 0
        }
        val boardCleared = left == 0L
        val clearPoints = linePoints(lines) * combo + if (boardCleared) BOARD_CLEAR_BONUS else 0

        var tray: List<TrayPiece?> = state.tray.mapIndexed { i, t -> if (i == slot) null else t }
        val rng = Rng(state.rng)
        val deal = tray.all { it == null }
        if (deal) tray = Dealer.deal(left, rng, mix)

        val after = GameState(
            cells = cells,
            tray = tray,
            score = state.score + piece.size + clearPoints,
            combo = combo,
            movesSinceClear = since,
            lines = state.lines + lines,
            maxCombo = maxOf(state.maxCombo, combo),
            placed = state.placed + 1,
            rng = rng.state,
        )
        return Move(state, after, held.color, placedMask, cleared, lines, clearPoints, boardCleared, deal)
    }
}
