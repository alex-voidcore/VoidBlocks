package dev.voidcore.voidblocks.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.voidcore.voidblocks.GameViewModel
import dev.voidcore.voidblocks.data.GameTheme
import dev.voidcore.voidblocks.data.Slot
import dev.voidcore.voidblocks.engine.Game
import kotlinx.coroutines.delay

fun GameTheme.background(): Brush =
    Brush.verticalGradient(listOf(this[Slot.BACKGROUND_TOP], this[Slot.BACKGROUND_BOTTOM]))

@Composable
fun GameScreen(game: GameViewModel, open: (Screen) -> Unit) {
    val theme = game.theme
    val state = game.state
    val effects = remember { Effects() }
    var confirmNew by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(theme.background())) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(24.dp), tint = theme[Slot.COMBO])
                Spacer(Modifier.width(6.dp))
                val best = game.stats.best
                Text(
                    "$best", color = theme[Slot.TEXT], fontSize = 21.sp, fontWeight = FontWeight(600),
                    modifier = Modifier.semantics { contentDescription = "Best score $best" },
                )
                Spacer(Modifier.weight(1f))
                HeaderButton(Icons.Rounded.BarChart, "Statistics", theme) { open(Screen.STATS) }
                HeaderButton(Icons.Rounded.Palette, "Customize", theme) { open(Screen.THEME) }
                HeaderButton(Icons.Rounded.Settings, "Settings", theme) { open(Screen.SETTINGS) }
            }
            Score(state.score, game.settings.animations, theme)
            ComboMeter(state.combo, state.comboMovesLeft, theme)
            Spacer(Modifier.height(8.dp))
            // Above the buttons, so a held piece passes over them.
            Playfield(game, effects, Modifier.weight(1f).fillMaxWidth().zIndex(1f))
            Row(
                Modifier.padding(top = 6.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val colors = ButtonDefaults.buttonColors(
                    containerColor = theme[Slot.BUTTON], contentColor = theme[Slot.BUTTON_TEXT],
                    disabledContainerColor = theme[Slot.BUTTON].copy(alpha = 0.35f),
                    disabledContentColor = theme[Slot.BUTTON_TEXT].copy(alpha = 0.45f),
                )
                BigButton(Icons.AutoMirrored.Rounded.Undo, "Undo", colors, game.canUndo) {
                    effects.clear()
                    game.undo()
                }
                BigButton(Icons.Rounded.Refresh, "New game", colors, state.placed > 0) { confirmNew = true }
            }
        }

        GameOver(game, onUndo = { effects.clear(); game.undo() }, onNew = { effects.clear(); game.newGame() })
    }

    if (confirmNew) {
        AlertDialog(
            onDismissRequest = { confirmNew = false },
            title = { Text("Start a new game?") },
            text = { Text("Your score of ${state.score} goes into your statistics. You can't undo past a new game.") },
            confirmButton = {
                Button(onClick = {
                    confirmNew = false
                    effects.clear()
                    game.newGame()
                }) { Text("New game") }
            },
            dismissButton = { TextButton(onClick = { confirmNew = false }) { Text("Keep playing", color = MaterialTheme.colorScheme.onSurface) } },
        )
    }
}

@Composable
private fun HeaderButton(icon: ImageVector, label: String, theme: GameTheme, onClick: () -> Unit) {
    IconButton(onClick) { Icon(icon, label, Modifier.size(27.dp), tint = theme[Slot.TEXT]) }
}

@Composable
private fun BigButton(
    icon: ImageVector, label: String, colors: androidx.compose.material3.ButtonColors, enabled: Boolean, onClick: () -> Unit,
) {
    Button(
        onClick, Modifier.height(50.dp).widthIn(min = 132.dp), enabled = enabled, colors = colors,
        contentPadding = PaddingValues(horizontal = 18.dp),
    ) {
        Icon(icon, null, Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 17.sp, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun Score(score: Int, animate: Boolean, theme: GameTheme) {
    val shown by animateIntAsState(score, if (animate) tween(350) else snap(), label = "score")
    Text(
        "$shown", color = theme[Slot.SCORE], fontSize = 54.sp, lineHeight = 58.sp, fontWeight = FontWeight(700),
        maxLines = 1, modifier = Modifier.testTag("score").semantics { contentDescription = "Score $score" },
    )
}

/** The combo, and a dot for each placement left to keep it alive. */
@Composable
private fun ComboMeter(combo: Int, movesLeft: Int, theme: GameTheme) {
    Row(
        Modifier.height(28.dp).semantics(mergeDescendants = true) {
            if (combo > 0) contentDescription = "Combo $combo. $movesLeft placements left to clear a line."
        },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (combo > 0) {
            Text("Combo x$combo", color = theme[Slot.COMBO], fontSize = 19.sp, fontWeight = FontWeight(700))
            repeat(Game.COMBO_GRACE) { i ->
                Box(Modifier.size(9.dp).background(theme[Slot.COMBO].copy(alpha = if (i < movesLeft) 1f else 0.25f), CircleShape))
            }
        }
    }
}

@Composable
private fun GameOver(game: GameViewModel, onUndo: () -> Unit, onNew: () -> Unit) {
    val state = game.state
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        visible = false
        if (state.isOver) {
            // Long enough to see the last placement land.
            delay(700)
            visible = true
        }
    }
    AnimatedVisibility(visible && state.isOver, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).pointerInput(Unit) {
                awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
            },
            contentAlignment = Alignment.Center,
        ) {
            Surface(Modifier.padding(28.dp).widthIn(max = 380.dp), RoundedCornerShape(28.dp)) {
                Column(
                    Modifier.padding(26.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("No room left", style = MaterialTheme.typography.headlineMedium)
                    Text("${state.score}", fontSize = 60.sp, lineHeight = 64.sp, fontWeight = FontWeight(700))
                    Text(
                        if (state.score > game.previousBest) "New best score!" else "Best: ${game.previousBest}",
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(onUndo, Modifier.fillMaxWidth().height(52.dp), enabled = game.canUndo) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Undo last move", fontSize = 17.sp)
                    }
                    OutlinedButton(onNew, Modifier.fillMaxWidth().height(52.dp)) {
                        Text("New game", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}
