package com.sourdoughlab.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "aliquot_readings",
    foreignKeys = [
        ForeignKey(
            entity = BakeEntity::class,
            parentColumns = ["id"],
            childColumns = ["bakeId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("bakeId")],
)
data class AliquotReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bakeId: Long,
    val timestampMs: Long,
    val risePct: Double,
    val photoUri: String? = null,
    val ambientTempC: Double? = null,
)
