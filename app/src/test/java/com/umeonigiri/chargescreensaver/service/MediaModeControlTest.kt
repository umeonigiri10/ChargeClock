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
    fun `v2521 通知ボタンがあればApple Musicでも通知PendingIntentが最優先で次にcustomActionとcompat`() {
        val plan = MediaModeControl.planPlayerModeSend(
            kind = PlayerModeKind.SHUFFLE,
            entries = appleActions,
            actions = PlaybackBITS_PLAY_PAUSE_SKIP,
            hasNotificationButton = true
        )
        assertEquals(PlayerModeRoute.NOTIFICATION_INTENT, plan.route)
        assertEquals(1, plan.customActionIndex)
        assertEquals(
            listOf(
                PlayerModeRoute.NOTIFICATION_INTENT,
                PlayerModeRoute.CUSTOM_ACTION_TOGGLE,
                PlayerModeRoute.COMPAT_SET_MODE
            ),
            plan.routesInOrder
        )

        val repeatPlan = MediaModeControl.planPlayerModeSend(
            kind = PlayerModeKind.REPEAT,
            entries = appleActions,
            actions = PlaybackBITS_PLAY_PAUSE_SKIP,
            hasNotificationButton = true
        )
        assertEquals(PlayerModeRoute.NOTIFICATION_INTENT, repeatPlan.route)
        assertEquals(2, repeatPlan.customActionIndex)
        assertEquals(
            listOf(
                PlayerModeRoute.NOTIFICATION_INTENT,
                PlayerModeRoute.CUSTOM_ACTION_TOGGLE,
                PlayerModeRoute.COMPAT_SET_MODE
            ),
            repeatPlan.routesInOrder
        )
    }

    @Test
    fun `v2521 通知ボタンが無ければcustomActionトグルが先頭でフォールバックはcompat`() {
        val repeatPlan = MediaModeControl.planPlayerModeSend(
            kind = PlayerModeKind.REPEAT,
            entries = appleActions,
            actions = 0L,
            hasNotificationButton = false
        )
        assertEquals(PlayerModeRoute.CUSTOM_ACTION_TOGGLE, repeatPlan.route)
        assertEquals(2, repeatPlan.customActionIndex)
        assertEquals(
            listOf(PlayerModeRoute.CUSTOM_ACTION_TOGGLE, PlayerModeRoute.COMPAT_SET_MODE),
            repeatPlan.routesInOrder
        )
    }

    @Test
    fun `v2521 customActionsが無いアプリは通知ボタンがあれば通知Intentだけが先頭で次にcompat`() {
        val plan = MediaModeControl.planPlayerModeSend(
            kind = PlayerModeKind.SHUFFLE,
            entries = emptyList(),
            actions = 1L shl 21,
            hasNotificationButton = true
        )
        assertEquals(PlayerModeRoute.NOTIFICATION_INTENT, plan.route)
        assertEquals(null, plan.customActionIndex)
        assertEquals(
            listOf(PlayerModeRoute.NOTIFICATION_INTENT, PlayerModeRoute.COMPAT_SET_MODE),
            plan.routesInOrder
        )
    }

    @Test
    fun `v2521 通知ボタンもcustomActionsも無ければ対応ビットの有無にかかわらず従来のcompat`() {
        val shuffle = MediaModeControl.planPlayerModeSend(
            kind = PlayerModeKind.SHUFFLE,
            entries = emptyList(),
            actions = 1L shl 21,
            hasNotificationButton = false
        )
        assertEquals(PlayerModeRoute.COMPAT_SET_MODE, shuffle.route)
        assertEquals(listOf(PlayerModeRoute.COMPAT_SET_MODE), shuffle.routesInOrder)

        val repeatUnsupported = MediaModeControl.planPlayerModeSend(
            kind = PlayerModeKind.REPEAT,
            entries = emptyList(),
            actions = PlaybackBITS_PLAY_PAUSE_SKIP,
            hasNotificationButton = false
        )
        assertEquals(PlayerModeRoute.COMPAT_SET_MODE, repeatUnsupported.route)
        assertTrue(repeatUnsupported.fallbackRoutes.isEmpty())
    }

    // ---- v2.5.21: 通知ボタンの title / icon 名からの判定 ----

    @Test
    fun `v2521 通知ボタンのtitleからシャッフルとリピートを判定する`() {
        assertEquals(PlayerModeKind.SHUFFLE, MediaModeControl.modeKindFromButtonTitle("シャッフル"))
        assertEquals(PlayerModeKind.SHUFFLE, MediaModeControl.modeKindFromButtonTitle("Shuffle"))
        assertEquals(PlayerModeKind.SHUFFLE, MediaModeControl.modeKindFromButtonTitle(" シャッフル再生 "))
        assertEquals(PlayerModeKind.REPEAT, MediaModeControl.modeKindFromButtonTitle("リピート"))
        assertEquals(PlayerModeKind.REPEAT, MediaModeControl.modeKindFromButtonTitle("Repeat"))
        assertEquals(PlayerModeKind.REPEAT, MediaModeControl.modeKindFromButtonTitle("Repeat all"))
        assertEquals(PlayerModeKind.REPEAT, MediaModeControl.modeKindFromButtonTitle("繰り返し"))
        assertEquals(null, MediaModeControl.modeKindFromButtonTitle("一時停止"))
        assertEquals(null, MediaModeControl.modeKindFromButtonTitle("再生"))
        assertEquals(null, MediaModeControl.modeKindFromButtonTitle(""))
    }

    @Test
    fun `v2521 titleが無ければiconリソース名で判定しtitleを優先する`() {
        assertEquals(PlayerModeKind.SHUFFLE, MediaModeControl.modeKindFromIconName("ic_media_shuffle"))
        assertEquals(PlayerModeKind.SHUFFLE, MediaModeControl.modeKindFromIconName("shuffle_on"))
        assertEquals(PlayerModeKind.REPEAT, MediaModeControl.modeKindFromIconName("ic_repeat"))
        assertEquals(PlayerModeKind.REPEAT, MediaModeControl.modeKindFromIconName("ic_loop_all"))
        assertEquals(null, MediaModeControl.modeKindFromIconName("ic_play_arrow"))
        assertEquals(null, MediaModeControl.modeKindFromIconName(""))
        // title で判定できれば icon 名を見ない
        assertEquals(
            PlayerModeKind.REPEAT,
            MediaModeControl.modeKindFromButton("リピート", "ic_media_shuffle")
        )
        assertEquals(
            PlayerModeKind.SHUFFLE,
            MediaModeControl.modeKindFromButton("", "ic_media_shuffle")
        )
        // title が独自の言葉（シャッフルとも再生・一時停止とも一致しない）でも icon 名で拾う
        assertEquals(
            PlayerModeKind.SHUFFLE,
            MediaModeControl.modeKindFromButton("曲を混ぜる", "ic_media_shuffle")
        )
    }

    // ---- v2.5.22: 実状態（customAction の icon リソース名・Apple Music 既知ID）の判定 ----

    @Test
    fun `v2522 シャッフルの実状態をアイコンリソース名から判定する`() {
        assertEquals(ShuffleActualState.ON, MediaModeControl.shuffleStateFromIconName("shuffle_on"))
        assertEquals(ShuffleActualState.ON, MediaModeControl.shuffleStateFromIconName("ic_media_shuffle_active"))
        assertEquals(ShuffleActualState.ON, MediaModeControl.shuffleStateFromIconName("ic_shuffle_selected"))
        assertEquals(ShuffleActualState.ON, MediaModeControl.shuffleStateFromIconName("shuffle_enabled"))
        assertEquals(ShuffleActualState.OFF, MediaModeControl.shuffleStateFromIconName("shuffle_off"))
        assertEquals(ShuffleActualState.OFF, MediaModeControl.shuffleStateFromIconName("ic_shuffle_inactive"))
        assertEquals(ShuffleActualState.OFF, MediaModeControl.shuffleStateFromIconName("shuffle_disabled"))
        assertEquals(ShuffleActualState.OFF, MediaModeControl.shuffleStateFromIconName("shuffle_normal"))
        assertEquals(ShuffleActualState.UNKNOWN, MediaModeControl.shuffleStateFromIconName("ic_media_shuffle"))
        assertEquals(ShuffleActualState.UNKNOWN, MediaModeControl.shuffleStateFromIconName("shuffle_on_off"))
        assertEquals(ShuffleActualState.UNKNOWN, MediaModeControl.shuffleStateFromIconName("ic_repeat_on"))
        assertEquals(ShuffleActualState.UNKNOWN, MediaModeControl.shuffleStateFromIconName(""))
    }

    @Test
    fun `v2522 リピートの実状態をアイコンリソース名から判定する`() {
        assertEquals(RepeatActualState.OFF, MediaModeControl.repeatStateFromIconName("repeat_off"))
        assertEquals(RepeatActualState.OFF, MediaModeControl.repeatStateFromIconName("ic_repeat_inactive"))
        assertEquals(RepeatActualState.ALL, MediaModeControl.repeatStateFromIconName("repeat_all"))
        assertEquals(RepeatActualState.ALL, MediaModeControl.repeatStateFromIconName("repeat_on"))
        assertEquals(RepeatActualState.ALL, MediaModeControl.repeatStateFromIconName("ic_loop_all"))
        assertEquals(RepeatActualState.ALL, MediaModeControl.repeatStateFromIconName("repeat_enabled"))
        assertEquals(RepeatActualState.ONE, MediaModeControl.repeatStateFromIconName("repeat_one"))
        assertEquals(RepeatActualState.ONE, MediaModeControl.repeatStateFromIconName("loop_one"))
        assertEquals(RepeatActualState.ONE, MediaModeControl.repeatStateFromIconName("repeat_one_on"))
        assertEquals(RepeatActualState.UNKNOWN, MediaModeControl.repeatStateFromIconName("ic_repeat"))
        assertEquals(RepeatActualState.UNKNOWN, MediaModeControl.repeatStateFromIconName("ic_play_arrow"))
        assertEquals(RepeatActualState.UNKNOWN, MediaModeControl.repeatStateFromIconName(""))
    }

    @Test
    fun `v2522 Apple Musicの既知アイコンIDでシャッフルのONとOFFをフォールバック判定する`() {
        // 2026-12-30 の実機診断＋本人確認で確定した対応（0x7F0806F0 = ON / 0x7F0806EF = OFF）。
        assertEquals(0x7F0806F0, MediaModeControl.APPLE_KNOWN_SHUFFLE_ON_ICON_ID)
        assertEquals(0x7F0806EF, MediaModeControl.APPLE_KNOWN_SHUFFLE_OFF_ICON_ID)
        assertEquals("0x7F0806F0", MediaModeControl.iconIdHex(MediaModeControl.APPLE_KNOWN_SHUFFLE_ON_ICON_ID))
        assertEquals("0x7F0806EF", MediaModeControl.iconIdHex(MediaModeControl.APPLE_KNOWN_SHUFFLE_OFF_ICON_ID))
        assertEquals("ON", MediaModeControl.shuffleActualLabel(ShuffleActualState.ON))
        assertEquals("OFF", MediaModeControl.shuffleActualLabel(ShuffleActualState.OFF))
        assertEquals("不明", MediaModeControl.shuffleActualLabel(ShuffleActualState.UNKNOWN))
        assertEquals("ALL", MediaModeControl.repeatActualLabel(RepeatActualState.ALL))
        assertEquals("ONE", MediaModeControl.repeatActualLabel(RepeatActualState.ONE))
        assertEquals("OFF", MediaModeControl.repeatActualLabel(RepeatActualState.OFF))
        assertEquals("不明", MediaModeControl.repeatActualLabel(RepeatActualState.UNKNOWN))

        fun appleShuffleEntry(iconId: Int, iconName: String = "") = listOf(
            MediaModeControl.ModeActionEntry(
                "com.apple.android.music.playback.action.SHUFFLE",
                "シャッフル",
                iconId,
                iconName
            )
        )
        val on = MediaModeControl.resolveShuffleState(appleShuffleEntry(0x7F0806F0), "com.apple.android.music")
        assertEquals(ShuffleActualState.ON, on.state)
        assertTrue(on.evidence.contains("既知ID 0x7F0806F0"))
        val off = MediaModeControl.resolveShuffleState(appleShuffleEntry(0x7F0806EF), "com.apple.android.music")
        assertEquals(ShuffleActualState.OFF, off.state)
        assertTrue(off.evidence.contains("既知ID 0x7F0806EF"))

        // リソース名の判定を最優先する（名前で判定できれば既知IDと違っていても名に従う）。
        val byName = MediaModeControl.resolveShuffleState(
            appleShuffleEntry(0x7F0806EF, "shuffle_on"),
            "com.apple.android.music"
        )
        assertEquals(ShuffleActualState.ON, byName.state)
        assertTrue(byName.evidence.contains("リソース名 shuffle_on"))

        // 未知の名前でも Apple Music なら既知IDへフォールバックする。
        val fallback = MediaModeControl.resolveShuffleState(
            appleShuffleEntry(0x7F0806F0, "abc_ic_x"),
            "com.apple.android.music"
        )
        assertEquals(ShuffleActualState.ON, fallback.state)
        assertTrue(fallback.evidence.contains("既知ID"))

        // 既知IDのフォールバックは Apple Music だけ。他アプリや別IDは不明。
        assertEquals(
            ShuffleActualState.UNKNOWN,
            MediaModeControl.resolveShuffleState(appleShuffleEntry(0x7F0806F0), "com.spotify.music").state
        )
        val unknownId = MediaModeControl.resolveShuffleState(
            appleShuffleEntry(0x12345678),
            "com.apple.android.music"
        )
        assertEquals(ShuffleActualState.UNKNOWN, unknownId.state)
        assertTrue(unknownId.evidence.contains("icon=0x12345678"))
        // customAction 自体が無ければ不明。
        assertEquals(
            ShuffleActualState.UNKNOWN,
            MediaModeControl.resolveShuffleState(emptyList(), "com.apple.android.music").state
        )

        // リピートはリソース名で判定できれば状態が出る。未知の名前は不明（既知IDは持たない）。
        fun appleRepeatEntry(iconId: Int, iconName: String) = listOf(
            MediaModeControl.ModeActionEntry(
                "com.apple.android.music.playback.action.REPEAT",
                "リピート",
                iconId,
                iconName
            )
        )
        val repeatUnknown = MediaModeControl.resolveRepeatState(
            appleRepeatEntry(0x7F0806F1, ""),
            "com.apple.android.music"
        )
        assertEquals(RepeatActualState.UNKNOWN, repeatUnknown.state)
        val repeatAll = MediaModeControl.resolveRepeatState(
            appleRepeatEntry(0x7F0806F1, "repeat_all"),
            "com.apple.android.music"
        )
        assertEquals(RepeatActualState.ALL, repeatAll.state)
        assertTrue(repeatAll.evidence.contains("リソース名 repeat_all"))
    }

    @Test
    fun `v2522 実状態を持つPlayerModeStateはパッケージが一致するときだけそのまま返す`() {
        val state = PlayerModeState(
            packageName = "com.apple.android.music",
            shuffleEnabled = true,
            repeatMode = MediaModeControl.REPEAT_MODE_ONE,
            shuffleActual = ShuffleActualState.ON,
            repeatActual = RepeatActualState.ONE,
            shuffleEvidence = "リソース名 shuffle_on",
            repeatEvidence = "リソース名 repeat_one"
        )
        assertTrue(state.shuffleIsActual)
        assertTrue(state.repeatIsActual)
        assertEquals(ShuffleActualState.ON, state.forPackage("com.apple.android.music").shuffleActual)
        assertEquals("リソース名 shuffle_on", state.forPackage("com.apple.android.music").shuffleEvidence)
        val other = state.forPackage("com.spotify.music")
        assertFalse(other.shuffleIsActual)
        assertFalse(other.repeatIsActual)
        assertEquals(ShuffleActualState.UNKNOWN, other.shuffleActual)
        assertEquals("", other.shuffleEvidence)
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
