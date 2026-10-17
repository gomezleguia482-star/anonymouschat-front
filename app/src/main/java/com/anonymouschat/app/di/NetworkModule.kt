package com.anonymouschat.app.di

import android.content.Context
import com.anonymouschat.app.data.RetrofitClient
import retrofit2.Retrofit

class NetworkModule(private val context: Context) {
    val retrofit: Retrofit by lazy {
        RetrofitClient.create(context)
    }
}