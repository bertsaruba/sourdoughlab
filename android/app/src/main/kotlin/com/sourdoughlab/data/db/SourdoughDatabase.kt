package com.sourdoughlab.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.sourdoughlab.data.db.dao.BakeDao
import com.sourdoughlab.data.db.dao.StarterDao
import com.sourdoughlab.data.db.entity.AliquotReadingEntity
import com.sourdoughlab.data.db.entity.BakeEntity
import com.sourdoughlab.data.db.entity.StarterFeedingEntity

@Database(
    entities = [
        BakeEntity::class,
        AliquotReadingEntity::class,
        StarterFeedingEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class SourdoughDatabase : RoomDatabase() {
    abstract fun bakeDao(): BakeDao
    abstract fun starterDao(): StarterDao

    companion object {
        fun create(context: Context): SourdoughDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                SourdoughDatabase::class.java,
                "sourdoughlab.db",
            )
                .fallbackToDestructiveMigration() // pre-1.0 — swap for proper migrations before release
                .build()
    }
}
