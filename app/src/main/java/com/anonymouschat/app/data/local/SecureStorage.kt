package com.anonymouschat.app.data.local

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Permanent identity storage.
 *
 * Holds id (UUID, as string) + pepper + username. NEVER cleared on
 * logout -- only cleared when the user explicitly chooses "Delete
 * account", or when the app is uninstalled. Losing this data means
 * the account is permanently and irrecoverably lost; there is no
 * backup or recovery mechanism by design.
 *
 * username is stored ONLY here -- it is never sent to, or known by,
 * the backend.
 */
data class Identity(
    val id: String,
    val pepper: String,
    val username: String
)

object IdentityStorage {
    private const val PREFS_NAME = "identity_prefs"
    private const val KEY_VAULT = "identity_vault"
    private const val KEY_ACTIVE_ID = "active_id"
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

    fun saveIdentity(context: Context, identity: Identity) {
        val prefs = getPrefs(context)
        val vault = getAllIdentities(context).toMutableMap()

        vault[identity.id] = identity

        val json = gson.toJson(vault)
        prefs.edit().putString(KEY_VAULT, json).apply()

        setActiveId(context, identity.id)
    }

    fun getAllIdentities(context: Context): Map<String, Identity> {
        val json = getPrefs(context).getString(KEY_VAULT, null) ?: return emptyMap()
        val type = object : TypeToken<Map<String, Identity>>() {}.type
        return gson.fromJson(json, type) ?: emptyMap()
    }

    fun setActiveId(context: Context, id: String) {
        getPrefs(context).edit().putString(KEY_ACTIVE_ID, id).apply()
    }

    /**
     * Clears the active-id pointer without touching the vault itself.
     * Used on logout -- no identity remains "active" until the user
     * explicitly selects one again (via AccountSelectorScreen) or logs
     * back in.
     */
    fun clearActiveId(context: Context) {
        getPrefs(context).edit().remove(KEY_ACTIVE_ID).apply()
    }

    fun getActiveId(context: Context): String? = getPrefs(context).getString(KEY_ACTIVE_ID, null)

    fun getActiveIdentity(context: Context): Identity? {
        val id = getActiveId(context) ?: return null
        return getAllIdentities(context)[id]
    }

    fun updateUsername(context: Context, id: String, newUsername: String) {
        val prefs = getPrefs(context)
        val vault = getAllIdentities(context).toMutableMap()

        vault[id]?.let { existingIdentity ->
            val updatedIdentity = existingIdentity.copy(username = newUsername)
            vault[id] = updatedIdentity
            val json = gson.toJson(vault)
            prefs.edit().putString(KEY_VAULT, json).apply()
        }
    }

    fun deleteIdentity(context: Context, id: String) {
        val vault = getAllIdentities(context).toMutableMap()
        vault.remove(id)
        val json = gson.toJson(vault)
        getPrefs(context).edit().putString(KEY_VAULT, json).apply()

        if (getActiveId(context) == id) {
            getPrefs(context).edit().remove(KEY_ACTIVE_ID).apply()
        }
    }
}

/**
 * Volatile session storage.
 *
 * Holds ONLY the access token. No refresh token exists -- the access
 * token simply expires on its own (30 min) and the user re-enters
 * their seed phrase or biometrics to start a new session. Cleared
 * entirely on logout. Kept separate from IdentityStorage on purpose --
 * logging out must never touch id/pepper.
 */
object SessionStorage {

    private const val PREFS_NAME = "session_prefs"
    private const val KEY_ACCESS_TOKEN = "access_token"

    private fun getPrefs(context: Context): EncryptedSharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        ) as EncryptedSharedPreferences
    }

    fun saveTokens(context: Context, accessToken: String) {
        try {
            getPrefs(context).edit().putString(KEY_ACCESS_TOKEN, accessToken).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getAccessToken(context: Context): String? = try {
        getPrefs(context).getString(KEY_ACCESS_TOKEN, null)
    } catch (e: Exception) {
        null
    }

    fun hasActiveSession(context: Context): Boolean = getAccessToken(context) != null

    /** Call on logout. Identity (id/pepper/username) is untouched. */
    fun clearSession(context: Context) {
        try {
            getPrefs(context).edit().clear().apply()
        } catch (e: Exception) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        }
    }
}