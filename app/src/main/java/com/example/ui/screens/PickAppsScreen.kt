package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.local.PlatformRuleEntity
import com.example.model.SocialPlatform
import com.example.ui.FocusUiState
import com.example.ui.components.FocusLiteMonogramBadge
import com.example.ui.components.PlatformBadgeIcon
import com.example.ui.components.PlatformRulesBottomSheet
import com.example.ui.theme.FocusEmerald
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun PickAppsScreen(
    uiState: FocusUiState,
    onToggleConnected: (SocialPlatform) -> Unit,
    onUpdateRule: (PlatformRuleEntity) -> Unit,
    onUpdateDailyLimit: (SocialPlatform, Int) -> Unit,
    onOpenLink: (String) -> Boolean,
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var showInfoDialog by remember { mutableStateOf(false) }
    var showManageRulesList by remember { mutableStateOf(false) }
    var showLimitsSheet by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var editingRulePlatform by remember { mutableStateOf<SocialPlatform?>(null) }

    val connectedCount = SocialPlatform.entries.count { uiState.ruleFor(it).isConnected }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .widthIn(max = 600.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Header: Pick Apps (?) + Green Checkmark confirmation
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Pick Apps",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(onClick = { showInfoDialog = true }) {
                    Icon(
                        imageVector = Icons.Outlined.HelpOutline,
                        contentDescription = "How Pick Apps works",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                onClick = onDone,
                shape = CircleShape,
                color = FocusEmerald.copy(alpha = 0.12f),
                modifier = Modifier
                    .size(44.dp)
                    .border(1.5.dp, FocusEmerald, CircleShape)
                    .testTag("pick_apps_done_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Save selection",
                        tint = FocusEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Radial Hub Canvas connecting FocusLite center badge to the 4 orbiting social apps
        RadialAppsHub(
            uiState = uiState,
            onToggleConnected = onToggleConnected,
            modifier = Modifier
                .fillMaxWidth()
                .height(296.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Connected status caption
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = FocusEmerald,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (connectedCount == SocialPlatform.entries.size) {
                    "All connected"
                } else {
                    "$connectedCount of ${SocialPlatform.entries.size} connected"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = "tap an app to add or remove it from Home",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Two Action Tiles side-by-side (matching Screenshot 6: Manage Apps | Daily Limits)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                onClick = { showManageRulesList = true },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        RoundedCornerShape(20.dp)
                    )
                    .testTag("pick_apps_manage_rules")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Manage Rules",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Surface(
                onClick = { showLimitsSheet = true },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        RoundedCornerShape(20.dp)
                    )
                    .testTag("pick_apps_daily_limits")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Daily Limits",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Share Links card (matching bottom banner tile in Screenshot 6)
        Surface(
            onClick = { showLinkDialog = true },
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                    RoundedCornerShape(20.dp)
                )
                .testTag("pick_apps_share_links_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Direct Share Links",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Share IG, YouTube, Snapchat or X links directly into FocusLite",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text("Your Distraction-Free Hub", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Connected apps appear on your FocusLite Home launcher and open inside FocusLite's real-time filtered browser—removing Reels, Shorts, Spotlight, and suggested posts with zero Accessibility permissions.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) { Text("Got it") }
            }
        )
    }

    if (showManageRulesList) {
        ManageAllRulesSheet(
            uiState = uiState,
            onSelectPlatform = { platform ->
                showManageRulesList = false
                editingRulePlatform = platform
            },
            onDismiss = { showManageRulesList = false }
        )
    }

    editingRulePlatform?.let { platform ->
        PlatformRulesBottomSheet(
            platform = platform,
            rule = uiState.ruleFor(platform),
            strictModeEnabled = uiState.preferences.strictModeEnabled,
            onRuleUpdated = onUpdateRule,
            onDismiss = { editingRulePlatform = null }
        )
    }

    if (showLimitsSheet) {
        DailyLimitsBottomSheet(
            uiState = uiState,
            onUpdateLimit = onUpdateDailyLimit,
            onDismiss = { showLimitsSheet = false }
        )
    }

    if (showLinkDialog) {
        OpenLinkDialog(
            onOpenLink = { url ->
                if (onOpenLink(url)) showLinkDialog = false
            },
            onDismiss = { showLinkDialog = false }
        )
    }
}

@Composable
private fun RadialAppsHub(
    uiState: FocusUiState,
    onToggleConnected: (SocialPlatform) -> Unit,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.outline
    val activeLineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
    val platforms = SocialPlatform.entries
    // Balanced radial angles (top, right, bottom, left with gentle editorial offset)
    val anglesDeg = listOf(-90.0, 0.0, 90.0, 180.0)

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val centerX = constraints.maxWidth / 2f
        val centerY = constraints.maxHeight / 2f
        val radiusPx = (minOf(constraints.maxWidth, constraints.maxHeight) * 0.35f)

        // Orbit rings & spokes
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = lineColor.copy(alpha = 0.45f),
                radius = radiusPx,
                center = Offset(centerX, centerY),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                )
            )
            platforms.forEachIndexed { idx, platform ->
                val rad = anglesDeg[idx] * PI / 180.0
                val endX = centerX + (radiusPx * cos(rad)).toFloat()
                val endY = centerY + (radiusPx * sin(rad)).toFloat()
                val isConnected = uiState.ruleFor(platform).isConnected
                drawLine(
                    color = if (isConnected) activeLineColor else lineColor.copy(alpha = 0.4f),
                    start = Offset(centerX, centerY),
                    end = Offset(endX, endY),
                    strokeWidth = if (isConnected) 2.dp.toPx() else 1.2.dp.toPx(),
                    pathEffect = if (isConnected) null else PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                )
            }
        }

        // Center FocusLite Monogram Hub
        FocusLiteMonogramBadge(size = 72.dp)

        // 4 Orbiting App Nodes
        val nodeSize = 62.dp
        platforms.forEachIndexed { idx, platform ->
            val rad = anglesDeg[idx] * PI / 180.0
            val offsetX = (radiusPx * cos(rad)).roundToInt()
            val offsetY = (radiusPx * sin(rad)).roundToInt()
            val isConnected = uiState.ruleFor(platform).isConnected
            val scale by animateFloatAsState(
                targetValue = if (isConnected) 1f else 0.88f,
                label = "nodeScale_${platform.id}"
            )

            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX, offsetY) }
                    .size(nodeSize + 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(nodeSize * scale)
                        .clickable { onToggleConnected(platform) }
                        .testTag("radial_toggle_${platform.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    PlatformBadgeIcon(
                        platform = platform,
                        size = nodeSize * scale,
                        elevated = isConnected,
                        dimmed = !isConnected
                    )
                    if (isConnected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(FocusEmerald)
                                .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "${platform.displayName} connected",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManageAllRulesSheet(
    uiState: FocusUiState,
    onSelectPlatform: (SocialPlatform) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            Text(
                text = "Customize Blocking Rules",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 14.dp)
            )
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column {
                    SocialPlatform.entries.forEachIndexed { idx, platform ->
                        val rule = uiState.ruleFor(platform)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectPlatform(platform) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlatformBadgeIcon(platform = platform, size = 38.dp)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = platform.displayName,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${rule.activeRuleCount()} rules active · ${if (rule.blockShortForm) "${platform.shortFormName} blocked" else "${platform.shortFormName} allowed"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (idx < SocialPlatform.entries.lastIndex) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DailyLimitsBottomSheet(
    uiState: FocusUiState,
    onUpdateLimit: (SocialPlatform, Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Daily App Goals",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Set mindful daily targets for each platform. FocusLite tracks your time automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SocialPlatform.entries.forEach { platform ->
                val rule = uiState.ruleFor(platform)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PlatformBadgeIcon(platform = platform, size = 28.dp)
                                Text(platform.displayName, style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "${rule.dailyLimitMinutes} min / day",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = rule.dailyLimitMinutes.toFloat(),
                            onValueChange = { onUpdateLimit(platform, (it / 5f).roundToInt() * 5) },
                            valueRange = 5f..120f,
                            steps = 22,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }
        }
    }
}
