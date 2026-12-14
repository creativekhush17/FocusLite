package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.FocusUiState
import com.example.ui.FocusViewModel
import com.example.ui.MainTab
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PickAppsScreen
import com.example.ui.screens.ScreenTimeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SleepModeScreen
import com.example.ui.screens.SocialBrowserScreen
import com.example.ui.theme.FocusLiteTheme

class MainActivity : ComponentActivity() {

    private val viewModel: FocusViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            FocusLiteTheme(themeMode = uiState.preferences.themeMode) {
                FocusLiteApp(
                    uiState = uiState,
                    viewModel = viewModel
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                viewModel.openExternalLink(sharedText)
            }
        }
    }
}

private data class TabItem(
    val tab: MainTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val mainTabs = listOf(
    TabItem(MainTab.SLEEP, "Sleep Mode", Icons.Filled.Bedtime, Icons.Outlined.Bedtime, "nav_tab_sleep"),
    TabItem(MainTab.STATS, "Screen Time", Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_tab_stats"),
    TabItem(MainTab.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_tab_home"),
    TabItem(MainTab.APPS, "Pick Apps", Icons.Filled.Shield, Icons.Outlined.Shield, "nav_tab_apps"),
    TabItem(MainTab.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_tab_settings")
)

@Composable
fun FocusLiteApp(
    uiState: FocusUiState,
    viewModel: FocusViewModel
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.bannerMessage) {
        val msg = uiState.bannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBannerMessage()
        }
    }

    val activeBrowser = uiState.activeBrowser
    if (activeBrowser != null) {
        SocialBrowserScreen(
            platform = activeBrowser.platform,
            initialUrl = activeBrowser.initialUrl,
            rule = uiState.ruleFor(activeBrowser.platform),
            strictModeEnabled = uiState.preferences.strictModeEnabled,
            sleepStatus = uiState.sleepStatusFor(activeBrowser.platform),
            bypassedSleepOnce = activeBrowser.bypassedSleepOnce,
            onBypassSleepOnce = viewModel::bypassSleepOnce,
            onUpdateRule = viewModel::updatePlatformRule,
            onRecordSeconds = { secs -> viewModel.recordActiveSeconds(activeBrowser.platform, secs) },
            onRecordBlocked = { type -> viewModel.recordBlocked(activeBrowser.platform, type) },
            onClose = viewModel::closeBrowser
        )
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useNavRail = maxWidth >= 600.dp

        if (useNavRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    mainTabs.forEach { item ->
                        val selected = uiState.currentTab == item.tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(item.tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label
                                )
                            },
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0)
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        TabContent(uiState = uiState, viewModel = viewModel)
                    }
                }
            }
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    MinimalistBottomBar(
                        currentTab = uiState.currentTab,
                        onSelectTab = viewModel::selectTab
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    TabContent(uiState = uiState, viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    uiState: FocusUiState,
    viewModel: FocusViewModel
) {
    Crossfade(
        targetState = uiState.currentTab,
        label = "mainTabCrossfade"
    ) { tab ->
        when (tab) {
            MainTab.HOME -> HomeScreen(
                uiState = uiState,
                onPlatformFocused = viewModel::selectHomePlatform,
                onOpenPlatform = { viewModel.openPlatform(it) },
                onOpenLink = viewModel::openExternalLink,
                onDismissLinkBanner = { viewModel.setLinkBannerDismissed(true) },
                onSeeDetails = { viewModel.selectTab(MainTab.STATS) },
                onUpdateRule = viewModel::updatePlatformRule,
                onToggleStrictMode = viewModel::setStrictMode
            )

            MainTab.SLEEP -> SleepModeScreen(
                uiState = uiState,
                onSetSleepMode = viewModel::setSleepMode,
                onSetSleepTimes = viewModel::setSleepTimes,
                onSetBufferMinutes = viewModel::setSleepBufferMinutes,
                onSetReminderEnabled = viewModel::setSleepReminderEnabled,
                onToggleExemptApp = viewModel::togglePlatformSleepExempt,
                onUpdateDaySchedule = viewModel::updateDaySchedule,
                onBack = { viewModel.selectTab(MainTab.HOME) }
            )

            MainTab.STATS -> ScreenTimeScreen(
                uiState = uiState,
                onSelectDay = viewModel::selectStatsDay,
                onOpenPlatform = { viewModel.openPlatform(it) },
                onBack = { viewModel.selectTab(MainTab.HOME) }
            )

            MainTab.APPS -> PickAppsScreen(
                uiState = uiState,
                onToggleConnected = viewModel::togglePlatformConnected,
                onUpdateRule = viewModel::updatePlatformRule,
                onUpdateDailyLimit = viewModel::updatePlatformDailyLimit,
                onOpenLink = viewModel::openExternalLink,
                onDone = { viewModel.selectTab(MainTab.HOME) },
                onBack = { viewModel.selectTab(MainTab.HOME) }
            )

            MainTab.SETTINGS -> SettingsScreen(
                uiState = uiState,
                onToggleStrictMode = viewModel::setStrictMode,
                onSetDailyGoal = viewModel::setDailyGoalMinutes,
                onSetThemeMode = viewModel::setThemeMode,
                onRestoreLinkBanner = { viewModel.setLinkBannerDismissed(false) },
                onClearCookies = viewModel::clearBrowserCookies,
                onResetHistory = viewModel::clearScreenTimeHistory,
                onBack = { viewModel.selectTab(MainTab.HOME) }
            )
        }
    }
}

/**
 * Clean 5-icon minimalist bottom bar matching SocialLite's monochrome aesthetic
 * with full 48dp+ touch targets and navigationBarsPadding() inset safety.
 */
@Composable
private fun MinimalistBottomBar(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                modifier = Modifier.align(Alignment.TopCenter)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(64.dp)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                mainTabs.forEach { item ->
                    val selected = currentTab == item.tab
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.surfaceContainer
                                else MaterialTheme.colorScheme.surface
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelectTab(item.tab) }
                            )
                            .testTag(item.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                            tint = if (selected) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
            }
        }
    }
}
