package com.example.ui.screens.mods

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.mods.ModLoaderInstaller
import com.example.data.mods.ModManager
import com.example.domain.model.FabricLoaderVersionInfo
import com.example.domain.model.InstalledModInfo
import com.example.domain.model.LauncherPreferences
import com.example.domain.model.ModCategoryFilter
import com.example.domain.model.ModConflictWarning
import com.example.domain.model.ModInstallProgress
import com.example.domain.model.ModLoaderType
import com.example.domain.model.ModPlatformSource
import com.example.domain.model.RemoteProjectSummary
import com.example.domain.repository.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ModsTab(val label: String) {
    DISCOVER("Keşfet"),
    INSTALLED("Yüklü"),
    UPDATES("Güncelleme")
}

data class ModsUiState(
    val activeTab: ModsTab = ModsTab.DISCOVER,
    val selectedSource: ModPlatformSource = ModPlatformSource.MODRINTH,
    val isCurseForgeConfigured: Boolean = false,
    val selectedLoader: ModLoaderType = ModLoaderType.FABRIC,
    val selectedCategory: ModCategoryFilter = ModCategoryFilter.ALL,
    val mcVersionInput: String = "1.21.4",
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val searchResults: List<RemoteProjectSummary> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val totalHits: Int = 0,
    val pageSize: Int = ModManager.DEFAULT_PAGE_SIZE,
    val installedMods: List<InstalledModInfo> = emptyList(),
    val conflicts: List<ModConflictWarning> = emptyList(),
    val installProgress: ModInstallProgress = ModInstallProgress.Idle,
    val isCheckingUpdates: Boolean = false,
    val fabricVersions: List<FabricLoaderVersionInfo> = emptyList(),
    val isInstallingLoader: Boolean = false,
    val preferences: LauncherPreferences = LauncherPreferences(),
    val statusMessage: String? = null
) {
    val updatableMods: List<InstalledModInfo>
        get() = installedMods.filter { it.hasUpdate }
}

@HiltViewModel
class ModsViewModel @Inject constructor(
    private val modManager: ModManager,
    private val modLoaderInstaller: ModLoaderInstaller,
    private val accountRepository: AccountRepository
) : ViewModel() {

    private val activeTab = MutableStateFlow(ModsTab.DISCOVER)
    private val selectedSource = MutableStateFlow(ModPlatformSource.MODRINTH)
    private val selectedLoader = MutableStateFlow(ModLoaderType.FABRIC)
    private val selectedCategory = MutableStateFlow(ModCategoryFilter.ALL)
    private val mcVersionInput = MutableStateFlow("1.21.4")
    private val searchQuery = MutableStateFlow("")
    private val isSearching = MutableStateFlow(false)
    private val searchError = MutableStateFlow<String?>(null)
    private val searchResults = MutableStateFlow<List<RemoteProjectSummary>>(emptyList())
    private val currentPage = MutableStateFlow(1)
    private val totalPages = MutableStateFlow(1)
    private val totalHits = MutableStateFlow(0)
    private val installProgress = MutableStateFlow<ModInstallProgress>(ModInstallProgress.Idle)
    private val isCheckingUpdates = MutableStateFlow(false)
    private val fabricVersions = MutableStateFlow<List<FabricLoaderVersionInfo>>(emptyList())
    private val isInstallingLoader = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    private var installJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val prefs = accountRepository.observePreferences().first()
            mcVersionInput.value = extractBaseMcVersion(prefs.lastPlayedVersion)
            selectedLoader.value = ModLoaderType.fromId(prefs.selectedLoader)
            searchMods(page = 1)
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val installedModsFlow = accountRepository.observePreferences().flatMapLatest { prefs ->
        modManager.observeInstalledMods(prefs.activeInstanceId)
    }

    val uiState: StateFlow<ModsUiState> = combine(
        activeTab,
        selectedSource,
        selectedLoader,
        selectedCategory,
        mcVersionInput,
        searchQuery,
        isSearching,
        searchError,
        searchResults,
        currentPage,
        totalPages,
        totalHits,
        installedModsFlow,
        installProgress,
        isCheckingUpdates,
        fabricVersions,
        isInstallingLoader,
        accountRepository.observePreferences(),
        statusMessage
    ) { values ->
        val tab = values[0] as ModsTab
        val source = values[1] as ModPlatformSource
        val loader = values[2] as ModLoaderType
        val category = values[3] as ModCategoryFilter
        val mcVer = values[4] as String
        val query = values[5] as String
        val searching = values[6] as Boolean
        val error = values[7] as String?
        @Suppress("UNCHECKED_CAST")
        val results = values[8] as List<RemoteProjectSummary>
        val page = values[9] as Int
        val pages = values[10] as Int
        val hits = values[11] as Int
        @Suppress("UNCHECKED_CAST")
        val installed = values[12] as List<InstalledModInfo>
        val progress = values[13] as ModInstallProgress
        val checkingUpdates = values[14] as Boolean
        @Suppress("UNCHECKED_CAST")
        val fabVersions = values[15] as List<FabricLoaderVersionInfo>
        val loaderBusy = values[16] as Boolean
        val prefs = values[17] as LauncherPreferences
        val message = values[18] as String?

        ModsUiState(
            activeTab = tab,
            selectedSource = source,
            isCurseForgeConfigured = modManager.isCurseForgeKeyConfigured(),
            selectedLoader = loader,
            selectedCategory = category,
            mcVersionInput = mcVer,
            searchQuery = query,
            isSearching = searching,
            searchError = error,
            searchResults = results,
            currentPage = page,
            totalPages = pages,
            totalHits = hits,
            installedMods = installed,
            conflicts = modManager.detectConflicts(installed, loader),
            installProgress = progress,
            isCheckingUpdates = checkingUpdates,
            fabricVersions = fabVersions,
            isInstallingLoader = loaderBusy,
            preferences = prefs,
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ModsUiState(isSearching = true)
    )

    fun selectTab(tab: ModsTab) {
        activeTab.value = tab
    }

    fun selectSource(source: ModPlatformSource) {
        selectedSource.value = source
        searchMods(page = 1)
    }

    fun selectLoader(loader: ModLoaderType) {
        selectedLoader.value = loader
        searchMods(page = 1)
    }

    fun selectCategory(category: ModCategoryFilter) {
        selectedCategory.value = category
        searchMods(page = 1)
    }

    fun onMcVersionChanged(version: String) {
        mcVersionInput.value = version
    }

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
    }

    fun selectPage(page: Int) {
        val target = page.coerceIn(1, totalPages.value.coerceAtLeast(1))
        if (target != currentPage.value) {
            searchMods(page = target)
        }
    }

    fun searchMods(page: Int = 1) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val safePage = page.coerceAtLeast(1)
            currentPage.value = safePage
            isSearching.value = true
            searchError.value = null
            modManager.searchProjectsPaged(
                query = searchQuery.value,
                source = selectedSource.value,
                isModpack = false,
                mcVersion = mcVersionInput.value.trim().takeIf { it.isNotEmpty() },
                loader = selectedLoader.value,
                category = selectedCategory.value,
                page = safePage,
                pageSize = ModManager.DEFAULT_PAGE_SIZE
            ).onSuccess { result ->
                searchResults.value = result.items
                currentPage.value = result.page
                totalHits.value = result.totalHits
                totalPages.value = result.totalPages
            }.onFailure { err ->
                searchResults.value = emptyList()
                totalHits.value = 0
                totalPages.value = 1
                searchError.value = err.localizedMessage ?: "Mod araması başarısız."
            }
            isSearching.value = false
        }
    }

    fun installMod(project: RemoteProjectSummary) {
        installJob?.cancel()
        installJob = viewModelScope.launch {
            val prefs = uiState.value.preferences
            modManager.installModWithDependencies(
                project = project,
                mcVersion = mcVersionInput.value.trim().ifBlank { "1.21.4" },
                loader = selectedLoader.value,
                instanceId = prefs.activeInstanceId,
                instanceDirOverride = prefs.activeInstanceDir
            ).collect { progress ->
                installProgress.value = progress
                if (progress is ModInstallProgress.Completed) {
                    statusMessage.value = progress.message
                } else if (progress is ModInstallProgress.Error) {
                    statusMessage.value = progress.message
                }
            }
        }
    }

    fun importLocalJar(uri: Uri) {
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            modManager.importLocalJar(
                uri = uri,
                mcVersion = mcVersionInput.value.trim().ifBlank { "1.21.4" },
                defaultLoader = selectedLoader.value,
                instanceId = prefs.activeInstanceId,
                instanceDirOverride = prefs.activeInstanceDir
            ).onSuccess { mod ->
                statusMessage.value = "${mod.name} (${mod.loader.displayName}) mods/ klasörüne eklendi."
            }.onFailure { err ->
                statusMessage.value = err.localizedMessage ?: "Yerel .jar kurulamadı."
            }
        }
    }

    fun checkUpdates() {
        viewModelScope.launch {
            isCheckingUpdates.value = true
            val prefs = uiState.value.preferences
            modManager.checkForUpdates(
                instanceId = prefs.activeInstanceId,
                mcVersion = mcVersionInput.value.trim().ifBlank { "1.21.4" },
                loader = selectedLoader.value
            ).onSuccess { count ->
                statusMessage.value = if (count > 0) {
                    "$count mod için güncelleme bulundu."
                } else {
                    "Tüm modlar güncel."
                }
            }.onFailure { err ->
                statusMessage.value = err.localizedMessage ?: "Güncelleme denetimi başarısız."
            }
            isCheckingUpdates.value = false
        }
    }

    fun updateMod(mod: InstalledModInfo) {
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            modManager.updateInstalledMod(mod, prefs.activeInstanceDir)
                .onSuccess { msg -> statusMessage.value = msg }
                .onFailure { err -> statusMessage.value = err.localizedMessage ?: "Mod güncellenemedi." }
        }
    }

    fun deleteMod(mod: InstalledModInfo) {
        viewModelScope.launch {
            modManager.deleteInstalledMod(mod)
                .onSuccess { statusMessage.value = "${mod.fileName} kaldırıldı." }
                .onFailure { err -> statusMessage.value = err.localizedMessage ?: "Mod silinemedi." }
        }
    }

    fun loadFabricVersions() {
        viewModelScope.launch {
            val mcVer = mcVersionInput.value.trim().ifBlank { "1.21.4" }
            modLoaderInstaller.fetchFabricLoaders(mcVer)
                .onSuccess { fabricVersions.value = it.take(12) }
        }
    }

    fun installModLoader(loader: ModLoaderType, loaderVersion: String) {
        viewModelScope.launch {
            isInstallingLoader.value = true
            val mcVer = mcVersionInput.value.trim().ifBlank { "1.21.4" }
            val result = if (loader == ModLoaderType.FABRIC) {
                modLoaderInstaller.installFabric(mcVer, loaderVersion.takeIf { it.isNotBlank() })
            } else {
                modLoaderInstaller.installClasspathLoaderProfile(loader, mcVer, loaderVersion)
            }
            result.onSuccess { profileId ->
                selectedLoader.value = loader
                statusMessage.value = "$profileId profili classpath enjeksiyonu ile kuruldu."
            }.onFailure { err ->
                statusMessage.value = err.localizedMessage ?: "Mod loader kurulumu başarısız."
            }
            isInstallingLoader.value = false
        }
    }

    fun installLocalLoaderJar(uri: Uri, loader: ModLoaderType) {
        viewModelScope.launch {
            isInstallingLoader.value = true
            val mcVer = mcVersionInput.value.trim().ifBlank { "1.21.4" }
            modLoaderInstaller.installLocalLoaderInstallerJar(uri, loader, mcVer)
                .onSuccess { profileId ->
                    selectedLoader.value = loader
                    statusMessage.value = "$profileId yerel kurulum JAR'ı ile yapılandırıldı."
                }
                .onFailure { err ->
                    statusMessage.value = err.localizedMessage ?: "Yerel loader JAR kurulamadı."
                }
            isInstallingLoader.value = false
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    private fun extractBaseMcVersion(profileOrVersion: String): String {
        val match = Regex("""(\d+\.\d+(?:\.\d+)?)""").find(profileOrVersion)
        return match?.groupValues?.getOrNull(1) ?: "1.21.4"
    }
}
