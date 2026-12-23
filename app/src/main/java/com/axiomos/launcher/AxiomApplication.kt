package com.axiomos.launcher

import android.app.Application

class AxiomApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: AxiomApplication
            private set
    }
}
