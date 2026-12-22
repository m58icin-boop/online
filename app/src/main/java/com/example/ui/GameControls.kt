package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
    val currentOnMove by rememberUpdatedState(onMove)
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var isPressed by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(176.dp)
            .semantics { contentDescription = cdText }
            .testTag("virtual_joystick")
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val downEvent = awaitPointerEvent()
                        val down = downEvent.changes.firstOrNull { it.pressed && !it.previousPressed }
                            ?: continue
                        val pointerId = down.id
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxRadiusPx = (minOf(size.width, size.height).toFloat() * 0.28f).coerceAtLeast(36f)

                        fun updateFromPos(pos: Offset) {
                            val raw = pos - center
                            val dist = hypot(raw.x, raw.y)
                            val clamped = if (dist > maxRadiusPx) raw * (maxRadiusPx / dist) else raw
                            knobOffset = clamped
                            currentOnMove(
                                (clamped.x / maxRadiusPx).coerceIn(-1f, 1f),
                                (clamped.y / maxRadiusPx).coerceIn(-1f, 1f)
                            )
                        }

                        isPressed = true
                        down.consume()
                        updateFromPos(down.position)

                        while (true) {
                            val event = awaitPointerEvent()
                            val tracked = event.changes.firstOrNull { it.id == pointerId }
                            if (tracked == null || !tracked.pressed) {
                                isPressed = false
                                knobOffset = Offset.Zero
                                currentOnMove(0f, 0f)
                                break
                            }
                            tracked.consume()
                            updateFromPos(tracked.position)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.size(126.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension / 2f - 4f
            drawCircle(
                color = if (isPressed) Color(0x9A12344D) else Color(0x7412344D),
                radius = baseRadius,
                center = center
            )
            drawCircle(
                color = if (isPressed) SunAmber else Color(0xCCFFFDF6),
                radius = baseRadius,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = if (isPressed) 7f else 5f)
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

@Composable
fun ActiveSkillButton(
    labelTr: String,
    cooldownRemaining: Float,
    cooldownTotalSec: Float,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ready = cooldownRemaining <= 0f
    val progress by animateFloatAsState(
        targetValue = skillCooldownProgress(cooldownRemaining, cooldownTotalSec),
        animationSpec = tween(durationMillis = 120, easing = LinearEasing),
        label = "skillCooldownProgress"
    )
    val readyPulse by rememberInfiniteTransition(label = "skillReadyPulse").animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skillReadyScale"
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) SunAmber else Color(0xAA537188),
        border = BorderStroke(3.dp, CloudCream),
        shadowElevation = 8.dp,
        modifier = modifier
            .size(82.dp)
            .testTag("game_skill_button")
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 5.dp.toPx()
                val radius = size.minDimension / 2f - strokeWidth
                val diameter = radius * 2f
                val topLeft = Offset(
                    (size.width - diameter) / 2f,
                    (size.height - diameter) / 2f
                )
                drawCircle(
                    color = CloudCream.copy(alpha = 0.24f),
                    radius = radius,
                    style = Stroke(width = strokeWidth)
                )
                drawArc(
                    color = if (enabled) SunAmber else CloudCream.copy(alpha = 0.72f),
                    startAngle = -90f,
                    sweepAngle = progress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "✨",
                    fontSize = 23.sp,
                    modifier = Modifier.graphicsLayer {
                        val scale = if (ready && enabled) readyPulse else 1f
                        scaleX = scale
                        scaleY = scale
                    }
                )
                Text(
                    text = if (ready) labelTr else "${cooldownRemaining.toInt() + 1} sn",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp),
                    color = CloudCream,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }
        }
    }
}

internal fun skillCooldownProgress(remainingSec: Float, cooldownSec: Float): Float =
    if (cooldownSec <= 0f) {
        1f
    } else {
        ((cooldownSec - remainingSec.coerceAtLeast(0f)) / cooldownSec).coerceIn(0f, 1f)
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
                    text = "Hedef: Adadaki 4 kristali yakıp son muhafızı ortaya çıkarın! Onu yenince tüm takım Silah, Zırh ve Can seviyesi kazanır.",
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
                        text = "💀 Boss Savaşı: Şövalye (Kalkan), Barbar (Ağır Hasar), Büyücü (Uzak Büyü & Şifa), Haydut (Kritik), Kolcu (Uzak Nişan).",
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
    onNextBossWave: () -> Unit,
    onBackToMenu: () -> Unit,
    isHost: Boolean,
    lastLoot: com.example.network.LootSummary? = null,
    nextSectionId: Int? = null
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(text = if (lastLoot != null) "💀🏆⚔️" else "🎉✨🌟💎", fontSize = 40.sp)
                Text(
                    text = if (lastLoot != null) "Canavar Yenildi!" else "Harikasınız!",
                    style = MaterialTheme.typography.displaySmall,
                    color = DeepLagoonInk,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (lastLoot != null) {
                        "Son Muhafız (Lv.${lastLoot.bossWaveCleared}) mağlup oldu! Kalıcı ganimetlerin kaydedildi:"
                    } else {
                        "Adadaki 4 kristalin tamamını birlikte yaktınız! Keşif Adası yeniden ışıl ışıl!"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFF355070),
                    textAlign = TextAlign.Center
                )

                if (lastLoot != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        LootStatBadge(
                            emoji = "⚔️",
                            label = "Silah Lv.${lastLoot.newGear.weaponLv}",
                            accent = CoralBerry
                        )
                        LootStatBadge(
                            emoji = "🛡️",
                            label = "Zırh Lv.${lastLoot.newGear.armorLv}",
                            accent = LagoonBlue
                        )
                        LootStatBadge(
                            emoji = "❤️",
                            label = "Can Lv.${lastLoot.newGear.vitalityLv}",
                            accent = MeadowGreen
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                if (isHost) {
                    Button(
                        onClick = if (lastLoot != null) onNextBossWave else onPlayAgain,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MeadowGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("play_again_button")
                    ) {
                        Text(
                            text = if (lastLoot != null) {
                                if (nextSectionId != null) {
                                    "🗺️ Sonraki Bölüm (${nextSectionId + 1}/4)"
                                } else {
                                    "🏁 Macera Tamamlandı"
                                }
                            } else {
                                stringResource(id = R.string.btn_play_again)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = CloudCream
                        )
                    }
                } else if (lastLoot != null) {
                    Text(
                        text = "Oda kurucusu sonraki canavarı başlatabilir...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF355070),
                        textAlign = TextAlign.Center
                    )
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

@Composable
private fun LootStatBadge(
    emoji: String,
    label: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(text = emoji, fontSize = 20.sp)
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                color = DeepLagoonInk
            )
        }
    }
}
