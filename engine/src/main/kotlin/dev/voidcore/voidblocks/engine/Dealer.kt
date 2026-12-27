package dev.voidcore.voidblocks.engine

/** SplitMix64. Its whole state is one number, so it can be saved and undone with the game. */
class Rng(var state: Long) {
    fun next(): Long {
        state += -0x61c8864680b583ebL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    fun below(bound: Int): Int = ((next() ushr 1) % bound).toInt()
}

/** The player's choice of how big pieces tend to be. The odds stay fixed for the whole game. */
enum class PieceMix {
    RELAXED, CLASSIC, CHUNKY;

    internal fun weight(piece: Piece): Int = when (this) {
        CLASSIC -> piece.weight * 4
        RELAXED -> piece.weight * (if (piece.size <= 3) 8 else if (piece.size >= 6) 2 else 4)
        CHUNKY -> piece.weight * (if (piece.size <= 3) 2 else if (piece.size >= 5) 8 else 4)
    }
}

data class TrayPiece(val pieceId: Int, val color: Int) {
    val piece: Piece get() = Pieces[pieceId]
}

/**
 * Deals three pieces at a time.
 *
 * The promise: there is always an order and a set of positions that gets all three onto the
 * board. The dealer only ever sees the board, the random state and the chosen mix. Score, combo
 * and play time are not even passed in, so they cannot influence what you get.
 */
object Dealer {
    const val COLORS = 7
    const val TRAY = 3
    private const val RANDOM_TRIES = 60

    fun deal(board: Long, rng: Rng, mix: PieceMix): List<TrayPiece> {
        val pieces = randomSet(board, rng, mix) ?: guaranteedSet(board, rng, mix)
        val colors = (1..COLORS).toMutableList()
        return pieces.map { TrayPiece(it.id, colors.removeAt(rng.below(colors.size))) }
    }

    /** Plain weighted draws, redrawn until the set can be fully placed. */
    private fun randomSet(board: Long, rng: Rng, mix: PieceMix): List<Piece>? {
        repeat(RANDOM_TRIES) {
            val set = List(TRAY) { draw(Pieces.all, rng, mix) }
            if (canPlaceAll(board, set)) return set
        }
        return null
    }

    /**
     * For very crowded boards: play three pieces ourselves and deal exactly those. This cannot
     * fail, because full lines always clear, so there is always at least one empty cell and the
     * 1x1 always fits.
     */
    internal fun guaranteedSet(board: Long, rng: Rng, mix: PieceMix): List<Piece> {
        var current = board
        val set = MutableList(TRAY) {
            val fitting = Pieces.all.filter { Bits.fitsAnywhere(current, it) }
            val piece = draw(fitting, rng, mix)
            current = spots(current, piece).minBy { it.countOneBits() }
            piece
        }
        // Shuffle so the tray order doesn't give the solution away.
        for (i in set.lastIndex downTo 1) {
            val j = rng.below(i + 1)
            set[i] = set[j].also { set[j] = set[i] }
        }
        return set
    }

    private fun draw(from: List<Piece>, rng: Rng, mix: PieceMix): Piece {
        var roll = rng.below(from.sumOf { mix.weight(it) })
        for (piece in from) {
            roll -= mix.weight(piece)
            if (roll < 0) return piece
        }
        return from.last()
    }

    private fun spots(board: Long, piece: Piece): List<Long> = buildList {
        for (r in 0..SIZE - piece.rows) for (c in 0..SIZE - piece.cols) {
            if (board and piece.at(r, c) == 0L) add(Bits.drop(board, piece, r, c))
        }
    }

    /** True if some order and positions fit every piece, counting lines cleared on the way. */
    fun canPlaceAll(board: Long, pieces: List<Piece>): Boolean {
        if (pieces.isEmpty()) return true
        // Biggest first: usually finds a solution sooner.
        for (piece in pieces.distinct().sortedByDescending { it.size }) {
            val rest = pieces - piece
            for (r in 0..SIZE - piece.rows) for (c in 0..SIZE - piece.cols) {
                if (board and piece.at(r, c) == 0L &&
                    canPlaceAll(Bits.drop(board, piece, r, c), rest)
                ) return true
            }
        }
        return false
    }
}
