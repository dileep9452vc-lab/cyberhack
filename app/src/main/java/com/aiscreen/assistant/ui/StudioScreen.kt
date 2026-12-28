package com.aiscreen.assistant.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aiscreen.assistant.domain.AiConfig
import com.aiscreen.assistant.domain.FlashAnimation
import com.aiscreen.assistant.domain.FlashPosition
import com.aiscreen.assistant.domain.FlashShape
import com.aiscreen.assistant.domain.OverlayColorPresets
import kotlin.math.roundToInt

@Composable
fun StudioScreen(
    config: AiConfig,
    overlayGranted: Boolean,
    onUpdateStyle: (AiConfig) -> Unit,
    onPreviewFlash: (AiConfig, String, Boolean) -> Unit,
    onReset: () -> Unit
) {
    var sampleLetter by remember { mutableStateOf("C") }
    val isUncertainSample = sampleLetter == "?"
    val accent = if (isUncertainSample) AccentAmber else parseComposeColor(config.overlayColorHex)

    val previewAlignment = when (config.flashPosition) {
        FlashPosition.TOP_LEFT -> Alignment.TopStart
        FlashPosition.TOP_CENTER -> Alignment.TopCenter
        FlashPosition.TOP_RIGHT -> Alignment.TopEnd
        FlashPosition.CENTER -> Alignment.Center
        FlashPosition.BOTTOM_LEFT -> Alignment.BottomStart
        FlashPosition.BOTTOM_CENTER -> Alignment.BottomCenter
        FlashPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
    }

    val badgeShape: Shape = when (config.flashShape) {
        FlashShape.CIRCLE -> CircleShape
        FlashShape.SQUIRCLE -> RoundedCornerShape(18.dp)
        FlashShape.PILL -> RoundedCornerShape(999.dp)
        FlashShape.MINIMAL -> RoundedCornerShape(0.dp)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = BgCharcoal) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Flash & Overlay Studio", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Customize color, transparency, shape & motion", color = TextMuted, fontSize = 11.5.sp)
                }
                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BorderHairline)
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = TextMuted, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset", color = TextMuted, fontSize = 11.5.sp)
                }
            }

            // Live Interactive Preview Stage
            Surface(
                color = Color(0xFF0A0F1A),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF121826))
                            .padding(14.dp)
                    ) {
                        // Mock background lines simulating a quiz screen
                        Column(
                            modifier = Modifier.align(Alignment.CenterStart).alpha(0.32f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(Modifier.fillMaxWidth(0.75f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF64748B)))
                            Box(Modifier.fillMaxWidth(0.55f).height(6.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF475569)))
                            Box(Modifier.fillMaxWidth(0.45f).height(6.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF334155)))
                        }

                        // Live customizable badge preview
                        val previewLabel = when {
                            config.flashShowConfidence && config.flashShape == FlashShape.PILL ->
                                "$sampleLetter · ${if (isUncertainSample) 48 else 94}%"
                            config.flashShowConfidence && config.flashShape != FlashShape.MINIMAL ->
                                "$sampleLetter\n${if (isUncertainSample) 48 else 94}%"
                            else -> sampleLetter
                        }

                        val previewSizeDp = (config.flashSizeDp * 0.85f).coerceIn(38f, 78f).dp
                        val mod = Modifier
                            .align(previewAlignment)
                            .alpha(config.overlayOpacity)
                            .then(
                                if (config.flashShape == FlashShape.PILL) Modifier.height((previewSizeDp.value * 0.68f).dp)
                                else Modifier.size(previewSizeDp)
                            )
                            .then(
                                if (config.flashShape == FlashShape.MINIMAL) Modifier
                                else Modifier
                                    .clip(badgeShape)
                                    .background(accent)
                                    .then(
                                        if (config.flashShowGlow) Modifier.border(2.dp, Color.White.copy(alpha = 0.8f), badgeShape)
                                        else Modifier
                                    )
                            )
                            .padding(horizontal = if (config.flashShape == FlashShape.PILL) 14.dp else 0.dp)

                        Box(contentAlignment = Alignment.Center, modifier = mod) {
                            Text(
                                previewLabel,
                                color = if (config.flashShape == FlashShape.MINIMAL) accent else onAccentText(accent),
                                fontSize = if (config.flashShowConfidence) 13.sp else if (config.flashShape == FlashShape.MINIMAL) 30.sp else 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                lineHeight = 14.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("A", "B", "C", "D", "?").forEach { letter ->
                                val active = sampleLetter == letter
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) accent.copy(alpha = 0.24f) else SurfaceElevated)
                                        .border(1.dp, if (active) accent else BorderHairline, RoundedCornerShape(8.dp))
                                        .clickable { sampleLetter = letter }
                                ) {
                                    Text(letter, color = if (active) accent else TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Button(
                            onClick = { onPreviewFlash(config, sampleLetter, isUncertainSample) },
                            enabled = overlayGranted,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent)
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = onAccentText(accent), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Test Flash", color = onAccentText(accent), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Color Palette
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Answer color", color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(config.overlayColorHex, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        OverlayColorPresets.ALL.take(4).forEach { (name, hex) ->
                            ColorSwatch(name, hex, config.overlayColorHex.equals(hex, true)) {
                                onUpdateStyle(config.copy(overlayColorHex = hex))
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        OverlayColorPresets.ALL.drop(4).forEach { (name, hex) ->
                            ColorSwatch(name, hex, config.overlayColorHex.equals(hex, true)) {
                                onUpdateStyle(config.copy(overlayColorHex = hex))
                            }
                        }
                    }
                }
            }

            // Transparency, Size, Duration, Vertical Offset sliders
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LabeledSlider(
                        label = "Opacity / Transparency",
                        valueText = "${(config.overlayOpacity * 100).roundToInt()}%",
                        value = config.overlayOpacity,
                        range = 0.15f..1.0f,
                        accent = accent,
                        onValueChange = { onUpdateStyle(config.copy(overlayOpacity = it)) }
                    )
                    LabeledSlider(
                        label = "Badge size",
                        valueText = "${config.flashSizeDp}dp",
                        value = config.flashSizeDp.toFloat(),
                        range = 40f..96f,
                        accent = accent,
                        onValueChange = { onUpdateStyle(config.copy(flashSizeDp = it.roundToInt())) }
                    )
                    LabeledSlider(
                        label = "Flash duration",
                        valueText = "${String.format(java.util.Locale.US, "%.1f", config.flashDurationMs / 1000f)}s",
                        value = config.flashDurationMs.toFloat(),
                        range = 600f..6_000f,
                        accent = accent,
                        onValueChange = { onUpdateStyle(config.copy(flashDurationMs = it.toLong())) }
                    )
                    LabeledSlider(
                        label = "Vertical offset",
                        valueText = "${config.flashOffsetYDp}dp",
                        value = config.flashOffsetYDp.toFloat(),
                        range = 12f..280f,
                        accent = accent,
                        onValueChange = { onUpdateStyle(config.copy(flashOffsetYDp = it.roundToInt())) }
                    )
                }
            }

            // Shape, Position, Animation
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Badge shape", color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        FlashShape.entries.forEach { s ->
                            ChipChoice(s.label, config.flashShape == s, accent, Modifier.weight(1f)) {
                                onUpdateStyle(config.copy(flashShape = s))
                            }
                        }
                    }

                    Text("Screen position", color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(FlashPosition.TOP_LEFT, FlashPosition.TOP_CENTER, FlashPosition.TOP_RIGHT, FlashPosition.CENTER).forEach { p ->
                            ChipChoice(p.label, config.flashPosition == p, accent, Modifier.weight(1f)) {
                                onUpdateStyle(config.copy(flashPosition = p))
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(FlashPosition.BOTTOM_LEFT, FlashPosition.BOTTOM_CENTER, FlashPosition.BOTTOM_RIGHT).forEach { p ->
                            ChipChoice(p.label, config.flashPosition == p, accent, Modifier.weight(1f)) {
                                onUpdateStyle(config.copy(flashPosition = p))
                            }
                        }
                    }

                    Text("Flash animation", color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        FlashAnimation.entries.forEach { a ->
                            ChipChoice(a.label, config.flashAnimation == a, accent, Modifier.weight(1f)) {
                                onUpdateStyle(config.copy(flashAnimation = a))
                            }
                        }
                    }
                }
            }

            // Extras: Confidence, Glow, Haptics
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StyleSwitch("Show confidence % on badge", "Display percentage alongside the letter", config.flashShowConfidence, accent) {
                        onUpdateStyle(config.copy(flashShowConfidence = it))
                    }
                    StyleSwitch("Border & glow halo", "Subtle luminous ring around flash badge", config.flashShowGlow, accent) {
                        onUpdateStyle(config.copy(flashShowGlow = it))
                    }
                    StyleSwitch("Haptic vibration pulse", "Gentle 1-tick buzz when a new answer arrives", config.hapticOnAnswer, accent) {
                        onUpdateStyle(config.copy(hapticOnAnswer = it))
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatch(name: String, hex: String, selected: Boolean, onClick: () -> Unit) {
    val swatchColor = parseComposeColor(hex)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(swatchColor)
                .then(
                    if (selected) Modifier.border(3.dp, Color.White, CircleShape)
                    else Modifier.border(1.dp, BorderHairline, CircleShape)
                )
        ) {
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = onAccentText(swatchColor), modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(name, color = if (selected) TextPrimary else TextMuted, fontSize = 10.5.sp)
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = TextPrimary, fontSize = 13.sp)
            Text(valueText, color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = SurfaceElevated
            )
        )
    }
}

@Composable
private fun ChipChoice(
    label: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (active) accent.copy(alpha = 0.22f) else SurfaceElevated,
            contentColor = if (active) accent else TextMuted
        ),
        border = BorderStroke(1.dp, if (active) accent else BorderHairline),
        modifier = modifier
    ) {
        Text(label, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun StyleSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 13.sp)
            Text(subtitle, color = TextMuted, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = accent)
        )
    }
}