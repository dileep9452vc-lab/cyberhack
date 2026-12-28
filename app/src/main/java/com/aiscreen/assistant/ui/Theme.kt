package com.aiscreen.assistant.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aiscreen.assistant.R

val BgCharcoal = Color(0xFF030508)
val BgSecondary = Color(0xFF080D12)
val SurfaceGraphite = Color(0xFF0B1118)
val SurfaceElevated = Color(0xFF101923)
val BorderHairline = Color(0xFF283340)
val MetallicSilver = Color(0xFFAEB8C4)
val AccentBlue = Color(0xFF00FF72)
val AccentViolet = Color(0xFFFF172D)
val AccentEmerald = Color(0xFF00FF72)
val AccentElectric = Color(0xFF39FF14)
val AccentAmber = Color(0xFFF59E0B)
val AccentRed = Color(0xFFFF172D)
val DarkRed = Color(0xFF8B0000)
val TextPrimary = Color(0xFFF2F4F7)
val TextMuted = Color(0xFF87929E)

fun parseComposeColor(hex: String, fallback: Color = AccentEmerald): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

fun onAccentText(accent: Color): Color =
    if (accent.luminance() > 0.45f) Color(0xFF030508) else Color.White

private val AssistantColors = darkColorScheme(
    primary = AccentEmerald,
    secondary = AccentRed,
    background = BgCharcoal,
    surface = SurfaceGraphite,
    surfaceVariant = SurfaceElevated,
    outline = BorderHairline,
    onPrimary = Color(0xFF030508),
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextMuted
)

@Composable
fun AssistantTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AssistantColors, content = content)
}

@Composable
fun BrandLogoMark(size: Dp = 44.dp, accent: Color = AccentRed) {
    Image(
        painter = painterResource(id = R.drawable.pkr_logo),
        contentDescription = "PKR The Dark Cyber King Logo",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, accent.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
    )
}

@Composable
private fun LegacyReticleMark(size: Dp = 40.dp, accent: Color = AccentEmerald) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF111A2E), Color(0xFF090D16)),
                start = Offset.Zero,
                end = Offset(w, h)
            ),
            cornerRadius = CornerRadius(w * 0.28f, h * 0.28f)
        )
        drawRoundRect(
            color = Color(0xFF202D46),
            cornerRadius = CornerRadius(w * 0.28f, h * 0.28f),
            style = Stroke(width = w * 0.032f)
        )

        drawCircle(
            color = AccentViolet.copy(alpha = 0.55f),
            radius = w * 0.29f,
            center = Offset(cx, cy),
            style = Stroke(width = w * 0.03f)
        )

        val inset = w * 0.20f
        val arm = w * 0.16f
        val stroke = Stroke(width = w * 0.068f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val corners = Path().apply {
            moveTo(inset, inset + arm); lineTo(inset, inset); lineTo(inset + arm, inset)
            moveTo(w - inset - arm, inset); lineTo(w - inset, inset); lineTo(w - inset, inset + arm)
            moveTo(w - inset, h - inset - arm); lineTo(w - inset, h - inset); lineTo(w - inset - arm, h - inset)
            moveTo(inset + arm, h - inset); lineTo(inset, h - inset); lineTo(inset, h - inset - arm)
        }
        drawPath(corners, color = accent, style = stroke)

        val outer = w * 0.22f
        val inner = w * 0.072f
        val spark = Path().apply {
            moveTo(cx, cy - outer)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + outer, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + outer)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - outer, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        drawPath(
            spark,
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFF0F9FF), accent, AccentViolet),
                center = Offset(cx, cy),
                radius = outer * 1.18f
            )
        )

        drawCircle(
            color = Color.White,
            radius = w * 0.036f,
            center = Offset(w * 0.67f, h * 0.31f)
        )
    }
}