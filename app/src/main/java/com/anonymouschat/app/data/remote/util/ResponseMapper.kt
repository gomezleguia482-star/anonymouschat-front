package com.anonymouschat.app.data.remote.util

import com.anonymouschat.app.data.remote.dto.response.ErrorResponse
import com.anonymouschat.app.data.remote.exception.ApiException
import com.google.gson.Gson
import retrofit2.Response

fun <T> Response<T>.toResult(): Result<T> {
    if (this.isSuccessful) {
        return Result.success(this.body() ?: return Result.failure(Exception("Empty body")))
    }

    val errorJson = this.errorBody()?.string()
    val errorResponse = try {
        Gson().fromJson(errorJson, ErrorResponse::class.java)
    } catch (e: Exception) {
        null
    }

    val errorCode = errorResponse?.errorCode ?: "Unknown"

    val msg = when (this.code()) {
        in 500..599 -> "Server is temporarily unavailable."
        else -> errorResponse?.message ?: "Unknown error (Code: ${this.code()})"
    }

    return Result.failure(
        ApiException(
            errorCode = errorCode,
            message = msg,
            attemptsLeft = errorResponse?.attemptsLeft
        )
    )
}