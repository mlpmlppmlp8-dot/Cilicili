package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.VideoItem

@Entity(tableName = "favorite_videos")
data class FavoriteVideoEntity(
    @PrimaryKey val bvid: String,
    val aid: Long = 0L,
    val cid: Long = 0L,
    val title: String,
    val coverUrl: String,
    val authorName: String,
    val authorAvatar: String = "",
    val durationSeconds: Long = 0L,
    val viewCount: Long = 0L,
    val danmakuCount: Long = 0L,
    val savedAt: Long = System.currentTimeMillis()
) {
    fun toVideoItem(): VideoItem = VideoItem(
        bvid = bvid,
        aid = aid,
        cid = cid,
        title = title,
        coverUrl = coverUrl,
        authorName = authorName,
        authorAvatar = authorAvatar,
        durationSeconds = durationSeconds,
        viewCount = viewCount,
        danmakuCount = danmakuCount
    )
}

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val bvid: String,
    val aid: Long = 0L,
    val cid: Long = 0L,
    val title: String,
    val coverUrl: String,
    val authorName: String,
    val authorAvatar: String = "",
    val durationSeconds: Long = 0L,
    val lastPositionMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val viewCount: Long = 0L,
    val watchedAt: Long = System.currentTimeMillis()
) {
    fun progressFraction(): Float {
        val total = if (totalDurationMs > 0L) totalDurationMs else durationSeconds * 1000L
        if (total <= 0L) return 0f
        return (lastPositionMs.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    fun toVideoItem(): VideoItem = VideoItem(
        bvid = bvid,
        aid = aid,
        cid = cid,
        title = title,
        coverUrl = coverUrl,
        authorName = authorName,
        authorAvatar = authorAvatar,
        durationSeconds = durationSeconds,
        viewCount = viewCount
    )
}

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long = System.currentTimeMillis()
)
