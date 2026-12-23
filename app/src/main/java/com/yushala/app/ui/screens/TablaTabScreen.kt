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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yushala.app.data.BeatMarker
import com.yushala.app.data.PitchName
import com.yushala.app.data.TablaBol
import com.yushala.app.data.YushalaUiState
import com.yushala.app.ui.YushalaViewModel
import com.yushala.app.ui.components.StudioCard
import com.yushala.app.ui.components.StudioSlider
import com.yushala.app.ui.components.StudioToggle
import com.yushala.app.ui.theme.DeepTerracotta
import com.yushala.app.ui.theme.MutedSand
import com.yushala.app.ui.theme.SaffronGold
import com.yushala.app.ui.theme.SoftCream
import com.yushala.app.ui.theme.StudioBorder
import com.yushala.app.ui.theme.StudioSurface
import com.yushala.app.ui.theme.WarmAmber
import kotlin.math.roundToInt

private val TABLA_MODELS = listOf("Tabla 1 (Standard)", "Tabla 2 (Concert)", "Tabla 3 (Low Pitch Pro)")
private val MANUAL_BOLS = listOf(
    TablaBol.DHA, TablaBol.DHIN, TablaBol.TIN, TablaBol.TA,
    TablaBol.NA, TablaBol.GE, TablaBol.GHE, TablaBol.TE,
    TablaBol.RE, TablaBol.KE, TablaBol.KAT, TablaBol.TUN
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TablaTabScreen(
    state: YushalaUiState,
    vm: YushalaViewModel
) {
    val taal = state.activeTaal
    val currentBol = taal.bols.getOrElse(state.currentBeat) { TablaBol.REST }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Beat Count Display Box (matches iShala)
        StudioCard(
            title = "Beat Count • ${taal.name} (${taal.matras})",
            subtitle = "${taal.category} • Vibhags: ${taal.vibhags.joinToString("-")}",
            trailing = { StudioToggle(checked = state.tablaEnabled, onCheckedChange = { vm.setTablaEnabled(it) }) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioSurface)
                    .border(1.dp, SaffronGold, RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("CURRENT BOL", color = MutedSand, fontSize = 10.sp)
                    Text(
                        text = currentBol.label.uppercase(),
                        color = WarmAmber,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    val marker = taal.markers[state.currentBeat]
                    Text(
                        text = marker?.let {
                            when (it) {
                                BeatMarker.SAM -> "SAM (X)"
                                BeatMarker.KHALI -> "KHALI (0)"
                                else -> "TAALI (${it.symbol})"
                            }
                        } ?: "MATRA",
                        color = if (marker == BeatMarker.SAM) DeepTerracotta else SaffronGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${state.currentBeat + 1} / ${taal.matras}",
                        color = SoftCream,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (idx in 0 until taal.matras) {
                    val isCurrent = idx == state.currentBeat
                    val marker = taal.markers[idx]
                    val bol = taal.bols.getOrElse(idx) { TablaBol.REST }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    isCurrent -> SaffronGold
                                    marker == BeatMarker.SAM -> Color(0xFF7A1414)
                                    marker == BeatMarker.KHALI -> Color(0xFF2E120C)
                                    else -> StudioSurface
                                }
                            )
                            .border(
                                1.dp,
                                if (isCurrent) WarmAmber else StudioBorder.copy(alpha = 0.6f),
                                RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${idx + 1}${marker?.symbol?.let { " $it" } ?: ""}",
                                color = if (isCurrent) Color(0xFF240905) else MutedSand,
                                fontSize = 9.sp
                            )
                            Text(
                                text = bol.label,
                                color = if (isCurrent) Color(0xFF240905) else SoftCream,
                                fontSize = 11.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        // Cycle / Taal Selector
        StudioCard(title = "Cycle (Taal Library)") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.taals.forEach { item ->
                    val selected = item.id == state.activeTaalId
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) SaffronGold else StudioSurface)
                            .border(1.dp, if (selected) WarmAmber else StudioBorder, RoundedCornerShape(8.dp))
                            .clickable { vm.selectTaal(item) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${item.name} (${item.matras})",
                            color = if (selected) Color(0xFF240905) else SoftCream,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        // Tabla Model, Independent Volumes & Tuning
        StudioCard(title = "Tabla & Bayan Controls", subtitle = state.tablaModel) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TABLA_MODELS.forEach { model ->
                    val selected = model == state.tablaModel
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) SaffronGold else StudioSurface)
                            .border(1.dp, if (selected) WarmAmber else StudioBorder, RoundedCornerShape(8.dp))
                            .clickable { vm.setTablaModel(model) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = model,
                            color = if (selected) Color(0xFF240905) else SoftCream,
                            fontSize = 11.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            StudioSlider(
                label = "Right Drum (Tabla / Dayan) Volume",
                value = state.tablaVolume,
                valueText = "${(state.tablaVolume * 100).roundToInt()}%",
                onValueChange = { vm.setTablaVolumes(it, state.bayanVolume) }
            )
            StudioSlider(
                label = "Left Drum (Bayan / Dagga) Volume",
                value = state.bayanVolume,
                valueText = "${(state.bayanVolume * 100).roundToInt()}%",
                onValueChange = { vm.setTablaVolumes(state.tablaVolume, it) }
            )
            StudioSlider(
                label = "Bayan Tuning Offset",
                value = state.bayanTuneOffset.toFloat(),
                valueText = "${state.bayanTuneOffset} st",
                range = -24f..0f,
                onValueChange = { vm.setBayanTuneOffset(it.roundToInt()) }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Enable Fills & Variations", color = SoftCream, fontSize = 12.sp)
                StudioToggle(checked = state.tablaFillsEnabled, onCheckedChange = { vm.setTablaFills(it) })
            }
            Text("Tune Tabla On: ${state.tablaTunePitch.label}", color = MutedSand, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                listOf(PitchName.C3, PitchName.C_SHARP_3, PitchName.D3, PitchName.D_SHARP_3, PitchName.E3, PitchName.F3, PitchName.G3, PitchName.A3).forEach { p ->
                    val selected = p == state.tablaTunePitch
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) SaffronGold else StudioSurface)
                            .border(1.dp, if (selected) WarmAmber else StudioBorder, RoundedCornerShape(6.dp))
                            .clickable { vm.setTablaTunePitch(p) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(p.label, color = if (selected) Color(0xFF240905) else SoftCream, fontSize = 11.sp)
                    }
                }
            }
        }

        // Manual Play Tabla Pads + Custom Loop Recorder (Pro)
        StudioCard(
            title = "Manual Tabla Play Pad & Loop Recorder",
            subtitle = if (state.isLoopRecording) "Recording hits... tap STOP LOOP to save" else "Tap any bol to play live",
            trailing = {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (state.isLoopRecording) DeepTerracotta else StudioSurface)
                        .border(1.dp, if (state.isLoopRecording) Color.White else SaffronGold, RoundedCornerShape(8.dp))
                        .clickable { vm.toggleLoopRecording("tabla") }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (state.isLoopRecording) "STOP LOOP" else "REC LOOP",
                        color = if (state.isLoopRecording) Color.White else WarmAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // Visual Left Dagga / Bayan Drumhead Pad
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Color(0xFF4B2418))
                        .border(4.dp, SaffronGold, androidx.compose.foundation.shape.CircleShape)
                        .clickable { vm.playManualTabla(TablaBol.GHE) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(Color(0xFF1A1210)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("DAGGA", color = WarmAmber, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
                // Visual Right Dayan / Tabla Drumhead Pad
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Color(0xFFD8B892))
                        .border(4.dp, SaffronGold, androidx.compose.foundation.shape.CircleShape)
                        .clickable { vm.playManualTabla(TablaBol.NA) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(Color(0xFF1E1714)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("DAYAN", color = WarmAmber, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MANUAL_BOLS.forEach { bol ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (bol.hasBayan) Color(0xFF6B2B08) else StudioSurface)
                            .border(1.dp, SaffronGold, RoundedCornerShape(10.dp))
                            .clickable { vm.playManualTabla(bol) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(bol.label, color = WarmAmber, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (state.customLoops.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("Saved Custom Loops", color = MutedSand, fontSize = 11.sp)
                FlowRow(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.customLoops.forEach { loop ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SaffronGold)
                                    .clickable { vm.playCustomLoop(loop) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text("▶ ${loop.name}", color = Color(0xFF240905), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(StudioSurface)
                                    .border(1.dp, SaffronGold, RoundedCornerShape(8.dp))
                                    .clickable { vm.publishCustomLoop(loop) }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text("↑ CLOUD", color = WarmAmber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
