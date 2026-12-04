package com.example.domain.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class VideoItem(
    val bvid: String,
    val aid: Long = 0L,
    val cid: Long = 0L,
    val title: String,
    val coverUrl: String,
    val authorName: String,
    val authorAvatar: String = "",
    val authorMid: Long = 0L,
    val durationSeconds: Long = 0L,
    val viewCount: Long = 0L,
    val danmakuCount: Long = 0L,
    val likeCount: Long = 0L,
    val pubDateSeconds: Long = 0L,
    val categoryName: String = "",
    val rcmdReason: String = ""
)

data class VideoPage(
    val cid: Long,
    val pageNumber: Int,
    val partTitle: String,
    val durationSeconds: Long
)

data class VideoDetail(
    val video: VideoItem,
    val description: String,
    val coinCount: Long,
    val favoriteCount: Long,
    val shareCount: Long,
    val pages: List<VideoPage>
)

data class VideoQualityOption(
    val qn: Int,
    val label: String,
    val videoUrl: String,
    val audioUrl: String? = null,
    val isDash: Boolean = false,
    val bandwidth: Long = 0L
)

data class PlayUrlResult(
    val selectedQn: Int,
    val availableQualities: List<VideoQualityOption>,
    val acceptQualities: List<Pair<Int, String>>
)

data class HotSearchItem(
    val keyword: String,
    val showName: String,
    val isHot: Boolean = false
)

enum class BiliCategory(val id: Int, val label: String, val isPopular: Boolean = false) {
    POPULAR(-1, "热门", isPopular = true),
    ALL_RANK(0, "全站排行"),
    ANIME(1, "动画"),
    MUSIC(3, "音乐"),
    GAME(4, "游戏"),
    KNOWLEDGE(36, "知识"),
    TECH(188, "科技"),
    LIFE(160, "生活"),
    KICHIKU(119, "鬼畜"),
    CINEPHILE(181, "影视")
}

enum class SearchSortOrder(val apiValue: String, val label: String) {
    TOTAL_RANK("totalrank", "综合排序"),
    CLICK("click", "最多播放"),
    PUBDATE("pubdate", "最新发布"),
    DM("dm", "最多弹幕")
}

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    LIGHT("light", "日间模式"),
    DARK("dark", "夜间护眼");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AspectRatioMode(val key: String, val label: String, val shortLabel: String) {
    FIT("fit", "自适应", "自适应"),
    FILL("fill", "铺满裁切", "铺满"),
    STRETCH("stretch", "拉伸填充", "拉伸"),
    RATIO_16_9("16:9", "16:9 宽屏", "16:9"),
    RATIO_4_3("4:3", "4:3 经典", "4:3");

    companion object {
        fun fromKey(key: String?): AspectRatioMode = entries.firstOrNull { it.key == key } ?: FIT
    }
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultPlaybackSpeed: Float = 1.0f,
    val defaultAspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val preferredQualityQn: Int = 64,
    val autoResumePlayback: Boolean = true
)

object BiliFormatters {
    val supportedSpeeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)

    val qualityLabels = mapOf(
        120 to "4K 超清",
        116 to "1080P 60帧",
        112 to "1080P+",
        80 to "1080P 高清",
        64 to "720P 高清",
        32 to "480P 清晰",
        16 to "360P 流畅"
    )

    val preferredQualityOptions = listOf(
        80 to "1080P 高清",
        64 to "720P 高清",
        32 to "480P 清晰",
        16 to "360P 流畅"
    )

    fun qualityLabel(qn: Int): String = qualityLabels[qn] ?: "${qn}P"

    fun formatCount(count: Long): String {
        return when {
            count >= 100_000_000L -> String.format(Locale.CHINA, "%.1f亿", count / 100_000_000.0)
            count >= 10_000L -> String.format(Locale.CHINA, "%.1f万", count / 10_000.0)
            else -> count.toString()
        }
    }

    fun formatDuration(seconds: Long): String {
        val safeSec = seconds.coerceAtLeast(0L)
        val hours = safeSec / 3600
        val minutes = (safeSec % 3600) / 60
        val secs = safeSec % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, secs)
        }
    }

    fun formatDurationMs(ms: Long): String = formatDuration(ms / 1000L)

    fun parseDurationString(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val parts = raw.trim().split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            1 -> parts[0]
            else -> 0L
        }
    }

    fun formatPubDate(epochSeconds: Long): String {
        if (epochSeconds <= 0L) return ""
        val nowSec = System.currentTimeMillis() / 1000L
        val diff = nowSec - epochSeconds
        return when {
            diff < 60 -> "刚刚"
            diff < 3600 -> "${diff / 60}分钟前"
            diff < 86400 -> "${diff / 3600}小时前"
            diff < 86400 * 7 -> "${diff / 86400}天前"
            else -> SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(epochSeconds * 1000L))
        }
    }

    fun formatSpeed(speed: Float): String {
        return if (speed == speed.toInt().toFloat()) {
            "${speed.toInt()}.0x"
        } else {
            "${speed}x"
        }
    }

    fun stripHtmlTags(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        return raw
            .replace(Regex("<[^>]*>"), "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .trim()
    }

    fun normalizeUrl(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("http://") -> trimmed.replaceFirst("http://", "https://")
            else -> trimmed
        }
    }
}
