package com.meditationtimer.data

/** Check-in / check-out feeling. Stored in the database by [name], so don't rename entries. */
enum class Mood(val label: String) {
    RELAXED("Relaxed"),
    TENSE("Tense"),
    OVERDRIVE("Nervous overdrive");

    companion object {
        fun fromName(name: String?): Mood? = entries.firstOrNull { it.name == name }
    }
}
