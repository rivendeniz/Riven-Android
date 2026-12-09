package com.example.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// --- Modrinth API v2 DTOs ---

@Serializable
data class ModrinthSearchResponseDto(
    val hits: List<ModrinthSearchHitDto> = emptyList(),
    val offset: Int = 0,
    val limit: Int = 20,
    @SerialName("total_hits") val totalHits: Int = 0
)

@Serializable
data class ModrinthSearchHitDto(
    @SerialName("project_id") val projectId: String = "",
    @SerialName("project_type") val projectType: String = "mod",
    val slug: String = "",
    val title: String = "",
    val description: String = "",
    val author: String = "",
    @SerialName("icon_url") val iconUrl: String? = null,
    val downloads: Long = 0L,
    val categories: List<String> = emptyList(),
    @SerialName("display_categories") val displayCategories: List<String> = emptyList(),
    val versions: List<String> = emptyList()
)

@Serializable
data class ModrinthProjectDto(
    val id: String = "",
    val slug: String = "",
    val title: String = "",
    val description: String = "",
    @SerialName("project_type") val projectType: String = "mod",
    @SerialName("icon_url") val iconUrl: String? = null,
    val downloads: Long = 0L,
    val categories: List<String> = emptyList(),
    val loaders: List<String> = emptyList(),
    @SerialName("game_versions") val gameVersions: List<String> = emptyList()
)

@Serializable
data class ModrinthVersionDto(
    val id: String = "",
    @SerialName("project_id") val projectId: String = "",
    val name: String = "",
    @SerialName("version_number") val versionNumber: String = "",
    @SerialName("game_versions") val gameVersions: List<String> = emptyList(),
    val loaders: List<String> = emptyList(),
    val files: List<ModrinthVersionFileDto> = emptyList(),
    val dependencies: List<ModrinthDependencyDto> = emptyList()
)

@Serializable
data class ModrinthVersionFileDto(
    val url: String = "",
    val filename: String = "",
    val primary: Boolean = false,
    val size: Long = 0L,
    val hashes: Map<String, String> = emptyMap()
)

@Serializable
data class ModrinthDependencyDto(
    @SerialName("version_id") val versionId: String? = null,
    @SerialName("project_id") val projectId: String? = null,
    @SerialName("dependency_type") val dependencyType: String = "" // required, optional, incompatible, embedded
)

// --- .mrpack (modrinth.index.json) DTOs ---

@Serializable
data class MrpackIndexDto(
    val formatVersion: Int = 1,
    val game: String = "minecraft",
    val versionId: String = "",
    val name: String = "",
    val summary: String? = null,
    val files: List<MrpackFileEntryDto> = emptyList(),
    val dependencies: Map<String, String> = emptyMap()
)

@Serializable
data class MrpackFileEntryDto(
    val path: String = "",
    val hashes: Map<String, String> = emptyMap(),
    val downloads: List<String> = emptyList(),
    val fileSize: Long = 0L,
    val env: Map<String, String>? = null
)

// --- CurseForge v1 API & manifest.json DTOs ---

@Serializable
data class CurseForgeSearchResponseDto(
    val data: List<CurseForgeModDto> = emptyList(),
    val pagination: CurseForgePaginationDto? = null
)

@Serializable
data class CurseForgePaginationDto(
    val index: Int = 0,
    val pageSize: Int = 50,
    val resultCount: Int = 0,
    val totalCount: Int = 0
)

@Serializable
data class CurseForgeModResponseDto(
    val data: CurseForgeModDto? = null
)

@Serializable
data class CurseForgeModDto(
    val id: Long = 0L,
    val name: String = "",
    val slug: String = "",
    val summary: String = "",
    val downloadCount: Long = 0L,
    val logo: CurseForgeLogoDto? = null,
    val authors: List<CurseForgeAuthorDto> = emptyList(),
    val categories: List<CurseForgeCategoryDto> = emptyList(),
    val latestFilesIndexes: List<CurseForgeFileIndexDto> = emptyList()
)

@Serializable
data class CurseForgeLogoDto(
    val thumbnailUrl: String? = null,
    val url: String? = null
)

@Serializable
data class CurseForgeAuthorDto(
    val name: String = ""
)

@Serializable
data class CurseForgeCategoryDto(
    val id: Int = 0,
    val name: String = ""
)

@Serializable
data class CurseForgeFileIndexDto(
    val gameVersion: String = "",
    val fileId: Long = 0L,
    val filename: String = "",
    val modLoader: Int? = null
)

@Serializable
data class CurseForgeFilesResponseDto(
    val data: List<CurseForgeFileDto> = emptyList()
)

@Serializable
data class CurseForgeFileResponseDto(
    val data: CurseForgeFileDto? = null
)

@Serializable
data class CurseForgeFileDto(
    val id: Long = 0L,
    val modId: Long = 0L,
    val displayName: String = "",
    val fileName: String = "",
    val fileLength: Long = 0L,
    val downloadUrl: String? = null,
    val gameVersions: List<String> = emptyList(),
    val hashes: List<CurseForgeHashDto> = emptyList(),
    val dependencies: List<CurseForgeDependencyDto> = emptyList()
)

@Serializable
data class CurseForgeHashDto(
    val value: String = "",
    val algo: Int = 1 // 1 = SHA1, 2 = MD5
)

@Serializable
data class CurseForgeDependencyDto(
    val modId: Long = 0L,
    val relationType: Int = 0 // 2 = Optional, 3 = Required, 5 = Incompatible
)

@Serializable
data class CurseForgeDownloadUrlResponseDto(
    val data: String? = null
)

@Serializable
data class CurseForgeManifestDto(
    val name: String = "",
    val version: String = "",
    val author: String? = null,
    val overrides: String = "overrides",
    val minecraft: CurseForgeManifestMinecraftDto = CurseForgeManifestMinecraftDto(),
    val files: List<CurseForgeManifestFileDto> = emptyList()
)

@Serializable
data class CurseForgeManifestMinecraftDto(
    val version: String = "",
    val modLoaders: List<CurseForgeManifestLoaderDto> = emptyList()
)

@Serializable
data class CurseForgeManifestLoaderDto(
    val id: String = "",
    val primary: Boolean = false
)

@Serializable
data class CurseForgeManifestFileDto(
    val projectID: Long = 0L,
    val fileID: Long = 0L,
    val required: Boolean = true
)

// --- Fabric Meta API DTOs ---

@Serializable
data class FabricLoaderEntryDto(
    val loader: FabricLoaderMetaDto = FabricLoaderMetaDto()
)

@Serializable
data class FabricLoaderMetaDto(
    val version: String = "",
    val stable: Boolean = false
)
