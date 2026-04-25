package com.sourdoughlab.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class SourdoughDatabase : RoomDatabase() {
    abstract fun bakeDao(): BakeDao
    abstract fun starterDao(): StarterDao

    companion object {
        // v2 adds bulk/bake durations, oven temp, dutch oven flag, shape method.
        // ALTER TABLE keeps existing bake rows intact.
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bakes ADD COLUMN bulkMinutes INTEGER")
                db.execSQL("ALTER TABLE bakes ADD COLUMN shapeMethod TEXT")
                db.execSQL("ALTER TABLE bakes ADD COLUMN bakeMinutes INTEGER")
                db.execSQL("ALTER TABLE bakes ADD COLUMN ovenTempC INTEGER")
                db.execSQL("ALTER TABLE bakes ADD COLUMN dutchOven INTEGER")
            }
        }

        // v3 adds structured per-flour-type breakdown stored as JSON.
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bakes ADD COLUMN flourBreakdown TEXT")
            }
        }

        fun create(context: Context): SourdoughDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                SourdoughDatabase::class.java,
                "sourdoughlab.db",
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
