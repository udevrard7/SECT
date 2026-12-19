package com.sect.mobile.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.px
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.tokens.SectColors
import com.sect.mobile.shared.designsystem.tokens.SectSpacing

/**
 * SECT Kente Divider — Bandeau décoratif signature africaine
 *
 * Inspiré du tissu Kente (Ghana) : bandes géométriques colorées.
 * Utilisé comme séparateur de sections majeures, header/footer d'écrans.
 *
 * Variantes :
 * - Horizontal (défaut) : 3 bandes fines
 * - Vertical : pour séparateurs latéraux
 * - Pattern : losanges, chevrons, zigzag
 */
@Composable
fun KenteDivider(
    modifier: Modifier = Modifier,
    thickness: androidx.compose.ui.unit.Dp = sectSpacing().KenteDividerThickness,
    pattern: KentePattern = KentePattern.Stripes,
    colors: List<Color> = listOf(
        sectColors().KentePrimary,
        sectColors().KenteSecondary,
        sectColors().KenteTertiary,
        sectColors().KenteQuaternary,
    ),
    vertical: Boolean = false,
) {
    val spacing = sectSpacing()

    if (vertical) {
        Box(
            modifier = modifier
                .width(thickness)
                .fillMaxHeight()
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawKenteVertical(it.size, colors, pattern, thickness.toPx())
            }
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(thickness)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawKenteHorizontal(it.size, colors, pattern, thickness.toPx())
            }
        }
    }
}

private fun ComposeCanvas.drawKenteHorizontal(
    size: Size,
    colors: List<Color>,
    pattern: KentePattern,
    thickness: Float,
) {
    when (pattern) {
        KentePattern.Stripes -> drawStripesHorizontal(size, colors, thickness)
        KentePattern.Diamonds -> drawDiamondsHorizontal(size, colors, thickness)
        KentePattern.Chevrons -> drawChevronsHorizontal(size, colors, thickness)
        KentePattern.ZigZag -> drawZigZagHorizontal(size, colors, thickness)
        KentePattern.Blocks -> drawBlocksHorizontal(size, colors, thickness)
    }
}

private fun ComposeCanvas.drawKenteVertical(
    size: Size,
    colors: List<Color>,
    pattern: KentePattern,
    thickness: Float,
) {
    when (pattern) {
        KentePattern.Stripes -> drawStripesVertical(size, colors, thickness)
        KentePattern.Diamonds -> drawDiamondsVertical(size, colors, thickness)
        KentePattern.Chevrons -> drawChevronsVertical(size, colors, thickness)
        KentePattern.ZigZag -> drawZigZagVertical(size, colors, thickness)
        KentePattern.Blocks -> drawBlocksVertical(size, colors, thickness)
    }
}

// ═══════════════════════════════════════════════════════════════
// PATTERNS — Implémentations
// ═══════════════════════════════════════════════════════════════

private fun ComposeCanvas.drawStripesHorizontal(size: Size, colors: List<Color>, thickness: Float) {
    val stripeHeight = thickness / colors.size
    colors.forEachIndexed { index, color ->
        drawRect(
            color = color,
            topLeft = Offset(0f, index * stripeHeight),
            size = Size(size.width, stripeHeight),
        )
    }
}

private fun ComposeCanvas.drawStripesVertical(size: Size, colors: List<Color>, thickness: Float) {
    val stripeWidth = thickness / colors.size
    colors.forEachIndexed { index, color ->
        drawRect(
            color = color,
            topLeft = Offset(index * stripeWidth, 0f),
            size = Size(stripeWidth, size.height),
        )
    }
}

private fun ComposeCanvas.drawDiamondsHorizontal(size: Size, colors: List<Color>, thickness: Float) {
    val diamondSize = thickness * 2
    val spacing = diamondSize * 1.5
    val rows = 2

    for (row in 0 until rows) {
        val yOffset = (thickness - diamondSize) / 2 + row * (thickness / rows)
        var x = -diamondSize

        while (x < size.width + diamondSize) {
            val colorIndex = ((x / spacing + row) % colors.size).toInt()
            val color = colors[colorIndex]

            val path = Path().apply {
                moveTo(x + diamondSize / 2, yOffset)
                lineTo(x + diamondSize, yOffset + diamondSize / 2)
                lineTo(x + diamondSize / 2, yOffset + diamondSize)
                lineTo(x, yOffset + diamondSize / 2)
                close()
            }
            drawPath(path, color)
            x += spacing
        }
    }
}

private fun ComposeCanvas.drawDiamondsVertical(size: Size, colors: List<Color>, thickness: Float) {
    val diamondSize = thickness * 2
    val spacing = diamondSize * 1.5
    val cols = 2

    for (col in 0 until cols) {
        val xOffset = (thickness - diamondSize) / 2 + col * (thickness / cols)
        var y = -diamondSize

        while (y < size.height + diamondSize) {
            val colorIndex = ((y / spacing + col) % colors.size).toInt()
            val color = colors[colorIndex]

            val path = Path().apply {
                moveTo(xOffset + diamondSize / 2, y)
                lineTo(xOffset + diamondSize, y + diamondSize / 2)
                lineTo(xOffset + diamondSize / 2, y + diamondSize)
                lineTo(xOffset, y + diamondSize / 2)
                close()
            }
            drawPath(path, color)
            y += spacing
        }
    }
}

private fun ComposeCanvas.drawChevronsHorizontal(size: Size, colors: List<Color>, thickness: Float) {
    val chevronHeight = thickness
    val chevronWidth = thickness * 2
    val spacing = chevronWidth * 1.2

    var x = -chevronWidth
    while (x < size.width + chevronWidth) {
        val colorIndex = ((x / spacing) % colors.size).toInt()
        val color = colors[colorIndex]

        val path = Path().apply {
            moveTo(x, 0f)
            lineTo(x + chevronWidth / 2, thickness / 2)
            lineTo(x, thickness)
            lineTo(x + chevronWidth / 4, thickness / 2)
            close()
        }
        drawPath(path, color)
        x += spacing
    }
}

private fun ComposeCanvas.drawChevronsVertical(size: Size, colors: List<Color>, thickness: Float) {
    val chevronWidth = thickness
    val chevronHeight = thickness * 2
    val spacing = chevronHeight * 1.2

    var y = -chevronHeight
    while (y < size.height + chevronHeight) {
        val colorIndex = ((y / spacing) % colors.size).toInt()
        val color = colors[colorIndex]

        val path = Path().apply {
            moveTo(0f, y)
            lineTo(thickness / 2, y + chevronHeight / 2)
            lineTo(0f, y + chevronHeight)
            lineTo(thickness / 4, y + chevronHeight / 2)
            close()
        }
        drawPath(path, color)
        y += spacing
    }
}

private fun ComposeCanvas.drawZigZagHorizontal(size: Size, colors: List<Color>, thickness: Float) {
    val amplitude = thickness / 2
    val wavelength = thickness * 3
    val points = 20

    for (i in 0 until colors.size) {
        val color = colors[i]
        val path = Path().apply {
            moveTo(0f, thickness / 2 + (i - colors.size / 2) * amplitude / colors.size)
            for (step in 0..points) {
                val x = size.width * step / points
                val y = thickness / 2 + amplitude * kotlin.math.sin(2 * kotlin.math.PI * x / wavelength + i)
                lineTo(x, y)
            }
            lineTo(size.width, thickness)
            lineTo(0f, thickness)
            close()
        }
        drawPath(path, color.copy(alpha = 0.3f))
    }
}

private fun ComposeCanvas.drawZigZagVertical(size: Size, colors: List<Color>, thickness: Float) {
    val amplitude = thickness / 2
    val wavelength = thickness * 3
    val points = 20

    for (i in 0 until colors.size) {
        val color = colors[i]
        val path = Path().apply {
            moveTo(thickness / 2 + (i - colors.size / 2) * amplitude / colors.size, 0f)
            for (step in 0..points) {
                val y = size.height * step / points
                val x = thickness / 2 + amplitude * kotlin.math.sin(2 * kotlin.math.PI * y / wavelength + i)
                lineTo(x, y)
            }
            lineTo(thickness, size.height)
            lineTo(thickness, 0f)
            close()
        }
        drawPath(path, color.copy(alpha = 0.3f))
    }
}

private fun ComposeCanvas.drawBlocksHorizontal(size: Size, colors: List<Color>, thickness: Float) {
    val blockWidth = thickness * 4
    val blockHeight = thickness
    var x = 0f
    var colorIndex = 0

    while (x < size.width) {
        val color = colors[colorIndex % colors.size]
        drawRect(
            color = color,
            topLeft = Offset(x, 0f),
            size = Size(blockWidth.min(size.width - x), blockHeight),
        )
        x += blockWidth
        colorIndex++
    }
}

private fun ComposeCanvas.drawBlocksVertical(size: Size, colors: List<Color>, thickness: Float) {
    val blockWidth = thickness
    val blockHeight = thickness * 4
    var y = 0f
    var colorIndex = 0

    while (y < size.height) {
        val color = colors[colorIndex % colors.size]
        drawRect(
            color = color,
            topLeft = Offset(0f, y),
            size = Size(blockWidth, blockHeight.min(size.height - y)),
        )
        y += blockHeight
        colorIndex++
    }
}

// ═══════════════════════════════════════════════════════════════
// ENUMS & PREVIEW
// ═══════════════════════════════════════════════════════════════

enum class KentePattern {
    Stripes,    // Bandes horizontales simples
    Diamonds,   // Losanges (traditionnel Kente)
    Chevrons,   // Chevrons
    ZigZag,     // Zigzag ondulant
    Blocks,     // Blocs colorés
}

@Composable
fun KenteDividerPreview() {
    androidx.compose.foundation.layout.Column(
        modifier = Modifier.padding(spacing.ScreenPadding),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spacing.GapLg)
    ) {
        androidx.compose.foundation.layout.Text("Stripes", style = sectTypography().LabelMedium)
        KenteDivider(pattern = KentePattern.Stripes)

        androidx.compose.foundation.layout.Text("Diamonds", style = sectTypography().LabelMedium)
        KenteDivider(pattern = KentePattern.Diamonds)

        androidx.compose.foundation.layout.Text("Chevrons", style = sectTypography().LabelMedium)
        KenteDivider(pattern = KentePattern.Chevrons)

        androidx.compose.foundation.layout.Text("ZigZag", style = sectTypography().LabelMedium)
        KenteDivider(pattern = KentePattern.ZigZag)

        androidx.compose.foundation.layout.Text("Blocks", style = sectTypography().LabelMedium)
        KenteDivider(pattern = KentePattern.Blocks)

        androidx.compose.foundation.layout.Text("Vertical Stripes", style = sectTypography().LabelMedium)
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.height(100.dp),
            horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
        ) {
            KenteDivider(pattern = KentePattern.Stripes, vertical = true, modifier = Modifier.width(6.dp))
            KenteDivider(pattern = KentePattern.Diamonds, vertical = true, modifier = Modifier.width(6.dp))
            KenteDivider(pattern = KentePattern.Chevrons, vertical = true, modifier = Modifier.width(6.dp))
        }
    }
}