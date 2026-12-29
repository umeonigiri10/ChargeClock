package com.umeonigiri.chargescreensaver.service

import com.umeonigiri.chargescreensaver.data.PlayerLeftButtonAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.5.18: 音楽プレーヤー左端のボタンの割り当てと、シャッフル・リピートの切り替え。
 */
class MediaModeControlTest {

    @Test
    fun `左端のボタンの既定はシャッフル`() {
        assertEquals(PlayerLeftButtonAction.SHUFFLE, PlayerLeftButtonAction.DEFAULT)
        assertEquals(
            listOf(
                PlayerLeftButtonAction.SHUFFLE,
                PlayerLeftButtonAction.SEEK_BACK,
                PlayerLeftButtonAction.SEEK_FORWARD,
                PlayerLeftButtonAction.REPEAT,
                PlayerLeftButtonAction.NONE
            ),
            PlayerLeftButtonAction.entries.toList()
        )
    }

    @Test
    fun `割り当ての名前は保存と復元で往復し、知らない名前はnull`() {
        PlayerLeftButtonAction.entries.forEach { action ->
            assertEquals(action, PlayerLeftButtonAction.fromName(action.name))
            assertTrue(action.label.isNotBlank())
            assertTrue(action.description.isNotBlank())
        }
        assertEquals(null, PlayerLeftButtonAction.fromName(null))
        assertEquals(null, PlayerLeftButtonAction.fromName(""))
        assertEquals(null, PlayerLeftButtonAction.fromName("UNKNOWN"))
    }

    @Test
    fun `対応ビットはPlaybackStateCompatと同じ値`() {
        assertEquals(1L shl 18, MediaModeControl.ACTION_SET_REPEAT_MODE_BIT)
        assertEquals(1L shl 19, MediaModeControl.ACTION_SET_SHUFFLE_MODE_ENABLED_BIT)
        assertEquals(1L shl 21, MediaModeControl.ACTION_SET_SHUFFLE_MODE_BIT)
    }

    @Test
    fun `シャッフルはオンとオフを交互に切り替える`() {
        assertEquals(MediaModeControl.SHUFFLE_MODE_ALL, MediaModeControl.nextShuffleMode(currentlyOn = false))
        assertEquals(MediaModeControl.SHUFFLE_MODE_NONE, MediaModeControl.nextShuffleMode(currentlyOn = true))
        assertTrue(MediaModeControl.nextShuffleOn(false))
        assertFalse(MediaModeControl.nextShuffleOn(true))
    }

    @Test
    fun `リピートはオフから全曲、1曲、オフの順に回る`() {
        assertEquals(MediaModeControl.REPEAT_MODE_ALL, MediaModeControl.nextRepeatMode(MediaModeControl.REPEAT_MODE_NONE))
        assertEquals(MediaModeControl.REPEAT_MODE_ONE, MediaModeControl.nextRepeatMode(MediaModeControl.REPEAT_MODE_ALL))
        assertEquals(MediaModeControl.REPEAT_MODE_NONE, MediaModeControl.nextRepeatMode(MediaModeControl.REPEAT_MODE_ONE))
        assertEquals("リピート（オフ）", MediaModeControl.repeatLabel(MediaModeControl.REPEAT_MODE_NONE))
        assertEquals("リピート（全曲）", MediaModeControl.repeatLabel(MediaModeControl.REPEAT_MODE_ALL))
        assertEquals("リピート（1曲）", MediaModeControl.repeatLabel(MediaModeControl.REPEAT_MODE_ONE))
    }

    @Test
    fun `対応していないセッションのactionsは非対応と判定する`() {
        // 何も宣言していない・従来の再生操作だけ
        assertFalse(MediaModeControl.supportsShuffle(0L))
        assertFalse(MediaModeControl.supportsShuffle(PlaybackBITS_PLAY_PAUSE_SKIP))
        assertFalse(MediaModeControl.supportsRepeat(0L))
        assertFalse(MediaModeControl.supportsRepeat(PlaybackBITS_PLAY_PAUSE_SKIP))
        // シャッフル対応（1<<21 または旧 1<<19）
        assertTrue(MediaModeControl.supportsShuffle(1L shl 21))
        assertTrue(MediaModeControl.supportsShuffle(1L shl 19))
        assertFalse(MediaModeControl.supportsRepeat(1L shl 21))
        // リピート対応（1<<18）
        assertTrue(MediaModeControl.supportsRepeat(1L shl 18))
        assertFalse(MediaModeControl.supportsShuffle(1L shl 18))
    }

    @Test
    fun `状態は別パッケージなら初期値に戻る`() {
        val saved = PlayerModeState(
            packageName = "com.apple.android.music",
            shuffleEnabled = true,
            repeatMode = MediaModeControl.REPEAT_MODE_ALL
        )
        assertTrue(saved.forPackage("com.apple.android.music").shuffleEnabled)
        assertEquals(MediaModeControl.REPEAT_MODE_ALL, saved.forPackage("com.apple.android.music").repeatMode)
        val other = saved.forPackage("com.spotify.music")
        assertFalse(other.shuffleEnabled)
        assertEquals(MediaModeControl.REPEAT_MODE_NONE, other.repeatMode)
        assertEquals("com.spotify.music", other.packageName)
    }

    private companion object {
        // ACTION_PLAY_PAUSE(1<<9) | ACTION_SKIP_TO_PREVIOUS(1<<4) | ACTION_SKIP_TO_NEXT(1<<5) | ACTION_SEEK_TO(1<<8)
        const val PlaybackBITS_PLAY_PAUSE_SKIP = (1L shl 9) or (1L shl 4) or (1L shl 5) or (1L shl 8)
    }
}
