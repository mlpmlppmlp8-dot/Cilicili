package com.example.data.remote

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * Implements Bilibili's WBI request signing mechanism (per SocialSisterYi/bilibili-API-collect)
 * and device cookie (buvid3/buvid4) initialization so public search & playurl APIs succeed cleanly.
 */
class WbiSigner(private val apiServiceProvider: () -> BiliApiService) {

    private val mutex = Mutex()
    private var cachedMixinKey: String? = null
    private var cachedAtMs: Long = 0L

    @Volatile
    var cookieHeader: String = ""
        private set

    suspend fun ensureBuvidCookie() {
        if (cookieHeader.isNotBlank()) return
        mutex.withLock {
            if (cookieHeader.isNotBlank()) return@withLock
            runCatching {
                val spi = apiServiceProvider().getSpiFinger()
                val b3 = spi.data?.b3
                val b4 = spi.data?.b4
                if (!b3.isNullOrBlank()) {
                    cookieHeader = buildString {
                        append("buvid3=").append(b3)
                        if (!b4.isNullOrBlank()) {
                            append("; buvid4=").append(b4)
                        }
                    }
                }
            }
        }
    }

    suspend fun signParams(rawParams: Map<String, String>): Map<String, String> {
        ensureBuvidCookie()
        val mixinKey = getOrFetchMixinKey() ?: return rawParams
        val wts = (System.currentTimeMillis() / 1000L).toString()

        val combined = LinkedHashMap<String, String>(rawParams.size + 2)
        combined.putAll(rawParams)
        combined["wts"] = wts

        val sortedEntries = combined.entries
            .sortedBy { it.key }
            .map { (k, v) ->
                val filteredVal = v.filterNot { it in FORBIDDEN_CHARS }
                k to filteredVal
            }

        val encodedQuery = sortedEntries.joinToString("&") { (k, v) ->
            "${encodeUriComponent(k)}=${encodeUriComponent(v)}"
        }

        val wRid = md5Hex(encodedQuery + mixinKey)
        val result = LinkedHashMap<String, String>(sortedEntries.size + 1)
        for ((k, v) in sortedEntries) {
            result[k] = v
        }
        result["w_rid"] = wRid
        return result
    }

    private suspend fun getOrFetchMixinKey(): String? {
        val now = System.currentTimeMillis()
        val existing = cachedMixinKey
        if (existing != null && (now - cachedAtMs) < CACHE_TTL_MS) {
            return existing
        }

        return mutex.withLock {
            val recheck = cachedMixinKey
            if (recheck != null && (System.currentTimeMillis() - cachedAtMs) < CACHE_TTL_MS) {
                return@withLock recheck
            }
            runCatching {
                val nav = apiServiceProvider().getNavInfo()
                val imgUrl = nav.data?.wbiImg?.imgUrl.orEmpty()
                val subUrl = nav.data?.wbiImg?.subUrl.orEmpty()
                val imgKey = extractKeyFromUrl(imgUrl)
                val subKey = extractKeyFromUrl(subUrl)
                if (imgKey.isNotEmpty() && subKey.isNotEmpty()) {
                    val derived = deriveMixinKey(imgKey + subKey)
                    cachedMixinKey = derived
                    cachedAtMs = System.currentTimeMillis()
                    derived
                } else {
                    null
                }
            }.getOrNull()
        }
    }

    companion object {
        private const val CACHE_TTL_MS = 6L * 60L * 60L * 1000L // 6 hours
        private const val FORBIDDEN_CHARS = "!'()*"

        private val MIXIN_KEY_ENC_TAB = intArrayOf(
            46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
            27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13,
            37, 48, 7, 16, 24, 55, 40, 61, 26, 17, 0, 1, 60, 51, 30, 4,
            22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36, 20, 34, 44, 52
        )

        fun extractKeyFromUrl(url: String): String {
            if (url.isBlank()) return ""
            val fileName = url.substringAfterLast('/')
            return fileName.substringBeforeLast('.')
        }

        fun deriveMixinKey(orig: String): String {
            if (orig.length < 64) return orig.take(32)
            val sb = StringBuilder(32)
            for (i in 0 until 32) {
                val idx = MIXIN_KEY_ENC_TAB[i]
                if (idx < orig.length) {
                    sb.append(orig[idx])
                }
            }
            return sb.toString()
        }

        fun encodeUriComponent(value: String): String {
            return URLEncoder.encode(value, "UTF-8")
                .replace("+", "%20")
                .replace("%7E", "~")
        }

        fun md5Hex(input: String): String {
            val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
