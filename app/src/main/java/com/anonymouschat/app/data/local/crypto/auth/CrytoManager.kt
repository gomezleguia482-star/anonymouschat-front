package com.anonymouschat.app.data.local.crypto.auth

import android.util.Base64
import com.password4j.Argon2Function
import com.password4j.Password
import com.password4j.types.Argon2
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.util.UUID

/**
 * Client-side cryptography for the auth flow.
 *
 * Computes h1 = Argon2id(seedPhrase + pepper), using serverSalt as the
 * EXPLICIT Argon2 salt parameter. This is the ONLY thing that ever
 * leaves the device during register/login -- the seed phrase and the
 * pepper themselves never travel over the network.
 *
 * Uses android.util.Base64 instead of java.util.Base64, since the
 * latter requires API 26+ and this project's minSdk is 24.
 */
object CryptoManager {

    private val secureRandom = SecureRandom()

    private val argon2 = Argon2Function.getInstance(32768, 2, 1, 32, Argon2.ID)

    /**
     * Generates a random UUID (v4) as the account id. Astronomically
     * collision-resistant compared to the old 9-digit number, which
     * is why this migration happened in the first place -- avoids
     * ever having to deal with collisions in production.
     */
    fun generateId(): String {
        return UUID.randomUUID().toString()
    }

    /**
     * Generates a random 256-bit pepper, base64-encoded. NEVER leaves
     * the device -- only used locally as input to h1.
     */
    fun generatePepper(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    /**
     * Returns h1 as the full Argon2 hash string, ready to send to the
     * backend as-is. serverSalt is passed as the explicit Argon2 salt
     * (not concatenated into the hashed text) so the result is
     * deterministic across calls with the same inputs.
     *
     * IMPORTANT: this exact construction (seedPhrase + pepper as the
     * hashed input, serverSalt as the salt) must NEVER change once the
     * app ships.
     */
    suspend fun computeH1(seedPhrase: String, pepper: String, serverSalt: String): String =
        withContext(Dispatchers.Default) {
            val input = seedPhrase + pepper

            Password.hash(input)
                .addSalt(serverSalt)
                .with(argon2)
                .result
        }
}