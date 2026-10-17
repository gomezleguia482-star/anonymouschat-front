package com.anonymouschat.app.data.local.crypto

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.google.gson.Gson

import com.anonymouschat.app.data.local.db.AppDatabase
import com.anonymouschat.app.data.local.db.entity.ChatSessionEntity
import com.anonymouschat.app.data.local.db.entity.DecryptedMessageEntity
import com.anonymouschat.app.data.local.db.entity.OwnKeysEntity
import com.anonymouschat.app.data.local.db.entity.OwnOneTimePrekeyEntity
import com.anonymouschat.app.data.remote.ws.MessageSocketManager
import kotlin.math.acos

/**
 * Orchestrates this device's own X3DH key lifecycle: first-time key
 * generation, batches of one-time prekeys, building an InvitePayload
 * for a fresh QR/link, and consuming a scanned InvitePayload to
 * complete X3DH as the initiator.
 *
 * ROUTING (FASE 1): ya no se rutea por accountId. Cada conversación
 * tiene DOS direcciones asimétricas (mySessionId / peerSessionId,
 * ver AddressCrypto.deriveSessionId) más una dirección TEMPORAL de
 * OPK usada solo para el primer mensaje, antes de que ambos lados
 * terminen de establecer la sesión (ver AddressCrypto.deriveOpkAddress
 * y el comentario largo en consumeInvitePayload/receiveFirstMessage).
 */
class KeyManager(context: Context) {

    private val db = AppDatabase.getInstance(context)
    private val ownKeysDao = db.ownKeysDao()
    private val opkDao = db.ownOneTimePrekeyDao()
    private val sessionDao = db.chatSessionDao()
    private val decryptedMessageDao = db.decryptedMessageDao()

    private val opkBatchSize = 50
    private val opkLowWaterMark = 10

    suspend fun initializeKeysForNewAccount(accountId: String) {
        val identityKeyPair = X3DHManager.generateKeyPair()
        val signedPrekeyPair = X3DHManager.generateKeyPair()
        val signature = X3DHManager.signPrekey(identityKeyPair.privateKey, signedPrekeyPair.publicKey)

        ownKeysDao.insert(
            OwnKeysEntity(
                accountId = accountId,
                identityKeyPrivate = identityKeyPair.privateKeyBase64(),
                identityKeyPublic = identityKeyPair.publicKeyBase64(),
                signedPrekeyPrivate = signedPrekeyPair.privateKeyBase64(),
                signedPrekeyPublic = signedPrekeyPair.publicKeyBase64(),
                signedPrekeySignature = Base64.encodeToString(signature, android.util.Base64.NO_WRAP),
                createdAt = System.currentTimeMillis()
            )
        )

        generateOpkBatch(accountId, opkBatchSize)
    }

    private suspend fun generateOpkBatch(accountId: String, count: Int) {
        val existingCount = opkDao.countAvailable(accountId)
        val startId = existingCount + 1

        val batch = (startId until startId + count).map { prekeyId ->
            val pair = X3DHManager.generateKeyPair()
            OwnOneTimePrekeyEntity(
                accountId = accountId,
                prekeyId = prekeyId,
                privateKey = pair.privateKeyBase64(),
                publicKey = pair.publicKeyBase64(),
                used = false,
                createdAt = System.currentTimeMillis()
            )
        }

        opkDao.insertAll(batch)

        // ROUTING: cada OPK nuevo es una dirección temporal más que
        // hay que escuchar -- se suscribe EN CALIENTE, sin esperar a
        // la próxima reconexión del socket. Si no hay socket activo
        // todavía, subscribeToAddress() es no-op y la dirección se
        // recoge igual en el próximo connectInternal() (que siempre
        // relee Room desde cero).
        batch.forEach { opk ->
            MessageSocketManager.subscribeToAddress(AddressCrypto.deriveOpkAddress(opk.publicKey))
        }
    }

    suspend fun replenishOpksIfNeeded(accountId: String) {
        val available = opkDao.countAvailable(accountId)
        if (available < opkLowWaterMark) {
            generateOpkBatch(accountId, opkBatchSize)
        }
    }

    suspend fun createInvitePayload(accountId: String): InvitePayload? = withContext(Dispatchers.Default) {
        val ownKeys = ownKeysDao.getByAccountId(accountId) ?: return@withContext null

        replenishOpksIfNeeded(accountId)
        val opk = opkDao.getNextAvailable(accountId) ?: return@withContext null

        val opkAddress = AddressCrypto.deriveOpkAddress(opk.publicKey)

        return@withContext InvitePayload(
            pendingOpkAddress = opkAddress,
            identityKeyPublic = ownKeys.identityKeyPublic,
            signedPrekeyPublic = ownKeys.signedPrekeyPublic,
            signedPrekeySignature = ownKeys.signedPrekeySignature,
            oneTimePrekeyId = opk.prekeyId,
            oneTimePrekeyPublic = opk.publicKey
        )
    }

    suspend fun consumeInvitePayload(
        myAccountId: String,
        payload: InvitePayload,
        alias: String
    ): Result<String> = withContext(Dispatchers.Default) {

        val myKeys = ownKeysDao.getByAccountId(myAccountId)
            ?: return@withContext Result.failure(IllegalStateException("No own keys found for this account"))

        val identityKeyPublicB = Base64.decode(payload.identityKeyPublic, Base64.NO_WRAP)
        val signedPrekeyPublicB = Base64.decode(payload.signedPrekeyPublic, Base64.NO_WRAP)
        val signatureB = Base64.decode(payload.signedPrekeySignature, Base64.NO_WRAP)

        val signatureValid = X3DHManager.verifyPrekeySignature(
            identityKeyPublic = identityKeyPublicB,
            prekeyPublic = signedPrekeyPublicB,
            signature = signatureB
        )

        if (!signatureValid) {
            return@withContext Result.failure(SecurityException("Invalid prekey signature -- possible tampering, aborting"))
        }

        android.util.Log.d("E2E_DEBUG", "A|consumeInvitePayload PAYLOAD-RECEIVED " +
                "payload.identityKeyPublic=${payload.identityKeyPublic.take(12)} " +
                "payload.signedPrekeyPublic=${payload.signedPrekeyPublic.take(12)} " +
                "payload.oneTimePrekeyId=${payload.oneTimePrekeyId}")

        val ephemeralKeyPair = X3DHManager.generateKeyPair()

        val oneTimePrekeyPublicB = payload.oneTimePrekeyPublic?.let {
            Base64.decode(it, Base64.NO_WRAP)
        }

        val sharedSecret = X3DHManager.calculateSharedSecretAsInitiator(
            identityKeyPrivateA = Base64.decode(myKeys.identityKeyPrivate, Base64.NO_WRAP),
            ephemeralKeyPrivateA = ephemeralKeyPair.privateKey,
            identityKeyPublicB = identityKeyPublicB,
            signedPrekeyPublicB = signedPrekeyPublicB,
            oneTimePrekeyPublicB = oneTimePrekeyPublicB
        )

        val mySessionId = AddressCrypto.deriveSessionId(sharedSecret, "INITIATOR")
        val peerSessionId = AddressCrypto.deriveSessionId(sharedSecret, "RESPONDER")

        // 🚀 AQUÍ: Ya no necesitas calcular nada con let { ... }.
        // Simplemente sacas el 'pendingOpkAddress' que ya calculó el creador del QR. ¡Es el mismo string exacto!
        val pendingOpkAddress = payload.pendingOpkAddress

        val initialDh = DoubleRatchetManager.computeRatchetDh(
            myRatchetPrivateKey = ephemeralKeyPair.privateKey,
            theirRatchetPublicKey = signedPrekeyPublicB
        )
        val firstStep = DoubleRatchetManager.ratchetStep(sharedSecret, initialDh)

        val now = System.currentTimeMillis()

        android.util.Log.d("E2E_DEBUG", "A|consumeInvitePayload " +
                "mySessionId=${mySessionId.take(12)} peerSessionId=${peerSessionId.take(12)} " +
                "pendingOpkAddress=${pendingOpkAddress?.take(12)} " +
                "rootKey=${Base64.encodeToString(firstStep.newRootKey, Base64.NO_WRAP).take(12)}")

        sessionDao.insert(
            ChatSessionEntity(
                accountId = myAccountId,
                peerSessionId = peerSessionId,
                mySessionId = mySessionId,
                alias = alias,
                isBlocked = false,
                isFavorite = false,
                pendingOpkAddress = pendingOpkAddress,
                rootKey = Base64.encodeToString(firstStep.newRootKey, Base64.NO_WRAP),
                chainKeySend = Base64.encodeToString(firstStep.newChainKey, Base64.NO_WRAP),
                chainKeyReceive = "",
                ratchetPrivateKey = ephemeralKeyPair.privateKeyBase64(),
                ratchetPublicKey = ephemeralKeyPair.publicKeyBase64(),
                remoteRatchetPublicKey = payload.signedPrekeyPublic,
                messageNumberSend = 0,
                messageNumberReceive = 0,
                pendingOneTimePrekeyId = payload.oneTimePrekeyId,
                createdAt = now,
                updatedAt = now
            )
        )

        android.util.Log.d("E2E_DEBUG", "A|consumeInvitePayload FULL peerSessionId=[$peerSessionId]")

        MessageSocketManager.subscribeToAddress(mySessionId)

        // Antes: return@withContext Result.success(Unit)
        // Ahora: devolvemos el peerSessionId -- es la PK real de esta
        // sesión en chat_sessions, y lo que la UI necesita para
        // navegar a la pantalla de chat correcta (ChatViewModel busca
        // mensajes por peerSessionId, no por pendingOpkAddress).
        return@withContext Result.success(peerSessionId)
    }

    suspend fun buildFirstMessage(
        myAccountId: String,
        peerSessionId: String,
        plaintext: String
    ): MessageEnvelope.FirstMessage? {

        val myKeys = ownKeysDao.getByAccountId(myAccountId) ?: return null

        val session = sessionDao.getByPeerSessionId(myAccountId, peerSessionId)
            ?: return null

        if (session.chainKeySend.isBlank()) {
            android.util.Log.e("E2E_DEBUG", "A|buildFirstMessage FAILED: chainKeySend is blank for peerSessionId=$peerSessionId")
            return null
        }

        val keyResult = DoubleRatchetManager.deriveMessageKeyBase64(session.chainKeySend)

        val plaintextBytes = plaintext.toByteArray(Charsets.UTF_8)
        val ciphertext = CipherUtils.encrypt(keyResult.messageKey, plaintextBytes)

        android.util.Log.d("E2E_DEBUG", "A|buildFirstMessage peerSessionId=$peerSessionId " +
                "usingChainKeySend=${session.chainKeySend.take(12)} " +
                "nextChainKeySend=${Base64.encodeToString(keyResult.nextChainKey, Base64.NO_WRAP).take(12)} " +
                "messageNumberSend=${session.messageNumberSend} -> ${session.messageNumberSend + 1} " +
                "myRatchetPub(sentAsEphemeral)=${session.ratchetPublicKey.take(12)} " +
                "opkIdUsed=${session.pendingOneTimePrekeyId} " +
                "sendingTo(pendingOpkAddress)=${session.pendingOpkAddress?.take(12)}")

        sessionDao.update(
            session.copy(
                chainKeySend = Base64.encodeToString(keyResult.nextChainKey, Base64.NO_WRAP),
                messageNumberSend = session.messageNumberSend + 1,
                updatedAt = System.currentTimeMillis()
            )
        )

        decryptedMessageDao.insert(
            DecryptedMessageEntity(
                accountId = myAccountId,
                sessionId = session.peerSessionId,
                content = plaintext,
                isOutgoing = true,
                isRead = true,
                timestamp = System.currentTimeMillis()
            )
        )

        return MessageEnvelope.FirstMessage(
            senderIdentityKeyPublic = myKeys.identityKeyPublic,
            senderEphemeralKeyPublic = session.ratchetPublicKey,
            oneTimePrekeyIdUsed = session.pendingOneTimePrekeyId,
            ciphertext = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        )
    }

    suspend fun receiveFirstMessage(
        myAccountId: String,
        envelope: MessageEnvelope.FirstMessage
    ): Result<String> {

        val myKeys = ownKeysDao.getByAccountId(myAccountId)
            ?: return Result.failure(IllegalStateException("No own keys found for this account"))

        val identityKeyPublicA = Base64.decode(envelope.senderIdentityKeyPublic, Base64.NO_WRAP)
        val ephemeralKeyPublicA = Base64.decode(envelope.senderEphemeralKeyPublic, Base64.NO_WRAP)

        var opkPrivate: ByteArray? = null
        var consumedOpk: OwnOneTimePrekeyEntity? = null
        if (envelope.oneTimePrekeyIdUsed != null) {
            val opk = opkDao.getByPrekeyId(myAccountId, envelope.oneTimePrekeyIdUsed)
            if (opk != null && !opk.used) {
                opkPrivate = Base64.decode(opk.privateKey, Base64.NO_WRAP)
                consumedOpk = opk
            }
        }

        android.util.Log.d(
            "E2E_DEBUG", "B|receiveFirstMessage BEFORE-DECRYPT " +
                    "opkIdUsed=${envelope.oneTimePrekeyIdUsed} opkFoundLocally=${opkPrivate != null} " +
                    "senderEphemeralPub=${envelope.senderEphemeralKeyPublic.take(12)}"
        )

        val sharedSecret = X3DHManager.calculateSharedSecretAsResponder(
            identityKeyPrivateB = Base64.decode(myKeys.identityKeyPrivate, Base64.NO_WRAP),
            signedPrekeyPrivateB = Base64.decode(myKeys.signedPrekeyPrivate, Base64.NO_WRAP),
            oneTimePrekeyPrivateB = opkPrivate,
            identityKeyPublicA = identityKeyPublicA,
            ephemeralKeyPublicA = ephemeralKeyPublicA
        )

        // B es RESPONDER (generó el QR). Sus direcciones:
        val mySessionId = AddressCrypto.deriveSessionId(sharedSecret, "RESPONDER")
        val peerSessionId = AddressCrypto.deriveSessionId(sharedSecret, "INITIATOR")

        val initialDh = DoubleRatchetManager.computeRatchetDh(
            myRatchetPrivateKey = Base64.decode(myKeys.signedPrekeyPrivate, Base64.NO_WRAP),
            theirRatchetPublicKey = ephemeralKeyPublicA
        )

        val firstStep = DoubleRatchetManager.ratchetStep(sharedSecret, initialDh)
        val keyResult = DoubleRatchetManager.deriveMessageKey(firstStep.newChainKey)
        val ciphertextBytes = Base64.decode(envelope.ciphertext, Base64.NO_WRAP)

        // =========================================================================
        // REFACTORIZACIÓN COMPLETA: Desciframos el texto plano directo (sin Gson)
        // =========================================================================
        val realPlaintext = try {
            val plaintextBytes = CipherUtils.decrypt(keyResult.messageKey, ciphertextBytes)
            String(plaintextBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            android.util.Log.e(
                "E2E_DEBUG", "B|receiveFirstMessage DECRYPT FAILED " +
                        "rootKey=${
                            Base64.encodeToString(firstStep.newRootKey, Base64.NO_WRAP).take(12)
                        } " +
                        "ciphertextLen=${ciphertextBytes.size}", e
            )
            return Result.failure(SecurityException("Failed to decrypt first message -- possible tampering or key mismatch"))
        }

        // Cambios de enrutamiento del socket
        consumedOpk?.let {
            val opkAddress = AddressCrypto.deriveOpkAddress(it.publicKey)
            MessageSocketManager.unsubscribeFromAddress(opkAddress)
        }
        MessageSocketManager.subscribeToAddress(mySessionId)

        if (envelope.oneTimePrekeyIdUsed != null) {
            opkDao.markUsedAndWipe(myAccountId, envelope.oneTimePrekeyIdUsed)
        }

        val now = System.currentTimeMillis()

        val defaultAlias = "Anonymous #${peerSessionId.take(6)}"

        val myRatchetKeyPair = X3DHManager.generateKeyPair()

        android.util.Log.d(
            "E2E_DEBUG", "B|receiveFirstMessage SUCCESS " +
                    "mySessionId=${mySessionId.take(12)} peerSessionId=${peerSessionId.take(12)} " +
                    "rootKey=${
                        Base64.encodeToString(firstStep.newRootKey, Base64.NO_WRAP).take(12)
                    } " +
                    "chainKeyReceive=${
                        Base64.encodeToString(keyResult.nextChainKey, Base64.NO_WRAP).take(12)
                    } " +
                    "myRatchetPub=${myRatchetKeyPair.publicKeyBase64().take(12)}"
        )

        // FIX: la sesión (fila padre de la FK) tiene que existir ANTES
        // de insertar cualquier mensaje que apunte a ella -- por eso
        // esto se movió arriba del decryptedMessageDao.insert() de
        // abajo. Antes, el orden era al revés y SQLite rechazaba el
        // insert del mensaje con FOREIGN KEY constraint failed, porque
        // peerSessionId todavía no existía en chat_sessions.
        sessionDao.insert(
            ChatSessionEntity(
                accountId = myAccountId,
                peerSessionId = peerSessionId,
                mySessionId = mySessionId,
                alias = defaultAlias,
                isBlocked = false,
                isFavorite = false,
                pendingOpkAddress = null,
                rootKey = Base64.encodeToString(firstStep.newRootKey, Base64.NO_WRAP),
                chainKeySend = "",
                chainKeyReceive = Base64.encodeToString(keyResult.nextChainKey, Base64.NO_WRAP),
                ratchetPrivateKey = myRatchetKeyPair.privateKeyBase64(),
                ratchetPublicKey = myRatchetKeyPair.publicKeyBase64(),
                remoteRatchetPublicKey = envelope.senderEphemeralKeyPublic,
                messageNumberSend = 0,
                messageNumberReceive = 1,
                createdAt = now,
                updatedAt = now
            )
        )

        // Ahora sí -- la fila padre ya existe, el insert del mensaje
        // puede satisfacer la FK.
        decryptedMessageDao.insert(
            DecryptedMessageEntity(
                accountId = myAccountId,
                sessionId = peerSessionId,
                content = realPlaintext,
                isOutgoing = false,
                isRead = false,
                timestamp = now
            )
        )

        return Result.success(realPlaintext)
    }

    suspend fun buildNormalMessage(
        myAccountId: String,
        peerSessionId: String,
        plaintext: String
    ): MessageEnvelope.NormalMessage? {
        // Buscamos la sesión directamente por su identificador criptográfico
        val session = sessionDao.getByPeerSessionId(myAccountId,peerSessionId) ?: return null
        if (session.chainKeySend.isBlank()) return null

        val keyResult = DoubleRatchetManager.deriveMessageKeyBase64(session.chainKeySend)
        val ciphertext = CipherUtils.encrypt(keyResult.messageKey, plaintext.toByteArray(Charsets.UTF_8))

        val newMessageNumber = session.messageNumberSend + 1

        android.util.Log.d("E2E_DEBUG", "SEND|buildNormalMessage peerSessionId=$peerSessionId " +
                "myRatchetPub=${session.ratchetPublicKey.take(12)} " +
                "usingChainKeySend=${session.chainKeySend.take(12)} " +
                "nextChainKeySend=${Base64.encodeToString(keyResult.nextChainKey, Base64.NO_WRAP).take(12)} " +
                "messageNumber=$newMessageNumber")

        // Evolucionamos la cadena de envío del Ratchet
        sessionDao.update(
            session.copy(
                chainKeySend = Base64.encodeToString(keyResult.nextChainKey, Base64.NO_WRAP),
                messageNumberSend = newMessageNumber,
                updatedAt = System.currentTimeMillis()
            )
        )

        // Guardamos en el historial local usando la sesión
        decryptedMessageDao.insert(
            DecryptedMessageEntity(
                accountId = myAccountId,
                sessionId = peerSessionId, // Reemplazó por completo a contactId
                content = plaintext,
                isOutgoing = true,
                isRead = true,
                timestamp = System.currentTimeMillis()
            )
        )

        return MessageEnvelope.NormalMessage(
            sessionId = session.peerSessionId,
            senderRatchetPublicKey = session.ratchetPublicKey,
            messageNumber = newMessageNumber,
            ciphertext = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        )
    }

    suspend fun receiveNormalMessage(
        envelope: MessageEnvelope.NormalMessage,
        myAccountId: String
    ): Result<String> { // Eliminamos por completo el parámetro contactId

        // Buscamos la sesión usando mySessionId (Tu dirección de escucha que viene en el sobre)
        var session = sessionDao.getByMySessionId(myAccountId,envelope.sessionId)
            ?: return Result.failure(IllegalStateException("No session found for this sessionId"))

        // Para guardar el mensaje en la base de datos local y rastrear logs, usamos el peerSessionId
        // que es la PK estable del hilo de esta conversación.
        val tunnelId = session.peerSessionId

        val ratchetTurned = envelope.senderRatchetPublicKey != session.remoteRatchetPublicKey

        android.util.Log.d("E2E_DEBUG", "RECV|receiveNormalMessage tunnelId=$tunnelId " +
                "envelope.senderRatchetPub=${envelope.senderRatchetPublicKey.take(12)} " +
                "envelope.messageNumber=${envelope.messageNumber} " +
                "session.remoteRatchetPub=${session.remoteRatchetPublicKey.take(12)} " +
                "session.chainKeyReceive.isBlank=${session.chainKeyReceive.isBlank()} " +
                "session.messageNumberReceive=${session.messageNumberReceive}")

        android.util.Log.d("E2E_DEBUG", "RECV|ratchetTurned=$ratchetTurned")

        if (ratchetTurned) {
            val theirNewRatchetPublic = Base64.decode(envelope.senderRatchetPublicKey, Base64.NO_WRAP)
            val myRatchetPrivate = Base64.decode(session.ratchetPrivateKey, Base64.NO_WRAP)

            val dhOutput = DoubleRatchetManager.computeRatchetDh(myRatchetPrivate, theirNewRatchetPublic)
            val rootBytes = Base64.decode(session.rootKey, Base64.NO_WRAP)
            val step = DoubleRatchetManager.ratchetStep(rootBytes, dhOutput)

            session = session.copy(
                rootKey = Base64.encodeToString(step.newRootKey, Base64.NO_WRAP),
                chainKeyReceive = Base64.encodeToString(step.newChainKey, Base64.NO_WRAP),
                remoteRatchetPublicKey = envelope.senderRatchetPublicKey,
                messageNumberReceive = 0
            )

            android.util.Log.d("E2E_DEBUG", "RECV|afterDhRatchet newRootKey=${session.rootKey.take(12)} " +
                    "newChainKeyReceive=${session.chainKeyReceive.take(12)} " +
                    "myRatchetPrivateUsed(pub)=${session.ratchetPublicKey.take(12)} " +
                    "theirNewRatchetPub=${envelope.senderRatchetPublicKey.take(12)}")
        }

        if (session.chainKeyReceive.isBlank()) {
            android.util.Log.e("E2E_DEBUG", "RECV|NO RECEIVING CHAIN tunnelId=$tunnelId -- chainKeyReceive is blank after ratchet check")
            return Result.failure(IllegalStateException("No receiving chain established yet"))
        }

        val expectedNext = session.messageNumberReceive + 1
        val skippedCount = envelope.messageNumber - expectedNext

        if (skippedCount < 0) {
            android.util.Log.w("E2E_DEBUG", "RECV|DUPLICATE/REPLAY tunnelId=$tunnelId " +
                    "envelope.messageNumber=${envelope.messageNumber} already processed (messageNumberReceive=${session.messageNumberReceive})")
            return Result.failure(IllegalStateException("Duplicate or replayed message, ignoring"))
        }

        if (skippedCount > 0) {
            android.util.Log.w("E2E_DEBUG", "RECV|SKIPPED MESSAGES DETECTED tunnelId=$tunnelId " +
                    "skippedCount=$skippedCount (catching up chain)")
        }

        var chainKeyBytes = Base64.decode(session.chainKeyReceive, Base64.NO_WRAP)
        repeat(skippedCount) {
            val skipped = DoubleRatchetManager.deriveMessageKey(chainKeyBytes)
            chainKeyBytes = skipped.nextChainKey
        }

        val keyResult = DoubleRatchetManager.deriveMessageKey(chainKeyBytes)
        val ciphertextBytes = Base64.decode(envelope.ciphertext, Base64.NO_WRAP)

        val plaintext = try {
            CipherUtils.decrypt(keyResult.messageKey, ciphertextBytes)
        } catch (e: Exception) {
            android.util.Log.e("E2E_DEBUG", "RECV|DECRYPT FAILED tunnelId=$tunnelId " +
                    "usingChainKeyReceive=${Base64.encodeToString(chainKeyBytes, Base64.NO_WRAP).take(12)} " +
                    "derivedMessageKey=${Base64.encodeToString(keyResult.messageKey, Base64.NO_WRAP).take(12)} " +
                    "envelope.messageNumber=${envelope.messageNumber} " +
                    "session.messageNumberReceive=${session.messageNumberReceive} " +
                    "skippedCount=$skippedCount " +
                    "ciphertextLen=${ciphertextBytes.size}", e)
            return Result.failure(SecurityException("Failed to decrypt message -- possible tampering or out-of-order delivery"))
        }

        // Guardamos los cambios criptográficos en la sesión
        sessionDao.update(
            session.copy(
                chainKeyReceive = Base64.encodeToString(keyResult.nextChainKey, Base64.NO_WRAP),
                messageNumberReceive = envelope.messageNumber,
                updatedAt = System.currentTimeMillis()
            )
        )

        val plaintextString = String(plaintext, Charsets.UTF_8)

        android.util.Log.d("E2E_DEBUG", "RECV|DECRYPT SUCCESS tunnelId=$tunnelId messageNumber=${envelope.messageNumber}")

        // Guardamos el mensaje asociándolo de manera segura al tunnelId (peerSessionId)
        decryptedMessageDao.insert(
            DecryptedMessageEntity(
                accountId = myAccountId,
                sessionId = tunnelId, // Mapeado con el nuevo nombre que le pusimos a la columna de mensajes
                content = plaintextString,
                isOutgoing = false,
                isRead = false,
                timestamp = System.currentTimeMillis()
            )
        )

        return Result.success(plaintextString)
    }

    suspend fun rotateRatchetKey(myAccountId: String,peerSessionId: String): Boolean {
        // Buscamos la sesión directamente por su identificador criptográfico único
        val session = sessionDao.getByPeerSessionId(myAccountId, peerSessionId) ?: return false

        val newRatchetKeyPair = X3DHManager.generateKeyPair()
        val theirRatchetPublic = Base64.decode(session.remoteRatchetPublicKey, Base64.NO_WRAP)

        val dhOutput = DoubleRatchetManager.computeRatchetDh(newRatchetKeyPair.privateKey, theirRatchetPublic)
        val rootBytes = Base64.decode(session.rootKey, Base64.NO_WRAP)
        val step = DoubleRatchetManager.ratchetStep(rootBytes, dhOutput)

        android.util.Log.d("E2E_DEBUG", "B|rotateRatchetKey peerSessionId=$peerSessionId " +
                "oldRatchetPub=${session.ratchetPublicKey.take(12)} " +
                "newRatchetPub=${newRatchetKeyPair.publicKeyBase64().take(12)} " +
                "theirRatchetPub(usedInDH)=${session.remoteRatchetPublicKey.take(12)} " +
                "oldRootKey=${session.rootKey.take(12)} " +
                "newRootKey=${Base64.encodeToString(step.newRootKey, Base64.NO_WRAP).take(12)} " +
                "newChainKeySend=${Base64.encodeToString(step.newChainKey, Base64.NO_WRAP).take(12)}")

        // Actualizamos el estado del Double Ratchet con las llaves rotadas
        sessionDao.update(
            session.copy(
                rootKey = Base64.encodeToString(step.newRootKey, Base64.NO_WRAP),
                chainKeySend = Base64.encodeToString(step.newChainKey, Base64.NO_WRAP),
                ratchetPrivateKey = newRatchetKeyPair.privateKeyBase64(),
                ratchetPublicKey = newRatchetKeyPair.publicKeyBase64(),
                messageNumberSend = 0,
                updatedAt = System.currentTimeMillis()
            )
        )

        return true
    }

    suspend fun isMyOwnOpk(accountId: String, opkPublicKey: String?): Boolean = withContext(Dispatchers.Default) {
        if (opkPublicKey.isNullOrBlank()) return@withContext false
        return@withContext opkDao.existsByPublicKey(accountId, opkPublicKey)
    }
}