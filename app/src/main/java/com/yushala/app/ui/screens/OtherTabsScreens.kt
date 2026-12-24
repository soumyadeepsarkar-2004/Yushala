package com.yushala.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.yushala.app.update.AppUpdater
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yushala.app.data.InstrumentFx
import com.yushala.app.data.InstrumentId
import com.yushala.app.data.YushalaUiState
import com.yushala.app.ui.YushalaViewModel
import com.yushala.app.ui.labelsFor
import com.yushala.app.ui.components.StudioCard
import com.yushala.app.ui.components.StudioSlider
import com.yushala.app.ui.components.StudioToggle
import com.yushala.app.ui.theme.DeepTerracotta
import com.yushala.app.ui.theme.EmeraldOk
import com.yushala.app.ui.theme.MutedSand
import com.yushala.app.ui.theme.SaffronGold
import com.yushala.app.ui.theme.SoftCream
import com.yushala.app.ui.theme.StudioBorder
import com.yushala.app.ui.theme.StudioSurface
import com.yushala.app.ui.theme.WarmAmber
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val MANJEERA_MODELS = listOf(
    "Temple Brass 1", "Soft Ghungroo 2", "Bright Kartal 3",
    "Deep Bell 4", "Light Tingsha 5", "Concert Cymbal 6"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManjeeraTabScreen(state: YushalaUiState, vm: YushalaViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioCard(
            title = "Manjeera (Hand Cymbals)",
            subtitle = state.manjeeraModel,
            trailing = {
                StudioToggle(checked = state.manjeeraEnabled, onCheckedChange = { vm.setManjeera(enabled = it) })
            }
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MANJEERA_MODELS.forEach { model ->
                    val selected = model == state.manjeeraModel
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) SaffronGold else StudioSurface)
                            .border(1.dp, if (selected) WarmAmber else StudioBorder, RoundedCornerShape(8.dp))
                            .clickable { vm.setManjeera(model = model) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(model, color = if (selected) Color(0xFF240905) else SoftCream, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            StudioSlider(
                label = "Manjeera Volume",
                value = state.manjeeraVolume,
                valueText = "${(state.manjeeraVolume * 100).roundToInt()}%",
                onValueChange = { vm.setManjeera(volume = it) }
            )
            Text("Manjeera Cycle", color = MutedSand, fontSize = 11.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Single stroke on Sam", "Sam & Taali", "Every beat", "Off-beats").forEach { cyc ->
                    val sel = state.manjeeraCycle == cyc
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) SaffronGold else StudioSurface)
                            .border(1.dp, if (sel) WarmAmber else StudioBorder, RoundedCornerShape(8.dp))
                            .clickable { vm.setManjeeraExtras(cycle = cyc) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) { Text(cyc, color = if (sel) Color(0xFF240905) else SoftCream, fontSize = 10.sp) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Speed Multiplier", color = SoftCream, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..4).forEach { mult ->
                        val sel = state.manjeeraSpeedMult == mult
                        Button(
                            onClick = { vm.setManjeeraExtras(speedMult = mult) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (sel) SaffronGold else StudioSurface,
                                contentColor = if (sel) Color(0xFF240905) else SoftCream
                            )
                        ) { Text("x$mult", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioSurface)
                    .border(2.dp, SaffronGold, RoundedCornerShape(14.dp))
                    .clickable { vm.playManjeeraHit() },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(SaffronGold),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = "Hit Manjeera", tint = Color(0xFF240905), modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("TAP TO STRIKE MANJEERA", color = WarmAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FxTabScreen(state: YushalaUiState, vm: YushalaViewModel) {
    val fx = state.fxMap[state.selectedFxInstrument] ?: InstrumentFx()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioCard(
            title = "FX Channel Selector",
            subtitle = "Per-instrument & Master DSP",
            trailing = {
                Button(
                    onClick = { vm.updateSelectedFx { InstrumentFx() } },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioSurface, contentColor = WarmAmber)
                ) { Text("RESET", fontSize = 11.sp) }
            }
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InstrumentId.entries.forEach { id ->
                    val selected = id == state.selectedFxInstrument
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) SaffronGold else StudioSurface)
                            .border(1.dp, if (selected) WarmAmber else StudioBorder, RoundedCornerShape(8.dp))
                            .clickable { vm.selectFxInstrument(id) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(id.label, color = if (selected) Color(0xFF240905) else SoftCream, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }

        StudioCard(
            title = "EQ (${state.selectedFxInstrument.label})",
            trailing = { StudioToggle(checked = fx.eqEnabled, onCheckedChange = { e -> vm.updateSelectedFx { it.copy(eqEnabled = e) } }) }
        ) {
            StudioSlider("Low", fx.eqLow, "${(fx.eqLow * 100).roundToInt()}%") { v -> vm.updateSelectedFx { it.copy(eqLow = v) } }
            StudioSlider("Mid", fx.eqMid, "${(fx.eqMid * 100).roundToInt()}%") { v -> vm.updateSelectedFx { it.copy(eqMid = v) } }
            StudioSlider("High", fx.eqHigh, "${(fx.eqHigh * 100).roundToInt()}%") { v -> vm.updateSelectedFx { it.copy(eqHigh = v) } }
        }

        StudioCard(
            title = "REVERB & SPACE",
            trailing = { StudioToggle(checked = fx.reverbEnabled, onCheckedChange = { e -> vm.updateSelectedFx { it.copy(reverbEnabled = e) } }) }
        ) {
            StudioSlider("Room Size", fx.reverbRoomSize, "${(fx.reverbRoomSize * 100).roundToInt()}%") { v -> vm.updateSelectedFx { it.copy(reverbRoomSize = v) } }
            StudioSlider("Dry", fx.reverbDry, "${(fx.reverbDry * 100).roundToInt()}%") { v -> vm.updateSelectedFx { it.copy(reverbDry = v) } }
            StudioSlider("Wet Mix", fx.reverbWet, "${(fx.reverbWet * 100).roundToInt()}%") { v -> vm.updateSelectedFx { it.copy(reverbWet = v, reverb = v) } }
            StudioSlider("Stereo Width", fx.reverbWidth, "${(fx.reverbWidth * 100).roundToInt()}%") { v -> vm.updateSelectedFx { it.copy(reverbWidth = v) } }
        }

        StudioCard(
            title = "COMPRESSOR",
            trailing = { StudioToggle(checked = fx.compEnabled, onCheckedChange = { e -> vm.updateSelectedFx { it.copy(compEnabled = e) } }) }
        ) {
            StudioSlider("Threshold", fx.compThreshold, "${(fx.compThreshold * 100).roundToInt()}%") { v -> vm.updateSelectedFx { it.copy(compThreshold = v) } }
            StudioSlider("Factor (Ratio)", fx.compFactor, String.format(Locale.US, "%.1f:1", 1f + fx.compFactor * 6f)) { v -> vm.updateSelectedFx { it.copy(compFactor = v) } }
            StudioSlider("Attack", fx.compAttack, "${(fx.compAttack * 100).roundToInt()}%") { v -> vm.updateSelectedFx { it.copy(compAttack = v) } }
            StudioSlider("Release", fx.compRelease, "${(fx.compRelease * 100).roundToInt()}%") { v -> vm.updateSelectedFx { it.copy(compRelease = v) } }
        }

        StudioCard(title = "ENVELOPE (ADSR)") {
            StudioSlider("Attack", fx.attack, "${(fx.attack * 100).roundToInt()}%") { v -> vm.updateSelectedFx { it.copy(attack = v) } }
            StudioSlider("Decay", fx.decay, "${(fx.decay * 100).roundToInt()}%") { v -> vm.updateSelectedFx { it.copy(decay = v) } }
            StudioSlider("Sustain", fx.sustain, "${(fx.sustain * 100).roundToInt()}%") { v -> vm.updateSelectedFx { it.copy(sustain = v) } }
            StudioSlider("Release", fx.release, "${(fx.release * 100).roundToInt()}%") { v -> vm.updateSelectedFx { it.copy(release = v) } }
        }
    }
}

@Composable
fun TunerTabScreen(
    state: YushalaUiState,
    vm: YushalaViewModel,
    onRequestMicPermission: () -> Unit
) {
    val inTune = state.detectedSwara != null && abs(state.detectedCents) <= 12f
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioCard(
            title = "Pitch Detection & Tuner (Pro)",
            subtitle = "Reference Sa: ${state.pitch.label} (${String.format(Locale.US, "%.2f", state.rootFreqHz)} Hz)",
            trailing = {
                StudioToggle(
                    checked = state.tunerRunning,
                    onCheckedChange = { wantRun ->
                        if (wantRun) onRequestMicPermission() else vm.setTunerRunning(false)
                    }
                )
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioSurface)
                    .border(2.dp, if (inTune) EmeraldOk else SaffronGold, RoundedCornerShape(12.dp))
                    .padding(vertical = 22.dp, horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = state.detectedSwara?.label ?: "--",
                        color = if (inTune) EmeraldOk else WarmAmber,
                        fontSize = 52.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (state.detectedHz > 0.0) {
                            String.format(Locale.US, "%.1f Hz • %+.1f cents", state.detectedHz, state.detectedCents)
                        } else {
                            if (state.tunerRunning) "Listening for voice or instrument..." else "Turn toggle ON to start microphone tuner"
                        },
                        color = if (inTune) EmeraldOk else SoftCream,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    // Deviation meter bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF2B0807))
                    ) {
                        val norm = ((state.detectedCents.coerceIn(-50f, 50f) + 50f) / 100f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.06f)
                                .height(12.dp)
                                .align(Alignment.Center)
                                .background(EmeraldOk.copy(alpha = 0.45f))
                        )
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Spacer(Modifier.weight(norm.coerceAtLeast(0.01f)))
                            Box(
                                modifier = Modifier
                                    .width(8.dp)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (inTune) EmeraldOk else DeepTerracotta)
                            )
                            Spacer(Modifier.weight((1f - norm).coerceAtLeast(0.01f)))
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { vm.autoTuneFromMic() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF240905))
            ) {
                Text("AUTOTUNE SA TO DETECTED NOTE", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun SettingsTabScreen(state: YushalaUiState, vm: YushalaViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioCard(title = "Tuning Adjustments", subtitle = "Global A4 Reference & Pitch Shift") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(440.0, 432.0).forEach { freq ->
                    val selected = state.a4Hz == freq
                    Button(
                        onClick = { vm.setA4Hz(freq) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) SaffronGold else StudioSurface,
                            contentColor = if (selected) Color(0xFF240905) else SoftCream
                        )
                    ) {
                        Text("A4 = ${freq.roundToInt()} Hz", fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            StudioSlider(
                label = "Fine Pitch Shift (Cents)",
                value = state.fineTuneCents.toFloat(),
                valueText = "${if (state.fineTuneCents >= 0) "+" else ""}${state.fineTuneCents} ¢",
                range = -100f..100f,
                onValueChange = { vm.setFineTuneCents(it.roundToInt()) }
            )
        }

        StudioCard(title = "Master Audio & Mic Monitor") {
            StudioSlider(
                label = "Master Accompaniment Output",
                value = state.masterVolume,
                valueText = "${(state.masterVolume * 100).roundToInt()}%",
                onValueChange = { vm.setMasterVolume(it) }
            )
            StudioSlider(
                label = "Mic Monitor Level",
                value = state.micMonitorLevel,
                valueText = "${(state.micMonitorLevel * 100).roundToInt()}%",
                onValueChange = { vm.setMicMonitorLevel(it) }
            )
            StudioSlider(
                label = "Max Polyphony (Voice Cap)",
                value = state.maxPolyphony.toFloat(),
                valueText = "${state.maxPolyphony} voices",
                range = 8f..48f,
                onValueChange = { vm.setMaxPolyphony(it.roundToInt()) }
            )
            StudioSlider(
                label = "Visual Beat Latency Offset",
                value = state.visualLatencyMs.toFloat(),
                valueText = "${state.visualLatencyMs} ms",
                range = 0f..300f,
                onValueChange = { vm.setVisualLatencyMs(it.roundToInt()) }
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Autotune Adjusts Fine Cents", color = SoftCream, fontSize = 12.sp)
                StudioToggle(checked = state.autoTuneAdjustCents, onCheckedChange = { vm.setAutoTuneAdjustCents(it) })
            }
        }

        StudioCard(title = "MIDI Keyboard Input (USB / Bluetooth)", subtitle = "${state.midiStatus} • Target: ${state.midiTargetInstrument}") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Harmonium", "Tabla", "Swarmandal").forEach { target ->
                    val sel = target == state.midiTargetInstrument
                    Button(
                        onClick = { vm.setMidiTarget(target) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (sel) SaffronGold else StudioSurface,
                            contentColor = if (sel) Color(0xFF240905) else SoftCream
                        )
                    ) { Text(target, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { vm.scanMidiDevices() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF240905))
            ) {
                Text("SCAN & CONNECT MIDI KEYBOARD", fontWeight = FontWeight.Bold)
            }
        }

        StudioCard(title = "Scale, Notation & Language") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Tempered", "Natural").forEach { m ->
                    val sel = m == state.scaleMode
                    Button(
                        onClick = { vm.setScaleMode(m) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (sel) SaffronGold else StudioSurface,
                            contentColor = if (sel) Color(0xFF240905) else SoftCream
                        )
                    ) { Text(m, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Indian", "Western").forEach { n ->
                    val sel = n == state.notationMode
                    Button(
                        onClick = { vm.setNotationMode(n) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (sel) SaffronGold else StudioSurface,
                            contentColor = if (sel) Color(0xFF240905) else SoftCream
                        )
                    ) { Text("$n Notation", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("English", "हिन्दी", "Français").forEach { lang ->
                    val sel = lang == state.appLanguage
                    Button(
                        onClick = { vm.setAppLanguage(lang) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (sel) SaffronGold else StudioSurface,
                            contentColor = if (sel) Color(0xFF240905) else SoftCream
                        )
                    ) { Text(lang, fontSize = 10.sp) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Headphone Mic Monitor", color = SoftCream, fontSize = 12.sp)
                StudioToggle(checked = state.headphoneMonitor, onCheckedChange = { vm.setHeadphoneMonitor(it) })
            }
        }

        val strings = labelsFor(state.appLanguage)
        StudioCard(title = strings.appUpdatesTitle) {
            val ctx = LocalContext.current
            val currentVer = remember(ctx) { AppUpdater.currentVersionName(ctx) }
            Text("${strings.installedVersionLabel} v$currentVer", color = WarmAmber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            if (state.updateStatus != null) {
                Text(state.updateStatus ?: "", color = MutedSand, fontSize = 11.sp)
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.checkForUpdates(manual = true) },
                    enabled = !state.updateChecking && state.updateDownloadProgress == null,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioSurface, contentColor = SoftCream)
                ) { Text(if (state.updateChecking) strings.checkingUpdates else strings.checkUpdates, fontSize = 11.sp) }
                val upd = state.availableUpdate
                if (upd != null) {
                    Button(
                        onClick = { vm.openUpdateDialog() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF240905))
                    ) { Text("${strings.installUpdatePrefix} ${upd.tagName}", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }

        StudioCard(title = strings.packsTitle) {
            val ctx = LocalContext.current
            if (state.packsStatus != null) {
                Text(state.packsStatus ?: "", color = MutedSand, fontSize = 11.sp)
                Spacer(Modifier.height(4.dp))
            }
            state.samplePacks.forEach { pack ->
                val sizeMb = pack.sizeBytes / (1024.0 * 1024.0)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioSurface)
                        .padding(10.dp)
                ) {
                    Text(pack.name, color = SoftCream, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${pack.contributor} • ${pack.license} • ${"%.1f".format(sizeMb)} MB",
                        color = MutedSand,
                        fontSize = 10.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (pack.creditUrl.isNotBlank()) {
                            Text(
                                "Credit Link",
                                color = WarmAmber,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable {
                                    ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(pack.creditUrl)))
                                }
                            )
                        }
                        if (pack.bundled) {
                            Text("BUNDLED", color = EmeraldOk, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        } else if (pack.isInstalled) {
                            Text("INSTALLED", color = EmeraldOk, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "REMOVE",
                                color = DeepTerracotta,
                                fontSize = 10.sp,
                                modifier = Modifier.clickable { vm.removeSamplePack(pack.id) }
                            )
                        } else if (pack.downloadUrl.isNotBlank()) {
                            val downloadingThis = state.activePackDownloadId == pack.id
                            Text(
                                if (downloadingThis) "DOWNLOADING ${(state.packDownloadProgress * 100).toInt()}%" else "DOWNLOAD",
                                color = SaffronGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable(enabled = state.activePackDownloadId == null) { vm.downloadSamplePack(pack) }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.refreshSamplePacks(silent = false) },
                    enabled = !state.packsLoading,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioSurface, contentColor = SoftCream)
                ) { Text(strings.refreshPacks, fontSize = 10.sp) }
                Button(
                    onClick = {
                        ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://yushala.vercel.app/contribute")))
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF240905))
                ) { Text(strings.contributeBtn, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            }
        }

        StudioCard(title = strings.aboutTitle) {
            val ctx = LocalContext.current
            val currentVer = remember(ctx) { AppUpdater.currentVersionName(ctx) }
            Text(
                text = "Yushala v$currentVer — ${strings.aboutBody.substringAfter("— ", strings.aboutBody)}",
                color = MutedSand,
                fontSize = 12.sp
            )
        }
    }
}
