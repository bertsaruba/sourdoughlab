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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    /** Free text, e.g. physical sensations, written at check-in and check-out. */
    val noteBefore: String? = null,
    val noteAfter: String? = null,
    /** Breathing pattern such as `4-4-6-4` for a Vagus Res(e)t session; null for a gong meditation. */
    val pattern: String? = null,
)

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Query("UPDATE sessions SET moodAfter = :mood, noteAfter = :note WHERE id = :id")
    suspend fun checkOut(id: Long, mood: String?, note: String?)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM sessions ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<SessionEntity>>
}

// Any schema change needs an explicit Migration and a version bump: the history must survive upgrades.
@Database(entities = [SessionEntity::class], version = 3, exportSchema = true)
abstract class MeditationDatabase : RoomDatabase() {
    abstract fun sessions(): SessionDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN noteBefore TEXT")
                db.execSQL("ALTER TABLE sessions ADD COLUMN noteAfter TEXT")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN pattern TEXT")
            }
        }

        @Volatile
        private var instance: MeditationDatabase? = null

        fun get(context: Context): MeditationDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                MeditationDatabase::class.java,
                "meditation.db",
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
        }
    }
}
