package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
import com.example.ui.theme.CloudCream
import com.example.ui.theme.CoralBerry
import com.example.ui.theme.DeepLagoonInk
import com.example.ui.theme.GlassLight
import com.example.ui.theme.LagoonBlue
import com.example.ui.theme.MeadowGreen
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SunAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LobbyScreen(
    state: AppUiState,
    voiceState: VoiceChatUiState,
    onToggleMic: () -> Unit,
    onToggleVoice: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onShareInvite: () -> Unit,
    onToggleReady: () -> Unit,
    onStartGame: () -> Unit,
    onLeave: () -> Unit
) {
    val snapshot = state.roomSnapshot
    val players = snapshot?.players?.values?.sortedBy { it.uid }.orEmpty()
    val isHost = snapshot?.meta?.hostUid == state.selfUid
    val selfPlayer = players.firstOrNull { it.uid == state.selfUid }
    val roleMasks = RoleDistributor.assignRoleMasks(players.map { it.uid })
    val canStart = isHost && players.size >= 2

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_island_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x8812344D))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bekleme Odası",
                    style = MaterialTheme.typography.headlineMedium,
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

            // Room Code Badge
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = SunAmber),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(id = R.string.label_room_code).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = DeepLagoonInk
                    )
                    Text(
                        text = state.roomCode,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 44.sp,
                            letterSpacing = 10.sp
                        ),
                        color = DeepLagoonInk
                    )
                    Text(
                        text = "Arkadaşlarınla bu 4 haneli kodu paylaş! (${players.size}/4 oyuncu)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DeepLagoonInk,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onShareInvite,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DeepLagoonInk,
                            contentColor = CloudCream
                        ),
                        modifier = Modifier.testTag("lobby_invite_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Arkadaşını davet et",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Davet Gönder",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Auto-connected Voice Chat control card
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (voiceState.isVoiceEnabled && !voiceState.isMicMuted && voiceState.hasMicPermission) {
                        MeadowGreen
                    } else {
                        Color(0xCC12344D)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "🎙️ ${voiceState.statusTextTr}",
                            style = MaterialTheme.typography.titleMedium,
                            color = CloudCream
                        )
                        Text(
                            text = if (voiceState.isCloudActive) {
                                "Sesli bağlı: ${voiceState.connectedPeerCount} arkadaş"
                            } else {
                                "Otomatik açılır — istediğin an kapatabilirsin"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = CloudCream.copy(alpha = 0.9f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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

            // 4 Co-op Player Slots (shows shared roles cleanly when <4 players!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (index in 0 until 4) {
                    val player = players.getOrNull(index)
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
                            shape = RoundedCornerShape(22.dp),
                            color = Color(0x44FFFFFF),
                            border = BorderStroke(2.dp, Color(0x66FFFFFF)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "⏳ Boş koltuk — Oyuncu bekleniyor...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = CloudCream,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)
                            )
                        }
                    }
                }
            }

            // Helpful role sharing note
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xAA12344D),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Text(
                    text = "💡 Oyuncu sayısı 4'ten azsa roller otomatik paylaşılır — her oyuncu birden fazla güç kullanabilir!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CloudCream,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(12.dp)
                )
            }

            if (state.errorMessage != null) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFFFD166)
                )
            }

            // Bottom buttons: Hazırım & Host Start
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val ready = selfPlayer?.ready == true
                Button(
                    onClick = onToggleReady,
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (ready) Color(0xFF0E6C8C) else LagoonBlue,
                        contentColor = CloudCream
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp)
                        .testTag("lobby_ready_button")
                ) {
                    Icon(
                        imageVector = if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (ready) stringResource(id = R.string.btn_ready) else stringResource(id = R.string.btn_not_ready),
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                if (isHost) {
                    Button(
                        onClick = onStartGame,
                        enabled = canStart && !state.isBusy,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MeadowGreen,
                            contentColor = CloudCream
                        ),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(58.dp)
                            .testTag("lobby_start_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(id = R.string.btn_start_game),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            if (isHost && players.size < 2) {
                Text(
                    text = "Başlamak için en az 2 oyuncu gerekli (2, 3 veya 4 kişiyle oynanır).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SunAmber,
                    textAlign = TextAlign.Center
                )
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
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = GlassLight),
        border = if (isSelf) BorderStroke(3.dp, SunAmber) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(avatar.bodyColor)
            ) {
                Text(text = avatar.emoji, fontSize = 26.sp)
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = player.name + if (isSelf) " (Sen)" else "",
                        style = MaterialTheme.typography.titleMedium,
                        color = DeepLagoonInk
                    )
                    if (isHost) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SunAmber
                        ) {
                            Text(
                                text = "👑 Oda Sahibi",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                color = DeepLagoonInk,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    assignedRoles.forEach { role ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = role.composeColor.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "${role.emoji} ${role.titleTr}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = DeepLagoonInk,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = if (player.ready) MeadowGreen else Color(0xFFE0ECF2)
            ) {
                Text(
                    text = if (player.ready) "✓" else "…",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (player.ready) CloudCream else MutedSlate,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}
