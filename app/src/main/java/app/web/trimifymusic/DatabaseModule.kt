package app.web.trimifymusic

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
    fun provideTrimDao(@ApplicationContext appContext: Context) : TrimDao {
        return TrimifyDatabase.getDatabase(appContext).trimDao()
    }
}