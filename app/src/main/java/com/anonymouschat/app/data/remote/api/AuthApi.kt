package com.anonymouschat.app.data.remote.api

import com.anonymouschat.app.data.remote.dto.request.LoginRequest
import com.anonymouschat.app.data.remote.dto.request.RegisterRequest
import com.anonymouschat.app.data.remote.dto.request.SaltRequest
import com.anonymouschat.app.data.remote.dto.response.RegisterResponse
import com.anonymouschat.app.data.remote.dto.response.SaltResponse
import retrofit2.http.PATCH
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface AuthApi {

    /**
     * STEP 1 of registration (and reused before login). The id is
     * already generated client-side; the backend returns the
     * server_salt associated with it.
     */
    @POST("anonymouschat/auth/salt/request")
    suspend fun requestSalt(
        @Body request: SaltRequest,
        @Header("X-Device-Id") deviceId: String
    ): Response<SaltResponse>

    /**
     * LOGIN, STEP 1 -- fetches the server_salt of an existing account.
     * No deviceId needed here -- rate limiting for this path is by id.
     */
    @POST("anonymouschat/auth/login/salt")
    suspend fun getSaltForLogin(
        @Body request: SaltRequest
    ): Response<SaltResponse>

    /**
     * STEP 2 of registration. h1 is already computed client-side via
     * CryptoManager -- the seed phrase and pepper never leave the device.
     */
    @POST("anonymouschat/auth/register")
    suspend fun register(
        @Body request: RegisterRequest,
        @Header("X-Device-Id") deviceId: String
    ): Response<RegisterResponse>

    @POST("anonymouschat/auth/login")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<RegisterResponse>

    /**
     * Devuelve la clave pública RSA vigente para firma ciega + su
     * epoch actual. Se pide una vez antes de cegar un lote de tokens
     * -- si el lote tarda más de lo esperado y el epoch rota en el
     * medio, el server simplemente rechaza esos blind-token requests
     * puntuales (ver keyEpoch en BlindTokenRequest) y el cliente
     * reintenta pidiendo la clave de nuevo.
     */
    @retrofit2.http.GET("anonymouschat/auth/blind-pubkey")
    suspend fun getBlindPublicKey(): Response<com.anonymouschat.app.data.remote.dto.response.BlindPubKeyResponse>

    /**
     * BATCH -- una sola request firma todo el lote de tokens ciegos
     * pedidos, en vez de una petición HTTP por token.
     */
    @POST("anonymouschat/auth/blind-token")
    suspend fun requestBlindTokenBatch(
        @Body request: com.anonymouschat.app.data.remote.dto.request.BlindTokenBatchRequest
    ): Response<com.anonymouschat.app.data.remote.dto.response.BlindTokenBatchResponse>

    /**
     * Activa/desactiva el "modo pánico" (security wipe) para la
     * cuenta autenticada. Requiere JWT -- el accountId lo saca el
     * backend del Principal verificado, nunca se manda en el body.
     */
    @PATCH("anonymouschat/auth/security-wipe")
    suspend fun setSecurityWipe(
        @Body request: com.anonymouschat.app.data.remote.dto.request.SecurityWipeRequest
    ): Response<com.anonymouschat.app.data.remote.dto.response.SecurityWipeResponse>

    /**
     * Lee el estado actual del "modo pánico" -- se llama al abrir
     * Settings, para que el switch siempre refleje la verdad del
     * servidor.
     */
    @retrofit2.http.GET("anonymouschat/auth/security-wipe")
    suspend fun getSecurityWipe(): Response<com.anonymouschat.app.data.remote.dto.response.SecurityWipeResponse>
}