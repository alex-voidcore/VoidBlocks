package dev.voidcore.voidblocks

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import dev.voidcore.voidblocks.engine.Game
import org.junit.Assert.*
import org.junit.Test

class PlayTest : AppTest() {
    @Test fun `play by touch, undo everything, restore after closing`() {
        launch()
        compose.onNodeWithText("Undo").assertIsNotEnabled()
        val seen = mutableListOf(game.state.encode())
        repeat(24) {
            val (slot, r, c) = safeMove(game.state)
            drag(slot, r, c)
            compose.waitForIdle()
            assertEquals("move $it landed", seen.size, game.state.placed)
            seen += game.state.encode()
        }
        repeat(5) {
            compose.onNodeWithText("Undo").performClick()
            compose.waitForIdle()
            seen.removeAt(seen.lastIndex)
            assertEquals(seen.last(), game.state.encode())
        }
        relaunch()
        assertEquals(seen.last(), game.state.encode())
        while (seen.size > 1) {
            compose.onNodeWithText("Undo").performClick()
            compose.waitForIdle()
            seen.removeAt(seen.lastIndex)
            assertEquals(seen.last(), game.state.encode())
        }
        compose.onNodeWithText("Undo").assertIsNotEnabled()
        assertEquals(0, game.stats.games)
    }

    @Test fun `sloppy drops snap in, bad drops go back`() {
        launch(listOf(state("1.......", tray = listOf(9, 0, 0))))
        drag(0, 0, 0, offBy = Offset(0.35f, 0.1f))
        compose.waitForIdle()
        assertEquals("snaps beside the block in the way", 1, game.state.placed - 1)
        assertEquals(0b11L shl 1 or 1L or (0b11L shl 9), game.state.board)
        compose.onNodeWithText("Undo").performClick()
        drag(0, 6, 3, offBy = Offset(0.4f, -0.3f))
        compose.waitForIdle()
        val before = game.state.encode()
        drag(1, -4, 3)
        compose.waitForIdle()
        assertEquals(before, game.state.encode())
    }

    @Test fun `every drag speed lands pieces where they are shown`() {
        launch()
        for (speed in listOf(1f, 1.6f, 2.3f, 3f)) {
            compose.runOnIdle { game.change(game.settings.copy(dragSpeed = speed)) }
            repeat(6) {
                val (slot, r, c) = safeMove(game.state)
                val expected = dev.voidcore.voidblocks.engine.Game.place(game.state, slot, r, c)!!.after.encode()
                drag(slot, r, c)
                compose.waitForIdle()
                assertEquals("${speed}x", expected, game.state.encode())
            }
        }
    }

    @Test fun `overshooting the edge does not leave the piece stuck`() {
        launch(listOf(state(tray = listOf(0, 0, 0))))
        compose.runOnIdle { game.change(game.settings.copy(dragSpeed = 3f)) }
        compose.onNodeWithTag("playfield").performTouchInput {
            val geo = dev.voidcore.voidblocks.ui.PlayGeometry(width.toFloat(), height.toFloat())
            down(geo.slots[2].center)
            moveBy(Offset(width * 0.3f, -height * 0.5f))
            // Coming back by one cell of finger travel must move the piece three cells at once.
            moveBy(Offset(-geo.cell, geo.cell))
            up()
        }
        compose.waitForIdle()
        val placed = game.state.board.countTrailingZeroBits()
        assertEquals("landed in column 4 or 5", true, placed % 8 in 4..5)
    }

    @Test fun `game over offers undo, and undo rescues the game`() {
        val rows = Array(8) { r -> String(CharArray(8) { c -> if ((r + c) % 2 == 0) '1' else '.' }) }
        val before = state(*rows, tray = listOf(0, 12, null), score = 700)
        launch(listOf(before))
        assertFalse(game.state.isOver)
        drag(0, 0, 1)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(2000)
        assertTrue(game.state.isOver)
        compose.onNodeWithText("No room left").assertExists()
        screenshot("game-over")
        compose.onNodeWithText("Undo last move").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("No room left").assertDoesNotExist()
        assertEquals(before.encode(), game.state.encode())
    }

    @Test fun `new game asks first and records stats`() {
        launch(listOf(state("11......", tray = listOf(1, 1, 1), score = 900, combo = 3)))
        assertEquals(900, game.stats.best)
        compose.onNodeWithText("New game").performClick()
        compose.onNodeWithText("Keep playing").performClick()
        assertEquals(900, game.state.score)
        compose.runOnIdle { game.newGame() }
        assertEquals(0, game.state.score)
        assertEquals(1, game.stats.games)
        relaunch()
        assertEquals(900, game.stats.best)
        assertEquals(3, game.stats.maxCombo)
        assertEquals(Game.COMBO_GRACE, 3)
    }
}
