package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.updater.AppUpdateUiState

@Composable
fun AppUpdateDialogs(
    updateState: AppUpdateUiState,
    onStartUpdate: () -> Unit,
    onDismissDialog: () -> Unit,
    onCancelDownload: () -> Unit,
    onRetryDownload: () -> Unit,
    onOpenInstallPermissionSettings: () -> Unit,
    onDismissInstallPermissionDialog: () -> Unit
) {
    val release = updateState.availableRelease

    // 1. Unknown App Sources Permission Dialog
    if (updateState.showInstallPermissionDialog) {
        AlertDialog(
            onDismissRequest = onDismissInstallPermissionDialog,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = "Install Permission",
                        tint = KrasRedBright,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Allow App Installation",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "To install the downloaded Kras TV update, Android requires permission to install apps from this source.",
                        color = Color.White,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = "Tap \"Open Settings\", enable \"Allow from this source\", and return to Kras TV — the installation will continue automatically.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onOpenInstallPermissionSettings,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LuxuryGold,
                        contentColor = KrasOnGold
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("update_open_install_settings_button")
                ) {
                    Text("Open Settings", color = KrasOnGold, fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissInstallPermissionDialog,
                    modifier = Modifier.testTag("update_cancel_install_settings_button")
                ) {
                    Text("Later", color = TextSecondary)
                }
            },
            containerColor = OledSurfaceElevated,
            shape = RoundedCornerShape(18.dp)
        )
        return
    }

    // 2. Main Update Available / Downloading / Error Dialog
    if (updateState.showUpdateDialog && release != null) {
        val isSignatureMismatch = updateState.errorMessage
            ?.contains("signature mismatch", ignoreCase = true) == true
        AlertDialog(
            onDismissRequest = {
                if (!updateState.isDownloading) {
                    onDismissDialog()
                }
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isSignatureMismatch) Icons.Default.Security else Icons.Default.SystemUpdate,
                        contentDescription = if (isSignatureMismatch) "Signature Mismatch" else "Update Available",
                        tint = LuxuryGold,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (isSignatureMismatch) "Update Signature Mismatch" else "New version available",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "Version ${release.tagName}" +
                                    if (release.assetSize > 0L) " • ${formatBytes(release.assetSize)}" else "",
                            color = LuxuryGoldText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("update_dialog_content")
                ) {
                    Text(
                        text = "Release Notes:",
                        color = LuxuryGoldText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp, max = 140.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(OledBlack)
                            .border(0.8.dp, OledHairline, RoundedCornerShape(12.dp))
                            .padding(10.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = release.body,
                            color = Color.White,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }

                    if (updateState.isDownloading) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Downloading ${release.assetName}...",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${updateState.downloadProgress}%",
                                    color = LuxuryGold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("update_download_percentage")
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (updateState.downloadProgress / 100f).coerceIn(0f, 1f) },
                                color = LuxuryGold,
                                trackColor = OledHairline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .testTag("update_download_progress_bar")
                            )
                            if (updateState.totalBytes > 0L) {
                                Text(
                                    text = "${formatBytes(updateState.downloadedBytes)} / ${formatBytes(updateState.totalBytes)}",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    if (updateState.errorMessage != null) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF241111))
                                .border(0.8.dp, KrasErrorRed.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState())
                                .testTag(
                                    if (isSignatureMismatch) {
                                        "update_signature_mismatch_box"
                                    } else {
                                        "update_error_box"
                                    }
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Error",
                                tint = LuxuryGold,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = updateState.errorMessage,
                                color = Color.White,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                when {
                    updateState.isDownloading || isSignatureMismatch -> {
                        // Do not show Update/Retry while downloading or when signing certs mismatch
                    }
                    updateState.errorMessage != null -> {
                        Button(
                            onClick = onRetryDownload,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LuxuryGold,
                                contentColor = KrasOnGold
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("update_retry_button")
                        ) {
                            Text("Retry", color = KrasOnGold, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    else -> {
                        Button(
                            onClick = onStartUpdate,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LuxuryGold,
                                contentColor = KrasOnGold
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("update_now_button")
                        ) {
                            Text("Update now", color = KrasOnGold, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            },
            dismissButton = {
                when {
                    updateState.isDownloading -> {
                        TextButton(
                            onClick = onCancelDownload,
                            modifier = Modifier.testTag("update_cancel_download_button")
                        ) {
                            Text("Cancel", color = KrasRedBright, fontWeight = FontWeight.Bold)
                        }
                    }
                    isSignatureMismatch -> {
                        TextButton(
                            onClick = onDismissDialog,
                            modifier = Modifier.testTag("update_close_button")
                        ) {
                            Text("Close", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    else -> {
                        TextButton(
                            onClick = onDismissDialog,
                            modifier = Modifier.testTag("update_later_button")
                        ) {
                            Text("Later", color = TextSecondary)
                        }
                    }
                }
            },
            containerColor = CinemaDark,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format("%.1f MB", mb)
    } else {
        val kb = bytes.toDouble() / 1024.0
        String.format("%.0f KB", kb)
    }
}
