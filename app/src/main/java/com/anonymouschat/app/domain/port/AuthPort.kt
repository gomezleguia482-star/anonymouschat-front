package com.anonymouschat.app.domain.port

import com.anonymouschat.app.domain.model.User
import com.anonymouschat.app.data.local.Identity

interface AuthPort {

    /**
     * Full registration flow: generates id + pepper locally, requests
     * server_salt, computes h1, sends register request, and persists
     * the resulting identity + session on success.
     */
    suspend fun register(username: String, seedPhrase: String): Result<User>

    /**
     * Full login flow: reads the already-persisted id + pepper,
     * requests server_salt for that id, computes h1, sends login
     * request, and persists the resulting session on success.
     */
    suspend fun login(seedPhrase: String): Result<User>

    suspend fun logout(): Result<Unit>

    /** True if this device already has a permanent identity (id + pepper). */
    fun hasIdentity(): Boolean

    fun getActiveIdentity(): Identity?

    /** True if there's an active session (access/refresh tokens present). */
    fun hasActiveSession(): Boolean
}