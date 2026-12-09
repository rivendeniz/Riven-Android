package com.example.ui.screens.mods

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.domain.model.InstalledModInfo
import com.example.domain.model.ModCategoryFilter
import com.example.domain.model.ModInstallProgress
import com.example.domain.model.ModLoaderType
import com.example.domain.model.ModPlatformSource
import com.example.domain.model.RemoteProjectSummary
import com.example.ui.components.GlassmorphismCard
import com.example.ui.components.PaginationFooterBar
import com.example.ui.components.RivenEmptyStateCard
import com.example.ui.components.RivenErrorStateCard
import com.example.ui.components.ShimmerListPlaceholder
import com.example.ui.components.VibrantIconBadge
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.StatusWarning

/**
 * Modlar Ekranı:
 * - Keşfet (Modrinth / CurseForge sayfa başı 100 mod + liste sonunda sayfalama)
 * - Yüklü modlar, çakışma uyarıları ve SAF ile yerel .jar kurulumu
 * - Güncelleme denetimi ve Mod Loader kurulumu
 */
@Composable
fun ModsScreen(
    viewModel: ModsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showLoaderDialog by remember { mutableStateOf(false) }
    val discoverListState = rememberLazyListState()

    val safJarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importLocalJar(it) }
    }

    var pendingLoaderForLocalJar by remember { mutableStateOf(ModLoaderType.OPTIFINE) }
    val safLoaderJarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.installLocalLoaderJar(it, pendingLoaderForLocalJar) }
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(uiState.currentPage, uiState.searchResults.firstOrNull()?.projectId) {
        if (uiState.searchResults.isNotEmpty()) {
            discoverListState.scrollToItem(0)
        }
    }

    if (showLoaderDialog) {
        ModLoaderInstallerDialog(
            uiState = uiState,
            onDismiss = { showLoaderDialog = false },
            onLoadFabricVersions = viewModel::loadFabricVersions,
            onInstallLoader = { loader, ver ->
                viewModel.installModLoader(loader, ver)
                showLoaderDialog = false
            },
            onPickLocalLoaderJar = { loader ->
                pendingLoaderForLocalJar = loader
                showLoaderDialog = false
                safLoaderJarPicker.launch(arrayOf("application/java-archive", "application/octet-stream", "*/*"))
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
                .testTag("mods_screen"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Başlık + Yerel JAR + Mod Loader Kur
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
                        icon = Icons.Filled.Extension,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        secondaryColor = NeonMagenta
                    )
                    Column {
                        Text(
                            text = "Mod Merkezi",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Profil: ${uiState.preferences.activeInstanceId} • MC ${uiState.mcVersionInput}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            safJarPicker.launch(arrayOf("application/java-archive", "application/octet-stream", "*/*"))
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("mods_import_local_jar_button")
                    ) {
                        Icon(imageVector = Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Yerel .jar")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.loadFabricVersions()
                            showLoaderDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("mods_open_loader_installer_button")
                    ) {
                        Icon(imageVector = Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Loader")
                    }
                }
            }

            // Sekmeler: Keşfet / Yüklü / Güncelleme
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ModsTab.entries.forEachIndexed { idx, tab ->
                    val label = when (tab) {
                        ModsTab.DISCOVER -> tab.label
                        ModsTab.INSTALLED -> "${tab.label} (${uiState.installedMods.size})"
                        ModsTab.UPDATES -> "${tab.label} (${uiState.updatableMods.size})"
                    }
                    SegmentedButton(
                        selected = uiState.activeTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = ModsTab.entries.size),
                        modifier = Modifier.testTag("mods_tab_${tab.name.lowercase()}")
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Çakışma Uyarı Kartı
            AnimatedVisibility(visible = uiState.conflicts.isNotEmpty()) {
                if (uiState.conflicts.isNotEmpty()) {
                    GlassmorphismCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mods_conflict_banner"),
                        accentColor = StatusWarning,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(imageVector = Icons.Filled.WarningAmber, contentDescription = null, tint = StatusWarning)
                            Text(
                                text = "Çakışma Uyarısı (${uiState.conflicts.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusWarning
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        val first = uiState.conflicts.first()
                        Text(
                            text = "${first.modName} ↔ ${first.conflictingWith}: ${first.reason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Aktif İndirme / Bağımlılık Çözümleme Durumu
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
                            Text(text = "${dl.title} kuruluyor", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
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

            when (uiState.activeTab) {
                ModsTab.DISCOVER -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = viewModel::onSearchQueryChanged,
                            placeholder = { Text("Mod ara (ör. Sodium, JEI...)") },
                            leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { viewModel.searchMods(page = 1) }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mods_search_input")
                        )
                        OutlinedTextField(
                            value = uiState.mcVersionInput,
                            onValueChange = viewModel::onMcVersionChanged,
                            label = { Text("MC") },
                            singleLine = true,
                            modifier = Modifier.width(96.dp)
                        )
                        IconButton(
                            onClick = { viewModel.searchMods(page = 1) },
                            modifier = Modifier.testTag("mods_search_submit")
                        ) {
                            Icon(imageVector = Icons.Filled.Refresh, contentDescription = "Ara", tint = MaterialTheme.colorScheme.primary)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(ModPlatformSource.MODRINTH, ModPlatformSource.CURSEFORGE).forEach { src ->
                            FilterChip(
                                selected = uiState.selectedSource == src,
                                onClick = { viewModel.selectSource(src) },
                                label = { Text(src.label) }
                            )
                        }
                        listOf(ModLoaderType.FABRIC, ModLoaderType.FORGE, ModLoaderType.NEOFORGE, ModLoaderType.QUILT).forEach { loader ->
                            FilterChip(
                                selected = uiState.selectedLoader == loader,
                                onClick = { viewModel.selectLoader(loader) },
                                label = { Text(loader.displayName) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ModCategoryFilter.entries.forEach { cat ->
                            FilterChip(
                                selected = uiState.selectedCategory == cat,
                                onClick = { viewModel.selectCategory(cat) },
                                label = { Text(cat.label) }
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
                                    onRetry = { viewModel.searchMods(page = uiState.currentPage) }
                                )
                            }
                        }
                        uiState.searchResults.isEmpty() -> {
                            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                                RivenEmptyStateCard(
                                    title = "Mod Bulunamadı",
                                    subtitle = "Seçilen filtreler veya arama terimi için sonuç bulunamadı.",
                                    actionLabel = "Yenile",
                                    onAction = { viewModel.searchMods(page = 1) }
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
                                items(uiState.searchResults, key = { "${it.source}_${it.projectId}" }) { mod ->
                                    RemoteModCard(
                                        project = mod,
                                        onInstall = { viewModel.installMod(mod) }
                                    )
                                }

                                // Sayfa kontrolleri listenin en sonunda yer alır
                                if (uiState.totalPages > 1 || uiState.searchResults.isNotEmpty()) {
                                    item(key = "mods_pagination_footer") {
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
                }

                ModsTab.INSTALLED -> {
                    if (uiState.installedMods.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            RivenEmptyStateCard(
                                title = "Kurulu Mod Yok",
                                subtitle = "Keşfet sekmesinden mod indirebilir veya yerel .jar dosyası içe aktarabilirsiniz."
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(uiState.installedMods, key = { it.id }) { mod ->
                                InstalledModCard(
                                    mod = mod,
                                    onUpdate = null,
                                    onDelete = { viewModel.deleteMod(mod) }
                                )
                            }
                        }
                    }
                }

                ModsTab.UPDATES -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${uiState.updatableMods.size} mod güncellenebilir",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Button(
                            onClick = viewModel::checkUpdates,
                            enabled = !uiState.isCheckingUpdates,
                            modifier = Modifier.testTag("check_mod_updates_button")
                        ) {
                            if (uiState.isCheckingUpdates) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(imageVector = Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Güncellemeleri Denetle")
                        }
                    }

                    if (uiState.updatableMods.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            RivenEmptyStateCard(
                                title = "Tüm Modlar Güncel",
                                subtitle = "Yeni sürüm kontrolü yapmak için yukarıdaki denetle butonunu kullanın.",
                                actionLabel = "Denetle",
                                onAction = viewModel::checkUpdates
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(uiState.updatableMods, key = { it.id }) { mod ->
                                InstalledModCard(
                                    mod = mod,
                                    onUpdate = { viewModel.updateMod(mod) },
                                    onDelete = { viewModel.deleteMod(mod) }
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
private fun RemoteModCard(
    project: RemoteProjectSummary,
    onInstall: () -> Unit
) {
    GlassmorphismCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("remote_mod_${project.projectId}"),
        accentColor = if (project.source == ModPlatformSource.CURSEFORGE) NeonMagenta else MaterialTheme.colorScheme.primary,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = project.iconUrl,
                contentDescription = project.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title.ifBlank { project.slug }.ifBlank { project.projectId },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${project.author} • ${project.source.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = project.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onInstall,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("install_mod_${project.projectId}")
            ) {
                Icon(imageVector = Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("İndir")
            }
        }
    }
}

@Composable
private fun InstalledModCard(
    mod: InstalledModInfo,
    onUpdate: (() -> Unit)?,
    onDelete: () -> Unit
) {
    GlassmorphismCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = mod.name.ifBlank { mod.fileName },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = mod.loader.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${mod.fileName} • ${mod.versionNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (mod.hasUpdate && !mod.latestAvailableVersion.isNullOrBlank()) {
                    Text(
                        text = "Yeni sürüm mevcut: ${mod.latestAvailableVersion}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (onUpdate != null) {
                    Button(onClick = onUpdate, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                        Icon(imageVector = Icons.Filled.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Güncelle")
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Modu Sil",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun ModLoaderInstallerDialog(
    uiState: ModsUiState,
    onDismiss: () -> Unit,
    onLoadFabricVersions: () -> Unit,
    onInstallLoader: (ModLoaderType, String) -> Unit,
    onPickLocalLoaderJar: (ModLoaderType) -> Unit
) {
    var chosenLoader by remember { mutableStateOf(ModLoaderType.FABRIC) }
    var loaderVersion by remember {
        mutableStateOf(uiState.fabricVersions.firstOrNull()?.version ?: "")
    }

    LaunchedEffect(uiState.fabricVersions) {
        if (chosenLoader == ModLoaderType.FABRIC && loaderVersion.isBlank()) {
            loaderVersion = uiState.fabricVersions.firstOrNull()?.version.orEmpty()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Mod Loader Kurulumu (MC ${uiState.mcVersionInput})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Classpath enjeksiyonu ile Fabric, Forge, NeoForge veya OptiFine profili oluşturun.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        ModLoaderType.FABRIC,
                        ModLoaderType.FORGE,
                        ModLoaderType.NEOFORGE,
                        ModLoaderType.OPTIFINE
                    ).forEach { loader ->
                        FilterChip(
                            selected = chosenLoader == loader,
                            onClick = {
                                chosenLoader = loader
                                if (loader == ModLoaderType.FABRIC) onLoadFabricVersions()
                            },
                            label = { Text(loader.displayName) }
                        )
                    }
                }

                OutlinedTextField(
                    value = loaderVersion,
                    onValueChange = { loaderVersion = it },
                    label = { Text("Loader Sürümü (boş = önerilen)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (chosenLoader != ModLoaderType.FABRIC) {
                    OutlinedButton(
                        onClick = { onPickLocalLoaderJar(chosenLoader) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Yerel ${chosenLoader.displayName} Kurulum .jar Seç")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onInstallLoader(chosenLoader, loaderVersion) },
                enabled = !uiState.isInstallingLoader
            ) {
                Text("Profili Kur")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Kapat")
            }
        }
    )
}
