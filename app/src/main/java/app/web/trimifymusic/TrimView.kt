package app.web.trimifymusic

data class TrimView (private val trim: Trim?,
                     val duration: Float,
                     val start: Float,
                     val end: Float,
                     val skip: Boolean,
                     val trimmingEnabled: Boolean) {

    val minRangeSeparation: Float = if (duration >= MIN_TRIM_RANGE_SEPARATION_MS.toFloat())
        MIN_TRIM_RANGE_SEPARATION_MS.toFloat() else 0F

    val timeControlButtonsEnabled: TimeControlButtonsEnabled =
            if (!trimmingEnabled) TimeControlButtonsEnabled(false)
            else TimeControlButtonsEnabled.validateTimeControlButtons(start, end, duration)

    val editingEnabled = trim != null

    val startFormatted = trim?.let { formatTime(start) }
    val endFormatted = trim?.let { formatTime(end) }

    constructor(trim: Trim?) : this(
            trim = trim,
            duration = trim?.duration?.toFloat() ?: MIN_TRIM_RANGE_SEPARATION_MS.toFloat(),
            start = trim?.start?.toFloat() ?: 0F,
            end = trim?.end?.toFloat() ?: trim?.duration?.toFloat() ?: MIN_TRIM_RANGE_SEPARATION_MS.toFloat(),
            skip = trim?.skip ?: false,
            trimmingEnabled = false
    )
}

data class TimeControlButtonsEnabled(
        val decrementStartTimeButtonEnabled: Boolean,
        val incrementStartTimeButtonEnabled: Boolean,
        val decrementEndTimeButtonEnabled: Boolean,
        val incrementEndTimeButtonEnabled: Boolean) {

    constructor(enabled: Boolean) : this(enabled, enabled, enabled, enabled)

    companion object {
        fun validateTimeControlButtons(start: Float, end: Float, max: Float): TimeControlButtonsEnabled {
            return TimeControlButtonsEnabled(
                    decrementStartTimeButtonEnabled = start >= 1000,
                    incrementStartTimeButtonEnabled = start <= end - MIN_TRIM_RANGE_SEPARATION_MS - 1000,
                    decrementEndTimeButtonEnabled = end >= start + MIN_TRIM_RANGE_SEPARATION_MS + 1000,
                    incrementEndTimeButtonEnabled = end <= max - 1000
            )
        }
    }
}