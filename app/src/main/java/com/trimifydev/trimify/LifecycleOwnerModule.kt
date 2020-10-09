package com.trimifydev.trimify

import android.app.Activity
import android.app.Service
import android.content.Context
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleService
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityComponent
import dagger.hilt.android.components.ApplicationComponent
import dagger.hilt.android.components.ServiceComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ActivityScoped
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Singleton

@Module
@InstallIn(ActivityComponent::class)
object ActivityLifecycleOwnerModule {

    @Provides
    fun provideLifecycleOwner(activity: Activity) : LifecycleOwner {
        return activity as LifecycleOwner
    }
}

@Module
@InstallIn(ServiceComponent::class)
object ServiceLifecycleOwnerModule {

    @Provides
    fun provideLifecycleOwner(service: Service) : LifecycleOwner {
        return service as LifecycleOwner
    }
}