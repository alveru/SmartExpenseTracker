package com.lexuga.smartexpensetracker.di

import com.lexuga.smartexpensetracker.data.local.DatabaseDriverFactory
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule = module {
    single { DatabaseDriverFactory() }
}
