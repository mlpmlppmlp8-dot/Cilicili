package com.example

import com.example.data.remote.WbiSigner
import com.example.domain.model.BiliFormatters
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun wbiKeyExtractionAndMixinDerivationMatchSpec() {
        val imgKey = WbiSigner.extractKeyFromUrl("https://i0.hdslb.com/bfs/wbi/7cd084941338484aae1ad9425b84077c.png")
        val subKey = WbiSigner.extractKeyFromUrl("https://i0.hdslb.com/bfs/wbi/4932caff0ff746eab6f01bf08b70ac45.png")
        assertEquals("7cd084941338484aae1ad9425b84077c", imgKey)
        assertEquals("4932caff0ff746eab6f01bf08b70ac45", subKey)
        val mixin = WbiSigner.deriveMixinKey(imgKey + subKey)
        assertEquals("ea1db124af3c7062474693fa704f4ff8", mixin)
    }

    @Test
    fun formattersHandleCountsDurationsAndHtmlStripping() {
        assertEquals("1.5万", BiliFormatters.formatCount(15_200L))
        assertEquals("03:05", BiliFormatters.formatDuration(185L))
        assertEquals(3665L, BiliFormatters.parseDurationString("1:01:05"))
        assertEquals("测试视频", BiliFormatters.stripHtmlTags("<em class=\"keyword\">测试</em>视频"))
    }
}
