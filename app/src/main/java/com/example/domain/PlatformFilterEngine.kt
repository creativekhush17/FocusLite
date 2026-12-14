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
                if (rule.blockShortForm && (
                        url.contains("/reels") ||
                            url.contains("/reel/") ||
                            url.contains("/clips/") ||
                            url.contains("/tv/")
                        )
                ) {
                    UrlDecision.BlockAndGoHome(
                        homeUrl = startUrlFor(platform, rule),
                        toastMessage = "Reels blocked by FocusLite",
                        blockType = "shortform"
                    )
                } else if (rule.blockExploreOrSearch && url.contains("/explore/tags/")) {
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
     * Generates an idempotent CSS + MutationObserver + capture-phase click & scroll blocker script.
     * Re-running this script after toggling rules in the live Bottom Sheet updates both static CSS
     * and dynamic DOM filtering immediately without reload.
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

                function isInstagramReelElement(el) {
                  if (!el) return false;
                  var a = el.closest ? el.closest('a') : null;
                  var href = (a && a.getAttribute('href')) || (el.getAttribute && el.getAttribute('href')) || '';
                  if (/\/reels?(\/|$|\?)/i.test(href) || /\/clips\//i.test(href)) return true;
                  var container = a || el;
                  if (container.querySelector) {
                    var reelSvg = container.querySelector('svg[aria-label="Clip"], svg[aria-label="Reel"], svg[aria-label="Reels"], svg[aria-label="Video"]');
                    if (reelSvg) return true;
                    if (container.querySelector('a[href*="/reel/"], a[href*="/reels"]')) return true;
                  }
                  return false;
                }

                function isInstagramFollowButtonPresent(article) {
                  if (!article || !article.querySelectorAll) return false;
                  var btns = article.querySelectorAll('header button, header [role="button"], button, [role="button"]');
                  var maxCheck = Math.min(btns.length, 10);
                  for (var i = 0; i < maxCheck; i++) {
                    var txt = (btns[i].textContent || '').trim();
                    if (txt === 'Follow') {
                      return true;
                    }
                  }
                  return false;
                }

                function isInstagramReelPostPage() {
                  var path = (window.location.pathname || '').toLowerCase();
                  if (path.startsWith('/reels') || path.startsWith('/reel/') || path.startsWith('/clips/')) {
                    return true;
                  }
                  // Instagram often opens Reels clicked from Search/Explore/DM under /p/<id>/ or /explore/
                  if (path.startsWith('/p/') || path.startsWith('/explore/')) {
                    var hasVideo = !!document.querySelector('article video, main video');
                    if (hasVideo) {
                      var bodyText = (document.body && document.body.innerText || '').slice(0, 1500);
                      if (/Original audio/i.test(bodyText) ||
                          !!document.querySelector('a[href*="/reels/audio/"], a[href*="/audio/"], svg[aria-label="Clip"], svg[aria-label="Reels"]')) {
                        return true;
                      }
                    }
                  }
                  return false;
                }

                function checkSpaRoute() {
                  var cfg = window.__flCfg;
                  if (!cfg) return;
                  var path = (window.location.pathname || '').toLowerCase();
                  if (cfg.platform === 'instagram') {
                    if (cfg.blockShortForm && (
                      path.startsWith('/reels') ||
                      path.startsWith('/reel/') ||
                      path.startsWith('/clips/') ||
                      path.startsWith('/tv/')
                    )) {
                      notifyRouteBlock('Reels blocked by FocusLite');
                      if (window.history.length > 1 && document.referrer && !/\/reels?\//i.test(document.referrer)) {
                        window.history.back();
                      } else {
                        window.location.replace(cfg.extra ? '/?variant=following' : '/');
                      }
                      return;
                    }
                    // If a Reel opened masquerading as /p/<id>/ (from Search or DM), block it immediately
                    if (cfg.blockShortForm && path.startsWith('/p/') && isInstagramReelPostPage()) {
                      notifyRouteBlock('Reel post blocked by FocusLite');
                      window.history.back();
                      setTimeout(function() {
                        if ((window.location.pathname || '').toLowerCase().startsWith('/p/')) {
                          window.location.replace(cfg.extra ? '/?variant=following' : '/');
                        }
                      }, 220);
                      return;
                    }
                    // Lock Home to Following feed if Favorites/Following is ON
                    if (cfg.extra && (path === '/' || path === '') && !(window.location.search || '').includes('variant=')) {
                      window.location.replace('/?variant=following');
                      return;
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

                function scanInstagram(cfg) {
                  var path = (window.location.pathname || '').toLowerCase();
                  var isDirect = path.startsWith('/direct');
                  var isExplore = path.startsWith('/explore');
                  var isPostPage = path.startsWith('/p/');

                  // 1. Always remove Reels nav links & icons
                  if (cfg.blockShortForm) {
                    document.querySelectorAll('a[href*="/reels"], a[href*="/reel/"], svg[aria-label="Reels"], svg[aria-label="Clip"]').forEach(function(n) {
                      if (isDirect) return; // Handled cleanly in DM section below
                      var navLink = n.closest('a[href*="/reels"], a[href*="/reel/"]');
                      if (navLink) {
                        hideNode(navLink, 'shortform');
                      } else if (isExplore) {
                        var tile = n.closest('a, [role="link"], [role="button"]');
                        if (tile) hideNode(tile, 'shortform');
                      }
                    });
                  }

                  // 2. Search / Explore tab hardening:
                  // - If blockExplore is ON: hide the entire Explore grid while keeping Search input usable
                  // - If blockShortForm is ON: hide EVERY Reel/Video/Clip tile in Search/Explore
                  if (isExplore) {
                    var exploreLinks = document.querySelectorAll('main a[href*="/p/"], main a[href*="/reel/"], main a[href*="/reels/"]');
                    exploreLinks.forEach(function(link) {
                      if (cfg.blockExplore) {
                        hideNode(link.parentElement || link, 'shortform');
                      } else if (cfg.blockShortForm && isInstagramReelElement(link)) {
                        hideNode(link.parentElement || link, 'shortform');
                      }
                    });

                    // Also catch Explore post-feed scroll ("Posts" view opened inside /explore/)
                    var exploreArticles = document.querySelectorAll('article');
                    exploreArticles.forEach(function(art, idx) {
                      if (cfg.blockShortForm && (art.querySelector('video') || isInstagramReelElement(art))) {
                        hideNode(art, 'shortform');
                        return;
                      }
                      if (cfg.blockSuggested && idx > 0) {
                        hideNode(art, 'suggested');
                      }
                    });
                  }

                  // 3. Single Post viewer (/p/<id>/): stop Instagram's "Posts" vertical infinite scroll!
                  if (isPostPage) {
                    var postArticles = document.querySelectorAll('article');
                    postArticles.forEach(function(art, idx) {
                      if (cfg.blockShortForm && (art.querySelector('video') && /Original audio|Audio|Reels/i.test(art.innerText || ''))) {
                        hideNode(art, 'shortform');
                        return;
                      }
                      // Hide all additional suggested posts stacked below the opened post
                      if ((cfg.blockSuggested || cfg.blockShortForm) && idx > 0) {
                        hideNode(art, 'suggested');
                      }
                    });
                    // Hide "More posts from ..." or "Suggested posts" sections below the opened post
                    if (cfg.blockSuggested) {
                      document.querySelectorAll('main section, main > div > div').forEach(function(sec) {
                        var txt = (sec.innerText || '').trim().slice(0, 120);
                        if (/^More posts from/i.test(txt) || /^Suggested/i.test(txt)) {
                          hideNode(sec, 'suggested');
                        }
                      });
                    }
                  }

                  // 4. Direct Messages (/direct/t/...): block friend-sent Reels & DM Reel modal players!
                  if (isDirect && (cfg.blockSecondary || cfg.blockShortForm)) {
                    // Close/hide any full-screen Reel modal opened over DM
                    document.querySelectorAll('div[role="dialog"]').forEach(function(dlg) {
                      var hasVid = !!dlg.querySelector('video');
                      var dlgText = (dlg.innerText || '').slice(0, 400);
                      if (hasVid && (cfg.blockSecondary || /Reels|Original audio|Follow/i.test(dlgText))) {
                        // Try clicking Close button first so Instagram state stays clean
                        var closeBtn = dlg.querySelector('svg[aria-label="Close"], button[aria-label="Close"]');
                        if (closeBtn) {
                          (closeBtn.closest('button, [role="button"]') || closeBtn).click();
                        }
                        hideNode(dlg, 'shortform');
                        notifyRouteBlock('DM Reel blocked by FocusLite');
                      }
                    });

                    // Replace/cover shared Reel preview cards inside chat bubbles when Block Reels in DMs is ON
                    if (cfg.blockSecondary) {
                      var dmCandidates = document.querySelectorAll(
                        'a[href*="/reel/"], a[href*="/reels/"], div[role="button"] svg[aria-label="Clip"], div[role="button"] svg[aria-label="Reels"], div[role="button"] video'
                      );
                      dmCandidates.forEach(function(node) {
                        var card = node.closest('a[href*="/reel/"], a[href*="/reels/"], div[role="button"]') || node.parentElement;
                        if (!card || card.getAttribute('data-fl-dm-masked') === '1') return;
                        card.setAttribute('data-fl-dm-masked', '1');
                        card.style.setProperty('position', 'relative', 'important');
                        card.style.setProperty('pointer-events', 'none', 'important');
                        card.style.setProperty('overflow', 'hidden', 'important');
                        // Hide inner video/media cleanly and show FocusLite shield label
                        card.innerHTML = '<div style="padding:14px 16px;border-radius:16px;background:#F3F4F6;color:#111113;font-family:sans-serif;font-size:13px;font-weight:600;border:1px solid #E5E7EB;text-align:center;">Reel hidden by FocusLite</div>';
                        report('shortform');
                      });
                    }
                  }

                  // 5. Home Feed: Aggressive Suggested Posts, "You're all caught up" cutoff & Sponsored Ads
                  if (!isDirect && !isExplore && !isPostPage) {
                    var reachedSuggestedCutoff = false;

                    // Detect "Suggested Posts" / "You're all caught up" divider and hide everything after it
                    if (cfg.blockSuggested) {
                      var headings = document.querySelectorAll('main span, main div, main h2, main h3');
                      for (var h = 0; h < headings.length; h++) {
                        var el = headings[h];
                        if (el.children && el.children.length > 2) continue;
                        var label = (el.textContent || '').trim();
                        if (label === 'Suggested Posts' || label === 'Suggested posts' || label === 'Suggested for you' || label === "You're all caught up") {
                          var block = el.closest('article') || el.parentElement;
                          if (label !== "You're all caught up" && block) {
                            hideNode(block, 'suggested');
                          }
                          // Hide every subsequent sibling in the feed container
                          var feedRow = block;
                          while (feedRow && feedRow.parentElement && feedRow.parentElement.tagName !== 'MAIN' && feedRow.parentElement.children.length < 4) {
                            feedRow = feedRow.parentElement;
                          }
                          if (feedRow && feedRow.nextElementSibling) {
                            var sib = feedRow.nextElementSibling;
                            while (sib) {
                              hideNode(sib, 'suggested');
                              sib = sib.nextElementSibling;
                            }
                            reachedSuggestedCutoff = true;
                          }
                        }
                      }
                    }

                    // Scan every <article> for Ads, Suggested labels, Follow button, and embedded Reels
                    document.querySelectorAll('article').forEach(function(art) {
                      if (art.getAttribute('data-fl-hidden')) return;
                      var txt = (art.innerText || '').slice(0, 800);

                      if (cfg.blockAds && (/\bSponsored\b/i.test(txt) || /\bPaid partnership\b/i.test(txt))) {
                        hideNode(art, 'ad');
                        return;
                      }

                      if (cfg.blockSuggested && (
                        reachedSuggestedCutoff ||
                        /Suggested for you/i.test(txt) ||
                        /Suggested posts?/i.test(txt) ||
                        /Suggested Reels/i.test(txt) ||
                        /Because you watched/i.test(txt) ||
                        /Because you liked/i.test(txt) ||
                        /Recommended for you/i.test(txt) ||
                        /Suggested account/i.test(txt) ||
                        isInstagramFollowButtonPresent(art)
                      )) {
                        hideNode(art, 'suggested');
                        return;
                      }

                      if (cfg.blockShortForm && (
                        art.querySelector('a[href*="/reel/"], a[href*="/reels/"], svg[aria-label="Clip"], svg[aria-label="Reels"]') ||
                        (/Original audio/i.test(txt) && !!art.querySelector('video') && isInstagramFollowButtonPresent(art))
                      )) {
                        hideNode(art, 'shortform');
                      }
                    });
                  }
                }

                function scanDom() {
                  var cfg = window.__flCfg;
                  if (!cfg) return;
                  if (!cfg.blockAds) restoreHidden('ad');
                  if (!cfg.blockSuggested) restoreHidden('suggested');
                  if (!cfg.blockShortForm) restoreHidden('shortform');

                  if (cfg.platform === 'instagram') {
                    scanInstagram(cfg);
                  } else if (cfg.platform === 'youtube') {
                    if (cfg.blockShortForm) {
                      document.querySelectorAll('ytm-pivot-bar-item-renderer').forEach(function(tab) {
                        var label = (tab.innerText || '').trim().toLowerCase();
                        if (label === 'shorts' || tab.querySelector('.pivot-shorts')) {
                          hideNode(tab, 'shortform');
                        }
                      });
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
                    var homeBannerId = 'focuslite-yt-home-banner';
                    var existingBanner = document.getElementById(homeBannerId);
                    var onYtHome = (window.location.pathname === '/' || window.location.pathname === '');
                    if (cfg.blockExplore && onYtHome) {
                      document.querySelectorAll('ytm-rich-grid-renderer').forEach(function(g) {
                        g.style.setProperty('display', 'none', 'important');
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

                // Capture-phase click interceptor: catches Reel taps in Explore, Feed & DMs BEFORE React handles them!
                if (!window.__flClickHooked) {
                  window.__flClickHooked = true;
                  document.addEventListener('click', function(e) {
                    var cfg = window.__flCfg;
                    if (!cfg || cfg.platform !== 'instagram') return;
                    var target = e.target;
                    var path = (window.location.pathname || '').toLowerCase();

                    // Block tapping any Reel link or Reel/Clip icon tile anywhere
                    if (cfg.blockShortForm && isInstagramReelElement(target)) {
                      if (path.startsWith('/direct') && !cfg.blockSecondary) return;
                      e.preventDefault();
                      e.stopPropagation();
                      e.stopImmediatePropagation();
                      notifyRouteBlock('Reels blocked by FocusLite');
                      return false;
                    }

                    // In Explore/Search, block tapping any Explore post tile if blockExplore is ON
                    if (cfg.blockExplore && path.startsWith('/explore')) {
                      var postLink = target && target.closest ? target.closest('a[href*="/p/"], a[href*="/reel/"]') : null;
                      if (postLink) {
                        e.preventDefault();
                        e.stopPropagation();
                        e.stopImmediatePropagation();
                        notifyRouteBlock('Explore posts blocked by FocusLite');
                        return false;
                      }
                    }
                  }, true);
                }

                // Hook SPA navigation (pushState + replaceState + popstate) once
                if (!window.__flHistoryHooked) {
                  window.__flHistoryHooked = true;
                  var origPush = history.pushState;
                  var origReplace = history.replaceState;
                  history.pushState = function() {
                    var res = origPush.apply(this, arguments);
                    setTimeout(function() { checkSpaRoute(); scanDom(); }, 50);
                    return res;
                  };
                  history.replaceState = function() {
                    var res = origReplace.apply(this, arguments);
                    setTimeout(function() { checkSpaRoute(); scanDom(); }, 50);
                    return res;
                  };
                  window.addEventListener('popstate', function() {
                    setTimeout(function() { checkSpaRoute(); scanDom(); }, 50);
                  });
                }

                // Lightweight 400ms watchdog catches React cached pushState transitions & infinite scroll
                if (!window.__flWatchdog) {
                  window.__flLastHref = window.location.href;
                  window.__flWatchdog = setInterval(function() {
                    if (window.location.href !== window.__flLastHref) {
                      window.__flLastHref = window.location.href;
                      checkSpaRoute();
                    }
                    scanDom();
                  }, 400);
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
                    }, 150);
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
                        div:has(> a[href="/reels/"]),
                        a:has(svg[aria-label="Clip"]),
                        a:has(svg[aria-label="Reels"]) {
                            display: none !important;
                        }
                    """.trimIndent()
                }
                if (rule.blockExploreOrSearch) {
                    rules += """
                        main a[href*="/p/"]:has(img),
                        main a[href*="/reel/"] {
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
