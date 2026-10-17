package com.anonymouschat.app.data.remote

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * Puente entre la capa de red (donde se detecta un 401) y la capa de
 * UI (donde vive AppViewModel.isAppLocked, que ya maneja la navegación
 * a SEED_PHRASE -- ver NavGraph, mismo mecanismo que usa el
 * LifecycleEventObserver de ON_STOP).
 *
 * Un objeto singleton simple porque RetrofitClient.create(context) se
 * llama en varios lugares de la app (no es una instancia única
 * compartida) -- este SharedFlow sí es compartido por todo el proceso,
 * así que cualquier request de cualquier repositorio que reciba un 401
 * termina en el mismo lugar.
 */
object SessionExpiredNotifier {
    private val _sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionExpired: SharedFlow<Unit> = _sessionExpired

    // Renombrado de notify() -- java.lang.Object ya declara un
    // notify() nativo/final (el del wait/notify de sincronización de
    // hilos), y como todo en Kotlin hereda de Object en la JVM, un
    // método llamado igual con la misma firma choca ("accidental
    // override"). notifySessionExpired() evita el choque sin cambiar
    // nada de la lógica.
    fun notifySessionExpired() {
        _sessionExpired.tryEmit(Unit)
    }
}