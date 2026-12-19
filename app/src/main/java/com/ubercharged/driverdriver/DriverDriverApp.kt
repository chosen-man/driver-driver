package com.ubercharged.driverdriver

import android.app.Application

class DriverDriverApp : Application() {
    val library by lazy { DriverLibrary(this) }
    val appUpdates by lazy { AppUpdates(this) }
    val signIn by lazy { SignIn(this) }
    override fun onCreate() {
        super.onCreate()
        appUpdates.schedule()
        val preferences = AppPreferences(this)
        if (preferences.autoUpdate && preferences.destinationUri != null) {
            UpdateScheduler.schedule(this)
        }
    }
}
