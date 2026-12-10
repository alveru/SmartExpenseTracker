package com.lexuga.smartexpensetracker.di

import com.lexuga.smartexpensetracker.data.ai.ExpenseAgentService
import com.lexuga.smartexpensetracker.data.local.DatabaseDriverFactory
import com.lexuga.smartexpensetracker.data.local.ExpenseDatabase
import com.lexuga.smartexpensetracker.data.local.SqlDelightExpenseRepository
import com.lexuga.smartexpensetracker.domain.repository.ExpenseRepository
import com.lexuga.smartexpensetracker.ui.ExpenseViewModel
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module
import org.koin.mp.KoinPlatformTools

expect val platformModule: Module

val sharedModule = module {
    single { ExpenseDatabase(get<DatabaseDriverFactory>().createDriver()) }
    single<ExpenseRepository> { SqlDelightExpenseRepository(get()) }
    single { ExpenseAgentService(get(), get()) }
    viewModelOf(::ExpenseViewModel)
}

fun initKoin(config: KoinAppDeclaration? = null) {
    if (KoinPlatformTools.defaultContext().getOrNull() == null) {
        startKoin {
            config?.invoke(this)
            modules(platformModule, sharedModule, networkModule)
        }
    }
}