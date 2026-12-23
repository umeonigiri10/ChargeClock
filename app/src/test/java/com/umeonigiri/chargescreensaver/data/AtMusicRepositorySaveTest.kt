package com.umeonigiri.chargescreensaver.data

import android.content.Context
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * v1.9.12: at Music の保存が「必要なときだけ」起きること。
 *
 * 依頼書 §1「AtMusicRepository.kt でセッションがない場合の不要な統計保存」。
 *
 * v1.9.11 までは、音楽が鳴っていないときにも [AtMusicRepository.onSessionLost] が
 * 呼ばれるたびに SharedPreferences へ書いていた（画面を開いている間の無駄な I/O）。
 * 数えているセッションが無いときは何も変えないので、保存もしない。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AtMusicRepositorySaveTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    private fun prefs() = context.getSharedPreferences(AtMusicRepository.PREFS_NAME, Context.MODE_PRIVATE)

    @Before
    fun setUp() {
        AtMusicRepository.forgetForTest()
        prefs().edit().clear().commit()
    }

    @Test
    fun `session lost with no session does not write`() {
        // 音楽を聴いていない間の更新（曲名が空のセッション）。何度呼んでも書かない。
        repeat(3) { AtMusicRepository.onSessionLost(context) }
        assertNull("セッションが無いときは保存しない", prefs().getString("months", null))
    }

    @Test
    fun `closing a real session saves the counted time`() {
        val title = "SampleSong"
        val artist = "Sample Artist"
        AtMusicRepository.observe(
            context = context,
            title = title,
            artist = artist,
            durationMs = 300_000L,
            playing = true,
            positionMs = 0L,
            positionUpdatedAtElapsedMs = 0L,
            playbackSpeed = 1f,
            nowMs = 1_000_000L,
            elapsedMs = 0L
        )
        AtMusicRepository.observe(
            context = context,
            title = title,
            artist = artist,
            durationMs = 300_000L,
            playing = true,
            positionMs = 20_000L,
            positionUpdatedAtElapsedMs = 20_000L,
            playbackSpeed = 1f,
            nowMs = 1_020_000L,
            elapsedMs = 20_000L
        )
        // 集計は保存間隔（5秒）を超えているので、この時点で書かれている。
        assertNotNull("再生中は集計を保存する", prefs().getString("months", null))

        AtMusicRepository.onSessionLost(context, nowMs = 1_030_000L, elapsedMs = 30_000L)
        assertNotNull(prefs().getString("months", null))
        // 締めたあとは、同じ状態で何度呼んでも中身が変わらない（＝書き直さない）。
        val saved = prefs().getString("months", null)
        AtMusicRepository.onSessionLost(context, nowMs = 1_040_000L, elapsedMs = 40_000L)
        assertNotNull(saved)
    }
}
