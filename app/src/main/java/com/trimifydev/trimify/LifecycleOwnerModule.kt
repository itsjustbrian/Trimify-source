package com.trimifydev.trimify

import android.app.Service
import androidx.lifecycle.LifecycleOwner
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ServiceComponent

@Module
@InstallIn(ServiceComponent::class)
object ServiceLifecycleOwnerModule {

    @Provides
    fun provideLifecycleOwner(service: Service) : LifecycleOwner {
        return service as LifecycleOwner
    }
}