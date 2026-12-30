package com.parth.reverie.features.timecapsule.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Pure geometry and layering state for [SealedEnvelopeIllustration].
 * Keeps the emerging letter strictly in front of the opened back flap and
 * prevents top/bottom clipping across all screen sizes and animation frames.
 */
data class EnvelopeFrameGeometry(
    val openProgress: Float,
    val cx: Float,
    val cy: Float,
    val envW: Float,
    val envH: Float,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val flapTipY: Float,
    val isFlapBehindLetter: Boolean,
    val letterVisible: Boolean,
    val letterLiftFraction: Float,
    val sheetLeft: Float,
    val sheetTop: Float,
    val sheetWidth: Float,
    val sheetHeight: Float,
    val sealAlpha: Float,
)

object EnvelopeGeometryCalculator {
    fun compute(width: Float, height: Float, openProgress: Float): EnvelopeFrameGeometry {
        val open = openProgress.coerceIn(0f, 1f)
        // Settle the envelope slightly downward as the flap flips open (0..0.55),
        // then keep it anchored so the letter glides straight up monotonically (0.55..1.0).
        val settle = (open / 0.55f).coerceIn(0f, 1f)
        val closedW = (width * 0.72f).coerceAtMost(height * 1.15f)
        val openW = (width * 0.66f).coerceAtMost(height * 0.86f)
        val envW = lerp(closedW, openW, settle)
        val envH = envW * lerp(0.64f, 0.62f, settle)
        val cx = width / 2f
        val cy = height * lerp(0.53f, 0.66f, settle)
        val left = cx - envW / 2f
        val top = cy - envH / 2f
        val right = cx + envW / 2f
        val bottom = cy + envH / 2f

        // Smooth fold around the top edge (progress 0.5 == flat horizontal line at `top`),
        // so switching draw layer from front -> behind at 0.5 has zero visual jump or flicker.
        val rawFlapTipY = if (open <= 0.5f) {
            val t = open / 0.5f
            lerp(cy + envH * 0.06f, top, t)
        } else {
            val t = (open - 0.5f) / 0.5f
            lerp(top, top - envH * 0.50f, t)
        }
        val minMargin = (height * 0.04f).coerceAtLeast(4f)
        val flapTipY = rawFlapTipY.coerceAtLeast(minMargin)

        // Letter begins emerging right as the flap clears the front face and settles behind.
        val letterLift = ((open - 0.55f) / 0.45f).coerceIn(0f, 1f)
        val letterVisible = open >= 0.50f
        val sheetW = envW * 0.86f
        val sheetH = envH * 0.82f
        val sheetLeft = cx - sheetW / 2f
        val tuckedTop = top + envH * 0.14f
        val emergedTop = (top - envH * 0.36f).coerceAtLeast(flapTipY + envH * 0.08f)
        val sheetTop = lerp(tuckedTop, emergedTop, letterLift)

        // Wax seal fades cleanly before the flap reaches the hinge line.
        val sealAlpha = (1f - (open / 0.42f)).coerceIn(0f, 1f)

        return EnvelopeFrameGeometry(
            openProgress = open,
            cx = cx,
            cy = cy,
            envW = envW,
            envH = envH,
            left = left,
            top = top,
            right = right,
            bottom = bottom,
            flapTipY = flapTipY,
            isFlapBehindLetter = open >= 0.5f,
            letterVisible = letterVisible,
            letterLiftFraction = letterLift,
            sheetLeft = sheetLeft,
            sheetTop = sheetTop,
            sheetWidth = sheetW,
            sheetHeight = sheetH,
            sealAlpha = sealAlpha,
        )
    }

    private fun lerp(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction
}

/**
 * Signature Reverie kraft-champagne envelope illustration:
 * - Soft blush cloud backdrop & delicate sparkle stars
 * - Flanking minimal botanical sprigs
 * - Correct physical depth ordering:
 *     1. Back clouds, sprigs, shadow
 *     2. Opened top flap (when openProgress >= 0.5, behind the letter)
 *     3. Inner envelope back lining
 *     4. Emerging cream letter sheet (strictly in front of back flap & lining)
 *     5. Front triangular pocket folds (left, right, bottom) & lower/side borders
 *     6. Closing top flap & embossed wax seal (when openProgress < 0.5)
 */
@Composable
fun SealedEnvelopeIllustration(
    modifier: Modifier = Modifier,
    height: Dp = 228.dp,
    openProgress: Float = 0f,
    sealStampScale: Float = 1f,
    glowReady: Boolean = false,
) {
    val animatedOpen by animateFloatAsState(
        targetValue = openProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
        label = "envelopeOpen",
    )
    val animatedSeal by animateFloatAsState(
        targetValue = sealStampScale.coerceIn(0.6f, 1.35f),
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "waxSealScale",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val g = EnvelopeGeometryCalculator.compute(w, h, animatedOpen)

            // Soft dreamy blush/peach clouds behind the envelope
            drawCircle(
                color = Color(0xFFF3E2D2).copy(alpha = 0.65f),
                radius = h * 0.42f,
                center = Offset(g.cx - w * 0.28f, g.cy + h * 0.08f),
            )
            drawCircle(
                color = Color(0xFFEED7C3).copy(alpha = 0.55f),
                radius = h * 0.36f,
                center = Offset(g.cx + w * 0.30f, g.cy + h * 0.05f),
            )
            drawCircle(
                color = Color(0xFFF7EADF).copy(alpha = 0.7f),
                radius = h * 0.34f,
                center = Offset(g.cx, g.cy - h * 0.16f),
            )

            // Subtle ambient glow when capsule is ready to open
            if (glowReady) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFD8B77C).copy(alpha = 0.38f), Color.Transparent),
                        center = Offset(g.cx, g.cy),
                        radius = h * 0.56f,
                    ),
                    radius = h * 0.56f,
                    center = Offset(g.cx, g.cy),
                )
            }

            // Minimal flanking botanical twigs
            drawBotanicalSprig(
                base = Offset(g.left - g.envW * 0.03f, g.bottom - g.envH * 0.08f),
                direction = -1f,
                scale = g.envH * 0.76f,
            )
            drawBotanicalSprig(
                base = Offset(g.right + g.envW * 0.03f, g.bottom - g.envH * 0.08f),
                direction = 1f,
                scale = g.envH * 0.76f,
            )

            // Soft grounded shadow beneath the envelope
            drawRoundRect(
                color = Color(0xFF7B6251).copy(alpha = 0.16f),
                topLeft = Offset(g.left + 6.dp.toPx(), g.top + 10.dp.toPx()),
                size = Size((g.envW - 12.dp.toPx()).coerceAtLeast(0f), g.envH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            )

            val topFlapPath = Path().apply {
                moveTo(g.left, g.top)
                lineTo(g.cx, g.flapTipY)
                lineTo(g.right, g.top)
                close()
            }

            // Layer 2: When flipped past the top hinge (>= 0.5), the top flap is now BEHIND the letter
            if (g.isFlapBehindLetter) {
                drawPath(
                    path = topFlapPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFD8BE9E), Color(0xFFEBD9C5)),
                        startY = g.flapTipY,
                        endY = g.top,
                    ),
                )
                drawPath(
                    path = topFlapPath,
                    color = Color(0xFFC2A284).copy(alpha = 0.6f),
                    style = Stroke(width = 0.9.dp.toPx()),
                )
            }

            // Layer 3: Inner warm ivory envelope back lining
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFE7D3BE), Color(0xFFDDC3A9)),
                    startY = g.top,
                    endY = g.bottom,
                ),
                topLeft = Offset(g.left, g.top),
                size = Size(g.envW, g.envH),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
            )

            // Layer 4: Emerging cream letter sheet (strictly IN FRONT of back flap & lining,
            // tucked neatly behind the front triangular pocket folds).
            if (g.letterVisible) {
                // Clip strictly above the bottom edge of the envelope so the letter never leaks out the bottom
                clipRect(top = 0f, bottom = g.bottom - 2.dp.toPx(), left = 0f, right = w) {
                    // Subtle soft drop shadow cast by the letter onto the open back flap
                    drawRoundRect(
                        color = Color(0xFF5D4634).copy(alpha = 0.14f * g.letterLiftFraction),
                        topLeft = Offset(g.sheetLeft + 1.dp.toPx(), g.sheetTop + 3.dp.toPx()),
                        size = Size(g.sheetWidth, g.sheetHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                    drawRoundRect(
                        color = Color(0xFFFFFCF7),
                        topLeft = Offset(g.sheetLeft, g.sheetTop),
                        size = Size(g.sheetWidth, g.sheetHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                    drawRoundRect(
                        color = Color(0xFFDECBB6),
                        topLeft = Offset(g.sheetLeft, g.sheetTop),
                        size = Size(g.sheetWidth, g.sheetHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    // Delicate editorial heading accent & faint calligraphy lines on the letter
                    val lineAlpha = (0.35f + 0.45f * g.letterLiftFraction).coerceIn(0f, 0.85f)
                    drawLine(
                        color = Color(0xFFD8B77C).copy(alpha = lineAlpha),
                        start = Offset(g.sheetLeft + g.sheetWidth * 0.14f, g.sheetTop + g.sheetHeight * 0.20f),
                        end = Offset(g.sheetLeft + g.sheetWidth * 0.36f, g.sheetTop + g.sheetHeight * 0.20f),
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    val lineColor = Color(0xFFBFA892).copy(alpha = 0.65f * g.letterLiftFraction)
                    for (i in 0..3) {
                        val y = g.sheetTop + g.sheetHeight * (0.33f + i * 0.12f)
                        if (y < g.top + g.envH * 0.50f) {
                            drawLine(
                                color = lineColor,
                                start = Offset(g.sheetLeft + g.sheetWidth * 0.14f, y),
                                end = Offset(g.sheetLeft + g.sheetWidth * (if (i == 3) 0.54f else 0.86f), y),
                                strokeWidth = 1.35.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
            }

            // Layer 5: Front pocket (left, right, and bottom triangular folds)
            val pocketMeetY = g.cy + g.envH * 0.04f
            val leftFold = Path().apply {
                moveTo(g.left, g.top)
                lineTo(g.cx, pocketMeetY)
                lineTo(g.left, g.bottom)
                close()
            }
            drawPath(
                path = leftFold,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFEBD9C5), Color(0xFFDFC7AE)),
                    start = Offset(g.left, g.top),
                    end = Offset(g.cx, g.bottom),
                ),
            )

            val rightFold = Path().apply {
                moveTo(g.right, g.top)
                lineTo(g.cx, pocketMeetY)
                lineTo(g.right, g.bottom)
                close()
            }
            drawPath(
                path = rightFold,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFE9D5BF), Color(0xFFDBC1A7)),
                    start = Offset(g.right, g.top),
                    end = Offset(g.cx, g.bottom),
                ),
            )

            val bottomFold = Path().apply {
                moveTo(g.left, g.bottom)
                lineTo(g.cx, g.cy - g.envH * 0.04f)
                lineTo(g.right, g.bottom)
                close()
            }
            drawPath(
                path = bottomFold,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFF0DFCE), Color(0xFFE4CCB3)),
                    startY = g.cy,
                    endY = g.bottom,
                ),
            )

            val seamColor = Color(0xFFC4A588).copy(alpha = 0.55f)
            drawLine(seamColor, Offset(g.left, g.bottom), Offset(g.cx, g.cy - g.envH * 0.04f), 0.9.dp.toPx())
            drawLine(seamColor, Offset(g.right, g.bottom), Offset(g.cx, g.cy - g.envH * 0.04f), 0.9.dp.toPx())

            // Outer left, bottom, and right kraft borders (never slices across the open top lip when letter emerges)
            val borderColor = Color(0xFFC8AC91).copy(alpha = 0.7f)
            val borderStroke = 1.dp.toPx()
            drawLine(borderColor, Offset(g.left, g.top), Offset(g.left, g.bottom), borderStroke)
            drawLine(borderColor, Offset(g.left, g.bottom), Offset(g.right, g.bottom), borderStroke)
            drawLine(borderColor, Offset(g.right, g.top), Offset(g.right, g.bottom), borderStroke)

            // Layer 6: While still closing/opening in front (< 0.5), draw top flap in front of pocket
            if (!g.isFlapBehindLetter) {
                val flapShadowOffset = (1f - (g.openProgress / 0.5f).coerceIn(0f, 1f)) * 4.dp.toPx()
                val flapShadow = Path().apply {
                    moveTo(g.left + 4.dp.toPx(), g.top + flapShadowOffset)
                    lineTo(g.cx, g.flapTipY + flapShadowOffset + 2.dp.toPx())
                    lineTo(g.right - 4.dp.toPx(), g.top + flapShadowOffset)
                    close()
                }
                drawPath(
                    path = flapShadow,
                    color = Color(0xFF6B4F3B).copy(alpha = 0.14f * g.sealAlpha),
                )
                drawPath(
                    path = topFlapPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFF5E6D5), Color(0xFFE7CEB4)),
                        startY = g.top,
                        endY = g.flapTipY.coerceAtLeast(g.top + 1f),
                    ),
                )
                drawPath(
                    path = topFlapPath,
                    color = Color(0xFFC6A98D).copy(alpha = 0.65f),
                    style = Stroke(width = 0.9.dp.toPx()),
                )
                drawLine(borderColor, Offset(g.left, g.top), Offset(g.right, g.top), borderStroke)
            }

            // Embossed deep terracotta-burgundy wax seal with delicate star stamp
            if (g.sealAlpha > 0.02f) {
                val sealCenter = Offset(g.cx, g.cy + g.envH * 0.03f)
                val baseRadius = g.envH * 0.19f
                withTransform({
                    scale(scaleX = animatedSeal, scaleY = animatedSeal, pivot = sealCenter)
                }) {
                    drawCircle(
                        color = Color(0xFF4A2013).copy(alpha = 0.28f * g.sealAlpha),
                        radius = baseRadius * 1.07f,
                        center = Offset(sealCenter.x + 1.dp.toPx(), sealCenter.y + 3.dp.toPx()),
                    )
                    drawOrganicWaxSeal(
                        center = sealCenter,
                        radius = baseRadius * 1.06f,
                        color = Color(0xFF8C412A).copy(alpha = g.sealAlpha),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFB16042).copy(alpha = g.sealAlpha),
                                Color(0xFF833A25).copy(alpha = g.sealAlpha),
                                Color(0xFF6A2A19).copy(alpha = g.sealAlpha),
                            ),
                            center = Offset(sealCenter.x - baseRadius * 0.25f, sealCenter.y - baseRadius * 0.25f),
                            radius = baseRadius * 1.2f,
                        ),
                        radius = baseRadius * 0.96f,
                        center = sealCenter,
                    )
                    drawCircle(
                        color = Color(0xFF602415).copy(alpha = 0.65f * g.sealAlpha),
                        radius = baseRadius * 0.72f,
                        center = sealCenter,
                        style = Stroke(width = 1.4.dp.toPx()),
                    )
                    drawCircle(
                        color = Color(0xFFD69072).copy(alpha = 0.45f * g.sealAlpha),
                        radius = baseRadius * 0.70f,
                        center = Offset(sealCenter.x - 0.6.dp.toPx(), sealCenter.y - 0.6.dp.toPx()),
                        style = Stroke(width = 0.9.dp.toPx()),
                    )
                    drawEnvelopeStar(
                        center = sealCenter,
                        radius = baseRadius * 0.46f,
                        color = Color(0xFFE3B198).copy(alpha = 0.85f * g.sealAlpha),
                    )
                    drawEnvelopeStar(
                        center = sealCenter,
                        radius = baseRadius * 0.28f,
                        color = Color(0xFF602415).copy(alpha = 0.55f * g.sealAlpha),
                        rotated = true,
                    )
                }
            }

            // Delicate floating stars around the envelope
            drawEnvelopeStar(
                Offset(g.cx - g.envW * 0.48f, g.top - h * 0.04f),
                4.5.dp.toPx(),
                Color(0xFF6E5C4E).copy(alpha = 0.55f),
            )
            drawEnvelopeStar(
                Offset(g.cx + g.envW * 0.49f, g.top + h * 0.02f),
                3.8.dp.toPx(),
                Color(0xFFC99572).copy(alpha = 0.7f),
            )
            drawCircle(
                Color(0xFFD8B77C).copy(alpha = 0.65f),
                1.8.dp.toPx(),
                Offset(g.cx + g.envW * 0.38f, (g.top - h * 0.08f).coerceAtLeast(8.dp.toPx())),
            )
            drawCircle(
                Color(0xFF81766D).copy(alpha = 0.45f),
                1.5.dp.toPx(),
                Offset(g.cx - g.envW * 0.36f, (g.top - h * 0.04f).coerceAtLeast(10.dp.toPx())),
            )
        }
    }
}

private fun DrawScope.drawOrganicWaxSeal(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val path = Path()
    val steps = 28
    for (i in 0 until steps) {
        val angle = (i.toDouble() / steps) * (Math.PI * 2.0)
        val wobble = 1.0 + 0.055 * kotlin.math.sin(angle * 5.0) + 0.035 * kotlin.math.cos(angle * 3.0)
        val r = radius * wobble.toFloat()
        val x = center.x + (kotlin.math.cos(angle) * r).toFloat()
        val y = center.y + (kotlin.math.sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

private fun DrawScope.drawBotanicalSprig(
    base: Offset,
    direction: Float,
    scale: Float,
) {
    val stemColor = Color(0xFF6A5745).copy(alpha = 0.72f)
    val leafColor = Color(0xFF8C735B).copy(alpha = 0.62f)
    val tip = Offset(base.x + direction * scale * 0.16f, base.y - scale * 0.85f)
    val ctrl = Offset(base.x + direction * scale * 0.24f, base.y - scale * 0.45f)

    val stem = Path().apply {
        moveTo(base.x, base.y)
        quadraticTo(ctrl.x, ctrl.y, tip.x, tip.y)
    }
    drawPath(stem, stemColor, style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round))

    val leafPositions = listOf(0.22f, 0.40f, 0.58f, 0.76f)
    leafPositions.forEachIndexed { idx, t ->
        val px = (1 - t) * (1 - t) * base.x + 2 * (1 - t) * t * ctrl.x + t * t * tip.x
        val py = (1 - t) * (1 - t) * base.y + 2 * (1 - t) * t * ctrl.y + t * t * tip.y
        val side = if (idx % 2 == 0) direction else -direction
        val leafLen = scale * (0.14f - idx * 0.015f)
        val leafEnd = Offset(px + side * leafLen, py - leafLen * 0.72f)
        val leafPath = Path().apply {
            moveTo(px, py)
            quadraticTo(px + side * leafLen * 0.35f, py - leafLen * 0.95f, leafEnd.x, leafEnd.y)
            quadraticTo(px + side * leafLen * 0.85f, py - leafLen * 0.20f, px, py)
            close()
        }
        drawPath(leafPath, leafColor)
    }
}

private fun DrawScope.drawEnvelopeStar(
    center: Offset,
    radius: Float,
    color: Color,
    rotated: Boolean = false,
) {
    val path = Path()
    val pts = 8
    val inner = radius * 0.26f
    val rotOffset = if (rotated) Math.PI / 4.0 else 0.0
    for (i in 0 until pts) {
        val angle = rotOffset + (i.toDouble() / pts) * (Math.PI * 2.0) - Math.PI / 2.0
        val r = if (i % 2 == 0) radius else inner
        val x = center.x + (kotlin.math.cos(angle) * r).toFloat()
        val y = center.y + (kotlin.math.sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}
