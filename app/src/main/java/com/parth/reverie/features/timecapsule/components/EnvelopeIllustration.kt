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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Signature Reverie kraft-champagne envelope illustration matching the editorial collage:
 * - Soft blush cloud backdrop & delicate sparkle stars
 * - Flanking minimal botanical sprigs
 * - Textured warm paper envelope folds with soft contact shadow
 * - Deep terracotta embossed wax seal stamped with a compass star
 * - Smooth animated sealing settle (sealScale) and opening flap reveal (openProgress 0f -> 1f)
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
            val cx = w / 2f
            val cy = h * 0.54f

            // Soft dreamy blush/peach clouds behind the envelope
            drawCircle(
                color = Color(0xFFF3E2D2).copy(alpha = 0.65f),
                radius = h * 0.42f,
                center = Offset(cx - w * 0.28f, cy + h * 0.14f),
            )
            drawCircle(
                color = Color(0xFFEED7C3).copy(alpha = 0.55f),
                radius = h * 0.36f,
                center = Offset(cx + w * 0.30f, cy + h * 0.10f),
            )
            drawCircle(
                color = Color(0xFFF7EADF).copy(alpha = 0.7f),
                radius = h * 0.34f,
                center = Offset(cx, cy - h * 0.12f),
            )

            // Subtle ambient glow when capsule is ready to open
            if (glowReady) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFD8B77C).copy(alpha = 0.38f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = h * 0.58f,
                    ),
                    radius = h * 0.58f,
                    center = Offset(cx, cy),
                )
            }

            // Envelope dimensions (classic 1.56:1 stationary proportion)
            val envW = (w * 0.72f).coerceAtMost(h * 1.48f)
            val envH = envW * 0.64f
            val left = cx - envW / 2f
            val top = cy - envH / 2f
            val right = cx + envW / 2f
            val bottom = cy + envH / 2f

            // Minimal flanking botanical twigs matching the reference screen
            drawBotanicalSprig(
                base = Offset(left - envW * 0.03f, bottom - envH * 0.08f),
                direction = -1f,
                scale = envH * 0.78f,
            )
            drawBotanicalSprig(
                base = Offset(right + envW * 0.03f, bottom - envH * 0.08f),
                direction = 1f,
                scale = envH * 0.78f,
            )

            // Soft grounded shadow beneath the envelope
            drawRoundRect(
                color = Color(0xFF7B6251).copy(alpha = 0.16f),
                topLeft = Offset(left + 6.dp.toPx(), top + 12.dp.toPx()),
                size = Size(envW - 12.dp.toPx(), envH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            )

            // Inner warm ivory back lining
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFE7D3BE), Color(0xFFDDC3A9)),
                    startY = top,
                    endY = bottom,
                ),
                topLeft = Offset(left, top),
                size = Size(envW, envH),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
            )

            // Sliding cream letter sheet emerging when unlocked (openProgress > 0.25)
            if (animatedOpen > 0.02f) {
                val liftFraction = ((animatedOpen - 0.18f) / 0.82f).coerceIn(0f, 1f)
                val sheetW = envW * 0.86f
                val sheetH = envH * 0.76f
                val sheetLeft = cx - sheetW / 2f
                val sheetTop = top + envH * 0.14f - (envH * 0.44f * liftFraction)
                drawRoundRect(
                    color = Color(0xFFFFFBF6),
                    topLeft = Offset(sheetLeft, sheetTop),
                    size = Size(sheetW, sheetH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
                drawRoundRect(
                    color = Color(0xFFE3D2BF),
                    topLeft = Offset(sheetLeft, sheetTop),
                    size = Size(sheetW, sheetH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    style = Stroke(width = 0.9.dp.toPx()),
                )
                // Delicate faint calligraphy hint lines on the emerging letter
                val lineColor = Color(0xFFCBB6A2).copy(alpha = 0.55f * liftFraction)
                for (i in 0..2) {
                    val y = sheetTop + sheetH * (0.28f + i * 0.16f)
                    drawLine(
                        color = lineColor,
                        start = Offset(sheetLeft + sheetW * 0.16f, y),
                        end = Offset(sheetLeft + sheetW * (if (i == 2) 0.58f else 0.84f), y),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Left and right triangular envelope side folds
            val leftFold = Path().apply {
                moveTo(left, top)
                lineTo(cx, cy + envH * 0.04f)
                lineTo(left, bottom)
                close()
            }
            drawPath(
                path = leftFold,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFEBD9C5), Color(0xFFDFC7AE)),
                    start = Offset(left, top),
                    end = Offset(cx, bottom),
                ),
            )

            val rightFold = Path().apply {
                moveTo(right, top)
                lineTo(cx, cy + envH * 0.04f)
                lineTo(right, bottom)
                close()
            }
            drawPath(
                path = rightFold,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFE9D5BF), Color(0xFFDBC1A7)),
                    start = Offset(right, top),
                    end = Offset(cx, bottom),
                ),
            )

            // Bottom fold triangle
            val bottomFold = Path().apply {
                moveTo(left, bottom)
                lineTo(cx, cy - envH * 0.04f)
                lineTo(right, bottom)
                close()
            }
            drawPath(
                path = bottomFold,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFF0DFCE), Color(0xFFE4CCB3)),
                    startY = cy,
                    endY = bottom,
                ),
            )

            // Delicate hairline seam borders on side & bottom folds
            val seamColor = Color(0xFFC4A588).copy(alpha = 0.55f)
            drawLine(seamColor, Offset(left, bottom), Offset(cx, cy - envH * 0.04f), 0.9.dp.toPx())
            drawLine(seamColor, Offset(right, bottom), Offset(cx, cy - envH * 0.04f), 0.9.dp.toPx())

            // Top triangular flap: folds upward smoothly as animatedOpen moves 0 -> 1
            val flapTipY = (cy + envH * 0.06f) - (envH * 0.98f * animatedOpen)
            val flapShadowOffset = (1f - animatedOpen) * 4.dp.toPx()
            val flapShadow = Path().apply {
                moveTo(left + 4.dp.toPx(), top + flapShadowOffset)
                lineTo(cx, flapTipY + flapShadowOffset + 2.dp.toPx())
                lineTo(right - 4.dp.toPx(), top + flapShadowOffset)
                close()
            }
            drawPath(
                path = flapShadow,
                color = Color(0xFF6B4F3B).copy(alpha = 0.14f * (1f - animatedOpen)),
            )

            val topFlap = Path().apply {
                moveTo(left, top)
                lineTo(cx, flapTipY)
                lineTo(right, top)
                close()
            }
            drawPath(
                path = topFlap,
                brush = Brush.verticalGradient(
                    colors = if (animatedOpen < 0.5f) {
                        listOf(Color(0xFFF5E6D5), Color(0xFFE7CEB4))
                    } else {
                        listOf(Color(0xFFDFC7AE), Color(0xFFEAD7C3))
                    },
                    startY = top.coerceAtMost(flapTipY),
                    endY = top.coerceAtLeast(flapTipY),
                ),
            )
            drawPath(
                path = topFlap,
                color = Color(0xFFC6A98D).copy(alpha = 0.65f),
                style = Stroke(width = 0.9.dp.toPx()),
            )

            // Outer kraft envelope crisp border
            drawRoundRect(
                color = Color(0xFFC8AC91).copy(alpha = 0.65f),
                topLeft = Offset(left, top),
                size = Size(envW, envH),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )

            // Embossed deep terracotta-burgundy wax seal with delicate star stamp
            val sealAlpha = (1f - (animatedOpen * 1.9f)).coerceIn(0f, 1f)
            if (sealAlpha > 0.02f) {
                val sealCenter = Offset(cx, cy + envH * 0.03f)
                val baseRadius = envH * 0.19f
                withTransform({
                    scale(scaleX = animatedSeal, scaleY = animatedSeal, pivot = sealCenter)
                }) {
                    // Seal contact shadow
                    drawCircle(
                        color = Color(0xFF4A2013).copy(alpha = 0.28f * sealAlpha),
                        radius = baseRadius * 1.07f,
                        center = Offset(sealCenter.x + 1.dp.toPx(), sealCenter.y + 3.dp.toPx()),
                    )
                    // Irregular organic wax outer body
                    drawOrganicWaxSeal(
                        center = sealCenter,
                        radius = baseRadius * 1.06f,
                        color = Color(0xFF8C412A).copy(alpha = sealAlpha),
                    )
                    // Glossy terracotta bevel body
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFB16042).copy(alpha = sealAlpha),
                                Color(0xFF833A25).copy(alpha = sealAlpha),
                                Color(0xFF6A2A19).copy(alpha = sealAlpha),
                            ),
                            center = Offset(sealCenter.x - baseRadius * 0.25f, sealCenter.y - baseRadius * 0.25f),
                            radius = baseRadius * 1.2f,
                        ),
                        radius = baseRadius * 0.96f,
                        center = sealCenter,
                    )
                    // Recessed stamp ring
                    drawCircle(
                        color = Color(0xFF602415).copy(alpha = 0.65f * sealAlpha),
                        radius = baseRadius * 0.72f,
                        center = sealCenter,
                        style = Stroke(width = 1.4.dp.toPx()),
                    )
                    // Subtle warm specular rim inside stamp
                    drawCircle(
                        color = Color(0xFFD69072).copy(alpha = 0.45f * sealAlpha),
                        radius = baseRadius * 0.70f,
                        center = Offset(sealCenter.x - 0.6.dp.toPx(), sealCenter.y - 0.6.dp.toPx()),
                        style = Stroke(width = 0.9.dp.toPx()),
                    )
                    // Embossed compass 8-point star in the center of the wax seal
                    drawEnvelopeStar(
                        center = sealCenter,
                        radius = baseRadius * 0.46f,
                        color = Color(0xFFE3B198).copy(alpha = 0.85f * sealAlpha),
                    )
                    drawEnvelopeStar(
                        center = sealCenter,
                        radius = baseRadius * 0.28f,
                        color = Color(0xFF602415).copy(alpha = 0.55f * sealAlpha),
                        rotated = true,
                    )
                }
            }

            // Delicate floating stars around the envelope
            drawEnvelopeStar(Offset(cx - envW * 0.48f, top - h * 0.05f), 4.5.dp.toPx(), Color(0xFF6E5C4E).copy(alpha = 0.55f))
            drawEnvelopeStar(Offset(cx + envW * 0.49f, top + h * 0.03f), 3.8.dp.toPx(), Color(0xFFC99572).copy(alpha = 0.7f))
            drawCircle(Color(0xFFD8B77C).copy(alpha = 0.65f), 1.8.dp.toPx(), Offset(cx + envW * 0.36f, top - h * 0.07f))
            drawCircle(Color(0xFF81766D).copy(alpha = 0.45f), 1.5.dp.toPx(), Offset(cx - envW * 0.34f, top - h * 0.03f))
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
