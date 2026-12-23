package com.yushala.app.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.yushala.app.data.SessionPreset
import com.yushala.app.data.YushalaUiState
import com.yushala.app.ui.YushalaViewModel
import com.yushala.app.ui.components.StudioCard
import com.yushala.app.ui.theme.EmeraldOk
import com.yushala.app.ui.theme.MutedSand
import com.yushala.app.ui.theme.SaffronGold
import com.yushala.app.ui.theme.SoftCream
import com.yushala.app.ui.theme.StudioBorder
import com.yushala.app.ui.theme.StudioSurface
import com.yushala.app.ui.theme.WarmAmber
import java.io.File

@Composable
fun CloudTabScreen(state: YushalaUiState, vm: YushalaViewModel) {
    val context = LocalContext.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var displayName by remember { mutableStateOf("") }
    var useSupabaseAuth by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.cloudLoading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = SaffronGold,
                trackColor = StudioSurface
            )
        }
        // Clean Consumer Account Card (No manual server URL input)
        StudioCard(
            title = "Yushala Cloud Account",
            subtitle = if (state.cloudEmail != null) {
                "Signed in as ${state.cloudDisplayName} (${state.cloudEmail})"
            } else {
                "Optional • Sign in for cloud backup & shared loops"
            }
        ) {
            if (state.cloudEmail == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val activeColors = ButtonDefaults.buttonColors(
                        containerColor = SaffronGold,
                        contentColor = Color(0xFF240905)
                    )
                    val idleColors = ButtonDefaults.buttonColors(
                        containerColor = StudioSurface,
                        contentColor = SoftCream
                    )
                    Button(
                        onClick = { useSupabaseAuth = false },
                        modifier = Modifier.weight(1f),
                        colors = if (!useSupabaseAuth) activeColors else idleColors
                    ) { Text("Yushala Cloud", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { useSupabaseAuth = true },
                        modifier = Modifier.weight(1f),
                        colors = if (useSupabaseAuth) activeColors else idleColors
                    ) { Text("Supabase Auth", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name (for Sign Up)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                tint = WarmAmber
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (useSupabaseAuth) vm.supabaseLogin(email, password)
                            else vm.cloudLogin(email, password)
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF240905))
                    ) { Text("SIGN IN", fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = {
                            val name = displayName.ifBlank { "Musician" }
                            if (useSupabaseAuth) vm.supabaseRegister(email, password, name)
                            else vm.cloudRegister(email, password, name)
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("CREATE ACCOUNT", fontSize = 11.sp, color = WarmAmber) }
                }
                if (useSupabaseAuth) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { vm.supabaseResetPassword(email) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("RESET PASSWORD", fontSize = 11.sp, color = SoftCream) }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "● Connected to Yushala Cloud",
                        color = EmeraldOk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(onClick = { vm.cloudSignOut() }) {
                        Text("SIGN OUT", fontSize = 11.sp, color = WarmAmber)
                    }
                }
            }
        }

        // Backup & Restore + Pull Cloud Items
        StudioCard(title = "Backup, Restore & Community Cloud") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.backupToCloud() },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF240905))
                ) { Text("BACKUP DATA", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { vm.restoreFromCloud() },
                    modifier = Modifier.weight(1f)
                ) { Text("RESTORE DATA", fontSize = 11.sp, color = SoftCream) }
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { vm.pullCloudItems() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = StudioSurface, contentColor = WarmAmber)
            ) { Text("PULL CLOUD ITEMS", fontWeight = FontWeight.Bold) }

            if (state.communityItems.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                state.communityItems.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioSurface)
                            .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
                            .clickable {
                                vm.loadSession(
                                    SessionPreset(
                                        id = item.id,
                                        name = item.name,
                                        pitch = item.pitch,
                                        ragaId = item.ragaId,
                                        taalId = item.taalId,
                                        bpm = item.bpm,
                                        tempoFamily = item.tempoFamily,
                                        a4Hz = item.a4Hz
                                    )
                                )
                            }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, color = WarmAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("by ${item.author} • ${item.bpm} BPM", color = MutedSand, fontSize = 11.sp)
                        }
                        Text("LOAD", color = EmeraldOk, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Saved WAV Session Recordings Manager
        StudioCard(
            title = "Saved WAV Recordings (${state.recordings.size})",
            subtitle = "Recorded via the top red REC button"
        ) {
            if (state.recordings.isEmpty()) {
                Text("No recordings yet. Tap REC in the header to capture a practice session.", color = MutedSand, fontSize = 12.sp)
            } else {
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { vm.stopRecordingPlayback() }) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, tint = SoftCream)
                        Spacer(Modifier.width(4.dp))
                        Text("STOP AUDIO", color = SoftCream, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(4.dp))
                state.recordings.forEach { rec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioSurface)
                            .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.name, color = SoftCream, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("${rec.sizeBytes / 1024} KB • WAV", color = MutedSand, fontSize = 10.sp)
                        }
                        Row {
                            IconButton(onClick = { vm.playRecording(rec) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = EmeraldOk)
                            }
                            IconButton(onClick = {
                                try {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        File(rec.path)
                                    )
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "audio/wav"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share Recording"))
                                } catch (_: Exception) {
                                }
                            }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share", tint = WarmAmber)
                            }
                            IconButton(onClick = { vm.deleteRecording(rec) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MutedSand)
                            }
                        }
                    }
                }
            }
        }
    }
}
