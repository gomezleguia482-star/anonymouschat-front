package com.anonymouschat.app.ui.features.auth.register

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.anonymouschat.app.di.AuthModule
import com.anonymouschat.app.ui.navigation.AppViewModel

class RegisterViewModelFactory(
    private val context: Context,
    private val appViewModel: AppViewModel,
    private val authModule: AuthModule
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(RegisterViewModel::class.java)) {
            return RegisterViewModel(
                context = context,
                registerUseCase = authModule.registerUseCase,
                appViewModel = appViewModel
            ) as T
        }
        throw IllegalArgumentException("Clase ViewModel desconocida: ${modelClass.name}")
    }
}