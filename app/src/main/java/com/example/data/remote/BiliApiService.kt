package com.example.data.remote

import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.QueryMap

interface BiliApiService {

    @GET("x/web-interface/nav")
    suspend fun getNavInfo(): BiliEnvelope<NavDataDto>

    @GET("x/frontend/finger/spi")
    suspend fun getSpiFinger(): BiliEnvelope<SpiDataDto>

    @GET("x/web-interface/popular")
    suspend fun getPopularVideos(
        @Query("pn") page: Int = 1,
        @Query("ps") pageSize: Int = 20
    ): BiliEnvelope<PopularDataDto>

    @GET("x/web-interface/ranking/v2")
    suspend fun getRankingVideos(
        @Query("rid") rid: Int = 0,
        @Query("type") type: String = "all"
    ): BiliEnvelope<RankingDataDto>

    @GET("x/web-interface/search/square")
    suspend fun getHotSearch(
        @Query("limit") limit: Int = 10
    ): BiliEnvelope<HotSearchSquareDto>

    @GET("x/web-interface/wbi/search/type")
    suspend fun searchVideosWbi(
        @QueryMap params: Map<String, String>
    ): BiliEnvelope<SearchTypeDataDto>

    @GET("x/web-interface/search/type")
    suspend fun searchVideosLegacy(
        @Query("search_type") searchType: String = "video",
        @Query("keyword") keyword: String,
        @Query("page") page: Int = 1,
        @Query("order") order: String = "totalrank"
    ): BiliEnvelope<SearchTypeDataDto>

    @GET("x/web-interface/view")
    suspend fun getVideoDetail(
        @Query("bvid") bvid: String
    ): BiliEnvelope<BiliVideoDto>

    @GET("x/web-interface/archive/related")
    suspend fun getRelatedVideos(
        @Query("bvid") bvid: String
    ): BiliEnvelope<List<BiliVideoDto>>

    @GET("x/player/wbi/playurl")
    suspend fun getPlayUrlWbi(
        @QueryMap params: Map<String, String>
    ): BiliEnvelope<PlayUrlDataDto>

    @GET("x/player/playurl")
    suspend fun getPlayUrlFallback(
        @Query("bvid") bvid: String,
        @Query("cid") cid: Long,
        @Query("qn") qn: Int = 64,
        @Query("fnval") fnval: Int = 1,
        @Query("platform") platform: String = "html5",
        @Query("high_quality") highQuality: Int = 1
    ): BiliEnvelope<PlayUrlDataDto>
}
