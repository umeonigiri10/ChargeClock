package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.2.7: 401/429 の不確定判定（LyricsProviderClient.attempt の uncertain）。
 *
 * APIキー必須・レート制限で静かにスキップした NotFound は「正常に検索して歌詞なし」と
 * 区別できるよう uncertain を付ける。AMLL のアーティスト無し再検索が失敗したときは
 * NotFound ではなく Unavailable を返し、確認状態が UNKNOWN になるようにする。
 */
class LyricsProviderUncertaintyTest {

    private class FakeHttp(private val handler: (String) -> LyricsHttpResponse?) : LyricsHttp {
        override fun get(url: String, headers: Map<String, String>): LyricsHttpResponse? = handler(url)
    }

    private val request = LyricsRequest.of("夜明けのテスト曲", "Aozora Band", 261_013L)

    private fun emptyAmllSearch(): String =
        """{"status":200,"data":{"items":[],"pagination":{"page":1,"pageSize":50,"total":0,"totalPages":0,"hasMore":false}}}"""

    @Test
    fun `api key required and rate limited skips are uncertain`() {
        assertEquals(
            LyricsLookup.NotFound,
            LyricsProviderClient(FakeHttp { LyricsHttpResponse(401, "no") })
                .attempt(LyricsProvider.BETTER_LYRICS, request).lookup
        )
        assertTrue(
            LyricsProviderClient(FakeHttp { LyricsHttpResponse(401, "no") })
                .attempt(LyricsProvider.BETTER_LYRICS, request).uncertain
        )
        assertTrue(
            LyricsProviderClient(FakeHttp { LyricsHttpResponse(429, "slow") })
                .attempt(LyricsProvider.QQ_MUSIC, request).uncertain
        )
        assertTrue(
            LyricsProviderClient(FakeHttp { LyricsHttpResponse(429, "slow") })
                .attempt(LyricsProvider.KUGOU, request).uncertain
        )
        assertTrue(
            LyricsProviderClient(FakeHttp { LyricsHttpResponse(429, "slow") })
                .attempt(LyricsProvider.LRCMUX, request).uncertain
        )
    }

    @Test
    fun `a normal not found is not uncertain`() {
        val attempt = LyricsProviderClient(FakeHttp { LyricsHttpResponse(404, null) })
            .attempt(LyricsProvider.BETTER_LYRICS, request)
        assertEquals(LyricsLookup.NotFound, attempt.lookup)
        assertFalse(attempt.uncertain)
        val lrclib = LyricsProviderClient(FakeHttp { LyricsHttpResponse(404, null) })
            .attempt(LyricsProvider.LRCLIB, request)
        assertFalse(lrclib.uncertain)
    }

    @Test
    fun `amll retry failure is unavailable instead of not found`() {
        var searches = 0
        val rateLimited = FakeHttp { url ->
            if (url.contains("/v1/lyrics/search")) {
                searches++
                if (url.contains("artistName=")) {
                    LyricsHttpResponse(200, emptyAmllSearch())
                } else {
                    LyricsHttpResponse(429, "slow")
                }
            } else {
                null
            }
        }
        assertEquals(
            LyricsLookup.Unavailable,
            LyricsProviderClient(rateLimited).attempt(LyricsProvider.AMLL, request).lookup
        )

        var retries = 0
        val offlineRetry = FakeHttp { url ->
            if (url.contains("/v1/lyrics/search")) {
                if (url.contains("artistName=")) {
                    LyricsHttpResponse(200, emptyAmllSearch())
                } else {
                    retries++
                    null
                }
            } else {
                null
            }
        }
        assertEquals(
            LyricsLookup.Unavailable,
            LyricsProviderClient(offlineRetry).fetch(LyricsProvider.AMLL, request)
        )
        assertTrue(searches >= 2)
        assertTrue(retries >= 1)
    }

    @Test
    fun `amll retry 404 is still not found`() {
        val http = FakeHttp { url ->
            if (url.contains("/v1/lyrics/search")) {
                if (url.contains("artistName=")) {
                    LyricsHttpResponse(200, emptyAmllSearch())
                } else {
                    LyricsHttpResponse(404, null)
                }
            } else {
                null
            }
        }
        val attempt = LyricsProviderClient(http).attempt(LyricsProvider.AMLL, request)
        assertEquals(LyricsLookup.NotFound, attempt.lookup)
        assertFalse(attempt.uncertain)
    }
}
