package com.example.data

import com.example.data.local.AppPreferences
import com.example.data.local.DailyUsageEntity
import com.example.data.local.DayScheduleEntity
import com.example.data.local.FocusDao
import com.example.data.local.FocusPreferences
import com.example.data.local.PlatformRuleEntity
import com.example.data.local.ThemeMode
import com.example.model.SocialPlatform
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class DaySlot(
    val dateIso: String,
    val shortDayLetter: String,
    val fullDayLabel: String
)

class FocusRepository(
    private val dao: FocusDao,
    private val preferences: FocusPreferences
) {
    val allRules: Flow<List<PlatformRuleEntity>> = dao.observeAllRules()
    val allDaySchedules: Flow<List<DayScheduleEntity>> = dao.observeAllDaySchedules()
    val appPreferences: Flow<AppPreferences> = preferences.preferencesFlow

    suspend fun ensureSeeded() {
        val defaultRules = SocialPlatform.entries.map { PlatformRuleEntity.defaultFor(it) }
        dao.insertRulesIfMissing(defaultRules)

        val defaultSchedules = (1..7).map { day ->
            DayScheduleEntity(
                dayOfWeek = day,
                enabled = true,
                useCustomTime = false,
                bedtimeMinutes = 45,
                wakeMinutes = 480
            )
        }
        dao.insertDaySchedulesIfMissing(defaultSchedules)
    }

    fun observeLastSevenDaysUsage(): Flow<List<DailyUsageEntity>> {
        val dates = lastSevenDaySlots().map { it.dateIso }
        return dao.observeUsageForDates(dates)
    }

    suspend fun updateRule(rule: PlatformRuleEntity) {
        dao.upsertRule(rule)
    }

    suspend fun updateDaySchedule(schedule: DayScheduleEntity) {
        dao.upsertDaySchedule(schedule)
    }

    suspend fun recordUsageSeconds(platform: SocialPlatform, seconds: Long) {
        if (seconds <= 0L) return
        dao.addUsageDelta(
            dateIso = todayIso(),
            platformId = platform.id,
            deltaSeconds = seconds
        )
    }

    suspend fun recordBlockedEvent(
        platform: SocialPlatform,
        ads: Int = 0,
        suggested: Int = 0,
        shortForm: Int = 0
    ) {
        if (ads == 0 && suggested == 0 && shortForm == 0) return
        dao.addUsageDelta(
            dateIso = todayIso(),
            platformId = platform.id,
            deltaAds = ads,
            deltaSuggested = suggested,
            deltaShortForm = shortForm
        )
    }

    suspend fun clearUsageHistory() {
        dao.clearAllUsage()
    }

    suspend fun setStrictMode(enabled: Boolean) = preferences.setStrictMode(enabled)
    suspend fun setSleepMode(enabled: Boolean) = preferences.setSleepMode(enabled)
    suspend fun setSleepTimes(bedtimeMinutes: Int, wakeMinutes: Int) =
        preferences.setSleepTimes(bedtimeMinutes, wakeMinutes)
    suspend fun setSleepBufferMinutes(minutes: Int) = preferences.setSleepBufferMinutes(minutes)
    suspend fun setSleepReminderEnabled(enabled: Boolean) = preferences.setSleepReminderEnabled(enabled)
    suspend fun setDailyGoalMinutes(minutes: Int) = preferences.setDailyGoalMinutes(minutes)
    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    suspend fun setLinkBannerDismissed(dismissed: Boolean) = preferences.setLinkBannerDismissed(dismissed)

    companion object {
        fun todayIso(): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return sdf.format(Calendar.getInstance().time)
        }

        fun lastSevenDaySlots(): List<DaySlot> {
            val isoFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val fullFormat = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -6)
            return List(7) { index ->
                val date = cal.time
                val letter = when (cal.get(Calendar.DAY_OF_WEEK)) {
                    Calendar.MONDAY -> "M"
                    Calendar.TUESDAY -> "T"
                    Calendar.WEDNESDAY -> "W"
                    Calendar.THURSDAY -> "T"
                    Calendar.FRIDAY -> "F"
                    Calendar.SATURDAY -> "S"
                    else -> "S"
                }
                val slot = DaySlot(
                    dateIso = isoFormat.format(date),
                    shortDayLetter = letter,
                    fullDayLabel = if (index == 6) "Today" else fullFormat.format(date)
                )
                cal.add(Calendar.DAY_OF_YEAR, 1)
                slot
            }
        }
    }
}
