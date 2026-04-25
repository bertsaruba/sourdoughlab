package com.sourdoughlab.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.sourdoughlab.data.db.entity.StarterFeedingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StarterDao {

    @Query("SELECT * FROM starter_feedings WHERE starterName = :name ORDER BY timestampMs DESC")
    fun observeFor(name: String = "Vagus"): Flow<List<StarterFeedingEntity>>

    @Query("SELECT * FROM starter_feedings ORDER BY timestampMs DESC LIMIT 1")
    fun observeMostRecent(): Flow<StarterFeedingEntity?>

    @Insert
    suspend fun insert(feeding: StarterFeedingEntity): Long

    @Update
    suspend fun update(feeding: StarterFeedingEntity)

    @Query("DELETE FROM starter_feedings WHERE id = :id")
    suspend fun delete(id: Long)
}
