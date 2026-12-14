package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PlatformRuleEntity
import com.example.model.SocialPlatform
import com.example.ui.theme.FocusEmeraldBright
import kotlinx.coroutines.delay

/**
 * SocialLite-inspired Per-App Blocking Bottom Sheet ("Customize every aspect").
 * Supports live rule updates both from Home and directly over the active WebView.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlatformRulesBottomSheet(
    platform: SocialPlatform,
    rule: PlatformRuleEntity,
    strictModeEnabled: Boolean,
    onRuleUpdated: (PlatformRuleEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var helpDialogTitle by remember { mutableStateOf<String?>(null) }
    var helpDialogBody by remember { mutableStateOf<String?>(null) }
    var pendingUnlockAction by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    fun requestRuleChange(
        label: String,
        isDisablingCoreProtection: Boolean,
        applyChange: () -> Unit
    ) {
        if (strictModeEnabled && isDisablingCoreProtection) {
            pendingUnlockAction = label to applyChange
        } else {
            applyChange()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
            // Header row: Platform Title centered + Done pill on right
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp)
            ) {
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PlatformBadgeIcon(platform = platform, size = 28.dp)
                    Text(
                        text = platform.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .testTag("rules_sheet_done_button")
                ) {
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // Section 1: Blocking
            Text(
                text = "Blocking",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)
            )

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    RuleToggleRow(
                        label = platform.blockShortFormLabel,
                        checked = rule.blockShortForm,
                        showLockIcon = strictModeEnabled && rule.blockShortForm,
                        testTag = "toggle_block_short_form",
                        onCheckedChange = { enabled ->
                            requestRuleChange(platform.blockShortFormLabel, !enabled) {
                                onRuleUpdated(rule.copy(blockShortForm = enabled))
                            }
                        }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    RuleToggleRow(
                        label = platform.blockExploreLabel,
                        checked = rule.blockExploreOrSearch,
                        helpText = platform.blockExploreHelp,
                        showLockIcon = strictModeEnabled && rule.blockExploreOrSearch,
                        testTag = "toggle_block_explore",
                        onHelpClick = {
                            helpDialogTitle = platform.blockExploreLabel
                            helpDialogBody = platform.blockExploreHelp
                        },
                        onCheckedChange = { enabled ->
                            requestRuleChange(platform.blockExploreLabel, !enabled) {
                                onRuleUpdated(rule.copy(blockExploreOrSearch = enabled))
                            }
                        }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    RuleToggleRow(
                        label = platform.secondaryBlockLabel,
                        checked = rule.blockSecondary,
                        helpText = platform.secondaryBlockHelp,
                        testTag = "toggle_block_secondary",
                        onHelpClick = {
                            helpDialogTitle = platform.secondaryBlockLabel
                            helpDialogBody = platform.secondaryBlockHelp
                        },
                        onCheckedChange = { enabled ->
                            onRuleUpdated(rule.copy(blockSecondary = enabled))
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Section 2: Advanced Settings
            Text(
                text = "Advanced Settings",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)
            )

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    RuleToggleRow(
                        label = platform.extraSettingLabel,
                        checked = rule.extraSettingEnabled,
                        helpText = platform.extraSettingHelp,
                        testTag = "toggle_extra_setting",
                        onHelpClick = {
                            helpDialogTitle = platform.extraSettingLabel
                            helpDialogBody = platform.extraSettingHelp
                        },
                        onCheckedChange = { enabled ->
                            onRuleUpdated(rule.copy(extraSettingEnabled = enabled))
                        }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    RuleToggleRow(
                        label = "Block Ads",
                        checked = rule.blockAds,
                        showLockIcon = strictModeEnabled && rule.blockAds,
                        testTag = "toggle_block_ads",
                        onCheckedChange = { enabled ->
                            requestRuleChange("Block Ads", !enabled) {
                                onRuleUpdated(rule.copy(blockAds = enabled))
                            }
                        }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    RuleToggleRow(
                        label = "Block Suggested Posts",
                        checked = rule.blockSuggested,
                        showLockIcon = strictModeEnabled && rule.blockSuggested,
                        testTag = "toggle_block_suggested",
                        onCheckedChange = { enabled ->
                            requestRuleChange("Block Suggested Posts", !enabled) {
                                onRuleUpdated(rule.copy(blockSuggested = enabled))
                            }
                        }
                    )
                }
            }
        }
    }

    if (helpDialogTitle != null && helpDialogBody != null) {
        AlertDialog(
            onDismissRequest = { helpDialogTitle = null },
            title = { Text(helpDialogTitle.orEmpty(), style = MaterialTheme.typography.titleLarge) },
            text = { Text(helpDialogBody.orEmpty(), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { helpDialogTitle = null }) {
                    Text("Got it")
                }
            }
        )
    }

    pendingUnlockAction?.let { (label, action) ->
        StrictHoldUnlockDialog(
            actionLabel = "Disable \"$label\"",
            onUnlocked = {
                pendingUnlockAction = null
                action()
            },
            onDismiss = { pendingUnlockAction = null }
        )
    }
}

@Composable
private fun RuleToggleRow(
    label: String,
    checked: Boolean,
    testTag: String,
    helpText: String? = null,
    showLockIcon: Boolean = false,
    onHelpClick: (() -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
        if (helpText != null && onHelpClick != null) {
            IconButton(
                onClick = onHelpClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.HelpOutline,
                    contentDescription = "Info about $label",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        if (showLockIcon) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Protected by Strict Scroll Lock",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = FocusEmeraldBright,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = MaterialTheme.colorScheme.outline,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

/**
 * Friction barrier when Strict Scroll Lock is enabled: requires a deliberate 5-second press-and-hold
 * to turn off core focus protections, stopping impulsive habits.
 */
@Composable
fun StrictHoldUnlockDialog(
    actionLabel: String,
    holdSeconds: Int = 5,
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit
) {
    var isHolding by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val animatedProgress by animateFloatAsState(targetValue = progress, label = "holdProgress")

    LaunchedEffect(isHolding) {
        if (isHolding) {
            val steps = holdSeconds * 20
            for (i in 1..steps) {
                delay(50L)
                if (!isHolding) break
                progress = i.toFloat() / steps.toFloat()
                if (i == steps) {
                    onUnlocked()
                }
            }
        } else {
            progress = 0f
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Strict Lock Active",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Strict Scroll Lock",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Take a breath before you $actionLabel. Press and hold the button below for $holdSeconds seconds to confirm.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isHolding) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainer
                        )
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    isHolding = true
                                    tryAwaitRelease()
                                    isHolding = false
                                }
                            )
                        }
                        .padding(vertical = 15.dp)
                        .testTag("strict_hold_confirm_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isHolding) "Keep holding..." else "Hold for ${holdSeconds}s to unlock",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isHolding) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Stay Focused")
            }
        }
    )
}
