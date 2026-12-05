package com.riven.amethyst.value.launcherprofiles

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.riven.amethyst.FileUtils
import com.riven.amethyst.RivenApplication
import kotlinx.serialization.Serializable
import java.io.File

object LauncherProfiles {
    private const val PROFILES_FILE = "launcher_profiles.json"
    private val GSON = GsonBuilder().setPrettyPrinting().create()
    
    @Suppress("UNUSED_PARAMETER")
    var mainProfileJson: LauncherProfilesJson? = null

    @Serializable
    data class LauncherProfilesJson(
        val profiles: Map<String, MinecraftProfile> = emptyMap(),
        val selectedProfile: String? = null,
        val clientToken: String = java.util.UUID.randomUUID().toString()
    )

    fun load() {
        val file = File(FileUtils.getBaseDir(), PROFILES_FILE)
        if (file.exists()) {
            try {
                val content = file.readText()
                mainProfileJson = GSON.fromJson(content, LauncherProfilesJson::class.java)
            } catch (e: Exception) {
                mainProfileJson = LauncherProfilesJson()
            }
        } else {
            mainProfileJson = LauncherProfilesJson()
        }
    }

    fun write() {
        mainProfileJson?.let {
            val file = File(FileUtils.getBaseDir(), PROFILES_FILE)
            file.writeText(GSON.toJson(it))
        }
    }

    fun getCurrentProfile(): MinecraftProfile {
        val selected = mainProfileJson?.selectedProfile
        val profiles = mainProfileJson?.profiles
        return profiles?.getOrDefault(selected!!, MinecraftProfile()) ?: MinecraftProfile()
    }

    fun getAllProfiles(): List<MinecraftProfile> {
        return mainProfileJson?.profiles?.values?.toList() ?: emptyList()
    }

    fun createProfile(name: String, version: String, loader: String): MinecraftProfile {
        val profile = MinecraftProfile().apply {
            this.name = name
            lastVersionId = version
            loaderType = loader
        }
        mainProfileJson?.profiles?.put(profile.id, profile)
        write()
        return profile
    }

    fun deleteProfile(id: String) {
        mainProfileJson?.profiles?.remove(id)
        write()
    }
}

@Serializable
data class MinecraftProfile(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String = "New Profile",
    val lastVersionId: String = "1.21.11",
    val loaderType: String? = "fabric",
    val gameDir: String? = null,
    val javaArgs: String = "",
    val ram: Int = 2048,
    val icon: String? = null,
    val iconKey: String = "diamond",
    val customIconPath: String? = null,
    val useANGLE: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        fun createDefault(): MinecraftProfile = MinecraftProfile()
    }
}