package com.example.ui.screens.modpacks

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.mods.ModManager
import com.example.data.mods.ModpackManager
import com.example.domain.model.LauncherPreferences
import com.example.domain.model.ModCategoryFilter
import com.example.domain.model.ModInstallProgress
import com.example.domain.model.ModPlatformSource
import com.example.domain.model.ModpackInstanceInfo
import com.example.domain.model.RemoteProjectSummary
import com.example.domain.model.RemoteProjectVersion
import com.example.domain.repository.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ModpacksTab(val label: String) {
    DISCOVER("Keşfet"),
    INSTALLED("Yüklü Paketler")
}

data class ModpacksUiState(
    val activeTab: ModpacksTab = ModpacksTab.DISCOVER,
    val selectedSource: ModPlatformSource = ModPlatformSource.MODRINTH,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val popularModpacks: List<RemoteProjectSummary> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val totalHits: Int = 0,
    val pageSize: Int = ModManager.DEFAULT_PAGE_SIZE,
    val installedInstances: List<ModpackInstanceInfo> = emptyList(),
    val versionPickerProject: RemoteProjectSummary? = null,
    val availableVersions: List<RemoteProjectVersion> = emptyList(),
    val isLoadingVersions: Boolean = false,
    val installProgress: ModInstallProgress = ModInstallProgress.Idle,
    val preferences: LauncherPreferences = LauncherPreferences(),
    val statusMessage: String? = null
)

@HiltViewModel
class ModpacksViewModel @Inject constructor(
    private val modManager: ModManager,
    private val modpackManager: ModpackManager,
    private val accountRepository: AccountRepository
) : ViewModel() {

    private val activeTab = MutableStateFlow(ModpacksTab.DISCOVER)
    private val selectedSource = MutableStateFlow(ModPlatformSource.MODRINTH)
    private val searchQuery = MutableStateFlow("")
    private val isSearching = MutableStateFlow(false)
    private val searchError = MutableStateFlow<String?>(null)
    private val popularModpacks = MutableStateFlow<List<RemoteProjectSummary>>(emptyList())
    private val currentPage = MutableStateFlow(1)
    private val totalPages = MutableStateFlow(1)
    private val totalHits = MutableStateFlow(0)
    private val versionPickerProject = MutableStateFlow<RemoteProjectSummary?>(null)
    private val availableVersions = MutableStateFlow<List<RemoteProjectVersion>>(emptyList())
    private val isLoadingVersions = MutableStateFlow(false)
    private val installProgress = MutableStateFlow<ModInstallProgress>(ModInstallProgress.Idle)
    private val statusMessage = MutableStateFlow<String?>(null)

    private var installJob: Job? = null
    private var searchJob: Job? = null

    init {
        searchModpacks(page = 1)
    }

    val uiState: StateFlow<ModpacksUiState> = combine(
        activeTab,
        selectedSource,
        searchQuery,
        isSearching,
        searchError,
        popularModpacks,
        currentPage,
        totalPages,
        totalHits,
        modpackManager.observeInstances(),
        versionPickerProject,
        availableVersions,
        isLoadingVersions,
        installProgress,
        accountRepository.observePreferences(),
        statusMessage
    ) { values ->
        ModpacksUiState(
            activeTab = values[0] as ModpacksTab,
            selectedSource = values[1] as ModPlatformSource,
            searchQuery = values[2] as String,
            isSearching = values[3] as Boolean,
            searchError = values[4] as String?,
            popularModpacks = @Suppress("UNCHECKED_CAST") (values[5] as List<RemoteProjectSummary>),
            currentPage = values[6] as Int,
            totalPages = values[7] as Int,
            totalHits = values[8] as Int,
            installedInstances = @Suppress("UNCHECKED_CAST") (values[9] as List<ModpackInstanceInfo>),
            versionPickerProject = values[10] as RemoteProjectSummary?,
            availableVersions = @Suppress("UNCHECKED_CAST") (values[11] as List<RemoteProjectVersion>),
            isLoadingVersions = values[12] as Boolean,
            installProgress = values[13] as ModInstallProgress,
            preferences = values[14] as LauncherPreferences,
            statusMessage = values[15] as String?
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ModpacksUiState(isSearching = true)
    )

    fun selectTab(tab: ModpacksTab) {
        activeTab.value = tab
    }

    fun selectSource(source: ModPlatformSource) {
        selectedSource.value = source
        searchModpacks(page = 1)
    }

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
    }

    fun selectPage(page: Int) {
        val target = page.coerceIn(1, totalPages.value.coerceAtLeast(1))
        if (target != currentPage.value) {
            searchModpacks(page = target)
        }
    }

    fun searchModpacks(page: Int = 1) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val safePage = page.coerceAtLeast(1)
            currentPage.value = safePage
            isSearching.value = true
            searchError.value = null
            modManager.searchProjectsPaged(
                query = searchQuery.value,
                source = selectedSource.value,
                isModpack = true,
                mcVersion = null,
                loader = null,
                category = ModCategoryFilter.ALL,
                page = safePage,
                pageSize = ModManager.DEFAULT_PAGE_SIZE
            ).onSuccess { result ->
                popularModpacks.value = result.items
                currentPage.value = result.page
                totalHits.value = result.totalHits
                totalPages.value = result.totalPages
            }.onFailure { err ->
                popularModpacks.value = emptyList()
                totalHits.value = 0
                totalPages.value = 1
                searchError.value = err.localizedMessage ?: "Modpack listesi alınamadı."
            }
            isSearching.value = false
        }
    }

    fun openVersionPicker(project: RemoteProjectSummary) {
        versionPickerProject.value = project
        availableVersions.value = emptyList()
        viewModelScope.launch {
            isLoadingVersions.value = true
            modManager.fetchProjectVersions(
                projectId = project.projectId,
                source = project.source,
                mcVersion = null,
                loader = null
            ).onSuccess { versions ->
                availableVersions.value = versions.take(15)
            }.onFailure { err ->
                statusMessage.value = err.localizedMessage ?: "Paket sürümleri alınamadı."
            }
            isLoadingVersions.value = false
        }
    }

    fun dismissVersionPicker() {
        versionPickerProject.value = null
        availableVersions.value = emptyList()
    }

    fun installModpackVersion(project: RemoteProjectSummary, version: RemoteProjectVersion) {
        dismissVersionPicker()
        installJob?.cancel()
        installJob = viewModelScope.launch {
            modpackManager.installRemoteModpack(project, version).collect { progress ->
                installProgress.value = progress
                if (progress is ModInstallProgress.Completed) {
                    statusMessage.value = progress.message
                    activeTab.value = ModpacksTab.INSTALLED
                } else if (progress is ModInstallProgress.Error) {
                    statusMessage.value = progress.message
                }
            }
        }
    }

    fun importLocalModpackArchive(uri: Uri) {
        installJob?.cancel()
        installJob = viewModelScope.launch {
            modpackManager.installLocalModpackArchive(uri).collect { progress ->
                installProgress.value = progress
                if (progress is ModInstallProgress.Completed) {
                    statusMessage.value = progress.message
                    activeTab.value = ModpacksTab.INSTALLED
                } else if (progress is ModInstallProgress.Error) {
                    statusMessage.value = progress.message
                }
            }
        }
    }

    fun activateInstance(instance: ModpackInstanceInfo, onReadyLaunch: (String) -> Unit) {
        viewModelScope.launch {
            modpackManager.activateInstance(instance)
                .onSuccess { profileVersion ->
                    statusMessage.value = "${instance.name} aktif instance olarak ayarlandı."
                    onReadyLaunch(profileVersion)
                }
                .onFailure { err ->
                    statusMessage.value = err.localizedMessage ?: "Instance etkinleştirilemedi."
                }
        }
    }

    fun deleteInstance(instance: ModpackInstanceInfo) {
        viewModelScope.launch {
            modpackManager.deleteInstance(instance)
                .onSuccess { statusMessage.value = "${instance.name} silindi." }
                .onFailure { err -> statusMessage.value = err.localizedMessage ?: "Instance silinemedi." }
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
