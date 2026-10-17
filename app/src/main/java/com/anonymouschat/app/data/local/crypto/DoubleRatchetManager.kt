package com.anonymouschat.app.data.local.crypto

import android.util.Base64
import org.whispersystems.curve25519.Curve25519

/**
 * Gestor del algoritmo Double Ratchet (estilo Protocolo Signal).
 *
 * Se construye sobre el secreto compartido inicial generado por [X3DHManager]
 * y utiliza la función de derivación de claves HKDF provista por [KdfUtils].
 *
 * Maneja dos tipos de avances o "trinquete" (Ratchet Steps):
 *  1. Trinquete Asimétrico (DH Ratchet): Se ejecuta una vez por "turno" en la conversación
 *     (cuando la clave pública del trinquete remoto cambia). Deriva una nueva [rootKey]
 *     y una nueva [chainKey] a partir de un nuevo cálculo Diffie-Hellman (DH).
 *
 *  2. Trinquete Simétrico (Symmetric-Key Ratchet): Se ejecuta con CADA MENSAJE enviado o recibido.
 *     Deriva la [chainKey] siguiente y una [messageKey] de un solo uso a partir de la
 *     [chainKey] actual, sin realizar operaciones asimétricas DH adicionales.
 *
 * IMPORTANTE: Cada [messageKey] derivada se utiliza para cifrar o descifrar EXACTAMENTE UN mensaje
 * y luego se destruye inmediatamente de la memoria RAM. Nunca se almacena en la base de datos
 * ni se reutiliza. Esto otorga "Secreción Hacia Adelante" (Forward Secrecy): si un atacante
 * compromete una [chainKey] futura, jamás podrá derivar las [messageKey] de mensajes pasados
 * debido a la naturaleza unidireccional (One-Way) de la KDF.
 */
object DoubleRatchetManager {

    /** Instancia local de la librería Curve25519 para realizar multiplicaciones escalares (DH). */
    private val curve25519 = Curve25519.getInstance(Curve25519.BEST)

    /**
     * Resultado de un paso del Trinquete DH (Asimétrico).
     *
     * @property newRootKey La nueva clave raíz maestra tras el intercambio DH.
     * @property newChainKey La nueva clave de cadena (de envío o recepción) derivada.
     */
    data class RatchetStepResult(
        val newRootKey: ByteArray,
        val newChainKey: ByteArray
    )

    /**
     * Resultado de un paso del Trinquete Simétrico.
     *
     * @property messageKey Clave AES de 32 bytes para cifrar/descifrar UN SOLO mensaje.
     * @property nextChainKey La siguiente clave de cadena que se guardará en la base de datos.
     */
    data class MessageKeyResult(
        val messageKey: ByteArray,
        val nextChainKey: ByteArray
    )

    /**
     * Ejecuta un paso del Trinquete DH (Asimétrico).
     *
     * Combina la [currentRootKey] actual con el resultado de una multiplicación escalar DH ([dhOutput])
     * para derivar una nueva clave raíz ([newRootKey]) y una nueva clave de cadena ([newChainKey]).
     *
     * Se llama en dos situaciones:
     *  - Al iniciar una nueva cadena de envío (después de generar un nuevo par de claves efímeras DH).
     *  - Al iniciar una nueva cadena de recepción (después de recibir una nueva clave pública DH de la otra parte).
     *
     * @param currentRootKey Clave raíz actual almacenada en la sesión.
     * @param dhOutput Resultado del cálculo Diffie-Hellman entre claves locales y remotas.
     * @return [RatchetStepResult] con la nueva clave raíz y la nueva clave de cadena.
     */
    fun ratchetStep(currentRootKey: ByteArray, dhOutput: ByteArray): RatchetStepResult {
        val combined = currentRootKey + dhOutput
        val output = KdfUtils.deriveDoubleOutput(combined, "AnonymousChat-DoubleRatchet-Step")

        val newRootKey = output.copyOfRange(0, 32)
        val newChainKey = output.copyOfRange(32, 64)

        return RatchetStepResult(newRootKey, newChainKey)
    }

    /**
     * Ejecuta un paso del Trinquete Simétrico (por mensaje).
     *
     * Deriva la [messageKey] para cifrar/descifrar EL MENSAJE ACTUAL, así como la [nextChainKey]
     * que se utilizará para el siguiente mensaje.
     *
     * Se invoca una vez por cada mensaje, en ambas direcciones de manera independiente:
     *  - El remitente hace avanzar su `chainKeySend`.
     *  - El receptor hace avanzar su `chainKeyReceive`.
     *
     * @param currentChainKey La clave de cadena actual (de envío o recepción).
     * @return [MessageKeyResult] con la clave del mensaje actual y la nueva clave de cadena.
     */
    fun deriveMessageKey(currentChainKey: ByteArray): MessageKeyResult {
        val output = KdfUtils.deriveDoubleOutput(currentChainKey, "AnonymousChat-DoubleRatchet-MessageKey")

        val messageKey = output.copyOfRange(0, 32)
        val nextChainKey = output.copyOfRange(32, 64)

        return MessageKeyResult(messageKey, nextChainKey)
    }

    /**
     * Calcula el acuerdo de claves Diffie-Hellman (DH) entre la clave privada del trinquete local
     * y la clave pública del trinquete enviada por la otra parte.
     *
     * El resultado de este cálculo alimenta directamente a [ratchetStep].
     *
     * @param myRatchetPrivateKey Clave privada efímera Curve25519 de este dispositivo.
     * @param theirRatchetPublicKey Clave pública efímera Curve25519 recibida de la contraparte.
     * @return Arreglo de bytes con el secreto compartido resultante de la multiplicación escalar DH.
     */
    fun computeRatchetDh(myRatchetPrivateKey: ByteArray, theirRatchetPublicKey: ByteArray): ByteArray {
        return curve25519.calculateAgreement(theirRatchetPublicKey, myRatchetPrivateKey)
    }

    /**
     * Envoltorio de conveniencia para [ratchetStep] que acepta [currentRootKeyB64] en formato Base64 String.
     */
    fun ratchetStepBase64(currentRootKeyB64: String, dhOutput: ByteArray): RatchetStepResult {
        return ratchetStep(Base64.decode(currentRootKeyB64, Base64.NO_WRAP), dhOutput)
    }

    /**
     * Envoltorio de conveniencia para [deriveMessageKey] que acepta [currentChainKeyB64] en formato Base64 String.
     */
    fun deriveMessageKeyBase64(currentChainKeyB64: String): MessageKeyResult {
        return deriveMessageKey(Base64.decode(currentChainKeyB64, Base64.NO_WRAP))
    }

    /**
     * Función de extensión para convertir un [ByteArray] directamente a un String en Base64 sin saltos de línea.
     */
    fun ByteArray.toBase64(): String = Base64.encodeToString(this, Base64.NO_WRAP)
}