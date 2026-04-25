package com.sourdoughlab.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sourdoughlab.data.db.entity.AliquotReadingEntity
import com.sourdoughlab.data.db.entity.BakeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BakeDao {

    @Query("SELECT * FROM bakes ORDER BY dateEpochDay DESC, id DESC")
    fun observeAll(): Flow<List<BakeEntity>>

    @Query("SELECT * FROM bakes WHERE id = :id")
    fun observe(id: Long): Flow<BakeEntity?>

    @Query("SELECT * FROM bakes WHERE id = :id")
    suspend fun get(id: Long): BakeEntity?

    @Query("SELECT COALESCE(MAX(bakeNumber), 0) FROM bakes")
    suspend fun maxBakeNumber(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(bake: BakeEntity): Long

    @Update
    suspend fun update(bake: BakeEntity)

    @Query("DELETE FROM bakes WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM aliquot_readings WHERE bakeId = :bakeId ORDER BY timestampMs ASC")
    fun observeReadings(bakeId: Long): Flow<List<AliquotReadingEntity>>

    @Insert
    suspend fun insertReading(reading: AliquotReadingEntity): Long

    @Update
    suspend fun updateReading(reading: AliquotReadingEntity)

    @Query("DELETE FROM aliquot_readings WHERE id = :id")
    suspend fun deleteReading(id: Long)
}
