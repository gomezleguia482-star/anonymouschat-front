package com.anonymouschat.app.data.local.crypto

import android.util.Base64
import org.whispersystems.curve25519.Curve25519
import org.whispersystems.curve25519.Curve25519KeyPair

/**
 * Gestor de generación de claves y derivación del Secreto Compartido X3DH
 * (Extended Triple Diffie-Hellman), basado en la curva elíptica Curve25519 (estándar de Signal).
 *
 * Maneja todas las claves en formato de bytes puros internamente. Solo las codifica en Base64
 * en los límites del sistema: cuando deben persistirse en Room o viajar dentro de un código QR.
 *
 * ¡CRÍTICO!: La construcción exacta de X3DH (el orden y la cantidad de salidas DH concatenadas
 * antes de pasarse por la KDF) NUNCA debe modificarse una vez que la app está en producción.
 * Cambiar el orden de concatenación romperá la capacidad de ambas partes para acordar el mismo secreto.
 */
object X3DHManager {

    /** Instancia local de la librería Curve25519 optimizada para Android. */
    private val curve25519 = Curve25519.getInstance(Curve25519.BEST)

    /**
     * Representación de un par de claves (Privada + Pública) de la curva Curve25519.
     */
    data class KeyPair(
        val privateKey: ByteArray,
        val publicKey: ByteArray
    ) {
        fun privateKeyBase64(): String = Base64.encodeToString(privateKey, Base64.NO_WRAP)
        fun publicKeyBase64(): String = Base64.encodeToString(publicKey, Base64.NO_WRAP)
    }

    /**
     * Genera un par de claves efímeras o de identidad (Privada + Pública) de 32 bytes cada una.
     */
    fun generateKeyPair(): KeyPair {
        val pair: Curve25519KeyPair = curve25519.generateKeyPair()
        return KeyPair(pair.privateKey, pair.publicKey)
    }

    /**
     * Firma digitalmente la clave pública de la Signed Prekey ([prekeyPublicToSign]) usando
     * la clave privada de identidad ([identityKeyPrivate]).
     *
     * Esto le demuestra matemáticamente al receptor que la Signed Prekey fue generada realmente
     * por el dueño de la identidad, previniendo ataques de Hombre en el Medio (MITM) en el servidor o QR.
     *
     * Nota: [calculateSignature] genera su propia entropía interna (proveedor aleatorio de 64 bytes).
     */
    fun signPrekey(identityKeyPrivate: ByteArray, prekeyPublicToSign: ByteArray): ByteArray {
        return curve25519.calculateSignature(identityKeyPrivate, prekeyPublicToSign)
    }

    /**
     * Verifica la validez de la firma digital de una Signed Prekey recibida.
     *
     * @return `true` si la firma es válida y coincide con la clave pública de identidad; `false` de lo contrario.
     */
    fun verifyPrekeySignature(
        identityKeyPublic: ByteArray,
        prekeyPublic: ByteArray,
        signature: ByteArray
    ): Boolean {
        return try {
            curve25519.verifySignature(identityKeyPublic, prekeyPublic, signature)
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Realiza la multiplicación escalar Diffie-Hellman (DH) entre una clave privada local
     * y una clave pública remota sobre la curva Curve25519.
     */
    private fun dh(privateKey: ByteArray, publicKey: ByteArray): ByteArray {
        return curve25519.calculateAgreement(publicKey, privateKey)
    }

    /**
     * Lado del INICIADOR (Usuario A que escanea el QR o inicia el chat con B).
     *
     * Calcula las multiplicaciones escalares X3DH:
     *   DH1 = DH(IK_A, SPK_B) -> Autentica la identidad de A contra el pase de B.
     *   DH2 = DH(EK_A, IK_B)  -> Autentica a B contra la clave efímera de A.
     *   DH3 = DH(EK_A, SPK_B) -> Proporciona Forward Secrecy.
     *   DH4 = DH(EK_A, OPK_B) -> (Opcional) Proporciona Forward Secrecy contra compromiso de SPK.
     *
     * Secreto Maestro (SK) = KDF(DH1 || DH2 || DH3 || DH4)
     */
    fun calculateSharedSecretAsInitiator(
        identityKeyPrivateA: ByteArray,
        ephemeralKeyPrivateA: ByteArray,
        identityKeyPublicB: ByteArray,
        signedPrekeyPublicB: ByteArray,
        oneTimePrekeyPublicB: ByteArray?
    ): ByteArray {
        val dh1 = dh(identityKeyPrivateA, signedPrekeyPublicB)
        val dh2 = dh(ephemeralKeyPrivateA, identityKeyPublicB)
        val dh3 = dh(ephemeralKeyPrivateA, signedPrekeyPublicB)
        val dh4 = oneTimePrekeyPublicB?.let { dh(ephemeralKeyPrivateA, it) }

        val combined = if (dh4 != null) {
            dh1 + dh2 + dh3 + dh4
        } else {
            dh1 + dh2 + dh3
        }

        return KdfUtils.deriveRootKey(combined)
    }

    /**
     * Lado del RECEPTOR (Usuario B que recibe el primer mensaje de A).
     *
     * Calcula EXACTAMENTE EL MISMO secreto compartido utilizando sus claves privadas locales
     * y las claves públicas de A recibidas en el sobre del mensaje.
     *
     * Debido a la propiedad conmutativa de Diffie-Hellman:
     * DH(a_priv, b_pub) == DH(b_priv, a_pub)
     *
     * Por lo tanto, el resultado resultante [combined] y el [RootKey] son IDÉNTICOS byte por byte
     * a los calculados por el iniciador arriba.
     */
    fun calculateSharedSecretAsResponder(
        identityKeyPrivateB: ByteArray,
        signedPrekeyPrivateB: ByteArray,
        oneTimePrekeyPrivateB: ByteArray?,
        identityKeyPublicA: ByteArray,
        ephemeralKeyPublicA: ByteArray
    ): ByteArray {
        val dh1 = dh(signedPrekeyPrivateB, identityKeyPublicA)
        val dh2 = dh(identityKeyPrivateB, ephemeralKeyPublicA)
        val dh3 = dh(signedPrekeyPrivateB, ephemeralKeyPublicA)
        val dh4 = oneTimePrekeyPrivateB?.let { dh(it, ephemeralKeyPublicA) }

        val combined = if (dh4 != null) {
            dh1 + dh2 + dh3 + dh4
        } else {
            dh1 + dh2 + dh3
        }

        return KdfUtils.deriveRootKey(combined)
    }
}