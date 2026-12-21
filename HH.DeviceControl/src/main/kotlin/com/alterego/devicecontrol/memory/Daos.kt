package com.alterego.devicecontrol.memory

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface KnownAppDao {
    @Upsert
    suspend fun upsert(app: KnownApp)

    @Query("SELECT * FROM known_apps WHERE packageName = :packageName")
    suspend fun find(packageName: String): KnownApp?

    /** Résout un nom en langage courant ("whatsapp", "insta") vers l'app connue correspondante. */
    @Query("""
        SELECT * FROM known_apps
        WHERE displayName LIKE '%' || :query || '%' OR aliasesJson LIKE '%' || :query || '%'
    """)
    suspend fun search(query: String): List<KnownApp>

    @Query("SELECT * FROM known_apps ORDER BY lastUsedAt DESC LIMIT :limit")
    suspend fun recent(limit: Int = 10): List<KnownApp>
}

@Dao
interface UiHintDao {
    @Upsert
    suspend fun upsert(hint: UiHint)

    @Query("SELECT * FROM ui_hints WHERE packageName = :packageName AND screenKey = :screenKey")
    suspend fun forScreen(packageName: String, screenKey: String): List<UiHint>

    @Query("UPDATE ui_hints SET confirmedCount = confirmedCount + 1, lastConfirmedAt = :now WHERE id = :id")
    suspend fun markConfirmed(id: Long, now: Long)
}

@Dao
interface TaskDao {
    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Query("UPDATE tasks SET status = :status, completedAt = :completedAt, resultSummary = :resultSummary WHERE id = :id")
    suspend fun complete(id: Long, status: String, completedAt: Long, resultSummary: String?)

    @Query("SELECT * FROM tasks WHERE status IN ('pending', 'in_progress') ORDER BY createdAt DESC")
    suspend fun unfinished(): List<TaskEntity>

    @Query("SELECT * FROM tasks ORDER BY createdAt DESC LIMIT :limit")
    suspend fun recent(limit: Int = 20): List<TaskEntity>
}

@Dao
interface TaskStepDao {
    @Insert
    suspend fun insert(step: TaskStep)

    @Query("SELECT * FROM task_steps WHERE taskId = :taskId ORDER BY createdAt ASC")
    suspend fun forTask(taskId: Long): List<TaskStep>
}

@Dao
interface ConversationDao {
    @Insert
    suspend fun insert(turn: ConversationTurn)

    @Query("SELECT * FROM conversation_turns ORDER BY createdAt DESC LIMIT :limit")
    suspend fun recent(limit: Int = 20): List<ConversationTurn>

    /** Fenêtre glissante : la mémoire ne doit pas grossir sans fin sur un téléphone. */
    @Query("""
        DELETE FROM conversation_turns
        WHERE id NOT IN (SELECT id FROM conversation_turns ORDER BY createdAt DESC LIMIT :keep)
    """)
    suspend fun pruneKeepingLast(keep: Int = 200)
}

@Dao
interface PreferenceDao {
    @Upsert
    suspend fun upsert(preference: Preference)

    @Query("SELECT * FROM preferences WHERE key = :key")
    suspend fun get(key: String): Preference?

    @Query("SELECT * FROM preferences")
    suspend fun all(): List<Preference>
}

@Dao
interface ContactDao {
    @Upsert
    suspend fun upsert(contact: Contact)

    @Query("""
        SELECT * FROM contacts
        WHERE packageName = :packageName
          AND (displayName LIKE '%' || :query || '%' OR alias LIKE '%' || :query || '%')
    """)
    suspend fun search(packageName: String, query: String): List<Contact>
}
