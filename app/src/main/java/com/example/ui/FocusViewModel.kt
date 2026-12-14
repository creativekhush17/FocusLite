package com.example.ui

import android.app.Application
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DaySlot
import com.example.data.FocusRepository
import com.example.data.local.AppPreferences
import com.example.data.local.DailyUsageEntity
import com.example.data.local.DayScheduleEntity
import com.example.data.local.FocusDatabase
import com.example.data.local.FocusPreferences
import com.example.data.local.PlatformRuleEntity
import com.example.data.local.ThemeMode
import com.example.domain.SleepEvaluator
import com.example.domain.SleepLockStatus
import com.example.model.SocialPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainTab {
    SLEEP, STATS, HOME, APPS, SETTINGS
}

data class BrowserSessionState(
    val platform: SocialPlatform,
    val initialUrl: String? = null,
    val bypassedSleepOnce: Boolean = false
)

data class DayUsageSummary(
    val slot: DaySlot,
    val totalSeconds: Long,
    val perPlatformSeconds: Map<SocialPlatform, Long>,
    val totalBlocked: Int
)

data class FocusUiState(
    val currentTab: MainTab = MainTab.HOME,
    val selectedHomePlatform: SocialPlatform = SocialPlatform.INSTAGRAM,
    val rules: Map<SocialPlatform, PlatformRuleEntity> = SocialPlatform.entries.associateWith {
        PlatformRuleEntity.defaultFor(it)
    },
    val preferences: AppPreferences = AppPreferences(),
    val daySchedules: List<DayScheduleEntity> = emptyList(),
    val sevenDaySummaries: List<DayUsageSummary> = emptyList(),
    val selectedStatsDayIndex: Int = 6,
    val todayTotalSeconds: Long = 0L,
    val todayAdsBlocked: Int = 0,
    val todaySuggestedBlocked: Int = 0,
    val todayShortFormBlocked: Int = 0,
    val lockedInScorePercent: Int = 100,
    val activeBrowser: BrowserSessionState? = null,
    val bannerMessage: String? = null
) {
    val connectedPlatforms: List<SocialPlatform>
        get() = SocialPlatform.entries.filter { rules[it]?.isConnected != false }
            .ifEmpty { listOf(SocialPlatform.INSTAGRAM) }

    fun ruleFor(platform: SocialPlatform): PlatformRuleEntity =
        rules[platform] ?: PlatformRuleEntity.defaultFor(platform)

    fun todaySecondsFor(platform: SocialPlatform): Long =
        sevenDaySummaries.lastOrNull()?.perPlatformSeconds?.get(platform) ?: 0L

    fun sleepStatusFor(platform: SocialPlatform): SleepLockStatus =
        SleepEvaluator.evaluatePlatformLock(
            prefs = preferences,
            schedules = daySchedules,
            rule = rules[platform]
        )
}

class FocusViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = FocusRepository(
        dao = FocusDatabase.getInstance(application).focusDao(),
        preferences = FocusPreferences(application)
    )

    private val currentTabFlow = MutableStateFlow(MainTab.HOME)
    private val selectedHomePlatformFlow = MutableStateFlow(SocialPlatform.INSTAGRAM)
    private val selectedStatsDayFlow = MutableStateFlow(6)
    private val activeBrowserFlow = MutableStateFlow<BrowserSessionState?>(null)
    private val bannerMessageFlow = MutableStateFlow<String?>(null)

    private data class NavState(
        val tab: MainTab,
        val homePlatform: SocialPlatform,
        val statsDayIndex: Int,
        val activeBrowser: BrowserSessionState?,
        val bannerMessage: String?
    )

    private val navFlow = combine(
        currentTabFlow,
        selectedHomePlatformFlow,
        selectedStatsDayFlow,
        activeBrowserFlow,
        bannerMessageFlow
    ) { tab, homePlatform, statsDay, browser, banner ->
        NavState(tab, homePlatform, statsDay, browser, banner)
    }

    val uiState: StateFlow<FocusUiState> = combine(
        repository.allRules,
        repository.appPreferences,
        repository.allDaySchedules,
        repository.observeLastSevenDaysUsage(),
        navFlow
    ) { ruleList, prefs, schedules, usageList, nav ->
        val rulesMap = SocialPlatform.entries.associateWith { platform ->
            ruleList.firstOrNull { it.platformId == platform.id }
                ?: PlatformRuleEntity.defaultFor(platform)
        }

        val slots = FocusRepository.lastSevenDaySlots()
        val usageByDate: Map<String, List<DailyUsageEntity>> = usageList.groupBy { it.dateIso }
        val summaries = slots.map { slot ->
            val items = usageByDate[slot.dateIso].orEmpty()
            val perApp = SocialPlatform.entries.associateWith { p ->
                items.firstOrNull { it.platformId == p.id }?.secondsSpent ?: 0L
            }
            val totalSecs = perApp.values.sum()
            val totalBlocked = items.sumOf { it.adsBlocked + it.suggestedBlocked + it.shortFormBlocked }
            DayUsageSummary(
                slot = slot,
                totalSeconds = totalSecs,
                perPlatformSeconds = perApp,
                totalBlocked = totalBlocked
            )
        }

        val todayItems = usageByDate[slots.last().dateIso].orEmpty()
        val todaySecs = todayItems.sumOf { it.secondsSpent }
        val todayAds = todayItems.sumOf { it.adsBlocked }
        val todaySuggested = todayItems.sumOf { it.suggestedBlocked }
        val todayShort = todayItems.sumOf { it.shortFormBlocked }

        FocusUiState(
            currentTab = nav.tab,
            selectedHomePlatform = nav.homePlatform,
            rules = rulesMap,
            preferences = prefs,
            daySchedules = schedules,
            sevenDaySummaries = summaries,
            selectedStatsDayIndex = nav.statsDayIndex.coerceIn(0, 6),
            todayTotalSeconds = todaySecs,
            todayAdsBlocked = todayAds,
            todaySuggestedBlocked = todaySuggested,
            todayShortFormBlocked = todayShort,
            lockedInScorePercent = SleepEvaluator.computeLockedInScore(todaySecs, prefs.dailyGoalMinutes),
            activeBrowser = nav.activeBrowser,
            bannerMessage = nav.bannerMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FocusUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun selectTab(tab: MainTab) {
        currentTabFlow.value = tab
    }

    fun selectHomePlatform(platform: SocialPlatform) {
        selectedHomePlatformFlow.value = platform
    }

    fun selectStatsDay(index: Int) {
        selectedStatsDayFlow.value = index.coerceIn(0, 6)
    }

    fun openPlatform(platform: SocialPlatform, customUrl: String? = null) {
        selectedHomePlatformFlow.value = platform
        activeBrowserFlow.value = BrowserSessionState(
            platform = platform,
            initialUrl = customUrl,
            bypassedSleepOnce = false
        )
    }

    fun bypassSleepOnce() {
        activeBrowserFlow.update { it?.copy(bypassedSleepOnce = true) }
    }

    fun closeBrowser() {
        activeBrowserFlow.value = null
    }

    fun openExternalLink(rawInput: String): Boolean {
        val extracted = SocialPlatform.extractUrlFromSharedText(rawInput) ?: rawInput.trim()
        val platform = SocialPlatform.detectFromUrl(extracted)
        return if (platform != null) {
            openPlatform(platform, extracted)
            true
        } else {
            bannerMessageFlow.value = "Paste an Instagram, YouTube, Snapchat, or X link"
            false
        }
    }

    fun clearBannerMessage() {
        bannerMessageFlow.value = null
    }

    fun updatePlatformRule(rule: PlatformRuleEntity) {
        viewModelScope.launch {
            repository.updateRule(rule)
        }
    }

    fun togglePlatformConnected(platform: SocialPlatform) {
        val current = uiState.value.ruleFor(platform)
        val currentlyConnectedCount = uiState.value.connectedPlatforms.size
        if (current.isConnected && currentlyConnectedCount <= 1) {
            bannerMessageFlow.value = "Keep at least one platform connected"
            return
        }
        viewModelScope.launch {
            repository.updateRule(current.copy(isConnected = !current.isConnected))
        }
    }

    fun togglePlatformSleepExempt(platform: SocialPlatform) {
        val current = uiState.value.ruleFor(platform)
        viewModelScope.launch {
            repository.updateRule(current.copy(isExemptFromSleep = !current.isExemptFromSleep))
        }
    }

    fun updatePlatformDailyLimit(platform: SocialPlatform, minutes: Int) {
        val current = uiState.value.ruleFor(platform)
        viewModelScope.launch {
            repository.updateRule(current.copy(dailyLimitMinutes = minutes.coerceIn(5, 180)))
        }
    }

    fun recordActiveSeconds(platform: SocialPlatform, seconds: Long) {
        viewModelScope.launch {
            repository.recordUsageSeconds(platform, seconds)
        }
    }

    fun recordBlocked(platform: SocialPlatform, type: String) {
        viewModelScope.launch {
            when (type) {
                "ad" -> repository.recordBlockedEvent(platform, ads = 1)
                "suggested" -> repository.recordBlockedEvent(platform, suggested = 1)
                "shortform" -> repository.recordBlockedEvent(platform, shortForm = 1)
            }
        }
    }

    fun setStrictMode(enabled: Boolean) {
        viewModelScope.launch { repository.setStrictMode(enabled) }
    }

    fun setSleepMode(enabled: Boolean) {
        viewModelScope.launch { repository.setSleepMode(enabled) }
    }

    fun setSleepTimes(bedtimeMinutes: Int, wakeMinutes: Int) {
        viewModelScope.launch { repository.setSleepTimes(bedtimeMinutes, wakeMinutes) }
    }

    fun setSleepBufferMinutes(minutes: Int) {
        viewModelScope.launch { repository.setSleepBufferMinutes(minutes) }
    }

    fun setSleepReminderEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSleepReminderEnabled(enabled) }
    }

    fun updateDaySchedule(schedule: DayScheduleEntity) {
        viewModelScope.launch { repository.updateDaySchedule(schedule) }
    }

    fun setDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch { repository.setDailyGoalMinutes(minutes) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setLinkBannerDismissed(dismissed: Boolean) {
        viewModelScope.launch { repository.setLinkBannerDismissed(dismissed) }
    }

    fun clearBrowserCookies() {
        try {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
            WebStorage.getInstance().deleteAllData()
            bannerMessageFlow.value = "Signed out & browser cookies cleared"
        } catch (_: Exception) {
            bannerMessageFlow.value = "Unable to clear browser storage"
        }
    }

    fun clearScreenTimeHistory() {
        viewModelScope.launch {
            repository.clearUsageHistory()
            bannerMessageFlow.value = "Screen time history reset"
        }
    }
}
