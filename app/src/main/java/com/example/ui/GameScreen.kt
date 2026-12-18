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
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.network.PresetEmote
import com.example.network.Role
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
    onShareInvite: () -> Unit,
    onJoystickMove: (Float, Float) -> Unit,
    onCameraDrag: (Float) -> Unit,
    onActionPressed: () -> Unit,
    onSelectRole: (Role) -> Unit,
    onOpenQuickChat: () -> Unit,
    onCloseQuickChat: () -> Unit,
    onSelectEmote: (PresetEmote) -> Unit,
    onOpenGuide: () -> Unit,
    onLeaveGame: () -> Unit,
    onPlayAgain: () -> Unit,
    onCompleteAndExit: () -> Unit
) {
    val hud = state.hud
    val isHost = state.roomSnapshot?.meta?.hostUid == state.selfUid

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()

        // Fullscreen drag gesture layer for rotating third-person 3D camera
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        onCameraDrag(dragAmount)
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
                    // 4 Crystals status pill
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

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Room code + invite button
                        if (state.roomCode.isNotEmpty()) {
                            IconButton(
                                onClick = onShareInvite,
                                modifier = Modifier
                                    .background(GlassDark, CircleShape)
                                    .testTag("hud_invite_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Arkadaşını davet et",
                                    tint = SunAmber
                                )
                            }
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
            }

            // BOTTOM LEFT: Virtual Joystick lifted cleanly into ergonomic landscape thumb zone
            VirtualJoystick(
                onMove = onJoystickMove,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, bottom = 36.dp)
            )

            // BOTTOM CENTER: Preset phrase & emoji button + shared role switcher
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Multi-role chips when player shares more than 1 role
                if (hud.selfRoles.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        hud.selfRoles.forEach { role ->
                            val selected = role == hud.activeRole
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) role.composeColor else GlassDark,
                                border = if (selected) BorderStroke(2.dp, CloudCream) else null,
                                modifier = Modifier
                                    .clickable { onSelectRole(role) }
                                    .testTag("role_chip_${role.id}")
                            ) {
                                Text(
                                    text = "${role.emoji} ${role.titleTr}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                    color = CloudCream,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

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
                hud.dashActive -> SunAmber
                canAct -> MeadowGreen
                else -> hud.activeRole.composeColor
            }

            ActionRoleButton(
                emoji = buttonEmoji,
                labelTr = buttonLabel,
                accentColor = buttonColor,
                enabled = canAct,
                onClick = onActionPressed,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 36.dp)
            )
        }

        // Preset Quick Chat Dialog
        QuickChatSheet(
            visible = state.showQuickChat,
            onSelectEmote = onSelectEmote,
            onDismiss = onCloseQuickChat
        )

        // Joyful Victory Celebration (zero losing screen!)
        if (hud.isCompleted) {
            CelebrationOverlay(
                onPlayAgain = onPlayAgain,
                onBackToMenu = onCompleteAndExit,
                isHost = isHost
            )
        }
    }
}
