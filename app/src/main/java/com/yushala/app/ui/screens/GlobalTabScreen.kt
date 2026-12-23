package com.yushala.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yushala.app.data.PitchName
import com.yushala.app.data.RagaDef
import com.yushala.app.data.Swara
import com.yushala.app.data.TanpuraStringPreset
import com.yushala.app.data.TempoFamily
import com.yushala.app.data.YushalaUiState
import com.yushala.app.ui.YushalaViewModel
import com.yushala.app.ui.components.StudioCard
import com.yushala.app.ui.components.StudioSlider
import com.yushala.app.ui.components.StudioToggle
import com.yushala.app.ui.theme.MutedSand
import com.yushala.app.ui.theme.SaffronGold
import com.yushala.app.ui.theme.SoftCream
import com.yushala.app.ui.theme.StudioBorder
import com.yushala.app.ui.theme.StudioCard as CardBg
import com.yushala.app.ui.theme.StudioSurface
import com.yushala.app.ui.theme.WarmAmber
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalTabScreen(
    state: YushalaUiState,
    vm: YushalaViewModel
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var showRagaEditor by remember { mutableStateOf(false) }
    var newSessionName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Session Manager
        StudioCard(
            title = "Session Manager",
            subtitle = "Active: ${state.activeSession.name}"
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.sessions.forEach { preset ->
                    val selected = preset.id == state.activeSessionId
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) SaffronGold else StudioSurface)
                            .border(1.dp, if (selected) WarmAmber else StudioBorder, RoundedCornerShape(8.dp))
                            .clickable { vm.loadSession(preset) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = preset.name,
                            color = if (selected) Color(0xFF1A1208) else SoftCream,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showSaveDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF1A1208))
                ) {
                    Text("SAVE AS")
                }
                OutlinedButton(onClick = { vm.deleteActiveSession() }) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = SoftCream)
                    Spacer(Modifier.width(4.dp))
                    Text("DELETE", color = SoftCream)
                }
            }
        }

        // Tuned On (Root Pitch Sa)
        StudioCard(
            title = "Tuned On (Root Pitch Sa)",
            subtitle = String.format(Locale.US, "%.2f Hz • A4 = %.0f Hz", state.rootFreqHz, state.a4Hz),
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.auditionPitch(state.pitch) }) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Audition pitch", tint = WarmAmber)
                    }
                    TextButton(onClick = { vm.autoTuneFromMic() }) {
                        Text("AUTO", color = SaffronGold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PitchName.entries.forEach { p ->
                    val selected = p == state.pitch
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) SaffronGold else StudioSurface)
                            .border(1.dp, if (selected) WarmAmber else StudioBorder, RoundedCornerShape(8.dp))
                            .clickable {
                                vm.setPitch(p)
                                vm.auditionPitch(p)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = p.label,
                            color = if (selected) Color(0xFF1A1208) else SoftCream,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Raga Selector & Edit Ragas
        val raga = state.activeRaga
        StudioCard(
            title = "Raga Selection",
            subtitle = "${raga.thaat} Thaat • ${raga.timeOfDay} • Vadi ${raga.vadi.label} / Samvadi ${raga.samvadi.label}",
            trailing = {
                TextButton(onClick = { showRagaEditor = true }) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = SaffronGold)
                    Spacer(Modifier.width(4.dp))
                    Text("EDIT RAGAS", color = SaffronGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.ragas.forEach { item ->
                    val selected = item.id == state.activeRagaId
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) SaffronGold else StudioSurface)
                            .border(1.dp, if (selected) WarmAmber else StudioBorder, RoundedCornerShape(8.dp))
                            .clickable { vm.selectRaga(item) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = item.name,
                            color = if (selected) Color(0xFF1A1208) else SoftCream,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Aroha: ${raga.aroha.joinToString(" ") { it.label }}\nAvaroha: ${raga.avaroha.joinToString(" ") { it.label }}",
                color = MutedSand,
                fontSize = 11.sp
            )
        }

        // Tempo / BPM / Auto-Accelerate
        StudioCard(
            title = "Tempo & BPM",
            subtitle = "${state.tempoFamily.label} • Cycle #${state.cycleCount}"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { vm.setBpm(state.bpm - 2) },
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioSurface)
                        .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease BPM", tint = SoftCream)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${state.bpm}",
                        color = WarmAmber,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text("BPM", color = MutedSand, fontSize = 11.sp)
                }
                IconButton(
                    onClick = { vm.setBpm(state.bpm + 2) },
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioSurface)
                        .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase BPM", tint = SoftCream)
                }
                Button(
                    onClick = { vm.tapTempo() },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioSurface, contentColor = WarmAmber)
                ) {
                    Text("TAP")
                }
            }
            StudioSlider(
                label = "Fine BPM Control",
                value = state.bpm.toFloat(),
                valueText = "${state.bpm} BPM",
                range = 20f..340f,
                onValueChange = { vm.setBpm(it.roundToInt()) }
            )
            Spacer(Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TempoFamily.entries.forEach { family ->
                    val selected = family == state.tempoFamily
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) SaffronGold else StudioSurface)
                            .border(1.dp, if (selected) WarmAmber else StudioBorder, RoundedCornerShape(8.dp))
                            .clickable { vm.setTempoFamily(family) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = family.label,
                            color = if (selected) Color(0xFF1A1208) else SoftCream,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { vm.setBpm((state.bpm / 2).coerceAtLeast(20)) },
                    modifier = Modifier.weight(1f)
                ) { Text("BPM ÷ 2", color = WarmAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { vm.setBpm((state.bpm * 2).coerceAtMost(340)) },
                    modifier = Modifier.weight(1f)
                ) { Text("BPM × 2", color = WarmAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Auto-Accelerate Riyaz", color = SoftCream, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "+${state.accelerateStepBpm} BPM every ${state.accelerateEveryCycles} cycles • Till ${state.accelerateTillBpm} BPM",
                        color = MutedSand,
                        fontSize = 11.sp
                    )
                }
                StudioToggle(checked = state.autoAccelerate, onCheckedChange = { vm.setAutoAccelerate(it) })
            }
            if (state.autoAccelerate) {
                StudioSlider(
                    label = "Increase by (BPM)",
                    value = state.accelerateStepBpm.toFloat(),
                    valueText = "+${state.accelerateStepBpm} BPM",
                    range = 1f..20f,
                    onValueChange = { vm.updateAccelerateParams(it.roundToInt(), state.accelerateEveryCycles) }
                )
                StudioSlider(
                    label = "Every (Cycles)",
                    value = state.accelerateEveryCycles.toFloat(),
                    valueText = "Every ${state.accelerateEveryCycles} cycle(s)",
                    range = 1f..16f,
                    onValueChange = { vm.updateAccelerateParams(state.accelerateStepBpm, it.roundToInt()) }
                )
                StudioSlider(
                    label = "Till BPM Cap",
                    value = state.accelerateTillBpm.toFloat(),
                    valueText = "${state.accelerateTillBpm} BPM",
                    range = 60f..340f,
                    onValueChange = { vm.setAccelerateTillBpm(it.roundToInt()) }
                )
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = CardBg,
            title = { Text("Save Session As", color = WarmAmber) },
            text = {
                OutlinedTextField(
                    value = newSessionName,
                    onValueChange = { newSessionName = it },
                    label = { Text("Session Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.saveSessionAs(newSessionName)
                    newSessionName = ""
                    showSaveDialog = false
                }) { Text("SAVE", color = SaffronGold) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("CANCEL", color = MutedSand) }
            }
        )
    }

    if (showRagaEditor) {
        RagaEditorDialog(
            activeRaga = state.activeRaga,
            onUpdateCents = { swara, cents -> vm.updateRagaSwaraCents(swara, cents) },
            onPlayRaga = { vm.playRagaPreview() },
            onResetShrutis = { vm.resetActiveRagaShrutis() },
            onSaveNew = { name ->
                val base = state.activeRaga
                vm.saveCustomRaga(
                    base.copy(
                        id = "custom_${UUID.randomUUID()}",
                        name = name.trim().ifEmpty { "Custom Raga" },
                        thaat = "Custom",
                        defaultTanpura = TanpuraStringPreset.PA_SA_SA_SA,
                        isCustom = true
                    )
                )
            },
            onDismiss = { showRagaEditor = false }
        )
    }
}

@Composable
private fun RagaEditorDialog(
    activeRaga: RagaDef,
    onUpdateCents: (Swara, Int) -> Unit,
    onPlayRaga: () -> Unit,
    onResetShrutis: () -> Unit,
    onSaveNew: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var customName by remember { mutableStateOf("${activeRaga.name} Custom") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = { Text("Microtonal Shruti Editor (${activeRaga.name})", color = WarmAmber, fontSize = 16.sp) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onPlayRaga,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF1A1208))
                    ) { Text("PLAY RAGA", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = onResetShrutis, modifier = Modifier.weight(1f)) {
                        Text("RESET 0¢", fontSize = 11.sp, color = SoftCream)
                    }
                }
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Save copy as custom raga") },
                    singleLine = true
                )
                Spacer(Modifier.height(6.dp))
                activeRaga.aroha.distinct().filter { it != Swara.SA }.forEach { sw ->
                    val current = activeRaga.swaraCents[sw] ?: 0
                    StudioSlider(
                        label = "${sw.label} (${sw.western})",
                        value = current.toFloat(),
                        valueText = "${if (current >= 0) "+" else ""}$current ¢",
                        range = -50f..50f,
                        onValueChange = { onUpdateCents(sw, it.roundToInt()) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSaveNew(customName)
                onDismiss()
            }) { Text("SAVE COPY", color = SaffronGold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("DONE", color = MutedSand) }
        }
    )
}
