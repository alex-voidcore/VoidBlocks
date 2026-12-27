package dev.voidcore.voidblocks.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voidcore.voidblocks.GameViewModel
import dev.voidcore.voidblocks.data.Dial
import dev.voidcore.voidblocks.data.GameTheme
import dev.voidcore.voidblocks.data.Presets
import dev.voidcore.voidblocks.data.Slot

@Composable
fun ThemeScreen(game: GameViewModel, onBack: () -> Unit) {
    val theme = game.theme
    var editing by rememberSaveable { mutableStateOf<Slot?>(null) }
    val scroll = rememberScrollState()

    MenuScreen("Customize", onBack = { if (editing != null) editing = null else onBack() }) {
        BackHandler(editing != null) { editing = null }
        // Stays on screen while you edit, so every change shows immediately.
        Preview(theme)
        val slot = editing
        if (slot != null) {
            ColorPicker(slot, theme, change = game::change, close = { editing = null })
        } else {
            Column(Modifier.verticalScroll(scroll).padding(bottom = 24.dp)) {
                Themes(game)
                Slot.Group.entries.forEach { group ->
                    Section(group.label) {
                        Slot.entries.filter { it.group == group }.forEach { s ->
                            ColorRow(s, theme, open = { editing = s }, reset = { game.change(theme.with(s, theme.original[s])) })
                        }
                    }
                }
                Section("Shape") {
                    Dial.entries.forEach { dial ->
                        SliderRow(
                            dial.label, theme[dial], dial.max,
                            trailing = {
                                ResetButton(dial.label, theme[dial] != theme.original[dial]) {
                                    game.change(theme.with(dial, theme.original[dial]))
                                }
                            },
                        ) { game.change(game.theme.with(dial, it)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Preview(theme: GameTheme) {
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(theme.background())
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .padding(12.dp).testTag("preview"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("1250", color = theme[Slot.SCORE], fontSize = 28.sp, fontWeight = FontWeight(700))
            Text("Text", color = theme[Slot.TEXT], fontSize = 17.sp)
            Text("Combo x3", color = theme[Slot.COMBO], fontSize = 18.sp, fontWeight = FontWeight(700))
            Spacer(Modifier.weight(1f))
            Text(
                "Button", Modifier.background(theme[Slot.BUTTON], CircleShape).padding(horizontal = 14.dp, vertical = 6.dp),
                color = theme[Slot.BUTTON_TEXT],
            )
        }
        Spacer(Modifier.height(8.dp))
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val rows = listOf("11.2223.44", "1.52.33.44", "555.366677")
            val cols = rows[0].length
            val cell = minOf(size.width / (cols + 0.3f), size.height / (rows.size + 0.3f))
            val board = Size(cell * (cols + 0.3f), cell * (rows.size + 0.3f))
            val corner = Offset((size.width - board.width) / 2, (size.height - board.height) / 2)
            drawRoundRect(theme[Slot.BOARD], corner, board, CornerRadius(cell * 0.18f))
            val origin = corner + Offset(cell * 0.15f, cell * 0.15f)
            drawGrid(origin, cell, rows.size, cols, theme)
            rows.forEachIndexed { r, line ->
                line.forEachIndexed { c, ch ->
                    if (ch != '.') drawBlock(origin + Offset(c * cell, r * cell), cell, theme.block(ch - '0'), theme)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Themes(game: GameViewModel) {
    val theme = game.theme
    val clipboard = LocalClipboardManager.current
    var naming by remember { mutableStateOf(false) }
    var switchTo by remember { mutableStateOf<GameTheme?>(null) }
    var deleting by remember { mutableStateOf<GameTheme?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    fun pick(new: GameTheme) {
        message = null
        if (game.themeIsSaved) game.change(new) else switchTo = new
    }

    Section("Themes") {
        FlowRow(Modifier.padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Presets.all.forEach { p -> FilterChip(p.looksLike(theme), { pick(p) }, { Text(p.name) }) }
            game.savedThemes.forEach { t ->
                FilterChip(
                    t.looksLike(theme), { pick(t) }, { Text(t.name) },
                    trailingIcon = {
                        Icon(
                            Icons.Rounded.Close, "Delete ${t.name}",
                            Modifier.size(28.dp).clip(CircleShape).clickable { deleting = t }.padding(5.dp),
                        )
                    },
                )
            }
        }
        FlowRow(Modifier.padding(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ naming = true }) { Text("Save as...") }
            QuietButton("Reset all") { pick(Presets.classic) }
            QuietButton("Copy code") {
                clipboard.setText(AnnotatedString(theme.encode()))
                message = "Theme code copied. Send it to anyone with VoidBlocks."
            }
            QuietButton("Paste code") {
                val pasted = clipboard.getText()?.text?.let(GameTheme::decode)
                if (pasted == null) message = "There's no theme code on your clipboard. Copy one first." else pick(pasted)
            }
        }
        message?.let {
            Text(it, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (naming) {
        var name by remember { mutableStateOf(if (game.savedThemes.any { it.name == theme.name }) theme.name else "") }
        val replaces = game.savedThemes.any { it.name == name.trim() }
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text("Save theme") },
            text = {
                OutlinedTextField(
                    name, { name = it.filterNot { c -> c in ";=\n" }.take(GameTheme.NAME_LIMIT) }, label = { Text("Name") },
                    singleLine = true, supportingText = { if (replaces) Text("Replaces your saved theme with this name.") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            },
            confirmButton = {
                Button({ game.saveThemeAs(name); naming = false }, enabled = name.isNotBlank()) { Text("Save") }
            },
            dismissButton = { PlainButton("Cancel") { naming = false } },
        )
    }
    switchTo?.let { next ->
        AlertDialog(
            onDismissRequest = { switchTo = null },
            title = { Text("Lose your changes?") },
            text = { Text("The current colors aren't saved. Use \"Save as...\" first if you want to keep them.") },
            confirmButton = { Button({ game.change(next); switchTo = null }) { Text("Switch anyway") } },
            dismissButton = { PlainButton("Cancel") { switchTo = null } },
        )
    }
    deleting?.let { old ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${old.name}?") },
            text = { Text("This can't be undone.") },
            confirmButton = { Button({ game.deleteTheme(old); deleting = null }) { Text("Delete") } },
            dismissButton = { PlainButton("Cancel") { deleting = null } },
        )
    }
}

@Composable
private fun QuietButton(label: String, onClick: () -> Unit) =
    OutlinedButton(onClick) { Text(label, color = MaterialTheme.colorScheme.onSurface) }

@Composable
private fun PlainButton(label: String, onClick: () -> Unit) =
    TextButton(onClick) { Text(label, color = MaterialTheme.colorScheme.onSurface) }

@Composable
private fun ResetButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick, enabled = enabled) { Icon(Icons.Rounded.RestartAlt, "Reset $label") }
}

@Composable
private fun ColorRow(slot: Slot, theme: GameTheme, open: () -> Unit, reset: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Change color", onClick = open)
            .heightIn(min = 54.dp).padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Swatch(theme[slot], Modifier.size(34.dp))
        Spacer(Modifier.width(14.dp))
        Text(slot.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        ResetButton(slot.label, theme[slot] != theme.original[slot], reset)
    }
}

@Composable
private fun Swatch(color: Color, modifier: Modifier) = Box(
    modifier.background(color, RoundedCornerShape(10.dp))
        .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp)),
)

/** Saturation/brightness square, hue bar, hex code, and the colors already in the theme. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPicker(slot: Slot, theme: GameTheme, change: (GameTheme) -> Unit, close: () -> Unit) {
    val before = remember(slot) { theme[slot] }
    var hue by remember(slot) { mutableFloatStateOf(0f) }
    var saturation by remember(slot) { mutableFloatStateOf(0f) }
    var value by remember(slot) { mutableFloatStateOf(0f) }
    var hex by remember(slot) { mutableStateOf("") }

    fun load(color: Color) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        // Greys have no hue, so keep the one already chosen instead of jumping to red.
        if (hsv[1] > 0f && hsv[2] > 0f) hue = hsv[0]
        saturation = hsv[1]
        value = hsv[2]
    }
    remember(slot) { load(before); hex = GameTheme.hex(before); slot }

    fun set(color: Color) {
        load(color)
        hex = GameTheme.hex(color)
        change(theme.with(slot, color))
    }
    fun setHsv(h: Float, s: Float, v: Float) {
        hue = h
        saturation = s
        value = v
        val color = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))
        hex = GameTheme.hex(color)
        change(theme.with(slot, color))
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(slot.label, style = MaterialTheme.typography.titleLarge)
        TouchCanvas("Saturation and brightness", Modifier.fillMaxWidth().height(200.dp), { x, y -> setHsv(hue, x, 1 - y) }) {
            val corner = CornerRadius(16.dp.toPx())
            drawRoundRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f))), cornerRadius = corner)
            drawRoundRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)), cornerRadius = corner)
            handle(Offset(saturation * size.width, (1 - value) * size.height), theme[slot])
        }
        TouchCanvas("Hue", Modifier.fillMaxWidth().height(36.dp), { x, _ -> setHsv(x * 360f, saturation, value) }) {
            drawRoundRect(
                Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) }), cornerRadius = CornerRadius(size.height / 2),
            )
            handle(Offset(hue / 360f * size.width, size.height / 2), Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Swatch(before, Modifier.size(40.dp))
                Text("Before", style = MaterialTheme.typography.bodySmall)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Swatch(theme[slot], Modifier.size(40.dp))
                Text("Now", style = MaterialTheme.typography.bodySmall)
            }
            OutlinedTextField(
                hex,
                { text ->
                    hex = text.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                    if (hex.length == 6) GameTheme.parseHex(hex)?.let { load(it); change(theme.with(slot, it)) }
                },
                Modifier.weight(1f).testTag("hex"), label = { Text("Hex code") }, prefix = { Text("#") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Colors in this theme", color = MaterialTheme.colorScheme.onSurfaceVariant)
            val palette = remember(slot) { theme.colors.values.distinct() }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                palette.forEach { c ->
                    Swatch(c, Modifier.size(38.dp).semantics { contentDescription = "#${GameTheme.hex(c)}" }.clickable { set(c) })
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(close) { Text("Done") }
            QuietButton("Reset to default") { set(theme.original[slot]) }
            PlainButton("Cancel") { change(theme.with(slot, before)); close() }
        }
    }
}

/** Reports touches as 0..1 across and down, following the finger past the edges. */
@Composable
private fun TouchCanvas(label: String, modifier: Modifier, touch: (Float, Float) -> Unit, draw: DrawScope.() -> Unit) {
    val current by rememberUpdatedState(touch)
    Canvas(
        modifier.semantics { contentDescription = label }.pointerInput(Unit) {
            fun send(at: Offset) = current((at.x / size.width).coerceIn(0f, 1f), (at.y / size.height).coerceIn(0f, 1f))
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                send(down.position)
                while (true) {
                    val move = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!move.pressed) break
                    send(move.position)
                    move.consume()
                }
            }
        },
        onDraw = draw,
    )
}

private fun DrawScope.handle(at: Offset, color: Color) {
    val r = 11.dp.toPx()
    val inside = Offset(at.x.coerceIn(r, size.width - r), at.y.coerceIn(r, maxOf(r, size.height - r)))
    drawCircle(Color.Black.copy(alpha = 0.35f), r + 2.dp.toPx(), inside)
    drawCircle(color, r, inside)
    drawCircle(Color.White, r, inside, style = Stroke(3.dp.toPx()))
}
