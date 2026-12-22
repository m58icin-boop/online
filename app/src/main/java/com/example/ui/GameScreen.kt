package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.network.ActionKind
import com.example.network.PresetEmote
import com.example.network.Role
import com.example.network.RoomMeta
import com.example.network.VoiceChatUiState
import com.example.ui.theme.CloudCream
import com.example.ui.theme.CoralBerry
import com.example.ui.theme.DeepLagoonInk
import com.example.ui.theme.GlassDark
import com.example.ui.theme.LagoonBlue
import com.example.ui.theme.MeadowGreen
import com.example.ui.theme.SunAmber
import kotlin.math.roundToInt

/**
 * Transparent Compose HUD overlay drawn on top of the live libGDX 3D GLSurfaceView.
 */
@Composable
fun GameHudOverlay(
    state: AppUiState,
    voiceState: VoiceChatUiState,
    onToggleMic: () -> Unit,
    onToggleVoice: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onJoystickMove: (Float, Float) -> Unit,
    onCameraDrag: (Float) -> Unit,
    onActionPressed: () -> Unit,
    onSkillPressed: () -> Unit,
    onSelectRole: (Role) -> Unit,
    onOpenQuickChat: () -> Unit,
    onCloseQuickChat: () -> Unit,
    onSelectEmote: (PresetEmote) -> Unit,
    onOpenGuide: () -> Unit,
    onLeaveGame: () -> Unit,
    onPlayAgain: () -> Unit,
    onNextBossWave: () -> Unit = {},
    onCompleteAndExit: () -> Unit,
    onToggleDebug: () -> Unit = {},
    onCopyDebugReport: () -> Unit = {},
    onClearDebugLogs: () -> Unit = {},
    onToggleAudio: () -> Unit = {}
) {
    val hud = state.hud
    val isHost = state.roomSnapshot?.meta?.hostUid == state.selfUid

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()

        // Camera drag layer strictly on the right/upper viewport so bottom-left joystick NEVER spins the camera
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(widthPx, heightPx) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        val inJoystickZone = change.position.x < widthPx * 0.36f &&
                            change.position.y > heightPx * 0.42f
                        if (!inJoystickZone) {
                            onCameraDrag(dragAmount)
                        }
                    }
                }
        )

        // World-projected floating player name tags & emoji speech bubbles
        hud.floatingBubbles.forEach { bubble ->
            val px = (bubble.screenX * widthPx).roundToInt() - 75
            val py = (bubble.screenY * heightPx).roundToInt() - 48
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.offset { IntOffset(px, py) }
            ) {
                if (bubble.emote != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CloudCream,
                        border = BorderStroke(2.dp, SunAmber),
                        shadowElevation = 4.dp
                    ) {
                        Text(
                            text = "${bubble.emote.emoji} ${bubble.emote.textTr}",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                            color = DeepLagoonInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (bubble.isSelf) LagoonBlue else GlassDark
                ) {
                    Text(
                        text = "${bubble.roleEmoji} ${bubble.name}",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                        color = CloudCream,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        hud.bossMarker?.let { marker ->
            val markerWidthPx = with(LocalDensity.current) { 196.dp.roundToPx() }
            val markerHeightPx = with(LocalDensity.current) { 56.dp.roundToPx() }
            val markerCenterX = (marker.screenX * widthPx).roundToInt()
            val markerY = (marker.screenY * heightPx).roundToInt()
            val left = (markerCenterX - markerWidthPx / 2)
                .coerceIn(0, (constraints.maxWidth - markerWidthPx).coerceAtLeast(0))
            val top = (markerY - markerHeightPx - 12)
                .coerceIn(0, (constraints.maxHeight - markerHeightPx).coerceAtLeast(0))
            val bossProgress = if (hud.bossMaxHp > 0) {
                (hud.bossHp.toFloat() / hud.bossMaxHp.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GlassDark,
                border = BorderStroke(1.5.dp, CoralBerry),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .offset { IntOffset(left, top) }
                    .width(196.dp)
                    .testTag("boss_world_marker")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (!marker.isOnScreen) {
                            Icon(
                                imageVector = Icons.Rounded.Navigation,
                                contentDescription = "Boss yönü",
                                tint = SunAmber,
                                modifier = Modifier
                                    .size(15.dp)
                                    .graphicsLayer { rotationZ = marker.bearingDeg }
                            )
                        }
                        Text(
                            text = "${hud.bossNameTr} · Lv.${hud.bossWave}",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                            color = CloudCream,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${hud.bossHp}/${hud.bossMaxHp}",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp),
                            color = SunAmber
                        )
                    }
                    LinearProgressIndicator(
                        progress = { bossProgress },
                        color = CoralBerry,
                        trackColor = Color(0x66FFFFFF),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    if (!marker.isOnScreen) {
                        Text(
                            text = "Boss · ${marker.distance.roundToInt()} m",
                            style = MaterialTheme.typography.labelSmall,
                            color = CloudCream.copy(alpha = 0.82f)
                        )
                    }
                }
            }
        }

        // Main safe-area HUD layout
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // TOP HUD: Crystal progress + Room code + Guide/Leave buttons
            Column(
                modifier = Modifier.align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left group: 4 Crystals status pill + live Ping/FPS pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = GlassDark,
                            border = BorderStroke(2.dp, SunAmber.copy(alpha = 0.8f)),
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                val crystalEmojis = listOf("💚", "💙", "❤️", "💛")
                                crystalEmojis.forEachIndexed { idx, icon ->
                                    val lit = (hud.crystalMask and (1 shl idx)) != 0
                                    Text(
                                        text = if (lit) icon else "▫️",
                                        fontSize = 17.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${hud.litCrystals}/4",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SunAmber
                                )
                            }
                        }

                        PingBadgePill(
                            pingMs = state.pingMs,
                            isCloudBackend = state.isCloudBackend,
                            fps = hud.fps,
                            debugActive = state.showDebugOverlay,
                            onClick = onToggleDebug
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {

                        IconButton(
                            onClick = onToggleAudio,
                            modifier = Modifier
                                .background(GlassDark, CircleShape)
                                .testTag("hud_audio_button")
                        ) {
                            Icon(
                                imageVector = if (state.audioEnabled) {
                                    Icons.Rounded.VolumeUp
                                } else {
                                    Icons.Rounded.VolumeOff
                                },
                                contentDescription = stringResource(id = R.string.cd_audio_toggle),
                                tint = CloudCream
                            )
                        }

                        IconButton(
                            onClick = onOpenGuide,
                            modifier = Modifier
                                .background(GlassDark, CircleShape)
                                .testTag("hud_guide_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HelpOutline,
                                contentDescription = stringResource(id = R.string.cd_guide_button),
                                tint = CloudCream
                            )
                        }

                        IconButton(
                            onClick = onLeaveGame,
                            modifier = Modifier
                                .background(CoralBerry, CircleShape)
                                .testTag("hud_leave_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                contentDescription = stringResource(id = R.string.cd_leave_game),
                                tint = CloudCream
                            )
                        }
                    }
                }

                // Shared Raid Boss HP bar when all 4 crystals are lit and the boss spawns
                AnimatedVisibility(
                    visible = hud.bossActive,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val progress = if (hud.bossMaxHp > 0) {
                        (hud.bossHp.toFloat() / hud.bossMaxHp.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = GlassDark,
                        border = BorderStroke(2.dp, CoralBerry.copy(alpha = 0.9f)),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .width(280.dp)
                            .testTag("boss_hp_bar")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "💀 ${hud.bossNameTr} · Lv.${hud.bossWave}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                    color = CloudCream
                                )
                                Text(
                                    text = "${hud.bossHp}/${hud.bossMaxHp}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                    color = SunAmber
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                color = CoralBerry,
                                trackColor = Color(0x66FFFFFF),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(9.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                        }
                    }
                }

                // Visual-only directional compass arrow pointing toward the active objective
                val guideAngle = hud.guideAngleDeg
                AnimatedVisibility(
                    visible = guideAngle != null && !hud.isCompleted,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val accent = Color(hud.guideColorHex.toInt())
                    Surface(
                        shape = CircleShape,
                        color = GlassDark,
                        border = BorderStroke(2.5.dp, accent),
                        shadowElevation = 8.dp,
                        modifier = Modifier.testTag("guide_arrow_badge")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Navigation,
                                contentDescription = "Hedef yönü",
                                tint = accent,
                                modifier = Modifier
                                    .size(26.dp)
                                    .graphicsLayer {
                                        rotationZ = guideAngle ?: 0f
                                    }
                            )
                            Text(
                                text = hud.guideTargetEmoji,
                                fontSize = 18.sp
                            )
                        }
                    }
                }

                // Brief combat damage/heal/crit toast feedback
                AnimatedVisibility(
                    visible = !hud.combatToastTr.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = CoralBerry,
                        border = BorderStroke(1.5.dp, SunAmber),
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            text = hud.combatToastTr.orEmpty(),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = CloudCream,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = GlassDark,
                border = BorderStroke(
                    width = 1.5.dp,
                    color = if (hud.heroShieldActive) LagoonBlue else CloudCream.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 54.dp)
                    .testTag("hero_status_top_left")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "❤️ ${hud.heroHp}/${hud.heroMaxHp}",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                        color = if (hud.heroHp <= hud.heroMaxHp * 0.3f) CoralBerry else CloudCream
                    )
                    Text(
                        text = "⚔️ Lv.${hud.heroGear.weaponLv}",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                        color = SunAmber
                    )
                    Text(
                        text = "🛡️ Lv.${hud.heroGear.armorLv}",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                        color = if (hud.heroShieldActive) LagoonBlue else CloudCream
                    )
                    Text(
                        text = "⭐ ${hud.heroGear.heroLevel}",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                        color = SunAmber
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GlassDark,
                border = BorderStroke(1.5.dp, Color(hud.guideColorHex.toInt()).copy(alpha = 0.9f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 98.dp)
                    .width(260.dp)
                    .testTag("quest_progress_card")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📜 ${hud.questTitleTr}",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                            color = CloudCream,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${hud.questCompletedCount}/${hud.questTotalCount}",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp),
                            color = SunAmber
                        )
                    }
                    LinearProgressIndicator(
                        progress = {
                            if (hud.questTotalCount > 0) {
                                hud.questCompletedCount.toFloat() / hud.questTotalCount
                            } else {
                                0f
                            }
                        },
                        color = Color(hud.guideColorHex.toInt()),
                        trackColor = Color(0x66FFFFFF),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    Text(
                        text = hud.questObjectiveTr,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        color = CloudCream.copy(alpha = 0.9f),
                        maxLines = 2
                    )
                }
            }

            // Collapsible live Hata Ayıklama (Debug) panel in upper-left without blocking joystick/action button
            AnimatedVisibility(
                visible = state.showDebugOverlay,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 178.dp)
            ) {
                DebugOverlayPanel(
                    state = state,
                    voiceState = voiceState,
                    onCopyReport = onCopyDebugReport,
                    onClearLogs = onClearDebugLogs,
                    onClose = onToggleDebug
                )
            }

            // BOTTOM LEFT: Virtual Joystick with wide 176.dp invisible touch zone
            VirtualJoystick(
                onMove = onJoystickMove,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 12.dp)
            )

            // BOTTOM CENTER: Preset phrase & emoji button + voice chat controls
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Bottom center row: Voice Chat Mute/Toggle + Preset Quick Chat
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (!voiceState.hasMicPermission) {
                                onRequestMicPermission()
                            } else {
                                onToggleMic()
                            }
                        },
                        modifier = Modifier
                            .background(
                                if (voiceState.isVoiceEnabled && !voiceState.isMicMuted && voiceState.hasMicPermission) {
                                    MeadowGreen
                                } else {
                                    GlassDark
                                },
                                CircleShape
                            )
                            .testTag("hud_mic_button")
                    ) {
                        Icon(
                            imageVector = if (voiceState.isMicMuted || !voiceState.hasMicPermission || !voiceState.isVoiceEnabled) {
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
                            .testTag("hud_voice_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (voiceState.isVoiceEnabled) Icons.Rounded.CallEnd else Icons.Rounded.Mic,
                            contentDescription = "Sesli sohbeti kapat veya aç",
                            tint = CloudCream
                        )
                    }

                    // Quick preset phrases / emojis button (no free-text chat!)
                    Surface(
                        onClick = onOpenQuickChat,
                        shape = RoundedCornerShape(50),
                        color = LagoonBlue,
                        border = BorderStroke(2.dp, CloudCream),
                        shadowElevation = 6.dp,
                        modifier = Modifier.testTag("quick_chat_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubble,
                                contentDescription = stringResource(id = R.string.cd_quick_chat),
                                tint = CloudCream,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(id = R.string.btn_quick_chat),
                                style = MaterialTheme.typography.labelLarge,
                                color = CloudCream
                            )
                        }
                    }
                }
            }

            // BOTTOM RIGHT: Dynamic context-aware Action Button
            val prompt = hud.interactPrompt
            val buttonEmoji = prompt?.badgeEmoji ?: hud.activeRole.emoji
            val buttonLabel = prompt?.buttonLabelTr ?: hud.activeRole.actionTr
            val canAct = prompt?.canPerform ?: false
            val buttonColor = when {
                prompt?.kind == ActionKind.ATTACK -> CoralBerry
                hud.dashActive -> SunAmber
                canAct -> MeadowGreen
                else -> hud.activeRole.composeColor
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ActiveSkillButton(
                    labelTr = hud.activeSkillNameTr,
                    cooldownRemaining = hud.activeSkillCooldownRemaining,
                    cooldownTotalSec = hud.activeSkillCooldownSec,
                    enabled = hud.bossActive && hud.activeSkillCooldownRemaining <= 0f,
                    onClick = onSkillPressed
                )
                ActionRoleButton(
                    emoji = buttonEmoji,
                    labelTr = buttonLabel,
                    accentColor = buttonColor,
                    enabled = canAct,
                    onClick = onActionPressed
                )
            }
        }

        // Preset Quick Chat Dialog
        QuickChatSheet(
            visible = state.showQuickChat,
            onSelectEmote = onSelectEmote,
            onDismiss = onCloseQuickChat
        )

        // Joyful Victory & Loot Celebration (zero losing screen!)
        if (hud.isCompleted) {
            CelebrationOverlay(
                onPlayAgain = onPlayAgain,
                onNextBossWave = onNextBossWave,
                onBackToMenu = onCompleteAndExit,
                isHost = isHost,
                lastLoot = hud.lastLoot,
                nextSectionId = state.roomSnapshot?.meta?.mapId
                    ?.takeIf { it < RoomMeta.MAX_MAP_ID }
                    ?.plus(1)
            )
        }
    }
}
