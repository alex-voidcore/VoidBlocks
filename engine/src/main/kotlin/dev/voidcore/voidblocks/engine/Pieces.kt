package dev.voidcore.voidblocks.engine

/** A block shape. [mask] is anchored to the board's top-left corner. */
class Piece internal constructor(
    val id: Int,
    val rows: Int,
    val cols: Int,
    val mask: Long,
    /** How often this shape turns up relative to the others. Fixed: never changes during play. */
    val weight: Int,
) {
    val size: Int = mask.countOneBits()
    fun has(row: Int, col: Int): Boolean = mask and Bits.bit(row, col) != 0L
    fun at(row: Int, col: Int): Long = mask shl (row * SIZE + col)
}

object Pieces {
    val all: List<Piece>

    /** The 1x1. It fits on any board, which is what makes a playable deal always possible. */
    val single: Piece

    init {
        val list = mutableListOf<Piece>()
        fun add(weight: Int, vararg shape: String) {
            var mask = 0L
            shape.forEachIndexed { r, line ->
                line.forEachIndexed { c, ch -> if (ch == '#') mask = mask or Bits.bit(r, c) }
            }
            list += Piece(list.size, shape.size, shape[0].length, mask, weight)
        }
        // IDs are positions in this list and are stored in saved games: only ever append.
        add(1, "#")
        // Straight lines
        add(3, "##"); add(3, "#", "#")
        add(4, "###"); add(4, "#", "#", "#")
        add(4, "####"); add(4, "#", "#", "#", "#")
        add(3, "#####"); add(3, "#", "#", "#", "#", "#")
        // Rectangles
        add(7, "##", "##")
        add(5, "###", "###"); add(5, "##", "##", "##")
        add(5, "###", "###", "###")
        // Small corners
        add(2, "##", "#."); add(2, "##", ".#"); add(2, "#.", "##"); add(2, ".#", "##")
        // Big corners
        add(2, "###", "#..", "#.."); add(2, "###", "..#", "..#")
        add(2, "#..", "#..", "###"); add(2, "..#", "..#", "###")
        // L and J
        add(2, "#.", "#.", "##"); add(2, ".#", ".#", "##")
        add(2, "##", "#.", "#."); add(2, "##", ".#", ".#")
        add(2, "#..", "###"); add(2, "..#", "###")
        add(2, "###", "#.."); add(2, "###", "..#")
        // T
        add(2, "###", ".#."); add(2, ".#.", "###")
        add(2, "#.", "##", "#."); add(2, ".#", "##", ".#")
        // S and Z
        add(2, "##.", ".##"); add(2, ".##", "##.")
        add(2, "#.", "##", ".#"); add(2, ".#", "##", "#.")
        // Diagonals
        add(1, "#.", ".#"); add(1, ".#", "#.")
        add(1, "#..", ".#.", "..#"); add(1, "..#", ".#.", "#..")
        all = list
        single = list[0]
    }

    operator fun get(id: Int): Piece = all[id]
}
