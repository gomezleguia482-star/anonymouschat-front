package com.anonymouschat.app.data.remote.dto.response

import com.google.gson.annotations.SerializedName

data class SaltResponse(
    @SerializedName("serverSalt") val serverSalt: String
)