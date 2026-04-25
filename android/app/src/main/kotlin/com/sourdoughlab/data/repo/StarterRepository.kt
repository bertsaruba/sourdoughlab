package com.sourdoughlab.data.repo

import com.sourdoughlab.data.db.dao.StarterDao
import com.sourdoughlab.data.db.entity.StarterFeedingEntity
import kotlinx.coroutines.flow.Flow

class StarterRepository(private val dao: StarterDao) {
    fun feedings(starterName: String = "Vagus"): Flow<List<StarterFeedingEntity>> =
        dao.observeFor(starterName)

    fun mostRecent(): Flow<StarterFeedingEntity?> = dao.observeMostRecent()

    suspend fun insert(feeding: StarterFeedingEntity): Long = dao.insert(feeding)
    suspend fun update(feeding: StarterFeedingEntity) = dao.update(feeding)
    suspend fun delete(id: Long) = dao.delete(id)
}
