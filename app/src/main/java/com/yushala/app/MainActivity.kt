package com.yushala.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yushala.app.data.AppTab
import com.yushala.app.ui.YushalaViewModel
import com.yushala.app.ui.labelsFor
import com.yushala.app.ui.components.StudioSlider
import com.yushala.app.ui.components.StudioToggle
import com.yushala.app.ui.components.YushalaHeaderBar
import com.yushala.app.ui.components.YushalaInstrumentRail
import com.yushala.app.ui.components.YushalaSubHeaderBar
import com.yushala.app.ui.screens.CloudTabScreen
import com.yushala.app.ui.screens.FxTabScreen
import com.yushala.app.ui.screens.GlobalTabScreen
import com.yushala.app.ui.screens.HarmoniumTabScreen
import com.yushala.app.ui.screens.ManjeeraTabScreen
import com.yushala.app.ui.screens.SettingsTabScreen
import com.yushala.app.ui.screens.SwarmandalTabScreen
import com.yushala.app.ui.screens.TablaTabScreen
import com.yushala.app.ui.screens.TanpuraTabScreen
import com.yushala.app.ui.screens.TunerTabScreen
import com.yushala.app.ui.theme.GlobalWarmBg
import com.yushala.app.ui.theme.SaffronGold
import com.yushala.app.ui.theme.StudioBg
import com.yushala.app.ui.theme.StudioCard
import com.yushala.app.ui.theme.WarmAmber
import com.yushala.app.ui.theme.YushalaTheme
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            YushalaTheme {
                YushalaRoot()
            }
        }
    }
}

@Composable
private fun YushalaRoot(vm: YushalaViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    var showAboutDialog by remember { mutableStateOf(false) }
    val strings = labelsFor(state.appLanguage)

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.setTunerRunning(true)
    }

    val requestMic: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) vm.setTunerRunning(true) else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBg)
    ) {
        YushalaHeaderBar(
            state = state,
            onToggleRecord = { vm.toggleRecording() },
            onOpenSettings = { vm.selectTab(AppTab.SETTINGS) },
            onOpenTuner = { vm.selectTab(AppTab.TUNER) },
            onOpenCloud = { vm.selectTab(AppTab.CLOUD) },
            onOpenAbout = { showAboutDialog = true }
        )

        YushalaSubHeaderBar(
            activeTab = state.activeTab,
            language = state.appLanguage,
            onSelectSession = { vm.selectTab(AppTab.GLOBAL) },
            onSelectFx = { vm.selectTab(AppTab.FX) },
            onToggleMic = { vm.setShowMicOverlay(true) },
            micActive = state.tunerRunning || state.showMicOverlay
        )

        if (state.statusBanner != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SaffronGold)
                    .clickable {
                        if (state.availableUpdate != null && (state.statusBanner ?: "").contains("Update")) {
                            vm.openUpdateDialog()
                        } else {
                            vm.clearBanner()
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = state.statusBanner ?: "",
                    color = Color(0xFF240905),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            YushalaInstrumentRail(
                state = state,
                onSelectTab = { vm.selectTab(it) },
                onToggleMasterPlay = { vm.togglePlay() },
                onToggleTabla = { vm.setTablaEnabled(!state.tablaEnabled) },
                onToggleHarmonium = { vm.setHarmonium(enabled = !state.harmoniumEnabled) },
                onToggleTanpura1 = { vm.updateTanpura1 { it.copy(enabled = !it.enabled) } },
                onToggleTanpura2 = { vm.updateTanpura2 { it.copy(enabled = !it.enabled) } },
                onToggleSwarmandal = { vm.setSwarmandal(enabled = !state.swarmandalEnabled) },
                onToggleManjeera = { vm.setManjeera(enabled = !state.manjeeraEnabled) }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (state.activeTab == AppTab.GLOBAL) GlobalWarmBg else StudioBg)
            ) {
                when (state.activeTab) {
                    AppTab.GLOBAL -> GlobalTabScreen(state, vm)
                    AppTab.TANPURA -> TanpuraTabScreen(state, vm)
                    AppTab.TABLA -> TablaTabScreen(state, vm)
                    AppTab.HARMONIUM -> HarmoniumTabScreen(state, vm)
                    AppTab.SWARMANDAL, AppTab.VIBRAPHONE -> SwarmandalTabScreen(state, vm)
                    AppTab.MANJEERA -> ManjeeraTabScreen(state, vm)
                    AppTab.FX -> FxTabScreen(state, vm)
                    AppTab.TUNER -> TunerTabScreen(state, vm, onRequestMicPermission = requestMic)
                    AppTab.CLOUD -> CloudTabScreen(state, vm)
                    AppTab.SETTINGS -> SettingsTabScreen(state, vm)
                }
            }
        }
    }

    if (state.showMicOverlay) {
        AlertDialog(
            onDismissRequest = { vm.setShowMicOverlay(false) },
            containerColor = StudioCard,
            title = { Text("Mic & Recording Mix", color = WarmAmber, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Mute Mic", color = Color.White, fontSize = 12.sp)
                        StudioToggle(checked = state.micMuted, onCheckedChange = { vm.setMicMuted(it) })
                    }
                    StudioSlider(
                        label = "Mic Input Level",
                        value = state.micMonitorLevel,
                        valueText = "${(state.micMonitorLevel * 100).roundToInt()}%",
                        onValueChange = { vm.setMicMonitorLevel(it) }
                    )
                    StudioSlider(
                        label = "Recording Music Level",
                        value = state.recordingMusicLevel,
                        valueText = "${(state.recordingMusicLevel * 100).roundToInt()}%",
                        onValueChange = { vm.setRecordingMusicLevel(it) }
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Headphones Connected", color = Color.White, fontSize = 12.sp)
                        StudioToggle(checked = state.headphonesConnected, onCheckedChange = { vm.setHeadphonesConnected(it) })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Live Mic Monitor", color = Color.White, fontSize = 12.sp)
                        StudioToggle(checked = state.headphoneMonitor, onCheckedChange = { vm.setHeadphoneMonitor(it) })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setShowMicOverlay(false)
                    vm.selectTab(AppTab.TUNER)
                    if (!state.tunerRunning) requestMic()
                }) { Text("OPEN TUNER", color = SaffronGold) }
            },
            dismissButton = {
                TextButton(onClick = { vm.setShowMicOverlay(false) }) { Text(strings.close, color = Color.LightGray) }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = StudioCard,
            title = { Text(strings.aboutTitle, color = WarmAmber, fontWeight = FontWeight.Bold) },
            text = { Text(strings.aboutBody, color = Color.White, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text(strings.close, color = SaffronGold) }
            }
        )
    }

    val pendingUpdate = state.availableUpdate
    if (state.showUpdateDialog && pendingUpdate != null) {
        val progress = state.updateDownloadProgress
        val sizeMb = pendingUpdate.apkSizeBytes / (1024.0 * 1024.0)
        AlertDialog(
            onDismissRequest = { if (progress == null) vm.dismissUpdateDialog() },
            containerColor = StudioCard,
            title = { Text("${strings.appUpdatesTitle}: ${pendingUpdate.tagName} ${strings.updateAvailableSuffix}", color = WarmAmber, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (sizeMb > 0.1) "${"%.1f".format(sizeMb)} MB • ${strings.updateKeepsData}"
                        else strings.updateKeepsData,
                        color = SaffronGold,
                        fontSize = 12.sp
                    )
                    if (pendingUpdate.releaseNotes.isNotBlank()) {
                        Text(
                            text = pendingUpdate.releaseNotes.take(420),
                            color = Color.White,
                            fontSize = 11.sp
                        )
                    }
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = SaffronGold
                        )
                        Text(
                            text = "${strings.downloading} ${(progress * 100).roundToInt()}%",
                            color = Color.LightGray,
                            fontSize = 11.sp
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = progress == null,
                    onClick = { vm.downloadAndInstallUpdate() }
                ) { Text(if (progress == null) strings.downloadAndInstall else strings.downloading, color = SaffronGold) }
            },
            dismissButton = {
                if (progress == null) {
                    TextButton(onClick = { vm.dismissUpdateDialog() }) { Text(strings.later, color = Color.LightGray) }
                }
            }
        )
    }
}
