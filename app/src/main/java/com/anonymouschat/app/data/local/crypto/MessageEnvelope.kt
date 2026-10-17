package com.anonymouschat.app.data.local.crypto

import com.google.gson.Gson

/**
 * What actually travels inside message_queue.encrypted_envelope / the
 * live socket delivery. The server only ever sees this struct's
 * serialized bytes -- it never decrypts ciphertext.
 *
 * SEALED SENDER FIX: FirstMessage no longer carries senderAccountId
 * as a plaintext field. senderAccountId now lives INSIDE the
 * encrypted ciphertext (see KeyManager's inner
 * FirstMessageInnerPayload), only recoverable by the recipient after
 * a successful X3DH decrypt.
 *
 * senderIdentityKeyPublic/senderEphemeralKeyPublic MUST stay in the
 * clear -- hard mathematical requirement of X3DH.
 *
 * ROUTING FIX: NormalMessage now carries a `sessionId` -- a SHA-256
 * hash of the X3DH sharedSecret, derived independently by BOTH sides
 * once each computes that same shared secret. It's a stable, opaque
 * tag for "this conversation" that never changes across ratchet
 * turns (unlike senderRatchetPublicKey, which rotates). It reveals
 * NOTHING about identity -- it's not reversible to accountId or to
 * any public key -- but it lets the recipient look up which local
 * session/contact a message belongs to with a single indexed query
 * instead of looping through every known contact trying to decrypt.
 */
sealed class MessageEnvelope {

    abstract fun toJson(): String

    data class FirstMessage(
        val type: String = "FIRST_MESSAGE",
        val senderIdentityKeyPublic: String,
        val senderEphemeralKeyPublic: String,
        val oneTimePrekeyIdUsed: Int?,
        val ciphertext: String
    ) : MessageEnvelope() {
        override fun toJson(): String = Gson().toJson(this)
    }

    /**
     * Every message after the first. senderRatchetPublicKey is still
     * required for the DH ratchet math itself, but is NO LONGER used
     * for routing (it rotates, so it can't be looked up ahead of
     * time -- that was the whole bug). sessionId is the stable
     * routing key instead.
     */
    data class NormalMessage(
        val type: String = "NORMAL_MESSAGE",
        val sessionId: String,
        val senderRatchetPublicKey: String,
        val messageNumber: Int,
        val ciphertext: String
    ) : MessageEnvelope() {
        override fun toJson(): String = Gson().toJson(this)
    }

    companion object {
        fun fromJson(json: String): MessageEnvelope? {
            return try {
                val typeField = Gson().fromJson(json, Map::class.java)["type"] as? String
                when (typeField) {
                    "FIRST_MESSAGE" -> Gson().fromJson(json, FirstMessage::class.java)
                    "NORMAL_MESSAGE" -> Gson().fromJson(json, NormalMessage::class.java)
                    else -> null
                }
            } catch (e: Exception) {
                null
            }
        }
    }
}