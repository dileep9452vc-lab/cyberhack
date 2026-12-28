package com.aiscreen.assistant

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.aiscreen.assistant.capture.FrameBus
import com.aiscreen.assistant.capture.ScreenCaptureService
import com.aiscreen.assistant.domain.OverlayMode
import com.aiscreen.assistant.overlay.OverlayService
import com.aiscreen.assistant.ui.AccentEmerald
import com.aiscreen.assistant.ui.AccentRed
import com.aiscreen.assistant.ui.AssistantTheme
import com.aiscreen.assistant.ui.BrandLogoMark
import com.aiscreen.assistant.ui.MetallicSilver
import com.aiscreen.assistant.ui.TextPrimary
import com.aiscreen.assistant.ui.AssistantViewModel
import com.aiscreen.assistant.ui.BgCharcoal
import com.aiscreen.assistant.ui.ConfigScreen
import com.aiscreen.assistant.ui.HistoryScreen
import com.aiscreen.assistant.ui.MainScreen
import com.aiscreen.assistant.ui.StudioScreen
import com.aiscreen.assistant.ui.SurfaceGraphite
import com.aiscreen.assistant.ui.TextMuted
import com.aiscreen.assistant.ui.parseComposeColor

class MainActivity : ComponentActivity() {
    private val viewModel: AssistantViewModel by viewModels()
    private val overlayGrantedState = mutableStateOf(false)
    private val notificationGrantedState = mutableStateOf(true)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val cfg = viewModel.config.value
            val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_START
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, result.data)
                putExtra(ScreenCaptureService.EXTRA_INTERVAL_MS, cfg.captureIntervalMs)
                putExtra(ScreenCaptureService.EXTRA_DIFF_THRESHOLD, cfg.frameDiffThresholdPct)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
            viewModel.setOverlayMode(cfg.overlayMode)
            viewModel.setRunning(true)
        }
    }

    private val notifLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationGrantedState.value = granted
    }

    private fun checkNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    override fun onResume() {
        super.onResume()
        overlayGrantedState.value = Settings.canDrawOverlays(this)
        notificationGrantedState.value = checkNotificationPermission()
        viewModel.syncRuntimeState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overlayGrantedState.value = Settings.canDrawOverlays(this)
        notificationGrantedState.value = checkNotificationPermission()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationGrantedState.value) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        FrameBus.setOverlayModeRequestListener { mode ->
            mainHandler.post { viewModel.setOverlayMode(mode) }
        }

        setContent {
            AssistantTheme {
                var showSplash by remember { mutableStateOf(true) }
                var tab by remember { mutableStateOf("home") }
                val config by viewModel.config.collectAsState()
                val configLoaded by viewModel.configLoaded.collectAsState()
                val savedKeyProviders by viewModel.savedKeyProviders.collectAsState()
                val saveFeedback by viewModel.saveFeedback.collectAsState()
                val running by viewModel.isRunning.collectAsState()
                val overlayMode by viewModel.overlayMode.collectAsState()
                val scannedCount by viewModel.scannedCount.collectAsState()
                val status by viewModel.status.collectAsState()
                val history by viewModel.history.collectAsState()
                val selectedOption by viewModel.selectedOption.collectAsState()
                val connectionTest by viewModel.connectionTest.collectAsState()
                val overlayGranted by overlayGrantedState
                val notificationGranted by notificationGrantedState
                val accent = parseComposeColor(config.overlayColorHex)

                LaunchedEffect(Unit) {
                    delay(1450L)
                    showSplash = false
                }

                if (showSplash) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(BgCharcoal),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BrandLogoMark(size = 152.dp, accent = AccentRed)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "PKR INITIALIZING...",
                                color = TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 3.sp
                            )
                            Text(
                                "THE DARK CYBER KING",
                                color = MetallicSilver,
                                fontSize = 11.sp,
                                letterSpacing = 2.5.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                modifier = Modifier.width(210.dp).height(3.dp),
                                color = AccentEmerald,
                                trackColor = SurfaceGraphite
                            )
                        }
                    }
                } else {
                Scaffold(
                    containerColor = BgCharcoal,
                    bottomBar = {
                        NavigationBar(containerColor = SurfaceGraphite) {
                            listOf(
                                Triple("home", "Home", Icons.Rounded.Home),
                                Triple("style", "Style", Icons.Rounded.Palette),
                                Triple("history", "History", Icons.Rounded.History),
                                Triple("config", "Config", Icons.Rounded.Settings)
                            ).forEach { (id, label, icon) ->
                                NavigationBarItem(
                                    selected = tab == id,
                                    onClick = { tab = id },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, fontSize = 11.sp) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = AccentRed,
                                        selectedTextColor = TextPrimary,
                                        indicatorColor = AccentRed.copy(alpha = 0.2f),
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (tab) {
                            "style" -> StudioScreen(
                                config = config,
                                overlayGranted = overlayGranted,
                                onUpdateStyle = { updated -> viewModel.updateStyle(updated) },
                                onPreviewFlash = { cfg, letter, unc -> viewModel.triggerFlashPreview(cfg, letter, unc) },
                                onReset = { viewModel.resetStyleDefaults() }
                            )
                            "history" -> HistoryScreen(
                                config = config,
                                items = history,
                                onVerify = { id, verified -> viewModel.setVerified(id, verified) },
                                onExport = { subset ->
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "PKR Dark Empire History")
                                        putExtra(Intent.EXTRA_TEXT, viewModel.buildExportSummary(subset))
                                    }
                                    startActivity(Intent.createChooser(share, "Export History"))
                                },
                                onClear = { viewModel.clearHistory() }
                            )
                            "config" -> ConfigScreen(
                                config = config,
                                configLoaded = configLoaded,
                                savedKeyProviders = savedKeyProviders,
                                saveFeedback = saveFeedback,
                                connectionTest = connectionTest,
                                onTestConnection = { draft, key -> viewModel.testConnection(draft, key) },
                                onRemoveKey = { provider -> viewModel.removeApiKey(provider) },
                                onClearFeedback = { viewModel.clearSaveFeedback() },
                                onSave = { updated, key ->
                                    viewModel.saveConfig(updated, key)
                                    viewModel.resetConnectionTest()
                                }
                            )
                            else -> MainScreen(
                                config = config,
                                history = history,
                                isRunning = running,
                                overlayMode = overlayMode,
                                scannedCount = scannedCount,
                                status = status,
                                overlayGranted = overlayGranted,
                                notificationGranted = notificationGranted,
                                hasApiKey = viewModel.hasKeyFor(config.provider),
                                selectedOption = selectedOption,
                                onStart = { requestCapture() },
                                onStop = { stopAssistant() },
                                onForceScan = { viewModel.forceRescan() },
                                onTestFlash = { viewModel.triggerFlashPreview(config, "C", false) },
                                onSelectOverlayMode = { mode ->
                                    if (mode == OverlayMode.OFF || Settings.canDrawOverlays(this@MainActivity)) {
                                        viewModel.setOverlayMode(mode)
                                    }
                                },
                                onSelectSpeed = { ms -> viewModel.updateCaptureInterval(ms) },
                                onSelectManualOption = { opt -> viewModel.selectManualOption(opt) },
                                onRequestOverlay = {
                                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                                },
                                onRequestNotifications = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onOpenStudio = { tab = "style" },
                                onOpenConfig = { tab = "config" }
                            )
                        }
                    }
                }
                }
            }
        }
    }

    override fun onDestroy() {
        FrameBus.setOverlayModeRequestListener(null)
        super.onDestroy()
    }

    private fun requestCapture() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        captureLauncher.launch(manager.createScreenCaptureIntent())
    }

    private fun stopAssistant() {
        startService(Intent(this, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_STOP
        })
        startService(Intent(this, OverlayService::class.java).apply {
            action = OverlayService.ACTION_HIDE
        })
        viewModel.setRunning(false)
    }
}