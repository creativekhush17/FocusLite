package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.data.local.PlatformRuleEntity
import com.example.domain.SleepEvaluator
import com.example.model.SocialPlatform
import com.example.ui.FocusUiState
import com.example.ui.components.FocusLiteMonogramBadge
import com.example.ui.components.PlatformBadgeIcon
import com.example.ui.components.PlatformRulesBottomSheet
import com.example.ui.components.StrictHoldUnlockDialog
import com.example.ui.theme.FocusEmerald
import kotlin.math.absoluteValue

@Composable
fun HomeScreen(
    uiState: FocusUiState,
    onPlatformFocused: (SocialPlatform) -> Unit,
    onOpenPlatform: (SocialPlatform) -> Unit,
    onOpenLink: (String) -> Boolean,
    onDismissLinkBanner: () -> Unit,
    onSeeDetails: () -> Unit,
    onUpdateRule: (PlatformRuleEntity) -> Unit,
    onToggleStrictMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val connected = uiState.connectedPlatforms
    val initialIndex = remember(connected, uiState.selectedHomePlatform) {
        connected.indexOf(uiState.selectedHomePlatform).coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { connected.size })

    LaunchedEffect(pagerState.currentPage, connected) {
        val focused = connected.getOrNull(pagerState.currentPage)
        if (focused != null && focused != uiState.selectedHomePlatform) {
            onPlatformFocused(focused)
        }
    }

    val activePlatform = connected.getOrElse(pagerState.currentPage) { SocialPlatform.INSTAGRAM }
    val activeRule = uiState.ruleFor(activePlatform)
    val todaySecsForActive = uiState.todaySecondsFor(activePlatform)
    val sleepLock = uiState.sleepStatusFor(activePlatform)

    var showRulesSheet by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showStrictDialog by remember { mutableStateOf(false) }
    var showStrictUnlockDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .widthIn(max = 600.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Top Bar: FocusLite brand mark + Strict Scroll Lock pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FocusLiteMonogramBadge(size = 32.dp)
                Text(
                    text = "FocusLite",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Surface(
                onClick = {
                    if (uiState.preferences.strictModeEnabled) {
                        showStrictUnlockDialog = true
                    } else {
                        showStrictDialog = true
                    }
                },
                shape = CircleShape,
                color = if (uiState.preferences.strictModeEnabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                modifier = Modifier.testTag("strict_scroll_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.preferences.strictModeEnabled) {
                            Icons.Outlined.Lock
                        } else {
                            Icons.Outlined.LockOpen
                        },
                        contentDescription = "Strict Scroll Lock",
                        tint = if (uiState.preferences.strictModeEnabled) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (uiState.preferences.strictModeEnabled) "Locked" else "Scroll",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (uiState.preferences.strictModeEnabled) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // "Open a link in FocusLite" bar matching SocialLite home hub
        AnimatedVisibility(visible = !uiState.preferences.linkBannerDismissed) {
            Surface(
                onClick = { showLinkDialog = true },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_link_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Link,
                        contentDescription = "Open link",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Open a link in FocusLite",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(
                        onClick = onDismissLinkBanner,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Dismiss link bar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Daily metric readout for centered platform
        Text(
            text = "${activePlatform.displayName} today",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = SleepEvaluator.formatDurationShort(todaySecsForActive),
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("home_today_duration")
        )
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onSeeDetails)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("home_see_details_button"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "see details",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "See Screen Time details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Swipeable Horizontal Platform Carousel
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 104.dp),
            pageSpacing = 22.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .testTag("home_platform_carousel")
        ) { page ->
            val platform = connected[page]
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                .absoluteValue.coerceIn(0f, 1f)
            val scale = lerp(1f, 0.72f, pageOffset)
            val alpha = lerp(1f, 0.45f, pageOffset)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    },
                contentAlignment = Alignment.Center
            ) {
                PlatformBadgeIcon(
                    platform = platform,
                    size = 126.dp,
                    elevated = pageOffset < 0.35f,
                    modifier = Modifier
                        .clickable { onOpenPlatform(platform) }
                        .testTag("launch_${platform.id}_button")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Launch CTA pill (with Sleep Lock badge if active)
        Surface(
            onClick = { onOpenPlatform(activePlatform) },
            shape = CircleShape,
            color = if (sleepLock.isLocked) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            modifier = Modifier.testTag("home_open_active_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = if (sleepLock.isLocked) Icons.Rounded.Bedtime else Icons.Outlined.OpenInBrowser,
                    contentDescription = null,
                    tint = if (sleepLock.isLocked) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (sleepLock.isLocked) {
                        "Sleep Lock until ${sleepLock.wakeTimeFormatted}"
                    } else {
                        "Open ${activePlatform.displayName} without ${activePlatform.shortFormName}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (sleepLock.isLocked) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Animated dot pagination indicators
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            connected.forEachIndexed { index, _ ->
                val isSelected = index == pagerState.currentPage
                val width by animateDpAsState(
                    targetValue = if (isSelected) 20.dp else 6.dp,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dotWidth"
                )
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(width)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.outline
                        )
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Card 1: Per-App Settings Card (matching Screenshot 3)
        StylizedHomeActionCard(
            title = "${activePlatform.displayName} Settings",
            subtitle = buildString {
                append("${activeRule.activeRuleCount()} protections active")
                if (activeRule.blockShortForm) append(" · ${activePlatform.shortFormName} blocked")
            },
            accentActive = activeRule.blockShortForm,
            motifType = CardMotif.TOGGLE,
            testTag = "home_app_settings_card",
            onClick = { showRulesSheet = true }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Card 2: Ad & Suggested Post Blocker Card (matching Screenshot 3)
        val totalHiddenToday = uiState.todayAdsBlocked + uiState.todaySuggestedBlocked + uiState.todayShortFormBlocked
        val adBlockerActive = activeRule.blockAds && activeRule.blockSuggested
        StylizedHomeActionCard(
            title = "Ad & Suggested Blocker",
            subtitle = if (totalHiddenToday > 0) {
                "$totalHiddenToday distractions filtered today"
            } else {
                "Hide ads, sponsored & suggested posts"
            },
            accentActive = adBlockerActive,
            motifType = CardMotif.CROSS,
            testTag = "home_ad_blocker_card",
            onClick = { showRulesSheet = true }
        )

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showRulesSheet) {
        PlatformRulesBottomSheet(
            platform = activePlatform,
            rule = activeRule,
            strictModeEnabled = uiState.preferences.strictModeEnabled,
            onRuleUpdated = onUpdateRule,
            onDismiss = { showRulesSheet = false }
        )
    }

    if (showLinkDialog) {
        OpenLinkDialog(
            onOpenLink = { url ->
                if (onOpenLink(url)) {
                    showLinkDialog = false
                }
            },
            onDismiss = { showLinkDialog = false }
        )
    }

    if (showStrictDialog) {
        AlertDialog(
            onDismissRequest = { showStrictDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Enable Strict Scroll Lock?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Turning off Reels, Shorts, Spotlight, or Ad blocking will require a deliberate 5-second press-and-hold confirmation so impulsive urges don't win.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onToggleStrictMode(true)
                        showStrictDialog = false
                    },
                    shape = CircleShape
                ) {
                    Text("Turn On Lock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStrictDialog = false }) {
                    Text("Not now")
                }
            }
        )
    }

    if (showStrictUnlockDialog) {
        StrictHoldUnlockDialog(
            actionLabel = "turn off Strict Scroll Lock",
            onUnlocked = {
                onToggleStrictMode(false)
                showStrictUnlockDialog = false
            },
            onDismiss = { showStrictUnlockDialog = false }
        )
    }
}

private enum class CardMotif { TOGGLE, CROSS }

@Composable
private fun StylizedHomeActionCard(
    title: String,
    subtitle: String,
    accentActive: Boolean,
    motifType: CardMotif,
    testTag: String,
    onClick: () -> Unit
) {
    val motifColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    val motifHighlight = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.11f)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .height(94.dp)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                shape = RoundedCornerShape(24.dp)
            )
            .testTag(testTag)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle oversized monochrome architectural background motif (inspired by Screenshot 3)
            Canvas(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(width = 128.dp, height = 94.dp)
            ) {
                when (motifType) {
                    CardMotif.TOGGLE -> {
                        val pillW = size.width * 0.88f
                        val pillH = size.height * 0.66f
                        val top = (size.height - pillH) / 2f
                        drawRoundRect(
                            color = motifColor,
                            topLeft = Offset(size.width * 0.14f, top),
                            size = Size(pillW, pillH),
                            cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
                        )
                        drawCircle(
                            color = motifHighlight,
                            radius = pillH * 0.36f,
                            center = Offset(size.width * 0.72f, size.height / 2f)
                        )
                    }

                    CardMotif.CROSS -> {
                        val cx = size.width * 0.66f
                        val cy = size.height * 0.54f
                        val r = size.height * 0.34f
                        drawLine(
                            color = motifHighlight,
                            start = Offset(cx - r, cy - r),
                            end = Offset(cx + r, cy + r),
                            strokeWidth = 18.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = motifHighlight,
                            start = Offset(cx + r, cy - r),
                            end = Offset(cx - r, cy + r),
                            strokeWidth = 18.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .fillMaxWidth(0.76f),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (accentActive) FocusEmerald
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun OpenLinkDialog(
    onOpenLink: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var inputUrl by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open a link in FocusLite", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Paste any Instagram, YouTube, Snapchat, or X link to open it without Reels, Shorts, or suggested rabbit holes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = inputUrl,
                    onValueChange = { inputUrl = it },
                    placeholder = { Text("https://instagram.com/...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_link_input")
                )
                Surface(
                    onClick = {
                        val text = clipboard.getText()?.text
                        if (!text.isNullOrBlank()) {
                            inputUrl = text
                        }
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = "Paste from clipboard",
                            modifier = Modifier.size(15.dp)
                        )
                        Text("Paste from clipboard", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onOpenLink(inputUrl) },
                enabled = inputUrl.isNotBlank(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("open_link_submit_button")
            ) {
                Text("Open Clean")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
