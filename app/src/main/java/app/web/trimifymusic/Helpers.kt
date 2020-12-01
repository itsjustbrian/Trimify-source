package app.web.trimifymusic

import android.view.View
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import com.google.android.material.slider.Slider
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.coroutines.CoroutineContext
import kotlin.math.floor

fun <T> debounce(delayMs: Long = 500L,
                 f: (T) -> Unit): (T) -> Unit {
    var debounceJob: Job? = null
    return { param: T ->
        debounceJob?.cancel()
        debounceJob = CoroutineScope(Dispatchers.Main).launch {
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