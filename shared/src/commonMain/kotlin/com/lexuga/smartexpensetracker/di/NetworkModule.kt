package com.lexuga.smartexpensetracker.di

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import org.koin.dsl.module

val networkModule = module {
    single { createHttpClient() }
}

fun createHttpClient(engine: HttpClientEngine? = null): HttpClient {
    val config: HttpClientConfig<*>.() -> Unit = {
        install(ContentNegotiation) {
            json(Json {
                isLenient = true
                ignoreUnknownKeys = true
            })
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 45_000L // 45s total request timeout
            connectTimeoutMillis = 15_000L // 15s connection timeout
            socketTimeoutMillis = 45_000L  // 45s waiting for Gemini response
        }

        defaultRequest {
            contentType(ContentType.Application.Json)
        }
    }

    return engine?.let {
        HttpClient(engine, config)
    } ?: HttpClient(config)
}
