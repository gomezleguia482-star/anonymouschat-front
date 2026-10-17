package com.anonymouschat.app.data.remote.util

import retrofit2.Response
import  com.anonymouschat.app.data.remote.exception.ApiException

suspend fun <T> safeApiCall(call: suspend () -> Response<T>): Result<T> {
    return try {
        val response = call()
        response.toResult()
    } catch (e: Exception) {

        if (e is ApiException) return Result.failure(e)

        val message = when (e) {
            is java.io.IOException,
            is java.net.UnknownHostException -> "Server is currently unreachable."
            is java.net.ConnectException -> "Unable to connect to the server."
            else -> "An unexpected error occurred."
        }
        Result.failure(Exception(message))
    }
}