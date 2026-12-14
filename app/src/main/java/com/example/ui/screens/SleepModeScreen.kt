package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.DayScheduleEntity
import com.example.domain.SleepEvaluator
import com.example.model.SocialPlatform
import com.example.ui.FocusUiState
import com.example.ui.components.PlatformBadgeIcon
import com.example.ui.theme.CharcoalSoft
import com.example.ui.theme.FocusEmerald
import com.example.ui.theme.FocusEmeraldBright
import com.example.ui.theme.WakeCrimson
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class DragHandle { NONE, BEDTIME, WAKE }
private enum class TimePickTarget { BEDTIME, WAKE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepModeScreen(
    uiState: FocusUiState,
    onSetSleepMode: (Boolean) -> Unit,
    onSetSleepTimes: (Int, Int) -> Unit,
    onSetBufferMinutes: (Int) -> Unit,
    onSetReminderEnabled: (Boolean) -> Unit,
    onToggleExemptApp: (SocialPlatform) -> Unit,
    onUpdateDaySchedule: (DayScheduleEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val prefs = uiState.preferences
    val bedtime = prefs.defaultBedtimeMinutes
    val wake = prefs.defaultWakeMinutes
    val durationMinutes = SleepEvaluator.sleepDurationMinutes(bedtime, wake)
    val durationHours = durationMinutes / 60
    val durationRemMins = durationMinutes % 60

    val exemptApps = SocialPlatform.entries.filter { uiState.ruleFor(it).isExemptFromSleep }

    var showInfoDialog by remember { mutableStateOf(false) }
    var timePickerTarget by remember { mutableStateOf<TimePickTarget?>(null) }
    var showBufferDialog by remember { mutableStateOf(false) }
    var showExemptSheet by remember { mutableStateOf(false) }
    var showDayScheduleSheet by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetReminderEnabled(granted)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .widthIn(max = 600.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Header: Sleep Mode (?)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Sleep Mode",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            IconButton(onClick = { showInfoDialog = true }) {
                Icon(
                    imageVector = Icons.Outlined.HelpOutline,
                    contentDescription = "How Sleep Mode works",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Surface(
                shape = CircleShape,
                color = if (prefs.sleepModeEnabled) FocusEmerald.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceContainer
            ) {
                Text(
                    text = if (prefs.sleepModeEnabled) "Active" else "Paused",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (prefs.sleepModeEnabled) FocusEmerald
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Interactive 24-Hour Circular Sleep Clock Dial (matching Screenshot 9!)
        SleepCircularClockDial(
            bedtimeMinutes = bedtime,
            wakeMinutes = wake,
            durationHours = durationHours,
            durationRemMins = durationRemMins,
            sleepEnabled = prefs.sleepModeEnabled,
            onTimesChanged = onSetSleepTimes,
            modifier = Modifier
                .size(268.dp)
                .testTag("sleep_circular_dial")
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Bedtime & Wake clickable timestamps (exact Screenshot 9 layout)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { timePickerTarget = TimePickTarget.BEDTIME }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("sleep_bedtime_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Bedtime",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = SleepEvaluator.formatTime12h(bedtime),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { timePickerTarget = TimePickTarget.WAKE }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("sleep_wake_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Wake",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = SleepEvaluator.formatTime12h(wake),
                    style = MaterialTheme.typography.headlineMedium,
                    color = WakeCrimson
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // "Custom Schedule by Day +" pill bar
        Surface(
            onClick = { showDayScheduleSheet = true },
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                    RoundedCornerShape(18.dp)
                )
                .testTag("sleep_custom_schedule_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                val enabledDaysCount = uiState.daySchedules.count { it.enabled }
                Text(
                    text = "Custom Schedule by Day ($enabledDaysCount/7)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Edit weekly schedule",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3 Compact Stat Cards in a Row (Alarm / Buffer time / Exempt apps — exact Screenshot 9!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SleepOptionCard(
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = if (prefs.sleepReminderEnabled) FocusEmerald
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = "Alarm",
                value = if (prefs.sleepReminderEnabled) "On" else "Off",
                testTag = "sleep_alarm_card",
                onClick = {
                    if (!prefs.sleepReminderEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onSetReminderEnabled(!prefs.sleepReminderEnabled)
                    }
                },
                modifier = Modifier.weight(1f)
            )

            SleepOptionCard(
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.HourglassTop,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = "Buffer time",
                value = if (prefs.sleepBufferMinutes == 0) "Off" else "${prefs.sleepBufferMinutes} min",
                testTag = "sleep_buffer_card",
                onClick = { showBufferDialog = true },
                modifier = Modifier.weight(1f)
            )

            SleepOptionCard(
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = "Exempt apps",
                value = if (exemptApps.isEmpty()) "None" else "${exemptApps.size} app${if (exemptApps.size > 1) "s" else ""}",
                testTag = "sleep_exempt_card",
                onClick = { showExemptSheet = true },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Full-Width Obsidian Pill Toggle CTA (exact Screenshot 9!)
        Button(
            onClick = { onSetSleepMode(!prefs.sleepModeEnabled) },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("sleep_master_toggle_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.PowerSettingsNew,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (prefs.sleepModeEnabled) "Turn off Sleep Mode" else "Turn on Sleep Mode",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    // Precision TimePicker Dialog
    timePickerTarget?.let { target ->
        val initialMins = if (target == TimePickTarget.BEDTIME) bedtime else wake
        val pickerState = rememberTimePickerState(
            initialHour = initialMins / 60,
            initialMinute = initialMins % 60,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { timePickerTarget = null },
            title = {
                Text(
                    text = if (target == TimePickTarget.BEDTIME) "Set Bedtime" else "Set Wake Time",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosen = pickerState.hour * 60 + pickerState.minute
                        if (target == TimePickTarget.BEDTIME) {
                            onSetSleepTimes(chosen, wake)
                        } else {
                            onSetSleepTimes(bedtime, chosen)
                        }
                        timePickerTarget = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { timePickerTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Buffer Time Selector Dialog
    if (showBufferDialog) {
        val options = listOf(0, 15, 30, 45, 60)
        AlertDialog(
            onDismissRequest = { showBufferDialog = false },
            title = { Text("Wind-Down Buffer Time", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Lock social feeds before bedtime so your brain can wind down peacefully.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    options.forEach { mins ->
                        val selected = prefs.sleepBufferMinutes == mins
                        Surface(
                            onClick = {
                                onSetBufferMinutes(mins)
                                showBufferDialog = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (mins == 0) "No buffer (lock at bedtime)" else "$mins minutes before bedtime",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBufferDialog = false }) { Text("Close") }
            }
        )
    }

    // Exempt Apps Multi-Select Sheet
    if (showExemptSheet) {
        ModalBottomSheet(
            onDismissRequest = { showExemptSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text("Exempt Apps", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Exempt apps remain accessible during Sleep Mode hours.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                SocialPlatform.entries.forEach { platform ->
                    val exempt = uiState.ruleFor(platform).isExemptFromSleep
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onToggleExemptApp(platform) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlatformBadgeIcon(platform = platform, size = 34.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = platform.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Checkbox(
                            checked = exempt,
                            onCheckedChange = { onToggleExemptApp(platform) }
                        )
                    }
                }
            }
        }
    }

    // Custom Schedule by Day Sheet
    if (showDayScheduleSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDayScheduleSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text("Schedule by Day", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Choose which days Sleep Mode automatically locks social feeds.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column {
                        uiState.daySchedules.forEachIndexed { idx, sched ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = SleepEvaluator.dayName(sched.dayOfWeek),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (sched.enabled) {
                                            "${SleepEvaluator.formatTime12h(bedtime)} – ${SleepEvaluator.formatTime12h(wake)}"
                                        } else {
                                            "Sleep Mode off"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = sched.enabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateDaySchedule(sched.copy(enabled = enabled))
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = FocusEmeraldBright
                                    )
                                )
                            }
                            if (idx < uiState.daySchedules.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text("About Sleep Mode", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Drag the moon (Bedtime) or red bell (Wake) handle around the 24-hour clock dial—or tap either timestamp directly. When enabled, FocusLite protects your sleep window and wind-down buffer by blocking non-exempt apps until morning.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) { Text("Got it") }
            }
        )
    }
}

@Composable
private fun SleepCircularClockDial(
    bedtimeMinutes: Int,
    wakeMinutes: Int,
    durationHours: Int,
    durationRemMins: Int,
    sleepEnabled: Boolean,
    onTimesChanged: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestBed by rememberUpdatedState(bedtimeMinutes)
    val latestWake by rememberUpdatedState(wakeMinutes)
    val latestOnChanged by rememberUpdatedState(onTimesChanged)

    var activeHandle by remember { mutableStateOf(DragHandle.NONE) }
    var draftBed by remember(bedtimeMinutes) { mutableIntStateOf(bedtimeMinutes) }
    var draftWake by remember(wakeMinutes) { mutableIntStateOf(wakeMinutes) }

    val trackColor = MaterialTheme.colorScheme.surfaceContainer
    val arcColor = if (sleepEnabled) MaterialTheme.colorScheme.onBackground
    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val tickColor = MaterialTheme.colorScheme.outline
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    fun minutesToAngleRad(mins: Int): Double {
        // 00:00 (midnight) at top (-90 deg), 6:00 right (0 deg), 12:00 bottom (90 deg), 18:00 left (180 deg)
        val deg = (mins / 1440.0) * 360.0 - 90.0
        return deg * PI / 180.0
    }

    fun offsetToMinutesSnapped(pos: Offset, center: Offset): Int {
        val angleDeg = Math.toDegrees(atan2((pos.y - center.y).toDouble(), (pos.x - center.x).toDouble()))
        val normalized = ((angleDeg + 90.0) % 360.0 + 360.0) % 360.0
        val rawMins = (normalized / 360.0) * 1440.0
        return (((rawMins / 15.0).roundToInt() * 15) % 1440 + 1440) % 1440
    }

    Box(
        modifier = modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { startOffset ->
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = (minOf(size.width, size.height) / 2f) - 24.dp.toPx()
                    val bedRad = minutesToAngleRad(latestBed)
                    val wakeRad = minutesToAngleRad(latestWake)
                    val bedPos = Offset(
                        center.x + (radius * cos(bedRad)).toFloat(),
                        center.y + (radius * sin(bedRad)).toFloat()
                    )
                    val wakePos = Offset(
                        center.x + (radius * cos(wakeRad)).toFloat(),
                        center.y + (radius * sin(wakeRad)).toFloat()
                    )
                    val distBed = hypot(startOffset.x - bedPos.x, startOffset.y - bedPos.y)
                    val distWake = hypot(startOffset.x - wakePos.x, startOffset.y - wakePos.y)
                    activeHandle = if (distBed <= distWake) DragHandle.BEDTIME else DragHandle.WAKE
                },
                onDragEnd = {
                    latestOnChanged(draftBed, draftWake)
                    activeHandle = DragHandle.NONE
                },
                onDragCancel = {
                    activeHandle = DragHandle.NONE
                },
                onDrag = { change, _ ->
                    change.consume()
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val snapped = offsetToMinutesSnapped(change.position, center)
                    when (activeHandle) {
                        DragHandle.BEDTIME -> {
                            draftBed = snapped
                            latestOnChanged(draftBed, draftWake)
                        }
                        DragHandle.WAKE -> {
                            draftWake = snapped
                            latestOnChanged(draftBed, draftWake)
                        }
                        DragHandle.NONE -> {}
                    }
                }
            )
        },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = 24.dp.toPx()
            val radius = (minOf(size.width, size.height) / 2f) - strokeW
            val center = Offset(size.width / 2f, size.height / 2f)
            val arcTopLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            // Outer mist ring
            drawCircle(
                color = trackColor,
                radius = radius,
                center = center,
                style = Stroke(width = strokeW)
            )

            // Inner clock dial subtle ticks (24 ticks)
            val innerTickOuter = radius - strokeW * 0.72f
            val innerTickInner = innerTickOuter - 7.dp.toPx()
            for (h in 0 until 24) {
                val rad = (h * 15.0 - 90.0) * PI / 180.0
                val isMajor = h % 6 == 0
                val startR = if (isMajor) innerTickInner - 3.dp.toPx() else innerTickInner
                drawLine(
                    color = if (isMajor) labelColor.copy(alpha = 0.65f) else tickColor,
                    start = Offset(
                        center.x + (startR * cos(rad)).toFloat(),
                        center.y + (startR * sin(rad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (innerTickOuter * cos(rad)).toFloat(),
                        center.y + (innerTickOuter * sin(rad)).toFloat()
                    ),
                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Sleep arc sweep
            val startAngle = (draftBed / 1440f) * 360f - 90f
            val sweepMinutes = SleepEvaluator.sleepDurationMinutes(draftBed, draftWake)
            val sweepAngle = (sweepMinutes / 1440f) * 360f

            drawArc(
                color = arcColor,
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Bedtime handle circle
            val bedRad = minutesToAngleRad(draftBed)
            val bedCenter = Offset(
                center.x + (radius * cos(bedRad)).toFloat(),
                center.y + (radius * sin(bedRad)).toFloat()
            )
            drawCircle(
                color = CharcoalSoft,
                radius = 16.dp.toPx(),
                center = bedCenter
            )
            // Small crescent moon glyph inside bedtime handle
            drawCircle(
                color = Color.White,
                radius = 6.dp.toPx(),
                center = bedCenter
            )
            drawCircle(
                color = CharcoalSoft,
                radius = 5.dp.toPx(),
                center = Offset(bedCenter.x + 3.dp.toPx(), bedCenter.y - 2.dp.toPx())
            )

            // Wake handle circle (red bell center)
            val wakeRad = minutesToAngleRad(draftWake)
            val wakeCenter = Offset(
                center.x + (radius * cos(wakeRad)).toFloat(),
                center.y + (radius * sin(wakeRad)).toFloat()
            )
            drawCircle(
                color = CharcoalSoft,
                radius = 16.dp.toPx(),
                center = wakeCenter
            )
            drawCircle(
                color = WakeCrimson,
                radius = 6.5.dp.toPx(),
                center = wakeCenter
            )
        }

        // 24-hour cardinal labels (0, 6, 12, 18)
        Text(
            text = "0",
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp)
        )
        Text(
            text = "6",
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 56.dp)
        )
        Text(
            text = "12",
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 56.dp)
        )
        Text(
            text = "18",
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 52.dp)
        )

        // Center Sleep Duration Readout ("7h 15m / Sleep")
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (durationRemMins == 0) "${durationHours}h" else "${durationHours}h ${durationRemMins}m",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Sleep",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SleepOptionCard(
    icon: @Composable () -> Unit,
    label: String,
    value: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .height(104.dp)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                RoundedCornerShape(20.dp)
            )
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            icon()
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}
