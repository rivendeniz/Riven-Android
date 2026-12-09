package com.example

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.dao.DownloadHistoryDao
import com.example.data.local.db.dao.InstalledModDao
import com.example.data.local.db.entity.DownloadHistoryEntity
import com.example.data.local.db.entity.InstalledModEntity
import com.example.data.local.datastore.LauncherPreferencesDataStore
import com.example.data.local.security.PinHashHelper
import com.example.data.local.security.SecureTokenStorage
import com.example.data.minecraft.MinecraftLauncher
import com.example.data.minecraft.MinecraftVersionDownloader
import com.example.data.minecraft.VersionJsonParser
import com.example.data.mods.ModManager
import com.example.data.nativebridge.PojavNativeBridge
import com.example.data.nativebridge.PojavRendererBackend
import com.example.data.performance.PerformanceOptimizer
import com.example.data.remote.api.CurseForgeApi
import com.example.data.remote.api.ModrinthApi
import com.example.data.remote.api.MojangMetaApi
import com.example.data.runtime.JavaRuntimeManager
import com.example.data.runtime.TarGzExtractor
import com.example.data.tools.AppUpdateChecker
import com.example.data.tools.BackupManager
import com.example.data.tools.CrashLogAnalyzer
import com.example.data.tools.CrashQuickAction
import com.example.data.tools.CrashSeverity
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.DeviceHardwareInfo
import com.example.domain.model.DeviceCodeSession
import com.example.domain.model.DownloadFormatters
import com.example.domain.model.HardwareTier
import com.example.domain.model.InstalledModInfo
import com.example.domain.model.JavaMajorVersion
import com.example.domain.model.LauncherPreferences
import com.example.domain.model.MicrosoftAuthProgress
import com.example.domain.model.MinecraftGraphicsMode
import com.example.domain.model.MinecraftJavaSelector
import com.example.domain.model.ModLoaderType
import com.example.domain.model.ModPlatformSource
import com.example.domain.model.OfflineUuidGenerator
import com.example.domain.model.PerformanceProfile
import com.example.domain.model.PojavGlfwKeyCodes
import com.example.domain.model.VirtualControlLayoutConfig
import com.example.domain.repository.AccountRepository
import com.example.ui.components.computeVisiblePageNumbers
import com.example.ui.screens.versions.VersionsViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun `read string from context matches Riven Launcher`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Riven Launcher", appName)
    }

    @Test
    fun `offline uuid matches Minecraft OfflinePlayer MD5 algorithm`() {
        val expected = UUID.nameUUIDFromBytes(
            "OfflinePlayer:RivenPlayer".toByteArray(StandardCharsets.UTF_8)
        ).toString()
        val actual = OfflineUuidGenerator.generate("RivenPlayer")
        assertEquals(expected, actual)
    }

    @Test
    fun `offline username validation enforces Minecraft naming rules`() {
        assertTrue(OfflineUuidGenerator.isValidUsername("Steve_123"))
        assertFalse(OfflineUuidGenerator.isValidUsername("ab"))
        assertFalse(OfflineUuidGenerator.isValidUsername("invalid name!"))
    }

    @Test
    fun `minecraft java selector maps all version ranges including 1_21_11 and Java 25`() {
        assertEquals(JavaMajorVersion.JAVA_8, MinecraftJavaSelector.selectJavaForMinecraftVersion("1.8.9"))
        assertEquals(JavaMajorVersion.JAVA_8, MinecraftJavaSelector.selectJavaForMinecraftVersion("1.16.5"))
        assertEquals(JavaMajorVersion.JAVA_17, MinecraftJavaSelector.selectJavaForMinecraftVersion("1.17"))
        assertEquals(JavaMajorVersion.JAVA_17, MinecraftJavaSelector.selectJavaForMinecraftVersion("1.20.4"))
        assertEquals(JavaMajorVersion.JAVA_21, MinecraftJavaSelector.selectJavaForMinecraftVersion("1.20.5"))
        assertEquals(JavaMajorVersion.JAVA_21, MinecraftJavaSelector.selectJavaForMinecraftVersion("1.21.4"))
        assertEquals(JavaMajorVersion.JAVA_21, MinecraftJavaSelector.selectJavaForMinecraftVersion("1.21.11"))
        assertEquals(JavaMajorVersion.JAVA_25, MinecraftJavaSelector.selectJavaForMinecraftVersion("1.22"))
        assertEquals(JavaMajorVersion.JAVA_25, MinecraftJavaSelector.selectJavaForMinecraftVersion("26w02a"))
    }

    @Test
    fun `tar gz extractor blocks path traversal entries`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val archive = File(context.cacheDir, "malicious_test.tar.gz")
        val targetDir = File(context.cacheDir, "extract_test")

        FileOutputStream(archive).use { fos ->
            GzipCompressorOutputStream(fos).use { gzos ->
                TarArchiveOutputStream(gzos).use { tos ->
                    val entry = TarArchiveEntry("../../evil.txt")
                    val content = "blocked".toByteArray()
                    entry.size = content.size.toLong()
                    tos.putArchiveEntry(entry)
                    tos.write(content)
                    tos.closeArchiveEntry()
                }
            }
        }

        val extractor = TarGzExtractor()
        var threwSecurity = false
        try {
            extractor.extract(archive, targetDir)
        } catch (_: SecurityException) {
            threwSecurity = true
        } finally {
            archive.delete()
            targetDir.deleteRecursively()
        }
        assertTrue(threwSecurity)
    }

    @Test
    fun `java runtime manager builds G1GC flags and Xmx Xms settings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = JavaRuntimeManager(context)
        val config = manager.buildJvmLaunchConfig(
            mcVersion = "1.21.11",
            allocatedRamMb = 3072,
            autoGcOptimization = true,
            customJvmArgs = "-XX:+UseStringDeduplication"
        )
        assertEquals(JavaMajorVersion.JAVA_21, config.javaVersion)
        assertEquals(3072, config.xmxMb)
        assertTrue(config.gcFlags.contains("-XX:+UseG1GC"))
        assertTrue(config.customArgs.contains("-XX:+UseStringDeduplication"))
        assertTrue(config.javaHome.endsWith("data/runtime/jre-21"))
    }

    @Test
    fun `version json parser parses modern jvm and game arguments and builds classpath`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val parser = VersionJsonParser(Json { ignoreUnknownKeys = true; isLenient = true })
        val rawJson = """
            {
              "id": "1.21.4",
              "type": "release",
              "mainClass": "net.minecraft.client.main.Main",
              "assetIndex": {
                "id": "19",
                "sha1": "abc",
                "size": 100,
                "url": "https://piston-meta.mojang.com/index.json"
              },
              "libraries": [
                {
                  "name": "com.mojang:brigadier:1.2.9",
                  "downloads": {
                    "artifact": {
                      "path": "com/mojang/brigadier/1.2.9/brigadier-1.2.9.jar",
                      "sha1": "def",
                      "size": 100,
                      "url": "https://libraries.minecraft.net/brigadier.jar"
                    }
                  }
                },
                {
                  "name": "org.slf4j:slf4j-api:2.0.9"
                }
              ],
              "arguments": {
                "game": [
                  "--username", "${'$'}{auth_player_name}",
                  "--uuid", "${'$'}{auth_uuid}",
                  "--accessToken", "${'$'}{auth_access_token}",
                  "--version", "${'$'}{version_name}",
                  "--gameDir", "${'$'}{game_directory}",
                  "--assetsDir", "${'$'}{assets_root}",
                  "--assetIndex", "${'$'}{assets_index_name}"
                ],
                "jvm": [
                  "-Djava.library.path=${'$'}{natives_directory}",
                  "-cp", "${'$'}{classpath}"
                ]
              }
            }
        """.trimIndent()

        val parsed = parser.parseVersionJson(rawJson)
        val baseDir = File(context.cacheDir, "mc_modern_test")
        val nativesDir = File(baseDir, "natives/1.21.4")
        val account = Account(
            id = "acc-1",
            username = "RivenTester",
            uuid = "12345678-1234-3456-9876-abcdefabcdef",
            type = AccountType.MICROSOFT,
            skinUrl = null,
            playTimeMinutes = 0L,
            isActive = true,
            createdAt = 1000L,
            lastUsedAt = 1000L
        )

        val spec = parser.buildLaunchSpec(
            versionJson = parsed,
            minecraftBaseDir = baseDir,
            nativesDir = nativesDir,
            account = account,
            accessToken = "secret-token-xyz"
        )

        assertEquals("net.minecraft.client.main.Main", spec.mainClass)
        assertEquals(2, spec.libraryPaths.size)
        assertTrue(spec.classpath.contains("brigadier-1.2.9.jar"))
        assertTrue(spec.classpath.contains("slf4j-api-2.0.9.jar"))
        assertTrue(spec.classpath.endsWith(File.separator + "1.21.4.jar"))
        assertTrue(spec.jvmArguments.contains("-Djava.library.path=${nativesDir.absolutePath}"))
        assertFalse(spec.jvmArguments.contains("-cp"))
        assertTrue(spec.gameArguments.contains("RivenTester"))
        assertTrue(spec.gameArguments.contains("12345678123434569876abcdefabcdef"))
        assertTrue(spec.gameArguments.contains("secret-token-xyz"))
        assertTrue(spec.gameArguments.contains("19"))
    }

    @Test
    fun `version json parser parses legacy minecraftArguments and blocks path traversal`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val parser = VersionJsonParser(Json { ignoreUnknownKeys = true; isLenient = true })
        val legacyJson = """
            {
              "id": "1.8.9",
              "type": "release",
              "mainClass": "net.minecraft.client.main.Main",
              "assets": "1.8",
              "minecraftArguments": "--username ${'$'}{auth_player_name} --version ${'$'}{version_name} --gameDir ${'$'}{game_directory} --assetsDir ${'$'}{assets_root} --assetIndex ${'$'}{assets_index_name} --uuid ${'$'}{auth_uuid} --accessToken ${'$'}{auth_access_token}"
            }
        """.trimIndent()

        val parsed = parser.parseVersionJson(legacyJson)
        val baseDir = File(context.cacheDir, "mc_legacy_test")
        val nativesDir = File(baseDir, "natives/1.8.9")
        val account = Account(
            id = "acc-off",
            username = "LegacyUser",
            uuid = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee",
            type = AccountType.OFFLINE,
            skinUrl = null,
            playTimeMinutes = 0L,
            isActive = true,
            createdAt = 1000L,
            lastUsedAt = 1000L
        )
        val spec = parser.buildLaunchSpec(parsed, baseDir, nativesDir, account, "0")
        assertTrue(spec.gameArguments.contains("--username"))
        assertTrue(spec.gameArguments.contains("LegacyUser"))
        assertTrue(spec.gameArguments.contains("1.8"))
        assertTrue(spec.jvmArguments.any { it.startsWith("-Djava.library.path=") })

        var threwSecurity = false
        try {
            parser.resolveSafely(baseDir, "../../etc/passwd")
        } catch (_: SecurityException) {
            threwSecurity = true
        }
        assertTrue(threwSecurity)
    }

    @Test
    fun `version downloader verifySha1 validates matching and mismatching hashes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dummyApi = object : MojangMetaApi {
            override suspend fun getVersionManifestRaw(): Response<ResponseBody> = error("unused")
            override suspend fun downloadTextRaw(url: String): Response<ResponseBody> = error("unused")
        }
        val dummyDao = object : DownloadHistoryDao {
            override fun observeDownloadHistory(): Flow<List<DownloadHistoryEntity>> = flowOf(emptyList())
            override suspend fun insertHistory(item: DownloadHistoryEntity) = Unit
            override suspend fun clearHistory() = Unit
        }
        val downloader = MinecraftVersionDownloader(
            context = context,
            mojangMetaApi = dummyApi,
            okHttpClient = OkHttpClient(),
            versionJsonParser = VersionJsonParser(Json { ignoreUnknownKeys = true }),
            downloadHistoryDao = dummyDao
        )

        val tempFile = File(context.cacheDir, "sha1_test.bin")
        val bytes = "RivenLauncherSHA1Test".toByteArray(StandardCharsets.UTF_8)
        tempFile.writeBytes(bytes)
        val expectedSha1 = MessageDigest.getInstance("SHA-1")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

        try {
            assertTrue(downloader.verifySha1(tempFile, expectedSha1))
            assertFalse(downloader.verifySha1(tempFile, "0000000000000000000000000000000000000000"))
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `pojav native bridge builds GL4ES ES3 environment and module status safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = PojavNativeBridge(context)
        val nativesDir = File(context.cacheDir, "natives/1.21.4")
        val status = bridge.initializeRuntime(PojavRendererBackend.GL4ES, nativesDir)
        assertTrue(status.missingPojavModules.contains("libpojavexec.so"))
        assertTrue(status.missingPojavModules.contains("libgl4es_114.so"))

        val env = bridge.buildPojavEnvironment(
            renderer = PojavRendererBackend.GL4ES,
            versionNativesDir = nativesDir,
            javaHome = "/data/runtime/jre-21",
            javaLdLibraryPath = "/data/runtime/jre-21/lib"
        )
        assertEquals("opengles3", env["POJAV_RENDERER"])
        assertEquals("3", env["LIBGL_ES"])
        assertEquals("libgl4es_114.so", env["ORG_LWJGL_OPENGL_LIBNAME"])
        assertEquals("opensl", env["ALSOFT_DRIVERS"])
        assertTrue(env["LD_LIBRARY_PATH"].orEmpty().contains("natives/1.21.4"))
    }

    @Test
    fun `virtual control layout serializes custom positions and preserves GLFW bindings`() {
        val original = VirtualControlLayoutConfig()
        val edited = original.copy(
            buttons = original.buttons.map {
                if (it.id == "key_w") it.copy(xFraction = 0.22f, sizeDp = 72f, opacity = 0.9f) else it
            },
            touchLookSensitivity = 1.6f
        )
        val restored = VirtualControlLayoutConfig.fromJsonOrDefault(edited.toJsonString())
        val keyW = restored.buttons.first { it.id == "key_w" }
        assertEquals(PojavGlfwKeyCodes.KEY_W, keyW.code)
        assertEquals(0.22f, keyW.xFraction, 0.001f)
        assertEquals(72f, keyW.sizeDp, 0.01f)
        assertEquals(1.6f, restored.touchLookSensitivity, 0.01f)
    }

    @Test
    fun `version json parser resolves inheritsFrom classpath and custom instance gameDir`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val parser = VersionJsonParser(Json { ignoreUnknownKeys = true; isLenient = true })
        val baseDir = File(context.cacheDir, "mc_inherits_test").apply { deleteRecursively(); mkdirs() }
        val parentDir = File(baseDir, "versions/1.21.4").apply { mkdirs() }
        val instanceDir = File(baseDir, "instances/pack_1").apply { mkdirs() }
        val nativesDir = File(baseDir, "natives/fabric-loader-0.16.10-1.21.4")

        val parentJson = """
            {
              "id": "1.21.4",
              "type": "release",
              "mainClass": "net.minecraft.client.main.Main",
              "assetIndex": {
                "id": "19",
                "sha1": "abc",
                "size": 100,
                "url": "https://piston-meta.mojang.com/index.json"
              },
              "libraries": [
                {
                  "name": "com.mojang:brigadier:1.2.9"
                }
              ],
              "arguments": {
                "game": [
                  "--username", "${'$'}{auth_player_name}",
                  "--gameDir", "${'$'}{game_directory}",
                  "--assetIndex", "${'$'}{assets_index_name}"
                ],
                "jvm": [
                  "-Djava.library.path=${'$'}{natives_directory}"
                ]
              }
            }
        """.trimIndent()
        File(parentDir, "1.21.4.json").writeText(parentJson)

        val childJson = """
            {
              "id": "fabric-loader-0.16.10-1.21.4",
              "inheritsFrom": "1.21.4",
              "type": "release",
              "mainClass": "net.fabricmc.loader.impl.launch.knot.KnotClient",
              "libraries": [
                {
                  "name": "net.fabricmc:fabric-loader:0.16.10"
                }
              ]
            }
        """.trimIndent()

        val parsedChild = parser.parseVersionJson(childJson)
        val account = Account(
            id = "acc-fabric",
            username = "ModTester",
            uuid = "12345678-1234-3456-9876-abcdefabcdef",
            type = AccountType.MICROSOFT,
            skinUrl = null,
            playTimeMinutes = 0L,
            isActive = true,
            createdAt = 1000L,
            lastUsedAt = 1000L
        )

        try {
            val spec = parser.buildLaunchSpec(
                versionJson = parsedChild,
                minecraftBaseDir = baseDir,
                nativesDir = nativesDir,
                account = account,
                accessToken = "token-fabric",
                gameDirOverride = instanceDir
            )
            assertEquals("net.fabricmc.loader.impl.launch.knot.KnotClient", spec.mainClass)
            assertTrue(spec.classpath.contains("fabric-loader-0.16.10.jar"))
            assertTrue(spec.classpath.contains("brigadier-1.2.9.jar"))
            assertTrue(spec.classpath.endsWith(File.separator + "1.21.4.jar"))
            val gameDirIdx = spec.gameArguments.indexOf("--gameDir")
            assertTrue(gameDirIdx >= 0)
            assertEquals(instanceDir.absolutePath, spec.gameArguments[gameDirIdx + 1])
        } finally {
            baseDir.deleteRecursively()
        }
    }

    @Test
    fun `mod manager detectConflicts flags duplicates incompatible ids and loader mismatches`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val parser = VersionJsonParser(Json { ignoreUnknownKeys = true })
        val dummyMojangApi = object : MojangMetaApi {
            override suspend fun getVersionManifestRaw(): Response<ResponseBody> = error("unused")
            override suspend fun downloadTextRaw(url: String): Response<ResponseBody> = error("unused")
        }
        val dummyHistoryDao = object : DownloadHistoryDao {
            override fun observeDownloadHistory(): Flow<List<DownloadHistoryEntity>> = flowOf(emptyList())
            override suspend fun insertHistory(item: DownloadHistoryEntity) = Unit
            override suspend fun clearHistory() = Unit
        }
        val dummyModrinthApi = object : ModrinthApi {
            override suspend fun searchProjectsRaw(query: String, facets: String?, index: String, limit: Int, offset: Int): Response<ResponseBody> = error("unused")
            override suspend fun getProjectRaw(idOrSlug: String): Response<ResponseBody> = error("unused")
            override suspend fun getProjectVersionsRaw(idOrSlug: String, loadersJson: String?, gameVersionsJson: String?): Response<ResponseBody> = error("unused")
            override suspend fun getVersionRaw(versionId: String): Response<ResponseBody> = error("unused")
        }
        val dummyCurseForgeApi = object : CurseForgeApi {
            override suspend fun searchModsRaw(gameId: Int, classId: Int, searchFilter: String?, gameVersion: String?, modLoaderType: Int?, categoryId: Int?, sortField: Int, sortOrder: String, index: Int, pageSize: Int): Response<ResponseBody> = error("unused")
            override suspend fun getModRaw(modId: Long): Response<ResponseBody> = error("unused")
            override suspend fun getModFilesRaw(modId: Long, gameVersion: String?, modLoaderType: Int?): Response<ResponseBody> = error("unused")
            override suspend fun getModFileRaw(modId: Long, fileId: Long): Response<ResponseBody> = error("unused")
            override suspend fun getModFileDownloadUrlRaw(modId: Long, fileId: Long): Response<ResponseBody> = error("unused")
        }
        val dummyInstalledModDao = object : InstalledModDao {
            override fun observeAllInstalledMods(): Flow<List<InstalledModEntity>> = flowOf(emptyList())
            override fun observeModsForInstance(instanceId: String): Flow<List<InstalledModEntity>> = flowOf(emptyList())
            override suspend fun getModsForInstance(instanceId: String): List<InstalledModEntity> = emptyList()
            override suspend fun findByProjectInInstance(projectId: String, instanceId: String): InstalledModEntity? = null
            override suspend fun upsertMod(entity: InstalledModEntity) = Unit
            override suspend fun deleteModById(modId: String) = Unit
            override suspend fun deleteModsByInstance(instanceId: String) = Unit
        }
        val downloader = MinecraftVersionDownloader(
            context = context,
            mojangMetaApi = dummyMojangApi,
            okHttpClient = OkHttpClient(),
            versionJsonParser = parser,
            downloadHistoryDao = dummyHistoryDao
        )
        val modManager = ModManager(
            context = context,
            modrinthApi = dummyModrinthApi,
            curseForgeApi = dummyCurseForgeApi,
            okHttpClient = OkHttpClient(),
            json = Json { ignoreUnknownKeys = true },
            installedModDao = dummyInstalledModDao,
            downloadHistoryDao = dummyHistoryDao,
            versionDownloader = downloader,
            versionJsonParser = parser,
            secureTokenStorage = SecureTokenStorage(context)
        )

        val mods = listOf(
            InstalledModInfo(
                id = "mod-sodium-1",
                projectId = "sodium",
                source = ModPlatformSource.MODRINTH,
                name = "Sodium",
                fileName = "sodium-0.6.0.jar",
                versionNumber = "0.6.0",
                versionId = "v1",
                mcVersion = "1.21.4",
                loader = ModLoaderType.FABRIC,
                sha1 = "aaa",
                filePath = "/tmp/sodium-0.6.0.jar",
                instanceId = "default",
                incompatibleProjectIds = listOf("optifabric"),
                installedAt = 1000L,
                latestAvailableVersion = "0.6.0",
                latestVersionId = "v1",
                hasUpdate = false
            ),
            InstalledModInfo(
                id = "mod-sodium-2",
                projectId = "sodium",
                source = ModPlatformSource.LOCAL,
                name = "Sodium",
                fileName = "sodium-0.5.8.jar",
                versionNumber = "0.5.8",
                versionId = "v0",
                mcVersion = "1.21.4",
                loader = ModLoaderType.FABRIC,
                sha1 = "bbb",
                filePath = "/tmp/sodium-0.5.8.jar",
                instanceId = "default",
                incompatibleProjectIds = emptyList(),
                installedAt = 1001L,
                latestAvailableVersion = null,
                latestVersionId = null,
                hasUpdate = false
            ),
            InstalledModInfo(
                id = "mod-optifabric",
                projectId = "optifabric",
                source = ModPlatformSource.MODRINTH,
                name = "OptiFabric",
                fileName = "optifabric.jar",
                versionNumber = "1.0",
                versionId = "v2",
                mcVersion = "1.21.4",
                loader = ModLoaderType.FORGE,
                sha1 = "ccc",
                filePath = "/tmp/optifabric.jar",
                instanceId = "default",
                incompatibleProjectIds = emptyList(),
                installedAt = 1002L,
                latestAvailableVersion = null,
                latestVersionId = null,
                hasUpdate = false
            )
        )

        val warnings = modManager.detectConflicts(mods, ModLoaderType.FABRIC)
        assertTrue(warnings.any { it.modName == "Sodium" && it.reason.contains("birden fazla") })
        assertTrue(warnings.any { it.modName == "Sodium" && it.conflictingWith == "OptiFabric" })
        assertTrue(warnings.any { it.modName == "OptiFabric" && it.conflictingWith == "Fabric" })
    }

    @Test
    fun `performance optimizer computes tier presets and writes options txt preserving existing keys`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dummyRepo = object : AccountRepository {
            override fun observeAccounts(): Flow<List<Account>> = flowOf(emptyList())
            override fun observeActiveAccount(): Flow<Account?> = flowOf(null)
            override fun observePreferences(): Flow<LauncherPreferences> = flowOf(LauncherPreferences())
            override suspend fun addOfflineAccount(username: String): Result<Account> = error("unused")
            override suspend fun startMicrosoftDeviceCodeFlow(clientIdOverride: String?): Result<DeviceCodeSession> = error("unused")
            override fun pollAndCompleteMicrosoftAuth(session: DeviceCodeSession, clientIdOverride: String?): Flow<MicrosoftAuthProgress> = flowOf()
            override suspend fun refreshMicrosoftAccountToken(accountId: String): Result<Account> = error("unused")
            override suspend fun switchActiveAccount(accountId: String): Result<Unit> = Result.success(Unit)
            override suspend fun deleteAccount(accountId: String): Result<Unit> = Result.success(Unit)
            override suspend fun recordPlayTime(accountId: String, addedMinutes: Long): Result<Unit> = Result.success(Unit)
            override suspend fun updateDynamicColor(enabled: Boolean): Result<Unit> = Result.success(Unit)
            override suspend fun updateAllocatedRam(ramMb: Int): Result<Unit> = Result.success(Unit)
            override suspend fun updateCustomClientId(clientId: String): Result<Unit> = Result.success(Unit)
            override suspend fun updateLastPlayedVersion(version: String, loader: String): Result<Unit> = Result.success(Unit)
            override suspend fun updateAutoGcOptimization(enabled: Boolean): Result<Unit> = Result.success(Unit)
            override suspend fun updateCustomJvmArgs(args: String): Result<Unit> = Result.success(Unit)
            override suspend fun updateSelectedJavaOverride(majorVersion: Int?): Result<Unit> = Result.success(Unit)
            override suspend fun updatePojavRenderer(rendererId: String): Result<Unit> = Result.success(Unit)
            override suspend fun updateVirtualControlsJson(json: String): Result<Unit> = Result.success(Unit)
            override suspend fun updateActiveInstance(instanceId: String, instanceDir: String?): Result<Unit> = Result.success(Unit)
            override suspend fun updatePerformanceProfile(profileId: String): Result<Unit> = Result.success(Unit)
            override suspend fun updateFpsOverlayEnabled(enabled: Boolean): Result<Unit> = Result.success(Unit)
            override suspend fun updateAppLanguage(languageCode: String): Result<Unit> = Result.success(Unit)
            override suspend fun updateWifiOnlyDownloads(enabled: Boolean): Result<Unit> = Result.success(Unit)
        }
        val optimizer = PerformanceOptimizer(context, dummyRepo)

        val flagshipHw = DeviceHardwareInfo(
            cpuCores = 8,
            primaryAbi = "arm64-v8a",
            supportedAbis = listOf("arm64-v8a"),
            isArm64 = true,
            socOrHardware = "SM8650",
            deviceModel = "Test Flagship",
            totalRamMb = 12288,
            availableRamMb = 7200,
            glesVersion = "OpenGL ES 3.2",
            gpuRenderer = "Adreno (TM) 750",
            gpuVendor = "Qualcomm",
            androidVersion = "Android 15 (API 35)",
            sdkInt = 35,
            screenWidthPx = 2400,
            screenHeightPx = 1080,
            refreshRateHz = 120,
            hardwareTier = HardwareTier.FLAGSHIP
        )

        val batterySettings = optimizer.computeRecommendedSettings(flagshipHw, PerformanceProfile.BATTERY_SAVER)
        val perfSettings = optimizer.computeRecommendedSettings(flagshipHw, PerformanceProfile.PERFORMANCE)
        val ultraSettings = optimizer.computeRecommendedSettings(flagshipHw, PerformanceProfile.ULTRA)

        assertEquals(30, batterySettings.fpsCap)
        assertEquals(MinecraftGraphicsMode.FAST, perfSettings.graphicsMode)
        assertEquals(260, perfSettings.fpsCap)
        assertEquals(16, ultraSettings.renderDistance)
        assertEquals(MinecraftGraphicsMode.FABULOUS, ultraSettings.graphicsMode)
        assertTrue(ultraSettings.suggestedXmxMb >= 4096)

        val optionsFile = File(context.cacheDir, "perf_test_options.txt")
        optionsFile.writeText("lang:tr_tr\nsoundCategory_master:0.8\nrenderDistance:8\n")
        try {
            optimizer.writeOptionsTxt(optionsFile, ultraSettings)
            val lines = optionsFile.readLines()
            assertTrue(lines.contains("lang:tr_tr"))
            assertTrue(lines.contains("soundCategory_master:0.8"))
            assertTrue(lines.contains("renderDistance:16"))
            assertTrue(lines.contains("simulationDistance:12"))
            assertTrue(lines.contains("graphicsMode:2"))
            assertTrue(lines.contains("mipmapLevels:4"))
            assertTrue(lines.contains("entityShadows:true"))
            assertTrue(lines.contains("maxFps:120"))
        } finally {
            optionsFile.delete()
        }
    }

    @Test
    fun `pagination helpers slice 100 items per page and compute footer page window`() {
        val items = (1..245).toList()
        val page1 = VersionsViewModel.paginateSlice(items, page = 1, pageSize = 100)
        val page2 = VersionsViewModel.paginateSlice(items, page = 2, pageSize = 100)
        val page3 = VersionsViewModel.paginateSlice(items, page = 3, pageSize = 100)

        assertEquals(100, page1.size)
        assertEquals(1, page1.first())
        assertEquals(100, page1.last())
        assertEquals(100, page2.size)
        assertEquals(101, page2.first())
        assertEquals(45, page3.size)
        assertEquals(201, page3.first())
        assertEquals(245, page3.last())

        assertEquals(listOf(1, 2, 3), computeVisiblePageNumbers(currentPage = 1, totalPages = 3))
        assertEquals(listOf(3, 4, 5, 6, 7), computeVisiblePageNumbers(currentPage = 5, totalPages = 10))
        assertEquals(listOf(6, 7, 8, 9, 10), computeVisiblePageNumbers(currentPage = 10, totalPages = 10))
    }

    @Test
    fun `download formatters compute ETA speed and byte labels accurately`() {
        assertEquals(50L, DownloadFormatters.computeEtaSeconds(downloadedBytes = 50_000L, totalBytes = 100_000L, speedBytesPerSec = 1000L))
        assertEquals("1.0 MB/s", DownloadFormatters.formatSpeed(1024L * 1024L))
        assertEquals("45sn", DownloadFormatters.formatEta(45L))
        assertEquals("2dk 5sn", DownloadFormatters.formatEta(125L))
        assertEquals("--", DownloadFormatters.formatEta(null))
    }

    @Test
    fun `crash log analyzer diagnoses OOM Java version mismatch OpenGL and Mod errors`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dummyMojangApi = object : MojangMetaApi {
            override suspend fun getVersionManifestRaw(): Response<ResponseBody> = error("unused")
            override suspend fun downloadTextRaw(url: String): Response<ResponseBody> = error("unused")
        }
        val dummyHistoryDao = object : DownloadHistoryDao {
            override fun observeDownloadHistory(): Flow<List<DownloadHistoryEntity>> = flowOf(emptyList())
            override suspend fun insertHistory(item: DownloadHistoryEntity) = Unit
            override suspend fun clearHistory() = Unit
        }
        val downloader = MinecraftVersionDownloader(
            context = context,
            mojangMetaApi = dummyMojangApi,
            okHttpClient = OkHttpClient(),
            versionJsonParser = VersionJsonParser(Json { ignoreUnknownKeys = true }),
            downloadHistoryDao = dummyHistoryDao
        )
        val analyzer = CrashLogAnalyzer(downloader)

        val sampleLog = """
            java.lang.OutOfMemoryError: Java heap space
            java.lang.UnsupportedClassVersionError: net/minecraft/client/main/Main has been compiled by a more recent version of the Java Runtime
            GL4ES error: GLFW error 65542
            MixinApplyError: Critical injection failure in mod sodium
        """.trimIndent()

        val diagnoses = analyzer.analyze(sampleLog)
        assertTrue(diagnoses.any { it.severity == CrashSeverity.CRITICAL && it.quickAction == CrashQuickAction.OPEN_PERFORMANCE })
        assertTrue(diagnoses.any { it.quickAction == CrashQuickAction.OPEN_JAVA_SETTINGS })
        assertTrue(diagnoses.any { it.quickAction == CrashQuickAction.OPEN_MODS })
    }

    @Test
    fun `backup manager blocks zip slip path traversal entries`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dummyMojangApi = object : MojangMetaApi {
            override suspend fun getVersionManifestRaw(): Response<ResponseBody> = error("unused")
            override suspend fun downloadTextRaw(url: String): Response<ResponseBody> = error("unused")
        }
        val dummyHistoryDao = object : DownloadHistoryDao {
            override fun observeDownloadHistory(): Flow<List<DownloadHistoryEntity>> = flowOf(emptyList())
            override suspend fun insertHistory(item: DownloadHistoryEntity) = Unit
            override suspend fun clearHistory() = Unit
        }
        val parser = VersionJsonParser(Json { ignoreUnknownKeys = true })
        val downloader = MinecraftVersionDownloader(context, dummyMojangApi, OkHttpClient(), parser, dummyHistoryDao)
        val testDataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
            produceFile = { File(context.cacheDir, "backup_test_prefs_${System.nanoTime()}.preferences_pb") }
        )
        val manager = BackupManager(
            context = context,
            versionDownloader = downloader,
            versionJsonParser = parser,
            preferencesDataStore = LauncherPreferencesDataStore(testDataStore),
            json = Json { ignoreUnknownKeys = true }
        )

        manager.validateZipEntrySafety("saves/world1/level.dat")
        var blocked = false
        try {
            manager.validateZipEntrySafety("../evil.txt")
        } catch (_: SecurityException) {
            blocked = true
        }
        assertTrue(blocked)
    }

    @Test
    fun `app update checker compares semantic version strings correctly`() {
        val checker = AppUpdateChecker(OkHttpClient(), Json { ignoreUnknownKeys = true })
        assertTrue(checker.isNewerVersion("1.1.0", "1.0.0"))
        assertTrue(checker.isNewerVersion("2.0.1", "1.9.9"))
        assertFalse(checker.isNewerVersion("1.0.0", "1.0.0"))
        assertFalse(checker.isNewerVersion("0.9.5", "1.0.0"))
    }

    @Test
    fun `minecraft launcher builds modern quickPlayMultiplayer and legacy server args`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val parser = VersionJsonParser(Json { ignoreUnknownKeys = true })
        val dummyMojangApi = object : MojangMetaApi {
            override suspend fun getVersionManifestRaw(): Response<ResponseBody> = error("unused")
            override suspend fun downloadTextRaw(url: String): Response<ResponseBody> = error("unused")
        }
        val dummyHistoryDao = object : DownloadHistoryDao {
            override fun observeDownloadHistory(): Flow<List<DownloadHistoryEntity>> = flowOf(emptyList())
            override suspend fun insertHistory(item: DownloadHistoryEntity) = Unit
            override suspend fun clearHistory() = Unit
        }
        val downloader = MinecraftVersionDownloader(context, dummyMojangApi, OkHttpClient(), parser, dummyHistoryDao)
        val launcher = MinecraftLauncher(
            context = context,
            versionDownloader = downloader,
            versionJsonParser = parser,
            javaRuntimeManager = JavaRuntimeManager(context),
            secureTokenStorage = SecureTokenStorage(context),
            pojavNativeBridge = PojavNativeBridge(context)
        )

        assertEquals(
            listOf("--quickPlayMultiplayer", "play.riven.net:25565"),
            launcher.buildQuickJoinArgs("1.21.4", "play.riven.net", 25565)
        )
        assertEquals(
            listOf("--server", "mc.legacy.org", "--port", "25570"),
            launcher.buildQuickJoinArgs("1.16.5", "mc.legacy.org", 25570)
        )
        assertTrue(launcher.buildQuickJoinArgs("1.21.4", null, 25565).isEmpty())
    }

    @Test
    fun `pin hash helper validates format hashes with salt and verifies constant time`() {
        assertTrue(PinHashHelper.isValidPinFormat("2580"))
        assertTrue(PinHashHelper.isValidPinFormat("123456"))
        assertFalse(PinHashHelper.isValidPinFormat("123"))
        assertFalse(PinHashHelper.isValidPinFormat("12ab"))

        val salt1 = PinHashHelper.generateSaltHex()
        val salt2 = PinHashHelper.generateSaltHex()
        val hash1 = PinHashHelper.hashPin("2580", salt1)
        val hash2 = PinHashHelper.hashPin("2580", salt2)

        assertTrue(PinHashHelper.verifyHash("2580", salt1, hash1))
        assertFalse(PinHashHelper.verifyHash("0000", salt1, hash1))
        assertFalse(hash1 == hash2)
    }
}
