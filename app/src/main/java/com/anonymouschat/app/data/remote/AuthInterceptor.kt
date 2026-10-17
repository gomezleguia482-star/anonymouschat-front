package com.anonymouschat.app.data.remote

import android.content.Context
import com.anonymouschat.app.data.local.DeviceIdManager
import com.anonymouschat.app.data.local.SessionStorage
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(
    private val context: Context
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val token = SessionStorage.getAccessToken(context)
        val deviceId = DeviceIdManager.getOrCreateDeviceId(context)

        val requestBuilder = chain.request().newBuilder()
            .addHeader("X-Device-Id", deviceId)

        if (!token.isNullOrEmpty()) {
            requestBuilder.addHeader("Authorization", "Bearer $token")
        }

        return chain.proceed(requestBuilder.build())
    }
}