package dev.auralis.studio.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.auralis.studio.R
import dev.auralis.studio.core.update.AppUpdateInfo
import dev.auralis.studio.core.update.AppUpdateInstaller
import dev.auralis.studio.core.update.UpdateDownloadState
import kotlinx.coroutines.launch

@Composable
fun AppUpdateDialog(
    update: AppUpdateInfo,
    onDismiss: () -> Unit,
    onSkipVersion: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val installState by AppUpdateInstaller.state.collectAsStateWithLifecycle()

    fun openUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, url, Toast.LENGTH_SHORT).show()
        }
    }

    fun copyUrl(url: String) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("GitHub Update Link", url))
            Toast.makeText(context, context.getString(R.string.update_link_copied), Toast.LENGTH_SHORT).show()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.update_available_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "v${update.currentVersion} → v${update.latestVersion}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (update.releaseName.isNotBlank()) {
                    Text(
                        text = update.releaseName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                }
                if (update.changelog.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceVariant.copy(alpha = 0.55f))
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    ) {
                        Text(
                            text = update.changelog,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }

                // In-app APK download progress / status
                when (val st = installState) {
                    is UpdateDownloadState.Downloading -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(
                                progress = { st.progressFraction },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            val pct = (st.progressFraction * 100).toInt()
                            val mbDone = st.bytesRead / (1024f * 1024f)
                            val mbTotal = st.totalBytes / (1024f * 1024f)
                            Text(
                                text = if (st.totalBytes > 0L) "Downloading: $pct% (%.1f / %.1f MB)".format(mbDone, mbTotal)
                                else "Downloading: %.1f MB".format(mbDone),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.primary,
                            )
                        }
                    }
                    is UpdateDownloadState.Error -> {
                        Text(
                            text = st.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error,
                        )
                    }
                    is UpdateDownloadState.ReadyToInstall -> {
                        Text(
                            text = "APK verified & ready to install",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    UpdateDownloadState.Idle -> Unit
                }

                // Direct GitHub release link box (clickable + copyable)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.primaryContainer.copy(alpha = 0.35f))
                        .clickable { openUrl(update.releaseUrl) }
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.update_github_link_label),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary,
                        )
                        Text(
                            text = update.releaseUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = { copyUrl(update.releaseUrl) }) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.update_copy_link),
                            modifier = Modifier.size(18.dp),
                            tint = colors.primary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            val isDownloading = installState is UpdateDownloadState.Downloading
            val readyFile = (installState as? UpdateDownloadState.ReadyToInstall)?.apkFile
            val hasDirectApk = update.downloadUrl.endsWith(".apk", ignoreCase = true)
            Button(
                enabled = !isDownloading,
                onClick = {
                    when {
                        readyFile != null -> AppUpdateInstaller.launchInstaller(context, readyFile)
                        hasDirectApk -> scope.launch {
                            AppUpdateInstaller.downloadAndInstall(context, update.downloadUrl)
                        }
                        else -> {
                            openUrl(update.downloadUrl.ifBlank { update.releaseUrl })
                            onDismiss()
                        }
                    }
                },
            ) {
                Icon(
                    if (hasDirectApk) Icons.Rounded.Download else Icons.AutoMirrored.Rounded.OpenInNew,
                    null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    when {
                        readyFile != null -> "Install APK"
                        isDownloading -> "Downloading…"
                        hasDirectApk -> "Download & Install"
                        else -> stringResource(R.string.update_download_action)
                    },
                )
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        onSkipVersion(update.tagName)
                        onDismiss()
                    },
                ) {
                    Text(stringResource(R.string.update_skip_version))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.update_later))
                }
            }
        },
    )
}
