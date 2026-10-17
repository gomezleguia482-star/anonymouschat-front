package com.anonymouschat.app.data.remote.dto.response

/** Clave pública RSA vigente del server para firma ciega, + su epoch. */
data class BlindPubKeyResponse(
    val modulusN: String,      // base64
    val publicExponentE: String, // base64 (normalmente 65537 = "AQAB" en base64 estándar RSA, pero acá lo mandamos como BigInteger crudo)
    val keyEpoch: Long
)