package com.anonymouschat.app.data.local.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Plaintext message history, stored ONLY after successful decryption.
 * Separate from ChatSessionEntity on purpose -- that table holds
 * cryptographic STATE (keys, counters), this one holds the actual
 * conversation content the UI renders.
 *
 * ARCHITECTURE UPDATE: Multi-Account isolation enabled. Linked directly to
 * ChatSessionEntity via [accountId] and [sessionId] (peerSessionId).
 */
@Entity(
    tableName = "decrypted_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSessionEntity::class,
            parentColumns = ["accountId", "peerSessionId"],
            childColumns = ["accountId", "sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["accountId", "sessionId"])
    ]
)
data class DecryptedMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val accountId: String,
    val sessionId: String,
    val content: String,
    val isOutgoing: Boolean,
    val isRead: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)