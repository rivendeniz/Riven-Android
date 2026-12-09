package com.example.data.mods

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.db.dao.DownloadHistoryDao
import com.example.data.local.db.dao.InstalledModDao
import com.example.data.local.db.dao.ModpackInstanceDao
import com.example.data.local.db.entity.DownloadHistoryEntity
import com.example.data.local.db.entity.InstalledModEntity
import com.example.data.local.db.entity.ModpackInstanceEntity
import com.example.data.minecraft.MinecraftVersionDownloader
import com.example.data.minecraft.VersionJsonParser
import com.example.data.remote.api.CurseForgeApi
import com.example.data.remote.dto.CurseForgeDownloadUrlResponseDto
import com.example.data.remote.dto.CurseForgeFileResponseDto
import com.example.data.remote.dto.CurseForgeManifestDto
import com.example.data.remote.dto.MrpackIndexDto
import com.example.domain.model.ModInstallProgress
import com.example.domain.model.ModLoaderType
import com.example.domain.model.ModPlatformSource
import com.example.domain.model.ModpackInstanceInfo
import com.example.domain.model.RemoteProjectSummary
import com.example.domain.model.RemoteProjectVersion
import com.example.domain.repository.AccountRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipFile
import javax.inject.Inject
import javax.inject.Singleton

/**
 * `.mrpack` (Modrinth) ve CurseForge `.zip` modpack arşivlerini ayrıştıran,
 * izole instance klasörü oluşturan ve paket içindeki tüm modları paralel indiren yönetici.
 */
@Singleton
class ModpackManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val modManager: ModManager,
    private val modLoaderInstaller: ModLoaderInstaller,
    private val curseForgeApi: CurseForgeApi,
    private val versionDownloader: MinecraftVersionDownloader,
    private val versionJsonParser: VersionJsonParser,
    private val modpackInstanceDao: ModpackInstanceDao,
    private val installedModDao: InstalledModDao,
    private val downloadHistoryDao: DownloadHistoryDao,
    private val accountRepository: AccountRepository,
    private val json: Json
) {

    fun observeInstances(): Flow<List<ModpackInstanceInfo>> =
        modpackInstanceDao.observeAllInstances().map { list -> list.map { it.toDomain() } }

    /**
     * Seçilen Modrinth/CurseForge modpack sürümünü indirip izole instance klasörüne kurar.
     */
    fun installRemoteModpack(
        project: RemoteProjectSummary,
        version: RemoteProjectVersion
    ): Flow<ModInstallProgress> = flow {
        emit(ModInstallProgress.Resolving("${project.title} arşivi indiriliyor..."))
        val tempArchive = File(context.cacheDir, "modpack_${System.currentTimeMillis()}_${version.primaryFileName}")
        try {
            val downloadUrl = if (version.primaryFileUrl.isNotBlank()) {
                version.primaryFileUrl
            } else if (version.source == ModPlatformSource.CURSEFORGE) {
                val modId = version.projectId.toLongOrNull() ?: 0L
                val fileId = version.versionId.toLongOrNull() ?: 0L
                val resp = curseForgeApi.getModFileDownloadUrlRaw(modId, fileId)
                val dto = json.decodeFromString(
                    CurseForgeDownloadUrlResponseDto.serializer(),
                    resp.body()?.string().orEmpty()
                )
                dto.data ?: throw IllegalStateException("CurseForge modpack indirme bağlantısı alınamadı.")
            } else {
                throw IllegalStateException("Modpack indirme URL'i boş.")
            }

            modManager.downloadFileWithSha1(downloadUrl, tempArchive, version.primaryFileSha1)

            installArchiveFile(
                archiveFile = tempArchive,
                source = project.source,
                projectId = project.projectId,
                versionId = version.versionId,
                iconUrl = project.iconUrl,
                titleHint = project.title
            ).collect { emit(it) }
        } catch (e: Exception) {
            emit(ModInstallProgress.Error(e.localizedMessage ?: "Modpack kurulumu başarısız."))
        } finally {
            if (tempArchive.exists()) tempArchive.delete()
        }
    }.flowOn(Dispatchers.IO)

    /**
     * SAF üzerinden seçilen yerel `.mrpack` veya CurseForge `.zip` paketini kurar.
     */
    fun installLocalModpackArchive(uri: Uri): Flow<ModInstallProgress> = flow {
        emit(ModInstallProgress.Resolving("Modpack arşivi okunuyor..."))
        val fileName = resolveDisplayName(uri)
        val tempArchive = File(context.cacheDir, "local_modpack_${System.currentTimeMillis()}_$fileName")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempArchive.outputStream().use { out -> input.copyTo(out) }
            } ?: throw IllegalStateException("Modpack dosyası okunamadı.")

            val source = if (fileName.endsWith(".mrpack", ignoreCase = true)) {
                ModPlatformSource.MODRINTH
            } else {
                ModPlatformSource.LOCAL
            }

            installArchiveFile(
                archiveFile = tempArchive,
                source = source,
                projectId = "local_${fileName.substringBeforeLast('.')}",
                versionId = "local",
                iconUrl = null,
                titleHint = fileName.substringBeforeLast('.')
            ).collect { emit(it) }
        } catch (e: Exception) {
            emit(ModInstallProgress.Error(e.localizedMessage ?: "Yerel modpack kurulamadı."))
        } finally {
            if (tempArchive.exists()) tempArchive.delete()
        }
    }.flowOn(Dispatchers.IO)

    private fun installArchiveFile(
        archiveFile: File,
        source: ModPlatformSource,
        projectId: String,
        versionId: String,
        iconUrl: String?,
        titleHint: String
    ): Flow<ModInstallProgress> = flow {
        ZipFile(archiveFile).use { zip ->
            val mrpackEntry = zip.getEntry("modrinth.index.json")
            val cfManifestEntry = zip.getEntry("manifest.json")

            when {
                mrpackEntry != null -> {
                    val indexRaw = zip.getInputStream(mrpackEntry).bufferedReader().readText()
                    val index = json.decodeFromString(MrpackIndexDto.serializer(), indexRaw)
                    val packName = index.name.ifBlank { titleHint }
                    val mcVersion = index.dependencies["minecraft"] ?: "1.21.4"
                    val (loader, loaderVer) = detectLoaderFromMrpackDeps(index.dependencies)

                    val instanceId = sanitizeInstanceId("${packName}_${index.versionId}")
                    val instanceDir = versionJsonParser.resolveSafely(
                        File(versionDownloader.minecraftBaseDir, "instances"),
                        instanceId
                    )
                    instanceDir.mkdirs()

                    // Overrides ve client-overrides dosyalarını Path Traversal koruması ile çıkar
                    extractOverridesSafely(zip, instanceDir, listOf("overrides/", "client-overrides/"))

                    val downloadFiles = index.files.filter { file ->
                        val clientEnv = file.env?.get("client")
                        clientEnv == null || clientEnv != "unsupported"
                    }

                    val completed = AtomicInteger(0)
                    val total = downloadFiles.size
                    emit(
                        ModInstallProgress.Downloading(
                            title = packName,
                            completed = 0,
                            total = total,
                            currentFile = "Modlar indiriliyor..."
                        )
                    )

                    val semaphore = Semaphore(permits = 6)
                    var installedModsCount = 0
                    coroutineScope {
                        val jobs = downloadFiles.map { entry ->
                            async(Dispatchers.IO) {
                                semaphore.withPermit {
                                    val url = entry.downloads.firstOrNull()
                                        ?: throw IllegalStateException("Mod indirme bağlantısı eksik: ${entry.path}")
                                    val target = versionJsonParser.resolveSafely(instanceDir, entry.path)
                                    val expectedSha1 = entry.hashes["sha1"].orEmpty()
                                    modManager.downloadFileWithSha1(url, target, expectedSha1)

                                    if (entry.path.startsWith("mods/") && target.name.endsWith(".jar", true)) {
                                        installedModDao.upsertMod(
                                            InstalledModEntity(
                                                id = "mrpack_${instanceId}_${target.name}",
                                                projectId = target.nameWithoutExtension,
                                                source = ModPlatformSource.MODRINTH.name,
                                                name = target.nameWithoutExtension,
                                                fileName = target.name,
                                                versionNumber = index.versionId,
                                                versionId = index.versionId,
                                                mcVersion = mcVersion,
                                                loader = loader.id,
                                                sha1 = modManager.computeSha1(target),
                                                filePath = target.absolutePath,
                                                instanceId = instanceId,
                                                incompatibleProjectIdsCsv = "",
                                                installedAt = System.currentTimeMillis()
                                            )
                                        )
                                    }
                                    completed.incrementAndGet() to target.name
                                }
                            }
                        }

                        jobs.forEach { job ->
                            val (done, name) = job.await()
                            if (name.endsWith(".jar", true)) installedModsCount++
                            if (done % 5 == 0 || done == total) {
                                emit(ModInstallProgress.Downloading(packName, done, total, name))
                            }
                        }
                    }

                    // Uygun Mod Loader profilini kur/enjekte et
                    if (loader == ModLoaderType.FABRIC && loaderVer.isNotBlank()) {
                        modLoaderInstaller.installFabric(mcVersion, loaderVer)
                    } else if (loaderVer.isNotBlank()) {
                        modLoaderInstaller.installClasspathLoaderProfile(loader, mcVersion, loaderVer)
                    }

                    val instanceEntity = ModpackInstanceEntity(
                        id = instanceId,
                        name = packName,
                        source = source.name,
                        projectId = projectId,
                        versionId = index.versionId.ifBlank { versionId },
                        mcVersion = mcVersion,
                        loader = loader.id,
                        loaderVersion = loaderVer,
                        instanceDir = instanceDir.absolutePath,
                        modCount = installedModsCount,
                        iconUrl = iconUrl,
                        installedAt = System.currentTimeMillis()
                    )
                    modpackInstanceDao.upsertInstance(instanceEntity)
                    downloadHistoryDao.insertHistory(
                        DownloadHistoryEntity(
                            title = "$packName (Modpack)",
                            category = "MODPACK",
                            version = mcVersion,
                            status = "COMPLETED"
                        )
                    )
                    emit(
                        ModInstallProgress.Completed(
                            title = packName,
                            message = "$packName ($installedModsCount mod) izole instance olarak kuruldu."
                        )
                    )
                }

                cfManifestEntry != null -> {
                    if (!modManager.isCurseForgeKeyConfigured()) {
                        throw IllegalStateException(
                            "CurseForge manifest dosyalarını indirmek için Ayarlar ekranından CurseForge API anahtarınızı girin."
                        )
                    }
                    val manifestRaw = zip.getInputStream(cfManifestEntry).bufferedReader().readText()
                    val manifest = json.decodeFromString(CurseForgeManifestDto.serializer(), manifestRaw)
                    val packName = manifest.name.ifBlank { titleHint }
                    val mcVersion = manifest.minecraft.version.ifBlank { "1.20.1" }
                    val primaryLoaderRaw = manifest.minecraft.modLoaders.firstOrNull { it.primary }?.id
                        ?: manifest.minecraft.modLoaders.firstOrNull()?.id.orEmpty()
                    val (loader, loaderVer) = parseCurseForgeLoaderString(primaryLoaderRaw)

                    val instanceId = sanitizeInstanceId("${packName}_${manifest.version}")
                    val instanceDir = versionJsonParser.resolveSafely(
                        File(versionDownloader.minecraftBaseDir, "instances"),
                        instanceId
                    )
                    val modsDir = File(instanceDir, "mods").apply { mkdirs() }

                    val overridesPrefix = manifest.overrides.trimEnd('/') + "/"
                    extractOverridesSafely(zip, instanceDir, listOf(overridesPrefix))

                    val requiredFiles = manifest.files.filter { it.required }
                    val total = requiredFiles.size
                    val completed = AtomicInteger(0)
                    emit(
                        ModInstallProgress.Downloading(
                            title = packName,
                            completed = 0,
                            total = total,
                            currentFile = "CurseForge modları indiriliyor..."
                        )
                    )

                    val semaphore = Semaphore(permits = 5)
                    coroutineScope {
                        val jobs = requiredFiles.map { entry ->
                            async(Dispatchers.IO) {
                                semaphore.withPermit {
                                    val fileMetaResp = curseForgeApi.getModFileRaw(entry.projectID, entry.fileID)
                                    if (!fileMetaResp.isSuccessful) {
                                        throw IllegalStateException("CurseForge dosya meta alınamadı (${entry.projectID}/${entry.fileID}).")
                                    }
                                    val fileDto = json.decodeFromString(
                                        CurseForgeFileResponseDto.serializer(),
                                        fileMetaResp.body()?.string().orEmpty()
                                    ).data ?: throw IllegalStateException("Dosya meta boş (${entry.fileID}).")

                                    val url = fileDto.downloadUrl ?: run {
                                        val urlResp = curseForgeApi.getModFileDownloadUrlRaw(entry.projectID, entry.fileID)
                                        json.decodeFromString(
                                            CurseForgeDownloadUrlResponseDto.serializer(),
                                            urlResp.body()?.string().orEmpty()
                                        ).data
                                    } ?: throw IllegalStateException("${fileDto.fileName} için indirme URL'i alınamadı.")

                                    val target = versionJsonParser.resolveSafely(modsDir, fileDto.fileName)
                                    val expectedSha1 = fileDto.hashes.firstOrNull { it.algo == 1 }?.value.orEmpty()
                                    modManager.downloadFileWithSha1(url, target, expectedSha1)

                                    installedModDao.upsertMod(
                                        InstalledModEntity(
                                            id = "cf_${entry.projectID}_$instanceId",
                                            projectId = entry.projectID.toString(),
                                            source = ModPlatformSource.CURSEFORGE.name,
                                            name = fileDto.displayName.ifBlank { fileDto.fileName },
                                            fileName = target.name,
                                            versionNumber = manifest.version,
                                            versionId = entry.fileID.toString(),
                                            mcVersion = mcVersion,
                                            loader = loader.id,
                                            sha1 = modManager.computeSha1(target),
                                            filePath = target.absolutePath,
                                            instanceId = instanceId,
                                            incompatibleProjectIdsCsv = "",
                                            installedAt = System.currentTimeMillis()
                                        )
                                    )
                                    completed.incrementAndGet() to target.name
                                }
                            }
                        }
                        jobs.forEach { job ->
                            val (done, name) = job.await()
                            if (done % 5 == 0 || done == total) {
                                emit(ModInstallProgress.Downloading(packName, done, total, name))
                            }
                        }
                    }

                    if (loader == ModLoaderType.FABRIC && loaderVer.isNotBlank()) {
                        modLoaderInstaller.installFabric(mcVersion, loaderVer)
                    } else if (loaderVer.isNotBlank()) {
                        modLoaderInstaller.installClasspathLoaderProfile(loader, mcVersion, loaderVer)
                    }

                    val instanceEntity = ModpackInstanceEntity(
                        id = instanceId,
                        name = packName,
                        source = ModPlatformSource.CURSEFORGE.name,
                        projectId = projectId,
                        versionId = manifest.version.ifBlank { versionId },
                        mcVersion = mcVersion,
                        loader = loader.id,
                        loaderVersion = loaderVer,
                        instanceDir = instanceDir.absolutePath,
                        modCount = total,
                        iconUrl = iconUrl,
                        installedAt = System.currentTimeMillis()
                    )
                    modpackInstanceDao.upsertInstance(instanceEntity)
                    downloadHistoryDao.insertHistory(
                        DownloadHistoryEntity(
                            title = "$packName (CurseForge Modpack)",
                            category = "MODPACK",
                            version = mcVersion,
                            status = "COMPLETED"
                        )
                    )
                    emit(
                        ModInstallProgress.Completed(
                            title = packName,
                            message = "$packName ($total mod) CurseForge instance olarak kuruldu."
                        )
                    )
                }

                else -> throw IllegalArgumentException(
                    "Geçersiz modpack arşivi: modrinth.index.json (.mrpack) veya manifest.json (CurseForge) bulunamadı."
                )
            }
        }
    }

    suspend fun activateInstance(instance: ModpackInstanceInfo): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val profileVersion = findProfileVersionForInstance(instance)
            accountRepository.updateActiveInstance(instance.id, instance.instanceDir)
            accountRepository.updateLastPlayedVersion(
                version = profileVersion,
                loader = "${instance.loader.displayName} ${instance.loaderVersion}".trim()
            )
            profileVersion
        }
    }

    suspend fun deleteInstance(instance: ModpackInstanceInfo): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            File(instance.instanceDir).deleteRecursively()
            installedModDao.deleteModsByInstance(instance.id)
            modpackInstanceDao.deleteInstanceById(instance.id)
            accountRepository.updateActiveInstance("default", null)
            Unit
        }
    }

    private fun findProfileVersionForInstance(instance: ModpackInstanceInfo): String {
        val versionsRoot = File(versionDownloader.minecraftBaseDir, "versions")
        val candidate = "${instance.loader.id}-${instance.mcVersion}-${instance.loaderVersion}"
        val fabricCandidate = "fabric-loader-${instance.loaderVersion}-${instance.mcVersion}"
        return when {
            File(versionsRoot, "$fabricCandidate/$fabricCandidate.json").exists() -> fabricCandidate
            File(versionsRoot, "$candidate/$candidate.json").exists() -> candidate
            else -> instance.mcVersion
        }
    }

    private fun extractOverridesSafely(
        zip: ZipFile,
        instanceDir: File,
        prefixes: List<String>
    ) {
        val entries = zip.entries()
        while (entries.hasMoreElements()) {
            val entry = entries.nextElement()
            if (entry.isDirectory) continue
            val matchedPrefix = prefixes.firstOrNull { entry.name.startsWith(it) } ?: continue
            val relPath = entry.name.removePrefix(matchedPrefix).trimStart('/')
            if (relPath.isBlank()) continue
            val target = versionJsonParser.resolveSafely(instanceDir, relPath)
            target.parentFile?.mkdirs()
            zip.getInputStream(entry).use { input ->
                target.outputStream().use { out -> input.copyTo(out) }
            }
        }
    }

    private fun detectLoaderFromMrpackDeps(deps: Map<String, String>): Pair<ModLoaderType, String> =
        when {
            deps.containsKey("fabric-loader") -> ModLoaderType.FABRIC to deps["fabric-loader"].orEmpty()
            deps.containsKey("neoforge") -> ModLoaderType.NEOFORGE to deps["neoforge"].orEmpty()
            deps.containsKey("forge") -> ModLoaderType.FORGE to deps["forge"].orEmpty()
            deps.containsKey("quilt-loader") -> ModLoaderType.QUILT to deps["quilt-loader"].orEmpty()
            else -> ModLoaderType.FABRIC to ""
        }

    private fun parseCurseForgeLoaderString(raw: String): Pair<ModLoaderType, String> {
        val parts = raw.split("-", limit = 2)
        val loader = ModLoaderType.fromId(parts.firstOrNull().orEmpty())
        val ver = parts.getOrNull(1).orEmpty()
        return loader to ver
    }

    private fun sanitizeInstanceId(raw: String): String =
        raw.lowercase()
            .replace(Regex("[^a-z0-9_-]+"), "_")
            .trim('_')
            .take(48)
            .ifBlank { "instance_${System.currentTimeMillis()}" }

    private fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return c.getString(idx) ?: "modpack.mrpack"
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "modpack.mrpack"
    }
}
