package com.parth.reverie.core.designsystem.illustrations

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults

/**
 * Editorial crescent moon and subtle star motif drawn purely on Canvas.
 * Designed to avoid loud gradients or generic astrology iconography.
 */
@Composable
fun CelestialCrescentIllustration(
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
) {
    val primaryColor = MaterialTheme.colorScheme.onBackground
    val gold = ReverieThemeDefaults.colors.gold
    val accent = ReverieThemeDefaults.colors.accent
    val border = ReverieThemeDefaults.colors.subtleBorderStrong

    Canvas(
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { },
    ) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w * 0.5f, h * 0.5f)
        val outerRadius = w * 0.41f

        // Soft champagne halo circle behind the crescent
        drawCircle(
            color = accent.copy(alpha = 0.08f),
            radius = outerRadius * 0.96f,
            center = center,
        )

        // Delicate outer orbital arc
        drawCircle(
            color = border.copy(alpha = 0.7f),
            radius = outerRadius,
            center = center,
            style = Stroke(width = 1.2.dp.toPx()),
        )

        // Subtle tilted dashed-feel inner arc
        drawArc(
            color = gold.copy(alpha = 0.55f),
            startAngle = 210f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(center.x - outerRadius * 0.78f, center.y - outerRadius * 0.78f),
            size = androidx.compose.ui.geometry.Size(outerRadius * 1.56f, outerRadius * 1.56f),
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
        )

        // Refined crescent moon built by subtracting an offset inner circle
        val moonRadius = w * 0.22f
        val moonCenter = Offset(center.x - w * 0.02f, center.y + h * 0.01f)
        val outerCircle = Path().apply {
            addOval(Rect(center = moonCenter, radius = moonRadius))
        }
        val cutoutCircle = Path().apply {
            addOval(
                Rect(
                    center = Offset(moonCenter.x + moonRadius * 0.48f, moonCenter.y - moonRadius * 0.22f),
                    radius = moonRadius * 0.86f,
                ),
            )
        }
        val crescent = Path.combine(PathOperation.Difference, outerCircle, cutoutCircle)
        drawPath(path = crescent, color = primaryColor)

        // Delicate four-point stars
        drawFourPointStar(
            center = Offset(center.x + w * 0.16f, center.y - h * 0.13f),
            radius = w * 0.055f,
            color = gold,
        )
        drawFourPointStar(
            center = Offset(center.x + w * 0.24f, center.y + h * 0.12f),
            radius = w * 0.032f,
            color = accent.copy(alpha = 0.85f),
        )
        drawFourPointStar(
            center = Offset(center.x - w * 0.26f, center.y - h * 0.19f),
            radius = w * 0.028f,
            color = gold.copy(alpha = 0.85f),
        )

        // Subtle star pinpoints
        drawCircle(
            color = gold.copy(alpha = 0.7f),
            radius = 2.dp.toPx(),
            center = Offset(center.x + w * 0.04f, center.y - h * 0.27f),
        )
        drawCircle(
            color = accent.copy(alpha = 0.55f),
            radius = 1.6.dp.toPx(),
            center = Offset(center.x - w * 0.29f, center.y + h * 0.14f),
        )
        drawCircle(
            color = primaryColor.copy(alpha = 0.35f),
            radius = 1.4.dp.toPx(),
            center = Offset(center.x + w * 0.29f, center.y - h * 0.03f),
        )
    }
}

/**
 * Minimal orbital star badge used for empty states across tabs.
 */
@Composable
fun MinimalCelestialEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
) {
    val gold = ReverieThemeDefaults.colors.gold
    val accent = ReverieThemeDefaults.colors.accent
    val border = ReverieThemeDefaults.colors.subtleBorderStrong
    val cardFill = ReverieThemeDefaults.colors.cardBackground

    Canvas(
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { },
    ) {
        val w = this.size.width
        val center = Offset(w * 0.5f, w * 0.5f)
        val radius = w * 0.42f

        drawCircle(color = cardFill, radius = radius, center = center)
        drawCircle(
            color = border,
            radius = radius,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawFourPointStar(
            center = center,
            radius = w * 0.16f,
            color = gold,
        )
        drawCircle(
            color = accent.copy(alpha = 0.7f),
            radius = 2.dp.toPx(),
            center = Offset(center.x + w * 0.19f, center.y - w * 0.16f),
        )
        drawCircle(
            color = accent.copy(alpha = 0.45f),
            radius = 1.5.dp.toPx(),
            center = Offset(center.x - w * 0.20f, center.y + w * 0.14f),
        )
    }
}

private fun DrawScope.drawFourPointStar(
    center: Offset,
    radius: Float,
    color: androidx.compose.ui.graphics.Color,
) {
    val inner = radius * 0.24f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + inner * 0.35f, center.y - inner * 0.35f, center.x + radius, center.y)
        quadraticTo(center.x + inner * 0.35f, center.y + inner * 0.35f, center.x, center.y + radius)
        quadraticTo(center.x - inner * 0.35f, center.y + inner * 0.35f, center.x - radius, center.y)
        quadraticTo(center.x - inner * 0.35f, center.y - inner * 0.35f, center.x, center.y - radius)
        close()
    }
    drawPath(path = path, color = color)
}
