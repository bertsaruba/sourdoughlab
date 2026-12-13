package com.sourdoughlab

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.sourdoughlab.ai.AiCoach
import com.sourdoughlab.ai.AliquotVision
import com.sourdoughlab.ai.BakeExtractor
import com.sourdoughlab.ai.ChatService
import com.sourdoughlab.ai.ClaudeClient
import com.sourdoughlab.ai.IgPostGenerator
import com.sourdoughlab.data.db.SourdoughDatabase
import com.sourdoughlab.data.db.entity.BakePrefill
import com.sourdoughlab.data.repo.BakeRepository
import com.sourdoughlab.data.repo.ChatRepository
import com.sourdoughlab.data.repo.StarterRepository

/**
 * Owns the Room database and repository singletons.
 * Plain manual DI — small enough that Hilt would be overkill for the MVP.
 */
class SourdoughLabApp : Application() {

    val database: SourdoughDatabase by lazy { SourdoughDatabase.create(this) }

    override fun onCreate() {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch { chatRepository.migrateDefaultTitles() }
    }

    val bakeRepository: BakeRepository by lazy { BakeRepository(database.bakeDao()) }
    val starterRepository: StarterRepository by lazy { StarterRepository(database.starterDao()) }
    val chatRepository: ChatRepository by lazy { ChatRepository(database.chatDao()) }

    private val claudeClient by lazy { ClaudeClient() }
    val igPostGenerator: IgPostGenerator by lazy { IgPostGenerator(claudeClient) }
    val aiCoach: AiCoach by lazy { AiCoach(claudeClient) }
    val aliquotVision: AliquotVision by lazy { AliquotVision(claudeClient) }
    val bakeExtractor: BakeExtractor by lazy { BakeExtractor(claudeClient) }
    // Opus 4.7 for the chat surface — deeper for multi-turn troubleshooting.
    val chatService: ChatService by lazy {
        ChatService(ClaudeClient(model = ClaudeClient.OPUS_MODEL))
    }

    /** Pending bake pre-fill from "Extract to bake" in chat. Consumed once by BakeFormViewModel. */
    var pendingBakePrefill: BakePrefill? = null
}
