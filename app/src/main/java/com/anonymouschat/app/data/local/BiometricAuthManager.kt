package com.anonymouschat.app.data.local

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

object BiometricAuthManager {

    private const val PREFS_NAME = "biometric_notice_prefs"
    private const val KEY_SEEN_PRIVACY_NOTICE = "seen_privacy_notice"
    private const val KEY_SEEN_BIOMETRIC_NOTICE = "seen_biometric_notice"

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

    fun hasSeenPrivacyNotice(context: Context): Boolean =
        try { getPrefs(context).getBoolean(KEY_SEEN_PRIVACY_NOTICE, false) } catch (e: Exception) { false }

    fun markPrivacyNoticeSeen(context: Context) {
        try { getPrefs(context).edit().putBoolean(KEY_SEEN_PRIVACY_NOTICE, true).apply() } catch (e: Exception) { e.printStackTrace() }
    }

    fun hasSeenBiometricNotice(context: Context): Boolean =
        try { getPrefs(context).getBoolean(KEY_SEEN_BIOMETRIC_NOTICE, false) } catch (e: Exception) { false }

    fun markBiometricNoticeSeen(context: Context) {
        try { getPrefs(context).edit().putBoolean(KEY_SEEN_BIOMETRIC_NOTICE, true).apply() } catch (e: Exception) { e.printStackTrace() }
    }

    fun isBiometricAvailable(context: Context): Boolean {
        val biometricManager = BiometricManager.from(context)
        val result = biometricManager.canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "Authentication required",
        subtitle: String = "Use your fingerprint, face, or device PIN to continue",
        onSuccess: () -> Unit,
        onError: (errorCode: Int, errString: String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)

        val biometricPrompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onError(errorCode, errString.toString())  // ← ahora pasa ambos
                }

                override fun onAuthenticationFailed() {
                    // No action needed -- prompt stays open for retry by default.
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
            .build()

        biometricPrompt.authenticate(promptInfo)
    }
}