package com.kayumars.launcher.pkg

/**
 * Kotlin fallback for the Rust App Library classifier (`core/src/classify.rs`).
 *
 * The keyword tables moved to Rust in d1899f8. When the native core cannot be
 * loaded (or returns nothing), [AppMetadataHelper.classifyApps] uses this
 * compact mirror so the library is still bucketed instead of collapsing into
 * OTHER. Keep the rule order in sync with the Rust implementation:
 * games -> social -> productivity -> creativity -> utilities -> other.
 */
object AppClassifier {

    // android.content.pm.ApplicationInfo.category values (API 26+).
    private const val CAT_GAME = 0
    private const val CAT_AUDIO = 1
    private const val CAT_VIDEO = 2
    private const val CAT_IMAGE = 3
    private const val CAT_SOCIAL = 4
    private const val CAT_NEWS = 5
    private const val CAT_MAPS = 6
    private const val CAT_PRODUCTIVITY = 7
    private const val CAT_ACCESSIBILITY = 8

    private val GAME_KEYWORDS = arrayOf(
        "game", "sudoku", "puzzle", "arcade", "chess", "clash", "minecraft", "roblox",
        "pubg", "amongus", ".game"
    )
    private val SOCIAL_KEYWORDS = arrayOf(
        "telegram", "whatsapp", "instagram", "discord", "twitter", "x.com", "messag",
        "dialer", "phone", "eitaa", "bale", "rubika", "signal", "contact", "slack",
        "meet", "snapchat", "facebook", "tiktok", "linkedin", "reddit", "mastodon",
        "threads", "wechat", "line", "viber", "skype", "zoom", "teams"
    )
    private val PRODUCTIVITY_KEYWORDS = arrayOf(
        "mail", "gmail", "docs", "sheets", "slides", "drive", "calendar", "notion",
        "obsidian", "keep", "notes", "note", "bank", "wallet", "stripe", "pdf", "office",
        "word", "excel", "powerpoint", "github", "gitlab", "termux", "todo", "tasks",
        "invoice", "account", "budget", "finance", "paypal", "binance", "trading",
        "scanner", "scan", "translate", "dictionary", "chatgpt", "openai", "claude",
        "copilot", "perplexity", "gemini", "androidide", "acode", "terminal", "shell", "ssh"
    )
    private val CREATIVITY_KEYWORDS = arrayOf(
        "camera", "photo", "gallery", "music", "spotify", "podcast", "youtube", "vlc",
        "video", "movie", "player", "studio", "paint", "draw", "sketch", "edit", "design",
        "canva", "figma", "netflix", "telewebion", "filimo", "shazam", "recorder",
        "instrument", "piano", "guitar", "image", "collage", "wallpaper"
    )
    private val UTILITIES_KEYWORDS = arrayOf(
        "setting", "files", "file manager", "vpn", "chrome", "firefox", "edge", "browser",
        "internet", "maps", "navigation", "waze", "weather", "compass", "qr", "bitwarden",
        "calc", "clock", "alarm", "timer", "flashlight", "wifi", "bluetooth", "network",
        "speedtest", "phone manager", "cleaner", "store", "play store", "market",
        "keyboard", "launcher", "accessibility", "sim", "battery", "downloader",
        "archive", "level", "ruler", "magnifier", "radio", "fm"
    )

    /** Returns a `LibraryCategory.key` ("PRODUCTIVITY", "SOCIAL", ..., "OTHER"). */
    @JvmStatic
    fun classify(pkg: String, label: String, systemCategory: Int = -1): String {
        val low = "$pkg $label".lowercase()
        return when {
            systemCategory == CAT_GAME -> "GAMES"
            matches(low, GAME_KEYWORDS) -> "GAMES"
            matches(low, SOCIAL_KEYWORDS) ||
                systemCategory == CAT_SOCIAL || systemCategory == CAT_NEWS -> "SOCIAL"
            matches(low, PRODUCTIVITY_KEYWORDS) || systemCategory == CAT_PRODUCTIVITY -> "PRODUCTIVITY"
            matches(low, CREATIVITY_KEYWORDS) ||
                systemCategory == CAT_AUDIO || systemCategory == CAT_VIDEO ||
                systemCategory == CAT_IMAGE -> "CREATIVITY"
            matches(low, UTILITIES_KEYWORDS) ||
                systemCategory == CAT_MAPS || systemCategory == CAT_ACCESSIBILITY -> "UTILITIES"
            else -> "OTHER"
        }
    }

    private fun matches(haystack: String, needles: Array<String>): Boolean =
        needles.any { haystack.contains(it) }
}
