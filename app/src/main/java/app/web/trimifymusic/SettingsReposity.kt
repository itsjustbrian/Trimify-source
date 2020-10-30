package app.web.trimifymusic

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

enum class Setting {
    CONTROLLER_ENABLED,
    WELCOME_PAGE_SHOWN
}

class SettingsReposity @Inject constructor(
        @ApplicationContext private val context: Context
) {
    private val name = "SETTINGS_KEY"
    private val sharedPrefs = LiveSharedPreferences(context.getSharedPreferences(name, 0))
    val controllerEnabled = sharedPrefs.get(Setting.CONTROLLER_ENABLED.name, false)
    var welcomePageShown = sharedPrefs.get(Setting.WELCOME_PAGE_SHOWN.name, false)

    fun setControllerEnabled(enabled: Boolean) {
        sharedPrefs.set(Setting.CONTROLLER_ENABLED.name, enabled)
    }

    fun setWelcomePageShown(shown: Boolean) {
        sharedPrefs.set(Setting.WELCOME_PAGE_SHOWN.name, shown)
    }
}
