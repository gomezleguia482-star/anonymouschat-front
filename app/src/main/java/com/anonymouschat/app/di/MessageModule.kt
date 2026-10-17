package com.anonymouschat.app.di

import android.content.Context
import com.anonymouschat.app.data.remote.api.SyncApi
import com.anonymouschat.app.data.repository.MessageRepository

class MessagesModule(
    private val context: Context,
    private val networkModule: NetworkModule
) {
    val syncApi: SyncApi by lazy {
        networkModule.retrofit.create(SyncApi::class.java)
    }

    val messageRepository: MessageRepository by lazy {
        MessageRepository(syncApi = syncApi, context = context)
    }
}