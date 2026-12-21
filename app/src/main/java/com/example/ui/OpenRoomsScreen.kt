package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.network.AvatarStyle
import com.example.network.OpenRoomInfo
import com.example.network.RoomStatus
import com.example.ui.theme.CloudCream
import com.example.ui.theme.CoralBerry
import com.example.ui.theme.DeepLagoonInk
import com.example.ui.theme.GlassLight
import com.example.ui.theme.LagoonBlue
import com.example.ui.theme.MeadowGreen
import com.example.ui.theme.SunAmber

/**
 * Code-free Open Rooms Browser floating over the live 3D island orbit.
 * Pressing "Oyna" opens this list so players can jump into any available room with one tap.
 */
@Composable
fun OpenRoomsScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onDismissError: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0x8812344D), Color(0x5512344D), Color(0x8812344D))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar: Back, Title + count badge, Refresh, Create Open Room
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .background(GlassLight, CircleShape)
                            .testTag("open_rooms_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Geri",
                            tint = DeepLagoonInk
                        )
                    }
                    Text(
                        text = stringResource(id = R.string.title_open_rooms),
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp),
                        color = CloudCream
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xAA12344D),
                        border = BorderStroke(1.dp, SunAmber.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "${state.openRooms.size} oda",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = SunAmber,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .background(GlassLight, CircleShape)
                            .testTag("open_rooms_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Listeyi yenile",
                            tint = DeepLagoonInk
                        )
                    }
                    Button(
                        onClick = onCreateRoom,
                        enabled = !state.isBusy,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MeadowGreen,
                            contentColor = CloudCream
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_rooms_create_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddCircle,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(id = R.string.btn_create_room),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp)
                        )
                    }
                }
            }

            if (state.errorMessage != null) {
                Surface(
                    onClick = onDismissError,
                    shape = RoundedCornerShape(14.dp),
                    color = CoralBerry.copy(alpha = 0.92f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CloudCream,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Main rooms card container
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = GlassLight),
                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    state.openRoomsLoading && state.openRooms.isEmpty() -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = LagoonBlue)
                                Text(
                                    text = "Açık odalar aranıyor...",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = DeepLagoonInk
                                )
                            }
                        }
                    }

                    state.openRoomsError != null -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = CoralBerry,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = state.openRoomsError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DeepLagoonInk,
                                    textAlign = TextAlign.Center
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = onRefresh,
                                        colors = ButtonDefaults.buttonColors(containerColor = LagoonBlue),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Tekrar Dene", color = CloudCream)
                                    }
                                    Button(
                                        onClick = onCreateRoom,
                                        colors = ButtonDefaults.buttonColors(containerColor = MeadowGreen),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Yeni Oda Kur", color = CloudCream)
                                    }
                                }
                            }
                        }
                    }

                    state.openRooms.isEmpty() -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Group,
                                    contentDescription = null,
                                    tint = LagoonBlue,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "Şu an açık oda yok",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = DeepLagoonInk
                                )
                                Text(
                                    text = "İlk odayı sen kur, diğer oyuncular listeden tek dokunuşla katılsın!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DeepLagoonInk.copy(alpha = 0.78f),
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onCreateRoom,
                                    enabled = !state.isBusy,
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MeadowGreen),
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("empty_create_room_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddCircle,
                                        contentDescription = null,
                                        tint = CloudCream
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "İlk Odayı Sen Kur",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CloudCream
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("open_rooms_list")
                        ) {
                            items(state.openRooms, key = { it.roomId }) { room ->
                                OpenRoomRowCard(
                                    room = room,
                                    isBusy = state.isBusy,
                                    onJoin = { onJoinRoom(room.roomId) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenRoomRowCard(
    room: OpenRoomInfo,
    isBusy: Boolean,
    onJoin: () -> Unit
) {
    val hostAvatar = AvatarStyle.byId(room.hostAvatar)
    val isFull = room.playerCount >= room.maxPlayers
    val isWaiting = room.status == RoomStatus.LOBBY

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, if (isWaiting) MeadowGreen.copy(alpha = 0.35f) else SunAmber.copy(alpha = 0.45f)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Host hero badge
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(hostAvatar.bodyColor)
            ) {
                Text(text = hostAvatar.emoji, fontSize = 22.sp)
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = room.roomName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DeepLagoonInk,
                    maxLines = 1
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isWaiting) MeadowGreen.copy(alpha = 0.16f) else SunAmber.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = if (isWaiting) "Bekliyor" else "Oyunda",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isWaiting) Color(0xFF15803D) else Color(0xFF92400E),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = LagoonBlue.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "👥 ${room.playerCount}/${room.maxPlayers}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = DeepLagoonInk,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = hostAvatar.labelTr,
                        style = MaterialTheme.typography.bodySmall,
                        color = DeepLagoonInk.copy(alpha = 0.65f)
                    )
                }
            }

            Button(
                onClick = onJoin,
                enabled = !isFull && !isBusy,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isFull) Color(0xFF94A3B8) else LagoonBlue,
                    contentColor = CloudCream
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("join_open_room_${room.roomId}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isFull) "Dolu" else "Katıl",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp)
                )
            }
        }
    }
}
