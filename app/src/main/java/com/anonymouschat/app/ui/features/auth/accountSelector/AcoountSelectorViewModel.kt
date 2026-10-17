package com.anonymouschat.app.ui.features.auth.accountSelector

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import android.app.Application
import androidx.lifecycle.viewModelScope
import com.anonymouschat.app.data.local.Identity
import com.anonymouschat.app.data.local.IdentityStorage
import com.anonymouschat.app.ui.navigation.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AccountSelectorViewModel(
    private val application: Application,
    private val appViewModel: AppViewModel
) : ViewModel() {

    val identities = mutableStateListOf<Identity>()

    var isSelecting by mutableStateOf(false)
        private set

    init {
        loadIdentities()
    }

    private fun loadIdentities() {
        viewModelScope.launch {
            val data = withContext(Dispatchers.IO) {
                IdentityStorage.getAllIdentities(application).values.toList()
            }
            identities.clear()
            identities.addAll(data)
        }
    }

    fun selectAccount(identity: Identity, onComplete: () -> Unit) {
        if (isSelecting) return
        isSelecting = true

        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    IdentityStorage.setActiveId(application, identity.id)
                }

                appViewModel.refreshActiveIdentity()
                isSelecting = false
                onComplete()
            } catch (e: Exception) {
                e.printStackTrace()
                isSelecting = false
            }
        }
    }
}