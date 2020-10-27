package com.trimifydev.trimify

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ApplicationComponent
import dagger.hilt.android.qualifiers.ApplicationContext

@InstallIn(ApplicationComponent::class)
@Module
object DatabaseModule {

    @Provides
    fun providePlaybackRangeDao(@ApplicationContext appContext: Context) : PlaybackRangeDao {
        return TrimifyDatabase.getDatabase(appContext).playbackRangeDao()
    }
}