package com.threatnexus.app

import android.app.Application
import com.threatnexus.app.core.di.AppContainer

class ThreatNexusApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.start()
    }
}
