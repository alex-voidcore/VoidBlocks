package dev.voidcore.voidblocks.engine

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.random.Random

class EngineTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun state(vararg rows: String, tray: List<Int?>, combo: Int = 0, since: Int = 0): GameState {
        val text = rows.joinToString("").padEnd(CELLS, '.')
        return GameState(
            cells = ByteArray(CELLS) { if (text[it] == '#') 1 else 0 },
            tray = tray.map { id -> id?.let { TrayPiece(it, 2) } },
            combo = combo, movesSinceClear = since, rng = 42,
        )
    }

    private fun legalMoves(s: GameState) = buildList {
        for (slot in 0 until 3) {
            val p = s.tray[slot]?.piece ?: continue
            for (r in 0 until SIZE) for (c in 0 until SIZE) if (Bits.fits(s.board, p, r, c)) add(Triple(slot, r, c))
        }
    }

    @Test fun `pieces are distinct and touch their top-left bounds`() {
        assertEquals(Pieces.all.size, Pieces.all.map { it.mask }.toSet().size)
        for (p in Pieces.all) {
            assertTrue((0 until p.cols).any { p.has(0, it) })
            assertTrue((0 until p.rows).any { p.has(it, 0) })
        }
    }

    @Test fun `rejects overlaps, out of bounds and empty slots`() {
        val s = state("#.......", tray = listOf(1, null, null))
        assertNull(Game.place(s, 0, 0, 0))
        assertNull(Game.place(s, 0, 0, 7))
        assertNull(Game.place(s, 0, -1, 0))
        assertNull(Game.place(s, 1, 3, 3))
        assertNotNull(Game.place(s, 0, 0, 1))
    }

    @Test fun `clears a row and a column together`() {
        val s = state(
            ".#######", "#.......", "#.......", "#.......", "#.......", "#.......", "#.......", "#.....#.",
            tray = listOf(0, 1, null),
        )
        val m = Game.place(s, 0, 0, 0)!!
        assertEquals(2, m.linesCleared)
        assertEquals(30, m.clearPoints)
        assertEquals(31, m.after.score)
        assertEquals(1, m.after.board.countOneBits())
        assertFalse(m.boardCleared)
    }

    @Test fun `emptying the board pays a bonus`() {
        val m = Game.place(state("######..", tray = listOf(1, 1, null)), 0, 0, 6)!!
        assertTrue(m.boardCleared)
        assertEquals(10 + Game.BOARD_CLEAR_BONUS, m.clearPoints)
    }

    @Test fun `combo multiplies and survives two misses but not three`() {
        val hit = Game.place(state("######..", "#.......", tray = listOf(1, 0, 0), combo = 2, since = 2), 0, 0, 6)!!
        assertEquals(3, hit.after.combo)
        assertEquals(30, hit.clearPoints)
        assertEquals(3, hit.after.comboMovesLeft)

        var s = state(tray = listOf(0, 0, 0), combo = 4)
        s = Game.place(s, 0, 0, 0)!!.after
        s = Game.place(s, 1, 2, 2)!!.after
        assertEquals(4, s.combo)
        assertEquals(1, s.comboMovesLeft)
        s = Game.place(s, 2, 4, 4)!!.after
        assertEquals(0, s.combo)
    }

    @Test fun `new tray only after all three are placed`() {
        var s = Game.new(7)
        repeat(3) { i ->
            val (slot, r, c) = legalMoves(s).first()
            val m = Game.place(s, slot, r, c)!!
            assertEquals(i == 2, m.dealtNewTray)
            s = m.after
        }
        assertTrue(s.tray.all { it != null })
    }

    @Test fun `same state always deals the same pieces`() {
        assertEquals(Game.new(99).encode(), Game.new(99).encode())
    }

    @Test fun `every deal is fully placeable, on any board`() {
        val rnd = Random(1)
        var slowest = 0L
        var total = 0L
        val boards = 30_000
        repeat(boards) { n ->
            // From empty to one cell short of full, with no completed lines.
            var board = 0L
            val fill = rnd.nextDouble(0.0, 1.0)
            for (i in 0 until CELLS) if (rnd.nextDouble() < fill) board = board or (1L shl i)
            board = board and Bits.fullLines(board).inv()
            val mix = PieceMix.entries[n % 3]
            val t = System.nanoTime()
            val set = Dealer.deal(board, Rng(rnd.nextLong()), mix)
            val took = System.nanoTime() - t
            total += took
            if (n > 1000) slowest = maxOf(slowest, took)
            assertTrue(Dealer.canPlaceAll(board, set.map { it.piece }))
            assertEquals(3, set.map { it.color }.toSet().size)
        }
        println("deals: $boards random boards, all placeable. avg ${total / boards / 1000}us, slowest ${slowest / 1_000_000}ms")
    }

    @Test fun `the fallback works on nearly full boards`() {
        // Only the diagonal is empty: nothing but the 1x1 fits at first.
        var board = -1L
        for (i in 0 until SIZE) board = board and Bits.bit(i, i).inv()
        repeat(500) { seed ->
            val set = Dealer.guaranteedSet(board, Rng(seed.toLong()), PieceMix.CHUNKY)
            assertTrue(Dealer.canPlaceAll(board, set))
        }
    }

    /** Any move that keeps the rest of the current tray placeable. No lookahead past it. */
    private fun safeMove(s: GameState) = legalMoves(s).first { (slot, r, c) ->
        val rest = s.tray.filterIndexed { i, t -> i != slot && t != null }.map { it!!.piece }
        Dealer.canPlaceAll(Bits.drop(s.board, s.tray[slot]!!.piece, r, c), rest)
    }

    @Test fun `a player who finds the fit never loses`() {
        var moves = 0
        for (seed in 1L..20L) {
            var s = Game.new(seed)
            repeat(3000) {
                val (slot, r, c) = safeMove(s)
                s = Game.place(s, slot, r, c)!!.after
                moves++
            }
        }
        println("solver: $moves moves over 20 games without a single dead end")
    }

    @Test fun `careless play can still lose`() {
        val lengths = (1L..200L).map { seed ->
            val rnd = Random(seed)
            var s = Game.new(seed)
            while (!s.isOver) {
                val (slot, r, c) = legalMoves(s).random(rnd)
                s = Game.place(s, slot, r, c)!!.after
            }
            s.placed
        }.sorted()
        println("random bot: median ${lengths[100]} moves, longest ${lengths.last()}")
    }

    @Test fun `every move can be retraced for undo`() {
        var clears = 0
        for (seed in 1L..20L) {
            var s = Game.new(seed)
            repeat(200) {
                val (slot, r, c) = safeMove(s)
                val next = Game.place(s, slot, r, c)!!
                val back = Game.retrace(s, next.after)!!
                assertEquals(slot, back.slot)
                val full = s.board or back.held.piece.at(back.row, back.col)
                assertEquals(next.after.board, full and back.clearedMask.inv())
                if (next.linesCleared > 0) clears++
                s = next.after
            }
        }
        assertTrue(clears > 100)
    }

    @Test fun `states survive encoding and damage is detected`() {
        var s = Game.new(5)
        repeat(4) { val (a, r, c) = legalMoves(s).last(); s = Game.place(s, a, r, c)!!.after }
        val text = s.encode()
        assertEquals(text, GameState.decode(text)!!.encode())
        for (n in text.indices) assertNull(GameState.decode(text.take(n)))
        assertNull(GameState.decode("9" + text.drop(1)))
    }

    @Test fun `save log restores full history, undos and torn writes`() {
        val file = tmp.root.resolve("game.log")
        val log = SaveLog(file)
        val history = mutableListOf(Game.new(3))
        log.restart(history[0])
        repeat(50) {
            val (a, r, c) = safeMove(history.last())
            history += Game.place(history.last(), a, r, c)!!.after
            log.append(history.last())
            if (it % 5 == 4) { history.removeAt(history.lastIndex); log.undo() }
        }
        fun List<GameState>.text() = map { it.encode() }
        assertEquals(history.text(), SaveLog(file).load().text())
        file.appendText(history.last().encode().take(30))
        assertEquals(history.text(), SaveLog(file).load().text())
        log.append(history.last())
        assertEquals(history.size + 1, SaveLog(file).load().size)
    }
}
