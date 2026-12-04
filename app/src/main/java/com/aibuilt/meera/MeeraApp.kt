package com.aibuilt.meera

import android.app.Application
import com.aibuilt.meera.services.AppContainer

class MeeraApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
