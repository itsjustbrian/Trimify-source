package app.web.trimifymusic

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.createDataStore
import androidx.lifecycle.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

abstract class Setting<T>(val key: Preferences.Key<T>)
class NonNullSetting<T>(key: Preferences.Key<T>, val default: T) : Setting<T>(key)
class NullableSetting<T>(key: Preferences.Key<T>) : Setting<T>(key)

object Settings {
    val CONTROLLER_ENABLED = NonNullSetting(booleanPreferencesKey("controller_enabled"), false)
    val WELCOME_PAGE_SHOWN = NonNullSetting(booleanPreferencesKey("welcome_page_shown"), false)
    val TRIMMER_DELAY = NonNullSetting(intPreferencesKey("trimmer_delay"), 1000)
}

@Singleton
class SettingsRepository @Inject constructor(
        @ApplicationContext private val context: Context
) {
    companion object {
        const val SETTINGS_STORE = "settings"
    }

    private val dataStore = context.createDataStore(name = SETTINGS_STORE)

    suspend fun <T> setSetting(setting: Setting<T>, value: T) = dataStore.edit { settings ->
        settings[setting.key] = value
    }

    fun <T> getSetting(setting: NonNullSetting<T>): LiveData<T> {
        return dataStore.data.map { preferences -> preferences[setting.key] ?: setting.default }.asLiveData()
    }

    fun <T> getSetting(setting: NullableSetting<T>): LiveData<T?> {
        return dataStore.data.map { preferences -> preferences[setting.key] }.asLiveData()
    }

    fun <T> getSettingSync(setting: NonNullSetting<T>) : T = runBlocking {
        dataStore.data.map { preferences -> preferences[setting.key] ?: setting.default }.first()
    }

    fun <T> getSettingSync(setting: NullableSetting<T>) : T? = runBlocking {
        dataStore.data.map { preferences -> preferences[setting.key] }.firstOrNull()
    }
}
