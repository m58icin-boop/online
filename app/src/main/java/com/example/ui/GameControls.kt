package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.network.PresetEmote
import com.example.network.Role
import com.example.ui.theme.CloudCream
import com.example.ui.theme.CoralBerry
import com.example.ui.theme.DeepLagoonInk
import com.example.ui.theme.GlassDark
import com.example.ui.theme.LagoonBlue
import com.example.ui.theme.MeadowGreen
import com.example.ui.theme.SunAmber
import kotlin.math.hypot

@Composable
fun VirtualJoystick(
    onMove: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val cdText = stringResource(id = R.string.cd_joystick)
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(132.dp)
            .semantics { contentDescription = cdText }
            .testTag("virtual_joystick")
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitPointerEvent().changes.firstOrNull { it.pressed } ?: continue
                        val pointerId = down.id
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxRadiusPx = (minOf(size.width, size.height).toFloat() * 0.34f).coerceAtLeast(32f)

                        fun updateFromPos(pos: Offset) {
                            val raw = pos - center
                            val dist = hypot(raw.x, raw.y)
                            val clamped = if (dist > maxRadiusPx) raw * (maxRadiusPx / dist) else raw
                            knobOffset = clamped
                            onMove(clamped.x / maxRadiusPx, clamped.y / maxRadiusPx)
                        }

                        down.consume()
                        updateFromPos(down.position)

                        while (true) {
                            val event = awaitPointerEvent()
                            val tracked = event.changes.firstOrNull { it.id == pointerId }
                            if (tracked == null || !tracked.pressed) {
                                knobOffset = Offset.Zero
                                onMove(0f, 0f)
                                break
                            }
                            tracked.consume()
                            updateFromPos(tracked.position)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension / 2f - 4f
            drawCircle(
                color = Color(0x7A12344D),
                radius = baseRadius,
                center = center
            )
            drawCircle(
                color = Color(0xCCFFFDF6),
                radius = baseRadius,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 6f)
            )
            val thumbCenter = center + knobOffset
            drawCircle(
                color = Color(0x55000000),
                radius = baseRadius * 0.44f,
                center = thumbCenter + Offset(0f, 4f)
            )
            drawCircle(
                color = SunAmber,
                radius = baseRadius * 0.42f,
                center = thumbCenter
            )
            drawCircle(
                color = CloudCream,
                radius = baseRadius * 0.34f,
                center = thumbCenter,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5f)
            )
        }
    }
}

@Composable
fun ActionRoleButton(
    emoji: String,
    labelTr: String,
    accentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (enabled) accentColor else Color(0xAA537188),
        border = BorderStroke(4.dp, CloudCream),
        shadowElevation = 10.dp,
        modifier = modifier
            .size(96.dp)
            .testTag("game_action_button")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = emoji, fontSize = 30.sp)
            Text(
                text = labelTr,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                color = CloudCream,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickChatSheet(
    visible: Boolean,
    onSelectEmote: (PresetEmote) -> Unit,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut()
    ) {
        Dialog(onDismissRequest = onDismiss) {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = CloudCream),
                elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hazır Mesajlar & Emojiler",
                            style = MaterialTheme.typography.titleLarge,
                            color = DeepLagoonInk
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Kapat",
                                tint = DeepLagoonInk
                            )
                        }
                    }

                    Text(
                        text = "Güvenli iletişim için sadece hazır cümlelere dokunabilirsin.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = Color(0xFF537188)
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PresetEmote.ALL.forEach { emote ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFFEAF7FC),
                                border = BorderStroke(1.5.dp, LagoonBlue.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clickable { onSelectEmote(emote) }
                                    .testTag("preset_emote_${emote.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(text = emote.emoji, fontSize = 18.sp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = emote.textTr,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                        color = DeepLagoonInk
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RolesGuideDialog(
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = CloudCream)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Keşif Adası Rehberi",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                        color = DeepLagoonInk
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Kapat",
                            tint = DeepLagoonInk
                        )
                    }
                }

                Text(
                    text = "Hedef: Adadaki 4 kristali birlikte yakmak! Kaybetmek yok, takılınca ipucu çıkar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DeepLagoonInk
                )

                Role.entries.forEach { role ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = role.composeColor.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(role.composeColor)
                            ) {
                                Text(text = role.emoji, fontSize = 22.sp)
                            }
                            Column {
                                Text(
                                    text = role.titleTr,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = DeepLagoonInk
                                )
                                Text(
                                    text = role.powerSummaryTr,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                    color = DeepLagoonInk
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SunAmber.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "🟡 Güneş Kapısı: İki oyuncu aynı anda sarı düğmelere basınca açılır (2 kişiyle de çözülür!).",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = DeepLagoonInk,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CelebrationOverlay(
    onPlayAgain: () -> Unit,
    onBackToMenu: () -> Unit,
    isHost: Boolean
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(GlassDark)
            .padding(24.dp)
    ) {
        Card(
            shape = RoundedCornerShape(32.dp),
            colors = CardDefaults.cardColors(containerColor = CloudCream),
            elevation = CardDefaults.cardElevation(defaultElevation = 16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(text = "🎉✨🌟💎", fontSize = 42.sp)
                Text(
                    text = "Harikasınız!",
                    style = MaterialTheme.typography.displaySmall,
                    color = DeepLagoonInk,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Adadaki 4 kristalin tamamını birlikte yaktınız! Keşif Adası yeniden ışıl ışıl!",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFF355070),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                if (isHost) {
                    Button(
                        onClick = onPlayAgain,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MeadowGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("play_again_button")
                    ) {
                        Text(
                            text = stringResource(id = R.string.btn_play_again),
                            style = MaterialTheme.typography.titleLarge,
                            color = CloudCream
                        )
                    }
                }

                Button(
                    onClick = onBackToMenu,
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CoralBerry),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("back_to_menu_button")
                ) {
                    Text(
                        text = stringResource(id = R.string.btn_back_menu),
                        style = MaterialTheme.typography.titleLarge,
                        color = CloudCream
                    )
                }
            }
        }
    }
}
