package com.anonymouschat.app.data.remote.dto.response

import com.google.gson.annotations.SerializedName

data class ErrorResponse(
    @SerializedName("errorCode") val errorCode: String?,
    @SerializedName("message") val message: String,
    @SerializedName("attemptsLeft") val attemptsLeft: Int?
)