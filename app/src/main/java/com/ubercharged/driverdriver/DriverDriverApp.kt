package com.ubercharged.driverdriver

import android.app.Application

class DriverDriverApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val preferences = AppPreferences(this)
        if (preferences.autoUpdate && preferences.destinationUri != null) {
            UpdateScheduler.schedule(this)
        }
    }
}
