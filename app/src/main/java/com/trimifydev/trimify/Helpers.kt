package com.trimifydev.trimify

import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.Observer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext
import kotlin.math.floor
import kotlin.math.roundToInt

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

fun <T> LiveData<T>.distinctUntilChanged(compare: T?.(T?) -> Boolean = { this == it }): LiveData<T> = MediatorLiveData<T>().also { mediator ->
    mediator.addSource(this) { newValue ->
        if(!newValue.compare(value)) {
            mediator.postValue(newValue)
        }
    }
}

fun formatTimeRange(start: Long, end: Long) : String {
    return "${formatTime(start)} \u2014 ${formatTime(end)}"
}

fun formatTime(value: Float) : String {
    return formatSeconds(floor(value / 1000).toInt())
}

fun formatTime(value: Long) : String {
    return formatSeconds(floor(value / 1000F).toInt())
}

private fun formatSeconds(totalSeconds: Int) : String {
    var formattedTime = ""
    val minutes = floor(totalSeconds / 60 % 60.toDouble()).toInt()
    val seconds = totalSeconds % 60
    formattedTime += "$minutes:"
    formattedTime += "%02d".format(seconds)
    return formattedTime
}