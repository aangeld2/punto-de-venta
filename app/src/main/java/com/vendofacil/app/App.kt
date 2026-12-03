package com.vendofacil.app

import android.app.Application
import com.vendofacil.app.di.appModule
import com.vendofacil.app.push.Notifications
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@App)
            modules(appModule)
        }
        Notifications.createChannels(this)
    }
}
