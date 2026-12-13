package com.sourdoughlab.data.repo

import com.sourdoughlab.data.db.dao.ChatDao
import com.sourdoughlab.data.db.entity.ConversationEntity
import com.sourdoughlab.data.db.entity.MessageEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class ChatRepository(private val dao: ChatDao) {

    fun conversations(): Flow<List<ConversationEntity>> = dao.observeConversations()

    fun conversation(id: Long): Flow<ConversationEntity?> = dao.observeConversation(id)

    fun messages(conversationId: Long): Flow<List<MessageEntity>> = dao.observeMessages(conversationId)

    suspend fun snapshotMessages(conversationId: Long): List<MessageEntity> =
        dao.getMessages(conversationId)

    suspend fun createConversation(
        title: String,
        bakeId: Long? = null,
        starterScope: String? = null,
        contextSummary: String? = null,
    ): Long {
        val now = System.currentTimeMillis()
        return dao.insertConversation(
            ConversationEntity(
                title = title,
                createdMs = now,
                lastMessageMs = now,
                bakeId = bakeId,
                starterScope = starterScope,
                contextSummary = contextSummary,
            )
        )
    }

    /** One-time migration: rename legacy generic titles to include a date. */
    suspend fun migrateDefaultTitles() {
        val fmt = DateTimeFormatter.ofPattern("d MMM", Locale("nl"))
        dao.getAllConversations().forEach { conv ->
            val newTitle = when (conv.title) {
                "New chat" -> {
                    val date = Instant.ofEpochMilli(conv.createdMs)
                        .atZone(ZoneId.systemDefault()).toLocalDate()
                    "Chat · ${date.format(fmt)}"
                }
                "Vagus starter" -> {
                    val date = Instant.ofEpochMilli(conv.createdMs)
                        .atZone(ZoneId.systemDefault()).toLocalDate()
                    "Vagus · ${date.format(fmt)}"
                }
                else -> null
            }
            if (newTitle != null) dao.updateConversation(conv.copy(title = newTitle))
        }
    }

    suspend fun renameConversation(id: Long, title: String) {
        val current = dao.getConversation(id) ?: return
        dao.updateConversation(current.copy(title = title))
    }

    suspend fun deleteConversation(id: Long) = dao.deleteConversation(id)

    suspend fun appendMessage(
        conversationId: Long,
        role: String,
        content: String,
        photoUri: String? = null,
    ): Long {
        val now = System.currentTimeMillis()
        val id = dao.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                role = role,
                content = content,
                photoUri = photoUri,
                timestampMs = now,
            )
        )
        dao.touchConversation(conversationId, now)
        return id
    }

    /** Rollback a persisted message and restore the conversation's prior lastMessageMs. */
    suspend fun rollbackMessage(messageId: Long, conversationId: Long, priorLastMessageMs: Long) {
        dao.deleteMessage(messageId)
        dao.touchConversation(conversationId, priorLastMessageMs)
    }
}
