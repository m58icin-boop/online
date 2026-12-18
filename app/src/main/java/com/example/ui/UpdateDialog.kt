package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.network.GitHubReleaseInfo
import com.example.network.UpdateUiState
import com.example.ui.theme.CloudCream
import com.example.ui.theme.CoralBerry
import com.example.ui.theme.DeepLagoonInk
import com.example.ui.theme.LagoonBlue
import com.example.ui.theme.MeadowGreen
import com.example.ui.theme.SunAmber
import java.util.Locale

@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onDismiss: () -> Unit,
    onCheckNow: () -> Unit,
    onDownloadAndInstall: (GitHubReleaseInfo) -> Unit,
    onRetryInstall: () -> Unit
) {
    val release = state.availableRelease

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = CloudCream),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = if (release != null) MeadowGreen else LagoonBlue
                        )
                        Text(
                            text = if (release != null) "Yeni Sürüm Mevcut!" else "Güncellemeler",
                            style = MaterialTheme.typography.titleLarge,
                            color = DeepLagoonInk
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Kapat",
                            tint = DeepLagoonInk
                        )
                    }
                }

                Text(
                    text = if (release != null) {
                        "v${state.currentVersion} → ${release.tagName}"
                    } else {
                        "Mevcut sürüm: v${state.currentVersion}"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = DeepLagoonInk.copy(alpha = 0.8f)
                )

                if (release != null) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SunAmber.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, SunAmber),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = release.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = DeepLagoonInk
                            )
                            if (release.apkSizeMb > 0.1) {
                                Text(
                                    text = String.format(Locale.US, "Boyut: %.1f MB", release.apkSizeMb),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    color = DeepLagoonInk.copy(alpha = 0.72f)
                                )
                            }
                            Text(
                                text = release.notes,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                color = DeepLagoonInk
                            )
                        }
                    }
                }

                if (state.statusMessage != null) {
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LagoonBlue
                    )
                }

                if (state.errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CoralBerry.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = DeepLagoonInk,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                when {
                    state.downloadReadyFile != null -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("update_later_button")
                            ) {
                                Text(text = "Sonra", color = DeepLagoonInk)
                            }
                            Button(
                                onClick = onRetryInstall,
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MeadowGreen),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(50.dp)
                                    .testTag("update_install_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (state.needsUnknownSourcePermission) "İzni Ver" else "Güncelle",
                                    color = CloudCream,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }

                    release != null -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                enabled = !state.isDownloading,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("update_later_button")
                            ) {
                                Text(text = "Sonra", color = DeepLagoonInk)
                            }
                            Button(
                                onClick = { onDownloadAndInstall(release) },
                                enabled = !state.isDownloading,
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MeadowGreen),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(50.dp)
                                    .testTag("update_download_button")
                            ) {
                                if (state.isDownloading) {
                                    CircularProgressIndicator(
                                        color = CloudCream,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = "İndiriliyor…", color = CloudCream)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Güncelle",
                                        color = CloudCream,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("update_close_button")
                            ) {
                                Text(text = "Kapat", color = DeepLagoonInk)
                            }
                            Button(
                                onClick = onCheckNow,
                                enabled = !state.isChecking,
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = LagoonBlue),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(48.dp)
                                    .testTag("update_check_button")
                            ) {
                                if (state.isChecking) {
                                    CircularProgressIndicator(
                                        color = CloudCream,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = "Kontrol Et", color = CloudCream)
                                }
                            }
                        }
                    }
                }

                Text(
                    text = if (release != null) {
                        "Sonra derseniz ana menüdeki 'Güncelle!' etiketinden istediğiniz zaman yükleyebilirsiniz."
                    } else {
                        "Yeni sürüm yayınlandığında uygulama açılışında otomatik olarak pencere açılır."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                    color = Color(0xFF4D6B7D)
                )
            }
        }
    }
}
