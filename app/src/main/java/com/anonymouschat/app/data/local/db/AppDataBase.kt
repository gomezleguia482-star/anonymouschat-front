package com.anonymouschat.app.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.anonymouschat.app.data.local.db.dao.ChatSessionDao
import com.anonymouschat.app.data.local.db.dao.DecryptedMessageDao
import com.anonymouschat.app.data.local.db.dao.OwnKeysDao
import com.anonymouschat.app.data.local.db.dao.OwnOneTimePrekeyDao
import com.anonymouschat.app.data.local.db.entity.ChatSessionEntity
import com.anonymouschat.app.data.local.db.entity.DecryptedMessageEntity
import com.anonymouschat.app.data.local.db.entity.OwnKeysEntity
import com.anonymouschat.app.data.local.db.entity.OwnOneTimePrekeyEntity

@Database(
    entities = [
        OwnKeysEntity::class,
        OwnOneTimePrekeyEntity::class,
        ChatSessionEntity::class,
        DecryptedMessageEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun ownKeysDao(): OwnKeysDao
    abstract fun ownOneTimePrekeyDao(): OwnOneTimePrekeyDao
    abstract fun chatSessionDao(): ChatSessionDao
    abstract fun decryptedMessageDao(): DecryptedMessageDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "anonymouschat_messaging.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}