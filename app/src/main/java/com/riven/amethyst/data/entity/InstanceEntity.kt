package com.riven.amethyst.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "instances")
@Serializable
data class InstanceEntity(
    @PrimaryKey
    val id: String, // 10-char hex ID

    val name: String,
    val mcVersion: String, // e.g., "1.21.11"
    val loader: String, // "vanilla", "fabric", "forge", "optifine"
    val loaderVersion: String? = null, // e.g., "0.15.11" for Fabric

    val ram: Int = 2048, // MB
    val color: Int = 0, // 0-7 for gradient colors
    val iconKey: String = "diamond", // built-in icon key
    val customIconPath: String? = null, // path to custom icon
    val iconRev: Int = 0,

    val javaArgs: String = "", // custom JVM arguments
    val gameDir: String? = null, // custom game directory (relative)
    val customResolution: String? = null, // e.g., "1920x1080"

    val lastPlayed: Long = 0, // timestamp
    val playTime: Long = 0, // total play time in seconds
    val createdAt: Long = System.currentTimeMillis(),

    // Mod counts
    val modCount: Int = 0,
    val resourcePackCount: Int = 0,
    val shaderCount: Int = 0,
    val worldCount: Int = 0,

    // Server list (JSON string)
    val serversJson: String = "[]",

    // Flags
    val isFavorite: Boolean = false,
    val autoUpdate: Boolean = true,
    val showInLauncher: Boolean = true
) {
    // Helper to get full game directory path
    fun getGameDirPath(baseDir: String): String {
        return if (gameDir != null && gameDir!!.isNotBlank()) {
            "$baseDir/${gameDir}"
        } else {
            "$baseDir/.minecraft_$id"
        }
    }

    // Create a copy with updated fields
    fun copyWith(
        name: String? = null,
        mcVersion: String? = null,
        loader: String? = null,
        loaderVersion: String? = null,
        ram: Int? = null,
        color: Int? = null,
        iconKey: String? = null,
        customIconPath: String? = null,
        iconRev: Int? = null,
        javaArgs: String? = null,
        gameDir: String? = null,
        customResolution: String? = null,
        lastPlayed: Long? = null,
        playTime: Long? = null,
        modCount: Int? = null,
        resourcePackCount: Int? = null,
        shaderCount: Int? = null,
        worldCount: Int? = null,
        serversJson: String? = null,
        isFavorite: Boolean? = null,
        autoUpdate: Boolean? = null,
        showInLauncher: Boolean? = null
    ): InstanceEntity {
        return copy(
            name = name ?? this.name,
            mcVersion = mcVersion ?? this.mcVersion,
            loader = loader ?? this.loader,
            loaderVersion = loaderVersion ?? this.loaderVersion,
            ram = ram ?? this.ram,
            color = color ?? this.color,
            iconKey = iconKey ?? this.iconKey,
            customIconPath = customIconPath ?? this.customIconPath,
            iconRev = iconRev ?? this.iconRev,
            javaArgs = javaArgs ?? this.javaArgs,
            gameDir = gameDir ?? this.gameDir,
            customResolution = customResolution ?? this.customResolution,
            lastPlayed = lastPlayed ?? this.lastPlayed,
            playTime = playTime ?? this.playTime,
            modCount = modCount ?? this.modCount,
            resourcePackCount = resourcePackCount ?? this.resourcePackCount,
            shaderCount = shaderCount ?? this.shaderCount,
            worldCount = worldCount ?? this.worldCount,
            serversJson = serversJson ?? this.serversJson,
            isFavorite = isFavorite ?? this.isFavorite,
            autoUpdate = autoUpdate ?? this.autoUpdate,
            showInLauncher = showInLauncher ?? this.showInLauncher
        )
    }
}