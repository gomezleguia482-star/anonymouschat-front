package com.anonymouschat.app.di

import android.content.Context
import com.anonymouschat.app.data.remote.api.AuthApi
import com.anonymouschat.app.data.repository.AuthRepository
import com.anonymouschat.app.domain.usecase.auth.LoginUseCase
import com.anonymouschat.app.domain.usecase.auth.RegisterUseCase

class AuthModule(
    private val context: Context,
    private val networkModule: NetworkModule
) {
    val authApi: AuthApi by lazy {
        networkModule.retrofit.create(AuthApi::class.java)
    }

    val authRepository by lazy {
        AuthRepository(api = authApi, context = context)
    }

    val loginUseCase by lazy {
        LoginUseCase(authPort = authRepository)
    }

    val registerUseCase by lazy {
        RegisterUseCase(authPort = authRepository)
    }
}