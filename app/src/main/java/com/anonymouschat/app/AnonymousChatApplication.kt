package com.anonymouschat.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import com.anonymouschat.app.di.AuthModule
import com.anonymouschat.app.di.MessagesModule
import com.anonymouschat.app.di.NetworkModule
import com.anonymouschat.app.ui.utils.RootChecker

import com.anonymouschat.app.data.remote.ws.LiveEnvelopeProcessor




class AnonymousChatApplication : Application() {

    lateinit var networkModule: NetworkModule
        private set

    lateinit var authModule: AuthModule
        private set

    lateinit var messagesModule: MessagesModule
        private set

    override fun onCreate() {
        super.onCreate()

        if (RootChecker.isDeviceRooted()) {
            android.os.Process.killProcess(android.os.Process.myPid())
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            LiveEnvelopeProcessor.start(this@AnonymousChatApplication)
        }

        networkModule = NetworkModule(this)
        authModule = AuthModule(this, networkModule)
        messagesModule = MessagesModule(this, networkModule)
    }
}