package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.network.VoiceChatUiState
import com.example.ui.theme.CloudCream
import com.example.ui.theme.CoralBerry
import com.example.ui.theme.GlassDark
import com.example.ui.theme.MeadowGreen
import com.example.ui.theme.SunAmber

/**
 * Compact color-coded Ping indicator pill in the top HUD bar. Tapping toggles the live debug panel.
 */
@Composable
fun PingBadgePill(
    pingMs: Long?,
    isCloudBackend: Boolean,
    fps: Int,
    debugActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor = when {
        !isCloudBackend -> MeadowGreen
        pingMs == null -> CoralBerry
        pingMs < 100L -> MeadowGreen
        pingMs < 250L -> SunAmber
        else -> CoralBerry
    }
    val pingText = when {
        !isCloudBackend -> "Lokal"
        pingMs == null -> "Offline"
        else -> "${pingMs} ms"
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = GlassDark,
        border = BorderStroke(
            width = if (debugActive) 2.dp else 1.5.dp,
            color = if (debugActive) SunAmber else dotColor.copy(alpha = 0.85f)
        ),
        shadowElevation = 6.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("hud_ping_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .background(dotColor, CircleShape)
            )
            Text(
                text = pingText,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = CloudCream
            )
            if (fps > 0) {
                Text(
                    text = "· ${fps}fps",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                    color = CloudCream.copy(alpha = 0.82f)
                )
            }
            Icon(
                imageVector = Icons.Rounded.BugReport,
                contentDescription = "Hata ayıklama panelini aç",
                tint = if (debugActive) SunAmber else CloudCream.copy(alpha = 0.78f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Collapsible live diagnostics overlay showing FPS, ping, joystick input, position,
 * walkability, masks, voice state, backend status, and recent error logs with one-tap copy.
 */
@Composable
fun DebugOverlayPanel(
    state: AppUiState,
    voiceState: VoiceChatUiState,
    onCopyReport: () -> Unit,
    onClearLogs: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hud = state.hud
    val pingStr = when {
        !state.isCloudBackend -> "Lokal (0 ms)"
        state.pingMs == null -> "Bağlantı yok / >4s"
        else -> "${state.pingMs} ms"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xDF0F2537),
        border = BorderStroke(1.5.dp, SunAmber.copy(alpha = 0.75f)),
        shadowElevation = 10.dp,
        modifier = modifier
            .widthIn(min = 240.dp, max = 330.dp)
            .testTag("debug_overlay_panel")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hata Ayıklama",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    color = SunAmber
                )
                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    IconButton(
                        onClick = onCopyReport,
                        modifier = Modifier.testTag("debug_copy_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Raporu kopyala",
                            tint = CloudCream,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onClearLogs,
                        modifier = Modifier.testTag("debug_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Kayıtları temizle",
                            tint = CloudCream,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("debug_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Kapat",
                            tint = CloudCream,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            val mono = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
                lineHeight = 14.sp
            )

            Text(
                text = "Ping: $pingStr | FPS: ${hud.fps} (${"%.1f".format(hud.frameMs)}ms)",
                style = mono,
                color = CloudCream
            )
            Text(
                text = "Oda: ${state.roomCode.ifEmpty { "-" }} | Host: ${hud.isHost} | Oyuncu: ${hud.playerCount}",
                style = mono,
                color = CloudCream.copy(alpha = 0.9f)
            )
            Text(
                text = "Pos: (${"%.2f".format(hud.posX)}, ${"%.2f".format(hud.posZ)}) | Yürünebilir: ${hud.walkable}",
                style = mono,
                color = if (hud.walkable) MeadowGreen else CoralBerry
            )
            Text(
                text = "Joy: (${"%.2f".format(hud.joyX)}, ${"%.2f".format(hud.joyY)}) | Cam: ${"%.0f".format(hud.camYaw)}°",
                style = mono,
                color = SunAmber
            )
            Text(
                text = "Cache: ${hud.modelCacheActive} | Köprü: ${hud.bridgeMask.toString(2)} | Kristal: ${hud.crystalMask.toString(2)} | Kapı: ${hud.gateOpen}",
                style = mono,
                color = CloudCream.copy(alpha = 0.85f)
            )
            Text(
                text = "Ses: ${if (voiceState.isVoiceEnabled) "açık" else "kapalı"} | Bağlı: ${voiceState.connectedPeerCount} | Mute: ${voiceState.isMicMuted}",
                style = mono,
                color = CloudCream.copy(alpha = 0.85f)
            )

            hud.lastEngineError?.let { err ->
                Text(
                    text = "Engine Hata: $err",
                    style = mono,
                    color = CoralBerry
                )
            }

            if (state.debugLogs.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 90.dp)
                        .background(Color(0x66000000), RoundedCornerShape(8.dp))
                        .padding(6.dp)
                ) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        state.debugLogs.asReversed().forEach { line ->
                            Text(
                                text = line,
                                style = mono.copy(fontSize = 9.5.sp),
                                color = CloudCream.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }
    }
}
