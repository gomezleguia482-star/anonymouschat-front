package com.anonymouschat.app.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A batch of this device's own one-time prekeys (OPKs).
 *
 * Each OPK is meant to be embedded in exactly ONE QR/invite link and
 * consumed exactly once. After the corresponding PRIMER_MENSAJE
 * arrives referencing this prekeyId, the private key MUST be wiped
 * (used = true, privateKey cleared) -- reusing an OPK breaks forward
 * secrecy for that exchange.
 *
 * prekeyId is local to this device/account (not globally unique) --
 * it only needs to be unique among this account's own OPKs, since it
 * travels inside the QR alongside the account's own accountId.
 */
@Entity(tableName = "own_one_time_prekeys")
data class OwnOneTimePrekeyEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val accountId: String,
    val prekeyId: Int,

    val privateKey: String,
    val publicKey: String,

    val used: Boolean = false,
    val createdAt: Long
)