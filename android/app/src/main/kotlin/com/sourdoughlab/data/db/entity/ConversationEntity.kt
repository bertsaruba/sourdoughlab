package com.sourdoughlab.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One persistent chat thread. The conversation can be tied to a specific bake
 * (so its recipe + readings are auto-injected as context), to the Vagus
 * starter, or freeform.
 *
 * [contextSummary] is a snapshot captured when the conversation is created —
 * we inject it once as the opening user/system context rather than re-paying
 * tokens to refresh it on every turn.
 */
@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdMs: Long,
    val lastMessageMs: Long,
    val bakeId: Long? = null,
    val starterScope: String? = null, // e.g. "Vagus" — null means no starter context
    val contextSummary: String? = null,
)
