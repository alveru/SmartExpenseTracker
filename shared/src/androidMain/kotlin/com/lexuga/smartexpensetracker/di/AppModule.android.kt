package com.lexuga.smartexpensetracker.di

import com.lexuga.smartexpensetracker.data.local.DatabaseDriverFactory
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

actual val platformModule = module {
    single { DatabaseDriverFactory(androidContext()) }
}
