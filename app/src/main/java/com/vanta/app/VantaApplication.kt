package com.vanta.app

import android.app.Application

class VantaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DownloadStore.load(this)
    }
}
