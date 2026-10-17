package com.anonymouschat.app.data.repository

import android.content.Context
import android.util.Base64
import com.anonymouschat.app.data.RetrofitClient
import com.anonymouschat.app.data.local.crypto.AddressCrypto
import com.anonymouschat.app.data.local.crypto.KeyManager
import com.anonymouschat.app.data.local.crypto.MessageEnvelope
import com.anonymouschat.app.data.local.db.AppDatabase
import com.anonymouschat.app.data.remote.api.SyncApi
import com.anonymouschat.app.data.remote.api.SyncQueueRequestDto
import com.anonymouschat.app.data.remote.dto.request.SendMessageRequest
import com.anonymouschat.app.data.remote.ws.MessageSocketManager
import com.google.gson.Gson
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.util.Log

/**
 * ROUTING (FASE 1): recipientId (accountId) -> recipientAddress. El
 * backend nunca vuelve a ver un accountId en el camino de mensajería
 * -- solo direcciones opacas: mySessionId/peerSessionId de la
 * conversación ya establecida, o pendingOpkAddress para el primer
 * mensaje (ver KeyManager, AddressCrypto).
 */
class MessageRepository(
    private val syncApi: SyncApi,
    private val context: Context
) {
    private val keyManager = KeyManager(context)
    private val gson = Gson()

    companion object {
        private val processingMutex = Mutex()

        @Volatile
        private var INSTANCE: MessageRepository? = null

        fun getInstance(context: Context): MessageRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appContext = context.applicationContext
                    val syncApi = RetrofitClient.create(appContext).create(SyncApi::class.java)
                    MessageRepository(syncApi, appContext).also { INSTANCE = it }
                }
            }
        }
    }

    suspend fun sendMessage(
        myAccountId: String,
        peerSessionId: String,
        plaintext: String,
    ): Result<Unit> {
        val sessionDao = AppDatabase.getInstance(context).chatSessionDao()

        // peerSessionId acá siempre es el ID real (viene de la
        // navegación, que a su vez viene de lo que devolvió
        // consumeInvitePayload) -- la fila ya existe en chat_sessions
        // desde que se escaneó el QR, así que no hace falta ningún
        // fallback por pendingOpkAddress acá.
        val session = sessionDao.getByPeerSessionId(myAccountId, peerSessionId)
            ?: return Result.failure(IllegalStateException("No session found for this contact -- scan their QR first"))

        if (session.isBlocked) {
            return Result.failure(IllegalStateException("Contact is blocked. Unblock to send messages."))
        }

        val isFirstMessage = session.messageNumberSend == 0 && session.chainKeySend.isNotBlank()

        val envelope: MessageEnvelope = when {
            isFirstMessage -> {
                keyManager.buildFirstMessage(myAccountId, peerSessionId, plaintext)
                    ?: return Result.failure(IllegalStateException("Failed to build first message"))
            }
            session.chainKeySend.isBlank() -> {
                val rotated = keyManager.rotateRatchetKey(myAccountId,peerSessionId)
                if (!rotated) {
                    return Result.failure(IllegalStateException("Failed to establish sending chain"))
                }
                keyManager.buildNormalMessage(myAccountId,peerSessionId, plaintext)
                    ?: return Result.failure(IllegalStateException("Failed to build message right after establishing sending chain"))
            }
            else -> {
                keyManager.buildNormalMessage(myAccountId,peerSessionId, plaintext)
                    ?: return Result.failure(IllegalStateException("Failed to build message -- sending chain not ready"))
            }
        }

        // ROUTING: el primer mensaje va a la dirección TEMPORAL del
        // OPK que A escaneó (B todavía no calculó su mySessionId --
        // recién lo hace al recibir y descifrar este mismo mensaje).
        // Cualquier mensaje posterior ya va directo a peerSessionId,
        // la dirección permanente de B.
        //
        // OJO: se decide con isFirstMessage (calculado ANTES de armar
        // el envelope), no releyendo `session` de nuevo -- buildFirstMessage()
        // ya mutó el estado en Room (messageNumberSend pasó a 1), así
        // que una relectura acá pisaría la decisión correcta.
        val recipientAddress = if (isFirstMessage) {
            session.pendingOpkAddress
                ?: return Result.failure(IllegalStateException("No pendingOpkAddress stored -- cannot route first message"))
        } else {
            session.peerSessionId
        }

        val envelopeBytes = envelope.toJson().toByteArray(Charsets.UTF_8)
        val envelopeBase64 = Base64.encodeToString(envelopeBytes, Base64.NO_WRAP)

        val payload = SendMessageRequest(recipientAddress = recipientAddress, encryptedEnvelope = envelopeBase64)
        val payloadJson = gson.toJson(payload)

        val sent = MessageSocketManager.sendEnvelope(payloadJson)
        return if (sent) Result.success(Unit) else Result.failure(IllegalStateException("Socket not connected -- message not sent"))
    }

    /**
     * Se llama UNA SOLA VEZ, justo después del desbloqueo (frase
     * semilla / éxito biométrico), antes de abrir el WebSocket. Vacía
     * lo que se haya acumulado en Redis mientras esta cuenta estaba
     * desconectada.
     *
     * Vive acá y no en KeyManager a propósito: cada envelope pasa por
     * processEnvelope(), protegido por el mismo processingMutex que
     * usa processLiveEnvelope(). Sin eso, un drain de login corriendo
     * en paralelo con una entrega en vivo por WebSocket (ambas cosas
     * pasan casi al mismo tiempo al desbloquear) podría pisar estado
     * de sesión -- exactamente la carrera que processingMutex ya
     * resuelve para el resto del flujo.
     */
    suspend fun syncQueueOnLogin(myAccountId: String): Result<Int> {
        val addresses = buildAddressesToDrain(myAccountId)
        if (addresses.isEmpty()) {
            // No hay ninguna dirección propia todavía (cuenta recién
            // creada sin sesiones ni OPKs generados) -- nada que
            // drenar, no vale la pena ni pegarle al backend.
            return Result.success(0)
        }

        val envelopes = try {
            syncApi.drainQueue(SyncQueueRequestDto(addresses))
        } catch (e: Exception) {
            return Result.failure(e)
        }

        var processed = 0
        for (envelopeBase64 in envelopes) {
            val result = processEnvelope(myAccountId, envelopeBase64)
            if (result.isSuccess) processed++
        }

        return Result.success(processed)
    }

    /**
     * Direcciones propias a drenar en Redis al login.
     *
     * BUGFIX: el backend ya no puede mapear accountId -> direcciones
     * (Sealed Sender / zero-knowledge -- esa relación solo existe
     * acá, en Room). Así que el cliente arma la lista completa a
     * partir de todo lo que sabe localmente que le pertenece:
     *
     *   1. mySessionId de cada chat_sessions ya establecida -- la
     *      dirección "definitiva" de cada conversación en curso.
     *   2. pendingOpkAddress de sesiones donde el otro lado todavía
     *      no contestó -- hasta que llegue esa respuesta, quien te
     *      escribe lo sigue haciendo ahí, no a mySessionId todavía.
     *   3. La dirección derivada de cada OPK propio aún sin consumir
     *      -- alguien pudo haber escaneado un QR viejo y escrito ahí
     *      antes de que exista siquiera una chat_sessions para esa
     *      charla.
     *
     * .distinct() al final: no debería haber overlap real entre estos
     * tres grupos, pero es gratis evitar pegarle dos veces a la misma
     * key de Redis por las dudas.
     *
     * NOTA: asume que AppDatabase expone ownOneTimePrekeyDao() con
     * ese nombre exacto (mismo patrón que chatSessionDao() arriba en
     * sendMessage). Si en tu AppDatabase.kt el getter se llama
     * distinto, es cambiar solo esa línea.
     */
    private suspend fun buildAddressesToDrain(myAccountId: String): List<String> {
        val db = AppDatabase.getInstance(context)
        val sessionDao = db.chatSessionDao()
        val opkDao = db.ownOneTimePrekeyDao()

        val sessions = sessionDao.getAll(myAccountId)
        val sessionAddresses = sessions.map { it.mySessionId }

        val unusedOpks = opkDao.getAllAvailable(myAccountId)
        val opkAddresses = unusedOpks.map { AddressCrypto.deriveOpkAddress(it.publicKey) }

        val allAddresses = (sessionAddresses + opkAddresses).distinct()

        Log.d("SyncQueue", "==================================================")
        Log.d("SyncQueue", "buildAddressesToDrain: Total de direcciones a drenar: ${allAddresses.size}")
        Log.d("SyncQueue", " - Desde chat_sessions (peerSessionId): ${sessionAddresses.size}")
        Log.d("SyncQueue", " - Desde OPKs disponibles: ${opkAddresses.size}")
        Log.d("SyncQueue", "Direcciones en la lista:")
        allAddresses.forEachIndexed { index, address ->
            Log.d("SyncQueue", "  [$index] $address")
        }
        Log.d("SyncQueue", "==================================================")

        return allAddresses
    }

    /**
     * Se llama para cada sobre que llega EN VIVO a través del socket
     * (el destinatario estaba en línea al momento del envío). El procesamiento es el mismo que el del
     * vaciado de la cola anterior; consulte processEnvelope().
     *
     * DEBE llamarse desde un único listener por proceso (ver
     * LiveEnvelopeProcessor) -- ver nota IMPORTANTE en el KDoc de la
     * clase.
     */
    suspend fun processLiveEnvelope(myAccountId: String, envelopeBase64: String): Result<Unit> {
        return processEnvelope(myAccountId, envelopeBase64).map { }
    }

    /**
     * El único lugar que entiende "cómo convertir un sobre
     * en un mensaje descifrado y persistente". Ya no se necesita ningún paso de confirmación
     * para ninguna de las dos rutas: el drenaje de sincronización ya eliminó
     * la clave de Redis de forma atómica al leerla, y las entregas en vivo
     * nunca se almacenaron en el servidor.
     */
    private suspend fun processEnvelope(
        myAccountId: String,
        envelopeBase64: String,
    ): Result<String> = processingMutex.withLock {

        val sessionDao = AppDatabase.getInstance(context).chatSessionDao()

        val envelopeJson = try {
            val envelopeBytes = Base64.decode(envelopeBase64, Base64.NO_WRAP)
            String(envelopeBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            android.util.Log.e("E2E_DEBUG", "❌ [REPO CRITICAL] Fallo catastrófico al decodificar el Base64 inicial", e)
            return@withLock Result.failure(IllegalArgumentException("Invalid Base64 payload", e))
        }

        android.util.Log.d("E2E_DEBUG", "WIRE|envelope JSON crudo recibido = $envelopeJson")

        val envelope = try {
            MessageEnvelope.fromJson(envelopeJson)
        } catch (e: Exception) {
            android.util.Log.e("E2E_DEBUG", "❌ [REPO CRASH] El JSON rompió el método MessageEnvelope.fromJson(json). Revisa si cambiaron los nombres de los campos en el backend.", e)
            return@withLock Result.failure(e)
        }

        if (envelope == null) {
            android.util.Log.e("E2E_DEBUG", "❌ [REPO ERROR] MessageEnvelope.fromJson devolvió NULL. El JSON recibido no coincide con la estructura de FirstMessage ni NormalMessage.")
            return@withLock Result.failure(IllegalArgumentException("Malformed envelope json structure"))
        }

        try {
            val ciphertextPreview = when (envelope) {
                is MessageEnvelope.FirstMessage -> envelope.ciphertext
                is MessageEnvelope.NormalMessage -> envelope.ciphertext
            }
            android.util.Log.d("E2E_DEBUG", "WIRE|envelope mapeado con éxito. type=${envelope::class.simpleName} | ciphertext(SIN descifrar)=$ciphertextPreview")
        } catch (e: Exception) {
            android.util.Log.e("E2E_DEBUG", "⚠️ [REPO WARNING] No se pudo extraer el ciphertextPreview para el log logcat", e)
        }

        return@withLock when (envelope) {
            is MessageEnvelope.FirstMessage -> {
                // 🛑 REGLA DE BLOQUEO (INBOUND - FirstMessage):
                // Si ya existía una sesión previa registrada como bloqueada para este ephemeral/address, abortar.
                // (Si no existe sesión previa en FirstMessage, se procesa normalmente).

                val result = keyManager.receiveFirstMessage(myAccountId, envelope)

                result.onSuccess { plaintext ->
                    android.util.Log.d("E2E_DEBUG", "🎉 [REPO SUCCESS] ¡Primer mensaje descifrado e insertado en BD! Contenido: $plaintext")
                }.onFailure { error ->
                    android.util.Log.e("E2E_DEBUG", "❌ [REPO ERROR] Falló receiveFirstMessage dentro de KeyManager: ${error.message}", error)
                }

                result
            }
            is MessageEnvelope.NormalMessage -> {
                android.util.Log.d("E2E_DEBUG", "📩 [REPO] Detectado NormalMessage. Verificando estado de bloqueo...")

                // 🛑 REGLA DE BLOQUEO (INBOUND - NormalMessage):
                // Buscamos la sesión a la que pertenece este sessionId (dirección propia mySessionId)
                val session = sessionDao.getByMySessionId(myAccountId,envelope.sessionId)

                if (session != null && session.isBlocked) {

                    return@withLock Result.failure(IllegalStateException("Message ignored: Contact is blocked."))
                }

                val result = tryDecryptAgainstKnownContacts(envelope, myAccountId)

                result.onSuccess { plaintext ->
                    android.util.Log.d("E2E_DEBUG", "✅ [REPO SUCCESS] ¡NormalMessage descifrado con éxito! Contenido: $plaintext")
                }.onFailure { error ->
                    android.util.Log.e("E2E_DEBUG", "⚠️ [REPO NOTICE] No se pudo descifrar el NormalMessage (¿Sesión rota o limpia?): ${error.message}")
                }

                result
            }
        }
    }

    /**
     * ROUTING: envelope.sessionId es la dirección a la que el
     * REMITENTE mandó esto -- que, del lado de quien recibe, es
     * exactamente nuestra propia mySessionId (la que suscribimos en
     * el WebSocket). Ver ChatSessionDao.getByMySessionId.
     */
    private suspend fun tryDecryptAgainstKnownContacts(
        envelope: MessageEnvelope.NormalMessage,
        myAccountId: String
    ): Result<String> {
        return keyManager.receiveNormalMessage(envelope, myAccountId)
    }
}