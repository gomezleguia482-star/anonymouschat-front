package com.anonymouschat.app.data

import android.content.Context
import com.anonymouschat.app.data.remote.AuthInterceptor
import com.anonymouschat.app.data.remote.SessionExpiredInterceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private const val BASE_URL = "https://groove-computing-knowledge-essence.trycloudflare.com/"

    /**
     * Instancia única de Retrofit configurada con el AuthInterceptor.
     * Maneja automáticamente llamadas públicas y autenticadas.
     */
    fun create(context: Context): Retrofit {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(context.applicationContext))
            // Va DESPUÉS de AuthInterceptor (agrega el header) y ANTES
            // del logging -- necesita ver la respuesta ya recibida
            // para poder mirar el código HTTP.
            .addInterceptor(SessionExpiredInterceptor(context.applicationContext))
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }
}
