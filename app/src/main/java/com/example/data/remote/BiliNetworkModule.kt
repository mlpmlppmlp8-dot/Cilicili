package com.example.data.remote

import android.content.Context
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object BiliNetworkModule {

    const val BASE_URL = "https://api.bilibili.com/"
    const val BILI_REFERER = "https://www.bilibili.com/"
    const val BILI_ORIGIN = "https://www.bilibili.com"
    const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    lateinit var apiService: BiliApiService
        private set

    lateinit var wbiSigner: WbiSigner
        private set

    lateinit var mediaOkHttpClient: OkHttpClient
        private set

    fun init() {
        if (::apiService.isInitialized) return

        wbiSigner = WbiSigner { apiService }

        val headerInterceptor = Interceptor { chain ->
            val original = chain.request()
            val builder = original.newBuilder()
                .header("User-Agent", USER_AGENT)
                .header("Referer", BILI_REFERER)
                .header("Origin", BILI_ORIGIN)
                .header("Accept", "application/json, text/plain, */*")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")

            val cookie = wbiSigner.cookieHeader
            if (cookie.isNotBlank() && original.header("Cookie") == null) {
                builder.header("Cookie", cookie)
            }
            chain.proceed(builder.build())
        }

        val apiOkHttpClient = OkHttpClient.Builder()
            .addInterceptor(headerInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        mediaOkHttpClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .header("Referer", BILI_REFERER)
                    .build()
                chain.proceed(req)
            }
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(apiOkHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()

        apiService = retrofit.create(BiliApiService::class.java)
    }

    fun buildImageLoader(context: Context): ImageLoader {
        init()
        return ImageLoader.Builder(context)
            .okHttpClient(mediaOkHttpClient)
            .memoryCache {
                MemoryCache.Builder(context)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("bili_image_cache"))
                    .maxSizeBytes(80L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
