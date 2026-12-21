package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.network.AvatarStyle
import com.example.network.PlayerNetState
import com.example.network.Role
import com.example.network.RoleDistributor
import com.example.network.VoiceChatUiState
import com.example.world.IslandWorldData
import com.example.ui.theme.CloudCream
import com.example.ui.theme.CoralBerry
import com.example.ui.theme.DeepLagoonInk
import com.example.ui.theme.GlassLight
import com.example.ui.theme.LagoonBlue
import com.example.ui.theme.MeadowGreen
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SunAmber
import java.util.Locale

/**
 * Landscape two-column waiting room floating above the live 3D island orbit.
 */
@Composable
fun LobbyScreen(
    state: AppUiState,
    voiceState: VoiceChatUiState,
    onToggleMic: () -> Unit,
    onToggleVoice: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onToggleReady: () -> Unit,
    onStartGame: () -> Unit,
    onSelectMap: (Int) -> Unit,
    onLeave: () -> Unit
) {
    val snapshot = state.roomSnapshot
    val players = snapshot?.players?.values?.sortedBy { it.uid }.orEmpty()
    val hostUid = snapshot?.meta?.hostUid
    val isHost = hostUid == state.selfUid
    val hostPlayer = players.firstOrNull { it.uid == hostUid }
    val roomTitle = "${hostPlayer?.name ?: "Keşif"}'in Adası"
    val selfPlayer = players.firstOrNull { it.uid == state.selfUid }
    val roleMasks = RoleDistributor.assignRoleMasks(players.map { it.uid })
    val canStart = isHost && players.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x6612344D))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // LEFT PANE: Header, 3-digit room code + countdown, voice chat card & actions
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bekleme Odası",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp),
                        color = CloudCream
                    )
                    IconButton(
                        onClick = onLeave,
                        modifier = Modifier
                            .background(CoralBerry, CircleShape)
                            .testTag("lobby_leave_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                            contentDescription = stringResource(id = R.string.btn_leave),
                            tint = CloudCream
                        )
                    }
                }

                // Public Open Room Header Card (no room code required!)
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = SunAmber),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = DeepLagoonInk,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.label_open_room).uppercase(),
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = DeepLagoonInk
                            )
                        }
                        Text(
                            text = roomTitle,
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                            color = DeepLagoonInk,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MeadowGreen
                            ) {
                                Text(
                                    text = "Açık Listede",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                    color = CloudCream,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = DeepLagoonInk.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "👥 ${players.size}/4 oyuncu",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                    color = DeepLagoonInk,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Voice Chat Card
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (voiceState.isVoiceEnabled && !voiceState.isMicMuted && voiceState.hasMicPermission) {
                            MeadowGreen
                        } else {
                            Color(0xCC12344D)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🎙️ ${voiceState.statusTextTr}",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                                color = CloudCream
                            )
                            Text(
                                text = if (voiceState.isCloudActive) {
                                    "Bağlı: ${voiceState.connectedPeerCount} arkadaş"
                                } else {
                                    "Otomatik açılır"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                color = CloudCream.copy(alpha = 0.9f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    if (!voiceState.hasMicPermission) {
                                        onRequestMicPermission()
                                    } else {
                                        onToggleMic()
                                    }
                                },
                                modifier = Modifier
                                    .background(Color(0x55000000), CircleShape)
                                    .testTag("lobby_mic_button")
                            ) {
                                Icon(
                                    imageVector = if (voiceState.isMicMuted || !voiceState.hasMicPermission) {
                                        Icons.Rounded.MicOff
                                    } else {
                                        Icons.Rounded.Mic
                                    },
                                    contentDescription = "Mikrofonu aç veya kapat",
                                    tint = CloudCream
                                )
                            }
                            IconButton(
                                onClick = onToggleVoice,
                                modifier = Modifier
                                    .background(
                                        if (voiceState.isVoiceEnabled) CoralBerry else LagoonBlue,
                                        CircleShape
                                    )
                                    .testTag("lobby_voice_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (voiceState.isVoiceEnabled) Icons.Rounded.CallEnd else Icons.Rounded.Mic,
                                    contentDescription = "Sesli sohbeti kapat veya aç",
                                    tint = CloudCream
                                )
                            }
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xCC12344D)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isHost) "Harita seç · ${IslandWorldData.mapOption(snapshot?.meta?.mapId ?: 0).nameTr}"
                            else "Seçilen harita · ${IslandWorldData.mapOption(snapshot?.meta?.mapId ?: 0).nameTr}",
                            style = MaterialTheme.typography.titleSmall,
                            color = CloudCream
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IslandWorldData.maps.forEach { map ->
                                val selected = map.id == (snapshot?.meta?.mapId ?: 0)
                                Surface(
                                    onClick = { if (isHost) onSelectMap(map.id) },
                                    enabled = isHost,
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) Color(map.accentHex) else DeepLagoonInk.copy(alpha = 0.52f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("lobby_map_${map.id}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = map.nameTr,
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                            color = CloudCream,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = IslandWorldData.mapOption(snapshot?.meta?.mapId ?: 0).descriptionTr,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                            color = CloudCream.copy(alpha = 0.78f)
                        )
                    }
                }

                // Bottom buttons: Hazırım & Host Start
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val ready = selfPlayer?.ready == true
                    Button(
                        onClick = onToggleReady,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (ready) Color(0xFF0E6C8C) else LagoonBlue,
                            contentColor = CloudCream
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("lobby_ready_button")
                    ) {
                        Icon(
                            imageVector = if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (ready) stringResource(id = R.string.btn_ready) else stringResource(id = R.string.btn_not_ready),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp)
                        )
                    }

                    if (isHost) {
                        Button(
                            onClick = onStartGame,
                            enabled = canStart && !state.isBusy,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MeadowGreen,
                                contentColor = CloudCream
                            ),
                            modifier = Modifier
                                .weight(1.1f)
                                .height(52.dp)
                                .testTag("lobby_start_button")
                        ) {
                            Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(id = R.string.btn_start_game),
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp)
                            )
                        }
                    }
                }
            }

            // RIGHT PANE: 2×2 Grid of Co-op Player Slots + Helper Tip
            Column(
                modifier = Modifier
                    .weight(1.15f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (row in 0 until 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for (col in 0 until 2) {
                            val index = row * 2 + col
                            val player = players.getOrNull(index)
                            Box(modifier = Modifier.weight(1f)) {
                                if (player != null) {
                                    val mask = roleMasks[player.uid] ?: player.roleMask
                                    val assignedRoles = Role.rolesFromMask(mask)
                                    LobbyPlayerCard(
                                        player = player,
                                        assignedRoles = assignedRoles,
                                        isHost = player.uid == snapshot?.meta?.hostUid,
                                        isSelf = player.uid == state.selfUid
                                    )
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = Color(0x44FFFFFF),
                                        border = BorderStroke(2.dp, Color(0x66FFFFFF)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(112.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(12.dp)
                                        ) {
                                            Text(
                                                text = "⏳ Boş koltuk\nOyuncu bekleniyor...",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = CloudCream,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xB812344D),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isHost && players.size < 2) {
                            "İstersen hemen başlayabilirsin; diğer oyuncular açık odalar listesinden oyuna katılabilir!"
                        } else {
                            "💡 Her oyuncu tüm 4 gücü kullanabilir — köprü kurun, bulmacaları çözün ve kristalleri birlikte yakın!"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = if (isHost && players.size < 2) SunAmber else CloudCream,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (state.errorMessage != null) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFFD166)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LobbyPlayerCard(
    player: PlayerNetState,
    assignedRoles: List<Role>,
    isHost: Boolean,
    isSelf: Boolean
) {
    val avatar = AvatarStyle.byId(player.avatar)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = GlassLight),
        border = if (isSelf) BorderStroke(3.dp, SunAmber) else null,
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(avatar.bodyColor)
                ) {
                    Text(text = avatar.emoji, fontSize = 20.sp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = player.name + if (isSelf) " (Sen)" else "",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                        color = DeepLagoonInk,
                        maxLines = 1
                    )
                    if (isHost) {
                        Text(
                            text = "👑 Oda Sahibi",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp),
                            color = DeepLagoonInk
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = if (player.ready) MeadowGreen else Color(0xFFE0ECF2)
                ) {
                    Text(
                        text = if (player.ready) "✓" else "…",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (player.ready) CloudCream else MutedSlate,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                assignedRoles.forEach { role ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = role.composeColor.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = "${role.emoji} ${role.titleTr}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp),
                            color = DeepLagoonInk,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
