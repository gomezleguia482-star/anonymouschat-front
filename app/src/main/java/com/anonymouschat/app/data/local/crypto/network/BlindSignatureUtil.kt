package com.anonymouschat.app.data.local.crypto.network

import android.util.Base64
import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * FIRMA CIEGA RSA (RSA-FDH Blind Signature).
 *
 * Idea: el cliente genera un token T random, lo "ciega" con un factor
 * r que solo él conoce antes de mandárselo al server. El server firma
 * el valor cegado con su clave privada -- pero como está cegado, NUNCA
 * ve T en claro. El cliente después "desciega" la firma con r, y queda
 * con (T, firma) válido, sin que el server haya podido asociar nunca
 * ese T a la request original que sí llevaba el JWT.
 *
 * Todo esto es aritmética modular pura (BigInteger.modPow /
 * modInverse) -- no hace falta ninguna librería externa (BouncyCastle,
 * etc.) para esta parte.
 *
 * NOTA DE DISEÑO: usamos Full Domain Hash (FDH) en vez del esquema
 * completo RFC 9474 (RSABSSA con padding PSS) por simplicidad de
 * implementación en Android. Es un esquema de firma ciega RSA
 * correctamente seguro (well-known desde Chaum '82) siempre y cuando:
 *   1. El hash-to-message llene el dominio completo de n (lo hacemos
 *      abajo con un MGF1 casero).
 *   2. r sea verdaderamente random y coprimo con n en cada uso.
 *   3. Cada (T, firma) se use UNA sola vez (single-use, ver
 *      AnonTokenManager).
 */
object BlindSignatureUtil {

    private val secureRandom = SecureRandom()

    data class BlindingContext(
        val originalMessage: BigInteger, // H(T) ya expandido a dominio completo, mod n
        val blindingFactor: BigInteger,  // r
        val blinded: BigInteger,         // m * r^e mod n -- esto es lo que se manda al server
        val n: BigInteger,
        val e: BigInteger
    )

    /**
     * PASO 1 (cliente): dado un token T random y la clave pública
     * actual del server (n, e), arma el mensaje cegado a enviar.
     */
    fun blind(token: ByteArray, n: BigInteger, e: BigInteger): BlindingContext {
        val m = hashToFullDomain(token, n)

        // r tiene que ser coprimo con n (gcd(r, n) == 1) para poder
        // invertirlo después. Reintentamos si por mala suerte no lo es
        // (extremadamente raro con n de 2048 bits, pero por las dudas).
        var r: BigInteger
        do {
            r = BigInteger(n.bitLength(), secureRandom).mod(n)
        } while (r.gcd(n) != BigInteger.ONE || r <= BigInteger.ONE)

        val blinded = m.multiply(r.modPow(e, n)).mod(n)

        return BlindingContext(
            originalMessage = m,
            blindingFactor = r,
            blinded = blinded,
            n = n,
            e = e
        )
    }

    /**
     * PASO 2 (cliente): una vez que el server devolvió la firma sobre
     * el valor cegado, se "desciega" con el factor r que solo el
     * cliente conoce. El resultado es una firma válida sobre el
     * mensaje original -- que el server jamás vio.
     */
    fun unblind(blindSignature: BigInteger, ctx: BlindingContext): BigInteger {
        val rInverse = ctx.blindingFactor.modInverse(ctx.n)
        return blindSignature.multiply(rInverse).mod(ctx.n)
    }

    /**
     * Verificación local: confirma que la firma desciega corresponde
     * de verdad al token original, ANTES de guardarla y confiar en
     * ella para conectar el socket. Si esto falla, algo anduvo mal en
     * el intercambio (clave de epoch vencida, MITM, bug) y hay que
     * descartar el token, no usarlo.
     */
    fun verify(token: ByteArray, signature: BigInteger, n: BigInteger, e: BigInteger): Boolean {
        val expected = hashToFullDomain(token, n)
        val recovered = signature.modPow(e, n)
        return recovered == expected
    }

    /**
     * Full Domain Hash: expande SHA-256(token || counter) las veces
     * que haga falta hasta juntar bytes suficientes para cubrir todo
     * el tamaño de n (en vez de un hash de 32 bytes perdido dentro de
     * un módulo de 256 bytes, que debilitaría el esquema).
     */
    private fun hashToFullDomain(token: ByteArray, n: BigInteger): BigInteger {
        val targetBytes = (n.bitLength() + 7) / 8
        val digest = MessageDigest.getInstance("SHA-256")
        val output = ByteArray(targetBytes)

        var counter = 0
        var offset = 0
        while (offset < targetBytes) {
            digest.reset()
            digest.update(token)
            digest.update(counter.toString().toByteArray(Charsets.UTF_8))
            val chunk = digest.digest()
            val toCopy = min(chunk.size, targetBytes - offset)
            System.arraycopy(chunk, 0, output, offset, toCopy)
            offset += toCopy
            counter++
        }

        // Forzamos que quede estrictamente menor a n (limpiamos el bit
        // más alto si hiciera falta) y evitamos 0/1 degenerados.
        output[0] = (output[0].toInt() and 0x7F).toByte()
        var result = BigInteger(1, output).mod(n)
        if (result <= BigInteger.ONE) result = result.add(BigInteger.valueOf(2))
        return result
    }



    private fun min(a: Int, b: Int) = if (a < b) a else b

    fun randomToken(sizeBytes: Int = 32): ByteArray {
        val bytes = ByteArray(sizeBytes)
        secureRandom.nextBytes(bytes)
        return bytes
    }

    fun BigInteger.toB64(): String = Base64.encodeToString(this.toByteArray(), Base64.NO_WRAP)
    fun String.b64ToBigInteger(): BigInteger = BigInteger(1, Base64.decode(this, Base64.NO_WRAP))
    fun ByteArray.toB64(): String = Base64.encodeToString(this, Base64.NO_WRAP)
    fun String.b64ToBytes(): ByteArray = Base64.decode(this, Base64.NO_WRAP)
}