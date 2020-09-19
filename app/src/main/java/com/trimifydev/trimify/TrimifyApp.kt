package com.trimifydev.trimify

import android.app.Application
import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics
import timber.log.Timber
import timber.log.Timber.DebugTree


class TrimifyApp : Application() {

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(DebugTree())
        } else {
            Timber.plant(CrashReportingTree())
        }
    }

    private class CrashReportingTree : Timber.Tree() {
        override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
            if (priority == Log.VERBOSE || priority == Log.DEBUG) {
                return
            }
            val priorityName = when (priority) {
                Log.INFO -> "INFO"
                Log.WARN -> "WARN"
                Log.ERROR -> "ERROR"
                else -> "INFO"
            }
            FirebaseCrashlytics.getInstance().setCustomKey("priority", priorityName)
            if (tag != null) FirebaseCrashlytics.getInstance().setCustomKey("tag", tag)
            FirebaseCrashlytics.getInstance().log(message)
            if (t != null) FirebaseCrashlytics.getInstance().recordException(t)
        }
    }
}