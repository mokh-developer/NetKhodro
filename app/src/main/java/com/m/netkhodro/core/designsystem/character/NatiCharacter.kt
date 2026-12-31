package com.m.netkhodro.core.designsystem.character

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.m.netkhodro.core.designsystem.theme.NkColors

/** Moods of the Net Khodro brand character «نتی». */
enum class CharacterMood(val label: String) {
    HAPPY("خوشحال"),
    CURIOUS("کنجکاو"),
    SURPRISED("متعجب"),
    WORRIED("نگران"),
    WARNING("هشداردهنده"),
    CONGRATULATING("تبریک‌گو"),
    GUIDE("راهنما"),
    ANALYST("تحلیل‌گر"),
    ENCOURAGING("تشویق‌کننده")
}

/**
 * The custom brand mascot «نتی»: a friendly little car-robot drawn with Compose.
 * Each mood changes the face and accent color. It is fully replaceable by
 * swapping this composable's implementation with image assets.
 */
@Composable
fun NatiCharacter(
    mood: CharacterMood = CharacterMood.HAPPY,
    modifier: Modifier = Modifier,
    size: Int = 96
) {
    val accent = when (mood) {
        CharacterMood.HAPPY, CharacterMood.CONGRATULATING, CharacterMood.ENCOURAGING -> NkColors.Accent
        CharacterMood.CURIOUS, CharacterMood.GUIDE -> NkColors.Primary
        CharacterMood.SURPRISED, CharacterMood.ANALYST -> NkColors.Info
        CharacterMood.WORRIED -> NkColors.Warning
        CharacterMood.WARNING -> NkColors.Danger
    }

    Canvas(
        modifier = modifier
            .size(size.dp)
            .semantics { contentDescription = "نتی، دستیار نت خودرو، حالت ${mood.label}" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val unit = w / 100f

        // Antenna
        drawLine(
            color = accent,
            start = Offset(50f * unit, 22f * unit),
            end = Offset(50f * unit, 10f * unit),
            strokeWidth = 4f * unit,
            cap = StrokeCap.Round
        )
        drawCircle(color = accent, radius = 5f * unit, center = Offset(50f * unit, 8f * unit))

        // Shadow
        drawOval(
            color = Color(0x14000000),
            topLeft = Offset(16f * unit, 86f * unit),
            size = Size(68f * unit, 9f * unit)
        )

        // Wheels
        drawRoundRect(
            color = NkColors.Secondary,
            topLeft = Offset(14f * unit, 70f * unit),
            size = Size(18f * unit, 16f * unit),
            cornerRadius = CornerRadius(7f * unit, 7f * unit)
        )
        drawRoundRect(
            color = NkColors.Secondary,
            topLeft = Offset(68f * unit, 70f * unit),
            size = Size(18f * unit, 16f * unit),
            cornerRadius = CornerRadius(7f * unit, 7f * unit)
        )
        drawCircle(color = NkColors.Surface, radius = 3f * unit, center = Offset(23f * unit, 78f * unit))
        drawCircle(color = NkColors.Surface, radius = 3f * unit, center = Offset(77f * unit, 78f * unit))

        // Car body
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(NkColors.CharacterBody, NkColors.CharacterBodyDark),
                startY = 22f * unit,
                endY = 86f * unit
            ),
            topLeft = Offset(10f * unit, 24f * unit),
            size = Size(80f * unit, 58f * unit),
            cornerRadius = CornerRadius(24f * unit, 24f * unit)
        )

        // Face / windshield
        drawRoundRect(
            color = NkColors.CharacterFace,
            topLeft = Offset(20f * unit, 34f * unit),
            size = Size(60f * unit, 36f * unit),
            cornerRadius = CornerRadius(18f * unit, 18f * unit)
        )

        // Headlights (morning happy touch)
        drawCircle(color = Color(0xFFFFF3C4), radius = 4f * unit, center = Offset(15f * unit, 62f * unit))
        drawCircle(color = Color(0xFFFFF3C4), radius = 4f * unit, center = Offset(85f * unit, 62f * unit))

        // Cheeks
        drawCircle(color = NkColors.CharacterCheek, radius = 4f * unit, center = Offset(28f * unit, 61f * unit))
        drawCircle(color = NkColors.CharacterCheek, radius = 4f * unit, center = Offset(72f * unit, 61f * unit))

        val eyeColor = NkColors.TextPrimary
        val eyeY = when (mood) {
            CharacterMood.SURPRISED -> 46f
            else -> 49f
        }

        // Eyes
        when (mood) {
            CharacterMood.HAPPY, CharacterMood.CONGRATULATING, CharacterMood.ENCOURAGING -> {
                // Smiling closed eyes
                for (x in listOf(36f, 64f)) {
                    drawArc(
                        color = eyeColor,
                        startAngle = 200f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset((x - 7f) * unit, (eyeY - 3f) * unit),
                        size = Size(14f * unit, 12f * unit),
                        style = Stroke(width = 3.5f * unit, cap = StrokeCap.Round)
                    )
                }
            }
            CharacterMood.WORRIED -> {
                // Droopy eyes with worried brows
                for (x in listOf(36f, 64f)) {
                    drawCircle(color = eyeColor, radius = 4.2f * unit, center = Offset(x * unit, (eyeY + 2f) * unit))
                    drawCircle(color = Color.White, radius = 1.4f * unit, center = Offset((x + 1.4f) * unit, (eyeY + 0.8f) * unit))
                }
                drawLine(eyeColor, Offset(29f * unit, 40f * unit), Offset(41f * unit, 43f * unit), 2.5f * unit, StrokeCap.Round)
                drawLine(eyeColor, Offset(71f * unit, 40f * unit), Offset(59f * unit, 43f * unit), 2.5f * unit, StrokeCap.Round)
            }
            CharacterMood.WARNING -> {
                drawCircle(color = NkColors.Danger, radius = 4.5f * unit, center = Offset(36f * unit, eyeY * unit))
                drawCircle(color = NkColors.Danger, radius = 4.5f * unit, center = Offset(64f * unit, eyeY * unit))
                drawLine(NkColors.Danger, Offset(28f * unit, 39f * unit), Offset(43f * unit, 44f * unit), 3f * unit, StrokeCap.Round)
                drawLine(NkColors.Danger, Offset(72f * unit, 39f * unit), Offset(57f * unit, 44f * unit), 3f * unit, StrokeCap.Round)
            }
            CharacterMood.CURIOUS -> {
                drawCircle(color = eyeColor, radius = 6f * unit, center = Offset(36f * unit, eyeY * unit))
                drawCircle(color = eyeColor, radius = 3.4f * unit, center = Offset(64f * unit, eyeY * unit))
                drawCircle(color = Color.White, radius = 2f * unit, center = Offset(38f * unit, (eyeY - 2f) * unit))
                drawCircle(color = Color.White, radius = 1.2f * unit, center = Offset(65f * unit, (eyeY - 1f) * unit))
            }
            CharacterMood.ANALYST -> {
                // Glasses look
                for (x in listOf(36f, 64f)) {
                    drawCircle(color = eyeColor, radius = 3.6f * unit, center = Offset(x * unit, eyeY * unit))
                }
                drawLine(eyeColor, Offset(42f * unit, eyeY * unit), Offset(58f * unit, eyeY * unit), 2f * unit, StrokeCap.Round)
                drawArc(
                    color = NkColors.Secondary,
                    startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    topLeft = Offset(28f * unit, (eyeY - 6f) * unit), size = Size(16f * unit, 14f * unit),
                    style = Stroke(width = 2f * unit)
                )
                drawArc(
                    color = NkColors.Secondary,
                    startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    topLeft = Offset(56f * unit, (eyeY - 6f) * unit), size = Size(16f * unit, 14f * unit),
                    style = Stroke(width = 2f * unit)
                )
            }
            else -> {
                for (x in listOf(36f, 64f)) {
                    drawCircle(color = eyeColor, radius = 4.5f * unit, center = Offset(x * unit, eyeY * unit))
                    drawCircle(color = Color.White, radius = 1.6f * unit, center = Offset((x + 1.4f) * unit, (eyeY - 1.4f) * unit))
                }
            }
        }

        // Mouth
        when (mood) {
            CharacterMood.SURPRISED -> {
                drawCircle(color = eyeColor, radius = 3.2f * unit, center = Offset(50f * unit, 62f * unit))
            }
            CharacterMood.WORRIED, CharacterMood.WARNING -> {
                val p = Path().apply {
                    moveTo(43f * unit, 62f * unit)
                    quadraticTo(50f * unit, 58f * unit, 57f * unit, 62f * unit)
                }
                drawPath(p, eyeColor, style = Stroke(width = 3f * unit, cap = StrokeCap.Round))
            }
            CharacterMood.ANALYST, CharacterMood.GUIDE -> {
                drawLine(eyeColor, Offset(44f * unit, 60f * unit), Offset(56f * unit, 60f * unit), 3f * unit, StrokeCap.Round)
            }
            else -> {
                val p = Path().apply {
                    moveTo(42f * unit, 55f * unit)
                    quadraticTo(50f * unit, 66f * unit, 58f * unit, 55f * unit)
                }
                drawPath(p, eyeColor, style = Stroke(width = 3.2f * unit, cap = StrokeCap.Round))
            }
        }

        // Mood accents
        if (mood == CharacterMood.CONGRATULATING) {
            drawCircle(NkColors.Accent, 3f * unit, Offset(12f * unit, 16f * unit))
            drawCircle(NkColors.Primary, 2f * unit, Offset(88f * unit, 14f * unit))
            drawCircle(NkColors.Info, 2.5f * unit, Offset(90f * unit, 34f * unit))
        }
        if (mood == CharacterMood.WARNING) {
            // Small warning triangle
            val tri = Path().apply {
                moveTo(86f * unit, 8f * unit)
                lineTo(95f * unit, 24f * unit)
                lineTo(77f * unit, 24f * unit)
                close()
            }
            drawPath(tri, NkColors.Danger)
            drawLine(Color.White, Offset(86f * unit, 13f * unit), Offset(86f * unit, 18f * unit), 2f * unit, StrokeCap.Round)
            drawCircle(Color.White, 1.2f * unit, Offset(86f * unit, 21f * unit))
        }
    }
}
