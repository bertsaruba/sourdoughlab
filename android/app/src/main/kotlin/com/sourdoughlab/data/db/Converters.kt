package com.sourdoughlab.data.db

import androidx.room.TypeConverter
import com.sourdoughlab.data.db.entity.StarterType

class Converters {
    @TypeConverter fun starterToString(s: StarterType): String = s.name
    @TypeConverter fun stringToStarter(s: String): StarterType = StarterType.valueOf(s)
}
