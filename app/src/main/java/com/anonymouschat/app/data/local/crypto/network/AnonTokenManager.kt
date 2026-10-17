package com.anonymouschat.app.data.local.crypto.network

import android.content.Context
import android.util.Log
import com.anonymouschat.app.data.local.AnonToken
import com.anonymouschat.app.data.local.AnonTokenStorage
import com.anonymouschat.app.data.local.crypto.network.BlindSignatureUtil.b64ToBigInteger
import com.anonymouschat.app.data.local.crypto.network.BlindSignatureUtil.toB64
import com.anonymouschat.app.data.remote.api.AuthApi
import com.anonymouschat.app.data.remote.dto.request.BlindTokenBatchRequest

/**
 * Genera y repone el pool de tokens anónimos (ver AnonTokenStorage).
 *
 * BATCH: una sola request HTTP firma todo el lote (antes: 8 requests
 * separadas, una por token -- ver historial). El cliente ciega los N
 * tokens localmente, manda TODOS los valores cegados juntos en una
 * lista, y el server devuelve las N firmas en el mismo orden -- se
 * empareja por índice.
 *
 * THRESHOLD: replenishIfNeeded() solo pide un lote nuevo si el pool
 * tiene MENOS de LOW_WATER_MARK tokens. Esto importa especialmente
 * porque el bloqueo por ON_STOP obliga a re-ingresar la seed phrase
 * (SeedPhraseScreen -> login) cada vez que la app pasa a segundo
 * plano -- si generáramos un lote nuevo en CADA login exitoso sin
 * chequear el pool actual, los tokens se acumularían sin límite cada
 * vez que el usuario simplemente cambia de app. AuthRepository llama
 * a replenishIfNeeded() (no a generateBatch() directo) para evitar
 * exactamente eso.
 */
class AnonTokenManager(
    private val authApi: AuthApi,
    private val context: Context
) {
    companion object {
        private const val TAG = "AnonTokenManager"
        private const val BATCH_SIZE = 8
        const val LOW_WATER_MARK = 3
    }

    suspend fun replenishIfNeeded() {
        val currentCount = AnonTokenStorage.count(context)
        if (currentCount < LOW_WATER_MARK) {
            Log.d(TAG, "Pool con $currentCount tokens (< $LOW_WATER_MARK) -- reponiendo lote de $BATCH_SIZE")
            generateBatch(BATCH_SIZE)
        } else {
            Log.d(TAG, "Pool con $currentCount tokens (>= $LOW_WATER_MARK) -- no hace falta reponer")
        }
    }

    suspend fun generateBatch(count: Int) {
        val pubKeyResponse = try {
            authApi.getBlindPublicKey()
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo obtener la clave pública de firma ciega", e)
            return
        }

        if (!pubKeyResponse.isSuccessful) {
            Log.e(TAG, "getBlindPublicKey falló: ${pubKeyResponse.code()}")
            return
        }

        val body = pubKeyResponse.body() ?: return
        val n = body.modulusN.b64ToBigInteger()
        val e = body.publicExponentE.b64ToBigInteger()
        val epoch = body.keyEpoch

        // PASO 1: generar y cegar los N tokens LOCALMENTE, sin tocar
        // la red todavía. Guardamos rawToken + contexto de cegado de
        // cada uno, en orden, para poder desciegar la firma
        // correspondiente cuando vuelva la respuesta.
        data class PendingToken(val rawToken: ByteArray, val ctx: BlindSignatureUtil.BlindingContext)

        val pending = (0 until count).map {
            val rawToken = BlindSignatureUtil.randomToken()
            val ctx = BlindSignatureUtil.blind(rawToken, n, e)
            PendingToken(rawToken, ctx)
        }

        // PASO 2: UNA sola request con todos los valores cegados.
        val request = BlindTokenBatchRequest(
            blindedList = pending.map { it.ctx.blinded.toB64() },
            keyEpoch = epoch
        )

        val response = try {
            authApi.requestBlindTokenBatch(request)
        } catch (ex: Exception) {
            Log.e(TAG, "requestBlindTokenBatch falló (red)", ex)
            return
        }

        if (!response.isSuccessful) {
            Log.w(TAG, "requestBlindTokenBatch rechazado (epoch=$epoch): ${response.code()}")
            return
        }

        val signatures = response.body()?.signatures ?: return

        if (signatures.size != pending.size) {
            Log.e(TAG, "⚠️ El server devolvió ${signatures.size} firmas pero se pidieron ${pending.size} -- descartando lote completo")
            return
        }

        // PASO 3: desciegar y verificar cada firma contra su token
        // correspondiente (mismo índice que en la request).
        val newTokens = mutableListOf<AnonToken>()

        pending.forEachIndexed { index, p ->
            val blindSig = signatures[index].b64ToBigInteger()
            val signature = BlindSignatureUtil.unblind(blindSig, p.ctx)

            val valid = BlindSignatureUtil.verify(p.rawToken, signature, n, e)
            if (!valid) {
                Log.e(TAG, "⚠️ Firma ciega inválida tras desciegar (índice $index) -- descartando ese token")
                return@forEachIndexed
            }

            newTokens.add(
                AnonToken(
                    token = BlindSignatureUtil.run { p.rawToken.toB64() },
                    signature = signature.toB64(),
                    modulusN = body.modulusN,
                    keyEpoch = epoch
                )
            )
        }

        if (newTokens.isNotEmpty()) {
            AnonTokenStorage.addToPool(context, newTokens)
            Log.d(TAG, "✅ ${newTokens.size}/${count} tokens anónimos generados y verificados (1 sola request HTTP)")
        }
    }
}