package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.InstalledModInfo
import com.example.domain.model.ModLoaderType
import com.example.domain.model.ModPlatformSource

/**
 * İndirilen veya SAF üzerinden yerel olarak kurulan modların Room veritabanı kaydı.
 */
@Entity(tableName = "installed_mods")
data class InstalledModEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val source: String,
    val name: String,
    val fileName: String,
    val versionNumber: String,
    val versionId: String,
    val mcVersion: String,
    val loader: String,
    val sha1: String,
    val filePath: String,
    val instanceId: String,
    val incompatibleProjectIdsCsv: String,
    val installedAt: Long,
    val latestAvailableVersion: String? = null,
    val latestVersionId: String? = null,
    val hasUpdate: Boolean = false
) {
    fun toDomain(): InstalledModInfo = InstalledModInfo(
        id = id,
        projectId = projectId,
        source = runCatching { ModPlatformSource.valueOf(source) }.getOrDefault(ModPlatformSource.LOCAL),
        name = name,
        fileName = fileName,
        versionNumber = versionNumber,
        versionId = versionId,
        mcVersion = mcVersion,
        loader = ModLoaderType.fromId(loader),
        sha1 = sha1,
        filePath = filePath,
        instanceId = instanceId,
        incompatibleProjectIds = incompatibleProjectIdsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() },
        installedAt = installedAt,
        latestAvailableVersion = latestAvailableVersion,
        latestVersionId = latestVersionId,
        hasUpdate = hasUpdate
    )

    companion object {
        fun fromDomain(info: InstalledModInfo): InstalledModEntity = InstalledModEntity(
            id = info.id,
            projectId = info.projectId,
            source = info.source.name,
            name = info.name,
            fileName = info.fileName,
            versionNumber = info.versionNumber,
            versionId = info.versionId,
            mcVersion = info.mcVersion,
            loader = info.loader.id,
            sha1 = info.sha1,
            filePath = info.filePath,
            instanceId = info.instanceId,
            incompatibleProjectIdsCsv = info.incompatibleProjectIds.joinToString(","),
            installedAt = info.installedAt,
            latestAvailableVersion = info.latestAvailableVersion,
            latestVersionId = info.latestVersionId,
            hasUpdate = info.hasUpdate
        )
    }
}
