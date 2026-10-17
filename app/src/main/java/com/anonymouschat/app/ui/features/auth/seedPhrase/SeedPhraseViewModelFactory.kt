package com.anonymouschat.app.ui.features.auth.seedPhrase

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.anonymouschat.app.di.AuthModule
import com.anonymouschat.app.di.MessagesModule
import com.anonymouschat.app.ui.navigation.AppViewModel

class SeedPhraseViewModelFactory(
    private val context: Context,
    private val appViewModel: AppViewModel,
    private val authModule: AuthModule,
    private val messagesModule: MessagesModule
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SeedPhraseViewModel::class.java)) {
            return SeedPhraseViewModel(
                loginUseCase = authModule.loginUseCase,
                appViewModel = appViewModel,
                context = context,
                messageRepository = messagesModule.messageRepository // ← Viene de messagesModule
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}