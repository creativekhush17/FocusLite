package com.example.model

enum class SocialPlatform(
    val id: String,
    val displayName: String,
    val baseUrl: String,
    val hostPatterns: List<String>,
    val shortFormName: String,
    val blockShortFormLabel: String,
    val blockExploreLabel: String,
    val blockExploreHelp: String,
    val extraSettingLabel: String,
    val extraSettingHelp: String,
    val secondaryBlockLabel: String,
    val secondaryBlockHelp: String,
    val requiresDesktopUserAgent: Boolean = false
) {
    INSTAGRAM(
        id = "instagram",
        displayName = "Instagram",
        baseUrl = "https://www.instagram.com/",
        hostPatterns = listOf("instagram.com", "instagr.am"),
        shortFormName = "Reels",
        blockShortFormLabel = "Block Reels",
        blockExploreLabel = "Block Post Search",
        blockExploreHelp = "Hides the Explore grid so search stays intentional.",
        extraSettingLabel = "Favorites / Following Feed",
        extraSettingHelp = "Opens directly to accounts you follow instead of algorithmic discovery.",
        secondaryBlockLabel = "Block Reels in DMs",
        secondaryBlockHelp = "Hides and blocks friend-sent Reels inside Direct Messages so you never get pulled into scrolling."
    ),
    YOUTUBE(
        id = "youtube",
        displayName = "YouTube",
        baseUrl = "https://m.youtube.com/",
        hostPatterns = listOf("youtube.com", "youtu.be"),
        shortFormName = "Shorts",
        blockShortFormLabel = "Block Shorts",
        blockExploreLabel = "Block Home Feed",
        blockExploreHelp = "Hides homepage recommendations so you only use Search & Subscriptions.",
        extraSettingLabel = "Open Shorts as Normal Video",
        extraSettingHelp = "Converts shared /shorts/ links into the standard video player without swipe.",
        secondaryBlockLabel = "Block Comments",
        secondaryBlockHelp = "Hides comment sections beneath videos to stay focused."
    ),
    SNAPCHAT(
        id = "snapchat",
        displayName = "Snapchat",
        baseUrl = "https://web.snapchat.com/",
        hostPatterns = listOf("snapchat.com"),
        shortFormName = "Spotlight",
        blockShortFormLabel = "Block Spotlight",
        blockExploreLabel = "Block Discover",
        blockExploreHelp = "Removes public Discover stories and publisher feeds.",
        extraSettingLabel = "Chat Focus Layout",
        extraSettingHelp = "Optimizes Snapchat Web layout for mobile chat and friends' stories.",
        secondaryBlockLabel = "Block Public Stories",
        secondaryBlockHelp = "Hides public creator stories while keeping close friends visible.",
        requiresDesktopUserAgent = true
    ),
    X(
        id = "x",
        displayName = "X",
        baseUrl = "https://x.com/home",
        hostPatterns = listOf("x.com", "twitter.com"),
        shortFormName = "For You",
        blockShortFormLabel = "Block For You Feed",
        blockExploreLabel = "Block Explore & Trends",
        blockExploreHelp = "Hides the Explore tab and trending topics sidebar.",
        extraSettingLabel = "Auto-Switch to Following",
        extraSettingHelp = "Automatically keeps your timeline locked to chronological Following posts.",
        secondaryBlockLabel = "Block Video Swipe",
        secondaryBlockHelp = "Blocks immersive full-screen short video swiping."
    );

    companion object {
        fun fromId(id: String): SocialPlatform? = entries.firstOrNull { it.id == id }

        fun detectFromUrl(rawUrl: String): SocialPlatform? {
            val normalized = rawUrl.trim().lowercase()
            return entries.firstOrNull { platform ->
                platform.hostPatterns.any { host -> normalized.contains(host) }
            }
        }

        fun extractUrlFromSharedText(text: String): String? {
            val regex = Regex("""https?://[^\s]+""", RegexOption.IGNORE_CASE)
            return regex.find(text)?.value?.trimEnd('.', ',', ')', ']')
        }
    }
}
