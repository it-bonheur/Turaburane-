package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.R
import com.example.update.AppUpdateInfo
import com.example.update.AppUpdateState
import java.util.Locale

@Composable
fun AppUpdateDialog(
    state: AppUpdateState,
    onDownload: (AppUpdateInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: (AppUpdateState.ReadyToInstall) -> Unit,
    onOpenPermissionSettings: () -> Unit,
    onRetry: (AppUpdateInfo?) -> Unit,
    onDismiss: () -> Unit
) {
    if (state is AppUpdateState.Idle || state is AppUpdateState.Checking) return

    val isMandatory = when (state) {
        is AppUpdateState.Available -> state.info.mandatory
        is AppUpdateState.Downloading -> state.info.mandatory
        is AppUpdateState.Verifying -> state.info.mandatory
        is AppUpdateState.ReadyToInstall -> state.info.mandatory
        is AppUpdateState.NeedsInstallPermission -> state.info.mandatory
        else -> false
    }

    AlertDialog(
        onDismissRequest = {
            if (!isMandatory && state !is AppUpdateState.Downloading && state !is AppUpdateState.Verifying) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !isMandatory && state !is AppUpdateState.Downloading && state !is AppUpdateState.Verifying,
            dismissOnClickOutside = !isMandatory && state !is AppUpdateState.Downloading && state !is AppUpdateState.Verifying
        ),
        icon = {
            val (icon, tint, bg) = when (state) {
                is AppUpdateState.UpToDate -> Triple(
                    Icons.Rounded.CheckCircle,
                    Color(0xFF1E9E5A),
                    Color(0xFF1E9E5A).copy(alpha = 0.14f)
                )
                is AppUpdateState.Error -> Triple(
                    Icons.Rounded.ErrorOutline,
                    MaterialTheme.colorScheme.error,
                    MaterialTheme.colorScheme.errorContainer
                )
                is AppUpdateState.NeedsInstallPermission -> Triple(
                    Icons.Rounded.Security,
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.primaryContainer
                )
                is AppUpdateState.ReadyToInstall -> Triple(
                    Icons.Rounded.Download,
                    Color(0xFF1E9E5A),
                    Color(0xFF1E9E5A).copy(alpha = 0.14f)
                )
                else -> Triple(
                    Icons.Rounded.SystemUpdate,
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.primaryContainer
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(bg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(26.dp)
                )
            }
        },
        title = {
            Text(
                text = when (state) {
                    is AppUpdateState.UpToDate -> stringResource(R.string.update_check_title)
                    is AppUpdateState.Available -> stringResource(R.string.update_available_title)
                    is AppUpdateState.Downloading -> stringResource(R.string.update_downloading)
                    is AppUpdateState.Verifying -> stringResource(R.string.update_verifying)
                    is AppUpdateState.ReadyToInstall -> stringResource(R.string.update_ready_title)
                    is AppUpdateState.NeedsInstallPermission -> stringResource(R.string.update_permission_title)
                    is AppUpdateState.Error -> stringResource(R.string.update_error_title)
                    else -> ""
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            when (state) {
                is AppUpdateState.UpToDate -> {
                    Text(
                        text = stringResource(R.string.update_up_to_date, state.currentVersionName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                is AppUpdateState.Available -> {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.update_available_version, state.info.versionName),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = stringResource(R.string.update_current_version, BuildConfig.VERSION_NAME),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (state.info.fileSizeBytes > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = formatMb(state.info.fileSizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        if (state.info.releaseNotes.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.update_release_notes),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = state.info.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        AutoDeleteNoteRow()
                    }
                }

                is AppUpdateState.Downloading -> {
                    val progress = if (state.totalBytes > 0L) {
                        (state.downloadedBytes.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else null
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "v${state.info.versionName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .testTag("update_download_progress")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${formatMb(state.downloadedBytes)} / ${formatMb(state.totalBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(99.dp))
                            )
                            Text(
                                text = formatMb(state.downloadedBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AutoDeleteNoteRow()
                    }
                }

                is AppUpdateState.Verifying -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Text(
                            text = stringResource(R.string.update_verifying),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                is AppUpdateState.ReadyToInstall -> {
                    Text(
                        text = stringResource(R.string.update_ready_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                is AppUpdateState.NeedsInstallPermission -> {
                    Text(
                        text = stringResource(R.string.update_permission_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                is AppUpdateState.Error -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(state.messageRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!state.detail.isNullOrBlank()) {
                            Text(
                                text = state.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                else -> Unit
            }
        },
        confirmButton = {
            when (state) {
                is AppUpdateState.UpToDate -> {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("update_ok_button")
                    ) {
                        Text(stringResource(R.string.done))
                    }
                }

                is AppUpdateState.Available -> {
                    Button(
                        onClick = { onDownload(state.info) },
                        modifier = Modifier.testTag("update_download_button")
                    ) {
                        Text(stringResource(R.string.update_download_now))
                    }
                }

                is AppUpdateState.ReadyToInstall -> {
                    Button(
                        onClick = { onInstall(state) },
                        modifier = Modifier.testTag("update_install_button")
                    ) {
                        Text(stringResource(R.string.update_install_now))
                    }
                }

                is AppUpdateState.NeedsInstallPermission -> {
                    Button(
                        onClick = onOpenPermissionSettings,
                        modifier = Modifier.testTag("update_permission_button")
                    ) {
                        Text(stringResource(R.string.update_permission_allow))
                    }
                }

                is AppUpdateState.Error -> {
                    Button(
                        onClick = { onRetry(state.retryInfo) },
                        modifier = Modifier.testTag("update_retry_button")
                    ) {
                        Text(stringResource(R.string.update_retry))
                    }
                }

                else -> Unit
            }
        },
        dismissButton = {
            when (state) {
                is AppUpdateState.Available -> {
                    if (!state.info.mandatory) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("update_later_button")
                        ) {
                            Text(stringResource(R.string.update_later))
                        }
                    }
                }

                is AppUpdateState.Downloading -> {
                    TextButton(
                        onClick = onCancelDownload,
                        modifier = Modifier.testTag("update_cancel_button")
                    ) {
                        Text(stringResource(R.string.update_cancel_download))
                    }
                }

                is AppUpdateState.ReadyToInstall,
                is AppUpdateState.NeedsInstallPermission -> {
                    if (!isMandatory) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.update_later))
                        }
                    }
                }

                is AppUpdateState.Error -> {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.close))
                    }
                }

                else -> Unit
            }
        }
    )
}

@Composable
private fun AutoDeleteNoteRow() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.DeleteOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.update_auto_delete_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatMb(bytes: Long): String {
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
