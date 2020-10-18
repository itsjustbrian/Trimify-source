package com.trimifydev.trimify

import android.app.Activity
import android.app.Service
import android.content.Context
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ProcessLifecycleOwner
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityComponent
import dagger.hilt.android.components.ActivityRetainedComponent
import dagger.hilt.android.components.ApplicationComponent
import dagger.hilt.android.components.ServiceComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ActivityRetainedScoped
import dagger.hilt.android.scopes.ActivityScoped
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Singleton

@Module
@InstallIn(ActivityRetainedComponent::class)
object ActivitySpotifyConnectionModule {

    @Provides
    @ActivityRetainedScoped
    fun provideSpotifyConnection() : SpotifyConnection {
        return SpotifyConnection(ProcessLifecycleOwner.get())
    }
}

@Module
@InstallIn(ServiceComponent::class)
object ServiceSpotifyConnectionModule {

    @Provides
    @ServiceScoped
    fun provideSpotifyConnection(lifecycleOwner: LifecycleOwner) : SpotifyConnection {
        return SpotifyConnection(lifecycleOwner)
    }
}