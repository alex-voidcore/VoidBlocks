package dev.voidcore.voidblocks

import androidx.compose.ui.test.*
import dev.voidcore.voidblocks.data.*
import org.junit.Test
import org.robolectric.annotation.Config

class ScreenshotTest : AppTest() {
    private val board = arrayOf("6622....", "66.2.55.", "...2.557", "4.....77", "444..1.7", "3333.1..", "2222222.", "5.33.1..")

    private fun playing() = launch(listOf(state(*board, tray = listOf(2, 12, 25), score = 1240, combo = 2)))

    @Test fun presets() {
        playing()
        Presets.all.forEach {
            compose.runOnIdle { game.change(it) }
            compose.waitForIdle()
            screenshot("game-${it.name.lowercase()}")
        }
    }

    @Test fun `mid drag and combo`() {
        playing()
        drag(0, 5, 7, release = false)
        compose.waitForIdle()
        screenshot("drag")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("playfield").performTouchInput { up() }
        repeat(3) { i ->
            compose.mainClock.advanceTimeBy(130)
            screenshot("combo-$i")
        }
        compose.mainClock.advanceTimeBy(1500)
        compose.onNodeWithText("Undo").performClick()
        repeat(3) { i ->
            compose.mainClock.advanceTimeBy(96)
            screenshot("undo-$i")
        }
    }

    @Test fun menus() {
        playing()
        for (name in listOf("Customize", "Settings", "Statistics")) {
            compose.onNodeWithContentDescription(name).performClick()
            compose.waitForIdle()
            screenshot("menu-${name.lowercase()}")
            compose.onNodeWithContentDescription("Back").performClick()
        }
    }

    @Test @Config(qualifiers = "w320dp-h534dp-xhdpi")
    fun `small phone`() { playing(); screenshot("small") }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun `tablet on its side`() { playing(); screenshot("tablet") }
}
