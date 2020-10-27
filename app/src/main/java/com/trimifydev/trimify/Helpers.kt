package com.trimifydev.trimify

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext
import kotlin.math.floor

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

fun <T> LiveData<T>.distinctUntilChanged(compare: (old: T, new: T) -> Boolean = { old, new -> old == new }): LiveData<T> = object : MediatorLiveData<T>() {
    private val user = this@distinctUntilChanged
    private val mediator = this
    private var oldValue: T? = null
    
    init {
        mediator.addSource(user) { newValue ->
            val oldValue = this.oldValue
            if(oldValue?.let { !compare(oldValue, newValue) } != false) {
                mediator.postValue(newValue)
            }
            this.oldValue = newValue
        }   
    }
}

class TimedTask(private val delayMs: Long,
                private val scope: CoroutineScope,
                private val task: () -> Unit) {

    private var job: Job? = null
    val isCompleted: Boolean
        get() = job?.isCompleted == true
    fun start() {
        job?.cancel()
        job = scope.launch {
            delay(delayMs)
            task()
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