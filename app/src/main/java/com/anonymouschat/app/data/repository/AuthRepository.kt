package com.anonymouschat.app.data.repository

import android.content.Context
import com.anonymouschat.app.data.local.crypto.auth.CryptoManager
import com.anonymouschat.app.data.local.DeviceIdManager
import com.anonymouschat.app.data.local.Identity
import com.anonymouschat.app.data.local.IdentityStorage
import com.anonymouschat.app.data.local.SessionStorage
import com.anonymouschat.app.data.remote.api.AuthApi
import com.anonymouschat.app.data.remote.dto.request.LoginRequest
import com.anonymouschat.app.data.remote.dto.request.RegisterRequest
import com.anonymouschat.app.data.remote.dto.request.SaltRequest
import com.anonymouschat.app.data.remote.util.safeApiCall
import com.anonymouschat.app.domain.model.User
import com.anonymouschat.app.data.remote.dto.request.SecurityWipeRequest
import com.anonymouschat.app.domain.port.AuthPort
import com.anonymouschat.app.data.local.AnonTokenStorage
import com.anonymouschat.app.data.local.crypto.network.AnonTokenManager

class AuthRepository(
    private val api: AuthApi,
    private val context: Context
) : AuthPort {

    // agregar como propiedad de la clase:
    private val anonTokenManager = AnonTokenManager(api, context)

    // dentro de register(), en el .onSuccess { } existente, después de SessionStorage.saveTokens:
    // (mismo bloque para login())
    /**
     * The backend NEVER receives or stores the username. It only ever
     * sees: id (UUID), h1, and server_salt. The username is generated
     * here, stays in IdentityStorage on this device, and is never sent
     * over the network in any request.
     */
    override suspend fun register(username: String, seedPhrase: String): Result<User> {
        val deviceId = DeviceIdManager.getOrCreateDeviceId(context)
        val id = CryptoManager.generateId()
        val pepper = CryptoManager.generatePepper()

        val saltResult = safeApiCall { api.requestSalt(SaltRequest(id), deviceId) }
        val serverSalt = saltResult.getOrElse { return Result.failure(it) }.serverSalt

        val h1 = CryptoManager.computeH1(seedPhrase, pepper, serverSalt)

        // Body sent to the backend: { id, h1 } -- no username, ever.
        return safeApiCall { api.register(RegisterRequest(id, h1), deviceId) }
            .onSuccess { body ->
                val newIdentity = Identity(
                    id = body.id,
                    pepper = pepper,
                    username = username
                )

                IdentityStorage.saveIdentity(context, newIdentity)
                SessionStorage.saveTokens(context, body.accessToken)

                anonTokenManager.replenishIfNeeded()
            }
            .map { body -> User(id = body.id, username = username) }
    }

    override suspend fun login(seedPhrase: String): Result<User> {

        val activeIdentity = IdentityStorage.getActiveIdentity(context)
            ?: return Result.failure(Exception("No identity found on this device. Please register first."))

        val id = activeIdentity.id
        val pepper = activeIdentity.pepper

        val saltResult = safeApiCall { api.getSaltForLogin(SaltRequest(id)) }
        val serverSalt = saltResult.getOrElse { return Result.failure(it) }.serverSalt

        val h1 = CryptoManager.computeH1(seedPhrase, pepper, serverSalt)

        return safeApiCall { api.login(LoginRequest(id, h1)) }
            .onSuccess { body ->
                IdentityStorage.setActiveId(context, id)
                SessionStorage.saveTokens(context, body.accessToken)

                anonTokenManager.replenishIfNeeded()
            }
            .map { body ->
                // Username comes from the local vault, never from the
                // backend response -- the backend doesn't know it.
                User(id = body.id, username = activeIdentity.username)
            }
    }

    /**
     * Single point of truth for logout. Clears the volatile session
     * (access token) AND the active-id pointer in one place, so no
     * ViewModel needs to remember to touch both IdentityStorage and
     * SessionStorage separately. The identity vault itself (pepper,
     * username, the account's existence) is left completely intact --
     * only "which account is currently active" and "is there a live
     * session" are cleared.
     */
    override suspend fun logout(): Result<Unit> {
        IdentityStorage.clearActiveId(context)
        SessionStorage.clearSession(context)
        AnonTokenStorage.clear(context)
        return Result.success(Unit)
    }

    /**
     * Activa/desactiva el borrado automático de la cuenta al 5to
     * intento fallido de login (ver AuthService.login en el backend).
     * Requiere sesión activa (JWT vigente) -- AuthInterceptor lo
     * adjunta automáticamente.
     */
    suspend fun setSecurityWipe(enabled: Boolean): Result<Boolean> {
        return safeApiCall { api.setSecurityWipe(SecurityWipeRequest(enabled)) }
            .map { body -> body.enabled }
    }

    /**
     * Lee el estado actual del "modo pánico" desde el servidor. Se
     * llama al abrir Settings -- no se cachea localmente a propósito,
     * para que el switch nunca muestre un estado desincronizado.
     */
    suspend fun getSecurityWipe(): Result<Boolean> {
        return safeApiCall { api.getSecurityWipe() }
            .map { body -> body.enabled }
    }

    override fun hasIdentity(): Boolean {
        val activeId = IdentityStorage.getActiveId(context)
        val allIdentities = IdentityStorage.getAllIdentities(context)

        return !activeId.isNullOrBlank() && allIdentities.containsKey(activeId)
    }

    override fun getActiveIdentity(): Identity? {
        val activeId = IdentityStorage.getActiveId(context) ?: return null
        return IdentityStorage.getAllIdentities(context)[activeId]
    }

    override fun hasActiveSession(): Boolean = SessionStorage.hasActiveSession(context)
}