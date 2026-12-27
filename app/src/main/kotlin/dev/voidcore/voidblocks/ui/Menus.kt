package dev.voidcore.voidblocks.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.voidcore.voidblocks.GameViewModel
import dev.voidcore.voidblocks.data.DRAG_SPEEDS
import dev.voidcore.voidblocks.engine.PieceMix
import kotlin.math.roundToInt

@Composable
fun MenuScreen(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
                Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    Text(title, style = MaterialTheme.typography.headlineSmall)
                }
                content()
            }
        }
    }
}

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, Modifier.padding(start = 6.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
        Surface(
            Modifier.fillMaxWidth(), RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) { Column(Modifier.padding(vertical = 6.dp), content = content) }
    }
}

@Composable
private fun SwitchRow(label: String, on: Boolean, enabled: Boolean = true, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(on, enabled = enabled, role = Role.Switch, onValueChange = change)
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 52.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(on, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
fun SliderRow(
    label: String, value: Float, max: Float = 1f, enabled: Boolean = true, min: Float = 0f,
    shown: String = "${(value / max * 100).roundToInt()}%",
    trailing: @Composable () -> Unit = {}, done: () -> Unit = {}, change: (Float) -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).alpha(if (enabled) 1f else 0.45f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(shown, color = MaterialTheme.colorScheme.onSurfaceVariant)
            trailing()
        }
        Slider(
            value, change, Modifier.semantics { contentDescription = label },
            enabled = enabled, valueRange = min..max, onValueChangeFinished = done,
            colors = SliderDefaults.colors(inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant),
        )
    }
}

@Composable
fun SettingsScreen(game: GameViewModel, onBack: () -> Unit) = MenuScreen("Settings", onBack) {
    val s = game.settings
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Section("Dragging") {
            SliderRow(
                "Drag speed", s.dragSpeed, DRAG_SPEEDS.endInclusive, min = DRAG_SPEEDS.start, shown = "%.1fx".format(s.dragSpeed),
            ) { game.change(game.settings.copy(dragSpeed = (it * 10).roundToInt() / 10f)) }
            Text(
                "How far a piece moves for each bit of finger movement. At 1x it stays right above your finger.",
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Section("Sound effects") {
            SwitchRow("Sound effects", s.sounds) { game.change(s.copy(sounds = it)); game.feedback.preview() }
            SliderRow("Volume", s.soundVolume, enabled = s.sounds, done = game.feedback::preview) {
                game.change(game.settings.copy(soundVolume = it))
            }
            SwitchRow("Placing pieces", s.placeSounds, s.sounds) { game.change(s.copy(placeSounds = it)) }
            SwitchRow("Clearing lines", s.clearSounds, s.sounds) { game.change(s.copy(clearSounds = it)) }
            SwitchRow("Combos", s.comboSounds, s.sounds) { game.change(s.copy(comboSounds = it)) }
            SwitchRow("Undoing moves", s.undoSounds, s.sounds) { game.change(s.copy(undoSounds = it)) }
        }
        Section("Music") {
            SwitchRow("Music", s.music) { game.change(s.copy(music = it)) }
            SliderRow("Volume", s.musicVolume, enabled = s.music) { game.change(game.settings.copy(musicVolume = it)) }
        }
        Section("Feel") {
            SwitchRow("Vibration", s.vibration) { game.change(s.copy(vibration = it)); game.feedback.vibratePreview() }
            SwitchRow("Screen shake", s.shake) { game.change(s.copy(shake = it)) }
            SwitchRow("Animations", s.animations) { game.change(s.copy(animations = it)) }
            SliderRow("Effect strength", s.intensity, enabled = s.animations || s.shake) {
                game.change(game.settings.copy(intensity = it))
            }
        }
        Section("Pieces") {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PieceMix.entries.forEach { mix ->
                    FilterChip(s.mix == mix, { game.change(s.copy(mix = mix)) }, {
                        Text(mix.name.lowercase().replaceFirstChar(Char::uppercase))
                    })
                }
            }
            Text(
                when (s.mix) {
                    PieceMix.RELAXED -> "More small pieces."
                    PieceMix.CLASSIC -> "An even mix of sizes."
                    PieceMix.CHUNKY -> "More big pieces."
                } + " Changes apply from the next three pieces. Every set of three can always be placed, " +
                    "and your score never affects what you get.",
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun StatsScreen(game: GameViewModel, onBack: () -> Unit) = MenuScreen("Statistics", onBack) {
    val s = game.stats
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Section("All games") {
            StatRow("Best score", s.best)
            StatRow("Average score", s.average)
            StatRow("Highest combo", s.maxCombo)
            StatRow("Games played", s.games)
            StatRow("Lines cleared", s.lines)
            StatRow("Pieces placed", s.placed)
        }
        Section("This game") {
            StatRow("Score", game.state.score)
            StatRow("Highest combo", game.state.maxCombo)
            StatRow("Lines cleared", game.state.lines)
            StatRow("Pieces placed", game.state.placed)
        }
        Text(
            "These numbers never leave your phone.",
            Modifier.padding(horizontal = 22.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatRow(label: String, value: Number) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).semantics(mergeDescendants = true) {}) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text("%,d".format(value.toLong()), style = MaterialTheme.typography.titleMedium)
    }
}
