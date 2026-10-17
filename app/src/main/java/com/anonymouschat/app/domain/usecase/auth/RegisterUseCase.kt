package com.anonymouschat.app.domain.usecase.auth

import com.anonymouschat.app.domain.model.User
import com.anonymouschat.app.domain.port.AuthPort

class RegisterUseCase(
    private val authPort: AuthPort
) {
    /**
     * username: public display name, shown to other users.
     * seedPhrase: the user's chosen passphrase (min length enforced
     * in the UI layer, e.g. RegisterViewModel/RegisterScreen) -- the
     * backend cannot validate its length since it never sees it,
     * only h1.
     */
    suspend operator fun invoke(username: String, seedPhrase: String): Result<User> {
        if (username.isBlank()) {
            return Result.failure(IllegalArgumentException("Username is required"))
        }
        if (seedPhrase.length < 10) {
            return Result.failure(IllegalArgumentException("Seed phrase must be at least 10 characters"))
        }

        return authPort.register(username.trim(), seedPhrase)
    }
}