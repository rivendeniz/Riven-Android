package com.example.ui.screens.downloads

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.DownloadFormatters
import com.example.domain.model.DownloadTaskItem
import com.example.domain.model.DownloadTaskStatus
import com.example.ui.components.GlassmorphismCard
import com.example.ui.components.RivenEmptyStateCard
import com.example.ui.components.VibrantIconBadge
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

/**
 * Genel İndirme Yöneticisi Ekranı:
 * - Paralel (3x) indirme kuyruğu, hız, % ilerleme, ETA, otomatik retry ve SHA-1 doğrulama
 * - Duraklat / Devam Et / Sil ve Wi-Fi Only uyarı kontrolü
 */
@Composable
fun DownloadsScreen(
    onBack: () -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    if (showAddDialog) {
        AddDownloadTaskDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { title, url, sha1 ->
                viewModel.enqueueCustomUrl(title, url, sha1)
                showAddDialog = false
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 780.dp)
                .align(Alignment.TopCenter)
                .testTag("downloads_screen"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("downloads_back_button")) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                    VibrantIconBadge(
                        icon = Icons.Filled.CloudDownload,
                        accentColor = MaterialTheme.colorScheme.primary,
                        secondaryColor = NeonEmerald
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.downloads_title),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val activeCount = uiState.tasks.count {
                            it.status == DownloadTaskStatus.DOWNLOADING || it.status == DownloadTaskStatus.QUEUED
                        }
                        Text(
                            text = "$activeCount aktif • ${uiState.tasks.size} görev kuyrukta",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("downloads_add_url_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "URL İndirmesi Ekle",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Wi-Fi Only & Ağ Durumu Kartı
            GlassmorphismCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = if (uiState.networkStatus.isWifi) NeonEmerald else StatusWarning,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.networkStatus.isConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                            contentDescription = null,
                            tint = if (uiState.networkStatus.isWifi) NeonEmerald else StatusWarning
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.wifi_only_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.wifi_only_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = uiState.preferences.wifiOnlyDownloads,
                        onCheckedChange = viewModel::setWifiOnlyDownloads,
                        modifier = Modifier.testTag("wifi_only_switch")
                    )
                }

                AnimatedVisibility(visible = uiState.wifiWarningBanner != null) {
                    uiState.wifiWarningBanner?.let { warn ->
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = warn,
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusWarning
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(onClick = viewModel::resumeQueueWithCellular) {
                                Text("Mobil Veri ile Devam Et")
                            }
                        }
                    }
                }
            }

            // Toplu Kuyruk Kontrol Butonları
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = viewModel::pauseAll,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(imageVector = Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tümünü Duraklat")
                }
                OutlinedButton(
                    onClick = viewModel::clearCompleted,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(imageVector = Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bitenleri Temizle")
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (uiState.tasks.isEmpty()) {
                    item(key = "downloads_empty") {
                        RivenEmptyStateCard(
                            title = "İndirme Kuyruğu Boş",
                            subtitle = "Sağ üstteki + butonuyla URL ekleyebilir veya Sürümler / Modlar / Java ekranlarından indirme başlatabilirsiniz.",
                            actionLabel = "URL Ekle",
                            onAction = { showAddDialog = true }
                        )
                    }
                } else {
                    items(uiState.tasks, key = { it.id }) { task ->
                        DownloadQueueCard(
                            task = task,
                            onPause = { viewModel.pauseTask(task.id) },
                            onResume = {
                                val allowCellular = !uiState.networkStatus.isWifi
                                viewModel.resumeTask(task.id, allowCellular)
                            },
                            onRetry = { viewModel.retryTask(task.id) },
                            onDelete = { viewModel.deleteTask(task.id) }
                        )
                    }
                }

                if (uiState.history.isNotEmpty()) {
                    item(key = "downloads_history_header") {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Son İndirme Geçmişi",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            TextButton(onClick = viewModel::clearHistory) {
                                Text("Geçmişi Sil")
                            }
                        }
                    }

                    items(uiState.history, key = { "hist_${it.id}" }) { hist ->
                        GlassmorphismCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = hist.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${hist.category} • ${hist.version}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = hist.status,
                                    tint = StatusSuccess,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}

@Composable
private fun DownloadQueueCard(
    task: DownloadTaskItem,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (task.status) {
        DownloadTaskStatus.DOWNLOADING -> MaterialTheme.colorScheme.primary
        DownloadTaskStatus.QUEUED -> MaterialTheme.colorScheme.secondary
        DownloadTaskStatus.PAUSED -> StatusWarning
        DownloadTaskStatus.COMPLETED -> StatusSuccess
        DownloadTaskStatus.FAILED, DownloadTaskStatus.CANCELED -> StatusError
    }

    GlassmorphismCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("download_task_${task.id}"),
        accentColor = statusColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${task.category} • ${task.status.name}",
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = statusColor.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "%${task.progressPercent}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { task.progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            strokeCap = StrokeCap.Round
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val bytesText = "${DownloadFormatters.formatBytes(task.downloadedBytes)} / ${
                if (task.totalBytes > 0) DownloadFormatters.formatBytes(task.totalBytes) else "?"
            }"
            val metricsText = if (task.status == DownloadTaskStatus.DOWNLOADING) {
                "$bytesText • ${task.formattedSpeed} • ETA ${task.formattedEta}"
            } else {
                bytesText
            }
            Text(
                text = metricsText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                when (task.status) {
                    DownloadTaskStatus.DOWNLOADING, DownloadTaskStatus.QUEUED -> {
                        IconButton(onClick = onPause) {
                            Icon(imageVector = Icons.Filled.Pause, contentDescription = "Duraklat", tint = StatusWarning)
                        }
                    }
                    DownloadTaskStatus.PAUSED -> {
                        IconButton(onClick = onResume) {
                            Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = "Devam Et", tint = NeonEmerald)
                        }
                    }
                    DownloadTaskStatus.FAILED -> {
                        IconButton(onClick = onRetry) {
                            Icon(imageVector = Icons.Filled.Refresh, contentDescription = "Yeniden Dene", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    else -> Unit
                }
                IconButton(onClick = onDelete) {
                    Icon(imageVector = Icons.Filled.DeleteOutline, contentDescription = "Sil", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        if (!task.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = task.errorMessage,
                style = MaterialTheme.typography.labelSmall,
                color = if (task.status == DownloadTaskStatus.FAILED) StatusError else StatusWarning
            )
        }
    }
}

@Composable
private fun AddDownloadTaskDialog(
    onDismiss: () -> Unit,
    onAdd: (title: String, url: String, sha1: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var sha1 by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("İndirme Kuyruğuna Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Başlık") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("İndirme URL (HTTPS)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sha1,
                    onValueChange = { sha1 = it },
                    label = { Text("SHA-1 (İsteğe Bağlı)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(title, url, sha1) },
                enabled = url.trim().startsWith("http")
            ) {
                Text("Başlat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
