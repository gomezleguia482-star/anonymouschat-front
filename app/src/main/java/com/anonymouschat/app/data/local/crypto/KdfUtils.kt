package com.anonymouschat.app.data.local.crypto

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Implementación de HKDF (RFC 5869) utilizando HMAC-SHA256.
 *
 * Sigue la misma estructura que utiliza el Protocolo Signal para convertir
 * las salidas concatenadas de X3DH/DH en claves simétricas listas para usar.
 *
 * IMPORTANTE: Las cadenas de contexto/etiquetas (`info`) y la sal (`salt`) utilizadas aquí
 * forman parte de la "Separación de Dominio" (Domain Separation) del protocolo.
 * Cambiar una sola letra en estas cadenas cambiará absolutamente todas las claves derivadas,
 * rompiendo la compatibilidad con cualquier sesión anterior.
 */
object KdfUtils {

    private const val HMAC_ALGORITHM = "HmacSHA256"
    private const val OUTPUT_LENGTH = 32 // 256 bits (32 bytes)

    /**
     * Deriva la [rootKey] inicial del Double Ratchet a partir del secreto compartido
     * generado en la fase X3DH (la concatenación de todas las salidas DH).
     *
     * @param input Los bytes concatenados de los intercambios Diffie-Hellman.
     * @return Arreglo de 32 bytes (256 bits) con la clave raíz inicial.
     */
    fun deriveRootKey(input: ByteArray): ByteArray {
        // Una sal fija llena de ceros es el estándar en X3DH cuando no se provee
        // una sal explícita. La entropía real proviene de los cálculos DH de entrada.
        val salt = ByteArray(OUTPUT_LENGTH)
        val info = "AnonymousChat-X3DH-RootKey".toByteArray(Charsets.UTF_8)
        return hkdf(input, salt, info, OUTPUT_LENGTH)
    }

    /**
     * Deriva un par de claves de 32 bytes cada una (total 64 bytes) a partir del estado actual.
     *
     * Es utilizado por [DoubleRatchetManager] en dos contextos:
     *  1. En el Trinquete DH: para obtener (newRootKey, newChainKey).
     *  2. En el Trinquete Simétrico: para obtener (messageKey, nextChainKey).
     *
     * @param input La clave de entrada actual (Root Key o Chain Key).
     * @param contextInfo Etiqueta de contexto (Domain Separation) que garantiza que las claves
     *                    derivadas no se crucen entre distintas etapas del protocolo.
     * @return Un arreglo contiguo de 64 bytes que quien llama divide a la mitad (32 + 32).
     */
    fun deriveDoubleOutput(input: ByteArray, contextInfo: String): ByteArray {
        val salt = ByteArray(OUTPUT_LENGTH)
        val info = contextInfo.toByteArray(Charsets.UTF_8)
        return hkdf(input, salt, info, OUTPUT_LENGTH * 2)
    }

    /**
     * Algoritmo de dos fases HKDF (RFC 5869):
     *  1. HKDF-Extract: Extrae un PRK (Pseudorandom Key) usando HMAC-SHA256 con la sal.
     *  2. HKDF-Expand: Expande la clave al tamaño deseado ([outputLength]) mediante
     *     iteraciones con contador y la etiqueta de información ([info]).
     */
    private fun hkdf(ikm: ByteArray, salt: ByteArray, info: ByteArray, outputLength: Int): ByteArray {
        // Fase 1: HKDF-Extract -> PRK
        val prk = hmac(salt, ikm)

        // Fase 2: HKDF-Expand
        val result = ByteArray(outputLength)
        var generated = 0
        var previousBlock = ByteArray(0)
        var counter = 1

        while (generated < outputLength) {
            val mac = Mac.getInstance(HMAC_ALGORITHM)
            mac.init(SecretKeySpec(prk, HMAC_ALGORITHM))
            mac.update(previousBlock)
            mac.update(info)
            mac.update(counter.toByte())
            val block = mac.doFinal()

            val toCopy = minOf(block.size, outputLength - generated)
            System.arraycopy(block, 0, result, generated, toCopy)

            generated += toCopy
            previousBlock = block
            counter++
        }

        return result
    }

    /**
     * Función auxiliar para ejecutar la operación HMAC-SHA256 estándar de Java/Android.
     */
    private fun hmac(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance(HMAC_ALGORITHM)
        mac.init(SecretKeySpec(key, HMAC_ALGORITHM))
        return mac.doFinal(data)
    }
}