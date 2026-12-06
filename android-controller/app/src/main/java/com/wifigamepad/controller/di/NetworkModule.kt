package com.wifigamepad.controller.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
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
     * Injected into [GamepadWebSocketClient] for the heartbeat loop.
     *
     * Note: OkHttpClient is NOT provided here anymore. The WebSocket client
     * creates a fresh OkHttpClient per connection so there is no stale
     * connection-pool state between reconnect attempts.
     */
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob())
}
