package com.anonymouschat.app.data.local.crypto

import com.google.gson.Gson
data class InvitePayload(
    val pendingOpkAddress: String,
    val identityKeyPublic: String,
    val signedPrekeyPublic: String,
    val signedPrekeySignature: String,
    val oneTimePrekeyId: Int?,
    val oneTimePrekeyPublic: String?
) {
    fun toJson(): String = Gson().toJson(this)

    companion object {
        fun fromJson(json: String): InvitePayload? = try {
            Gson().fromJson(json, InvitePayload::class.java)
        } catch (e: Exception) {
            null
        }
    }
}