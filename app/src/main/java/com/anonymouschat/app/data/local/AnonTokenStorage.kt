package com.anonymouschat.app.data.local

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Pool de tokens anónimos ya desciegados y verificados, listos para
 * usarse UNA vez cada uno como credencial de conexión al WebSocket --
 * en vez del JWT. Mismo patrón que el pool de OPKs en KeyManager:
 * se genera en lote, se consume de a uno, se repone cuando queda bajo.
 *
 * Sesión-scoped, no identidad-scoped: se limpia en logout junto con
 * SessionStorage (un token anónimo sin JWT detrás para reponerlo no
 * sirve de nada).
 */
data class AnonToken(
    val token: String,      // T en base64 -- esto es lo que se manda al conectar
    val signature: String,  // firma desciegada en base64 -- prueba que el server la firmó
    val modulusN: String,   // n usado, para poder verificar/loguear
    val keyEpoch: Long
)

object AnonTokenStorage {
    private const val PREFS_NAME = "anon_token_prefs"
    private const val KEY_POOL = "anon_token_pool"
    private val gson = Gson()

    private fun getPrefs(context: Context): EncryptedSharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context, PREFS_NAME, masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        ) as EncryptedSharedPreferences
    }

    fun getPool(context: Context): List<AnonToken> {
        val json = getPrefs(context).getString(KEY_POOL, null) ?: return emptyList()
        val type = object : TypeToken<List<AnonToken>>() {}.type
        return gson.fromJson(json, type) ?: emptyList()
    }

    fun addToPool(context: Context, tokens: List<AnonToken>) {
        val current = getPool(context).toMutableList()
        current.addAll(tokens)
        savePool(context, current)
    }

    /** Saca UN token del pool (single-use) y lo elimina. Null si no hay ninguno disponible. */
    fun takeOne(context: Context): AnonToken? {
        val current = getPool(context).toMutableList()
        val next = current.removeFirstOrNull() ?: return null
        savePool(context, current)
        return next
    }

    fun count(context: Context): Int = getPool(context).size

    private fun savePool(context: Context, pool: List<AnonToken>) {
        getPrefs(context).edit().putString(KEY_POOL, gson.toJson(pool)).apply()
    }

    /** Llamar en logout -- sin JWT vivo, un pool de tokens anónimos huérfano no sirve. */
    fun clear(context: Context) {
        getPrefs(context).edit().clear().apply()
    }
}