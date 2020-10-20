package com.trimifydev.trimify

import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

class LiveSharedPreferences(private val sharedPrefs: SharedPreferences) {

    fun get(key: String, default: Boolean) : LiveData<Boolean> = object: MutableLiveData<Boolean>() {

        private val key = key

        private val preferenceChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == this.key) value = sharedPrefs.getBoolean(key, default)
        }

        override fun onActive() {
            super.onActive()
            value = sharedPrefs.getBoolean(key, default)
            sharedPrefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
        }

        override fun onInactive() {
            sharedPrefs.unregisterOnSharedPreferenceChangeListener(preferenceChangeListener)
            super.onInactive()
        }
    }

    fun set(key: String, value: Boolean) {
        sharedPrefs.edit {
            putBoolean(key, value)
        }
    }
}