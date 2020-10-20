package com.trimifydev.trimify

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

enum class Setting {
    CONTROLLER_ENABLED,
    WELCOME_PAGE_SHOWN
}

class SettingsReposity @Inject constructor(
        @ApplicationContext private val context: Context
) {
    private val name = "SETTINGS_KEY"
    private val sharedPrefs = LiveSharedPreferences(context.getSharedPreferences(name, 0))
    val controllerEnabled = sharedPrefs.get(Setting.CONTROLLER_ENABLED.name, true)
    var welcomePageShown = sharedPrefs.get(Setting.WELCOME_PAGE_SHOWN.name, false)

    fun setControllerEnabled(enabled: Boolean) {
        sharedPrefs.set(Setting.CONTROLLER_ENABLED.name, enabled)
    }

    fun setWelcomePageShown(shown: Boolean) {
        sharedPrefs.set(Setting.WELCOME_PAGE_SHOWN.name, shown)
    }
}
