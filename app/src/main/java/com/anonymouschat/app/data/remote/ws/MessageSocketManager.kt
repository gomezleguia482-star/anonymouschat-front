package com.anonymouschat.app.data.remote.ws

import android.content.Context
import android.util.Log
import com.anonymouschat.app.data.RetrofitClient
import com.anonymouschat.app.data.local.AnonTokenStorage
import com.anonymouschat.app.data.local.IdentityStorage
import com.anonymouschat.app.data.local.crypto.AddressCrypto
import com.anonymouschat.app.data.local.crypto.network.AnonTokenManager
import com.anonymouschat.app.data.local.db.AppDatabase
import com.anonymouschat.app.data.remote.api.AuthApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.hildan.krossbow.stomp.StompClient
import org.hildan.krossbow.stomp.StompSession
import org.hildan.krossbow.stomp.config.HeartBeat
import org.hildan.krossbow.stomp.sendText
import java.net.URLEncoder
import org.hildan.krossbow.stomp.subscribeText
import org.hildan.krossbow.websocket.okhttp.OkHttpWebSocketClient
import kotlin.math.min
import kotlin.math.pow
import kotlin.time.Duration.Companion.seconds

/**
 * FASE 1 -- ADDRESS-BASED ROUTING.
 *
 * ANTES: una sola suscripción fija a /user/queue/messages.deliver,
 * ruteada por accountId (el server sabía "esto es para X").
 *
 * AHORA: N suscripciones dinámicas, una por cada /topic/inbox.{direccion}
 * -- una por cada mySessionId de contacto ya establecido, MÁS una por
 * cada OPK propio todavía sin usar (ver AddressCrypto). El server
 * nunca ve accountId para rutear, solo republica en el topic exacto.
 *
 * Todas las suscripciones emiten al MISMO _directEnvelopes compartido
 * -- LiveEnvelopeProcessor no necesita saber que ahora hay N canales
 * en vez de uno, sigue viendo un solo flujo unificado.
 *
 * Suscripciones nuevas se pueden agregar EN CALIENTE con
 * subscribeToAddress() -- necesario para cuando se agrega un contacto
 * nuevo (mySessionId recién calculado) o se repone el pool de OPKs,
 * sin tener que reconectar el socket entero.
 *
 * FASE 2 -- CONEXIÓN ANÓNIMA POR FIRMA CIEGA.
 *
 * ANTES: el socket se conectaba mandando el JWT real como query param
 * (?token=...) -- eso ataba criptográficamente "quién sos" (accountId
 * verificado en el JWT) con "cuándo te conectaste", dato que el server
 * podía loguear y correlacionar con qué direcciones empezaron a recibir
 * mensajes justo después.
 *
 * AHORA: el socket se conecta con un token anónimo de un solo uso
 * (AnonToken: T + firma ciega del server sobre T) sacado de
 * AnonTokenStorage. El JWT real NUNCA llega al WebSocket -- solo se usa,
 * de forma separada y por HTTP, para pedirle al server que firme (a
 * ciegas) un lote de tokens nuevos (ver AnonTokenManager). El server
 * puede verificar que la firma es válida ("esto lo firmé yo, para algún
 * usuario legítimo") pero no tiene forma de vincular ese token con la
 * request HTTP original que sí llevaba el JWT -- se cegó antes de
 * mandarse.
 *
 * El pool se repone solo (mismo patrón que los OPKs de KeyManager):
 * bajo el low-water-mark, se pide un lote nuevo mientras el JWT siga
 * vigente. Si el pool se vacía del todo (caso raro, ej. muchas
 * reconexiones seguidas sin red para reponer), se intenta un
 * generateBatch() de emergencia antes de rendirse.
 */
object MessageSocketManager {

    private const val TAG = "SOCKET_LOG"
    private const val WS_BASE_URL = "ws://groove-computing-knowledge-essence.trycloudflare.com/ws"
    private const val INBOX_TOPIC_PREFIX = "/topic/inbox."

    private const val RECONNECT_BASE_DELAY_MS = 1000L
    private const val RECONNECT_MAX_DELAY_MS = 30_000L

    private val HEART_BEAT = HeartBeat(10.seconds, 10.seconds)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var session: StompSession? = null
    private var isConnecting = false
    private var manuallyDisconnected = false
    private var connectionJob: Job? = null
    private var reconnectAttempt = 0

    private var appContext: Context? = null

    // Direcciones actualmente suscritas, con su Job de collect --
    // permite tanto evitar duplicados como cancelar limpio al
    // desconectar. Protegido por subscriptionsMutex porque
    // subscribeToAddress() puede llamarse desde cualquier hilo de la
    // app (ej. justo después de escanear un QR).
    private val activeSubscriptions = mutableMapOf<String, Job>()
    private val subscriptionsMutex = Mutex()

    private val _newMessageEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val newMessageEvents: SharedFlow<Unit> = _newMessageEvents

    private val _directEnvelopes = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val directEnvelopes: SharedFlow<String> = _directEnvelopes

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    // Se crea una sola vez por proceso -- AuthApi ya trae el
    // AuthInterceptor que adjunta el JWT automáticamente, así que
    // AnonTokenManager.generateBatch() puede llamarse en cualquier
    // momento sin pasar el token a mano.
    private fun anonTokenManager(context: Context): AnonTokenManager {
        val authApi = RetrofitClient.create(context).create(AuthApi::class.java)
        return AnonTokenManager(authApi, context)
    }

    fun connect(context: Context) {
        appContext = context.applicationContext
        manuallyDisconnected = false

        if (session != null || isConnecting) {
            Log.d(TAG, "Conexión omitida: ya conectado o intentando conectar.")
            return
        }

        connectionJob?.cancel()
        connectionJob = scope.launch {
            connectInternal()
        }
    }

    private suspend fun connectInternal() {
        val context = appContext ?: run {
            Log.e(TAG, "Error: no hay contexto de aplicación guardado, no se puede conectar.")
            return
        }

        // ANTES: val token = SessionStorage.getAccessToken(context) -- el
        // JWT real ya NO se usa acá. La credencial del socket es un
        // AnonToken de un solo uso sacado del pool.
        var anonToken = AnonTokenStorage.takeOne(context)

        if (anonToken == null) {
            Log.w(TAG, "⚠️ Pool de tokens anónimos vacío -- generando lote de emergencia antes de conectar.")
            anonTokenManager(context).generateBatch(8)
            anonToken = AnonTokenStorage.takeOne(context)
        }

        if (anonToken == null) {
            Log.e(TAG, "Error: no se pudo obtener ningún token anónimo (¿JWT vencido? ¿sin red?). Abortando conexión.")
            handleConnectionLost()
            return
        }

        isConnecting = true
        _isConnected.value = false

        try {
            Log.d(TAG, "Iniciando cliente STOMP (intento #${reconnectAttempt + 1}, epoch=${anonToken.keyEpoch})...")

            val client = StompClient(OkHttpWebSocketClient()) {
                heartBeat = HEART_BEAT
            }

            // Credencial anónima: token + firma ciega, NUNCA el JWT.
            // El server valida (token, sig) contra la clave pública del
            // epoch indicado -- si es válida, sabe que es un usuario
            // legítimo pero no CUÁL, porque nunca vio este token sin
            // cegar durante el paso de emisión.

            val encodedToken = URLEncoder.encode(anonToken.token, "UTF-8")
            val encodedSig = URLEncoder.encode(anonToken.signature, "UTF-8")

            val fullUrl = "$WS_BASE_URL?anonToken=$encodedToken&sig=$encodedSig&epoch=${anonToken.keyEpoch}"
            Log.d(TAG, "Intentando conectar de forma anónima (epoch=${anonToken.keyEpoch})")

            val newSession = client.connect(fullUrl)
            session = newSession
            isConnecting = false
            _isConnected.value = true

            val wasReconnect = reconnectAttempt > 0
            reconnectAttempt = 0

            Log.d(TAG, "✅ ¡CONEXIÓN STOMP ESTABLECIDA EXITOSAMENTE (anónima)!")

            if (wasReconnect) {
                Log.d(TAG, "🔄 Reconectado tras una caída -- disparando fetch de sincronización.")
                _newMessageEvents.emit(Unit)
            }

            // Reponemos el pool en background apenas conectamos --
            // consumimos un token recién, así que si quedamos bajo el
            // low-water-mark, pedimos más mientras el JWT siga vigente.
            // No bloquea la conexión: corre en paralelo.
            scope.launch {
                anonTokenManager(context).replenishIfNeeded()
            }

            // Canal de timbre legado -- se mantiene por compatibilidad,
            // ver nota en WebSocketConfig del server.
            scope.launch {
                try {
                    val subscription = newSession.subscribeText("/user/queue/messages")
                    Log.d(TAG, "🔔 Suscrito a /user/queue/messages (timbre)")
                    subscription.collect { texto ->
                        Log.d(TAG, "🎉 ¡TIMBRE RECIBIDO! -> Contenido: $texto")
                        _newMessageEvents.emit(Unit)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error en la suscripción de timbre", e)
                }
            }

            // Limpiamos suscripciones de una sesión anterior (si las
            // hubiera quedado colgadas) antes de reconstruir la lista
            // completa para esta conexión nueva.
            subscriptionsMutex.withLock {
                activeSubscriptions.values.forEach { it.cancel() }
                activeSubscriptions.clear()
            }

            val addresses = collectAllAddresses(context)
            Log.d(TAG, "📍 Suscribiendo a ${addresses.size} direcciones de inbox")
            addresses.forEach { address -> subscribeToAddressInternal(newSession, address) }

            // Mantiene viva la corrutina de conexión -- si esta
            // suscripción especial (timbre legado) cae, todo el bloque
            // try cae con ella y dispara reconexión. Las suscripciones
            // por dirección corren en sus propios launch() y no
            // bloquean acá.
            newSession.subscribeText("/user/queue/messages").collect { }

            Log.d(TAG, "⚠️ El stream de suscripción terminó inesperadamente.")
            handleConnectionLost()
        } catch (e: Exception) {
            Log.e(TAG, "❌ ¡HUBO UN ERROR EN LA CONEXIÓN DEL SOCKET!")
            Log.e(TAG, "Mensaje de error: ${e.message}")
            Log.e(TAG, "Causa del error: ${e.cause}", e)
            handleConnectionLost()
        } finally {
            isConnecting = false
        }
    }

    /**
     * Arma la lista completa de direcciones a escuchar en este
     * momento: mySessionId de cada contacto ya establecido + hash de
     * cada OPK propio todavía sin usar.
     */
    private suspend fun collectAllAddresses(context: Context): List<String> {
        val db = AppDatabase.getInstance(context)
        val myAccountId = IdentityStorage.getActiveId(context)
            ?: return emptyList()

        val sessionAddresses = db.chatSessionDao().getAll(myAccountId).map { it.mySessionId }

        val opkAddresses = db.ownOneTimePrekeyDao()
            .getAllAvailable(myAccountId)
            .map { AddressCrypto.deriveOpkAddress(it.publicKey) }

        return sessionAddresses + opkAddresses
    }

    /**
     * Suscribe a UNA dirección nueva EN CALIENTE, sin tocar las demás
     * ni reconectar el socket. Llamar después de:
     *   - consumeInvitePayload() / receiveFirstMessage() -- nueva
     *     mySessionId de un contacto recién establecido.
     *   - replenishOpksIfNeeded() -- nuevos OPKs disponibles.
     * No-op si el socket no está conectado (la dirección se recogerá
     * de todos modos en el próximo connectInternal() vía
     * collectAllAddresses(), que siempre lee el estado actual de Room).
     */
    fun subscribeToAddress(address: String) {
        val currentSession = session ?: run {
            Log.d(TAG, "subscribeToAddress: sin sesión activa, se recogerá en la próxima conexión.")
            return
        }
        scope.launch {
            subscribeToAddressInternal(currentSession, address)
        }
    }

    /**
     * Desuscribe UNA dirección puntual -- usado cuando un OPK se
     * consume (ver KeyManager.receiveFirstMessage): se deja de
     * escuchar esa dirección temporal una vez que ya se resolvió en
     * una mySessionId permanente.
     */
    fun unsubscribeFromAddress(address: String) {
        scope.launch {
            subscriptionsMutex.withLock {
                activeSubscriptions.remove(address)?.cancel()
                Log.d(TAG, "🔕 Desuscrito de dirección ${address.take(12)}")
            }
        }
    }

    private suspend fun subscribeToAddressInternal(stompSession: StompSession, address: String) {
        subscriptionsMutex.withLock {
            if (activeSubscriptions.containsKey(address)) {
                return // ya suscrito, no duplicar
            }

            val job = scope.launch {
                try {
                    val topic = INBOX_TOPIC_PREFIX + address
                    val subscription = stompSession.subscribeText(topic)
                    Log.d(TAG, "📬 Suscrito a $topic")
                    subscription.collect { envelopeBase64 ->
                        Log.d(TAG, "📨 SOBRE RECIBIDO EN VIVO en ${address.take(12)} -- longitud=${envelopeBase64.length}")
                        _directEnvelopes.emit(envelopeBase64)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error en la suscripción a dirección ${address.take(12)}", e)
                }
            }

            activeSubscriptions[address] = job
        }
    }

    /**
     * Manda un sobre cifrado directo por el socket ya abierto, a
     * /app/chat.send. payloadJson debe ser el JSON de
     * SendMessageRequestDto: {"recipientAddress": "...",
     * "encryptedEnvelope": "..."}. El backend decide del otro lado si
     * lo entrega en vivo (topic activo) o lo guarda en Redis.
     */
    suspend fun sendEnvelope(payloadJson: String): Boolean {
        val currentSession = session
        if (currentSession == null) {
            Log.e(TAG, "sendEnvelope: no hay sesión activa, no se puede enviar.")
            return false
        }

        return try {
            currentSession.sendText("/app/chat.send", payloadJson)
            Log.d(TAG, "📤 Envelope enviado por socket correctamente.")
            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error al enviar por socket", e)
            false
        }
    }

    private suspend fun handleConnectionLost() {
        session = null
        _isConnected.value = false

        subscriptionsMutex.withLock {
            activeSubscriptions.values.forEach { it.cancel() }
            activeSubscriptions.clear()
        }

        if (manuallyDisconnected) {
            Log.d(TAG, "Desconexión manual -- no se reintenta.")
            return
        }

        val delayMs = min(
            RECONNECT_BASE_DELAY_MS * 2.0.pow(reconnectAttempt).toLong(),
            RECONNECT_MAX_DELAY_MS
        )
        reconnectAttempt++

        Log.d(TAG, "Reintentando conexión en ${delayMs}ms (intento #$reconnectAttempt)...")
        delay(delayMs)

        if (!manuallyDisconnected) {
            connectInternal()
        }
    }

    fun reconnect(context: Context) {
        appContext = context.applicationContext
        manuallyDisconnected = false
        reconnectAttempt = 0

        connectionJob?.cancel()
        connectionJob = scope.launch {
            Log.d(TAG, "Forzando reconexión...")
            disconnectInternal()
            delay(500)
            connectInternal()
        }
    }

    suspend fun disconnect() {
        manuallyDisconnected = true
        connectionJob?.cancel()
        disconnectInternal()
    }

    private suspend fun disconnectInternal() {
        try {
            Log.d(TAG, "Cerrando sesión del socket...")
            session?.disconnect()
        } catch (e: Exception) {
            Log.e(TAG, "Error al desconectar", e)
        } finally {
            session = null
            _isConnected.value = false
            subscriptionsMutex.withLock {
                activeSubscriptions.values.forEach { it.cancel() }
                activeSubscriptions.clear()
            }
        }
    }
}