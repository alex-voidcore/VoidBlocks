package dev.voidcore.voidblocks

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import dev.voidcore.voidblocks.data.*
import org.junit.Assert.*
import org.junit.Test

class CustomizeTest : AppTest() {
    @Test fun `every color opens, edits by touch and hex, and resets`() {
        launch()
        compose.onNodeWithContentDescription("Customize").performClick()
        for (slot in Slot.entries) {
            val original = game.theme[slot]
            compose.onNode(hasText(slot.label) and hasClickAction()).performScrollTo().performClick()
            compose.onNodeWithContentDescription("Hue").performTouchInput { click(Offset(width * 0.33f, centerY)) }
            compose.onNodeWithContentDescription("Saturation and brightness").performTouchInput { swipe(center, Offset(width * 0.9f, height * 0.2f)) }
            assertNotEquals(slot.label, original, game.theme[slot])
            compose.onNodeWithTag("hex").performTextReplacement("12ab9f")
            assertEquals("12AB9F", GameTheme.hex(game.theme[slot]))
            if (slot == Slot.BLOCK_1) { compose.waitForIdle(); screenshot("picker") }
            compose.onNodeWithText("Done").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Reset ${slot.label}").performScrollTo().performClick()
            assertEquals(original, game.theme[slot])
        }
        assertTrue(game.theme.looksLike(Presets.classic))
    }

    @Test fun `saved themes survive a restart and share codes round trip`() {
        launch()
        compose.runOnIdle {
            game.change(Presets.neon.with(Slot.BLOCK_1, GameTheme.parseHex("#abc")!!).with(Dial.CORNERS, 0.4f))
            assertFalse(game.themeIsSaved)
            game.saveThemeAs("Mine; =x")
            assertTrue(game.themeIsSaved)
        }
        val saved = game.theme
        relaunch()
        assertTrue(game.theme.looksLike(saved))
        assertTrue(game.savedThemes.single().looksLike(saved))
        assertEquals("Neon", game.savedThemes.single().original.name)
        assertTrue(GameTheme.decode(saved.encode())!!.looksLike(saved))
        assertNull(GameTheme.decode("hello"))
        assertTrue(GameTheme.decode("voidblocks1;b1=zzz;corners=NaN;junk")!!.looksLike(Presets.classic))
    }

    @Test fun `every switch works on its own and is remembered`() {
        launch()
        compose.onNodeWithContentDescription("Settings").performClick()
        assertFalse(game.settings.music)
        assertFalse(game.settings.vibration)
        val names = listOf("Placing pieces", "Clearing lines", "Combos", "Undoing moves", "Sound effects", "Music", "Vibration", "Screen shake", "Animations")
        fun values() = game.settings.run { listOf(placeSounds, clearSounds, comboSounds, undoSounds, sounds, music, vibration, shake, animations) }
        names.forEachIndexed { i, name ->
            val before = values()
            compose.onNode(hasText(name) and isToggleable()).performScrollTo().performClick()
            assertEquals(before.mapIndexed { j, v -> if (i == j) !v else v }, values())
        }
        compose.onNodeWithContentDescription("Drag speed").performScrollTo().performTouchInput { click(percentOffset(0.75f, 0.5f)) }
        assertEquals(2.5f, game.settings.dragSpeed, 0.11f)
        val after = game.settings
        relaunch()
        assertEquals(after, game.settings)
    }
}
