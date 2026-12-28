package com.aiscreen.assistant.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aiscreen.assistant.data.AnswerHistoryEntity
import com.aiscreen.assistant.domain.AiConfig
import com.aiscreen.assistant.domain.AssistantStatus
import com.aiscreen.assistant.domain.OverlayMode

@Composable
fun MainScreen(
    config: AiConfig,
    history: List<AnswerHistoryEntity>,
    isRunning: Boolean,
    overlayMode: OverlayMode,
    scannedCount: Int,
    status: AssistantStatus,
    overlayGranted: Boolean,
    notificationGranted: Boolean,
    hasApiKey: Boolean,
    selectedOption: String?,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onForceScan: () -> Unit,
    onTestFlash: () -> Unit,
    onSelectOverlayMode: (OverlayMode) -> Unit,
    onSelectSpeed: (Long) -> Unit,
    onSelectManualOption: (String) -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenConfig: () -> Unit
) {
    val accent = parseComposeColor(config.overlayColorHex)
    val avgLatency = if (history.isNotEmpty()) history.map { it.latencyMs }.average().toLong() else 0L
    val verified = history.filter { it.verified != null }
    val accuracy = if (verified.isNotEmpty()) (verified.count { it.verified == true } * 100) / verified.size else null

    val (statusLabel, statusColor) = when {
        !isRunning -> "READY" to TextMuted
        status is AssistantStatus.Analyzing -> "SCANNING" to AccentAmber
        status is AssistantStatus.Error -> "ERROR" to AccentRed
        status is AssistantStatus.Answered -> "ANSWERED" to accent
        else -> "WATCHING" to AccentEmerald
    }

    Surface(modifier = Modifier.fillMaxSize(), color = BgCharcoal) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    BrandLogoMark(size = 46.dp, accent = AccentRed)
                    Column {
                        Text("PKR DARK EMPIRE", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                        Text("WELCOME, OPERATOR · ${config.provider.displayName}", color = AccentEmerald, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedButton(
                    onClick = onOpenStudio,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Style", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Live Stats Strip
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStatCard("Session", "Q#$scannedCount", accent, Modifier.weight(1f))
                MiniStatCard("Avg Speed", if (avgLatency > 0) "${avgLatency}ms" else "—", AccentEmerald, Modifier.weight(1f))
                MiniStatCard("Accuracy", if (accuracy != null) "$accuracy%" else "${history.size} saved", AccentViolet, Modifier.weight(1f))
            }

            // Hero Control Card
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, if (isRunning) accent.copy(alpha = 0.55f) else BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(statusColor))
                            Text(statusLabel, color = statusColor, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp)
                        }
                        Text(
                            "${(config.overlayOpacity * 100).toInt()}% opacity · ${config.flashShape.label}",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }

                    Text(
                        when {
                            !isRunning -> "Ready to scan"
                            overlayMode == OverlayMode.FLASH -> "Hidden · flashes answer once"
                            overlayMode == OverlayMode.OFF -> "Hidden · notification only"
                            else -> "Floating pill active"
                        },
                        color = TextPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onStart,
                            enabled = !isRunning,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1.2f).height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, disabledContainerColor = SurfaceElevated)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (!isRunning) onAccentText(accent) else TextMuted, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Start", color = if (!isRunning) onAccentText(accent) else TextMuted, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onStop,
                            enabled = isRunning,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (isRunning) AccentRed.copy(alpha = 0.55f) else BorderHairline),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, tint = if (isRunning) AccentRed else TextMuted, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Stop", color = if (isRunning) TextPrimary else TextMuted, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onForceScan,
                            enabled = isRunning,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (isRunning) accent.copy(alpha = 0.55f) else BorderHairline),
                            modifier = Modifier.width(52.dp).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Scan again now", tint = if (isRunning) accent else TextMuted, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // Overlay Display Mode + Test Flash
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Overlay mode", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = onTestFlash, enabled = overlayGranted) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = if (overlayGranted) accent else TextMuted, modifier = Modifier.size(15.dp))
                            Text(" Test Flash", color = if (overlayGranted) accent else TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple(OverlayMode.FULL, "Full", Icons.Rounded.Layers),
                            Triple(OverlayMode.FLASH, "Flash", Icons.Rounded.Bolt),
                            Triple(OverlayMode.OFF, "Off", Icons.Rounded.VisibilityOff)
                        ).forEach { (mode, label, icon) ->
                            val active = overlayMode == mode
                            Button(
                                onClick = { onSelectOverlayMode(mode) },
                                enabled = overlayGranted || mode == OverlayMode.OFF,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (active) accent.copy(alpha = 0.22f) else SurfaceElevated,
                                    contentColor = if (active) accent else TextMuted
                                ),
                                border = BorderStroke(1.dp, if (active) accent else BorderHairline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(label, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Live Answer Card
            if (status is AssistantStatus.Answered) {
                val ans = status.answer
                val pct = (ans.confidence * 100).toInt().coerceIn(0, 100)
                val badgeColor = if (ans.isUncertain) AccentAmber else accent
                Surface(
                    color = SurfaceGraphite,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(50.dp).clip(RoundedCornerShape(15.dp)).background(badgeColor)
                            ) {
                                Text(
                                    if (ans.isUncertain) "?" else ans.suggestedAnswer.take(2),
                                    color = onAccentText(badgeColor),
                                    fontSize = 23.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Column {
                                Text(
                                    if (ans.isUncertain) "Uncertain" else "Suggested: ${ans.suggestedAnswer}",
                                    color = TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "$pct% confidence · ${status.latencyMs}ms" + if (status.fromCache) " · cached" else "",
                                    color = TextMuted,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { ans.confidence.toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                            color = badgeColor,
                            trackColor = SurfaceElevated
                        )
                        if (ans.explanation.isNotBlank()) {
                            Text(ans.explanation, color = TextMuted, fontSize = 12.5.sp, lineHeight = 18.sp)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("A", "B", "C", "D").forEach { opt ->
                                val picked = selectedOption == opt
                                val suggested = ans.suggestedAnswer.equals(opt, ignoreCase = true)
                                OutlinedButton(
                                    onClick = { onSelectManualOption(opt) },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            picked -> AccentEmerald
                                            suggested -> accent.copy(alpha = 0.75f)
                                            else -> BorderHairline
                                        }
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (picked) AccentEmerald.copy(alpha = 0.16f) else Color.Transparent
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        opt,
                                        color = when {
                                            picked -> AccentEmerald
                                            suggested -> accent
                                            else -> TextPrimary
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (status is AssistantStatus.Error) {
                Surface(
                    color = AccentRed.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, AccentRed.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(status.message, color = TextPrimary, fontSize = 12.5.sp, modifier = Modifier.padding(14.dp))
                }
            }

            // Speed Presets
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Text("Scan speed", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(700L to "Turbo", 1_000L to "Fast", 1_500L to "Normal", 2_500L to "Saver").forEach { (ms, label) ->
                            val active = kotlin.math.abs(config.captureIntervalMs - ms) <= 150L
                            Button(
                                onClick = { onSelectSpeed(ms) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (active) accent.copy(alpha = 0.2f) else SurfaceElevated,
                                    contentColor = if (active) accent else TextMuted
                                ),
                                border = BorderStroke(1.dp, if (active) accent else BorderHairline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(label, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Setup Checklist
            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    SetupRow("Floating overlay", overlayGranted, "Allow", accent, onRequestOverlay)
                    HorizontalDivider(color = BorderHairline)
                    SetupRow("Notifications", notificationGranted, "Allow", accent, onRequestNotifications)
                    HorizontalDivider(color = BorderHairline)
                    SetupRow("API key (Keystore)", hasApiKey, "Configure", accent, onOpenConfig)
                }
            }
        }
    }
}

@Composable
private fun MiniStatCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = SurfaceGraphite,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BorderHairline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, color = TextMuted, fontSize = 10.5.sp)
            Text(value, color = color, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun SetupRow(label: String, ok: Boolean, actionLabel: String, accent: Color, onAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (ok) AccentEmerald else AccentAmber,
                modifier = Modifier.size(18.dp)
            )
            Text(label, color = TextPrimary, fontSize = 13.sp)
        }
        if (ok) {
            Text("Ready", color = AccentEmerald, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        } else {
            TextButton(onClick = onAction) {
                Text(actionLabel, color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}