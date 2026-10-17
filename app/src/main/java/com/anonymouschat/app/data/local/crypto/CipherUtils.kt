package com.anonymouschat.app.data.local.crypto

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cifrado AEAD (Authenticated Encryption with Associated Data) con
 * AES-256-GCM, aplicado al CONTENIDO de cada mensaje individual --
 * usando la clave por-mensaje que ya derivó DoubleRatchetManager
 * (deriveMessageKey()). Es el último eslabón de la cadena: X3DH
 * calcula el secreto inicial -> Double Ratchet lo hace evolucionar y
 * saca una clave nueva para CADA mensaje -> acá esa clave se usa una
 * sola vez para cifrar/descifrar el texto real.
 *
 * AES-256: cifrado simétrico (misma clave para cifrar y descifrar),
 * con clave de 256 bits -- inviable de romper por fuerza bruta con
 * la tecnología actual.
 *
 * GCM: a diferencia de un modo de cifrado "simple", GCM da DOS
 * garantías a la vez:
 *   1. Confidencialidad -- nadie sin la clave puede leer el contenido.
 *   2. Autenticidad -- si UN SOLO BIT del texto cifrado fue alterado
 *      en el camino, el descifrado falla por completo (lanza
 *      excepción) en vez de devolver basura silenciosa. Esto es lo
 *      que dispara los catch de "DECRYPT FAILED -- possible
 *      tampering" que se ven en KeyManager.
 *
 * Cada llamada a encrypt() genera un nonce random nuevo de 12 bytes.
 * Aunque en este diseño la clave YA es distinta en cada mensaje
 * (forward secrecy del Double Ratchet, nunca se reutiliza), generar
 * también un nonce random es defensa en profundidad: no depender de
 * una sola garantía para evitar el problema conocido de GCM cuando
 * se repite la combinación (clave, nonce).
 */
object CipherUtils {

    private const val ALGORITHM = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH_BITS = 128  // "sello" de autenticidad que GCM agrega solo, al final del cifrado
    private const val NONCE_LENGTH_BYTES = 12    // tamaño estándar de nonce para GCM

    private val secureRandom = SecureRandom()

    /**
     * Cifra plaintext con messageKey. Genera un nonce random nuevo en
     * cada llamada y lo antepone al resultado -- el nonce no es
     * secreto (no hace falta esconderlo), solo tiene que viajar junto
     * con el cifrado para poder descifrar después.
     *
     * El array que devuelve tiene el formato: [nonce (12 bytes)] + [ciphertext + tag de GCM]
     */
    fun encrypt(messageKey: ByteArray, plaintext: ByteArray): ByteArray {
        val nonce = ByteArray(NONCE_LENGTH_BYTES)
        secureRandom.nextBytes(nonce)

        val cipher = Cipher.getInstance(ALGORITHM)
        val keySpec = SecretKeySpec(messageKey, "AES")
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, nonce)
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec)

        // doFinal() ya hace TODO: cifra el texto Y calcula el tag de
        // autenticidad, dejándolo pegado al final del resultado --
        // eso lo maneja internamente la librería de Java, no hay que
        // armarlo a mano.
        val ciphertext = cipher.doFinal(plaintext)
        return nonce + ciphertext
    }

    /**
     * Descifra un array con el formato producido por encrypt():
     * [nonce (12 bytes)] + [ciphertext + tag].
     *
     * Si el tag no coincide (el mensaje fue modificado en el camino,
     * o la clave/nonce no son los correctos), cipher.doFinal() lanza
     * una excepción -- eso es lo que el código que llama a esta
     * función atrapa con try/catch para detectar manipulación.
     */
    fun decrypt(messageKey: ByteArray, nonceAndCiphertext: ByteArray): ByteArray {
        val nonce = nonceAndCiphertext.copyOfRange(0, NONCE_LENGTH_BYTES)
        val ciphertext = nonceAndCiphertext.copyOfRange(NONCE_LENGTH_BYTES, nonceAndCiphertext.size)

        val cipher = Cipher.getInstance(ALGORITHM)
        val keySpec = SecretKeySpec(messageKey, "AES")
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, nonce)
        cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec)

        return cipher.doFinal(ciphertext)
    }
}