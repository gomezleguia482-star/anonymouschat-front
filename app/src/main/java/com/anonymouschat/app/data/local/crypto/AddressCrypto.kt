package com.anonymouschat.app.data.local.crypto

import android.util.Base64
import java.security.MessageDigest

/**
 * Funciones de derivación de direcciones de ruteo, compartidas entre
 * KeyManager (que decide QUÉ dirección usar al armar/recibir
 * mensajes) y MessageSocketManager (que decide A QUÉ direcciones
 * suscribirse en el WebSocket). Viven acá aparte para que
 * MessageSocketManager no tenga que instanciar KeyManager completo
 * solo para calcular un hash.
 */
object AddressCrypto {

    /**
     * Dirección PERMANENTE de una conversación ya establecida, con
     * separación de rol -- ver KeyManager.deriveSessionId para el
     * razonamiento completo de por qué la sal de rol es necesaria
     * (evita que ambos lados escuchen la misma dirección).
     */
    fun deriveSessionId(sharedSecret: ByteArray, role: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(sharedSecret + role.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }

    /**
     * Dirección TEMPORAL de un one-time-prekey todavía sin usar. No
     * necesita sal de rol -- el OPK público en sí ya es único por
     * invitación (un QR = un OPK), y solo su DUEÑO (quien lo generó)
     * lo escucha. Quien escanea el QR (A) solo lo usa para MANDAR una
     * vez, nunca para escuchar -- la asimetría es automática acá, sin
     * necesidad de roles explícitos.
     */
    fun deriveOpkAddress(opkPublicKeyBase64: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(opkPublicKeyBase64.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }
}