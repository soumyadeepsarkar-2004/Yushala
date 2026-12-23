package com.yushala.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yushala.app.data.TanpuraSettings
import com.yushala.app.data.TanpuraStringPreset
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

private val TANPURA_MODELS = listOf(
    "Male Classic 1", "Male Deep 2", "Female Warm 1", "Female Bright 2",
    "Tanjore Concert", "Miraj Rich", "Kolkata Soft", "Electronic Pure",
    "Surpeti Hybrid", "Low Bass Drone"
)

@Composable
fun TanpuraTabScreen(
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
        TanpuraSlotCard(
            slot = 1,
            title = "Tanpura 1 (Primary Drone)",
            settings = state.tanpura1,
            spacing = state.tanpuraSpacing,
            onSelectSpacing = { vm.setTanpuraSpacing(it) },
            onSwitchStrings = { vm.switchTanpuraStrings(1) },
            onToggle = { vm.updateTanpura1 { t -> t.copy(enabled = it) } },
            onSelectModel = { model -> vm.updateTanpura1 { t -> t.copy(modelName = model) } },
            onSelectPreset = { vm.setTanpuraPreset(1, it) },
            onVolumeChange = { v -> vm.updateTanpura1 { t -> t.copy(volume = v) } },
            onSpeedChange = { s -> vm.updateTanpura1 { t -> t.copy(speed = s) } },
            onBuzzChange = { b -> vm.updateTanpura1 { t -> t.copy(jawariBuzz = b) } },
            onPanChange = { p -> vm.updateTanpura1 { t -> t.copy(pan = p) } },
            onStringGain = { idx, g -> vm.updateTanpuraString(1, idx) { it.copy(gain = g) } },
            onStringDecay = { idx, d -> vm.updateTanpuraString(1, idx) { it.copy(decay = d) } }
        )

        TanpuraSlotCard(
            slot = 2,
            title = "Tanpura 2 (Layer / Harmony)",
            settings = state.tanpura2,
            spacing = state.tanpuraSpacing,
            onSelectSpacing = { vm.setTanpuraSpacing(it) },
            onSwitchStrings = { vm.switchTanpuraStrings(2) },
            onToggle = { vm.updateTanpura2 { t -> t.copy(enabled = it) } },
            onSelectModel = { model -> vm.updateTanpura2 { t -> t.copy(modelName = model) } },
            onSelectPreset = { vm.setTanpuraPreset(2, it) },
            onVolumeChange = { v -> vm.updateTanpura2 { t -> t.copy(volume = v) } },
            onSpeedChange = { s -> vm.updateTanpura2 { t -> t.copy(speed = s) } },
            onBuzzChange = { b -> vm.updateTanpura2 { t -> t.copy(jawariBuzz = b) } },
            onPanChange = { p -> vm.updateTanpura2 { t -> t.copy(pan = p) } },
            onStringGain = { idx, g -> vm.updateTanpuraString(2, idx) { it.copy(gain = g) } },
            onStringDecay = { idx, d -> vm.updateTanpuraString(2, idx) { it.copy(decay = d) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TanpuraSlotCard(
    slot: Int,
    title: String,
    settings: TanpuraSettings,
    spacing: String,
    onSelectSpacing: (String) -> Unit,
    onSwitchStrings: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onSelectModel: (String) -> Unit,
    onSelectPreset: (TanpuraStringPreset) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onBuzzChange: (Float) -> Unit,
    onPanChange: (Float) -> Unit,
    onStringGain: (Int, Float) -> Unit,
    onStringDecay: (Int, Float) -> Unit
) {
    StudioCard(
        title = title,
        subtitle = "${settings.modelName} • ${settings.preset.label} • Spacing: $spacing",
        trailing = { StudioToggle(checked = settings.enabled, onCheckedChange = onToggle) }
    ) {
        Text("String Tuning (Pa / Ma / Ni / Dha / Sa)", color = MutedSand, fontSize = 11.sp)
        FlowRow(
            modifier = Modifier.padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Even", "After 1st & last", "Traditional").forEach { sp ->
                val selected = sp == spacing
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) SaffronGold else StudioSurface)
                        .border(1.dp, if (selected) WarmAmber else StudioBorder, RoundedCornerShape(8.dp))
                        .clickable { onSelectSpacing(sp) }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(sp, color = if (selected) Color(0xFF1A1208) else SoftCream, fontSize = 10.sp)
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF6B2B08))
                    .border(1.dp, SaffronGold, RoundedCornerShape(8.dp))
                    .clickable { onSwitchStrings() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text("SWITCH ORDER", color = WarmAmber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        FlowRow(
            modifier = Modifier.padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TanpuraStringPreset.entries.forEach { preset ->
                val selected = preset == settings.preset
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) SaffronGold else StudioSurface)
                        .border(1.dp, if (selected) WarmAmber else StudioBorder, RoundedCornerShape(8.dp))
                        .clickable { onSelectPreset(preset) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = preset.label,
                        color = if (selected) Color(0xFF1A1208) else SoftCream,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        StudioSlider("Volume", settings.volume, "${(settings.volume * 100).roundToInt()}%", onValueChange = onVolumeChange)
        StudioSlider("Pluck Speed", settings.speed, "${(settings.speed * 100).roundToInt()}%", onValueChange = onSpeedChange)
        StudioSlider("Jawari Buzz", settings.jawariBuzz, "${(settings.jawariBuzz * 100).roundToInt()}%", onValueChange = onBuzzChange)
        StudioSlider("Stereo Pan", settings.pan, if (settings.pan == 0f) "Center" else if (settings.pan < 0f) "L ${(-settings.pan * 100).roundToInt()}" else "R ${(settings.pan * 100).roundToInt()}", range = -1f..1f, onValueChange = onPanChange)

        Text("Tanpura Model (10 Pro Variants)", color = MutedSand, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        FlowRow(
            modifier = Modifier.padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TANPURA_MODELS.forEach { model ->
                val selected = model == settings.modelName
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) SaffronGold else StudioSurface)
                        .border(1.dp, if (selected) WarmAmber else StudioBorder, RoundedCornerShape(8.dp))
                        .clickable { onSelectModel(model) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = model,
                        color = if (selected) Color(0xFF1A1208) else SoftCream,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Text("Per-String Edit (Gain & Decay)", color = WarmAmber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        settings.strings.forEach { str ->
            StudioSlider(
                label = "String ${str.index + 1} (${str.label}) Gain",
                value = str.gain,
                valueText = "${(str.gain * 100).roundToInt()}%",
                onValueChange = { onStringGain(str.index, it) }
            )
            StudioSlider(
                label = "String ${str.index + 1} (${str.label}) Decay",
                value = str.decay,
                valueText = "${(str.decay * 100).roundToInt()}%",
                onValueChange = { onStringDecay(str.index, it) }
            )
        }
    }
}
