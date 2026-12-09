package com.example.ui.screens.versions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.db.dao.DownloadHistoryDao
import com.example.data.minecraft.MinecraftVersionDownloader
import com.example.domain.model.DownloadHistoryItem
import com.example.domain.model.MinecraftVersionSummary
import com.example.domain.model.VersionDownloadProgress
import com.example.domain.model.VersionReleaseType
import com.example.domain.repository.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class VersionFilter(val label: String) {
    ALL("Tümü"),
    RELEASE("Release"),
    SNAPSHOT("Snapshot"),
    LEGACY("Eski Alpha/Beta"),
    INSTALLED("Kurulu")
}

data class VersionsUiState(
    val isLoadingManifest: Boolean = false,
    val manifestError: String? = null,
    val latestRelease: String = "",
    val latestSnapshot: String = "",
    val searchQuery: String = "",
    val selectedFilter: VersionFilter = VersionFilter.RELEASE,
    val filteredVersions: List<MinecraftVersionSummary> = emptyList(),
    val totalFilteredCount: Int = 0,
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val pageSize: Int = VersionsViewModel.VERSIONS_PAGE_SIZE,
    val downloadProgress: VersionDownloadProgress = VersionDownloadProgress.Idle,
    val recentHistory: List<DownloadHistoryItem> = emptyList(),
    val statusMessage: String? = null
)

@HiltViewModel
class VersionsViewModel @Inject constructor(
    private val versionDownloader: MinecraftVersionDownloader,
    private val accountRepository: AccountRepository,
    downloadHistoryDao: DownloadHistoryDao
) : ViewModel() {

    private val isLoading = MutableStateFlow(false)
    private val manifestError = MutableStateFlow<String?>(null)
    private val latestRelease = MutableStateFlow("")
    private val latestSnapshot = MutableStateFlow("")
    private val allVersions = MutableStateFlow<List<MinecraftVersionSummary>>(emptyList())
    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(VersionFilter.RELEASE)
    private val currentPage = MutableStateFlow(1)
    private val downloadProgress = MutableStateFlow<VersionDownloadProgress>(VersionDownloadProgress.Idle)
    private val statusMessage = MutableStateFlow<String?>(null)

    private var downloadJob: Job? = null

    init {
        loadManifest()
    }

    val uiState: StateFlow<VersionsUiState> = combine(
        isLoading,
        manifestError,
        latestRelease,
        latestSnapshot,
        allVersions,
        searchQuery,
        selectedFilter,
        currentPage,
        downloadProgress,
        downloadHistoryDao.observeDownloadHistory().map { list -> list.take(5).map { it.toDomain() } },
        statusMessage
    ) { values ->
        val loading = values[0] as Boolean
        val error = values[1] as String?
        val latestRel = values[2] as String
        val latestSnap = values[3] as String
        @Suppress("UNCHECKED_CAST")
        val versions = values[4] as List<MinecraftVersionSummary>
        val query = values[5] as String
        val filter = values[6] as VersionFilter
        val requestedPage = values[7] as Int
        val dlProgress = values[8] as VersionDownloadProgress
        @Suppress("UNCHECKED_CAST")
        val history = values[9] as List<DownloadHistoryItem>
        val message = values[10] as String?

        val filtered = versions.filter { item ->
            val matchesFilter = when (filter) {
                VersionFilter.ALL -> true
                VersionFilter.RELEASE -> item.type == VersionReleaseType.RELEASE
                VersionFilter.SNAPSHOT -> item.type == VersionReleaseType.SNAPSHOT
                VersionFilter.LEGACY ->
                    item.type == VersionReleaseType.OLD_BETA || item.type == VersionReleaseType.OLD_ALPHA
                VersionFilter.INSTALLED -> item.isInstalled
            }
            val matchesQuery = query.isBlank() || item.id.contains(query.trim(), ignoreCase = true)
            matchesFilter && matchesQuery
        }

        val totalCount = filtered.size
        val pages = if (totalCount == 0) 1 else ((totalCount + VERSIONS_PAGE_SIZE - 1) / VERSIONS_PAGE_SIZE)
        val safePage = requestedPage.coerceIn(1, pages)
        val fromIdx = (safePage - 1) * VERSIONS_PAGE_SIZE
        val toIdx = (fromIdx + VERSIONS_PAGE_SIZE).coerceAtMost(totalCount)
        val pageSlice = if (fromIdx < totalCount) filtered.subList(fromIdx, toIdx) else emptyList()

        VersionsUiState(
            isLoadingManifest = loading,
            manifestError = error,
            latestRelease = latestRel,
            latestSnapshot = latestSnap,
            searchQuery = query,
            selectedFilter = filter,
            filteredVersions = pageSlice,
            totalFilteredCount = totalCount,
            currentPage = safePage,
            totalPages = pages,
            pageSize = VERSIONS_PAGE_SIZE,
            downloadProgress = dlProgress,
            recentHistory = history,
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VersionsUiState(isLoadingManifest = true)
    )

    fun loadManifest() {
        viewModelScope.launch {
            isLoading.value = true
            manifestError.value = null
            versionDownloader.fetchVersionManifest()
                .onSuccess { result ->
                    latestRelease.value = result.latestRelease
                    latestSnapshot.value = result.latestSnapshot
                    allVersions.value = result.versions
                }
                .onFailure { err ->
                    manifestError.value = err.localizedMessage ?: "Sürüm listesi yüklenemedi."
                }
            isLoading.value = false
        }
    }

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
        currentPage.value = 1
    }

    fun onFilterSelected(filter: VersionFilter) {
        selectedFilter.value = filter
        currentPage.value = 1
    }

    fun selectPage(page: Int) {
        currentPage.value = page.coerceAtLeast(1)
    }

    fun downloadVersion(summary: MinecraftVersionSummary) {
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            versionDownloader.downloadVersion(summary).collect { progress ->
                downloadProgress.value = progress
                when (progress) {
                    is VersionDownloadProgress.Completed -> {
                        refreshInstalledFlags()
                        accountRepository.updateLastPlayedVersion(summary.id, "Vanilla")
                        statusMessage.value = "Minecraft ${summary.id} başarıyla indirildi ve kuruldu."
                    }
                    is VersionDownloadProgress.Error -> {
                        statusMessage.value = progress.message
                    }
                    else -> Unit
                }
            }
        }
    }

    fun deleteVersion(versionId: String) {
        viewModelScope.launch {
            versionDownloader.deleteVersion(versionId)
            refreshInstalledFlags()
            statusMessage.value = "Minecraft $versionId kaldırıldı."
        }
    }

    fun selectAsActiveVersion(versionId: String) {
        viewModelScope.launch {
            accountRepository.updateLastPlayedVersion(versionId, "Vanilla")
            statusMessage.value = "Varsayılan sürüm $versionId olarak ayarlandı."
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    private fun refreshInstalledFlags() {
        allVersions.value = allVersions.value.map { item ->
            item.copy(isInstalled = versionDownloader.isVersionInstalled(item.id))
        }
    }

    companion object {
        const val VERSIONS_PAGE_SIZE = 100

        fun <T> paginateSlice(items: List<T>, page: Int, pageSize: Int = VERSIONS_PAGE_SIZE): List<T> {
            if (items.isEmpty()) return emptyList()
            val safeSize = pageSize.coerceAtLeast(1)
            val totalPages = ((items.size + safeSize - 1) / safeSize).coerceAtLeast(1)
            val safePage = page.coerceIn(1, totalPages)
            val fromIdx = (safePage - 1) * safeSize
            val toIdx = (fromIdx + safeSize).coerceAtMost(items.size)
            return items.subList(fromIdx, toIdx)
        }
    }
}
