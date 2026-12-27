package dev.voidcore.voidblocks.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import dev.voidcore.voidblocks.GameViewModel
import dev.voidcore.voidblocks.data.Slot

enum class Screen { GAME, SETTINGS, THEME, STATS }

@Composable
fun App(game: GameViewModel) {
    var screen by rememberSaveable { mutableStateOf(Screen.GAME) }
    val home = { screen = Screen.GAME }

    val behindBars = game.theme[if (screen == Screen.GAME) Slot.BACKGROUND_TOP else Slot.PANEL]
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val dark = behindBars.luminance() > 0.4f
        WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = dark
            isAppearanceLightNavigationBars = dark
        }
    }

    GameMaterial(game.theme) {
        BackHandler(screen != Screen.GAME, home)
        when (screen) {
            Screen.GAME -> GameScreen(game) { screen = it }
            Screen.SETTINGS -> SettingsScreen(game, home)
            Screen.THEME -> ThemeScreen(game, home)
            Screen.STATS -> StatsScreen(game, home)
        }
    }
}
