package dev.voidcore.voidblocks.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import dev.voidcore.voidblocks.R
import dev.voidcore.voidblocks.data.Dial
import dev.voidcore.voidblocks.data.GameTheme
import dev.voidcore.voidblocks.data.Slot

@OptIn(ExperimentalTextApi::class)
val Fredoka = FontFamily(
    listOf(400, 500, 600, 700).map {
        Font(R.font.fredoka, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
    }
)

private val FredokaType = Typography().run {
    fun TextStyle.f(weight: Int = 500) = copy(fontFamily = Fredoka, fontWeight = FontWeight(weight))
    Typography(
        displayLarge.f(), displayMedium.f(), displaySmall.f(),
        headlineLarge.f(600), headlineMedium.f(600), headlineSmall.f(600),
        titleLarge.f(600), titleMedium.f(600), titleSmall.f(600),
        bodyLarge.f(), bodyMedium.f(), bodySmall.f(400),
        labelLarge.f(600), labelMedium.f(), labelSmall.f(),
    )
}

private fun contrast(a: Color, b: Color): Float {
    val x = a.luminance() + 0.05f
    val y = b.luminance() + 0.05f
    return maxOf(x, y) / minOf(x, y)
}

/**
 * [color], unless it would vanish against [on]. Used in menus only, so that no choice of colors
 * can ever lock you out of the screen that changes them back.
 */
fun readable(color: Color, on: Color, minimum: Float = 2.6f): Color = when {
    contrast(color, on) >= minimum -> color
    contrast(Color.White, on) >= contrast(Color.Black, on) -> Color.White
    else -> Color(0xFF15151C)
}

/** Styles every Material control from the player's own colors, in Fredoka. */
@Composable
fun GameMaterial(theme: GameTheme, content: @Composable () -> Unit) {
    val panel = theme[Slot.PANEL]
    val text = readable(theme[Slot.TEXT], panel)
    val button = theme[Slot.BUTTON]
    val raised = lerp(panel, text, 0.09f)
    val quiet = lerp(panel, text, 0.75f)
    val accent = readable(button, panel, 1.35f)
    val scheme = darkColorScheme(
        primary = accent,
        onPrimary = readable(theme[Slot.BUTTON_TEXT], accent, 2f),
        secondaryContainer = accent,
        onSecondaryContainer = readable(theme[Slot.BUTTON_TEXT], accent, 2f),
        background = panel, onBackground = text,
        surface = panel, onSurface = text,
        surfaceVariant = raised, onSurfaceVariant = quiet,
        surfaceContainer = raised, surfaceContainerLow = raised, surfaceContainerHigh = raised,
        surfaceContainerHighest = lerp(panel, text, 0.16f),
        outline = lerp(panel, text, 0.45f), outlineVariant = lerp(panel, text, 0.2f),
        error = readable(Color(0xFFE5484D), panel, 1.8f),
    )
    MaterialTheme(colorScheme = scheme, typography = FredokaType, content = content)
}

/** Draws one block filling a [size] square whose corner is at [at]. */
fun DrawScope.drawBlock(at: Offset, size: Float, color: Color, theme: GameTheme) {
    val inset = theme[Dial.SPACING] * size / 2
    val rect = Rect(at + Offset(inset, inset), Size(size - 2 * inset, size - 2 * inset))
    val radius = theme[Dial.CORNERS] * rect.width
    val shape = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(radius))) }
    drawPath(shape, color)

    val edge = theme[Dial.BEVEL] * rect.width
    if (edge > 0.5f) {
        val inner = rect.deflate(edge)
        fun side(tint: Color, amount: Float, points: List<Offset>) {
            val path = Path().apply {
                points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
                close()
            }
            drawPath(Path().apply { op(path, shape, PathOperation.Intersect) }, lerp(color, tint, amount))
        }
        side(Color.White, 0.45f, listOf(rect.topLeft, rect.topRight, inner.topRight, inner.topLeft))
        side(Color.White, 0.18f, listOf(rect.topLeft, inner.topLeft, inner.bottomLeft, rect.bottomLeft))
        side(Color.Black, 0.16f, listOf(rect.topRight, rect.bottomRight, inner.bottomRight, inner.topRight))
        side(Color.Black, 0.34f, listOf(rect.bottomLeft, inner.bottomLeft, inner.bottomRight, rect.bottomRight))
        drawRoundRect(color, inner.topLeft, inner.size, CornerRadius((radius - edge / 2).coerceAtLeast(0f)))
    }
    val line = theme[Dial.OUTLINE] * size
    if (line > 0.3f) {
        val r = rect.deflate(line / 2)
        drawRoundRect(
            theme[Slot.OUTLINE], r.topLeft, r.size,
            CornerRadius((radius - line / 2).coerceAtLeast(0f)), Stroke(line),
        )
    }
}

/** Blocks painted once and reused, so drawing a full board every frame stays cheap. */
class BlockImages(private val theme: GameTheme, size: Float) {
    private val px = size.toInt().coerceAtLeast(1)
    private val images = arrayOfNulls<ImageBitmap>(8)

    operator fun get(color: Int): ImageBitmap = images[color] ?: ImageBitmap(px, px).also { image ->
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(px.toFloat(), px.toFloat())) {
            drawBlock(Offset.Zero, px.toFloat(), theme.block(color), theme)
        }
        images[color] = image
    }
}
