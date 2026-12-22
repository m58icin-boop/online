package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.game.GraphicsQuality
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

/**
 * Landscape-first Menu HUD floating translucently above the live orbiting 3D island.
 */
@Composable
fun MenuScreen(
    state: AppUiState,
    onNicknameChange: (String) -> Unit,
    onSelectAvatar: (Int) -> Unit,
    onHeroPreviewTap: () -> Unit = {},
    onPlayClick: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenUpdates: () -> Unit,
    onToggleAudio: () -> Unit = {},
    onSelectGraphicsQuality: (GraphicsQuality) -> Unit,
    updateState: UpdateUiState,
    onDismissError: () -> Unit
) {
    val selectedAvatar = AvatarStyle.byId(state.avatarId)
    val heroGear = state.heroGear

    Box(modifier = Modifier.fillMaxSize()) {
        // Lighter atmospheric scrim so the live orbiting island and left-side 3D hero pop vividly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0x4212344D),
                            Color(0x1412344D),
                            Color(0x5212344D)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT PANE: Compact top header, clear center window for live animated 3D hero, bottom hero badge
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.Start
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (state.isCloudBackend) MeadowGreen else SunAmber,
                            shadowElevation = 4.dp
                        ) {
                            Text(
                                text = if (state.isCloudBackend) "🟢 Canlı" else "🏝️ Deneme",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = if (state.isCloudBackend) CloudCream else DeepLagoonInk,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }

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
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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
                            onClick = onToggleAudio,
                            modifier = Modifier
                                .background(GlassLight, CircleShape)
                                .testTag("menu_audio_button")
                        ) {
                            Icon(
                                imageVector = if (state.audioEnabled) {
                                    Icons.Rounded.VolumeUp
                                } else {
                                    Icons.Rounded.VolumeOff
                                },
                                contentDescription = stringResource(id = R.string.cd_audio_toggle),
                                tint = DeepLagoonInk
                            )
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

                    Text(
                        text = "🏝️ ${stringResource(id = R.string.app_name)}",
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp),
                        color = CloudCream
                    )
                }

                // Open unobstructed stage where the live animated 3D hero renders; tap to trigger action pose
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            onClick = onHeroPreviewTap
                        )
                        .testTag("hero_preview_stage")
                )

                // Selected hero identity & live combat stats card anchored right beneath the 3D hero pedestal
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xCC12344D),
                    border = BorderStroke(2.dp, selectedAvatar.bodyColor.copy(alpha = 0.85f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("selected_hero_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(selectedAvatar.bodyColor)
                        ) {
                            Text(text = selectedAvatar.emoji, fontSize = 19.sp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedAvatar.labelTr} · ${selectedAvatar.roleLabelTr}",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                                color = CloudCream
                            )
                            Text(
                                text = "⚔️ ${heroGear.totalAttack(selectedAvatar)}  ·  🛡️ ${heroGear.totalArmor(selectedAvatar)}  ·  ❤️ ${heroGear.totalMaxHp(selectedAvatar)}",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = SunAmber
                            )
                        }
                    }
                }
            }

            // RIGHT PANE: Compact glass profile & action card
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = GlassLight),
                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
                modifier = Modifier
                    .weight(1.12f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = state.nickname,
                        onValueChange = onNicknameChange,
                        label = {
                            Text(
                                text = stringResource(id = R.string.label_nickname),
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LagoonBlue,
                            unfocusedBorderColor = Color(0xFFBFD7E3),
                            focusedTextColor = DeepLagoonInk,
                            unfocusedTextColor = DeepLagoonInk,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nickname_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(id = R.string.label_avatar),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                            color = DeepLagoonInk
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFFEAF4FA),
                            border = BorderStroke(1.dp, LagoonBlue.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "⭐ Lv.${state.heroGear.heroLevel} · ⚔️ ${state.heroGear.weaponLv} · 🛡️ ${state.heroGear.armorLv}",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = DeepLagoonInk,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(AvatarStyle.ALL) { avatar ->
                            val selected = avatar.id == state.avatarId
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectAvatar(avatar.id) }
                                    .background(if (selected) avatar.bodyColor.copy(alpha = 0.22f) else Color.White)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) avatar.bodyColor else Color(0xFFD5E6EE),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("avatar_choice_${avatar.id}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(avatar.bodyColor)
                                ) {
                                    Text(text = avatar.emoji, fontSize = 22.sp)
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = avatar.labelTr,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = DeepLagoonInk
                                )
                                Text(
                                    text = avatar.roleLabelTr,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = Color(0xFF4B6B7D)
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Kaşif deneyimi",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = DeepLagoonInk
                            )
                            Text(
                                text = "${state.heroGear.heroXp}/${state.heroGear.xpToNextLevel} XP",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = DeepLagoonInk
                            )
                        }
                        LinearProgressIndicator(
                            progress = { state.heroGear.xpProgress },
                            color = LagoonBlue,
                            trackColor = Color(0xFFDCEBF2),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        Text(
                            text = "Boss ödülleri seviye, saldırı, zırh ve canını geliştirir.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                            color = Color(0xFF4B6B7D)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("menu_graphics_quality"),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Grafik kalitesi",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = DeepLagoonInk
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            GraphicsQuality.entries.forEach { quality ->
                                FilterChip(
                                    selected = state.graphicsQuality == quality,
                                    onClick = { onSelectGraphicsQuality(quality) },
                                    label = {
                                        Text(
                                            text = when (quality) {
                                                GraphicsQuality.LOW -> "Düşük"
                                                GraphicsQuality.MEDIUM -> "Orta"
                                                GraphicsQuality.HIGH -> "Yüksek"
                                            },
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp)
                                        )
                                    },
                                    modifier = Modifier.testTag(
                                        "graphics_quality_${quality.name.lowercase()}"
                                    )
                                )
                            }
                        }
                        Text(
                            text = "Gölge ${state.graphicsQuality.shadowMapResolution}px · MSAA ${state.graphicsQuality.msaaSamples}×; MSAA yeniden açılışta uygulanır.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                            color = Color(0xFF4B6B7D)
                        )
                    }

                    if (state.errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CoralBerry.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, CoralBerry.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onDismissError)
                        ) {
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = DeepLagoonInk,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Button(
                        onClick = onPlayClick,
                        enabled = !state.isBusy,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MeadowGreen,
                            contentColor = CloudCream
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("play_open_rooms_button")
                    ) {
                        if (state.isBusy) {
                            CircularProgressIndicator(
                                color = CloudCream,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(id = R.string.btn_play),
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp)
                            )
                        }
                    }
                }
            }
        }
    }
}
