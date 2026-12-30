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

    // ---- v2.5.20: Apple Music 独自 customActions の検出とルート選択 ----

    private val appleActions = listOf(
        MediaModeControl.ModeActionEntry("com.apple.android.music.playback.action.FAVORITE", "お気に入り"),
        MediaModeControl.ModeActionEntry("com.apple.android.music.playback.action.SHUFFLE", "シャッフル"),
        MediaModeControl.ModeActionEntry("com.apple.android.music.playback.action.REPEAT", "リピート"),
        MediaModeControl.ModeActionEntry(
            "com.apple.android.music.playback.action.ACTION_ENABLE_CONTINUOUS_PLAYBACK",
            "自動再生"
        ),
        MediaModeControl.ModeActionEntry("com.apple.android.music.playback.action.CREATE_STATION", "ステーションを作成")
    )

    @Test
    fun `Apple MusicのcustomActionsからシャッフルとリピートを見つける`() {
        assertEquals(1, MediaModeControl.findShuffleActionIndex(appleActions))
        assertEquals(2, MediaModeControl.findRepeatActionIndex(appleActions))
        assertEquals("customAction", PlayerModeRoute.CUSTOM_ACTION_TOGGLE.logNameFor(PlayerModeKind.SHUFFLE))
        assertEquals("notificationIntent", PlayerModeRoute.NOTIFICATION_INTENT.logNameFor(PlayerModeKind.REPEAT))
        assertEquals("compatSetShuffleMode", PlayerModeRoute.COMPAT_SET_MODE.logNameFor(PlayerModeKind.SHUFFLE))
        assertEquals("compatSetRepeatMode", PlayerModeRoute.COMPAT_SET_MODE.logNameFor(PlayerModeKind.REPEAT))
    }

    @Test
    fun `標準のSETモードアクションはトグルとして拾わない`() {
        val compat = listOf(
            MediaModeControl.ModeActionEntry("android.support.v4.media.session.action.SET_SHUFFLE_MODE", "シャッフル"),
            MediaModeControl.ModeActionEntry("android.support.v4.media.session.action.SET_REPEAT_MODE", "リピート")
        )
        assertEquals(null, MediaModeControl.findShuffleActionIndex(compat))
        assertEquals(null, MediaModeControl.findRepeatActionIndex(compat))
    }

    @Test
    fun `汎用のトグル系アクション名や表示名でも見つける`() {
        val generic = listOf(
            MediaModeControl.ModeActionEntry("com.example.player.action.TOGGLE_SHUFFLE", ""),
            MediaModeControl.ModeActionEntry("com.example.player.action.REPEAT", "")
        )
        assertEquals(0, MediaModeControl.findShuffleActionIndex(generic))
        assertEquals(1, MediaModeControl.findRepeatActionIndex(generic))
        val byName = listOf(
            MediaModeControl.ModeActionEntry("com.example.action.one", "Shuffle"),
            MediaModeControl.ModeActionEntry("com.example.action.two", "Repeat")
        )
        assertEquals(0, MediaModeControl.findShuffleActionIndex(byName))
        assertEquals(1, MediaModeControl.findRepeatActionIndex(byName))
        // 引数付きの設定系と同じ表示名は誤爆しない
        val setModeWithName = listOf(
            MediaModeControl.ModeActionEntry("com.example.action.SET_SHUFFLE_MODE", "シャッフル")
        )
        assertEquals(null, MediaModeControl.findShuffleActionIndex(setModeWithName))
    }

    @Test
    fun `Apple MusicはcustomActionトグルを優先し、次のフォールバックを持つ`() {
        val plan = MediaModeControl.planPlayerModeSend(
            kind = PlayerModeKind.SHUFFLE,
            entries = appleActions,
            actions = PlaybackBITS_PLAY_PAUSE_SKIP,
            hasNotificationButton = true
        )
        assertEquals(PlayerModeRoute.CUSTOM_ACTION_TOGGLE, plan.route)
        assertEquals(1, plan.customActionIndex)
        assertEquals(PlayerModeRoute.NOTIFICATION_INTENT, plan.fallbackRoute)

        val repeatPlan = MediaModeControl.planPlayerModeSend(
            kind = PlayerModeKind.REPEAT,
            entries = appleActions,
            actions = 0L,
            hasNotificationButton = false
        )
        assertEquals(PlayerModeRoute.CUSTOM_ACTION_TOGGLE, repeatPlan.route)
        assertEquals(2, repeatPlan.customActionIndex)
        assertEquals(PlayerModeRoute.COMPAT_SET_MODE, repeatPlan.fallbackRoute)
    }

    @Test
    fun `customActionsが無い非Apple Musicは対応ビットがあれば従来のcompatを送る`() {
        val plan = MediaModeControl.planPlayerModeSend(
            kind = PlayerModeKind.SHUFFLE,
            entries = emptyList(),
            actions = 1L shl 21,
            hasNotificationButton = false
        )
        assertEquals(PlayerModeRoute.COMPAT_SET_MODE, plan.route)
        assertEquals(null, plan.fallbackRoute)

        val repeatPlan = MediaModeControl.planPlayerModeSend(
            kind = PlayerModeKind.REPEAT,
            entries = emptyList(),
            actions = 1L shl 18,
            hasNotificationButton = true
        )
        assertEquals(PlayerModeRoute.COMPAT_SET_MODE, repeatPlan.route)
        assertEquals(PlayerModeRoute.NOTIFICATION_INTENT, repeatPlan.fallbackRoute)
    }

    @Test
    fun `対応ビットもcustomActionsも無ければ、通知ボタンがあれば通知Intent、無ければ従来のcompat`() {
        val withButton = MediaModeControl.planPlayerModeSend(
            kind = PlayerModeKind.REPEAT,
            entries = emptyList(),
            actions = PlaybackBITS_PLAY_PAUSE_SKIP,
            hasNotificationButton = true
        )
        assertEquals(PlayerModeRoute.NOTIFICATION_INTENT, withButton.route)
        assertEquals(PlayerModeRoute.COMPAT_SET_MODE, withButton.fallbackRoute)

        val withoutButton = MediaModeControl.planPlayerModeSend(
            kind = PlayerModeKind.SHUFFLE,
            entries = emptyList(),
            actions = PlaybackBITS_PLAY_PAUSE_SKIP,
            hasNotificationButton = false
        )
        assertEquals(PlayerModeRoute.COMPAT_SET_MODE, withoutButton.route)
        assertEquals(null, withoutButton.fallbackRoute)
    }

    @Test
    fun `compatルートのアクション名とextrasキーは既存の定数`() {
        assertEquals(
            MediaModeControl.CUSTOM_ACTION_SET_SHUFFLE_MODE,
            MediaModeControl.compatActionName(PlayerModeKind.SHUFFLE)
        )
        assertEquals(
            MediaModeControl.CUSTOM_ACTION_SET_REPEAT_MODE,
            MediaModeControl.compatActionName(PlayerModeKind.REPEAT)
        )
        assertEquals(
            MediaModeControl.ARGUMENT_SHUFFLE_MODE,
            MediaModeControl.compatArgumentKey(PlayerModeKind.SHUFFLE)
        )
        assertEquals(
            MediaModeControl.ARGUMENT_REPEAT_MODE,
            MediaModeControl.compatArgumentKey(PlayerModeKind.REPEAT)
        )
        assertEquals("com.apple.android.music.playback.action.SHUFFLE", MediaModeControl.APPLE_ACTION_SHUFFLE)
        assertEquals("com.apple.android.music.playback.action.REPEAT", MediaModeControl.APPLE_ACTION_REPEAT)
    }

    private companion object {
        // ACTION_PLAY_PAUSE(1<<9) | ACTION_SKIP_TO_PREVIOUS(1<<4) | ACTION_SKIP_TO_NEXT(1<<5) | ACTION_SEEK_TO(1<<8)
        const val PlaybackBITS_PLAY_PAUSE_SKIP = (1L shl 9) or (1L shl 4) or (1L shl 5) or (1L shl 8)
    }
}
