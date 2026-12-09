package com.example.ui.screens.modpacks

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.domain.model.ModInstallProgress
import com.example.domain.model.ModPlatformSource
import com.example.domain.model.ModpackInstanceInfo
import com.example.domain.model.RemoteProjectSummary
import com.example.ui.components.GlassmorphismCard
import com.example.ui.components.PaginationFooterBar
import com.example.ui.components.RivenEmptyStateCard
import com.example.ui.components.RivenErrorStateCard
import com.example.ui.components.ShimmerListPlaceholder
import com.example.ui.components.VibrantIconBadge
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta

/**
 * Modpackler Ekranı:
 * - Keşfet: Sayfa başına ~100 Modrinth/CurseForge modpack + liste sonunda sayfalama
 * - Yüklü Paketler: İzole instance klasörleri, başlatma ve SAF ile yerel .mrpack/.zip kurulumu
 */
@Composable
fun ModpacksScreen(
    onLaunchInstance: (String) -> Unit = {},
    viewModel: ModpacksViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val discoverListState = rememberLazyListState()

    val safArchivePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importLocalModpackArchive(it) }
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(uiState.currentPage, uiState.popularModpacks.firstOrNull()?.projectId) {
        if (uiState.popularModpacks.isNotEmpty()) {
            discoverListState.scrollToItem(0)
        }
    }

    val pickerProject = uiState.versionPickerProject
    if (pickerProject != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissVersionPicker,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("${pickerProject.title} — Sürüm Seç") },
            text = {
                if (uiState.isLoadingVersions) {
                    Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (uiState.availableVersions.isEmpty()) {
                    Text("Bu modpack için indirilebilir sürüm bulunamadı.")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.availableVersions, key = { it.versionId }) { version ->
                            GlassmorphismCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(12.dp),
                                onClick = { viewModel.installModpackVersion(pickerProject, version) }
                            ) {
                                Text(
                                    text = version.name.ifBlank { version.versionNumber },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "MC: ${version.gameVersions.firstOrNull() ?: "?"} • ${version.loaders.joinToString(", ").ifEmpty { version.versionNumber }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissVersionPicker) {
                    Text("Kapat")
                }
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
                .testTag("modpacks_screen"),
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
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VibrantIconBadge(
                        icon = Icons.Filled.Inventory2,
                        accentColor = NeonEmerald,
                        secondaryColor = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Modpack Kütüphanesi",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = ".mrpack ve CurseForge .zip izole instance yöneticisi",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        safArchivePicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("modpacks_import_archive_button")
                ) {
                    Icon(imageVector = Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(".mrpack / .zip")
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ModpacksTab.entries.forEachIndexed { idx, tab ->
                    val label = if (tab == ModpacksTab.INSTALLED) {
                        "${tab.label} (${uiState.installedInstances.size})"
                    } else {
                        tab.label
                    }
                    SegmentedButton(
                        selected = uiState.activeTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = ModpacksTab.entries.size),
                        modifier = Modifier.testTag("modpacks_tab_${tab.name.lowercase()}")
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            when (val dl = uiState.installProgress) {
                is ModInstallProgress.Resolving -> {
                    GlassmorphismCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(text = dl.title, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                is ModInstallProgress.Downloading -> {
                    GlassmorphismCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = "${dl.title} Kuruluyor", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text(text = "${dl.completed}/${dl.total}", style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { if (dl.total > 0) dl.completed.toFloat() / dl.total else 0f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = dl.currentFile, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                else -> Unit
            }

            if (uiState.activeTab == ModpacksTab.DISCOVER) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = viewModel::onSearchQueryChanged,
                        placeholder = { Text("Popüler modpack ara...") },
                        leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { viewModel.searchModpacks(page = 1) }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("modpacks_search_input")
                    )
                    IconButton(onClick = { viewModel.searchModpacks(page = 1) }) {
                        Icon(imageVector = Icons.Filled.Refresh, contentDescription = "Yenile", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ModPlatformSource.MODRINTH, ModPlatformSource.CURSEFORGE).forEach { src ->
                        FilterChip(
                            selected = uiState.selectedSource == src,
                            onClick = { viewModel.selectSource(src) },
                            label = { Text(src.label) }
                        )
                    }
                }

                when {
                    uiState.isSearching -> {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            ShimmerListPlaceholder(itemCount = 5)
                        }
                    }
                    uiState.searchError != null -> {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            RivenErrorStateCard(
                                message = uiState.searchError.orEmpty(),
                                onRetry = { viewModel.searchModpacks(page = uiState.currentPage) }
                            )
                        }
                    }
                    uiState.popularModpacks.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            RivenEmptyStateCard(
                                title = "Modpack Bulunamadı",
                                subtitle = "Arama kriterlerinize uygun paket bulunamadı.",
                                actionLabel = "Yenile",
                                onAction = { viewModel.searchModpacks(page = 1) }
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = discoverListState,
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(uiState.popularModpacks, key = { "${it.source}_${it.projectId}" }) { pack ->
                                RemoteModpackCard(
                                    pack = pack,
                                    onSelectVersion = { viewModel.openVersionPicker(pack) }
                                )
                            }

                            // Sayfalama çubuğu listenin en sonunda yer alır
                            if (uiState.totalPages > 1 || uiState.popularModpacks.isNotEmpty()) {
                                item(key = "modpacks_pagination_footer") {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    PaginationFooterBar(
                                        currentPage = uiState.currentPage,
                                        totalPages = uiState.totalPages,
                                        totalItems = uiState.totalHits,
                                        pageSize = uiState.pageSize,
                                        onPageSelected = viewModel::selectPage
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (uiState.installedInstances.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        RivenEmptyStateCard(
                            title = "Kurulu Modpack Yok",
                            subtitle = "Keşfet sekmesinden bir paket kurabilir veya .mrpack / .zip dosyası seçebilirsiniz."
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(uiState.installedInstances, key = { it.id }) { instance ->
                            InstalledInstanceCard(
                                instance = instance,
                                isActive = uiState.preferences.activeInstanceId == instance.id,
                                onActivateAndLaunch = {
                                    viewModel.activateInstance(instance, onLaunchInstance)
                                },
                                onDelete = { viewModel.deleteInstance(instance) }
                            )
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
private fun RemoteModpackCard(
    pack: RemoteProjectSummary,
    onSelectVersion: () -> Unit
) {
    GlassmorphismCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = if (pack.source == ModPlatformSource.CURSEFORGE) NeonMagenta else NeonEmerald,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = pack.iconUrl,
                contentDescription = pack.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pack.title.ifBlank { pack.slug }.ifBlank { pack.projectId },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${pack.author} • ${pack.source.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = pack.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onSelectVersion,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("select_modpack_${pack.projectId}")
            ) {
                Icon(imageVector = Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Kur")
            }
        }
    }
}

@Composable
private fun InstalledInstanceCard(
    instance: ModpackInstanceInfo,
    isActive: Boolean,
    onActivateAndLaunch: () -> Unit,
    onDelete: () -> Unit
) {
    GlassmorphismCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = instance.name.ifBlank { instance.id },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "${instance.loader.displayName} ${instance.mcVersion}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${instance.modCount} mod • İzole klasör: instances/${instance.id}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = onActivateAndLaunch,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isActive) "Oyna" else "Aktif Et")
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Instance Sil",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
