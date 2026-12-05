package com.riven.amethyst.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "instances")
@Serializable
data class InstanceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val mcVersion: String,
    val loader: String,
    val loaderVersion: String? = null,
    val ram: Int = 2048,
    val color: Int = 0,
    val iconKey: String = "diamond",
    val customIconPath: String? = null,
    val iconRev: Int = 0,
    val javaArgs: String = "",
    val gameDir: String? = null,
    val customResolution: String? = null,
    val lastPlayed: Long = 0,
    val playTime: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val modCount: Int = 0,
    val resourcePackCount: Int = 0,
    val shaderCount: Int = 0,
    val worldCount: Int = 0,
    val serversJson: String = "[]",
    val isFavorite: Boolean = false,
    val autoUpdate: Boolean = true,
    val showInLauncher: Boolean = true
) {
    fun getGameDirPath(baseDir: String): String = if (gameDir != null && gameDir!!.isNotBlank()) "$baseDir/${gameDir}" else "$baseDir/.minecraft_$id"
}