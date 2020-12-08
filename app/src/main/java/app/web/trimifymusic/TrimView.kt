package app.web.trimifymusic

data class TrimView (val duration: Float,
                     val start: Float,
                     val end: Float,
                     val startFormatted: String?,
                     val endFormatted: String?,
                     val skip: Boolean,
                     val trimmingEnabled: Boolean,
                     val timeControlButtonsEnabled: TimeControlButtonsEnabled) {

    val minRangeSeparation: Float = if (duration >= MIN_TRIM_RANGE_SEPARATION_MS.toFloat())
        MIN_TRIM_RANGE_SEPARATION_MS.toFloat() else 0F

    constructor(trim: Trim?) : this(
            duration = trim?.duration?.toFloat() ?: MIN_TRIM_RANGE_SEPARATION_MS.toFloat(),
            start = trim?.start?.toFloat() ?: 0F,
            end = trim?.end?.toFloat() ?: trim?.duration?.toFloat() ?: MIN_TRIM_RANGE_SEPARATION_MS.toFloat(),
            startFormatted = trim?.start?.let { formatTime(it) },
            endFormatted = trim?.end?.let { formatTime(it) },
            skip = trim?.skip ?: false,
            trimmingEnabled = trim != null,
            timeControlButtonsEnabled = TimeControlButtonsEnabled(trim)
    )
}

data class TimeControlButtonsEnabled(
        val decrementStartTimeButtonEnabled: Boolean,
        val incrementStartTimeButtonEnabled: Boolean,
        val decrementEndTimeButtonEnabled: Boolean,
        val incrementEndTimeButtonEnabled: Boolean) {

    constructor(enabled: Boolean) : this(enabled, enabled, enabled, enabled)

    constructor(timeControlButtonsEnabled: TimeControlButtonsEnabled) : this(
            decrementStartTimeButtonEnabled = timeControlButtonsEnabled.decrementStartTimeButtonEnabled,
            incrementStartTimeButtonEnabled = timeControlButtonsEnabled.incrementStartTimeButtonEnabled,
            decrementEndTimeButtonEnabled = timeControlButtonsEnabled.decrementEndTimeButtonEnabled,
            incrementEndTimeButtonEnabled = timeControlButtonsEnabled.incrementEndTimeButtonEnabled
    )

    constructor(trim: Trim?) : this(trim?.let {
        validateTimeControlButtons(it.start.toFloat(), it.end.toFloat(), it.duration.toFloat())
    } ?: TimeControlButtonsEnabled(false))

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