package com.anonymouschat.app.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.anonymouschat.app.data.local.db.entity.ChatSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatSessionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: ChatSessionEntity)

    @Update
    suspend fun update(session: ChatSessionEntity)

    @Query("SELECT * FROM chat_sessions WHERE accountId = :accountId AND peerSessionId = :peerSessionId LIMIT 1")
    suspend fun getByPeerSessionId(accountId: String, peerSessionId: String): ChatSessionEntity?

    @Query("SELECT * FROM chat_sessions WHERE accountId = :accountId AND mySessionId = :mySessionId LIMIT 1")
    suspend fun getByMySessionId(accountId: String, mySessionId: String): ChatSessionEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM chat_sessions WHERE accountId = :accountId AND peerSessionId = :peerSessionId)")
    suspend fun exists(accountId: String, peerSessionId: String): Boolean

    @Query("""
        SELECT DISTINCT cs.* FROM chat_sessions cs
        LEFT JOIN decrypted_messages dm 
            ON cs.peerSessionId = dm.sessionId 
            AND cs.accountId = dm.accountId
        WHERE cs.accountId = :accountId
        ORDER BY cs.updatedAt DESC
    """)
    fun observeActiveSessionsWithMessages(accountId: String): Flow<List<ChatSessionEntity>>

    @Query("""
        SELECT DISTINCT cs.* FROM chat_sessions cs
        INNER JOIN decrypted_messages dm 
            ON cs.peerSessionId = dm.sessionId 
            AND cs.accountId = dm.accountId
        WHERE cs.accountId = :accountId AND cs.isFavorite = 1 AND cs.isBlocked = 0
        ORDER BY cs.updatedAt DESC
    """)
    fun observeFavoriteSessionsWithMessages(accountId: String): Flow<List<ChatSessionEntity>>

    @Query("""
        SELECT * FROM chat_sessions 
        WHERE accountId = :accountId 
        ORDER BY CASE WHEN alias IS NULL OR alias = '' THEN 1 ELSE 0 END, alias ASC, createdAt DESC
    """)
    fun getAllAsFlow(accountId: String): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions WHERE accountId = :accountId AND isFavorite = 1 ORDER BY alias ASC")
    fun observeFavoriteContacts(accountId: String): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions WHERE accountId = :accountId AND isBlocked = 1 ORDER BY updatedAt DESC")
    fun observeBlockedSessions(accountId: String): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions WHERE accountId = :accountId")
    suspend fun getAll(accountId: String): List<ChatSessionEntity>

    @Query("UPDATE chat_sessions SET isFavorite = :isFavorite WHERE accountId = :accountId AND peerSessionId = :peerSessionId")
    suspend fun updateFavoriteState(accountId: String, peerSessionId: String, isFavorite: Boolean)

    @Query("""
        UPDATE chat_sessions 
        SET isBlocked = :isBlocked,
            isFavorite = CASE WHEN :isBlocked = 1 THEN 0 ELSE isFavorite END
        WHERE accountId = :accountId AND peerSessionId = :peerSessionId
    """)
    suspend fun updateBlockedState(accountId: String, peerSessionId: String, isBlocked: Boolean)

    @Query("UPDATE chat_sessions SET updatedAt = :timestamp WHERE accountId = :accountId AND peerSessionId = :peerSessionId")
    suspend fun updateLastActivity(accountId: String, peerSessionId: String, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM chat_sessions WHERE accountId = :accountId AND peerSessionId = :peerSessionId")
    suspend fun deleteByPeerSessionId(accountId: String, peerSessionId: String)

    @Query("""
        SELECT * FROM chat_sessions 
        WHERE accountId = :accountId 
          AND alias IS NOT NULL 
          AND TRIM(alias) != '' 
          AND alias LIKE '%' || :query || '%'
        ORDER BY alias ASC
    """)
    fun searchByAlias(accountId: String, query: String): Flow<List<ChatSessionEntity>>

    @Query("DELETE FROM chat_sessions WHERE accountId = :accountId")
    suspend fun deleteAllForAccount(accountId: String)
}