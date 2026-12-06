package com.pulse.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

expect fun createPlatformHttpClientEngine(): HttpClientEngine

val pulseJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
}

fun createPulseHttpClient(
    engine: HttpClientEngine = createPlatformHttpClientEngine()
): HttpClient = HttpClient(engine) {
    expectSuccess = false
    install(ContentNegotiation) {
        json(pulseJson)
    }
    install(HttpTimeout) {
        connectTimeoutMillis = 30_000L
        requestTimeoutMillis = 45_000L
        socketTimeoutMillis = 45_000L
    }
    defaultRequest {
        contentType(ContentType.Application.Json)
    }
}
