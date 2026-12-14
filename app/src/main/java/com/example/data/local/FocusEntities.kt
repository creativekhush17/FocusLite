package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.SocialPlatform

@Entity(tableName = "platform_rules")
data class PlatformRuleEntity(
    @PrimaryKey val platformId: String,
    val isConnected: Boolean = true,
    val isExemptFromSleep: Boolean = false,
    val dailyLimitMinutes: Int = 30,
    val blockShortForm: Boolean = true,
    val blockExploreOrSearch: Boolean = false,
    val blockAds: Boolean = true,
    val blockSuggested: Boolean = true,
    val blockSecondary: Boolean = false,
    val extraSettingEnabled: Boolean = true
) {
    fun activeRuleCount(): Int {
        var count = 0
        if (blockShortForm) count++
        if (blockExploreOrSearch) count++
        if (blockAds) count++
        if (blockSuggested) count++
        if (blockSecondary) count++
        return count
    }

    companion object {
        fun defaultFor(platform: SocialPlatform): PlatformRuleEntity = PlatformRuleEntity(
            platformId = platform.id,
            isConnected = true,
            isExemptFromSleep = false,
            dailyLimitMinutes = when (platform) {
                SocialPlatform.INSTAGRAM -> 25
                SocialPlatform.YOUTUBE -> 45
                SocialPlatform.SNAPCHAT -> 20
                SocialPlatform.X -> 25
            },
            blockShortForm = true,
            blockExploreOrSearch = platform == SocialPlatform.SNAPCHAT,
            blockAds = true,
            blockSuggested = true,
            blockSecondary = platform == SocialPlatform.INSTAGRAM,
            extraSettingEnabled = platform != SocialPlatform.INSTAGRAM
        )
    }
}

@Entity(
    tableName = "daily_usage",
    primaryKeys = ["dateIso", "platformId"]
)
data class DailyUsageEntity(
    val dateIso: String,
    val platformId: String,
    val secondsSpent: Long = 0L,
    val adsBlocked: Int = 0,
    val suggestedBlocked: Int = 0,
    val shortFormBlocked: Int = 0
)

@Entity(tableName = "day_schedules")
data class DayScheduleEntity(
    @PrimaryKey val dayOfWeek: Int, // 1 = Monday .. 7 = Sunday
    val enabled: Boolean = true,
    val useCustomTime: Boolean = false,
    val bedtimeMinutes: Int = 45, // 12:45 AM
    val wakeMinutes: Int = 480    // 8:00 AM
)
