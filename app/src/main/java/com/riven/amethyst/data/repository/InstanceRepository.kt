package com.riven.amethyst.data.repository

import com.riven.amethyst.data.dao.InstanceDao
import com.riven.amethyst.data.entity.InstanceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class InstanceRepository(private val dao: InstanceDao) {
    suspend fun create(instance: InstanceEntity) { dao.insert(instance) }
    suspend fun createAll(instances: List<InstanceEntity>) { dao.insertAll(instances) }
    suspend fun update(instance: InstanceEntity) { dao.update(instance) }
    suspend fun delete(id: String) { dao.delete(id) }
    suspend fun getById(id: String): InstanceEntity? = dao.getById(id)
    fun getAllVisible(): Flow<List<InstanceEntity>> = dao.getAllVisible()
    fun getAll(): Flow<List<InstanceEntity>> = dao.getAll()
    fun getFavorites(): Flow<List<InstanceEntity>> = dao.getFavorites()
    suspend fun getCount(): Int = dao.getCount()
    suspend fun updatePlayStats(id: String, timestamp: Long, playTime: Long) { dao.updatePlayStats(id, timestamp, playTime) }
    suspend fun updateModCount(id: String, count: Int) { dao.updateModCount(id, count) }
    suspend fun updateResourcePackCount(id: String, count: Int) { dao.updateResourcePackCount(id, count) }
    suspend fun updateShaderCount(id: String, count: Int) { dao.updateShaderCount(id, count) }
    suspend fun updateWorldCount(id: String, count: Int) { dao.updateWorldCount(id, count) }
    suspend fun updateServers(id: String, json: String) { dao.updateServers(id, json) }
    fun generateId(): String {
        val random = java.security.SecureRandom()
        val bytes = ByteArray(5)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }
}