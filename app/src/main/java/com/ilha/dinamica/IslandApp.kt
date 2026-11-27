package com.ilha.dinamica

import android.app.Application
import com.ilha.dinamica.core.CrashGuard
import com.ilha.dinamica.data.IslandHub

class IslandApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashGuard.install(this)
        IslandHub.init(this)
    }
}
