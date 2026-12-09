package com.example.data.minecraft

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Mojang piston-meta `version_manifest_v2.json` DTO'ları.
 */
@Serializable
data class VersionManifestV2Dto(
    val latest: LatestVersionsDto,
    val versions: List<VersionSummaryDto>
)

@Serializable
data class LatestVersionsDto(
    val release: String = "",
    val snapshot: String = ""
)

@Serializable
data class VersionSummaryDto(
    val id: String,
    val type: String,
    val url: String,
    val time: String = "",
    val releaseTime: String = "",
    val sha1: String = ""
)

/**
 * `versions/{id}/{id}.json` tam sürüm tanımı şeması.
 */
@Serializable
data class MojangVersionJson(
    val id: String,
    val inheritsFrom: String? = null,
    val type: String = "release",
    val mainClass: String = "net.minecraft.client.main.Main",
    val minecraftArguments: String? = null,
    val arguments: MojangArgumentsDto? = null,
    val assetIndex: MojangAssetIndexRefDto? = null,
    val assets: String? = null,
    val downloads: MojangVersionDownloadsDto? = null,
    val libraries: List<MojangLibraryDto> = emptyList(),
    val javaVersion: MojangJavaVersionDto? = null
)

@Serializable
data class MojangArgumentsDto(
    val game: List<JsonElement> = emptyList(),
    val jvm: List<JsonElement> = emptyList()
)

@Serializable
data class MojangJavaVersionDto(
    val component: String = "",
    val majorVersion: Int = 21
)

@Serializable
data class MojangAssetIndexRefDto(
    val id: String,
    val sha1: String = "",
    val size: Long = 0L,
    val totalSize: Long = 0L,
    val url: String
)

@Serializable
data class MojangVersionDownloadsDto(
    val client: MojangDownloadArtifactDto? = null,
    val server: MojangDownloadArtifactDto? = null
)

@Serializable
data class MojangDownloadArtifactDto(
    val path: String? = null,
    val sha1: String = "",
    val size: Long = 0L,
    val url: String
)

@Serializable
data class MojangLibraryDto(
    val name: String,
    val downloads: MojangLibraryDownloadsDto? = null,
    val url: String? = null,
    val natives: Map<String, String>? = null,
    val rules: List<MojangRuleDto> = emptyList()
)

@Serializable
data class MojangLibraryDownloadsDto(
    val artifact: MojangDownloadArtifactDto? = null,
    val classifiers: Map<String, MojangDownloadArtifactDto> = emptyMap()
)

@Serializable
data class MojangRuleDto(
    val action: String = "allow",
    val os: MojangOsRuleDto? = null,
    val features: Map<String, Boolean> = emptyMap()
)

@Serializable
data class MojangOsRuleDto(
    val name: String? = null,
    val arch: String? = null
)

/**
 * `assets/indexes/{id}.json` şeması.
 */
@Serializable
data class MojangAssetIndexJson(
    val objects: Map<String, MojangAssetObjectDto> = emptyMap()
)

@Serializable
data class MojangAssetObjectDto(
    val hash: String,
    val size: Long = 0L
)
