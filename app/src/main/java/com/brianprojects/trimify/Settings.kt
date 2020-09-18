package com.brianprojects.trimify

import android.content.Context
import android.content.SharedPreferences

enum class Setting(val default: Boolean) {
    CONTROLLER_ACTIVE(true)
}

private const val name = "SETTINGS_KEY"

fun setSetting(context: Context, key: Setting, value: Boolean) {
    val sharedPrefs = getPreferences(context)
    sharedPrefs.edit().let {
        it.putBoolean(key.name, value)
        it.apply()
    }
}

fun getSetting(context: Context, key: Setting): Boolean {
    val sharedPrefs = getPreferences(context)
    return sharedPrefs.getBoolean(key.name, key.default)
}

private fun getPreferences(context: Context): SharedPreferences {
    return context.getSharedPreferences(name, 0)
}