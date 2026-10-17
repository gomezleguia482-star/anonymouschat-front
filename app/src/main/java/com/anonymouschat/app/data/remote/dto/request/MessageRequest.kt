package com.anonymouschat.app.data.remote.dto.request

data class SendMessageRequest(
    val recipientAddress: String,
    val encryptedEnvelope: String // base64-encoded ciphertext bytes
)

data class AcknowledgeMessagesRequest(
    val queuedMessageIds: List<Long>
)