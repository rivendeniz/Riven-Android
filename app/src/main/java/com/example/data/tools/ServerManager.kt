package com.example.data.tools

import com.example.data.local.db.dao.SavedServerDao
import com.example.data.local.db.entity.SavedServerEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Kayıtlı Minecraft çok oyunculu sunucularını yöneten ve gerçek TCP gecikme (ping)
 * ölçümü yapan servis.
 */
@Singleton
class ServerManager @Inject constructor(
    private val savedServerDao: SavedServerDao
) {

    fun observeServers(): Flow<List<SavedServerEntity>> = savedServerDao.observeServers()

    suspend fun addOrUpdateServer(
        name: String,
        rawAddress: String,
        preferredVersion: String = ""
    ): Result<SavedServerEntity> = runCatching {
        val cleaned = rawAddress.trim()
        require(cleaned.isNotBlank()) { "Sunucu adresi boş olamaz." }
        val parts = cleaned.split(":")
        val host = parts[0].trim()
        val port = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 65535) ?: 25565
        require(host.isNotBlank()) { "Geçerli bir alan adı veya IP adresi girin." }

        val entity = SavedServerEntity(
            id = UUID.randomUUID().toString().take(12),
            name = name.trim().ifBlank { host },
            address = host,
            port = port,
            preferredVersion = preferredVersion.trim()
        )
        savedServerDao.upsertServer(entity)
        entity
    }

    suspend fun deleteServer(serverId: String) {
        savedServerDao.deleteServer(serverId)
    }

    suspend fun pingServer(server: SavedServerEntity): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val startNs = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(server.address, server.port), 3500)
            }
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            savedServerDao.updatePing(server.id, elapsedMs, System.currentTimeMillis())
            elapsedMs
        }.onFailure {
            savedServerDao.updatePing(server.id, -1L, System.currentTimeMillis())
        }
    }
}
