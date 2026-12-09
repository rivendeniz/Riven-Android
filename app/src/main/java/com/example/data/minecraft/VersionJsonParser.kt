package com.example.data.minecraft

import com.example.domain.model.Account
import com.example.domain.model.AccountType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mojang `versions/{id}/{id}.json` ve manifest dosyalarını `kotlinx.serialization`
 * ile ayrıştırır; classpath (`libraries` + `client.jar`) ile JVM/Oyun argümanlarını oluşturur.
 */
@Singleton
class VersionJsonParser @Inject constructor(
    private val json: Json
) {

    data class ParsedMinecraftLaunchSpec(
        val versionId: String,
        val mainClass: String,
        val assetIndexId: String,
        val libraryPaths: List<String>,
        val clientJarPath: String,
        val classpath: String,
        val jvmArguments: List<String>,
        val gameArguments: List<String>
    )

    fun parseManifest(rawJson: String): VersionManifestV2Dto =
        json.decodeFromString(VersionManifestV2Dto.serializer(), rawJson)

    fun parseVersionJson(rawJson: String): MojangVersionJson =
        json.decodeFromString(MojangVersionJson.serializer(), rawJson)

    fun parseAssetIndex(rawJson: String): MojangAssetIndexJson =
        json.decodeFromString(MojangAssetIndexJson.serializer(), rawJson)

    /**
     * Sürüm JSON dosyasından classpath, JVM argümanları (-Djava.library.path vb.)
     * ve oyun argümanlarını (--username, --uuid, --accessToken vb.) üretir.
     * `inheritsFrom` varsa üst Vanilla sürüm JSON'ı otomatik birleştirilir (Fabric/Forge/NeoForge/OptiFine).
     */
    fun buildLaunchSpec(
        versionJson: MojangVersionJson,
        minecraftBaseDir: File,
        nativesDir: File,
        account: Account,
        accessToken: String,
        gameDirOverride: File? = null
    ): ParsedMinecraftLaunchSpec {
        val effectiveJson = resolveInheritance(versionJson, minecraftBaseDir)
        val effectiveGameDir = gameDirOverride ?: minecraftBaseDir
        val librariesDir = File(minecraftBaseDir, "libraries")
        val assetsDir = File(minecraftBaseDir, "assets")
        val jarVersionId = versionJson.inheritsFrom?.takeIf { it.isNotBlank() } ?: effectiveJson.id
        val versionDir = File(minecraftBaseDir, "versions/$jarVersionId")
        val clientJar = File(versionDir, "$jarVersionId.jar")

        val libraryFiles = mutableListOf<String>()
        val seenPaths = HashSet<String>()

        effectiveJson.libraries.forEach { lib ->
            val relPath = lib.downloads?.artifact?.path ?: mavenCoordinateToPath(lib.name)
            if (relPath.isNotBlank()) {
                val resolved = resolveSafely(librariesDir, relPath)
                if (seenPaths.add(resolved.absolutePath)) {
                    libraryFiles.add(resolved.absolutePath)
                }
            }
        }

        val allClasspathEntries = libraryFiles + clientJar.absolutePath
        val classpath = allClasspathEntries.joinToString(File.pathSeparator)
        val assetIndexId = effectiveJson.assetIndex?.id ?: effectiveJson.assets ?: "legacy"

        val placeholders = mapOf(
            "\${auth_player_name}" to account.username,
            "\${version_name}" to effectiveJson.id,
            "\${game_directory}" to effectiveGameDir.absolutePath,
            "\${assets_root}" to assetsDir.absolutePath,
            "\${game_assets}" to assetsDir.absolutePath,
            "\${assets_index_name}" to assetIndexId,
            "\${auth_uuid}" to account.uuid.replace("-", ""),
            "\${auth_access_token}" to accessToken,
            "\${auth_session}" to accessToken,
            "\${user_type}" to if (account.type == AccountType.MICROSOFT) "msa" else "legacy",
            "\${version_type}" to effectiveJson.type,
            "\${user_properties}" to "{}",
            "\${natives_directory}" to nativesDir.absolutePath,
            "\${launcher_name}" to "RivenLauncher",
            "\${launcher_version}" to "1.0.0",
            "\${classpath}" to classpath,
            "\${classpath_separator}" to File.pathSeparator
        )

        val rawJvmArgs = extractArguments(effectiveJson.arguments?.jvm.orEmpty())
        val resolvedJvmArgs = buildList {
            if (rawJvmArgs.isEmpty()) {
                add("-Djava.library.path=${nativesDir.absolutePath}")
            } else {
                rawJvmArgs.forEach { raw ->
                    val replaced = replacePlaceholders(raw, placeholders)
                    // `-cp` ve classpath değeri merkezi olarak eklenir
                    if (replaced != "-cp" && replaced != classpath) {
                        add(replaced)
                    }
                }
                if (none { it.startsWith("-Djava.library.path=") }) {
                    add("-Djava.library.path=${nativesDir.absolutePath}")
                }
            }
        }

        val rawGameArgs = if (!effectiveJson.arguments?.game.isNullOrEmpty()) {
            extractArguments(effectiveJson.arguments!!.game)
        } else {
            effectiveJson.minecraftArguments
                ?.split(Regex("\\s+"))
                ?.filter { it.isNotBlank() }
                .orEmpty()
        }

        val resolvedGameArgs = if (rawGameArgs.isNotEmpty()) {
            rawGameArgs.map { replacePlaceholders(it, placeholders) }
        } else {
            listOf(
                "--username", account.username,
                "--version", effectiveJson.id,
                "--gameDir", effectiveGameDir.absolutePath,
                "--assetsDir", assetsDir.absolutePath,
                "--assetIndex", assetIndexId,
                "--uuid", account.uuid.replace("-", ""),
                "--accessToken", accessToken,
                "--userType", if (account.type == AccountType.MICROSOFT) "msa" else "legacy",
                "--versionType", effectiveJson.type
            )
        }

        return ParsedMinecraftLaunchSpec(
            versionId = effectiveJson.id,
            mainClass = effectiveJson.mainClass.ifBlank { "net.minecraft.client.main.Main" },
            assetIndexId = assetIndexId,
            libraryPaths = libraryFiles,
            clientJarPath = clientJar.absolutePath,
            classpath = classpath,
            jvmArguments = resolvedJvmArgs,
            gameArguments = resolvedGameArgs
        )
    }

    private fun resolveInheritance(
        child: MojangVersionJson,
        minecraftBaseDir: File
    ): MojangVersionJson {
        val parentId = child.inheritsFrom?.takeIf { it.isNotBlank() } ?: return child
        val parentDir = resolveSafely(File(minecraftBaseDir, "versions"), parentId)
        val parentFile = File(parentDir, "$parentId.json")
        if (!parentFile.exists()) return child

        val parent = parseVersionJson(parentFile.readText())
        val mergedLibraries = child.libraries + parent.libraries
        val mergedGameArgs = parent.arguments?.game.orEmpty() + child.arguments?.game.orEmpty()
        val mergedJvmArgs = parent.arguments?.jvm.orEmpty() + child.arguments?.jvm.orEmpty()

        return child.copy(
            mainClass = child.mainClass.ifBlank { parent.mainClass },
            assetIndex = child.assetIndex ?: parent.assetIndex,
            assets = child.assets ?: parent.assets,
            downloads = child.downloads ?: parent.downloads,
            libraries = mergedLibraries,
            arguments = MojangArgumentsDto(
                game = mergedGameArgs,
                jvm = mergedJvmArgs
            ),
            minecraftArguments = child.minecraftArguments ?: parent.minecraftArguments,
            javaVersion = child.javaVersion ?: parent.javaVersion
        )
    }

    /**
     * `group:artifact:version[:classifier]` Maven koordinatını dosya yoluna dönüştürür.
     */
    fun mavenCoordinateToPath(coordinate: String): String {
        val parts = coordinate.split(":")
        if (parts.size < 3) return ""
        val groupPath = parts[0].replace('.', '/')
        val artifact = parts[1]
        val version = parts[2]
        val classifier = parts.getOrNull(3)?.takeIf { it.isNotBlank() }
        val fileName = if (classifier != null) {
            "$artifact-$version-$classifier.jar"
        } else {
            "$artifact-$version.jar"
        }
        return "$groupPath/$artifact/$version/$fileName"
    }

    fun resolveSafely(baseDir: File, relativePath: String): File {
        val clean = relativePath.trimStart('/')
        val resolved = File(baseDir, clean).canonicalFile
        val baseCanonical = baseDir.canonicalPath
        if (resolved.path != baseCanonical && !resolved.path.startsWith(baseCanonical + File.separator)) {
            throw SecurityException("Güvensiz dosya yolu engellendi: $relativePath")
        }
        return resolved
    }

    private fun extractArguments(elements: List<JsonElement>): List<String> {
        val result = mutableListOf<String>()
        for (element in elements) {
            when (element) {
                is JsonPrimitive -> element.contentOrNull?.let { result.add(it) }
                is JsonObject -> {
                    val rulesJson = element["rules"]
                    if (rulesJson == null || shouldApplyRules(rulesJson)) {
                        when (val valueElem = element["value"]) {
                            is JsonPrimitive -> valueElem.contentOrNull?.let { result.add(it) }
                            is JsonArray -> valueElem.forEach { item ->
                                (item as? JsonPrimitive)?.contentOrNull?.let { result.add(it) }
                            }
                            else -> Unit
                        }
                    }
                }
                else -> Unit
            }
        }
        return result
    }

    private fun shouldApplyRules(rulesElement: JsonElement): Boolean {
        val array = rulesElement as? JsonArray ?: return true
        var allowed = false
        for (item in array) {
            val obj = item as? JsonObject ?: continue
            val action = obj["action"]?.jsonPrimitive?.contentOrNull ?: "allow"
            val hasFeatures = obj.containsKey("features")
            if (hasFeatures) continue // Demo / quickplay gibi özel feature bayraklarını varsayılan dışı bırak

            val osObj = obj["os"] as? JsonObject
            val osName = osObj?.get("name")?.jsonPrimitive?.contentOrNull
            val matchesLinux = osName == null || osName.equals("linux", ignoreCase = true)
            if (matchesLinux) {
                allowed = action == "allow"
            }
        }
        return allowed
    }

    private fun replacePlaceholders(raw: String, placeholders: Map<String, String>): String {
        var current = raw
        placeholders.forEach { (key, value) ->
            if (current.contains(key)) {
                current = current.replace(key, value)
            }
        }
        return current
    }
}
