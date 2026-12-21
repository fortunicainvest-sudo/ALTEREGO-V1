package com.alterego.devicecontrol.memory

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "known_apps")
data class KnownApp(
    @PrimaryKey val packageName: String,
    val displayName: String,
    /** JSON array de synonymes, ex: ["whatsapp","whats app"]. */
    val aliasesJson: String? = null,
    val lastUsedAt: Long? = null,
)

@Entity(
    tableName = "ui_hints",
    foreignKeys = [ForeignKey(
        entity = KnownApp::class,
        parentColumns = ["packageName"], childColumns = ["packageName"],
    )],
    indices = [Index(value = ["packageName", "screenKey", "elementRole"], unique = true)],
)
data class UiHint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    /** Ex: "chat_thread", "compose", "followers_list". */
    val screenKey: String,
    /** Ex: "message_input", "send_button". */
    val elementRole: String,
    val matchClassName: String? = null,
    val matchTextPattern: String? = null,
    val matchResourceId: String? = null,
    val confirmedCount: Int = 0,
    val lastConfirmedAt: Long? = null,
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val description: String,
    /** pending | in_progress | done | failed */
    val status: String = "pending",
    val createdAt: Long,
    val completedAt: Long? = null,
    val resultSummary: String? = null,
)

@Entity(
    tableName = "task_steps",
    foreignKeys = [ForeignKey(entity = TaskEntity::class, parentColumns = ["id"], childColumns = ["taskId"])],
    indices = [Index("taskId")],
)
data class TaskStep(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val toolName: String,
    val argumentsJson: String? = null,
    val resultSummary: String? = null,
    val createdAt: Long,
)

@Entity(tableName = "conversation_turns")
data class ConversationTurn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** "user" | "assistant" */
    val role: String,
    val content: String,
    val createdAt: Long,
)

@Entity(tableName = "preferences")
data class Preference(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAt: Long,
)

@Entity(
    tableName = "contacts",
    foreignKeys = [ForeignKey(entity = KnownApp::class, parentColumns = ["packageName"], childColumns = ["packageName"])],
    indices = [Index(value = ["packageName", "displayName"], unique = true)],
)
data class Contact(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    /** Nom tel qu'affiché dans l'app cible. */
    val displayName: String,
    /** Comment l'utilisateur l'appelle ("Maman"). */
    val alias: String? = null,
    val lastContactedAt: Long? = null,
)
