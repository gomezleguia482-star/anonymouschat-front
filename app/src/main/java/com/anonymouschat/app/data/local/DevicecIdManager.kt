package com.anonymouschat.app.data.local

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.UUID

/**
 * Generates and persists a random deviceId, used ONLY as the rate-limit
 * axis for account creation on the backend (X-Device-Id header).
 *
 * Intentionally NOT tied to ANDROID_ID or any other OS-level identifier.
 * Known accepted trade-off: uninstalling/reinstalling the app resets
 * this id, which resets the backend's registration rate limit too.
 */
object DeviceIdManager {

    private const val PREFS_NAME = "device_identity_prefs"
    private const val KEY_DEVICE_ID = "device_unique_id"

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

    fun getOrCreateDeviceId(context: Context): String {
        val prefs = getPrefs(context)
        val existing = prefs.getString(KEY_DEVICE_ID, null)

        if (existing != null) return existing

        val newId = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_DEVICE_ID, newId).apply()
        return newId
    }
}