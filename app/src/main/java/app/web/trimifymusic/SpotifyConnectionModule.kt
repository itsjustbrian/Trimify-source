package app.web.trimifymusic

import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityRetainedComponent
import dagger.hilt.android.components.ServiceComponent
import dagger.hilt.android.scopes.ActivityRetainedScoped
import dagger.hilt.android.scopes.ServiceScoped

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