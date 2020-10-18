package com.trimifydev.trimify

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

fun formatTimeRange(start: Long, end: Long) : String {
    return "${formatTime(start)} \u2014 ${formatTime(end)}"
}

fun formatTime(value: Float) : String {
    return formatSeconds((value / 1000).roundToInt())
}

fun formatTime(value: Long) : String {
    return formatSeconds((value / 1000F).roundToInt())
}

private fun formatSeconds(totalSeconds: Int) : String {
    var formattedTime = ""
    val minutes = floor(totalSeconds / 60 % 60.toDouble()).toInt()
    val seconds = totalSeconds % 60
    formattedTime += "$minutes:"
    formattedTime += "%02d".format(seconds)
    return formattedTime
}