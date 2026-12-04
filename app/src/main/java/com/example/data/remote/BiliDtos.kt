package com.example.data.remote

import com.squareup.moshi.Json

data class BiliEnvelope<T>(
    val code: Int = -1,
    val message: String? = null,
    val data: T? = null
)

// Nav & WBI
data class NavDataDto(
    @Json(name = "wbi_img") val wbiImg: WbiImgDto? = null
)

data class WbiImgDto(
    @Json(name = "img_url") val imgUrl: String? = null,
    @Json(name = "sub_url") val subUrl: String? = null
)

// SPI Device Fingerprint (buvid3 / buvid4)
data class SpiDataDto(
    @Json(name = "b_3") val b3: String? = null,
    @Json(name = "b_4") val b4: String? = null
)

// Feed Responses
data class PopularDataDto(
    val list: List<BiliVideoDto>? = null,
    @Json(name = "no_more") val noMore: Boolean = false
)

data class RankingDataDto(
    val list: List<BiliVideoDto>? = null
)

data class BiliVideoDto(
    val bvid: String? = null,
    val aid: Long = 0L,
    val cid: Long = 0L,
    val title: String? = null,
    val pic: String? = null,
    val duration: Long = 0L,
    val pubdate: Long = 0L,
    val tname: String? = null,
    val desc: String? = null,
    val owner: BiliOwnerDto? = null,
    val stat: BiliStatDto? = null,
    @Json(name = "rcmd_reason") val rcmdReason: RcmdReasonDto? = null,
    val pages: List<VideoPageDto>? = null
)

data class BiliOwnerDto(
    val mid: Long = 0L,
    val name: String? = null,
    val face: String? = null
)

data class BiliStatDto(
    val view: Long = 0L,
    val danmaku: Long = 0L,
    val reply: Long = 0L,
    val favorite: Long = 0L,
    val coin: Long = 0L,
    val share: Long = 0L,
    val like: Long = 0L
)

data class RcmdReasonDto(
    val content: String? = null
)

data class VideoPageDto(
    val cid: Long = 0L,
    val page: Int = 1,
    val part: String? = null,
    val duration: Long = 0L
)

// Search Responses
data class SearchTypeDataDto(
    val numResults: Int = 0,
    val numPages: Int = 0,
    val result: List<SearchVideoDto>? = null
)

data class SearchVideoDto(
    val bvid: String? = null,
    val aid: Long = 0L,
    val title: String? = null,
    val pic: String? = null,
    val author: String? = null,
    val mid: Long = 0L,
    val upic: String? = null,
    val duration: String? = null,
    val play: Long = 0L,
    @Json(name = "video_review") val videoReview: Long = 0L,
    val favorites: Long = 0L,
    val pubdate: Long = 0L,
    val typename: String? = null
)

// Hot Search Square
data class HotSearchSquareDto(
    val trending: HotSearchTrendingDto? = null
)

data class HotSearchTrendingDto(
    val list: List<HotSearchItemDto>? = null
)

data class HotSearchItemDto(
    val keyword: String? = null,
    @Json(name = "show_name") val showName: String? = null,
    val icon: String? = null
)

// PlayUrl Responses (DASH + DURL/MP4)
data class PlayUrlDataDto(
    val quality: Int = 0,
    @Json(name = "accept_quality") val acceptQuality: List<Int>? = null,
    @Json(name = "accept_description") val acceptDescription: List<String>? = null,
    val durl: List<DurlDto>? = null,
    val dash: DashDto? = null
)

data class DurlDto(
    val url: String? = null,
    @Json(name = "backup_url") val backupUrl: List<String>? = null,
    val length: Long = 0L,
    val size: Long = 0L
)

data class DashDto(
    val duration: Long = 0L,
    val video: List<DashStreamDto>? = null,
    val audio: List<DashStreamDto>? = null
)

data class DashStreamDto(
    val id: Int = 0,
    val baseUrl: String? = null,
    @Json(name = "base_url") val baseUrlSnake: String? = null,
    val backupUrl: List<String>? = null,
    @Json(name = "backup_url") val backupUrlSnake: List<String>? = null,
    val bandwidth: Long = 0L,
    val codecs: String? = null,
    val width: Int = 0,
    val height: Int = 0
) {
    fun primaryUrl(): String? {
        return baseUrl?.takeIf { it.isNotBlank() }
            ?: baseUrlSnake?.takeIf { it.isNotBlank() }
            ?: backupUrl?.firstOrNull { it.isNotBlank() }
            ?: backupUrlSnake?.firstOrNull { it.isNotBlank() }
    }
}
