package com.anonymouschat.app.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.anonymouschat.app.data.local.db.entity.DecryptedMessageEntity
import com.anonymouschat.app.data.local.db.entity.MessageSearchResultQueryResult
import kotlinx.coroutines.flow.Flow

@Dao
interface DecryptedMessageDao {

    @Insert
    suspend fun insert(message: DecryptedMessageEntity)

    @Query("""
        SELECT * FROM decrypted_messages 
        WHERE accountId = :accountId AND sessionId = :sessionId 
        ORDER BY timestamp ASC
    """)
    fun observeForSession(accountId: String, sessionId: String): Flow<List<DecryptedMessageEntity>>

    @Query("""
        SELECT * FROM decrypted_messages 
        WHERE accountId = :accountId AND sessionId = :sessionId 
        ORDER BY timestamp DESC 
        LIMIT 1
    """)
    suspend fun getLastMessageForSession(accountId: String, sessionId: String): DecryptedMessageEntity?

    @Query("""
        SELECT COUNT(*) FROM decrypted_messages 
        WHERE accountId = :accountId AND sessionId = :sessionId AND isOutgoing = 0 AND isRead = 0
    """)
    fun observeUnreadCountForSession(accountId: String, sessionId: String): Flow<Int>

    @Query("""
        SELECT COUNT(*) FROM decrypted_messages 
        WHERE accountId = :accountId AND isOutgoing = 0 AND isRead = 0
    """)
    fun observeTotalUnreadCount(accountId: String): Flow<Int>

    @Query("""
        UPDATE decrypted_messages 
        SET isRead = 1 
        WHERE accountId = :accountId AND sessionId = :sessionId AND isOutgoing = 0 AND isRead = 0
    """)
    suspend fun markAllReadForSession(accountId: String, sessionId: String)

    @Query("DELETE FROM decrypted_messages WHERE accountId = :accountId AND sessionId = :sessionId")
    suspend fun deleteAllForSession(accountId: String, sessionId: String)

    @Query("""
        SELECT 
            dm.accountId AS accountId,
            dm.id AS messageId,
            dm.sessionId AS peerSessionId,
            cs.alias AS contactAlias,
            dm.content AS content,
            dm.isOutgoing AS isOutgoing,
            dm.timestamp AS timestamp
        FROM decrypted_messages dm
        INNER JOIN chat_sessions cs 
            ON dm.sessionId = cs.peerSessionId 
            AND dm.accountId = cs.accountId
        WHERE dm.accountId = :accountId 
          AND dm.content LIKE '%' || :query || '%'
        ORDER BY dm.timestamp DESC
    """)
    fun searchMessagesByContent(accountId: String, query: String): Flow<List<MessageSearchResultQueryResult>>

    @Query("""
        SELECT * FROM decrypted_messages 
        WHERE accountId = :accountId AND sessionId = :sessionId 
        ORDER BY timestamp DESC 
        LIMIT 1
    """)
    fun observeLastMessageForSession(accountId: String, sessionId: String): Flow<DecryptedMessageEntity?>

    @Query("DELETE FROM decrypted_messages WHERE accountId = :accountId")
    suspend fun deleteAllForAccount(accountId: String)
}