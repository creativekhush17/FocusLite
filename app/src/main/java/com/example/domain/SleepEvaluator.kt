package com.example.domain

import com.example.data.local.AppPreferences
import com.example.data.local.DayScheduleEntity
import com.example.data.local.PlatformRuleEntity
import java.util.Calendar
import java.util.Locale

data class SleepLockStatus(
    val isLocked: Boolean,
    val wakeTimeFormatted: String,
    val bedtimeFormatted: String,
    val remainingDurationFormatted: String,
    val isInBufferWindow: Boolean
)

object SleepEvaluator {

    /**
     * Converts Android Calendar.DAY_OF_WEEK into 1 (Monday) .. 7 (Sunday).
     */
    fun currentDayOfWeek(): Int {
        return when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
    }

    fun currentMinutesOfDay(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun sleepDurationMinutes(bedtimeMinutes: Int, wakeMinutes: Int): Int {
        val diff = ((wakeMinutes - bedtimeMinutes) % 1440 + 1440) % 1440
        return if (diff == 0) 1440 else diff
    }

    fun evaluatePlatformLock(
        prefs: AppPreferences,
        schedules: List<DayScheduleEntity>,
        rule: PlatformRuleEntity?,
        nowMinutes: Int = currentMinutesOfDay(),
        todayDow: Int = currentDayOfWeek()
    ): SleepLockStatus {
        val todaySchedule = schedules.firstOrNull { it.dayOfWeek == todayDow }
        val bedtime = if (todaySchedule?.useCustomTime == true) {
            todaySchedule.bedtimeMinutes
        } else {
            prefs.defaultBedtimeMinutes
        }
        val wake = if (todaySchedule?.useCustomTime == true) {
            todaySchedule.wakeMinutes
        } else {
            prefs.defaultWakeMinutes
        }
        val dayEnabled = todaySchedule?.enabled ?: true

        if (!prefs.sleepModeEnabled || !dayEnabled || rule?.isExemptFromSleep == true) {
            return SleepLockStatus(
                isLocked = false,
                wakeTimeFormatted = formatTime12h(wake),
                bedtimeFormatted = formatTime12h(bedtime),
                remainingDurationFormatted = "",
                isInBufferWindow = false
            )
        }

        val effectiveStart = ((bedtime - prefs.sleepBufferMinutes) % 1440 + 1440) % 1440
        val inFullWindow = isMinuteInWindow(nowMinutes, effectiveStart, wake)
        val inCoreSleep = isMinuteInWindow(nowMinutes, bedtime, wake)
        val remainingMins = ((wake - nowMinutes) % 1440 + 1440) % 1440

        return SleepLockStatus(
            isLocked = inFullWindow,
            wakeTimeFormatted = formatTime12h(wake),
            bedtimeFormatted = formatTime12h(bedtime),
            remainingDurationFormatted = formatDurationShort(remainingMins * 60L),
            isInBufferWindow = inFullWindow && !inCoreSleep
        )
    }

    fun isMinuteInWindow(minute: Int, start: Int, end: Int): Boolean {
        val m = ((minute % 1440) + 1440) % 1440
        val s = ((start % 1440) + 1440) % 1440
        val e = ((end % 1440) + 1440) % 1440
        return if (s == e) {
            false
        } else if (s < e) {
            m in s until e
        } else {
            m >= s || m < e
        }
    }

    fun formatTime12h(minutesOfDay: Int): String {
        val normalized = ((minutesOfDay % 1440) + 1440) % 1440
        val hour24 = normalized / 60
        val minute = normalized % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, minute, amPm)
    }

    fun formatDurationShort(totalSeconds: Long): String {
        val totalMinutes = (totalSeconds / 60L).toInt()
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            totalMinutes > 0 -> "${totalMinutes}m"
            totalSeconds > 0L -> "<1m"
            else -> "0m"
        }
    }

    fun formatTimerMmSs(totalSeconds: Long): String {
        val mins = totalSeconds / 60L
        val secs = totalSeconds % 60L
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    fun computeLockedInScore(totalSecondsToday: Long, dailyGoalMinutes: Int): Int {
        val goalSeconds = (dailyGoalMinutes.coerceAtLeast(10) * 60L).toFloat()
        val usedRatio = (totalSecondsToday / goalSeconds).coerceIn(0f, 1f)
        // High score when well within daily focus budget; smoothly drops as budget is consumed
        return ((1f - usedRatio * 0.85f) * 100f).toInt().coerceIn(5, 100)
    }

    fun dayName(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "Monday"
        2 -> "Tuesday"
        3 -> "Wednesday"
        4 -> "Thursday"
        5 -> "Friday"
        6 -> "Saturday"
        else -> "Sunday"
    }
}
