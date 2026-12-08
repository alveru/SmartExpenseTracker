package com.lexuga.smartexpensetracker

import android.app.Application
import com.lexuga.smartexpensetracker.di.initKoin
import org.koin.android.ext.koin.androidContext

class Application : Application() {

    override fun onCreate() {
        super.onCreate()

        initKoin {
            androidContext(applicationContext)
        }
    }
}