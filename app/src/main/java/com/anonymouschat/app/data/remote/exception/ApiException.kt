package com.anonymouschat.app.data.remote.exception

class ApiException(
    val errorCode: String,
    override val message: String,
    val attemptsLeft: Int?
) : Exception(message)