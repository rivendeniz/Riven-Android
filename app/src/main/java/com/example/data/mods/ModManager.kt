package com.example.data.mods

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.BuildConfig
import com.example.data.local.db.dao.DownloadHistoryDao
import com.example.data.local.db.dao.InstalledModDao
import com.example.data.local.db.entity.DownloadHistoryEntity
import com.example.data.local.db.entity.InstalledModEntity
import com.example.data.local.security.SecureTokenStorage
import com.example.data.minecraft.MinecraftVersionDownloader
import com.example.data.minecraft.VersionJsonParser
import com.example.data.remote.api.CurseForgeApi
import com.example.data.remote.api.ModrinthApi
import com.example.data.remote.dto.CurseForgeDownloadUrlResponseDto
import com.example.data.remote.dto.CurseForgeFileDto
import com.example.data.remote.dto.CurseForgeFileResponseDto
import com.example.data.remote.dto.CurseForgeFilesResponseDto
import com.example.data.remote.dto.CurseForgeModResponseDto
import com.example.data.remote.dto.CurseForgeSearchResponseDto
import com.example.data.remote.dto.ModrinthProjectDto
import com.example.data.remote.dto.ModrinthSearchResponseDto
import com.example.data.remote.dto.ModrinthVersionDto
import com.example.domain.model.InstalledModInfo
import com.example.domain.model.ModCategoryFilter
import com.example.domain.model.ModConflictWarning
import com.example.domain.model.ModInstallProgress
import com.example.domain.model.ModLoaderType
import com.example.domain.model.ModPlatformSource
import com.example.domain.model.RemoteProjectSummary
import com.example.domain.model.RemoteProjectVersion
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.buffer
import okio.sink
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.ArrayDeque
import java.util.zip.ZipFile
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Modrinth & CurseForge mod arama, tek tıkla mods/ indirme, zorunlu bağımlılık çözümleyici,
 * güncelleme denetimi, çakışma tespiti ve SAF yerel .jar kurulum yöneticisi.
 */
@Singleton
class ModManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val modrinthApi: ModrinthApi,
    private val curseForgeApi: CurseForgeApi,
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val installedModDao: InstalledModDao,
    private val downloadHistoryDao: DownloadHistoryDao,
    private val versionDownloader: MinecraftVersionDownloader,
    private val versionJsonParser: VersionJsonParser,
    private val secureTokenStorage: SecureTokenStorage
) {

    fun isCurseForgeKeyConfigured(): Boolean {
        val userKey = secureTokenStorage.getCurseForgeApiKeySync()
        val buildKey = BuildConfig.CURSEFORGE_API_KEY.trim()
        return userKey.isNotEmpty() || (buildKey.isNotEmpty() && buildKey != "MY_CURSEFORGE_API_KEY")
    }

    fun resolveModsDirectory(instanceId: String, instanceDirOverride: String?): File {
        val base = if (!instanceDirOverride.isNullOrBlank()) {
            File(instanceDirOverride)
        } else if (instanceId == "default" || instanceId.isBlank()) {
            versionDownloader.minecraftBaseDir
        } else {
            versionJsonParser.resolveSafely(File(versionDownloader.minecraftBaseDir, "instances"), instanceId)
        }
        return File(base, "mods").apply { mkdirs() }
    }

    fun observeInstalledMods(instanceId: String): Flow<List<InstalledModInfo>> =
        installedModDao.observeModsForInstance(instanceId).map { entities ->
            entities.map { it.toDomain() }
        }

    /**
     * Modrinth veya CurseForge üzerinde sayfa başına ~100 öğe ile mod/modpack araması yapar.
     */
    suspend fun searchProjectsPaged(
        query: String,
        source: ModPlatformSource,
        isModpack: Boolean,
        mcVersion: String?,
        loader: ModLoaderType?,
        category: ModCategoryFilter,
        page: Int = 1,
        pageSize: Int = DEFAULT_PAGE_SIZE
    ): Result<com.example.domain.model.PagedProjectResult> = withContext(Dispatchers.IO) {
        runCatching {
            val safePage = page.coerceAtLeast(1)
            val safeSize = pageSize.coerceIn(1, 100)
            val offset = (safePage - 1) * safeSize

            when (source) {
                ModPlatformSource.MODRINTH, ModPlatformSource.LOCAL -> {
                    val facets = buildModrinthFacets(
                        projectType = if (isModpack) "modpack" else "mod",
                        mcVersion = mcVersion,
                        loader = if (isModpack) null else loader,
                        category = category
                    )
                    val response = modrinthApi.searchProjectsRaw(
                        query = query.trim(),
                        facets = facets,
                        index = if (query.isBlank()) "downloads" else "relevance",
                        limit = safeSize,
                        offset = offset
                    )
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Modrinth araması başarısız (HTTP ${response.code()}).")
                    }
                    val raw = response.body()?.string().orEmpty()
                    val dto = json.decodeFromString(ModrinthSearchResponseDto.serializer(), raw)
                    val items = dto.hits.map { hit ->
                        RemoteProjectSummary(
                            projectId = hit.projectId,
                            slug = hit.slug,
                            title = hit.title.ifBlank { hit.slug }.ifBlank { hit.projectId },
                            description = hit.description,
                            author = hit.author.ifBlank { "Modrinth" },
                            iconUrl = hit.iconUrl,
                            downloads = hit.downloads,
                            source = ModPlatformSource.MODRINTH,
                            isModpack = hit.projectType == "modpack",
                            categories = hit.displayCategories.ifEmpty { hit.categories },
                            gameVersions = hit.versions,
                            loaders = hit.categories.filter {
                                it in setOf("fabric", "forge", "neoforge", "quilt")
                            }
                        )
                    }
                    com.example.domain.model.PagedProjectResult(
                        items = items,
                        page = safePage,
                        pageSize = safeSize,
                        totalHits = dto.totalHits.coerceAtLeast(items.size)
                    )
                }

                ModPlatformSource.CURSEFORGE -> {
                    if (!isCurseForgeKeyConfigured()) {
                        throw IllegalStateException(
                            "CurseForge API anahtarı ayarlanmamış. Ayarlar ekranından CurseForge API anahtarınızı girin veya Modrinth kaynağını kullanın."
                        )
                    }
                    // CurseForge v1 tek istekte en fazla 50 sonuç döndürür; ~100 öğe için 2x50 birleştirilir
                    val firstBatchSize = safeSize.coerceAtMost(50)
                    val response1 = curseForgeApi.searchModsRaw(
                        classId = if (isModpack) 4471 else 6,
                        searchFilter = query.trim().takeIf { it.isNotEmpty() },
                        gameVersion = mcVersion?.takeIf { it.isNotBlank() },
                        modLoaderType = if (isModpack) null else loader?.curseForgeTypeId,
                        categoryId = category.curseForgeCategoryId,
                        index = offset,
                        pageSize = firstBatchSize
                    )
                    if (!response1.isSuccessful) {
                        throw IllegalStateException("CurseForge araması başarısız (HTTP ${response1.code()}).")
                    }
                    val raw1 = response1.body()?.string().orEmpty()
                    val dto1 = json.decodeFromString(CurseForgeSearchResponseDto.serializer(), raw1)
                    val totalCount = (dto1.pagination?.totalCount ?: dto1.data.size).coerceAtMost(10_000)

                    val combinedMods = dto1.data.toMutableList()
                    if (safeSize > 50 && offset + firstBatchSize < totalCount && dto1.data.size >= firstBatchSize) {
                        val remaining = (safeSize - firstBatchSize).coerceAtMost(50)
                        val response2 = runCatching {
                            curseForgeApi.searchModsRaw(
                                classId = if (isModpack) 4471 else 6,
                                searchFilter = query.trim().takeIf { it.isNotEmpty() },
                                gameVersion = mcVersion?.takeIf { it.isNotBlank() },
                                modLoaderType = if (isModpack) null else loader?.curseForgeTypeId,
                                categoryId = category.curseForgeCategoryId,
                                index = offset + firstBatchSize,
                                pageSize = remaining
                            )
                        }.getOrNull()
                        if (response2 != null && response2.isSuccessful) {
                            val raw2 = response2.body()?.string().orEmpty()
                            val dto2 = json.decodeFromString(CurseForgeSearchResponseDto.serializer(), raw2)
                            combinedMods.addAll(dto2.data)
                        }
                    }

                    val items = combinedMods.distinctBy { it.id }.map { mod ->
                        RemoteProjectSummary(
                            projectId = mod.id.toString(),
                            slug = mod.slug,
                            title = mod.name.ifBlank { mod.slug }.ifBlank { "Proje #${mod.id}" },
                            description = mod.summary,
                            author = mod.authors.firstOrNull()?.name ?: "CurseForge",
                            iconUrl = mod.logo?.thumbnailUrl ?: mod.logo?.url,
                            downloads = mod.downloadCount,
                            source = ModPlatformSource.CURSEFORGE,
                            isModpack = isModpack,
                            categories = mod.categories.map { it.name },
                            gameVersions = mod.latestFilesIndexes.map { it.gameVersion }.distinct(),
                            loaders = emptyList()
                        )
                    }
                    com.example.domain.model.PagedProjectResult(
                        items = items,
                        page = safePage,
                        pageSize = safeSize,
                        totalHits = totalCount
                    )
                }
            }
        }
    }

    suspend fun searchProjects(
        query: String,
        source: ModPlatformSource,
        isModpack: Boolean,
        mcVersion: String?,
        loader: ModLoaderType?,
        category: ModCategoryFilter
    ): Result<List<RemoteProjectSummary>> = searchProjectsPaged(
        query = query,
        source = source,
        isModpack = isModpack,
        mcVersion = mcVersion,
        loader = loader,
        category = category,
        page = 1,
        pageSize = DEFAULT_PAGE_SIZE
    ).map { it.items }

    /**
     * Bir proje için uyumlu sürümleri ve zorunlu bağımlılık listesini çeker.
     */
    suspend fun fetchProjectVersions(
        projectId: String,
        source: ModPlatformSource,
        mcVersion: String?,
        loader: ModLoaderType?
    ): Result<List<RemoteProjectVersion>> = withContext(Dispatchers.IO) {
        runCatching {
            when (source) {
                ModPlatformSource.MODRINTH, ModPlatformSource.LOCAL -> {
                    val loadersParam = loader?.takeIf { it != ModLoaderType.OPTIFINE }
                        ?.let { """["${it.id}"]""" }
                    val versionsParam = mcVersion?.takeIf { it.isNotBlank() }
                        ?.let { """["$it"]""" }
                    val resp = modrinthApi.getProjectVersionsRaw(
                        idOrSlug = projectId,
                        loadersJson = loadersParam,
                        gameVersionsJson = versionsParam
                    )
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Modrinth sürümleri alınamadı (HTTP ${resp.code()}).")
                    }
                    val raw = resp.body()?.string().orEmpty()
                    val list = json.decodeFromString(ListSerializer(ModrinthVersionDto.serializer()), raw)
                    list.mapNotNull { it.toRemoteVersion() }
                }

                ModPlatformSource.CURSEFORGE -> {
                    if (!isCurseForgeKeyConfigured()) {
                        throw IllegalStateException("CurseForge API anahtarı yapılandırılmamış.")
                    }
                    val modId = projectId.toLongOrNull()
                        ?: throw IllegalArgumentException("Geçersiz CurseForge mod ID: $projectId")
                    val resp = curseForgeApi.getModFilesRaw(
                        modId = modId,
                        gameVersion = mcVersion?.takeIf { it.isNotBlank() },
                        modLoaderType = loader?.curseForgeTypeId
                    )
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("CurseForge dosyaları alınamadı (HTTP ${resp.code()}).")
                    }
                    val raw = resp.body()?.string().orEmpty()
                    val dto = json.decodeFromString(CurseForgeFilesResponseDto.serializer(), raw)
                    dto.data.map { fileDto -> fileDto.toRemoteVersion(modId) }
                }
            }
        }
    }

    /**
     * Seçilen modu indirir ve zorunlu tüm bağımlılıklarını (BFS) özyinelemeli olarak `mods/` altına kurar.
     */
    fun installModWithDependencies(
        project: RemoteProjectSummary,
        mcVersion: String,
        loader: ModLoaderType,
        instanceId: String,
        instanceDirOverride: String?
    ): Flow<ModInstallProgress> = flow {
        emit(ModInstallProgress.Resolving("${project.title} ve bağımlılıkları çözümleniyor..."))
        try {
            val modsDir = resolveModsDirectory(instanceId, instanceDirOverride)
            val queue = ArrayDeque<DependencyQueueItem>()
            val visitedProjects = HashSet<String>()
            val resolvedTasks = mutableListOf<ResolvedModDownload>()

            queue.add(
                DependencyQueueItem(
                    projectId = project.projectId,
                    title = project.title,
                    preferredVersionId = null,
                    source = project.source
                )
            )

            while (queue.isNotEmpty()) {
                val current = queue.removeFirst()
                if (!visitedProjects.add("${current.source.name}:${current.projectId}")) continue

                // Zaten aynı instance içinde kuruluysa bağımlılık indirmeyi atla
                val alreadyInstalled = installedModDao.findByProjectInInstance(current.projectId, instanceId)
                if (alreadyInstalled != null && File(alreadyInstalled.filePath).exists() && current.projectId != project.projectId) {
                    continue
                }

                val targetVersion = resolveSpecificOrLatestVersion(
                    item = current,
                    mcVersion = mcVersion,
                    loader = loader
                ) ?: throw IllegalStateException(
                    "${current.title} için Minecraft $mcVersion (${loader.displayName}) uyumlu sürüm bulunamadı."
                )

                resolvedTasks.add(
                    ResolvedModDownload(
                        title = current.title,
                        version = targetVersion
                    )
                )

                // Zorunlu bağımlılıkları kuyruğa ekle
                for ((depProjectId, depVersionId) in targetVersion.requiredDependencyIds) {
                    if (!visitedProjects.contains("${current.source.name}:$depProjectId")) {
                        val depTitle = fetchProjectTitle(depProjectId, current.source)
                        queue.add(
                            DependencyQueueItem(
                                projectId = depProjectId,
                                title = depTitle,
                                preferredVersionId = depVersionId,
                                source = current.source
                            )
                        )
                    }
                }
            }

            val total = resolvedTasks.size
            resolvedTasks.forEachIndexed { index, task ->
                emit(
                    ModInstallProgress.Downloading(
                        title = project.title,
                        completed = index,
                        total = total,
                        currentFile = task.version.primaryFileName
                    )
                )

                val downloadUrl = resolveDownloadUrl(task.version)
                val targetFile = versionJsonParser.resolveSafely(modsDir, task.version.primaryFileName)
                downloadFileWithSha1(
                    url = downloadUrl,
                    targetFile = targetFile,
                    expectedSha1 = task.version.primaryFileSha1
                )

                val computedSha1 = computeSha1(targetFile)
                val entity = InstalledModEntity(
                    id = "${task.version.source.name.lowercase()}_${task.version.projectId}_$instanceId",
                    projectId = task.version.projectId,
                    source = task.version.source.name,
                    name = task.title,
                    fileName = targetFile.name,
                    versionNumber = task.version.versionNumber,
                    versionId = task.version.versionId,
                    mcVersion = mcVersion,
                    loader = loader.id,
                    sha1 = computedSha1,
                    filePath = targetFile.absolutePath,
                    instanceId = instanceId,
                    incompatibleProjectIdsCsv = task.version.incompatibleProjectIds.joinToString(","),
                    installedAt = System.currentTimeMillis(),
                    latestAvailableVersion = task.version.versionNumber,
                    latestVersionId = task.version.versionId,
                    hasUpdate = false
                )
                installedModDao.upsertMod(entity)
            }

            val depCount = (resolvedTasks.size - 1).coerceAtLeast(0)
            downloadHistoryDao.insertHistory(
                DownloadHistoryEntity(
                    title = "${project.title} (+$depCount bağımlılık)",
                    category = "MOD",
                    version = mcVersion,
                    status = "COMPLETED"
                )
            )

            emit(
                ModInstallProgress.Completed(
                    title = project.title,
                    message = if (depCount > 0) {
                        "${project.title} ve $depCount zorunlu bağımlılık kuruldu."
                    } else {
                        "${project.title} mods/ klasörüne kuruldu."
                    }
                )
            )
        } catch (e: Exception) {
            emit(ModInstallProgress.Error(e.localizedMessage ?: "Mod indirilirken hata oluştu."))
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Kurulu modlar için Modrinth / CurseForge üzerinden güncelleme kontrolü yapar.
     */
    suspend fun checkForUpdates(
        instanceId: String,
        mcVersion: String,
        loader: ModLoaderType
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var updatesFound = 0
            val installed = installedModDao.getModsForInstance(instanceId)
            for (entity in installed) {
                val source = runCatching { ModPlatformSource.valueOf(entity.source) }
                    .getOrDefault(ModPlatformSource.LOCAL)
                if (source == ModPlatformSource.LOCAL) continue
                if (source == ModPlatformSource.CURSEFORGE && !isCurseForgeKeyConfigured()) continue

                val versions = fetchProjectVersions(
                    projectId = entity.projectId,
                    source = source,
                    mcVersion = mcVersion,
                    loader = loader
                ).getOrNull().orEmpty()

                val latest = versions.firstOrNull() ?: continue
                val hasUpdate = latest.versionId != entity.versionId &&
                    latest.versionNumber != entity.versionNumber
                if (hasUpdate) updatesFound++

                installedModDao.upsertMod(
                    entity.copy(
                        latestAvailableVersion = latest.versionNumber,
                        latestVersionId = latest.versionId,
                        hasUpdate = hasUpdate
                    )
                )
            }
            updatesFound
        }
    }

    /**
     * Kurulu bir mod için tespit edilen en güncel sürümü indirip eskisini değiştirir.
     */
    suspend fun updateInstalledMod(
        mod: InstalledModInfo,
        instanceDirOverride: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val versions = fetchProjectVersions(
                projectId = mod.projectId,
                source = mod.source,
                mcVersion = mod.mcVersion,
                loader = mod.loader
            ).getOrThrow()
            val target = versions.firstOrNull()
                ?: throw IllegalStateException("${mod.name} için yeni sürüm bulunamadı.")

            val modsDir = resolveModsDirectory(mod.instanceId, instanceDirOverride)
            val newFile = versionJsonParser.resolveSafely(modsDir, target.primaryFileName)
            val url = resolveDownloadUrl(target)
            downloadFileWithSha1(url, newFile, target.primaryFileSha1)

            val oldFile = File(mod.filePath)
            if (oldFile.exists() && oldFile.absolutePath != newFile.absolutePath) {
                oldFile.delete()
            }

            installedModDao.upsertMod(
                InstalledModEntity(
                    id = mod.id,
                    projectId = mod.projectId,
                    source = mod.source.name,
                    name = mod.name,
                    fileName = newFile.name,
                    versionNumber = target.versionNumber,
                    versionId = target.versionId,
                    mcVersion = mod.mcVersion,
                    loader = mod.loader.id,
                    sha1 = computeSha1(newFile),
                    filePath = newFile.absolutePath,
                    instanceId = mod.instanceId,
                    incompatibleProjectIdsCsv = target.incompatibleProjectIds.joinToString(","),
                    installedAt = System.currentTimeMillis(),
                    latestAvailableVersion = target.versionNumber,
                    latestVersionId = target.versionId,
                    hasUpdate = false
                )
            )
            "${mod.name} ${target.versionNumber} sürümüne güncellendi."
        }
    }

    suspend fun deleteInstalledMod(mod: InstalledModInfo): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(mod.filePath)
            if (file.exists()) file.delete()
            installedModDao.deleteModById(mod.id)
        }
    }

    /**
     * SAF dosya seçici ile seçilen yerel `.jar` mod dosyasını güvenlik/bütünlük denetiminden
     * geçirip `mods/` klasörüne kurar.
     */
    suspend fun importLocalJar(
        uri: Uri,
        mcVersion: String,
        defaultLoader: ModLoaderType,
        instanceId: String,
        instanceDirOverride: String?
    ): Result<InstalledModInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDocumentDisplayName(uri)
            if (!displayName.endsWith(".jar", ignoreCase = true)) {
                throw IllegalArgumentException("Yalnızca .jar uzantılı mod dosyaları kurulabilir.")
            }

            val modsDir = resolveModsDirectory(instanceId, instanceDirOverride)
            val safeFileName = File(displayName).name
            val targetFile = versionJsonParser.resolveSafely(modsDir, safeFileName)
            val tempFile = File(modsDir, "$safeFileName.tmp")

            context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.sink().buffer().use { sink ->
                    val buffer = ByteArray(16 * 1024)
                    var read = input.read(buffer)
                    while (read != -1) {
                        sink.write(buffer, 0, read)
                        read = input.read(buffer)
                    }
                    sink.flush()
                }
            } ?: throw IllegalStateException("Seçilen .jar dosyası okunamadı.")

            // ZIP/JAR sihirli bayt doğrulaması (PK\x03\x04)
            if (!isValidZipArchive(tempFile)) {
                tempFile.delete()
                throw IllegalArgumentException("Seçilen dosya geçerli bir Java JAR arşivi değil.")
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            val metadata = inspectLocalJarMetadata(targetFile, defaultLoader)
            val sha1 = computeSha1(targetFile)
            val modId = "local_${sha1.take(12)}_$instanceId"

            val entity = InstalledModEntity(
                id = modId,
                projectId = metadata.modId,
                source = ModPlatformSource.LOCAL.name,
                name = metadata.name,
                fileName = targetFile.name,
                versionNumber = metadata.version,
                versionId = sha1.take(8),
                mcVersion = mcVersion,
                loader = metadata.loader.id,
                sha1 = sha1,
                filePath = targetFile.absolutePath,
                instanceId = instanceId,
                incompatibleProjectIdsCsv = "",
                installedAt = System.currentTimeMillis(),
                latestAvailableVersion = null,
                latestVersionId = null,
                hasUpdate = false
            )
            installedModDao.upsertMod(entity)
            entity.toDomain()
        }
    }

    /**
     * Çakışma tespiti: uyumsuz proje ID'leri, çift kurulum ve loader uyumsuzluklarını bulur.
     */
    fun detectConflicts(
        mods: List<InstalledModInfo>,
        activeLoader: ModLoaderType
    ): List<ModConflictWarning> {
        val warnings = mutableListOf<ModConflictWarning>()
        val byProjectId = mods.groupBy { it.projectId.lowercase() }

        // 1. Çift proje / mükerrer mod uyarısı
        byProjectId.forEach { (projId, list) ->
            if (projId.isNotBlank() && list.size > 1) {
                warnings.add(
                    ModConflictWarning(
                        modName = list.first().name,
                        conflictingWith = list.last().fileName,
                        reason = "Aynı moddan birden fazla sürüm kurulu (${list.size} kopya)."
                    )
                )
            }
        }

        // 2. Açıkça uyumsuz (incompatible) olarak işaretlenen modlar
        mods.forEach { mod ->
            mod.incompatibleProjectIds.forEach { incompatibleId ->
                val conflictTarget = mods.firstOrNull {
                    it.id != mod.id && it.projectId.equals(incompatibleId, ignoreCase = true)
                }
                if (conflictTarget != null) {
                    warnings.add(
                        ModConflictWarning(
                            modName = mod.name,
                            conflictingWith = conflictTarget.name,
                            reason = "Uyumsuz mod bağımlılığı bildirildi."
                        )
                    )
                }
            }

            // 3. Loader uyumsuzluğu (OptiFine hariç)
            if (mod.loader != activeLoader &&
                !(activeLoader == ModLoaderType.QUILT && mod.loader == ModLoaderType.FABRIC)
            ) {
                warnings.add(
                    ModConflictWarning(
                        modName = mod.name,
                        conflictingWith = activeLoader.displayName,
                        reason = "${mod.loader.displayName} modu aktif ${activeLoader.displayName} profiliyle uyumsuz olabilir."
                    )
                )
            }
        }

        return warnings.distinctBy { "${it.modName}|${it.conflictingWith}|${it.reason}" }
    }

    private suspend fun resolveSpecificOrLatestVersion(
        item: DependencyQueueItem,
        mcVersion: String,
        loader: ModLoaderType
    ): RemoteProjectVersion? {
        if (item.source == ModPlatformSource.MODRINTH && !item.preferredVersionId.isNullOrBlank()) {
            val resp = modrinthApi.getVersionRaw(item.preferredVersionId)
            if (resp.isSuccessful) {
                val raw = resp.body()?.string().orEmpty()
                val dto = json.decodeFromString(ModrinthVersionDto.serializer(), raw)
                dto.toRemoteVersion()?.let { return it }
            }
        }
        val versions = fetchProjectVersions(
            projectId = item.projectId,
            source = item.source,
            mcVersion = mcVersion,
            loader = loader
        ).getOrNull().orEmpty()
        return versions.firstOrNull()
    }

    private suspend fun fetchProjectTitle(projectId: String, source: ModPlatformSource): String {
        return when (source) {
            ModPlatformSource.MODRINTH, ModPlatformSource.LOCAL -> {
                val resp = runCatching { modrinthApi.getProjectRaw(projectId) }.getOrNull()
                if (resp != null && resp.isSuccessful) {
                    val raw = resp.body()?.string().orEmpty()
                    runCatching {
                        json.decodeFromString(ModrinthProjectDto.serializer(), raw).title
                    }.getOrNull()?.takeIf { it.isNotBlank() } ?: projectId
                } else {
                    projectId
                }
            }
            ModPlatformSource.CURSEFORGE -> {
                val modId = projectId.toLongOrNull() ?: return projectId
                val resp = runCatching { curseForgeApi.getModRaw(modId) }.getOrNull()
                if (resp != null && resp.isSuccessful) {
                    val raw = resp.body()?.string().orEmpty()
                    runCatching {
                        json.decodeFromString(CurseForgeModResponseDto.serializer(), raw).data?.name
                    }.getOrNull()?.takeIf { it.isNotBlank() } ?: projectId
                } else {
                    projectId
                }
            }
        }
    }

    private suspend fun resolveDownloadUrl(version: RemoteProjectVersion): String {
        if (version.primaryFileUrl.isNotBlank()) return version.primaryFileUrl
        if (version.source == ModPlatformSource.CURSEFORGE) {
            val modId = version.projectId.toLongOrNull() ?: 0L
            val fileId = version.versionId.toLongOrNull() ?: 0L
            val resp = curseForgeApi.getModFileDownloadUrlRaw(modId, fileId)
            if (resp.isSuccessful) {
                val raw = resp.body()?.string().orEmpty()
                val dto = json.decodeFromString(CurseForgeDownloadUrlResponseDto.serializer(), raw)
                if (!dto.data.isNullOrBlank()) return dto.data
            }
        }
        throw IllegalStateException("${version.primaryFileName} için indirme bağlantısı bulunamadı (dağıtıcı izin vermiyor olabilir).")
    }

    suspend fun downloadFileWithSha1(
        url: String,
        targetFile: File,
        expectedSha1: String
    ) {
        if (targetFile.exists() && targetFile.length() > 0L) {
            if (expectedSha1.isBlank() || computeSha1(targetFile).equals(expectedSha1, ignoreCase = true)) {
                return
            }
        }
        targetFile.parentFile?.mkdirs()
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        try {
            val request = Request.Builder().url(url).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Dosya indirilemedi (HTTP ${response.code}): ${targetFile.name}")
                }
                val body = response.body ?: throw IllegalStateException("Boş dosya yanıtı: ${targetFile.name}")
                tempFile.sink().buffer().use { sink ->
                    sink.writeAll(body.source())
                    sink.flush()
                }
            }
            if (expectedSha1.isNotBlank()) {
                val actual = computeSha1(tempFile)
                if (!actual.equals(expectedSha1.trim(), ignoreCase = true)) {
                    throw IllegalStateException("SHA-1 doğrulaması başarısız: ${targetFile.name}")
                }
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            throw e
        }
    }

    private fun buildModrinthFacets(
        projectType: String,
        mcVersion: String?,
        loader: ModLoaderType?,
        category: ModCategoryFilter
    ): String {
        val clauses = mutableListOf("""["project_type:$projectType"]""")
        if (!mcVersion.isNullOrBlank()) {
            clauses.add("""["versions:$mcVersion"]""")
        }
        if (loader != null && loader != ModLoaderType.OPTIFINE) {
            clauses.add("""["categories:${loader.id}"]""")
        }
        if (!category.modrinthFacet.isNullOrBlank()) {
            clauses.add("""["categories:${category.modrinthFacet}"]""")
        }
        return "[${clauses.joinToString(",")}]"
    }

    private fun ModrinthVersionDto.toRemoteVersion(): RemoteProjectVersion? {
        val primaryFile = files.firstOrNull { it.primary } ?: files.firstOrNull() ?: return null
        val requiredDeps = dependencies
            .filter { it.dependencyType == "required" && !it.projectId.isNullOrBlank() }
            .map { it.projectId!! to it.versionId }
        val incompatible = dependencies
            .filter { it.dependencyType == "incompatible" && !it.projectId.isNullOrBlank() }
            .map { it.projectId!! }

        return RemoteProjectVersion(
            versionId = id,
            projectId = projectId,
            name = name.ifBlank { versionNumber },
            versionNumber = versionNumber,
            source = ModPlatformSource.MODRINTH,
            gameVersions = gameVersions,
            loaders = loaders,
            primaryFileUrl = primaryFile.url,
            primaryFileName = primaryFile.filename,
            primaryFileSha1 = primaryFile.hashes["sha1"].orEmpty(),
            primaryFileSize = primaryFile.size,
            requiredDependencyIds = requiredDeps,
            incompatibleProjectIds = incompatible
        )
    }

    private fun CurseForgeFileDto.toRemoteVersion(modId: Long): RemoteProjectVersion {
        val sha1 = hashes.firstOrNull { it.algo == 1 }?.value.orEmpty()
        val requiredDeps = dependencies
            .filter { it.relationType == 3 && it.modId > 0L }
            .map { it.modId.toString() to null }
        val incompatible = dependencies
            .filter { it.relationType == 5 && it.modId > 0L }
            .map { it.modId.toString() }

        return RemoteProjectVersion(
            versionId = id.toString(),
            projectId = modId.toString(),
            name = displayName.ifBlank { fileName },
            versionNumber = displayName.ifBlank { fileName },
            source = ModPlatformSource.CURSEFORGE,
            gameVersions = gameVersions,
            loaders = emptyList(),
            primaryFileUrl = downloadUrl.orEmpty(),
            primaryFileName = fileName,
            primaryFileSha1 = sha1,
            primaryFileSize = fileLength,
            requiredDependencyIds = requiredDeps,
            incompatibleProjectIds = incompatible
        )
    }

    private fun resolveDocumentDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "local_mod.jar"
    }

    private fun isValidZipArchive(file: File): Boolean {
        if (!file.exists() || file.length() < 4) return false
        FileInputStream(file).use { fis ->
            val header = ByteArray(4)
            if (fis.read(header) != 4) return false
            return header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
        }
    }

    private fun inspectLocalJarMetadata(file: File, fallbackLoader: ModLoaderType): LocalJarMetadata {
        return runCatching {
            ZipFile(file).use { zip ->
                val fabricEntry = zip.getEntry("fabric.mod.json")
                if (fabricEntry != null) {
                    val text = zip.getInputStream(fabricEntry).bufferedReader().readText()
                    val obj = json.parseToJsonElement(text).jsonObject
                    val id = obj["id"]?.jsonPrimitive?.content ?: file.nameWithoutExtension
                    val name = obj["name"]?.jsonPrimitive?.content ?: id
                    val ver = obj["version"]?.jsonPrimitive?.content ?: "1.0.0"
                    return@runCatching LocalJarMetadata(id, name, ver, ModLoaderType.FABRIC)
                }
                val neoforgeEntry = zip.getEntry("META-INF/neoforge.mods.toml")
                if (neoforgeEntry != null) {
                    return@runCatching parseTomlModMeta(
                        zip.getInputStream(neoforgeEntry).bufferedReader().readText(),
                        file.nameWithoutExtension,
                        ModLoaderType.NEOFORGE
                    )
                }
                val forgeEntry = zip.getEntry("META-INF/mods.toml")
                if (forgeEntry != null) {
                    return@runCatching parseTomlModMeta(
                        zip.getInputStream(forgeEntry).bufferedReader().readText(),
                        file.nameWithoutExtension,
                        ModLoaderType.FORGE
                    )
                }
                LocalJarMetadata(file.nameWithoutExtension, file.nameWithoutExtension, "Yerel", fallbackLoader)
            }
        }.getOrDefault(LocalJarMetadata(file.nameWithoutExtension, file.nameWithoutExtension, "Yerel", fallbackLoader))
    }

    private fun parseTomlModMeta(toml: String, fallbackName: String, loader: ModLoaderType): LocalJarMetadata {
        val modId = Regex("""modId\s*=\s*"([^"]+)"""").find(toml)?.groupValues?.get(1) ?: fallbackName
        val displayName = Regex("""displayName\s*=\s*"([^"]+)"""").find(toml)?.groupValues?.get(1) ?: modId
        val version = Regex("""version\s*=\s*"([^"]+)"""").find(toml)?.groupValues?.get(1) ?: "1.0.0"
        return LocalJarMetadata(modId, displayName, version, loader)
    }

    fun computeSha1(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(16 * 1024)
            var read = fis.read(buf)
            while (read != -1) {
                digest.update(buf, 0, read)
                read = fis.read(buf)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private data class DependencyQueueItem(
        val projectId: String,
        val title: String,
        val preferredVersionId: String?,
        val source: ModPlatformSource
    )

    private data class ResolvedModDownload(
        val title: String,
        val version: RemoteProjectVersion
    )

    private data class LocalJarMetadata(
        val modId: String,
        val name: String,
        val version: String,
        val loader: ModLoaderType
    )

    companion object {
        const val DEFAULT_PAGE_SIZE = 100
    }
}
