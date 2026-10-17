package com.anonymouschat.app.domain.usecase.auth

import com.anonymouschat.app.domain.model.User
import com.anonymouschat.app.domain.port.AuthPort
import com.anonymouschat.app.data.local.Identity

class LoginUseCase(
    private val authPort: AuthPort
) {
    /** Login principal usando la frase semilla */
    suspend operator fun invoke(seedPhrase: String): Result<User> {
        if (seedPhrase.isBlank()) {
            return Result.failure(IllegalArgumentException("Seed phrase is required"))
        }
        return authPort.login(seedPhrase)
    }

    /** Logout del sistema */
    suspend fun logout(): Result<Unit> {
        return authPort.logout()
    }

    /** Obtener la identidad activa desde el storage */
    fun getActiveIdentity(): Identity? {
        return authPort.getActiveIdentity()
    }
}