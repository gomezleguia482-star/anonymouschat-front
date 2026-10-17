package com.anonymouschat.app.data.remote.dto.response

data class SendMessageResponse(
    val success: Boolean,
    val queuedMessageId: Long
)

data class PendingMessageResponse(
    val queuedMessageId: Long,
    val encryptedEnvelope: String,
    val createdAt: String
)