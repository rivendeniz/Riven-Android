package com.example.ui.screens.versions

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.MinecraftVersionSummary
import com.example.domain.model.VersionDownloadProgress
import com.example.domain.model.VersionReleaseType
import com.example.ui.components.GlassmorphismCard
import com.example.ui.components.PaginationFooterBar
import com.example.ui.components.RivenEmptyStateCard
import com.example.ui.components.RivenErrorStateCard
import com.example.ui.components.ShimmerListPlaceholder
import com.example.ui.components.VibrantIconBadge
import com.example.ui.theme.NeonEmerald

/**
 * Sürümler sekmesi:
 * - Mojang piston-meta üzerinden tüm release, snapshot, eski Alpha/Beta sürümleri (100 öğe/sayfa)
 * - Arama, kategori filtreleme ve liste sonunda sayfalama çubuğu
 * - Shimmer yükleme, boş/hata ekranları ve tek tıkla başlatma
 */
@Composable
fun VersionsScreen(
    onLaunchVersion: (String) -> Unit = {},
    viewModel: VersionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(uiState.currentPage, uiState.selectedFilter) {
        if (uiState.filteredVersions.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .testTag("versions_screen"),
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
                        icon = Icons.Filled.Layers,
                        accentColor = MaterialTheme.colorScheme.primary,
                        secondaryColor = MaterialTheme.colorScheme.secondary
                    )
                    Column {
                        Text(
                            text = "Sürümler",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val subtitle = if (uiState.latestRelease.isNotEmpty()) {
                            "Release: ${uiState.latestRelease} • Snapshot: ${uiState.latestSnapshot}"
                        } else {
                            "Mojang piston-meta sürüm deposu"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                IconButton(
                    onClick = viewModel::loadManifest,
                    modifier = Modifier.testTag("versions_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Sürüm Listesini Yenile",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::onSearchQueryChanged,
                placeholder = { Text("Sürüm ara (ör. 1.21.4, 1.16.5, 24w...)") },
                leadingIcon = {
                    Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                            Icon(imageVector = Icons.Filled.Clear, contentDescription = "Temizle")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("versions_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VersionFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = uiState.selectedFilter == filter,
                        onClick = { viewModel.onFilterSelected(filter) },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("version_filter_${filter.name.lowercase()}")
                    )
                }
            }

            when (val dl = uiState.downloadProgress) {
                is VersionDownloadProgress.FetchingManifest -> {
                    GlassmorphismCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Minecraft ${dl.versionId} manifest ve dosya listesi hazırlanıyor...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                is VersionDownloadProgress.Downloading -> {
                    GlassmorphismCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize()
                            .testTag("version_download_progress_card"),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Minecraft ${dl.versionId} İndiriliyor",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${dl.completedFiles} / ${dl.totalFiles}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { dl.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            strokeCap = StrokeCap.Round
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val dlMb = dl.downloadedBytes / (1024f * 1024f)
                        Text(
                            text = "${dl.stage} • ${String.format("%.1f MB", dlMb)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                else -> Unit
            }

            when {
                uiState.isLoadingManifest && uiState.filteredVersions.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        ShimmerListPlaceholder(itemCount = 5)
                    }
                }

                uiState.manifestError != null && uiState.filteredVersions.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        RivenErrorStateCard(
                            message = uiState.manifestError.orEmpty(),
                            onRetry = viewModel::loadManifest
                        )
                    }
                }

                uiState.filteredVersions.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        RivenEmptyStateCard(
                            title = "Sürüm Bulunamadı",
                            subtitle = "Seçilen filtreye uygun Minecraft sürümü bulunamadı.",
                            actionLabel = "Filtreyi Sıfırla",
                            onAction = {
                                viewModel.onSearchQueryChanged("")
                                viewModel.onFilterSelected(VersionFilter.ALL)
                            }
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(
                            items = uiState.filteredVersions,
                            key = { it.id }
                        ) { version ->
                            val isThisDownloading = when (val dl = uiState.downloadProgress) {
                                is VersionDownloadProgress.FetchingManifest -> dl.versionId == version.id
                                is VersionDownloadProgress.Downloading -> dl.versionId == version.id
                                else -> false
                            }

                            VersionItemCard(
                                version = version,
                                isDownloading = isThisDownloading,
                                onDownload = { viewModel.downloadVersion(version) },
                                onDelete = { viewModel.deleteVersion(version.id) },
                                onLaunch = {
                                    viewModel.selectAsActiveVersion(version.id)
                                    onLaunchVersion(version.id)
                                }
                            )
                        }

                        // Sayfalama çubuğu listenin en sonunda yer alır
                        if (uiState.totalPages > 1 || uiState.totalFilteredCount > 0) {
                            item(key = "versions_pagination_footer") {
                                Spacer(modifier = Modifier.height(6.dp))
                                PaginationFooterBar(
                                    currentPage = uiState.currentPage,
                                    totalPages = uiState.totalPages,
                                    totalItems = uiState.totalFilteredCount,
                                    pageSize = uiState.pageSize,
                                    onPageSelected = viewModel::selectPage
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
private fun VersionItemCard(
    version: MinecraftVersionSummary,
    isDownloading: Boolean,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    onLaunch: () -> Unit
) {
    val typeColor = when (version.type) {
        VersionReleaseType.RELEASE -> MaterialTheme.colorScheme.primary
        VersionReleaseType.SNAPSHOT -> MaterialTheme.colorScheme.secondary
        VersionReleaseType.OLD_BETA,
        VersionReleaseType.OLD_ALPHA -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    GlassmorphismCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("version_card_${version.id}"),
        accentColor = if (version.isInstalled) NeonEmerald else typeColor,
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
                        text = version.id,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = typeColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, typeColor.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = version.type.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = typeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (version.isInstalled) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Kurulu",
                            tint = NeonEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                val dateLabel = version.releaseTime.take(10)
                Text(
                    text = "$dateLabel • Java ${version.requiredJava.major}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isDownloading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp
                    )
                } else if (version.isInstalled) {
                    Button(
                        onClick = onLaunch,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("launch_version_${version.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Başlat")
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_version_${version.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Sürümü Sil",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onDownload,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("download_version_${version.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("İndir")
                    }
                }
            }
        }
    }
}
