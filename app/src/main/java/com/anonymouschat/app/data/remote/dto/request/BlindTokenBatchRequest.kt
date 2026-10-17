package com.anonymouschat.app.data.remote.dto.request

data class BlindTokenBatchRequest(
    val blindedList: List<String>,
    val keyEpoch: Long
)