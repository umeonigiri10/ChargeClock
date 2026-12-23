package com.umeonigiri.chargescreensaver.lyrics

import com.umeonigiri.chargescreensaver.BuildConfig
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

/**
 * v1.9.12: 歌詞の通信の安全策。
 *
 * 依頼書 §1「LyricsHttp.kt のレスポンス本文サイズ上限、タイムアウト、エラー処理」
 * §1「User-Agent 等にメールアドレスなど不要な個人情報が含まれていないか」
 * §3.8「HTTP本文が上限未満／上限ちょうど／上限超過」。
 *
 * 確かめること:
 *  - 上限未満・上限ちょうどは読める。上限を超えたらその先を読まずに null（失敗）にする。
 *  - `Content-Length` が上限を超えているときは、読み始める前に諦める
 *    （宣言された長さは嘘をつけるので、実際に読んだバイト数でも判定する）。
 *  - 読んでいる途中で IOException になっても、そこまでの例外がそのまま伝わる（握りつぶさない）。
 *  - メールアドレス入りの User-Agent は、それを求めている lrc.red と LRCLIB にだけ送る。
 */
class LyricsHttpTest {

    @Test
    fun `reads a body smaller than the limit`() {
        val body = "a".repeat(1_000)
        val bytes = UrlConnectionLyricsHttp.readLimitedBody(
            ByteArrayInputStream(body.toByteArray()),
            maxBytes = 2_000
        )
        assertArrayEquals(body.toByteArray(), bytes)
    }

    @Test
    fun `reads a body exactly at the limit`() {
        val body = "b".repeat(2_000)
        val bytes = UrlConnectionLyricsHttp.readLimitedBody(
            ByteArrayInputStream(body.toByteArray()),
            maxBytes = 2_000
        )
        assertEquals(2_000, bytes?.size)
    }

    @Test
    fun `stops at the limit without reading the rest`() {
        // バッファ（8KB）より大きい本文を、上限 2,000 バイトで読む。
        val body = "c".repeat(20_000)
        val stream = CountingStream(body.toByteArray())
        val bytes = UrlConnectionLyricsHttp.readLimitedBody(stream, maxBytes = 2_000)
        assertNull(bytes)
        // 8KB のバッファ単位で読むので、余計に読んでも「本文全体」ではない（先頭だけで止まる）。
        assertTrue("本文全体は読まない: ${stream.readCount}", stream.readCount < body.length)
    }

    @Test
    fun `rejects before reading when the declared length is too large`() {
        var read = false
        val stream = object : InputStream() {
            override fun read(): Int {
                read = true
                return -1
            }
        }
        assertNull(
            UrlConnectionLyricsHttp.readLimitedBody(
                stream,
                declaredLength = 10_000,
                maxBytes = 1_000
            )
        )
        assertFalse("宣言された長さで分かるときは読まない", read)
    }

    @Test
    fun `propagates a read error`() {
        val stream = object : InputStream() {
            override fun read(): Int = 0
            override fun read(b: ByteArray, off: Int, len: Int): Int = throw IOException("切断")
        }
        var thrown = false
        try {
            UrlConnectionLyricsHttp.readLimitedBody(stream, maxBytes = 1_000)
        } catch (_: IOException) {
            thrown = true
        }
        assertTrue("読み込みの例外はそのまま呼び出し側へ返す", thrown)
    }

    @Test
    fun `sends the contact address only to providers that ask for it`() {
        // 実際の連絡先はソースに持たない（ビルド時に LYRICS_CONTACT_EMAIL で渡す）。
        // ここでは架空の連絡先を使って User-Agent の振る舞いを確かめる。
        val contactEmail = "lyrics-contact@example.invalid"
        val contact = LyricsApi.userAgentWithContact(contactEmail)
        assertTrue(contact.contains(contactEmail))
        assertTrue(contact.contains("ChargeClock"))
        assertTrue(contact.contains(LyricsApi.PROJECT_URL))

        // 連絡先が未設定なら URL だけ（余計な区切りや空の連絡先を入れない）。
        assertEquals(LyricsApi.USER_AGENT_PLAIN, LyricsApi.userAgentWithContact(""))
        assertEquals(LyricsApi.USER_AGENT_PLAIN, LyricsApi.userAgentWithContact("   "))
        assertEquals(BuildConfig.LYRICS_CONTACT_EMAIL.trim(), LyricsApi.CONTACT_EMAIL)

        // lrc.red は連絡先入り（利用条件）。
        assertEquals(contact, LyricsApi.userAgentForUrl("https://lrc.red/s/JPP301900716.ttml", contact))

        // LRCLIB はアプリ名・版・プロジェクト URL で条件を満たすため、連絡先は送らない（v1.9.15）。
        val lrclibUa = LyricsApi.userAgentForUrl("https://lrclib.net/api/get?track_name=x", contact)
        assertFalse(lrclibUa.contains(contactEmail))
        assertTrue(lrclibUa.contains("ChargeClock"))
        assertTrue(lrclibUa.contains(LyricsApi.PROJECT_URL))

        // それ以外の提供元にはメールアドレスを送らない。
        listOf(
            "https://api.amll.dev/v1/lyrics/search?musicName=x",
            "https://music.163.com/api/search/get?s=x&type=1&limit=10",
            "https://unison.betterlyrics.org/lyrics/search?song=x&limit=5"
        ).forEach { url ->
            val ua = LyricsApi.userAgentForUrl(url, contact)
            assertFalse("$url に連絡先を送らない", ua.contains(contactEmail))
            assertTrue("アプリ名と版は送る", ua.contains("ChargeClock"))
            assertTrue(ua.contains(LyricsApi.PROJECT_URL))
        }
        // URL のクエリや本文に連絡先が載らない（User-Agent だけ）。
        val request = LyricsRequest.of("夜明けのテスト曲", "Aozora Band", 261_000L)
        listOf(
            LyricsApi.lrcRedSearchUrl(request),
            LyricsApi.amllSearchUrl(request),
            LyricsApi.neteaseSearchUrl(request),
            LyricsApi.unisonSearchUrl(request)
        ).forEach { url ->
            assertFalse(url, url.contains("@"))
        }
    }

    /** 読んだ量を数えるだけのストリーム。 */
    private class CountingStream(private val body: ByteArray) : InputStream() {
        var readCount = 0
        private var index = 0

        override fun read(): Int {
            if (index >= body.size) return -1
            readCount += 1
            return body[index++].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (index >= body.size) return -1
            val count = minOf(len, body.size - index)
            System.arraycopy(body, index, b, off, count)
            index += count
            readCount += count
            return count
        }
    }
}
