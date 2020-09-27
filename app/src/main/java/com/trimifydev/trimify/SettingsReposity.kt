package com.trimifydev.trimify

import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.lifecycle.MutableLiveData
import javax.inject.Inject
import javax.inject.Singleton

enum class Setting {
    CONTROLLER_ENABLED
}

@Singleton
class SettingsReposity @Inject constructor() {

    private val name = "SETTINGS_KEY"
    private val controllerEnabled = MutableLiveData<Boolean>()

    init {
        val sharedPrefs = getPreferences()

        // defaults
        controllerEnabled.value = sharedPrefs.getBoolean(Setting.CONTROLLER_ENABLED.name, true)
    }

    fun setControllerEnabled(enabled: Boolean) {
        val sharedPrefs = getPreferences()

        sharedPrefs.edit {
            putBoolean(Setting.CONTROLLER_ENABLED.name, enabled)
            controllerEnabled.value = enabled
        }
    }

    fun getControllerEnabled() : MutableLiveData<Boolean> {
        return controllerEnabled
    }

    private fun getPreferences(): SharedPreferences {
        return TrimifyApp.getContext().getSharedPreferences(name, 0)
    }
}
