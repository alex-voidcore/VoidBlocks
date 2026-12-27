package dev.voidcore.voidblocks.engine

const val SIZE = 8
const val CELLS = SIZE * SIZE

/** The board as a 64-bit number: bit `row * 8 + col` is set when that cell is filled. */
object Bits {
    private const val ROW = 0xFFL
    private const val COL = 0x0101010101010101L

    fun bit(row: Int, col: Int): Long = 1L shl (row * SIZE + col)
    fun row(row: Int): Long = ROW shl (row * SIZE)
    fun col(col: Int): Long = COL shl col

    fun fits(board: Long, piece: Piece, row: Int, col: Int): Boolean =
        row >= 0 && col >= 0 && row + piece.rows <= SIZE && col + piece.cols <= SIZE &&
            board and piece.at(row, col) == 0L

    fun fitsAnywhere(board: Long, piece: Piece): Boolean {
        for (r in 0..SIZE - piece.rows) for (c in 0..SIZE - piece.cols) {
            if (board and piece.at(r, c) == 0L) return true
        }
        return false
    }

    fun fullRows(board: Long): List<Int> = (0 until SIZE).filter { board and row(it) == row(it) }
    fun fullCols(board: Long): List<Int> = (0 until SIZE).filter { board and col(it) == col(it) }

    /** Every cell belonging to a full row or column. */
    fun fullLines(board: Long): Long {
        var mask = 0L
        for (i in 0 until SIZE) {
            if (board and row(i) == row(i)) mask = mask or row(i)
            if (board and col(i) == col(i)) mask = mask or col(i)
        }
        return mask
    }

    /** Places [piece] and removes any lines that completes. */
    fun drop(board: Long, piece: Piece, row: Int, col: Int): Long {
        val placed = board or piece.at(row, col)
        return placed and fullLines(placed).inv()
    }
}
