package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.local.PlatformRuleEntity
import com.example.domain.PlatformFilterEngine
import com.example.domain.SleepEvaluator
import com.example.domain.SleepLockStatus
import com.example.domain.UrlDecision
import com.example.model.SocialPlatform
import com.example.ui.components.PlatformBadgeIcon
import com.example.ui.components.PlatformRulesBottomSheet
import com.example.ui.components.StrictHoldUnlockDialog
import kotlinx.coroutines.delay

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SocialBrowserScreen(
    platform: SocialPlatform,
    initialUrl: String?,
    rule: PlatformRuleEntity,
    strictModeEnabled: Boolean,
    sleepStatus: SleepLockStatus,
    bypassedSleepOnce: Boolean,
    onBypassSleepOnce: () -> Unit,
    onUpdateRule: (PlatformRuleEntity) -> Unit,
    onRecordSeconds: (Long) -> Unit,
    onRecordBlocked: (String) -> Unit,
    onClose: () -> Unit
) {
    // If Sleep Mode is actively locking this app, show the calm Sleep Lock interstitial first
    if (sleepStatus.isLocked && !bypassedSleepOnce) {
        SleepLockInterstitial(
            platform = platform,
            sleepStatus = sleepStatus,
            strictModeEnabled = strictModeEnabled,
            onReturnHome = onClose,
            onBypassOnce = onBypassSleepOnce
        )
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val latestRule by rememberUpdatedState(rule)
    val latestOnRecordSeconds by rememberUpdatedState(onRecordSeconds)
    val latestOnRecordBlocked by rememberUpdatedState(onRecordBlocked)

    var sessionSeconds by remember { mutableLongStateOf(0L) }
    var sessionAdsBlocked by remember { mutableIntStateOf(0) }
    var sessionSuggestedBlocked by remember { mutableIntStateOf(0) }
    var pageProgress by remember { mutableIntStateOf(15) }
    var isLoading by remember { mutableStateOf(true) }
    var blockToastText by remember { mutableStateOf<String?>(null) }
    var showRulesSheet by remember { mutableStateOf(false) }
    var isForeground by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Fullscreen custom view state (e.g., YouTube landscape fullscreen video)
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // On-demand WebRTC camera/mic permission request (for Snapchat Web snaps/calls)
    var pendingWebPermission by remember { mutableStateOf<PermissionRequest?>(null) }
    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val req = pendingWebPermission
        pendingWebPermission = null
        if (req != null) {
            val allGranted = results.values.all { it }
            if (allGranted) {
                req.grant(req.resources)
            } else {
                req.deny()
            }
        }
    }

    // Track activity lifecycle pause/resume accurately
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isForeground = true
                    webViewRef?.onResume()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isForeground = false
                    webViewRef?.onPause()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Live session timer + periodic flush to Room database every 5 seconds
    LaunchedEffect(isForeground) {
        var unflushed = 0L
        while (isForeground) {
            delay(1000L)
            sessionSeconds++
            unflushed++
            if (unflushed >= 5L) {
                latestOnRecordSeconds(unflushed)
                unflushed = 0L
            }
        }
        if (unflushed > 0L) {
            latestOnRecordSeconds(unflushed)
        }
    }

    // Auto-hide route-blocked toast after 2.6 seconds
    LaunchedEffect(blockToastText) {
        if (blockToastText != null) {
            delay(2600L)
            blockToastText = null
        }
    }

    // Re-inject CSS + JS rules live whenever user toggles any switch in the Bottom Sheet
    LaunchedEffect(rule, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        val script = PlatformFilterEngine.buildInjectionScript(platform, rule)
        wv.evaluateJavascript(script, null)
    }

    // Clean hardware Back button handling: exit fullscreen -> WebView back -> close to Home
    BackHandler {
        when {
            fullscreenView != null -> {
                fullscreenCallback?.onCustomViewHidden()
                fullscreenView = null
                fullscreenCallback = null
            }
            webViewRef?.canGoBack() == true -> {
                webViewRef?.goBack()
            }
            else -> onClose()
        }
    }

    // Cleanly dispose WebView on exit
    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                removeJavascriptInterface("FocusLiteBridge")
                destroy()
            }
            webViewRef = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Minimal Telemetry Bar (inspired by Screenshot 2: "⏱ 0:16 · 0 ads · 0 suggested")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("browser_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to FocusLite Hub",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Telemetry pill
                Surface(
                    onClick = { showRulesSheet = true },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.testTag("browser_telemetry_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${SleepEvaluator.formatTimerMmSs(sessionSeconds)} · $sessionAdsBlocked ads · $sessionSuggestedBlocked suggested",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { webViewRef?.reload() },
                        modifier = Modifier.testTag("browser_reload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Reload page",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { showRulesSheet = true },
                        modifier = Modifier.testTag("browser_customize_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Customize ${platform.displayName} blocking",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (isLoading) {
                LinearProgressIndicator(
                    progress = { (pageProgress / 100f).coerceIn(0.08f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainer
                )
            }

            // Embedded Custom Filtered Android WebView
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("social_webview"),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )

                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, true)

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                mediaPlaybackRequiresUserGesture = false
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                setSupportZoom(true)
                                builtInZoomControls = true
                                displayZoomControls = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                userAgentString = PlatformFilterEngine.userAgentFor(platform)
                            }

                            // Bridge for real-time JS -> Kotlin telemetry & route block toasts
                            addJavascriptInterface(
                                object {
                                    @JavascriptInterface
                                    fun onBlocked(type: String) {
                                        mainHandler.post {
                                            when (type) {
                                                "ad" -> sessionAdsBlocked++
                                                "suggested" -> sessionSuggestedBlocked++
                                            }
                                            latestOnRecordBlocked(type)
                                        }
                                    }

                                    @JavascriptInterface
                                    fun onRouteBlocked(message: String) {
                                        mainHandler.post {
                                            blockToastText = message
                                            latestOnRecordBlocked("shortform")
                                        }
                                    }
                                },
                                "FocusLiteBridge"
                            )

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest
                                ): Boolean {
                                    val url = request.url.toString()
                                    return when (
                                        val decision = PlatformFilterEngine.evaluateUrl(
                                            platform,
                                            url,
                                            latestRule
                                        )
                                    ) {
                                        is UrlDecision.Allow -> false
                                        is UrlDecision.Redirect -> {
                                            blockToastText = decision.toastMessage
                                            latestOnRecordBlocked(decision.blockType)
                                            view.loadUrl(decision.targetUrl)
                                            true
                                        }
                                        is UrlDecision.BlockAndGoHome -> {
                                            blockToastText = decision.toastMessage
                                            latestOnRecordBlocked(decision.blockType)
                                            view.loadUrl(decision.homeUrl)
                                            true
                                        }
                                    }
                                }

                                override fun onPageStarted(
                                    view: WebView,
                                    url: String?,
                                    favicon: Bitmap?
                                ) {
                                    isLoading = true
                                    val script = PlatformFilterEngine.buildInjectionScript(
                                        platform,
                                        latestRule
                                    )
                                    view.evaluateJavascript(script, null)
                                }

                                override fun onPageCommitVisible(view: WebView, url: String?) {
                                    super.onPageCommitVisible(view, url)
                                    val script = PlatformFilterEngine.buildInjectionScript(
                                        platform,
                                        latestRule
                                    )
                                    view.evaluateJavascript(script, null)
                                }

                                override fun onPageFinished(view: WebView, url: String?) {
                                    isLoading = false
                                    val script = PlatformFilterEngine.buildInjectionScript(
                                        platform,
                                        latestRule
                                    )
                                    view.evaluateJavascript(script, null)
                                    CookieManager.getInstance().flush()
                                }

                                override fun doUpdateVisitedHistory(
                                    view: WebView,
                                    url: String?,
                                    isReload: Boolean
                                ) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    if (!url.isNullOrBlank()) {
                                        when (
                                            val decision = PlatformFilterEngine.evaluateUrl(
                                                platform,
                                                url,
                                                latestRule
                                            )
                                        ) {
                                            is UrlDecision.Allow -> {
                                                val script = PlatformFilterEngine.buildInjectionScript(
                                                    platform,
                                                    latestRule
                                                )
                                                view.evaluateJavascript(script, null)
                                            }
                                            is UrlDecision.Redirect -> {
                                                blockToastText = decision.toastMessage
                                                latestOnRecordBlocked(decision.blockType)
                                                view.loadUrl(decision.targetUrl)
                                            }
                                            is UrlDecision.BlockAndGoHome -> {
                                                blockToastText = decision.toastMessage
                                                latestOnRecordBlocked(decision.blockType)
                                                view.loadUrl(decision.homeUrl)
                                            }
                                        }
                                    }
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    pageProgress = newProgress
                                    isLoading = newProgress < 96
                                }

                                override fun onShowCustomView(
                                    view: View?,
                                    callback: CustomViewCallback?
                                ) {
                                    fullscreenView = view
                                    fullscreenCallback = callback
                                }

                                override fun onHideCustomView() {
                                    fullscreenView = null
                                    fullscreenCallback?.onCustomViewHidden()
                                    fullscreenCallback = null
                                }

                                override fun onPermissionRequest(request: PermissionRequest?) {
                                    val req = request ?: return
                                    val needed = mutableListOf<String>()
                                    if (req.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
                                        needed += Manifest.permission.CAMERA
                                    }
                                    if (req.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) {
                                        needed += Manifest.permission.RECORD_AUDIO
                                    }
                                    if (needed.isEmpty()) {
                                        req.grant(req.resources)
                                    } else {
                                        pendingWebPermission = req
                                        mediaPermissionLauncher.launch(needed.toTypedArray())
                                    }
                                }
                            }

                            webViewRef = this
                            loadUrl(
                                PlatformFilterEngine.startUrlFor(
                                    platform = platform,
                                    rule = latestRule,
                                    customUrl = initialUrl
                                )
                            )
                        }
                    }
                )

                // Subtle floating FocusLite pill toast when a Short/Reel/Spotlight route is intercepted
                androidx.compose.animation.AnimatedVisibility(
                    visible = blockToastText != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = blockToastText.orEmpty(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }

        // Fullscreen video container (YouTube landscape player)
        fullscreenView?.let { custom ->
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color.Black),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        (custom.parent as? ViewGroup)?.removeView(custom)
                        addView(
                            custom,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                }
            )
        }
    }

    if (showRulesSheet) {
        PlatformRulesBottomSheet(
            platform = platform,
            rule = rule,
            strictModeEnabled = strictModeEnabled,
            onRuleUpdated = onUpdateRule,
            onDismiss = { showRulesSheet = false }
        )
    }
}

@Composable
private fun SleepLockInterstitial(
    platform: SocialPlatform,
    sleepStatus: SleepLockStatus,
    strictModeEnabled: Boolean,
    onReturnHome: () -> Unit,
    onBypassOnce: () -> Unit
) {
    BackHandler(onBack = onReturnHome)
    var showBypassHold by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_sleep_serenity_1797267122401),
            contentDescription = "Serene Sleep Mode moon illustration",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(180.dp)
                .clip(RoundedCornerShape(36.dp))
        )

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlatformBadgeIcon(platform = platform, size = 26.dp)
            Icon(
                imageVector = Icons.Rounded.Bedtime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = if (sleepStatus.isInBufferWindow) "Wind-Down Buffer Active" else "Sleep Mode is Active",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "${platform.displayName} is resting until ${sleepStatus.wakeTimeFormatted} (${sleepStatus.remainingDurationFormatted} remaining). Give your mind a quiet night.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = onReturnHome,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("sleep_lock_return_home")
        ) {
            Text(
                text = "Return to FocusLite",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }

        if (!strictModeEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(
                onClick = { showBypassHold = true },
                modifier = Modifier.testTag("sleep_lock_emergency_bypass")
            ) {
                Text(
                    text = "Need urgent access? Hold to open once",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showBypassHold) {
        StrictHoldUnlockDialog(
            actionLabel = "open ${platform.displayName} during Sleep Mode",
            holdSeconds = 5,
            onUnlocked = {
                showBypassHold = false
                onBypassOnce()
            },
            onDismiss = { showBypassHold = false }
        )
    }
}
