package com.wifigamepad.controller.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    /**
     * Application-scoped coroutine scope — lives as long as the process.
     * Injected into GamepadWebSocketClient so the heartbeat and send loops
     * survive ViewModel recreation / navigation stack changes.
     */
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob())

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)      // No timeout for WebSocket keep-alive
        .writeTimeout(10, TimeUnit.SECONDS)
        .pingInterval(0, TimeUnit.SECONDS)     // We manage heartbeat ourselves
        .build()
}