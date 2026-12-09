package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.ModLoaderType
import com.example.domain.model.ModPlatformSource
import com.example.domain.model.ModpackInstanceInfo

/**
 * Kurulan modpack instance klasörlerini takip eden Room tablosu.
 */
@Entity(tableName = "modpack_instances")
data class ModpackInstanceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val source: String,
    val projectId: String,
    val versionId: String,
    val mcVersion: String,
    val loader: String,
    val loaderVersion: String,
    val instanceDir: String,
    val modCount: Int,
    val iconUrl: String?,
    val installedAt: Long
) {
    fun toDomain(): ModpackInstanceInfo = ModpackInstanceInfo(
        id = id,
        name = name,
        source = runCatching { ModPlatformSource.valueOf(source) }.getOrDefault(ModPlatformSource.LOCAL),
        projectId = projectId,
        versionId = versionId,
        mcVersion = mcVersion,
        loader = ModLoaderType.fromId(loader),
        loaderVersion = loaderVersion,
        instanceDir = instanceDir,
        modCount = modCount,
        iconUrl = iconUrl,
        installedAt = installedAt
    )

    companion object {
        fun fromDomain(info: ModpackInstanceInfo): ModpackInstanceEntity = ModpackInstanceEntity(
            id = info.id,
            name = info.name,
            source = info.source.name,
            projectId = info.projectId,
            versionId = info.versionId,
            mcVersion = info.mcVersion,
            loader = info.loader.id,
            loaderVersion = info.loaderVersion,
            instanceDir = info.instanceDir,
            modCount = info.modCount,
            iconUrl = info.iconUrl,
            installedAt = info.installedAt
        )
    }
}
