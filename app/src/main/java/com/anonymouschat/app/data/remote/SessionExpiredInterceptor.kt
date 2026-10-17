package com.anonymouschat.app.data.remote

import android.content.Context
import android.util.Log
import com.anonymouschat.app.data.local.SessionStorage
import com.anonymouschat.app.data.remote.ws.MessageSocketManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.Interceptor
import okhttp3.Response

///**
// * Detecta un 401 en CUALQUIER respuesta HTTP (JWT vencido o inválido)
// * y dispara el mismo apagado que ya hacés manualmente al cerrar la app
// * (ON_STOP en NavGraph): limpia la sesión local, desconecta el socket,
// * y notifica a la UI para que mande al usuario a re-ingresar su seed
// * phrase -- en vez de dejar que la app quede "viva" pero rota,
// * fallando en silencio en cada request/reconexión siguiente.
// *
// * NO se aplica a /anonymouschat/auth/** -- esas rutas son públicas o
// * manejan sus propios códigos de error de negocio (login inválido,
// * etc.), un 401 ahí no significa "sesión vencida" de la misma forma.
//*/

class SessionExpiredInterceptor(
private val context: Context
) : Interceptor {

override fun intercept(chain: Interceptor.Chain): Response {
val request = chain.request()
val response = chain.proceed(request)

val path = request.url.encodedPath
val isAuthEndpoint = path.contains("/anonymouschat/auth/")

if (response.code == 401 && !isAuthEndpoint) {
Log.w("SessionExpired", "401 recibido en $path -- cerrando sesión localmente")

CoroutineScope(Dispatchers.IO).launch {
try {
SessionStorage.clearSession(context)
MessageSocketManager.disconnect()
} catch (e: Exception) {
Log.e("SessionExpired", "Error al limpiar sesión tras 401", e)
}
}

SessionExpiredNotifier.notifySessionExpired()
}

return response
}
}