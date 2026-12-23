package com.umeonigiri.chargescreensaver.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.2.3: 操作対象のメディアセッションの選び方。
 *
 * 「曲名は出るのにボタンが効かない」の原因は、操作を受け付けないセッション
 * （ウィジェット系、Cast、終了済みの空セッション）を掴んでしまうことだった。
 * 再生操作を受け付けるセッションが必ず選ばれることを確かめる。
 */
class MediaSessionSelectionTest {

    private val playable = MediaCapabilities(play = true, pause = true, toggle = true)
    private val displayOnly = MediaCapabilities()

    private fun candidate(
        packageName: String,
        status: MediaPlaybackStatus,
        capabilities: MediaCapabilities,
        hasMetadata: Boolean = true,
        order: Int = 0
    ) = MediaSessionCandidate(
        packageName = packageName,
        status = status,
        capabilities = capabilities,
        hasMetadata = hasMetadata,
        order = order
    )

    @Test
    fun `a paused but controllable session beats a playing display-only one`() {
        val displayOnlyPlaying = candidate(
            "widget.mirror",
            MediaPlaybackStatus.PLAYING,
            displayOnly,
            order = 0
        )
        val appleMusicPaused = candidate(
            "com.apple.android.music",
            MediaPlaybackStatus.PAUSED,
            playable,
            order = 1
        )

        val selected = MediaSessionSelection.select(listOf(displayOnlyPlaying, appleMusicPaused))

        assertEquals("com.apple.android.music", selected?.packageName)
    }

    @Test
    fun `a stopped but controllable session is still better than a playing display-only one`() {
        val displayOnlyPlaying = candidate(
            "cast.session",
            MediaPlaybackStatus.PLAYING,
            displayOnly,
            order = 0
        )
        val stopped = candidate(
            "com.apple.android.music",
            MediaPlaybackStatus.STOPPED,
            playable,
            order = 1
        )

        assertEquals(
            "com.apple.android.music",
            MediaSessionSelection.select(listOf(displayOnlyPlaying, stopped))?.packageName
        )
    }

    @Test
    fun `a playing session wins when both can be controlled`() {
        val paused = candidate("app.paused", MediaPlaybackStatus.PAUSED, playable, order = 0)
        val playing = candidate("app.playing", MediaPlaybackStatus.PLAYING, playable, order = 1)

        assertEquals(
            "app.playing",
            MediaSessionSelection.select(listOf(paused, playing))?.packageName
        )
    }

    @Test
    fun `buffering counts as playing`() {
        val paused = candidate("app.paused", MediaPlaybackStatus.PAUSED, playable, order = 0)
        val buffering = candidate("app.buffering", MediaPlaybackStatus.BUFFERING, playable, order = 1)

        assertEquals(
            "app.buffering",
            MediaSessionSelection.select(listOf(paused, buffering))?.packageName
        )
    }

    @Test
    fun `skip and seek support breaks a tie between equally playing sessions`() {
        val plain = candidate("app.plain", MediaPlaybackStatus.PLAYING, playable, order = 0)
        val rich = candidate(
            "app.rich",
            MediaPlaybackStatus.PLAYING,
            playable.copy(next = true, previous = true, seek = true),
            order = 1
        )

        assertEquals("app.rich", MediaSessionSelection.select(listOf(plain, rich))?.packageName)
    }

    @Test
    fun `the system priority order decides a complete tie`() {
        val first = candidate("app.first", MediaPlaybackStatus.PLAYING, playable, order = 0)
        val second = candidate("app.second", MediaPlaybackStatus.PLAYING, playable, order = 1)

        assertEquals("app.first", MediaSessionSelection.select(listOf(first, second))?.packageName)
    }

    @Test
    fun `an empty session list selects nothing`() {
        assertNull(MediaSessionSelection.select(emptyList()))
    }

    @Test
    fun `a metadata-only session is still selected so the title can be shown`() {
        val only = candidate("app.meta", MediaPlaybackStatus.PAUSED, displayOnly)

        val selected = MediaSessionSelection.select(listOf(only))

        assertEquals("app.meta", selected?.packageName)
        assertFalse(MediaSessionSelection.select(listOf(only))!!.canControlPlayback)
    }

    @Test
    fun `an empty session with nothing to show is not displayable`() {
        val empty = candidate(
            "app.empty",
            MediaPlaybackStatus.NONE,
            displayOnly,
            hasMetadata = false
        )

        assertFalse(MediaSessionSelection.isDisplayable(empty))
    }

    @Test
    fun `a session with metadata is displayable even when it is not playing`() {
        val stopped = candidate("app.stopped", MediaPlaybackStatus.STOPPED, playable)

        assertTrue(MediaSessionSelection.isDisplayable(stopped))
    }

    @Test
    fun `a session that only controls playback counts as transport capable`() {
        val toggleOnly = MediaCapabilities(toggle = true)

        assertTrue(toggleOnly.canPlayPause)
        assertTrue(toggleOnly.hasTransport)
        assertFalse(
            "シークだけのセッションは再生/一時停止を受け付けない",
            MediaCapabilities(seek = true).canPlayPause
        )
    }

    @Test
    fun `undeclared actions are treated as fully controllable`() {
        assertTrue(MediaCapabilities.ALL.canPlayPause)
        assertTrue(MediaCapabilities.ALL.seek)
        assertTrue(MediaCapabilities.ALL.hasTransport)
    }

    // ---- v1.3.3: 操作の宛先（いま表示している曲を鳴らしているセッション） ------

    private fun titled(
        packageName: String,
        status: MediaPlaybackStatus,
        title: String,
        order: Int
    ) = MediaSessionCandidate(
        packageName = packageName,
        status = status,
        capabilities = playable,
        hasMetadata = true,
        order = order,
        title = title
    )

    @Test
    fun `the app showing the current song comes first`() {
        val other = titled("app.other", MediaPlaybackStatus.PLAYING, "別の曲", 0)
        val music = titled("com.apple.android.music", MediaPlaybackStatus.PLAYING, "歌詞の曲", 1)

        val ordered = MediaSessionSelection.rankForCommand(
            listOf(other, music),
            displayPackage = "com.apple.android.music",
            displayTitle = "歌詞の曲"
        )

        assertEquals("com.apple.android.music", ordered.first().packageName)
    }

    @Test
    fun `the same package wins even when the other app is the one playing`() {
        // ウィジェットなど別アプリの再生中セッションより、表示している曲のアプリを先にする
        val playingOther = titled("app.widget", MediaPlaybackStatus.PLAYING, "歌詞の曲", 0)
        val pausedMusic = titled("com.apple.android.music", MediaPlaybackStatus.PAUSED, "歌詞の曲", 1)

        val ordered = MediaSessionSelection.rankForCommand(
            listOf(playingOther, pausedMusic),
            displayPackage = "com.apple.android.music",
            displayTitle = "歌詞の曲"
        )

        assertEquals("com.apple.android.music", ordered.first().packageName)
    }

    @Test
    fun `without a known package the playing session still comes first`() {
        val paused = titled("app.paused", MediaPlaybackStatus.PAUSED, "", 0)
        val playing = titled("app.playing", MediaPlaybackStatus.PLAYING, "", 1)

        val ordered = MediaSessionSelection.rankForCommand(
            listOf(paused, playing),
            displayPackage = "",
            displayTitle = ""
        )

        assertEquals("app.playing", ordered.first().packageName)
    }

    @Test
    fun `a matching title adds weight but the package matters more`() {
        val sameTitleOtherApp = titled("app.other", MediaPlaybackStatus.PAUSED, "歌詞の曲", 0)
        val sameAppDifferentTitle = titled("com.apple.android.music", MediaPlaybackStatus.PAUSED, "別の曲", 1)

        val ordered = MediaSessionSelection.rankForCommand(
            listOf(sameTitleOtherApp, sameAppDifferentTitle),
            displayPackage = "com.apple.android.music",
            displayTitle = "歌詞の曲"
        )

        assertEquals("com.apple.android.music", ordered.first().packageName)
        assertEquals(2, ordered.size)
    }
}
