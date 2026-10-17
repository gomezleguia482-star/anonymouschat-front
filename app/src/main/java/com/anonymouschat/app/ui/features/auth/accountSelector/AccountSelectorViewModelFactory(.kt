package com.anonymouschat.app.ui.features.auth.accountSelector

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.anonymouschat.app.ui.navigation.AppViewModel

class AccountSelectorViewModelFactory(
    private val application: Application,
    private val appViewModel: AppViewModel
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AccountSelectorViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AccountSelectorViewModel(application, appViewModel) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}