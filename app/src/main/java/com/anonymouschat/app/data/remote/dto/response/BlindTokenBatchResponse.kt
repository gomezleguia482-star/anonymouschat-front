package com.anonymouschat.app.data.remote.dto.response

data class BlindTokenBatchResponse(
    val signatures: List<String>,  // mismo orden que blindedList del request
    val keyEpoch: Long
)