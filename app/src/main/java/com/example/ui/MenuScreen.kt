package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.network.AvatarStyle
import com.example.network.UpdateUiState
import com.example.ui.theme.CloudCream
import com.example.ui.theme.CoralBerry
import com.example.ui.theme.DeepLagoonInk
import com.example.ui.theme.GlassLight
import com.example.ui.theme.LagoonBlue
import com.example.ui.theme.MeadowGreen
import com.example.ui.theme.SunAmber

@Composable
fun MenuScreen(
    state: AppUiState,
    onNicknameChange: (String) -> Unit,
    onSelectAvatar: (Int) -> Unit,
    onCreateRoom: () -> Unit,
    onOpenJoinDialog: () -> Unit,
    onCloseJoinDialog: () -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onConfirmJoin: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenUpdates: () -> Unit,
    updateState: UpdateUiState,
    onDismissError: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Sunny low-poly floating island artwork backdrop
        Image(
            painter = painterResource(id = R.drawable.img_island_hero),
            contentDescription = stringResource(id = R.string.cd_hero_background),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x5512344D),
                            Color(0x220E6C8C),
                            Color(0x8812344D)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Backend badge + Roles Guide icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (state.isCloudBackend) MeadowGreen else SunAmber,
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = if (state.isCloudBackend) "🟢 Canlı Çok Oyunculu" else "🏝️ Yerel Deneme Modu",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = if (state.isCloudBackend) CloudCream else DeepLagoonInk,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val hasUpdate = updateState.availableRelease != null
                    Surface(
                        onClick = onOpenUpdates,
                        shape = RoundedCornerShape(50),
                        color = if (hasUpdate) SunAmber else GlassLight,
                        shadowElevation = 4.dp,
                        modifier = Modifier.testTag("menu_update_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = stringResource(id = R.string.cd_update_button),
                                tint = DeepLagoonInk,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (hasUpdate) "Güncelle!" else "v${updateState.currentVersion}",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = DeepLagoonInk
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenGuide,
                        modifier = Modifier
                            .background(GlassLight, CircleShape)
                            .testTag("menu_guide_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HelpOutline,
                            contentDescription = stringResource(id = R.string.cd_guide_button),
                            tint = DeepLagoonInk
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Game Title
            Text(
                text = "🏝️ ${stringResource(id = R.string.app_name)}",
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 40.sp),
                color = CloudCream,
                textAlign = TextAlign.Center
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0x9912344D),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.menu_subtitle),
                    style = MaterialTheme.typography.titleMedium,
                    color = SunAmber,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Main rounded profile & lobby card (Retro Wars-inspired clean structure)
            Card(
                shape = RoundedCornerShape(30.dp),
                colors = CardDefaults.cardColors(containerColor = GlassLight),
                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = state.nickname,
                        onValueChange = onNicknameChange,
                        label = {
                            Text(
                                text = stringResource(id = R.string.label_nickname),
                                style = MaterialTheme.typography.titleMedium
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LagoonBlue,
                            unfocusedBorderColor = Color(0xFFBFD7E3),
                            focusedTextColor = DeepLagoonInk,
                            unfocusedTextColor = DeepLagoonInk,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        ),
                        supportingText = {
                            Text(
                                text = "E-posta, gerçek isim veya telefon gerekmez.",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nickname_input")
                    )

                    Text(
                        text = stringResource(id = R.string.label_avatar),
                        style = MaterialTheme.typography.titleMedium,
                        color = DeepLagoonInk
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(AvatarStyle.ALL) { avatar ->
                            val selected = avatar.id == state.avatarId
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onSelectAvatar(avatar.id) }
                                    .background(if (selected) avatar.bodyColor.copy(alpha = 0.22f) else Color.White)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) avatar.bodyColor else Color(0xFFD5E6EE),
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("avatar_choice_${avatar.id}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(avatar.bodyColor)
                                ) {
                                    Text(text = avatar.emoji, fontSize = 24.sp)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = avatar.labelTr,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = DeepLagoonInk
                                )
                            }
                        }
                    }

                    if (state.errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CoralBerry.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, CoralBerry.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onDismissError)
                        ) {
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = DeepLagoonInk,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Big Kid-Friendly Action Buttons
                    Button(
                        onClick = onCreateRoom,
                        enabled = !state.isBusy,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MeadowGreen,
                            contentColor = CloudCream
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("create_room_button")
                    ) {
                        if (state.isBusy) {
                            CircularProgressIndicator(
                                color = CloudCream,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AddCircle,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(id = R.string.btn_create_room),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }

                    Button(
                        onClick = onOpenJoinDialog,
                        enabled = !state.isBusy,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LagoonBlue,
                            contentColor = CloudCream
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("join_room_open_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GroupAdd,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${stringResource(id = R.string.btn_join_room)} (4 Haneli Kod)",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp)
                        )
                    }
                }
            }

            if (!state.isCloudBackend) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xB812344D),
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .widthIn(max = 520.dp)
                ) {
                    Text(
                        text = "Çevrimiçi 2–4 kişilik Firebase için app/google-services.json dosyasını ekle. Şimdilik 'Oda Aç' ile 3B adayı hemen deneyebilirsin!",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = CloudCream,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }

    if (state.showJoinDialog) {
        Dialog(onDismissRequest = onCloseJoinDialog) {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = CloudCream)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(id = R.string.btn_join_room),
                            style = MaterialTheme.typography.headlineMedium,
                            color = DeepLagoonInk
                        )
                        IconButton(onClick = onCloseJoinDialog) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Kapat",
                                tint = DeepLagoonInk
                            )
                        }
                    }

                    OutlinedTextField(
                        value = state.joinCodeInput,
                        onValueChange = onJoinCodeChange,
                        placeholder = { Text(stringResource(id = R.string.label_join_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(20.dp),
                        textStyle = MaterialTheme.typography.headlineMedium.copy(
                            textAlign = TextAlign.Center,
                            letterSpacing = 8.sp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_code_input")
                    )

                    if (state.errorMessage != null) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoralBerry,
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = onConfirmJoin,
                        enabled = state.joinCodeInput.length == 4 && !state.isBusy,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MeadowGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("join_room_confirm_button")
                    ) {
                        Text(
                            text = "Katıl!",
                            style = MaterialTheme.typography.titleLarge,
                            color = CloudCream
                        )
                    }
                }
            }
        }
    }
}
