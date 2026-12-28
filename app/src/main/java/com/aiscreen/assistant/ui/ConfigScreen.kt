package com.aiscreen.assistant.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aiscreen.assistant.domain.AiConfig
import com.aiscreen.assistant.domain.AiProviderType
import com.aiscreen.assistant.domain.ExplanationLanguage
import com.aiscreen.assistant.domain.OcrLanguageMode
import com.aiscreen.assistant.domain.ProviderEndpointProfile
import com.aiscreen.assistant.domain.ThemeIntensity

@Composable
fun ConfigScreen(
    config: AiConfig,
    configLoaded: Boolean,
    savedKeyProviders: Set<String>,
    saveFeedback: String?,
    connectionTest: ConnectionTestState,
    onTestConnection: (AiConfig, String) -> Unit,
    onRemoveKey: (AiProviderType) -> Unit,
    onClearFeedback: () -> Unit,
    onSave: (AiConfig, String?) -> Unit
) {
    val accent = parseComposeColor(config.overlayColorHex)
    var hydratedOnce by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(config.provider) }
    var draftProfiles by remember { mutableStateOf(config.providerProfiles) }
    var model by remember { mutableStateOf(config.model) }
    var baseUrl by remember { mutableStateOf(config.baseUrl) }
    var apiKey by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var interval by remember { mutableStateOf(config.captureIntervalMs.toString()) }
    var langMode by remember { mutableStateOf(config.languageMode) }
    var expLang by remember { mutableStateOf(config.explanationLanguage) }
    var threshold by remember { mutableDoubleStateOf(config.confidenceThreshold) }
    var autoMinimize by remember { mutableStateOf(config.autoMinimizeWhenIdle) }
    var enableCache by remember { mutableStateOf(config.enableCache) }
    var saveHistory by remember { mutableStateOf(config.saveHistory) }
    var soundEnabled by remember { mutableStateOf(config.soundEnabled) }
    var animationsEnabled by remember { mutableStateOf(config.animationsEnabled) }
    var themeIntensity by remember { mutableStateOf(config.themeIntensity) }

    // Sync local draft strictly ONCE when DataStore finishes initial load (prevents resetting to GEMINI)
    LaunchedEffect(configLoaded, config.provider) {
        if (configLoaded && !hydratedOnce) {
            hydratedOnce = true
            selected = config.provider
            draftProfiles = config.providerProfiles
            model = config.model
            baseUrl = config.baseUrl
            interval = config.captureIntervalMs.toString()
            langMode = config.languageMode
            expLang = config.explanationLanguage
            threshold = config.confidenceThreshold
            autoMinimize = config.autoMinimizeWhenIdle
            enableCache = config.enableCache
            saveHistory = config.saveHistory
            soundEnabled = config.soundEnabled
            animationsEnabled = config.animationsEnabled
            themeIntensity = config.themeIntensity
        }
    }

    val hasKeyForSelected = savedKeyProviders.contains(selected.name)

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accent,
        unfocusedBorderColor = BorderHairline,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = accent,
        unfocusedLabelColor = TextMuted
    )

    fun switchProvider(next: AiProviderType) {
        if (next == selected) return
        val updatedProfiles = draftProfiles.toMutableMap().apply {
            this[selected] = ProviderEndpointProfile(
                model = model.trim().ifBlank { selected.defaultModel },
                baseUrl = baseUrl.trim().ifBlank { selected.defaultBaseUrl }
            )
        }
        val targetProfile = updatedProfiles[next] ?: ProviderEndpointProfile(next.defaultModel, next.defaultBaseUrl)
        draftProfiles = updatedProfiles
        selected = next
        model = targetProfile.model
        baseUrl = targetProfile.baseUrl
        apiKey = ""
        onClearFeedback()
    }

    fun buildDraft(): AiConfig {
        val cleanModel = model.trim().ifBlank { selected.defaultModel }
        val cleanUrl = baseUrl.trim().ifBlank { selected.defaultBaseUrl }
        val mergedProfiles = draftProfiles.toMutableMap().apply {
            this[selected] = ProviderEndpointProfile(cleanModel, cleanUrl)
        }
        return config.copy(
            provider = selected,
            model = cleanModel,
            baseUrl = cleanUrl,
            providerProfiles = mergedProfiles,
            captureIntervalMs = interval.toLongOrNull()?.coerceIn(650L, 10_000L) ?: 950L,
            languageMode = langMode,
            explanationLanguage = expLang,
            confidenceThreshold = threshold,
            autoMinimizeWhenIdle = autoMinimize,
            enableCache = enableCache,
            saveHistory = saveHistory,
            soundEnabled = soundEnabled,
            animationsEnabled = animationsEnabled,
            themeIntensity = themeIntensity
        )
    }

    Surface(modifier = Modifier.fillMaxSize(), color = BgCharcoal) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text("PKR COMMAND SETTINGS", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                Text("Per-provider keys stay encrypted in Android Keystore", color = TextMuted, fontSize = 11.sp)
            }

            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("AI PROVIDER", color = MetallicSilver, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                        Text(
                            if (hasKeyForSelected) "Key saved" else "No key saved",
                            color = if (hasKeyForSelected) AccentEmerald else AccentRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val providers = listOf(
                        AiProviderType.GEMINI to "Gemini",
                        AiProviderType.OPENAI_COMPATIBLE to "OpenAI",
                        AiProviderType.ANTHROPIC to "Claude",
                        AiProviderType.CUSTOM to "Custom"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        providers.forEach { (provider, label) ->
                            val active = selected == provider
                            val hasSaved = savedKeyProviders.contains(provider.name)
                            Button(
                                onClick = { switchProvider(provider) },
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (active) accent.copy(alpha = 0.18f) else SurfaceElevated,
                                    contentColor = if (active) accent else TextMuted
                                ),
                                border = BorderStroke(1.dp, if (active) accent else if (hasSaved) AccentEmerald.copy(alpha = 0.45f) else BorderHairline),
                                modifier = Modifier.weight(1f)
                            ) { Text(if (hasSaved) "$label*" else label, fontSize = 11.sp, maxLines = 1) }
                        }
                    }

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it; onClearFeedback() },
                        label = {
                            Text(
                                if (hasKeyForSelected) "${selected.displayName} Key (blank keeps saved)"
                                else "Enter ${selected.displayName} API Key"
                            )
                        },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = null, tint = TextMuted)
                            }
                        },
                        colors = fieldColors,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    if (hasKeyForSelected) {
                        OutlinedButton(
                            onClick = { onRemoveKey(selected) },
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, AccentRed.copy(alpha = 0.55f))
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = AccentRed, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Remove saved ${selected.displayName} key", fontSize = 11.sp, color = AccentRed)
                        }
                    }

                    if (selected == AiProviderType.GEMINI) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("gemini-2.5-flash-lite" to "Flash-Lite", "gemini-2.5-flash" to "2.5 Flash").forEach { (m, label) ->
                                val active = model == m
                                OutlinedButton(
                                    onClick = { model = m },
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, if (active) accent else BorderHairline),
                                    modifier = Modifier.weight(1f)
                                ) { Text(label, fontSize = 11.sp, color = if (active) accent else TextMuted, maxLines = 1) }
                            }
                        }
                    }

                    OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model") }, colors = fieldColors, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("Base URL") }, colors = fieldColors, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth(), singleLine = true)

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onTestConnection(buildDraft(), apiKey) },
                            enabled = connectionTest !is ConnectionTestState.Testing,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                        ) {
                            if (connectionTest is ConnectionTestState.Testing) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = accent)
                                Spacer(Modifier.width(6.dp))
                                Text("Testing…", fontSize = 12.sp, color = TextPrimary)
                            } else {
                                Text("Test connection", fontSize = 12.sp, color = accent, fontWeight = FontWeight.Bold)
                            }
                        }
                        when (connectionTest) {
                            is ConnectionTestState.Success -> Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("OK · ${connectionTest.latencyMs}ms", color = AccentEmerald, fontSize = 12.sp)
                            }
                            is ConnectionTestState.Error -> Text(connectionTest.message.take(40), color = AccentRed, fontSize = 11.sp)
                            else -> {}
                        }
                    }
                }
            }

            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("THEME, SOUND & SCANNER", color = MetallicSilver, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Text("Theme intensity", color = TextMuted, fontSize = 11.5.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        ThemeIntensity.entries.forEach { level ->
                            val active = themeIntensity == level
                            OutlinedButton(
                                onClick = { themeIntensity = level },
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, if (active) AccentRed else BorderHairline),
                                modifier = Modifier.weight(1f)
                            ) { Text(level.label, fontSize = 11.sp, color = if (active) TextPrimary else TextMuted, maxLines = 1) }
                        }
                    }

                    Text("OCR Language", color = TextMuted, fontSize = 11.5.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OcrLanguageMode.entries.forEach { mode ->
                            val active = langMode == mode
                            Button(
                                onClick = { langMode = mode },
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (active) accent.copy(alpha = 0.18f) else SurfaceElevated,
                                    contentColor = if (active) accent else TextMuted
                                ),
                                border = BorderStroke(1.dp, if (active) accent else BorderHairline),
                                modifier = Modifier.weight(1f)
                            ) { Text(if (mode == OcrLanguageMode.BILINGUAL) "Hi+En" else mode.label, fontSize = 10.5.sp, maxLines = 1) }
                        }
                    }

                    Text("Explanation language", color = TextMuted, fontSize = 11.5.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        ExplanationLanguage.entries.forEach { mode ->
                            val active = expLang == mode
                            OutlinedButton(
                                onClick = { expLang = mode },
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, if (active) accent else BorderHairline),
                                modifier = Modifier.weight(1f)
                            ) { Text(mode.label, fontSize = 11.sp, color = if (active) accent else TextMuted, maxLines = 1) }
                        }
                    }

                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Uncertainty threshold", color = TextPrimary, fontSize = 12.5.sp)
                            Text("${(threshold * 100).toInt()}%", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = threshold.toFloat(),
                            onValueChange = { threshold = it.toDouble() },
                            valueRange = 0.35f..0.90f,
                            colors = SliderDefaults.colors(thumbColor = AccentRed, activeTrackColor = accent, inactiveTrackColor = SurfaceElevated)
                        )
                    }

                    OutlinedTextField(
                        value = interval,
                        onValueChange = { interval = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Scan interval (ms, 650–10000)") },
                        colors = fieldColors,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    ConfigSwitch("Sound effects", "Subtle confirmation cues", soundEnabled, accent) { soundEnabled = it }
                    ConfigSwitch("Animations", "HUD scanning motion effects", animationsEnabled, accent) { animationsEnabled = it }
                    ConfigSwitch("Smart answer cache", "Instant results for repeated questions", enableCache, accent) { enableCache = it }
                    ConfigSwitch("Auto-minimize Full pill", "Collapse pill when no question is visible", autoMinimize, accent) { autoMinimize = it }
                    ConfigSwitch("Save answer history", "Keep recent questions locally", saveHistory, accent) { saveHistory = it }
                }
            }

            if (!saveFeedback.isNullOrBlank()) {
                Text(
                    saveFeedback,
                    color = if (saveFeedback.contains("could not", ignoreCase = true)) AccentRed else AccentEmerald,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = {
                    val draft = buildDraft()
                    val keyToSave = apiKey.trim().takeIf { it.isNotEmpty() }
                    onSave(draft, keyToSave)
                    apiKey = ""
                },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) {
                Text("SAVE CONFIGURATION", color = onAccentText(accent), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, letterSpacing = 1.sp)
            }

            Surface(
                color = SurfaceGraphite,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, AccentRed.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BrandLogoMark(size = 54.dp, accent = AccentRed)
                    Column {
                        Text("PKR DARK EMPIRE", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                        Text("THE DARK CYBER KING · v5.0.0", color = AccentRed, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        Text("Encrypted per-provider key vault & neural screen scanner.", color = TextMuted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfigSwitch(title: String, subtitle: String, checked: Boolean, accent: androidx.compose.ui.graphics.Color, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 12.5.sp)
            Text(subtitle, color = TextMuted, fontSize = 10.5.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = accent))
    }
}