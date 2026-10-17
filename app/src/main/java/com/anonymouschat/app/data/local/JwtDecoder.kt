package com.anonymouschat.app.data.local

import android.util.Base64
import org.json.JSONObject

object JwtDecoder {

    /**
     * Returns the 9-digit public id embedded in the token's "sub" claim.
     */

    fun getUserIdFromToken(token: String): String? {
        return try {
            val parts = token.split(".")
            if (parts.size != 3) return null

            val payload = String(
                Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
            )
            val json = JSONObject(payload)
            json.getString("sub")
        } catch (e: Exception) {
            null
        }
    }
}