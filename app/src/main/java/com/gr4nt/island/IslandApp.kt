package com.gr4nt.island

import android.app.Application
import com.gr4nt.island.core.Prefs

class IslandApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
    }
}
