package dev.voidcore.voidblocks

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import dev.voidcore.voidblocks.engine.Bits
import dev.voidcore.voidblocks.engine.Dealer
import dev.voidcore.voidblocks.engine.GameState
import dev.voidcore.voidblocks.engine.SIZE
import dev.voidcore.voidblocks.engine.SaveLog
import dev.voidcore.voidblocks.ui.PlayGeometry
import org.junit.After
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Runs the real app on a simulated phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
abstract class AppTest {
    @get:Rule val compose = createEmptyComposeRule()
    private var scenario: ActivityScenario<MainActivity>? = null
    protected lateinit var game: GameViewModel

    protected fun launch(saved: List<GameState> = emptyList()) {
        if (saved.isNotEmpty()) {
            val log = SaveLog(File(ApplicationProvider.getApplicationContext<android.app.Application>().filesDir, "game.log"))
            log.restart(saved.first())
            saved.drop(1).forEach(log::append)
        }
        scenario = ActivityScenario.launch(MainActivity::class.java).onActivity { game = it.game }
        compose.waitForIdle()
    }

    /** Closes the app completely and opens it again. */
    protected fun relaunch() {
        scenario!!.close()
        Thread.sleep(300)
        launch()
    }

    @After fun close() { scenario?.close() }

    protected fun state(vararg rows: String, tray: List<Int?>, score: Int = 0, combo: Int = 0, maxCombo: Int = combo, placed: Int = 1) = GameState(
        cells = ByteArray(64) { i -> rows.getOrNull(i / 8)?.get(i % 8)?.digitToIntOrNull()?.toByte() ?: 0 },
        tray = tray.mapIndexed { i, id -> id?.let { dev.voidcore.voidblocks.engine.TrayPiece(it, listOf(3, 5, 7)[i]) } },
        score = score, combo = combo, maxCombo = maxCombo, placed = placed, rng = 12345,
    )

    /** Drags like a finger would, optionally stopping before letting go. */
    protected fun drag(slot: Int, row: Int, col: Int, release: Boolean = true, offBy: Offset = Offset.Zero) {
        val piece = game.state.tray[slot]!!.piece
        compose.onNodeWithTag("playfield").performTouchInput {
            val geo = PlayGeometry(width.toFloat(), height.toFloat())
            val corner = geo.origin + (Offset(col.toFloat(), row.toFloat()) + offBy) * geo.cell
            val raise = 64 * density
            val point = corner + Offset(piece.cols * geo.cell / 2, piece.rows * geo.cell + raise)
            val start = geo.slots[slot].center
            // The finger only has to cover part of the distance: drag speed does the rest.
            val finger = start + (point - geo.keepInside(start, piece, raise)) / game.settings.dragSpeed
            down(geo.slots[slot].center)
            for (i in 1..6) moveTo(androidx.compose.ui.geometry.lerp(geo.slots[slot].center, finger, i / 6f))
            if (release) up()
        }
    }

    protected fun safeMove(s: GameState): Triple<Int, Int, Int> {
        for (slot in 0 until 3) {
            val p = s.tray[slot]?.piece ?: continue
            val rest = s.tray.filterIndexed { i, t -> i != slot && t != null }.map { it!!.piece }
            for (r in 0 until SIZE) for (c in 0 until SIZE) {
                if (Bits.fits(s.board, p, r, c) && Dealer.canPlaceAll(Bits.drop(s.board, p, r, c), rest)) return Triple(slot, r, c)
            }
        }
        error("no safe move")
    }

    protected fun screenshot(name: String) = scenario!!.onActivity { a ->
        val view = a.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File(System.getProperty("screenshots")!!, "$name.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }.let { }
}
