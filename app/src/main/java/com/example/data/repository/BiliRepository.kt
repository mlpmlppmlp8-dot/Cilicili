package com.example.data.repository

import com.example.data.local.FavoriteDao
import com.example.data.local.FavoriteVideoEntity
import com.example.data.local.SearchHistoryDao
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.WatchHistoryDao
import com.example.data.local.WatchHistoryEntity
import com.example.data.remote.BiliApiService
import com.example.data.remote.BiliVideoDto
import com.example.data.remote.PlayUrlDataDto
import com.example.data.remote.SearchVideoDto
import com.example.data.remote.WbiSigner
import com.example.domain.model.BiliCategory
import com.example.domain.model.BiliFormatters
import com.example.domain.model.HotSearchItem
import com.example.domain.model.PlayUrlResult
import com.example.domain.model.SearchSortOrder
import com.example.domain.model.VideoDetail
import com.example.domain.model.VideoItem
import com.example.domain.model.VideoPage
import com.example.domain.model.VideoQualityOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class BiliRepository(
    private val api: BiliApiService,
    private val wbiSigner: WbiSigner,
    private val favoriteDao: FavoriteDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val searchHistoryDao: SearchHistoryDao
) {

    // ---- Remote Feed & Discovery ----

    suspend fun getCategoryVideos(category: BiliCategory, page: Int = 1): Result<Pair<List<VideoItem>, Boolean>> =
        withContext(Dispatchers.IO) {
            runCatching {
                wbiSigner.ensureBuvidCookie()
                if (category.isPopular) {
                    val response = api.getPopularVideos(page = page, pageSize = 20)
                    if (response.code != 0) {
                        error(response.message ?: "获取热门视频失败 (${response.code})")
                    }
                    val videos = response.data?.list.orEmpty().mapNotNull { it.toVideoItem() }
                    val hasMore = response.data?.noMore == false && videos.isNotEmpty()
                    videos to hasMore
                } else {
                    val response = api.getRankingVideos(rid = category.id, type = "all")
                    if (response.code != 0) {
                        error(response.message ?: "获取分区排行失败 (${response.code})")
                    }
                    val videos = response.data?.list.orEmpty().mapNotNull { it.toVideoItem() }
                    videos to false
                }
            }
        }

    suspend fun getHotSearch(): Result<List<HotSearchItem>> = withContext(Dispatchers.IO) {
        runCatching {
            wbiSigner.ensureBuvidCookie()
            val response = api.getHotSearch(limit = 10)
            if (response.code != 0) {
                error(response.message ?: "获取热搜失败")
            }
            response.data?.trending?.list.orEmpty().mapNotNull { item ->
                val keyword = item.keyword?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                HotSearchItem(
                    keyword = keyword,
                    showName = item.showName?.takeIf { it.isNotBlank() } ?: keyword,
                    isHot = !item.icon.isNullOrBlank()
                )
            }
        }
    }

    suspend fun searchVideos(
        keyword: String,
        page: Int = 1,
        sortOrder: SearchSortOrder = SearchSortOrder.TOTAL_RANK
    ): Result<Pair<List<VideoItem>, Boolean>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = keyword.trim()
            if (trimmed.isEmpty()) return@runCatching emptyList<VideoItem>() to false

            // Direct BV lookup convenience when user pastes a BV ID
            if (trimmed.matches(Regex("^BV[a-zA-Z0-9]{10}$", RegexOption.IGNORE_CASE))) {
                val detailRes = api.getVideoDetail(trimmed)
                val direct = detailRes.data?.toVideoItem()
                if (detailRes.code == 0 && direct != null) {
                    return@runCatching listOf(direct) to false
                }
            }

            wbiSigner.ensureBuvidCookie()
            val rawParams = mapOf(
                "search_type" to "video",
                "keyword" to trimmed,
                "page" to page.toString(),
                "order" to sortOrder.apiValue
            )

            val wbiResult = runCatching {
                val signed = wbiSigner.signParams(rawParams)
                api.searchVideosWbi(signed)
            }.getOrNull()

            val response = if (wbiResult != null && wbiResult.code == 0) {
                wbiResult
            } else {
                api.searchVideosLegacy(
                    keyword = trimmed,
                    page = page,
                    order = sortOrder.apiValue
                )
            }

            if (response.code != 0) {
                error(response.message ?: "搜索请求受限 (${response.code})，请稍后重试")
            }

            val data = response.data
            val items = data?.result.orEmpty().mapNotNull { it.toVideoItem() }
            val hasMore = page < (data?.numPages ?: 1) && items.isNotEmpty()
            items to hasMore
        }
    }

    // ---- Video Detail, Related & PlayUrl ----

    suspend fun getVideoDetail(bvid: String): Result<VideoDetail> = withContext(Dispatchers.IO) {
        runCatching {
            wbiSigner.ensureBuvidCookie()
            val response = api.getVideoDetail(bvid)
            if (response.code != 0 || response.data == null) {
                error(response.message ?: "无法加载视频详情 (${response.code})")
            }
            val dto = response.data
            val item = dto.toVideoItem() ?: error("视频信息不完整")
            val pages = dto.pages.orEmpty().map { p ->
                VideoPage(
                    cid = p.cid,
                    pageNumber = p.page,
                    partTitle = p.part?.takeIf { it.isNotBlank() } ?: "P${p.page}",
                    durationSeconds = p.duration
                )
            }.ifEmpty {
                listOf(VideoPage(cid = item.cid, pageNumber = 1, partTitle = "正片", durationSeconds = item.durationSeconds))
            }
            VideoDetail(
                video = item,
                description = dto.desc?.trim().orEmpty(),
                coinCount = dto.stat?.coin ?: 0L,
                favoriteCount = dto.stat?.favorite ?: 0L,
                shareCount = dto.stat?.share ?: 0L,
                pages = pages
            )
        }
    }

    suspend fun getRelatedVideos(bvid: String): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val response = api.getRelatedVideos(bvid)
            if (response.code != 0) emptyList()
            else response.data.orEmpty().mapNotNull { it.toVideoItem() }
        }
    }

    suspend fun getPlayUrl(bvid: String, cid: Long, preferredQn: Int = 64): Result<PlayUrlResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                wbiSigner.ensureBuvidCookie()

                // 1) Try WBI DASH playurl first (supports 1080P/720P/480P/360P quality switching via MergingMediaSource)
                val dashData = runCatching {
                    val signed = wbiSigner.signParams(
                        mapOf(
                            "bvid" to bvid,
                            "cid" to cid.toString(),
                            "qn" to preferredQn.toString(),
                            "fnval" to "16",
                            "fnver" to "0",
                            "fourk" to "1"
                        )
                    )
                    val res = api.getPlayUrlWbi(signed)
                    if (res.code == 0) res.data else null
                }.getOrNull()

                val dashQualities = parseDashQualities(dashData)
                if (dashQualities.isNotEmpty()) {
                    val selected = selectBestQuality(dashQualities, preferredQn)
                    val acceptPairs = buildAcceptPairs(dashData, dashQualities)
                    return@runCatching PlayUrlResult(
                        selectedQn = selected.qn,
                        availableQualities = dashQualities,
                        acceptQualities = acceptPairs
                    )
                }

                // 2) Fallback: Direct HTML5 MP4 progressive stream (high compatibility)
                val mp4Res = api.getPlayUrlFallback(
                    bvid = bvid,
                    cid = cid,
                    qn = preferredQn,
                    fnval = 1,
                    platform = "html5",
                    highQuality = 1
                )
                if (mp4Res.code != 0 || mp4Res.data == null) {
                    error(mp4Res.message ?: "视频流解析失败 (${mp4Res.code})")
                }
                val durlUrl = mp4Res.data.durl
                    ?.firstOrNull()
                    ?.let { it.url?.takeIf(String::isNotBlank) ?: it.backupUrl?.firstOrNull() }
                    ?: error("未获取到可播放的视频地址")

                val qn = mp4Res.data.quality.takeIf { it > 0 } ?: 32
                val singleOption = VideoQualityOption(
                    qn = qn,
                    label = BiliFormatters.qualityLabel(qn),
                    videoUrl = BiliFormatters.normalizeUrl(durlUrl),
                    audioUrl = null,
                    isDash = false
                )
                PlayUrlResult(
                    selectedQn = qn,
                    availableQualities = listOf(singleOption),
                    acceptQualities = listOf(qn to singleOption.label)
                )
            }
        }

    private fun parseDashQualities(data: PlayUrlDataDto?): List<VideoQualityOption> {
        val dash = data?.dash ?: return emptyList()
        val videoStreams = dash.video.orEmpty()
        val audioStreams = dash.audio.orEmpty()
        if (videoStreams.isEmpty()) return emptyList()

        // Pick best audio stream (prefer highest bandwidth standard AAC)
        val bestAudioUrl = audioStreams
            .sortedByDescending { it.bandwidth }
            .firstNotNullOfOrNull { it.primaryUrl() }
            ?.let { BiliFormatters.normalizeUrl(it) }

        val descMap = mutableMapOf<Int, String>()
        val aq = data.acceptQuality.orEmpty()
        val ad = data.acceptDescription.orEmpty()
        for (i in aq.indices) {
            if (i < ad.size) descMap[aq[i]] = ad[i]
        }

        // Group video streams by quality id (qn); prefer AVC/H.264 (avc1) for smooth hardware decode across devices & emulators
        val grouped = videoStreams.groupBy { it.id }
        return grouped.mapNotNull { (qn, candidates) ->
            val preferred = candidates.firstOrNull {
                it.codecs?.startsWith("avc", ignoreCase = true) == true && !it.primaryUrl().isNullOrBlank()
            } ?: candidates.firstOrNull {
                !it.primaryUrl().isNullOrBlank()
            } ?: return@mapNotNull null

            val vUrl = preferred.primaryUrl() ?: return@mapNotNull null
            VideoQualityOption(
                qn = qn,
                label = descMap[qn] ?: BiliFormatters.qualityLabel(qn),
                videoUrl = BiliFormatters.normalizeUrl(vUrl),
                audioUrl = bestAudioUrl,
                isDash = true,
                bandwidth = preferred.bandwidth
            )
        }.sortedByDescending { it.qn }
    }

    private fun selectBestQuality(
        qualities: List<VideoQualityOption>,
        preferredQn: Int
    ): VideoQualityOption {
        return qualities.firstOrNull { it.qn == preferredQn }
            ?: qualities.firstOrNull { it.qn <= preferredQn }
            ?: qualities.first()
    }

    private fun buildAcceptPairs(
        data: PlayUrlDataDto?,
        parsed: List<VideoQualityOption>
    ): List<Pair<Int, String>> {
        val availableIds = parsed.map { it.qn }.toSet()
        val aq = data?.acceptQuality.orEmpty()
        val ad = data?.acceptDescription.orEmpty()
        val pairs = aq.indices.mapNotNull { i ->
            val qn = aq[i]
            if (qn in availableIds) {
                qn to (ad.getOrNull(i) ?: BiliFormatters.qualityLabel(qn))
            } else null
        }
        return pairs.ifEmpty { parsed.map { it.qn to it.label } }
    }

    // ---- Local Persistence (Favorites, History, Search History) ----

    fun observeFavorites(): Flow<List<FavoriteVideoEntity>> = favoriteDao.observeAllFavorites()

    fun observeIsFavorite(bvid: String): Flow<Boolean> = favoriteDao.observeIsFavorite(bvid)

    suspend fun toggleFavorite(video: VideoItem): Boolean {
        val currentlyFav = favoriteDao.isFavorite(video.bvid)
        return if (currentlyFav) {
            favoriteDao.deleteFavorite(video.bvid)
            false
        } else {
            favoriteDao.upsertFavorite(
                FavoriteVideoEntity(
                    bvid = video.bvid,
                    aid = video.aid,
                    cid = video.cid,
                    title = video.title,
                    coverUrl = video.coverUrl,
                    authorName = video.authorName,
                    authorAvatar = video.authorAvatar,
                    durationSeconds = video.durationSeconds,
                    viewCount = video.viewCount,
                    danmakuCount = video.danmakuCount,
                    savedAt = System.currentTimeMillis()
                )
            )
            true
        }
    }

    suspend fun removeFavorite(bvid: String) = favoriteDao.deleteFavorite(bvid)

    fun observeWatchHistory(): Flow<List<WatchHistoryEntity>> = watchHistoryDao.observeHistory()

    suspend fun getSavedHistory(bvid: String): WatchHistoryEntity? = watchHistoryDao.getHistoryByBvid(bvid)

    suspend fun recordVideoOpened(video: VideoItem, cid: Long) {
        val existing = watchHistoryDao.getHistoryByBvid(video.bvid)
        watchHistoryDao.upsertHistory(
            WatchHistoryEntity(
                bvid = video.bvid,
                aid = video.aid,
                cid = cid,
                title = video.title,
                coverUrl = video.coverUrl,
                authorName = video.authorName,
                authorAvatar = video.authorAvatar,
                durationSeconds = video.durationSeconds,
                lastPositionMs = existing?.lastPositionMs ?: 0L,
                totalDurationMs = existing?.totalDurationMs ?: (video.durationSeconds * 1000L),
                viewCount = video.viewCount,
                watchedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateWatchProgress(bvid: String, positionMs: Long, totalDurationMs: Long) {
        if (bvid.isBlank() || positionMs < 0L) return
        watchHistoryDao.updatePlaybackPosition(
            bvid = bvid,
            positionMs = positionMs,
            totalMs = totalDurationMs.coerceAtLeast(0L),
            watchedAt = System.currentTimeMillis()
        )
    }

    suspend fun deleteHistoryItem(bvid: String) = watchHistoryDao.deleteHistoryItem(bvid)

    suspend fun clearAllHistory() = watchHistoryDao.clearAllHistory()

    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>> = searchHistoryDao.observeSearchHistory()

    suspend fun saveSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            searchHistoryDao.insertSearchQuery(SearchHistoryEntity(query = clean, searchedAt = System.currentTimeMillis()))
        }
    }

    suspend fun deleteSearchQuery(query: String) = searchHistoryDao.deleteSearchQuery(query)

    suspend fun clearSearchHistory() = searchHistoryDao.clearSearchHistory()

    // ---- DTO Mapping Helpers ----

    private fun BiliVideoDto.toVideoItem(): VideoItem? {
        val id = bvid?.takeIf { it.isNotBlank() } ?: return null
        return VideoItem(
            bvid = id,
            aid = aid,
            cid = cid,
            title = BiliFormatters.stripHtmlTags(title).ifBlank { "未知标题" },
            coverUrl = BiliFormatters.normalizeUrl(pic),
            authorName = owner?.name?.takeIf { it.isNotBlank() } ?: "UP主",
            authorAvatar = BiliFormatters.normalizeUrl(owner?.face),
            authorMid = owner?.mid ?: 0L,
            durationSeconds = duration,
            viewCount = stat?.view ?: 0L,
            danmakuCount = stat?.danmaku ?: 0L,
            likeCount = stat?.like ?: 0L,
            pubDateSeconds = pubdate,
            categoryName = tname.orEmpty(),
            rcmdReason = rcmdReason?.content.orEmpty()
        )
    }

    private fun SearchVideoDto.toVideoItem(): VideoItem? {
        val id = bvid?.takeIf { it.isNotBlank() } ?: return null
        return VideoItem(
            bvid = id,
            aid = aid,
            cid = 0L,
            title = BiliFormatters.stripHtmlTags(title).ifBlank { "未知标题" },
            coverUrl = BiliFormatters.normalizeUrl(pic),
            authorName = author?.takeIf { it.isNotBlank() } ?: "UP主",
            authorAvatar = BiliFormatters.normalizeUrl(upic),
            authorMid = mid,
            durationSeconds = BiliFormatters.parseDurationString(duration),
            viewCount = play,
            danmakuCount = videoReview,
            pubDateSeconds = pubdate,
            categoryName = typename.orEmpty()
        )
    }
}
