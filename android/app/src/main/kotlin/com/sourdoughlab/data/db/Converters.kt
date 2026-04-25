package com.sourdoughlab.data.db

import androidx.room.TypeConverter
import com.sourdoughlab.data.db.entity.FlourEntry
import com.sourdoughlab.data.db.entity.StarterType
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class Converters {
    @TypeConverter fun starterToString(s: StarterType): String = s.name
    @TypeConverter fun stringToStarter(s: String): StarterType = StarterType.valueOf(s)

    private val flourAdapter by lazy {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        moshi.adapter<List<FlourEntry>>(
            Types.newParameterizedType(List::class.java, FlourEntry::class.java)
        )
    }

    @TypeConverter
    fun flourListToJson(list: List<FlourEntry>?): String? = list?.let { flourAdapter.toJson(it) }

    @TypeConverter
    fun jsonToFlourList(json: String?): List<FlourEntry>? = json?.let { flourAdapter.fromJson(it) }
}
