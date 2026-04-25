package com.sourdoughlab.data.repo

import com.sourdoughlab.data.db.dao.BakeDao
import com.sourdoughlab.data.db.entity.AliquotReadingEntity
import com.sourdoughlab.data.db.entity.BakeEntity
import kotlinx.coroutines.flow.Flow

class BakeRepository(private val dao: BakeDao) {

    fun bakes(): Flow<List<BakeEntity>> = dao.observeAll()

    fun bake(id: Long): Flow<BakeEntity?> = dao.observe(id)

    fun aliquotReadings(bakeId: Long): Flow<List<AliquotReadingEntity>> = dao.observeReadings(bakeId)

    suspend fun nextBakeNumber(): Int = dao.maxBakeNumber() + 1

    suspend fun insert(bake: BakeEntity): Long = dao.insert(bake)

    suspend fun update(bake: BakeEntity) = dao.update(bake)

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun addReading(reading: AliquotReadingEntity): Long = dao.insertReading(reading)

    suspend fun updateReading(reading: AliquotReadingEntity) = dao.updateReading(reading)

    suspend fun deleteReading(id: Long) = dao.deleteReading(id)
}
