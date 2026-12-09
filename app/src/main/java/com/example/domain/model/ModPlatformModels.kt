package com.example.domain.model

enum class ModPlatformSource(val label: String) {
    MODRINTH("Modrinth"),
    CURSEFORGE("CurseForge"),
    LOCAL("Yerel")
}

enum class ModLoaderType(
    val id: String,
    val displayName: String,
    val curseForgeTypeId: Int
) {
    FABRIC("fabric", "Fabric", 4),
    FORGE("forge", "Forge", 1),
    NEOFORGE("neoforge", "NeoForge", 6),
    QUILT("quilt", "Quilt", 5),
    OPTIFINE("optifine", "OptiFine", 1);

    companion object {
        fun fromId(id: String): ModLoaderType =
            entries.firstOrNull { id.contains(it.id, ignoreCase = true) } ?: FABRIC
    }
}

enum class ModCategoryFilter(val label: String, val modrinthFacet: String?, val curseForgeCategoryId: Int?) {
    ALL("Tümü", null, null),
    OPTIMIZATION("Optimizasyon", "optimization", 421),
    TECHNOLOGY("Teknoloji", "technology", 412),
    ADVENTURE("Macera", "adventure", 422),
    MAGIC("Büyü", "magic", 419),
    LIBRARY("Kütüphane", "library", 421)
}

data class RemoteProjectSummary(
    val projectId: String,
    val slug: String,
    val title: String,
    val description: String,
    val author: String,
    val iconUrl: String?,
    val downloads: Long,
    val source: ModPlatformSource,
    val isModpack: Boolean,
    val categories: List<String>,
    val gameVersions: List<String>,
    val loaders: List<String>
)

data class RemoteProjectVersion(
    val versionId: String,
    val projectId: String,
    val name: String,
    val versionNumber: String,
    val source: ModPlatformSource,
    val gameVersions: List<String>,
    val loaders: List<String>,
    val primaryFileUrl: String,
    val primaryFileName: String,
    val primaryFileSha1: String,
    val primaryFileSize: Long,
    val requiredDependencyIds: List<Pair<String, String?>>, // (projectId, optional versionId)
    val incompatibleProjectIds: List<String>
)

data class InstalledModInfo(
    val id: String,
    val projectId: String,
    val source: ModPlatformSource,
    val name: String,
    val fileName: String,
    val versionNumber: String,
    val versionId: String,
    val mcVersion: String,
    val loader: ModLoaderType,
    val sha1: String,
    val filePath: String,
    val instanceId: String,
    val incompatibleProjectIds: List<String>,
    val installedAt: Long,
    val latestAvailableVersion: String?,
    val latestVersionId: String?,
    val hasUpdate: Boolean
)

data class ModConflictWarning(
    val modName: String,
    val conflictingWith: String,
    val reason: String
)

data class ModpackInstanceInfo(
    val id: String,
    val name: String,
    val source: ModPlatformSource,
    val projectId: String,
    val versionId: String,
    val mcVersion: String,
    val loader: ModLoaderType,
    val loaderVersion: String,
    val instanceDir: String,
    val modCount: Int,
    val iconUrl: String?,
    val installedAt: Long
)

sealed interface ModInstallProgress {
    data object Idle : ModInstallProgress
    data class Resolving(val title: String) : ModInstallProgress
    data class Downloading(
        val title: String,
        val completed: Int,
        val total: Int,
        val currentFile: String
    ) : ModInstallProgress
    data class Completed(val title: String, val message: String) : ModInstallProgress
    data class Error(val message: String) : ModInstallProgress
}

data class FabricLoaderVersionInfo(
    val version: String,
    val stable: Boolean
)

data class PagedProjectResult(
    val items: List<RemoteProjectSummary>,
    val page: Int,
    val pageSize: Int,
    val totalHits: Int
) {
    val totalPages: Int
        get() = if (totalHits <= 0) 1 else ((totalHits + pageSize - 1) / pageSize).coerceAtLeast(1)
}

