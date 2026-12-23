package com.yushala.app.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yushala.app.data.Swara
import com.yushala.app.data.YushalaUiState
import com.yushala.app.ui.YushalaViewModel
import com.yushala.app.ui.components.StudioCard
import com.yushala.app.ui.components.StudioSlider
import com.yushala.app.ui.components.StudioToggle
import com.yushala.app.ui.theme.MutedSand
import com.yushala.app.ui.theme.SaffronGold
import com.yushala.app.ui.theme.SoftCream
import com.yushala.app.ui.theme.StudioBorder
import com.yushala.app.ui.theme.StudioSurface
import com.yushala.app.ui.theme.WarmAmber
import kotlin.math.roundToInt

@Composable
fun HarmoniumTabScreen(
    state: YushalaUiState,
    vm: YushalaViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioCard(
            title = "Melody / Harmonium (Lehra)",
            subtitle = "Synced to ${state.activeRaga.name} • ${state.activeTaal.name} • Oct ${state.harmoniumOctave}",
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val isFav = state.activeRagaId in state.favoriteRagaIds
                    Text(
                        text = if (isFav) "★" else "☆",
                        color = WarmAmber,
                        fontSize = 22.sp,
                        modifier = Modifier
                            .clickable { vm.toggleFavoriteRaga(state.activeRagaId) }
                            .padding(end = 8.dp)
                    )
                    StudioToggle(checked = state.harmoniumEnabled, onCheckedChange = { vm.setHarmonium(enabled = it) })
                }
            }
        ) {
            StudioSlider(
                label = "Harmonium Volume",
                value = state.harmoniumVolume,
                valueText = "${(state.harmoniumVolume * 100).roundToInt()}%",
                onValueChange = { vm.setHarmonium(volume = it) }
            )
            StudioSlider(
                label = "Bellows Sustain / Release",
                value = state.harmoniumSustain,
                valueText = "${(state.harmoniumSustain * 100).roundToInt()}%",
                onValueChange = { vm.setHarmonium(sustain = it) }
            )
            StudioSlider(
                label = "Lehra Difficulty",
                value = state.harmoniumDifficulty,
                valueText = if (state.harmoniumDifficulty < 0.35f) "Beginner" else if (state.harmoniumDifficulty < 0.7f) "Intermediate" else "Advanced",
                onValueChange = { vm.setHarmoniumExtras(difficulty = it) }
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Octave", color = SoftCream, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { vm.setHarmoniumExtras(octave = state.harmoniumOctave - 1) }, colors = ButtonDefaults.buttonColors(containerColor = StudioSurface, contentColor = WarmAmber)) { Text("-") }
                    Text("${state.harmoniumOctave}", color = WarmAmber, fontWeight = FontWeight.Bold)
                    Button(onClick = { vm.setHarmoniumExtras(octave = state.harmoniumOctave + 1) }, colors = ButtonDefaults.buttonColors(containerColor = StudioSurface, contentColor = WarmAmber)) { Text("+") }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Only Notes in Raga", color = SoftCream, fontSize = 12.sp)
                StudioToggle(checked = state.harmoniumOnlyInRaga, onCheckedChange = { vm.setHarmoniumExtras(onlyInRaga = it) })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Hold Notes (Sustain)", color = SoftCream, fontSize = 12.sp)
                StudioToggle(checked = state.harmoniumHoldNotes, onCheckedChange = { vm.setHarmoniumExtras(holdNotes = it) })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Play at Octave (Coupler)", color = SoftCream, fontSize = 12.sp)
                StudioToggle(checked = state.harmoniumPlayAtOctave, onCheckedChange = { vm.setHarmoniumPlayAtOctave(it) })
            }
            StudioSlider(
                label = "Pumping Frequency (Bellows)",
                value = state.harmoniumPumpingFreq,
                valueText = "${(state.harmoniumPumpingFreq * 100).roundToInt()}%",
                onValueChange = { vm.setHarmoniumPumpingFreq(it) }
            )
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.playChord(listOf(0, 7, 12)) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioSurface, contentColor = WarmAmber)
                ) { Text("CHORD Sa-Pa-Sa", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                Button(
                    onClick = { vm.playChord(listOf(0, 5, 12)) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioSurface, contentColor = WarmAmber)
                ) { Text("CHORD Sa-Ma-Sa", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            }
        }

        StudioCard(
            title = "Manual Harmonium Keyboard",
            subtitle = "Tap keys to audition sargam notes in ${state.pitch.label}"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Swara.entries.forEach { swara ->
                    val inRaga = state.activeRaga.aroha.contains(swara) || state.activeRaga.avaroha.contains(swara)
                    val enabled = !state.harmoniumOnlyInRaga || inRaga
                    val keyLabel = if (state.notationMode == "Western") swara.western else swara.label
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(108.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (inRaga) SoftCream else Color(0xFF2B120E))
                            .border(1.dp, if (inRaga) SaffronGold else StudioBorder, RoundedCornerShape(6.dp))
                            .clickable(enabled = enabled) { vm.playManualHarmonium(swara.semitone) }
                            .padding(bottom = 8.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Text(
                            text = keyLabel,
                            color = if (inRaga) Color(0xFF240905) else MutedSand.copy(alpha = if (enabled) 1f else 0.35f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SwarmandalTabScreen(
    state: YushalaUiState,
    vm: YushalaViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Segmented Swarmandal | Vibraphone toggle (matches iShala)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(StudioSurface)
                .border(1.dp, StudioBorder, RoundedCornerShape(10.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (state.swarmandalEnabled) SaffronGold else Color.Transparent)
                    .clickable { vm.setSwarmandal(enabled = true) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "SWARMANDAL",
                    color = if (state.swarmandalEnabled) Color(0xFF240905) else SoftCream,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (state.vibraphoneEnabled) SaffronGold else Color.Transparent)
                    .clickable { vm.setVibraphone(enabled = !state.vibraphoneEnabled) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "VIBRAPHONE ${if (state.vibraphoneEnabled) "ON" else "OFF"}",
                    color = if (state.vibraphoneEnabled) Color(0xFF240905) else SoftCream,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        StudioCard(
            title = "Swarmandal (Trills) • ${state.activeRaga.name}",
            subtitle = "Auto-arpeggio locked to aroha / avaroha",
            trailing = {
                StudioToggle(checked = state.swarmandalEnabled, onCheckedChange = { vm.setSwarmandal(enabled = it) })
            }
        ) {
            StudioSlider(
                label = "Volume",
                value = state.swarmandalVolume,
                valueText = "${(state.swarmandalVolume * 100).roundToInt()}%",
                onValueChange = { vm.setSwarmandal(volume = it) }
            )
            StudioSlider(
                label = "Play Every",
                value = state.swarmandalIntervalSeconds.toFloat(),
                valueText = "${state.swarmandalIntervalSeconds} sec",
                range = 4f..30f,
                onValueChange = { vm.setSwarmandal(intervalSec = it.roundToInt()) }
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Octaves Span", color = SoftCream, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 2, 3).forEach { oct ->
                        val sel = state.swarmandalOctaves == oct
                        Button(
                            onClick = { vm.setSwarmandalOctaves(oct) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (sel) SaffronGold else StudioSurface,
                                contentColor = if (sel) Color(0xFF240905) else SoftCream
                            )
                        ) { Text("$oct", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Trigger on Tilt (Accelerometer)", color = SoftCream, fontSize = 12.sp)
                StudioToggle(checked = state.swarmandalTiltEnabled, onCheckedChange = { vm.setSwarmandalExtras(tilt = it) })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Rotate Strings Layout", color = SoftCream, fontSize = 12.sp)
                StudioToggle(checked = state.swarmandalRotated, onCheckedChange = { vm.setSwarmandalExtras(rotated = it) })
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.playSwarmandalStrum(ascending = true) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF240905))
                ) { Text("ASC STRUM", fontWeight = FontWeight.Bold) }
                Button(
                    onClick = { vm.playSwarmandalStrum(ascending = false) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioSurface, contentColor = WarmAmber)
                ) { Text("DESC STRUM", fontWeight = FontWeight.Bold) }
            }
        }

        // Interactive string strip
        StudioCard(title = "Manual String Board", subtitle = "Tap any string to pluck its raga note") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.activeRaga.aroha.forEach { swara ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(StudioSurface)
                            .border(1.dp, SaffronGold.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                            .clickable { vm.playManualHarmonium(swara.semitone) }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(swara.label, color = WarmAmber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                                .height(2.dp)
                                .background(SaffronGold)
                        )
                        Text(swara.western, color = MutedSand, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
