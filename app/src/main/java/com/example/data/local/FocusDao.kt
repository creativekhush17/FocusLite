package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusDao {

    // Platform Rules
    @Query("SELECT * FROM platform_rules")
    fun observeAllRules(): Flow<List<PlatformRuleEntity>>

    @Query("SELECT * FROM platform_rules WHERE platformId = :platformId LIMIT 1")
    suspend fun getRule(platformId: String): PlatformRuleEntity?

    @Query("SELECT COUNT(*) FROM platform_rules")
    suspend fun getRulesCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: PlatformRuleEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRulesIfMissing(rules: List<PlatformRuleEntity>)

    // Daily Usage
    @Query("SELECT * FROM daily_usage WHERE dateIso IN (:dates)")
    fun observeUsageForDates(dates: List<String>): Flow<List<DailyUsageEntity>>

    @Query("SELECT * FROM daily_usage WHERE dateIso = :dateIso AND platformId = :platformId LIMIT 1")
    suspend fun getUsage(dateIso: String, platformId: String): DailyUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsage(usage: DailyUsageEntity)

    @Transaction
    suspend fun addUsageDelta(
        dateIso: String,
        platformId: String,
        deltaSeconds: Long = 0L,
        deltaAds: Int = 0,
        deltaSuggested: Int = 0,
        deltaShortForm: Int = 0
    ) {
        val current = getUsage(dateIso, platformId) ?: DailyUsageEntity(
            dateIso = dateIso,
            platformId = platformId
        )
        upsertUsage(
            current.copy(
                secondsSpent = (current.secondsSpent + deltaSeconds).coerceAtLeast(0L),
                adsBlocked = (current.adsBlocked + deltaAds).coerceAtLeast(0),
                suggestedBlocked = (current.suggestedBlocked + deltaSuggested).coerceAtLeast(0),
                shortFormBlocked = (current.shortFormBlocked + deltaShortForm).coerceAtLeast(0)
            )
        )
    }

    @Query("DELETE FROM daily_usage")
    suspend fun clearAllUsage()

    // Custom Day Schedules
    @Query("SELECT * FROM day_schedules ORDER BY dayOfWeek ASC")
    fun observeAllDaySchedules(): Flow<List<DayScheduleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDaySchedule(schedule: DayScheduleEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDaySchedulesIfMissing(schedules: List<DayScheduleEntity>)
}
