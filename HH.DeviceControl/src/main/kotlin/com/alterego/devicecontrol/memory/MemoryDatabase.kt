package com.alterego.devicecontrol.memory

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        KnownApp::class, UiHint::class, TaskEntity::class, TaskStep::class,
        ConversationTurn::class, Preference::class, Contact::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class MemoryDatabase : RoomDatabase() {
    abstract fun knownApps(): KnownAppDao
    abstract fun uiHints(): UiHintDao
    abstract fun tasks(): TaskDao
    abstract fun taskSteps(): TaskStepDao
    abstract fun conversation(): ConversationDao
    abstract fun preferences(): PreferenceDao
    abstract fun contacts(): ContactDao

    companion object {
        @Volatile private var instance: MemoryDatabase? = null

        /** Fichier unique "hh-memory.db" dans le stockage privé de l'app — pas de données
         *  utilisateur préremplies à la construction : chaque installation démarre vierge. */
        fun get(context: Context): MemoryDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MemoryDatabase::class.java,
                    "hh-memory.db",
                ).build().also { instance = it }
            }
    }
}
