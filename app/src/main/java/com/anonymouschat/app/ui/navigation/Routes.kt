// ui/navigation/Routes.kt
package com.anonymouschat.app.ui.navigation

object Routes {

    // Auth (without bottom bar)
    const val WELCOME   = "auth_welcome"
    const val REGISTER  = "auth_register"
    const val ACCOUNT_SELECTOR = "auth_account_selector"
    const val SPLASH = "auth_splash"

    const val SEED_PHRASE = "auth_seed_phrase/{accountId}"
    fun seedPhrase(id: String) = "auth_seed_phrase/$id"

    // Main (with bottom bar)
    const val MESSAGES  = "messages"
    const val CONTACTS  = "contacts"
    const val SETTINGS  = "settings"

    // 🔍 Sub screen: Search (AÑADIR ESTA LÍNEA)
    const val SEARCH    = "search"

    // Sub screen: Chat
    const val CHAT = "chat?conversationId={conversationId}&messageId={messageId}"

    fun chat(id: String, messageId: String? = null): String {
        val safeId = id.toByteArray(Charsets.UTF_8).joinToString("") {
            String.format("%02x", it)
        }
        return if (messageId != null) {
            "chat?conversationId=$safeId&messageId=$messageId"
        } else {
            "chat?conversationId=$safeId"
        }
    }

    fun group(id: String) = "group/$id"

    // QR (sub screen, sin bottom bar)
    const val SHOW_QR = "show_qr/{accountId}"
    fun showQr(id: String) = "show_qr/$id"

    const val SCAN_QR = "scan_qr/{accountId}"
    fun scanQr(id: String) = "scan_qr/$id"
}