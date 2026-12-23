package com.yushala.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.yushala.app.R
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yushala.app.data.AppTab
import com.yushala.app.data.YushalaUiState
import com.yushala.app.ui.labelsFor
import com.yushala.app.ui.theme.DeepTerracotta
import com.yushala.app.ui.theme.EmeraldOk
import com.yushala.app.ui.theme.MutedSand
import com.yushala.app.ui.theme.SaffronGold
import com.yushala.app.ui.theme.SoftCream
import com.yushala.app.ui.theme.StudioBg
import com.yushala.app.ui.theme.StudioBorder
import com.yushala.app.ui.theme.StudioCard
import com.yushala.app.ui.theme.StudioSurface
import com.yushala.app.ui.theme.WarmAmber

@Composable
fun YushalaHeaderBar(
    state: YushalaUiState,
    onToggleRecord: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTuner: () -> Unit,
    onOpenCloud: () -> Unit,
    onOpenAbout: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val strings = labelsFor(state.appLanguage)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioSurface)
    ) {
        // Top Header Bar: logo + "yushala" wordmark | REC pill | PRO badge | 3-dots menu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.ic_yushala_logo),
                    contentDescription = "Yushala Logo",
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .border(1.dp, WarmAmber, CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "yushala",
                    color = WarmAmber,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = 0.8.sp
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Red REC pill button
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (state.isRecording) DeepTerracotta else Color(0xFF7A1414))
                        .border(1.dp, if (state.isRecording) Color.White else DeepTerracotta, RoundedCornerShape(14.dp))
                        .clickable { onToggleRecord() }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FiberManualRecord,
                        contentDescription = "Record",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("REC", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                // PRO badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(SaffronGold)
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text("PRO", color = Color(0xFF240905), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                }
                // 3-dot Options Menu
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = SoftCream)
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = StudioCard
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.cloudMenu, color = WarmAmber) },
                            onClick = { menuExpanded = false; onOpenCloud() }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.settingsMenu, color = SoftCream) },
                            onClick = { menuExpanded = false; onOpenSettings() }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.tunerMenu, color = SoftCream) },
                            onClick = { menuExpanded = false; onOpenTuner() }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.aboutMenu, color = MutedSand) },
                            onClick = { menuExpanded = false; onOpenAbout() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun YushalaSubHeaderBar(
    activeTab: AppTab,
    language: String = "English",
    onSelectSession: () -> Unit,
    onSelectFx: () -> Unit,
    onToggleMic: () -> Unit,
    micActive: Boolean
) {
    val strings = labelsFor(language)
    val isFx = activeTab == AppTab.FX
    val isSettings = activeTab == AppTab.SETTINGS
    val isSession = !isFx && !isSettings

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioBg)
            .border(width = 1.dp, color = StudioBorder.copy(alpha = 0.45f))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SubTabChip(label = strings.session, selected = isSession, onClick = onSelectSession)
            SubTabChip(label = strings.fx, selected = isFx, onClick = onSelectFx)
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (micActive) EmeraldOk.copy(alpha = 0.25f) else StudioCard)
                .border(1.dp, if (micActive) EmeraldOk else StudioBorder, RoundedCornerShape(8.dp))
                .clickable { onToggleMic() }
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = "Mic Volume & Tuner",
                tint = if (micActive) EmeraldOk else WarmAmber,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(strings.mic, color = if (micActive) EmeraldOk else SoftCream, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SubTabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) SaffronGold else StudioCard)
            .border(1.dp, if (selected) WarmAmber else StudioBorder, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF240905) else SoftCream,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
    }
}

/**
 * Authentic iShala-style left vertical instrument rail with 7 stacked tiles.
 */
@Composable
fun YushalaInstrumentRail(
    state: YushalaUiState,
    onSelectTab: (AppTab) -> Unit,
    onToggleMasterPlay: () -> Unit,
    onToggleTabla: () -> Unit,
    onToggleHarmonium: () -> Unit,
    onToggleTanpura1: () -> Unit,
    onToggleTanpura2: () -> Unit,
    onToggleSwarmandal: () -> Unit,
    onToggleManjeera: () -> Unit
) {
    val strings = labelsFor(state.appLanguage)
    Column(
        modifier = Modifier
            .width(74.dp)
            .fillMaxHeight()
            .background(StudioSurface)
            .border(1.dp, StudioBorder.copy(alpha = 0.4f))
            .verticalScroll(rememberScrollState())
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        RailTile(
            label = strings.global,
            icon = Icons.Rounded.Public,
            selected = state.activeTab == AppTab.GLOBAL,
            enabled = state.isPlaying,
            isMaster = true,
            onSelect = { onSelectTab(AppTab.GLOBAL) },
            onTogglePlay = onToggleMasterPlay
        )
        RailTile(
            label = strings.tabla,
            icon = Icons.Rounded.Album,
            drawableRes = R.drawable.ic_inst_tabla,
            selected = state.activeTab == AppTab.TABLA,
            enabled = state.tablaEnabled,
            onSelect = { onSelectTab(AppTab.TABLA) },
            onTogglePlay = onToggleTabla
        )
        RailTile(
            label = strings.melody,
            icon = Icons.Rounded.Piano,
            drawableRes = R.drawable.ic_inst_harmonium,
            selected = state.activeTab == AppTab.HARMONIUM,
            enabled = state.harmoniumEnabled,
            onSelect = { onSelectTab(AppTab.HARMONIUM) },
            onTogglePlay = onToggleHarmonium
        )
        RailTile(
            label = strings.tanpura1,
            icon = Icons.Rounded.MusicNote,
            drawableRes = R.drawable.ic_inst_tanpura_1,
            selected = state.activeTab == AppTab.TANPURA,
            enabled = state.tanpura1.enabled,
            onSelect = { onSelectTab(AppTab.TANPURA) },
            onTogglePlay = onToggleTanpura1
        )
        RailTile(
            label = strings.tanpura2,
            icon = Icons.Rounded.GraphicEq,
            drawableRes = R.drawable.ic_inst_tanpura_2,
            selected = false,
            enabled = state.tanpura2.enabled,
            onSelect = { onSelectTab(AppTab.TANPURA) },
            onTogglePlay = onToggleTanpura2
        )
        RailTile(
            label = strings.trills,
            icon = Icons.Rounded.Equalizer,
            drawableRes = R.drawable.ic_inst_swarmandal,
            selected = state.activeTab == AppTab.SWARMANDAL || state.activeTab == AppTab.VIBRAPHONE,
            enabled = state.swarmandalEnabled || state.vibraphoneEnabled,
            onSelect = { onSelectTab(AppTab.SWARMANDAL) },
            onTogglePlay = onToggleSwarmandal
        )
        RailTile(
            label = strings.manjeera,
            icon = Icons.Rounded.NotificationsActive,
            drawableRes = R.drawable.ic_inst_manjeera,
            selected = state.activeTab == AppTab.MANJEERA,
            enabled = state.manjeeraEnabled,
            onSelect = { onSelectTab(AppTab.MANJEERA) },
            onTogglePlay = onToggleManjeera
        )
        RailTile(
            label = strings.prefs,
            icon = Icons.Rounded.Settings,
            selected = state.activeTab == AppTab.SETTINGS,
            enabled = false,
            onSelect = { onSelectTab(AppTab.SETTINGS) },
            onTogglePlay = { onSelectTab(AppTab.SETTINGS) }
        )
    }
}

@Composable
private fun RailTile(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    drawableRes: Int? = null,
    isMaster: Boolean = false,
    onSelect: () -> Unit,
    onTogglePlay: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0xFF6B2B08) else StudioCard)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) SaffronGold else StudioBorder.copy(alpha = 0.5f),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onSelect() }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (drawableRes != null) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, if (selected) WarmAmber else StudioBorder, RoundedCornerShape(6.dp))
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) WarmAmber else SoftCream.copy(alpha = 0.85f),
                modifier = Modifier.size(if (isMaster) 22.dp else 18.dp)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = if (selected) WarmAmber else SoftCream,
            fontSize = 9.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .size(if (isMaster) 30.dp else 24.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isMaster && enabled -> DeepTerracotta
                        isMaster -> SaffronGold
                        enabled -> EmeraldOk
                        else -> Color(0xFF2E0807)
                    }
                )
                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                .clickable { onTogglePlay() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isMaster && enabled) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = "Toggle $label",
                tint = if (isMaster && !enabled) Color(0xFF240905) else Color.White,
                modifier = Modifier.size(if (isMaster) 18.dp else 14.dp)
            )
        }
    }
}
