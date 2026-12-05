package com.riven.amethyst.data.repository

import com.riven.amethyst.data.dao.InstanceDao
import com.riven.amethyst.data.entity.InstanceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class InstanceRepository(private val dao: InstanceDao) {

    suspend fun create(instance: InstanceEntity) {
        dao.insert(instance)
    }

    suspend fun createAll(instances: List<InstanceEntity>) {
        dao.insertAll(instances)
    }

    suspend fun update(instance: InstanceEntity) {
        dao.update(instance)
    }

    suspend fun delete(id: String) {
        dao.delete(id)
    }

    suspend fun getById(id: String): InstanceEntity? {
        return dao.getById(id)
    }

    fun getAllVisible(): Flow<List<InstanceEntity>> {
        return dao.getAllVisible()
    }

    fun getAll(): Flow<List<InstanceEntity>> {
        return dao.getAll()
    }

    fun getFavorites(): Flow<List<InstanceEntity>> {
        return dao.getFavorites()
    }

    suspend fun getCount(): Int {
        return dao.getCount()
    }

    suspend fun updatePlayStats(id: String, timestamp: Long, playTime: Long) {
        dao.updatePlayStats(id, timestamp, playTime)
    }

    suspend fun updateModCount(id: String, count: Int) {
        dao.updateModCount(id, count)
    }

    suspend fun updateResourcePackCount(id: String, count: Int) {
        dao.updateResourcePackCount(id, count)
    }

    suspend fun updateShaderCount(id: String, count: Int) {
        dao.updateShaderCount(id, count)
    }

    suspend fun updateWorldCount(id: String, count: Int) {
        dao.updateWorldCount(id, count)
    }

    suspend fun updateServers(id: String, json: String) {
        dao.updateServers(id, json)
    }

    suspend fun getByVersion(version: String): List<InstanceEntity> {
        return dao.getByVersion(version)
    }

    suspend fun getByLoader(loader: String): List<InstanceEntity> {
        return dao.getByLoader(loader)
    }

    // Generate a new unique instance ID (10-char hex)
    fun generateId(): String {
        val random = java.security.SecureRandom()
        val bytes = ByteArray(5)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }
}