package com.example.ui.screens.servers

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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.db.entity.SavedServerEntity
import com.example.ui.components.GlassmorphismCard
import com.example.ui.components.RivenEmptyStateCard
import com.example.ui.components.VibrantIconBadge
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

/**
 * Çok oyunculu sunucu listesi, canlı TCP ping testi ve tek tıkla Quick Join ekranı.
 */
@Composable
fun ServersScreen(
    onBack: () -> Unit,
    onQuickJoin: (versionId: String, host: String, port: Int) -> Unit,
    viewModel: ServersViewModel = hiltViewModel()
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
        AddServerDialog(
            defaultVersion = uiState.preferences.lastPlayedVersion,
            onDismiss = { showAddDialog = false },
            onAdd = { name, addr, ver ->
                viewModel.addServer(name, addr, ver)
                showAddDialog = false
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .testTag("servers_screen"),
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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("servers_back_button")) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                    VibrantIconBadge(
                        icon = Icons.Filled.Dns,
                        accentColor = NeonEmerald,
                        secondaryColor = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.servers_title),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "TCP Ping ve Doğrudan Katılım",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("servers_add_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Sunucu Ekle",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (uiState.servers.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    RivenEmptyStateCard(
                        title = "Kayıtlı Sunucu Yok",
                        subtitle = "Favori Minecraft sunucunuzu ekleyip anlık TCP gecikmesini ölçün ve tek tıkla bağlanın.",
                        actionLabel = "Sunucu Ekle",
                        onAction = { showAddDialog = true }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(uiState.servers, key = { it.id }) { server ->
                        ServerItemCard(
                            server = server,
                            isPinging = uiState.pingingServerId == server.id,
                            onPing = { viewModel.pingServer(server) },
                            onJoin = {
                                val targetVersion = server.preferredVersion
                                    .ifBlank { uiState.preferences.lastPlayedVersion }
                                onQuickJoin(targetVersion, server.address, server.port)
                            },
                            onDelete = { viewModel.deleteServer(server) }
                        )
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
private fun ServerItemCard(
    server: SavedServerEntity,
    isPinging: Boolean,
    onPing: () -> Unit,
    onJoin: () -> Unit,
    onDelete: () -> Unit
) {
    val pingColor = when {
        server.lastPingMs == null -> MaterialTheme.colorScheme.onSurfaceVariant
        server.lastPingMs < 0L -> StatusError
        server.lastPingMs <= 80L -> StatusSuccess
        server.lastPingMs <= 160L -> StatusWarning
        else -> StatusError
    }
    val pingLabel = when {
        server.lastPingMs == null -> "Ölçülmedi"
        server.lastPingMs < 0L -> "Çevrimdışı"
        else -> "${server.lastPingMs} ms"
    }

    GlassmorphismCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("server_card_${server.id}"),
        accentColor = pingColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = server.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = pingColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, pingColor.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = pingLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = pingColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${server.address}:${server.port}" +
                        if (server.preferredVersion.isNotBlank()) " • MC ${server.preferredVersion}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = onPing, enabled = !isPinging) {
                    if (isPinging) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.NetworkPing,
                            contentDescription = "Ping Ölç",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Button(
                    onClick = onJoin,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("server_join_${server.id}")
                ) {
                    Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Katıl")
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Sunucuyu Sil",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun AddServerDialog(
    defaultVersion: String,
    onDismiss: () -> Unit,
    onAdd: (name: String, address: String, version: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var version by remember { mutableStateOf(defaultVersion) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Minecraft Sunucusu Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Sunucu Adı") },
                    placeholder = { Text("Ör. Survival Dünyam") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Adres (host veya host:port)") },
                    placeholder = { Text("play.example.net:25565") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = version,
                    onValueChange = { version = it },
                    label = { Text("Minecraft Sürümü") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, address, version) },
                enabled = address.isNotBlank()
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
