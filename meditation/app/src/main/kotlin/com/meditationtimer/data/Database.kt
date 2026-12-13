package com.meditationtimer.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Epoch millis of the opening gong. */
    val startedAt: Long,
    val plannedMinutes: Int,
    val meditatedSeconds: Int,
    /** False when the session was ended early. */
    val completed: Boolean,
    val moodBefore: String,
    val moodAfter: String? = null,
)

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Query("UPDATE sessions SET moodAfter = :mood WHERE id = :id")
    suspend fun setMoodAfter(id: Long, mood: String)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM sessions ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<SessionEntity>>
}

// Any schema change needs an explicit Migration and a version bump: the history must survive upgrades.
@Database(entities = [SessionEntity::class], version = 1, exportSchema = true)
abstract class MeditationDatabase : RoomDatabase() {
    abstract fun sessions(): SessionDao

    companion object {
        @Volatile
        private var instance: MeditationDatabase? = null

        fun get(context: Context): MeditationDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                MeditationDatabase::class.java,
                "meditation.db",
            ).build().also { instance = it }
        }
    }
}
