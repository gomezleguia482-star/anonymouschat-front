package com.anonymouschat.app.data.remote.dto.response

import com.google.gson.annotations.SerializedName
import java.util.UUID

data class RegisterResponse(
    val id: String,
    @SerializedName("accessToken")  val accessToken: String,
)