package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.SleepEvaluator
import com.example.model.SocialPlatform
import com.example.ui.DayUsageSummary
import com.example.ui.FocusUiState
import com.example.ui.components.PlatformBadgeIcon
import com.example.ui.theme.FocusEmerald

@Composable
fun ScreenTimeScreen(
    uiState: FocusUiState,
    onSelectDay: (Int) -> Unit,
    onOpenPlatform: (SocialPlatform) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var showScoreInfo by remember { mutableStateOf(false) }
    var animateTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateTrigger = true }

    val targetRingFraction = if (animateTrigger) uiState.lockedInScorePercent / 100f else 0f
    val ringSweep by animateFloatAsState(
        targetValue = targetRingFraction,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "focusRingSweep"
    )

    val summaries = uiState.sevenDaySummaries
    val selectedDay: DayUsageSummary? = summaries.getOrNull(uiState.selectedStatsDayIndex)
    val selectedDaySeconds = selectedDay?.totalSeconds ?: uiState.todayTotalSeconds
    val selectedDayLabel = if (uiState.selectedStatsDayIndex == 6) {
        "Today in FocusLite"
    } else {
        "${selectedDay?.slot?.fullDayLabel ?: "Selected day"} in FocusLite"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .widthIn(max = 600.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Screen Time",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Hero Row: Circular Progress Ring + "Locked in today" + Info Icon (matching Screenshot 8)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val ringTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            val ringActiveColor = MaterialTheme.colorScheme.onBackground

            Box(
                modifier = Modifier
                    .size(88.dp)
                    .testTag("locked_in_ring"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 9.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        color = ringTrackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ringActiveColor,
                        startAngle = -90f,
                        sweepAngle = 360f * ringSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "${uiState.lockedInScorePercent}%",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.width(18.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Locked in today",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${SleepEvaluator.formatDurationShort(uiState.todayTotalSeconds)} in FocusLite · goal ${uiState.preferences.dailyGoalMinutes}m",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = { showScoreInfo = true },
                modifier = Modifier.testTag("locked_in_info_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = "How Locked In score is calculated",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        // Last 7 days header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.BarChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Last 7 days",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 7-Day Monochrome Rounded Vertical Bar Chart (matching Screenshot 8)
        SevenDayBarChart(
            summaries = summaries,
            selectedIndex = uiState.selectedStatsDayIndex,
            onSelectDay = onSelectDay
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Today / Selected Day Breakdown Card
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                    RoundedCornerShape(26.dp)
                )
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.HourglassEmpty,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = selectedDayLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    val blockedCount = selectedDay?.totalBlocked ?: 0
                    if (blockedCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = FocusEmerald.copy(alpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = FocusEmerald,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "$blockedCount filtered",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FocusEmerald
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = SleepEvaluator.formatDurationShort(selectedDaySeconds),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("stats_selected_total")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "total",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                val perPlatform = selectedDay?.perPlatformSeconds
                    ?: SocialPlatform.entries.associateWith { 0L }
                val sortedPlatforms = SocialPlatform.entries.sortedByDescending { perPlatform[it] ?: 0L }
                val maxPlatformSeconds = (perPlatform.values.maxOrNull() ?: 0L).coerceAtLeast(60L)

                if (selectedDaySeconds == 0L) {
                    Text(
                        text = "No time logged yet for this day. Launch any platform from Home to start tracking your distraction-free screen time automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    sortedPlatforms.forEach { platform ->
                        val secs = perPlatform[platform] ?: 0L
                        val fraction = if (secs == 0L) 0.04f
                        else (secs.toFloat() / maxPlatformSeconds.toFloat()).coerceIn(0.08f, 1f)

                        PlatformUsageRow(
                            platform = platform,
                            secondsSpent = secs,
                            dailyLimitMinutes = uiState.ruleFor(platform).dailyLimitMinutes,
                            progressFraction = fraction,
                            onClick = { onOpenPlatform(platform) }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showScoreInfo) {
        AlertDialog(
            onDismissRequest = { showScoreInfo = false },
            title = { Text("Locked In Score", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Your Locked In score reflects how much of your daily ${uiState.preferences.dailyGoalMinutes}-minute social budget you've preserved today. Staying mindful and blocking Reels, Shorts, and Spotlight keeps your score high.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showScoreInfo = false }) { Text("Got it") }
            }
        )
    }
}

@Composable
private fun SevenDayBarChart(
    summaries: List<DayUsageSummary>,
    selectedIndex: Int,
    onSelectDay: (Int) -> Unit
) {
    if (summaries.isEmpty()) return
    val maxSeconds = summaries.maxOf { it.totalSeconds }.coerceAtLeast(300L)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        summaries.forEachIndexed { index, summary ->
            val isSelected = index == selectedIndex
            val rawRatio = (summary.totalSeconds.toFloat() / maxSeconds.toFloat()).coerceIn(0f, 1f)
            val barFraction = if (summary.totalSeconds == 0L) 0.08f else (0.14f + rawRatio * 0.86f)
            val animatedFraction by animateFloatAsState(
                targetValue = barFraction,
                animationSpec = tween(durationMillis = 500),
                label = "bar_$index"
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectDay(index) }
                    .testTag("stats_day_bar_$index"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = if (summary.totalSeconds > 0L) {
                        SleepEvaluator.formatDurationShort(summary.totalSeconds)
                    } else {
                        "0m"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) MaterialTheme.colorScheme.onBackground
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .fillMaxHeight(animatedFraction)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                            .background(
                                when {
                                    summary.totalSeconds == 0L -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    isSelected -> MaterialTheme.colorScheme.onBackground
                                    else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f)
                                }
                            )
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = summary.slot.shortDayLetter,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) MaterialTheme.colorScheme.onBackground
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PlatformUsageRow(
    platform: SocialPlatform,
    secondsSpent: Long,
    dailyLimitMinutes: Int,
    progressFraction: Float,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlatformBadgeIcon(platform = platform, size = 36.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = platform.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${SleepEvaluator.formatDurationShort(secondsSpent)} / ${dailyLimitMinutes}m",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            if (secondsSpent > 0L) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.outline
                        )
                )
            }
        }
    }
}
