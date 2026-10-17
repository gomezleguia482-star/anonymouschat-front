package com.anonymouschat.app.data.local.db.entity

/**
 * Result data class for full-text search across messages.
 * Includes [accountId] to guarantee UI navigation stays strictly within
 * the session context of the active account.
 */
data class MessageSearchResultQueryResult(
    val accountId: String,
    val messageId: Long,
    val peerSessionId: String,
    val contactAlias: String?,
    val content: String,
    val isOutgoing: Boolean,
    val timestamp: Long
)