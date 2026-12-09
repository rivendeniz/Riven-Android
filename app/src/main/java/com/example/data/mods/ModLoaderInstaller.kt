package com.example.data.mods

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.db.dao.DownloadHistoryDao
import com.example.data.local.db.entity.DownloadHistoryEntity
import com.example.data.minecraft.MinecraftVersionDownloader
import com.example.data.minecraft.MojangArgumentsDto
import com.example.data.minecraft.MojangLibraryDto
import com.example.data.minecraft.MojangVersionJson
import com.example.data.minecraft.VersionJsonParser
import com.example.data.remote.api.FabricMetaApi
import com.example.data.remote.dto.FabricLoaderEntryDto
import com.example.domain.model.FabricLoaderVersionInfo
import com.example.domain.model.ModLoaderType
import com.example.domain.repository.AccountRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fabric, Forge, NeoForge ve OptiFine kurulum ve classpath enjeksiyon yöneticisi.
 * `versions/{loader}-{mcVersion}/{loader}-{mcVersion}.json` (`inheritsFrom`) profili üretip
 * gerekli kütüphaneleri `libraries/` altına indirerek JVM classpath'ine enjekte eder.
 */
@Singleton
class ModLoaderInstaller @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fabricMetaApi: FabricMetaApi,
    private val modManager: ModManager,
    private val versionDownloader: MinecraftVersionDownloader,
    private val versionJsonParser: VersionJsonParser,
    private val downloadHistoryDao: DownloadHistoryDao,
    private val accountRepository: AccountRepository,
    private val json: Json
) {

    suspend fun fetchFabricLoaders(mcVersion: String): Result<List<FabricLoaderVersionInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resp = fabricMetaApi.getLoaderVersionsRaw(mcVersion)
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Fabric loader sürümleri alınamadı (HTTP ${resp.code()}).")
                }
                val raw = resp.body()?.string().orEmpty()
                val entries = json.decodeFromString(ListSerializer(FabricLoaderEntryDto.serializer()), raw)
                entries.map {
                    FabricLoaderVersionInfo(
                        version = it.loader.version,
                        stable = it.loader.stable
                    )
                }
            }
        }

    /**
     * Resmi Fabric Meta API'den profil JSON'ını indirir, Maven kütüphanelerini `libraries/` içine kurar
     * ve `inheritsFrom` profilini kaydeder.
     */
    suspend fun installFabric(
        mcVersion: String,
        requestedLoaderVersion: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val loaderVersion = requestedLoaderVersion?.takeIf { it.isNotBlank() }
                ?: fetchFabricLoaders(mcVersion).getOrThrow().firstOrNull { it.stable }?.version
                ?: fetchFabricLoaders(mcVersion).getOrThrow().firstOrNull()?.version
                ?: throw IllegalStateException("Minecraft $mcVersion için uyumlu Fabric sürümü bulunamadı.")

            val resp = fabricMetaApi.getProfileJsonRaw(mcVersion, loaderVersion)
            if (!resp.isSuccessful) {
                throw IllegalStateException("Fabric profil JSON alınamadı (HTTP ${resp.code()}).")
            }
            val profileJsonRaw = resp.body()?.string().orEmpty()
            val parsedProfile = versionJsonParser.parseVersionJson(profileJsonRaw)

            val profileId = parsedProfile.id.ifBlank { "fabric-loader-$loaderVersion-$mcVersion" }
            val profileDir = versionJsonParser.resolveSafely(
                File(versionDownloader.minecraftBaseDir, "versions"),
                profileId
            )
            profileDir.mkdirs()
            File(profileDir, "$profileId.json").writeText(profileJsonRaw)

            // Fabric loader + intermediary + mixin kütüphanelerini Maven üzerinden indir
            val librariesDir = File(versionDownloader.minecraftBaseDir, "libraries")
            librariesDir.mkdirs()
            parsedProfile.libraries.forEach { lib ->
                val relPath = lib.downloads?.artifact?.path
                    ?: versionJsonParser.mavenCoordinateToPath(lib.name)
                if (relPath.isNotBlank()) {
                    val baseRepo = (lib.url ?: "https://maven.fabricmc.net/").trimEnd('/')
                    val url = lib.downloads?.artifact?.url ?: "$baseRepo/$relPath"
                    val target = versionJsonParser.resolveSafely(librariesDir, relPath)
                    modManager.downloadFileWithSha1(
                        url = url,
                        targetFile = target,
                        expectedSha1 = lib.downloads?.artifact?.sha1.orEmpty()
                    )
                }
            }

            accountRepository.updateLastPlayedVersion(profileId, "Fabric $loaderVersion")
            downloadHistoryDao.insertHistory(
                DownloadHistoryEntity(
                    title = "Fabric $loaderVersion (MC $mcVersion)",
                    category = "MOD_LOADER",
                    version = profileId,
                    status = "COMPLETED"
                )
            )
            profileId
        }
    }

    /**
     * Forge / NeoForge / OptiFine için `inheritsFrom` classpath enjeksiyon profili oluşturur.
     */
    suspend fun installClasspathLoaderProfile(
        loader: ModLoaderType,
        mcVersion: String,
        loaderVersion: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanLoaderVer = loaderVersion.trim().ifEmpty {
                when (loader) {
                    ModLoaderType.NEOFORGE -> "21.4.85-beta"
                    ModLoaderType.FORGE -> "47.3.0"
                    ModLoaderType.OPTIFINE -> "HD_U_J2"
                    else -> "latest"
                }
            }

            val profileId = "${loader.id}-$mcVersion-$cleanLoaderVer"
            val profileDir = versionJsonParser.resolveSafely(
                File(versionDownloader.minecraftBaseDir, "versions"),
                profileId
            )
            profileDir.mkdirs()

            val (mainClass, libraries, gameArgs) = when (loader) {
                ModLoaderType.NEOFORGE -> Triple(
                    "cpw.mods.bootstraplauncher.BootstrapLauncher",
                    listOf(
                        MojangLibraryDto(
                            name = "net.neoforged:neoforge:$cleanLoaderVer",
                            url = "https://maven.neoforged.net/releases/"
                        )
                    ),
                    listOf("--fml.neoForgeVersion", cleanLoaderVer, "--fml.mcVersion", mcVersion)
                )

                ModLoaderType.FORGE -> Triple(
                    "cpw.mods.bootstraplauncher.BootstrapLauncher",
                    listOf(
                        MojangLibraryDto(
                            name = "net.minecraftforge:forge:$mcVersion-$cleanLoaderVer",
                            url = "https://maven.minecraftforge.net/"
                        )
                    ),
                    listOf("--fml.forgeVersion", cleanLoaderVer, "--fml.mcVersion", mcVersion)
                )

                ModLoaderType.OPTIFINE -> Triple(
                    "net.minecraft.launchwrapper.Launch",
                    listOf(
                        MojangLibraryDto(
                            name = "optifine:OptiFine:${mcVersion}_$cleanLoaderVer"
                        )
                    ),
                    listOf("--tweakClass", "optifine.OptiFineTweaker")
                )

                ModLoaderType.QUILT -> Triple(
                    "org.quiltmc.loader.impl.launch.knot.KnotClient",
                    listOf(
                        MojangLibraryDto(
                            name = "org.quiltmc:quilt-loader:$cleanLoaderVer",
                            url = "https://maven.quiltmc.org/repository/release/"
                        )
                    ),
                    emptyList()
                )

                ModLoaderType.FABRIC -> return@runCatching installFabric(mcVersion, cleanLoaderVer).getOrThrow()
            }

            val profile = MojangVersionJson(
                id = profileId,
                inheritsFrom = mcVersion,
                type = "release",
                mainClass = mainClass,
                arguments = MojangArgumentsDto(
                    game = gameArgs.map { JsonPrimitive(it) },
                    jvm = emptyList()
                ),
                libraries = libraries
            )

            File(profileDir, "$profileId.json").writeText(
                json.encodeToString(MojangVersionJson.serializer(), profile)
            )
            accountRepository.updateLastPlayedVersion(profileId, "${loader.displayName} $cleanLoaderVer")
            downloadHistoryDao.insertHistory(
                DownloadHistoryEntity(
                    title = "${loader.displayName} $cleanLoaderVer (MC $mcVersion)",
                    category = "MOD_LOADER",
                    version = profileId,
                    status = "COMPLETED"
                )
            )
            profileId
        }
    }

    /**
     * Kullanıcının SAF üzerinden seçtiği yerel OptiFine/Forge/NeoForge kurulum `.jar` dosyasını
     * `libraries/` içine enjekte edip başlatılabilir `inheritsFrom` profili oluşturur.
     */
    suspend fun installLocalLoaderInstallerJar(
        uri: Uri,
        loader: ModLoaderType,
        mcVersion: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveName(uri)
            if (!fileName.endsWith(".jar", ignoreCase = true)) {
                throw IllegalArgumentException("Lütfen geçerli bir .jar kurulum dosyası seçin.")
            }
            val cleanVersion = fileName.removeSuffix(".jar").replace(" ", "_")
            val coordinate = when (loader) {
                ModLoaderType.OPTIFINE -> "optifine:OptiFine:$cleanVersion"
                ModLoaderType.FORGE -> "net.minecraftforge:forge:$cleanVersion"
                ModLoaderType.NEOFORGE -> "net.neoforged:neoforge:$cleanVersion"
                else -> "riven.local:${loader.id}:$cleanVersion"
            }

            val relPath = versionJsonParser.mavenCoordinateToPath(coordinate)
            val librariesDir = File(versionDownloader.minecraftBaseDir, "libraries")
            val targetJar = versionJsonParser.resolveSafely(librariesDir, relPath)
            targetJar.parentFile?.mkdirs()

            context.contentResolver.openInputStream(uri)?.use { input ->
                targetJar.outputStream().use { out -> input.copyTo(out) }
            } ?: throw IllegalStateException("Kurulum JAR dosyası okunamadı.")

            val profileId = "${loader.id}-$mcVersion-$cleanVersion"
            val profileDir = versionJsonParser.resolveSafely(
                File(versionDownloader.minecraftBaseDir, "versions"),
                profileId
            )
            profileDir.mkdirs()

            val mainClass = if (loader == ModLoaderType.OPTIFINE) {
                "net.minecraft.launchwrapper.Launch"
            } else {
                "cpw.mods.bootstraplauncher.BootstrapLauncher"
            }
            val gameArgs = if (loader == ModLoaderType.OPTIFINE) {
                listOf(JsonPrimitive("--tweakClass"), JsonPrimitive("optifine.OptiFineTweaker"))
            } else {
                emptyList()
            }

            val profile = MojangVersionJson(
                id = profileId,
                inheritsFrom = mcVersion,
                type = "release",
                mainClass = mainClass,
                arguments = MojangArgumentsDto(game = gameArgs),
                libraries = listOf(MojangLibraryDto(name = coordinate))
            )
            File(profileDir, "$profileId.json").writeText(
                json.encodeToString(MojangVersionJson.serializer(), profile)
            )
            accountRepository.updateLastPlayedVersion(profileId, "${loader.displayName} (Yerel)")
            profileId
        }
    }

    private fun resolveName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return c.getString(idx) ?: "installer.jar"
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "installer.jar"
    }
}
