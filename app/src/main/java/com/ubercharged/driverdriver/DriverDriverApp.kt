package com.ubercharged.driverdriver

import android.app.Application

class DriverDriverApp : Application() {
    val signIn by lazy { SignIn(this) }
    override fun onCreate() {
        super.onCreate()
        val preferences = AppPreferences(this)
        if (preferences.autoUpdate && preferences.destinationUri != null) {
            UpdateScheduler.schedule(this)
        }
    }
}
