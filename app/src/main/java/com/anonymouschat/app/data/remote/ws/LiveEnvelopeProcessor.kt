package com.anonymouschat.app.data.remote.ws

import android.content.Context
import android.util.Log
import com.anonymouschat.app.data.local.IdentityStorage
import com.anonymouschat.app.data.repository.MessageRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * ÚNICO punto de la app que escucha MessageSocketManager.directEnvelopes.
 *
 * Por qué existe esto: un MutableSharedFlow emite a CADA colector activo
 * por separado. Antes, ChatViewModel Y ContactsViewModel tenían CADA UNO
 * su propio `directEnvelopes.collect{}` -- si ambas pantallas estaban
 * vivas a la vez (Contacts en el back stack + Chat abierto), el MISMO
 * sobre cifrado se procesaba dos veces. Para un FirstMessage
 * específicamente, el primer intento exitoso consume y borra el
 * one-time-prekey, así que el segundo intento recalcula X3DH SIN ese
 * OPK, obtiene un shared secret distinto, y falla con
 * AEADBadTagException -- aunque el primer intento ya haya guardado el
 * mensaje correctamente.
 *
 * Centralizar el consumo acá garantiza que cada sobre se procese
 * exactamente una vez, sin importar cuántas pantallas estén abiertas.
 * Las pantallas (ChatViewModel, ContactsViewModel) YA NO deben tener su
 * propio `directEnvelopes.collect{}` -- se enteran del resultado
 * observando Room de forma reactiva (decryptedMessageDao,
 * localContactDao), que es justo lo que ya hacían para pintar la UI.
 */
object LiveEnvelopeProcessor {

    private const val TAG = "LIVE_ENVELOPE"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var listenerJob: Job? = null

    /**
     * Arrancar UNA sola vez, desde Application.onCreate() -- ver
     * AnonymousChatApplication. Llamar de nuevo es seguro (cancela el
     * listener anterior antes de crear uno nuevo), pero no debería hacer
     * falta si se llama una sola vez a nivel de app.
     */
    fun start(context: Context) {
        val appContext = context.applicationContext

        listenerJob?.cancel()
        listenerJob = scope.launch {
            MessageSocketManager.directEnvelopes.collect { envelopeBase64 ->
                try {
                    Log.d(TAG, "📥 Sobre recibido del SharedFlow, longitud=${envelopeBase64.length}")

                    val myAccountId = IdentityStorage.getActiveId(appContext)
                    Log.d(TAG, "myAccountId resuelto por IdentityStorage.getActiveId() = $myAccountId")

                    if (myAccountId.isNullOrBlank()) {
                        Log.w(TAG, "Sobre recibido pero no hay cuenta activa -- se descarta.")
                        return@collect
                    }

                    val repository = MessageRepository.getInstance(appContext)
                    Log.d(TAG, "Llamando a processLiveEnvelope...")

                    repository.processLiveEnvelope(myAccountId, envelopeBase64)
                        .onSuccess {
                            Log.d(TAG, "✅ Sobre procesado con éxito.")
                        }
                        .onFailure { e ->
                            Log.e(TAG, "❌ Error procesando sobre en vivo: ${e.message}", e)
                        }
                } catch (e: Exception) {
                    // CRÍTICO: sin este catch, una excepción acá mata el
                    // collector completo -- y como este es el ÚNICO
                    // lugar que escucha directEnvelopes, todos los
                    // sobres siguientes se perderían en silencio, sin
                    // ningún error visible en pantalla.
                    Log.e(TAG, "💥 Excepción no controlada procesando sobre en vivo -- el listener SIGUE VIVO gracias a este catch", e)
                }
            }
        }
    }

    fun stop() {
        listenerJob?.cancel()
        listenerJob = null
    }
}