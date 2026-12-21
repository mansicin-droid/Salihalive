package com.example.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/**
 * Ağ istemcilerini (OkHttp streaming + güvenli loglama) sağlayan Hilt modülü.
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val logger = HttpLoggingInterceptor().apply {
            // API anahtarlarını ve mesaj gövdesini loga sızdırmamak için BASIC seviyesi kullanılır
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            // SSE / NDJSON token akışlarının uzun yanıtlar sırasında kesilmemesi için readTimeout 0
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .addInterceptor(logger)
            .build()
    }
}
