package com.sourdoughlab

import android.app.Application
import com.sourdoughlab.data.db.SourdoughDatabase
import com.sourdoughlab.data.repo.BakeRepository
import com.sourdoughlab.data.repo.StarterRepository

/**
 * Owns the Room database and repository singletons.
 * Plain manual DI — small enough that Hilt would be overkill for the MVP.
 */
class SourdoughLabApp : Application() {

    val database: SourdoughDatabase by lazy { SourdoughDatabase.create(this) }

    val bakeRepository: BakeRepository by lazy { BakeRepository(database.bakeDao()) }
    val starterRepository: StarterRepository by lazy { StarterRepository(database.starterDao()) }
}
