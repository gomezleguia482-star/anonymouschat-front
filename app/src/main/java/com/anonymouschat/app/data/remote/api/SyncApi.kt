package com.anonymouschat.app.data.remote.api

import retrofit2.http.Body
import retrofit2.http.POST

/**
 * The ONLY HTTP call left in the whole messaging flow. Called once,
 * right when the app unlocks and is about to open the WebSocket --
 * drains whatever accumulated in Redis while offline. Each returned
 * String is a raw base64 encryptedEnvelope (same shape as what used
 * to travel inside PendingMessageDto -- no queuedMessageId/ack
 * concept anymore, since Redis's drain is atomic delete-on-read).
 *
 * BUGFIX: this used to be a bare GET, and the backend keyed the
 * drain by the authenticated accountId. That never matched anything
 * -- messages are enqueued under "queue:" + address (mySessionId or
 * an OPK hash), never under an accountId, because the server isn't
 * supposed to know which address belongs to which account (sealed
 * sender). This endpoint returned an empty list from day one.
 *
 * Now the client sends the full list of its own addresses --
 * everything it knows locally that it should be listening on. See
 * KeyManager.buildAddressesToDrain() for how that list is built.
 */
interface SyncApi {
    @POST("anonymouschat/sync/queue")
    suspend fun drainQueue(@Body request: SyncQueueRequestDto): List<String>
}

data class SyncQueueRequestDto(
    val addresses: List<String>
)