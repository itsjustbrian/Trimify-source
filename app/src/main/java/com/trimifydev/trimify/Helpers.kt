package com.trimifydev.trimify

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext

fun <T> debounce(delayMs: Long = 500L,
                 coroutineContext: CoroutineContext,
                 f: (T) -> Unit): (T) -> Unit {
    var debounceJob: Job? = null
    return { param: T ->
        debounceJob?.cancel()
        debounceJob = CoroutineScope(coroutineContext).launch {
            delay(delayMs)
            f(param)
        }
    }
}