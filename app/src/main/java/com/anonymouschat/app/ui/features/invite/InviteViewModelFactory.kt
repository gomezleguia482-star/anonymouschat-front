package com.anonymouschat.app.ui.features.invite

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

class InviteViewModelFactory(
    private val context: Context,
    private val accountId: String
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(InviteViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return InviteViewModel(context, accountId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}