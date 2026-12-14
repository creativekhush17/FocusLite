package com.example.domain

import com.example.data.local.PlatformRuleEntity
import com.example.model.SocialPlatform

sealed interface UrlDecision {
    data object Allow : UrlDecision
    data class Redirect(
        val targetUrl: String,
        val toastMessage: String,
        val blockType: String
    ) : UrlDecision

    data class BlockAndGoHome(
        val homeUrl: String,
        val toastMessage: String,
        val blockType: String
    ) : UrlDecision
}

object PlatformFilterEngine {

    private const val MOBILE_CHROME_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.135 Mobile Safari/537.36"

    private const val DESKTOP_CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun userAgentFor(platform: SocialPlatform): String =
        if (platform.requiresDesktopUserAgent) DESKTOP_CHROME_UA else MOBILE_CHROME_UA

    fun startUrlFor(platform: SocialPlatform, rule: PlatformRuleEntity, customUrl: String? = null): String {
        if (!customUrl.isNullOrBlank()) {
            val normalized = normalizeUrl(customUrl)
            val decision = evaluateUrl(platform, normalized, rule)
            return when (decision) {
                is UrlDecision.Allow -> normalized
                is UrlDecision.Redirect -> decision.targetUrl
                is UrlDecision.BlockAndGoHome -> decision.homeUrl
            }
        }
        return when (platform) {
            SocialPlatform.INSTAGRAM -> if (rule.extraSettingEnabled) {
                "https://www.instagram.com/?variant=following"
            } else {
                platform.baseUrl
            }
            else -> platform.baseUrl
        }
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun evaluateUrl(
        platform: SocialPlatform,
        rawUrl: String,
        rule: PlatformRuleEntity
    ): UrlDecision {
        val url = rawUrl.lowercase()
        return when (platform) {
            SocialPlatform.INSTAGRAM -> {
                if (rule.blockShortForm && (url.contains("/reels") || url.contains("/reel/"))) {
                    UrlDecision.BlockAndGoHome(
                        homeUrl = startUrlFor(platform, rule),
                        toastMessage = "Reels blocked by FocusLite",
                        blockType = "shortform"
                    )
                } else if (rule.blockExploreOrSearch && url.contains("/explore")) {
                    UrlDecision.BlockAndGoHome(
                        homeUrl = startUrlFor(platform, rule),
                        toastMessage = "Explore blocked by FocusLite",
                        blockType = "shortform"
                    )
                } else {
                    UrlDecision.Allow
                }
            }

            SocialPlatform.YOUTUBE -> {
                if (rule.blockShortForm && url.contains("/shorts")) {
                    val shortsId = Regex("""/shorts/([A-Za-z0-9_-]+)""").find(rawUrl)?.groupValues?.getOrNull(1)
                    if (rule.extraSettingEnabled && !shortsId.isNullOrBlank()) {
                        UrlDecision.Redirect(
                            targetUrl = "https://m.youtube.com/watch?v=$shortsId",
                            toastMessage = "Opened Short as normal video",
                            blockType = "shortform"
                        )
                    } else {
                        UrlDecision.BlockAndGoHome(
                            homeUrl = "https://m.youtube.com/",
                            toastMessage = "Shorts blocked by FocusLite",
                            blockType = "shortform"
                        )
                    }
                } else {
                    UrlDecision.Allow
                }
            }

            SocialPlatform.SNAPCHAT -> {
                if (rule.blockShortForm && url.contains("/spotlight")) {
                    UrlDecision.BlockAndGoHome(
                        homeUrl = "https://web.snapchat.com/",
                        toastMessage = "Spotlight blocked by FocusLite",
                        blockType = "shortform"
                    )
                } else if (rule.blockExploreOrSearch && url.contains("/discover")) {
                    UrlDecision.BlockAndGoHome(
                        homeUrl = "https://web.snapchat.com/",
                        toastMessage = "Discover blocked by FocusLite",
                        blockType = "shortform"
                    )
                } else {
                    UrlDecision.Allow
                }
            }

            SocialPlatform.X -> {
                if (rule.blockExploreOrSearch && (url.contains("/explore") || url.contains("/i/trends"))) {
                    UrlDecision.BlockAndGoHome(
                        homeUrl = "https://x.com/home",
                        toastMessage = "Explore blocked by FocusLite",
                        blockType = "shortform"
                    )
                } else if (rule.blockSecondary && url.contains("/i/immersive_timeline")) {
                    UrlDecision.BlockAndGoHome(
                        homeUrl = "https://x.com/home",
                        toastMessage = "Video swipe blocked by FocusLite",
                        blockType = "shortform"
                    )
                } else {
                    UrlDecision.Allow
                }
            }
        }
    }

    /**
     * Generates an idempotent CSS + MutationObserver JavaScript bundle.
     * Re-running this script after toggling rules in the live Bottom Sheet updates
     * both static CSS selectors and dynamic DOM filters immediately without reload.
     */
    fun buildInjectionScript(platform: SocialPlatform, rule: PlatformRuleEntity): String {
        val css = buildCss(platform, rule)
            .replace("\\", "\\\\")
            .replace("`", "\\`")
            .replace("$", "\\$")

        val configJson = """
            {
              "platform": "${platform.id}",
              "blockShortForm": ${rule.blockShortForm},
              "blockExplore": ${rule.blockExploreOrSearch},
              "blockAds": ${rule.blockAds},
              "blockSuggested": ${rule.blockSuggested},
              "blockSecondary": ${rule.blockSecondary},
              "extra": ${rule.extraSettingEnabled}
            }
        """.trimIndent()

        return """
            (function() {
              try {
                window.__flCfg = $configJson;

                // 1. Upsert FocusLite stylesheet cleanly
                var styleId = 'focuslite-dynamic-style';
                var styleEl = document.getElementById(styleId);
                if (!styleEl) {
                  styleEl = document.createElement('style');
                  styleEl.id = styleId;
                  (document.head || document.documentElement).appendChild(styleEl);
                }
                styleEl.textContent = `$css`;

                function report(type) {
                  try {
                    if (window.FocusLiteBridge && typeof window.FocusLiteBridge.onBlocked === 'function') {
                      window.FocusLiteBridge.onBlocked(type);
                    }
                  } catch (e) {}
                }

                function notifyRouteBlock(msg) {
                  try {
                    if (window.FocusLiteBridge && typeof window.FocusLiteBridge.onRouteBlocked === 'function') {
                      window.FocusLiteBridge.onRouteBlocked(msg);
                    }
                  } catch (e) {}
                }

                function hideNode(el, type) {
                  if (!el || el.getAttribute('data-fl-hidden') === type) return;
                  el.setAttribute('data-fl-hidden', type);
                  el.style.setProperty('display', 'none', 'important');
                  report(type);
                }

                function restoreHidden(type) {
                  document.querySelectorAll('[data-fl-hidden="' + type + '"]').forEach(function(el) {
                    el.removeAttribute('data-fl-hidden');
                    el.style.removeProperty('display');
                  });
                }

                function checkSpaRoute() {
                  var cfg = window.__flCfg;
                  if (!cfg) return;
                  var path = (window.location.pathname || '').toLowerCase();
                  if (cfg.platform === 'instagram') {
                    if (cfg.blockShortForm && (path.startsWith('/reels') || path.startsWith('/reel/'))) {
                      notifyRouteBlock('Reels blocked by FocusLite');
                      window.location.replace(cfg.extra ? '/?variant=following' : '/');
                    } else if (cfg.blockExplore && path.startsWith('/explore')) {
                      notifyRouteBlock('Explore blocked by FocusLite');
                      window.location.replace('/');
                    }
                  } else if (cfg.platform === 'youtube') {
                    if (cfg.blockShortForm && path.startsWith('/shorts')) {
                      var m = window.location.pathname.match(/\/shorts\/([A-Za-z0-9_-]+)/);
                      if (cfg.extra && m && m[1]) {
                        notifyRouteBlock('Opened Short as normal video');
                        window.location.replace('/watch?v=' + m[1]);
                      } else {
                        notifyRouteBlock('Shorts blocked by FocusLite');
                        window.location.replace('/');
                      }
                    }
                  } else if (cfg.platform === 'snapchat') {
                    if (cfg.blockShortForm && path.includes('/spotlight')) {
                      notifyRouteBlock('Spotlight blocked by FocusLite');
                      window.location.replace('/');
                    } else if (cfg.blockExplore && path.includes('/discover')) {
                      notifyRouteBlock('Discover blocked by FocusLite');
                      window.location.replace('/');
                    }
                  } else if (cfg.platform === 'x') {
                    if (cfg.blockExplore && (path.startsWith('/explore') || path.startsWith('/i/trends'))) {
                      notifyRouteBlock('Explore blocked by FocusLite');
                      window.location.replace('/home');
                    }
                  }
                }

                function scanDom() {
                  var cfg = window.__flCfg;
                  if (!cfg) return;
                  if (!cfg.blockAds) restoreHidden('ad');
                  if (!cfg.blockSuggested) restoreHidden('suggested');
                  if (!cfg.blockShortForm) restoreHidden('shortform');

                  if (cfg.platform === 'instagram') {
                    // Hide Reels nav button containers even if nested
                    if (cfg.blockShortForm) {
                      document.querySelectorAll('a[href*="/reels"], svg[aria-label="Reels"]').forEach(function(n) {
                        var target = n.closest('a') || n.parentElement;
                        if (target) hideNode(target, 'shortform');
                      });
                    }
                    // Scan feed articles for Sponsored Ads and Suggested posts
                    document.querySelectorAll('article').forEach(function(art) {
                      if (art.getAttribute('data-fl-hidden')) return;
                      var txt = (art.innerText || '').slice(0, 600);
                      if (cfg.blockAds && (/\bSponsored\b/i.test(txt) || /\bPaid partnership\b/i.test(txt))) {
                        hideNode(art, 'ad');
                        return;
                      }
                      if (cfg.blockSuggested && (/Suggested for you/i.test(txt) || /Suggested posts/i.test(txt) || /Suggested Reels/i.test(txt) || /Because you watched/i.test(txt))) {
                        hideNode(art, 'suggested');
                        return;
                      }
                      if (cfg.blockShortForm && art.querySelector('a[href*="/reel/"]') && /Suggested|Reels/i.test(txt)) {
                        hideNode(art, 'shortform');
                      }
                    });
                  } else if (cfg.platform === 'youtube') {
                    if (cfg.blockShortForm) {
                      // Remove Shorts pivot tab cleanly
                      document.querySelectorAll('ytm-pivot-bar-item-renderer').forEach(function(tab) {
                        var label = (tab.innerText || '').trim().toLowerCase();
                        if (label === 'shorts' || tab.querySelector('.pivot-shorts')) {
                          hideNode(tab, 'shortform');
                        }
                      });
                      // Remove Shorts shelves & cards
                      document.querySelectorAll('ytm-reel-shelf-renderer, ytm-shorts-lockup-view-model, grid-shelf-view-model').forEach(function(shelf) {
                        var t = (shelf.innerText || '').toLowerCase();
                        if (shelf.tagName.toLowerCase().includes('reel') || shelf.tagName.toLowerCase().includes('shorts') || t.includes('shorts')) {
                          hideNode(shelf, 'shortform');
                        }
                      });
                      document.querySelectorAll('a[href*="/shorts/"]').forEach(function(a) {
                        var card = a.closest('ytm-rich-item-renderer, ytm-video-with-context-renderer, ytm-compact-video-renderer');
                        if (card) hideNode(card, 'shortform');
                      });
                    }
                    if (cfg.blockAds) {
                      document.querySelectorAll('ytm-promoted-sparkles-web-renderer, ytm-ad-slot-renderer, ytm-promoted-video-renderer, ytm-companion-ad-renderer').forEach(function(ad) {
                        hideNode(ad, 'ad');
                      });
                    }
                    // Optional Home feed hide banner on root path
                    var homeBannerId = 'focuslite-yt-home-banner';
                    var existingBanner = document.getElementById(homeBannerId);
                    var onYtHome = (window.location.pathname === '/' || window.location.pathname === '');
                    if (cfg.blockExplore && onYtHome) {
                      document.querySelectorAll('ytm-rich-grid-renderer, ytm-browse').forEach(function(g) {
                        if (g.tagName.toLowerCase() === 'ytm-rich-grid-renderer') {
                          g.style.setProperty('display', 'none', 'important');
                        }
                      });
                      if (!existingBanner && document.body) {
                        var b = document.createElement('div');
                        b.id = homeBannerId;
                        b.style.cssText = 'margin:48px 20px;padding:28px 20px;border-radius:20px;background:#F4F4F6;color:#111113;text-align:center;font-family:sans-serif;';
                        b.innerHTML = '<div style="font-weight:700;font-size:16px;margin-bottom:6px;">Home Feed Hidden</div><div style="font-size:13px;color:#6B7280;">Use Search or Subscriptions to watch intentionally.</div>';
                        document.body.appendChild(b);
                      }
                    } else if (existingBanner) {
                      existingBanner.remove();
                      document.querySelectorAll('ytm-rich-grid-renderer').forEach(function(g) {
                        g.style.removeProperty('display');
                      });
                    }
                  } else if (cfg.platform === 'snapchat') {
                    if (cfg.blockShortForm) {
                      document.querySelectorAll('a[href*="spotlight"], button, [role="tab"]').forEach(function(el) {
                        var txt = (el.innerText || el.getAttribute('aria-label') || '').trim().toLowerCase();
                        if (txt === 'spotlight') hideNode(el, 'shortform');
                      });
                    }
                    if (cfg.blockExplore) {
                      document.querySelectorAll('a[href*="discover"], button, [role="tab"]').forEach(function(el) {
                        var txt = (el.innerText || el.getAttribute('aria-label') || '').trim().toLowerCase();
                        if (txt === 'discover') hideNode(el, 'shortform');
                      });
                    }
                  } else if (cfg.platform === 'x') {
                    if (cfg.blockShortForm) {
                      var tabs = Array.from(document.querySelectorAll('[role="tablist"] [role="tab"]'));
                      var forYouTab = tabs.find(function(t) { return /for you/i.test(t.innerText || ''); });
                      var followingTab = tabs.find(function(t) { return /following/i.test(t.innerText || ''); });
                      if (forYouTab) {
                        if (cfg.extra && followingTab && forYouTab.getAttribute('aria-selected') === 'true') {
                          followingTab.click();
                        }
                        hideNode(forYouTab.parentElement || forYouTab, 'shortform');
                      }
                    }
                    if (cfg.blockAds) {
                      document.querySelectorAll('article[data-testid="tweet"]').forEach(function(tw) {
                        if (tw.getAttribute('data-fl-hidden')) return;
                        var spans = tw.querySelectorAll('span');
                        for (var i = 0; i < spans.length; i++) {
                          var s = (spans[i].textContent || '').trim();
                          if (s === 'Ad' || s === 'Promoted') {
                            hideNode(tw.closest('[data-testid="cellInnerDiv"]') || tw, 'ad');
                            break;
                          }
                        }
                      });
                    }
                    if (cfg.blockSuggested) {
                      document.querySelectorAll('[data-testid="cellInnerDiv"]').forEach(function(cell) {
                        if (cell.getAttribute('data-fl-hidden')) return;
                        var t = (cell.innerText || '').slice(0, 200);
                        if (/^Who to follow/i.test(t.trim()) || /Suggested for you/i.test(t)) {
                          hideNode(cell, 'suggested');
                        }
                      });
                    }
                  }
                }

                // Hook SPA navigation once
                if (!window.__flHistoryHooked) {
                  window.__flHistoryHooked = true;
                  var origPush = history.pushState;
                  history.pushState = function() {
                    var res = origPush.apply(this, arguments);
                    setTimeout(function() { checkSpaRoute(); scanDom(); }, 60);
                    return res;
                  };
                  window.addEventListener('popstate', function() {
                    setTimeout(function() { checkSpaRoute(); scanDom(); }, 60);
                  });
                }

                // Install single throttled MutationObserver
                if (!window.__flObserver) {
                  var pending = false;
                  window.__flObserver = new MutationObserver(function() {
                    if (pending) return;
                    pending = true;
                    setTimeout(function() {
                      pending = false;
                      checkSpaRoute();
                      scanDom();
                    }, 180);
                  });
                  if (document.documentElement) {
                    window.__flObserver.observe(document.documentElement, { childList: true, subtree: true });
                  }
                }

                checkSpaRoute();
                scanDom();
              } catch (err) {}
            })();
        """.trimIndent()
    }

    private fun buildCss(platform: SocialPlatform, rule: PlatformRuleEntity): String {
        val rules = mutableListOf<String>()
        when (platform) {
            SocialPlatform.INSTAGRAM -> {
                if (rule.blockShortForm) {
                    rules += """
                        a[href="/reels/"],
                        a[href^="/reels"],
                        a[href*="/reels/"],
                        div:has(> a[href="/reels/"]) {
                            display: none !important;
                        }
                    """.trimIndent()
                }
                if (rule.blockExploreOrSearch) {
                    rules += """
                        a[href="/explore/"],
                        a[href^="/explore"] {
                            display: none !important;
                        }
                    """.trimIndent()
                }
                if (rule.blockSecondary) {
                    rules += """
                        div[role="menu"],
                        div[aria-label="Stories"] {
                            display: none !important;
                        }
                    """.trimIndent()
                }
            }

            SocialPlatform.YOUTUBE -> {
                if (rule.blockShortForm) {
                    rules += """
                        ytm-reel-shelf-renderer,
                        ytm-shorts-lockup-view-model,
                        ytm-pivot-bar-item-renderer:has(.pivot-shorts),
                        ytm-rich-section-renderer:has(ytm-reel-shelf-renderer),
                        a[href^="/shorts/"] {
                            display: none !important;
                        }
                    """.trimIndent()
                }
                if (rule.blockAds) {
                    rules += """
                        ytm-promoted-sparkles-web-renderer,
                        ytm-ad-slot-renderer,
                        ytm-promoted-video-renderer,
                        ytm-companion-ad-renderer,
                        .ytp-ad-overlay-container {
                            display: none !important;
                        }
                    """.trimIndent()
                }
                if (rule.blockSecondary) {
                    rules += """
                        ytm-comments-entry-point-header-renderer,
                        ytm-item-section-renderer[section-identifier="comment-item-section"] {
                            display: none !important;
                        }
                    """.trimIndent()
                }
            }

            SocialPlatform.SNAPCHAT -> {
                if (rule.blockShortForm) {
                    rules += """
                        a[href*="spotlight"],
                        [aria-label*="Spotlight" i] {
                            display: none !important;
                        }
                    """.trimIndent()
                }
                if (rule.blockExploreOrSearch) {
                    rules += """
                        a[href*="discover"],
                        [aria-label*="Discover" i] {
                            display: none !important;
                        }
                    """.trimIndent()
                }
                if (rule.extraSettingEnabled) {
                    rules += """
                        body {
                            overflow-x: hidden !important;
                        }
                    """.trimIndent()
                }
            }

            SocialPlatform.X -> {
                if (rule.blockExploreOrSearch) {
                    rules += """
                        a[href="/explore"],
                        [data-testid="AppTabBar_Explore_Link"],
                        [aria-label="Timeline: Explore"] {
                            display: none !important;
                        }
                    """.trimIndent()
                }
                if (rule.blockAds) {
                    rules += """
                        [data-testid="placementTracking"] {
                            display: none !important;
                        }
                    """.trimIndent()
                }
            }
        }
        return rules.joinToString("\n")
    }
}
