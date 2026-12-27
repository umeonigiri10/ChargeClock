package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.4.0: 浮いている操作カード（編集バー・クイックパネル・タイミング調整など）の
 * 「上下左右へドラッグ移動・勢いよく投げて端へ隠す・つまみで戻す」純粋ロジックのテスト。
 */
class FloatingPanelDismissTest {

    private val density = 2f

    private fun noOvershoot() = FloatingOvershoot()

    // ---- decideFling: 速度（上下左右・優勢軸・弱い勢い） ----

    @Test
    fun `左右上下どの向きの勢いよいフリングもその端へ隠す`() {
        assertEquals(
            FloatingHideEdge.LEFT,
            FloatingPanelDismiss.decideFling(-2400f, 0f, -20f, 0f, noOvershoot(), density, 800f, 1800f)
        )
        assertEquals(
            FloatingHideEdge.RIGHT,
            FloatingPanelDismiss.decideFling(2400f, 0f, 20f, 0f, noOvershoot(), density, 800f, 1800f)
        )
        assertEquals(
            FloatingHideEdge.TOP,
            FloatingPanelDismiss.decideFling(0f, -2400f, 0f, -20f, noOvershoot(), density, 800f, 1800f)
        )
        assertEquals(
            FloatingHideEdge.BOTTOM,
            FloatingPanelDismiss.decideFling(0f, 2400f, 0f, 20f, noOvershoot(), density, 800f, 1800f)
        )
    }

    @Test
    fun `しきい値未満の弱い動きでは隠れない`() {
        // 850dp/s * 2 = 1700px/s 未満、横ドラッグも 25% 未満、端も越えていない。
        assertNull(
            FloatingPanelDismiss.decideFling(600f, 300f, 30f, 10f, noOvershoot(), density, 800f, 1800f)
        )
    }

    @Test
    fun `斜めでも優勢な軸の向きの端へ隠す`() {
        // 横が優勢（|vx| >= |vy|*1.25）
        assertEquals(
            FloatingHideEdge.LEFT,
            FloatingPanelDismiss.decideFling(-2600f, 1000f, -10f, 4f, noOvershoot(), density, 800f, 1800f)
        )
        // 縦が優勢
        assertEquals(
            FloatingHideEdge.BOTTOM,
            FloatingPanelDismiss.decideFling(-1000f, 2600f, -4f, 10f, noOvershoot(), density, 800f, 1800f)
        )
        // 斜め45度に近く優勢軸が決まらないほど速いときは、速度の大きい軸を採る。
        assertEquals(
            FloatingHideEdge.TOP,
            FloatingPanelDismiss.decideFling(1500f, -2000f, 5f, -8f, noOvershoot(), density, 800f, 1800f)
        )
    }

    // ---- decideFling: 端を越える引っ張り ----

    @Test
    fun `画面端を越えて十分に引っ張るとその端へ隠す`() {
        // EDGE_PULL_DP=28dp * density 2 = 56px
        assertEquals(
            FloatingHideEdge.TOP,
            FloatingPanelDismiss.decideFling(0f, 0f, 0f, -10f, FloatingOvershoot(top = 60f), density, 800f, 1800f)
        )
        assertEquals(
            FloatingHideEdge.BOTTOM,
            FloatingPanelDismiss.decideFling(0f, 0f, 0f, 10f, FloatingOvershoot(bottom = 60f), density, 800f, 1800f)
        )
        assertEquals(
            FloatingHideEdge.LEFT,
            FloatingPanelDismiss.decideFling(0f, 0f, -10f, 0f, FloatingOvershoot(left = 60f), density, 800f, 1800f)
        )
        assertEquals(
            FloatingHideEdge.RIGHT,
            FloatingPanelDismiss.decideFling(0f, 0f, 10f, 0f, FloatingOvershoot(right = 60f), density, 800f, 1800f)
        )
        // しきい値（56px）に届かない引っ張りは隠さない。
        assertNull(
            FloatingPanelDismiss.decideFling(0f, 0f, 0f, -10f, FloatingOvershoot(top = 50f), density, 800f, 1800f)
        )
    }

    // ---- decideFling: 横ドラッグの距離・縦は勢い必須 ----

    @Test
    fun `勢いが弱くても横に画面幅の一定割合以上ドラッグしたら左右へ隠す`() {
        // screenWidth 800 * 0.25 = 200px（最小 64dp*2=128px より大きい）
        assertEquals(
            FloatingHideEdge.LEFT,
            FloatingPanelDismiss.decideFling(0f, 0f, -220f, 10f, noOvershoot(), density, 800f, 1800f)
        )
        assertEquals(
            FloatingHideEdge.RIGHT,
            FloatingPanelDismiss.decideFling(0f, 0f, 220f, -10f, noOvershoot(), density, 800f, 1800f)
        )
        // 足りない距離は隠さない。
        assertNull(
            FloatingPanelDismiss.decideFling(0f, 0f, 150f, 0f, noOvershoot(), density, 800f, 1800f)
        )
    }

    @Test
    fun `縦へゆっくり中ほどまで動かしただけでは隠れない`() {
        // 速度なし・端を越えていない縦ドラッグは、距離が大きくても位置決めとして扱う。
        assertNull(
            FloatingPanelDismiss.decideFling(0f, 0f, 0f, -500f, noOvershoot(), density, 800f, 1800f)
        )
        assertNull(
            FloatingPanelDismiss.decideFling(0f, 0f, 20f, 600f, noOvershoot(), density, 800f, 1800f)
        )
    }

    // ---- クランプ・ゴムバンド・はみ出し ----

    @Test
    fun `クランプはクランプ範囲の中に収める`() {
        val bounds = FloatingBounds(minLeft = 10f, minTop = 20f, maxLeft = 100f, maxTop = 200f)
        assertEquals(10f to 20f, FloatingPanelDismiss.clampPosition(-50f, -80f, bounds))
        assertEquals(100f to 200f, FloatingPanelDismiss.clampPosition(300f, 400f, bounds))
        assertEquals(42f to 80f, FloatingPanelDismiss.clampPosition(42f, 80f, bounds))
        // パネルが画面より大きいなどで範囲が逆転していても min 側に収める。
        val inverted = FloatingBounds(minLeft = 50f, minTop = 60f, maxLeft = 10f, maxTop = 20f)
        assertEquals(50f to 60f, FloatingPanelDismiss.clampPosition(0f, 0f, inverted))
    }

    @Test
    fun `ドラッグ中は端を越えたぶんをゴムバンドで縮めて追従させる`() {
        val bounds = FloatingBounds(minLeft = 0f, minTop = 0f, maxLeft = 100f, maxTop = 100f)
        val (left, top) = FloatingPanelDismiss.dragPosition(-40f, 140f, bounds)
        assertEquals(-40f * FloatingPanelDismiss.RUBBER_BAND, left, 0.001f)
        assertEquals(100f + 40f * FloatingPanelDismiss.RUBBER_BAND, top, 0.001f)
        // 範囲内はそのまま。
        assertEquals(30f to 60f, FloatingPanelDismiss.dragPosition(30f, 60f, bounds))
    }

    @Test
    fun `はみ出し量を各辺ごとに返す`() {
        val bounds = FloatingBounds(minLeft = 10f, minTop = 20f, maxLeft = 100f, maxTop = 200f)
        val os = FloatingPanelDismiss.overshoot(rawLeft = -5f, rawTop = 230f, bounds = bounds)
        assertEquals(15f, os.left, 0.001f)
        assertEquals(0f, os.right, 0.001f)
        assertEquals(0f, os.top, 0.001f)
        assertEquals(30f, os.bottom, 0.001f)
        val none = FloatingPanelDismiss.overshoot(rawLeft = 50f, rawTop = 80f, bounds = bounds)
        assertEquals(0f, none.left + none.right + none.top + none.bottom, 0.001f)
    }

    // ---- 隠す位置・つまみ・再表示 ----

    @Test
    fun `隠す位置は投げた端の画面外になる`() {
        val margin = 24f
        val (l1, t1) = FloatingPanelDismiss.hiddenPosition(
            FloatingHideEdge.LEFT, 30f, 200f, 300f, 100f, 800f, 1800f, margin
        )
        assertEquals(-300f - margin, l1, 0.001f)
        assertEquals(200f, t1, 0.001f)

        val (l2, t2) = FloatingPanelDismiss.hiddenPosition(
            FloatingHideEdge.RIGHT, 30f, 200f, 300f, 100f, 800f, 1800f, margin
        )
        assertEquals(800f + margin, l2, 0.001f)
        assertEquals(200f, t2, 0.001f)

        val (l3, t3) = FloatingPanelDismiss.hiddenPosition(
            FloatingHideEdge.TOP, 30f, 200f, 300f, 100f, 800f, 1800f, margin
        )
        assertEquals(30f, l3, 0.001f)
        assertEquals(-100f - margin, t3, 0.001f)

        val (l4, t4) = FloatingPanelDismiss.hiddenPosition(
            FloatingHideEdge.BOTTOM, 30f, 200f, 300f, 100f, 800f, 1800f, margin
        )
        assertEquals(30f, l4, 0.001f)
        assertEquals(1800f + margin, t4, 0.001f)
    }

    @Test
    fun `つまみは隠れた側の画面端の安全領域内に収まり上部はインカメを避ける`() {
        // 画面 360x780、安全領域は上 40（インカメ・ステータスバー）・下 24（ジェスチャーバー）
        val w = 360f
        val h = 780f
        val safeTop = 40f
        val safeBottom = 24f
        val inset = 4f
        val long = 48f
        val thick = 28f

        val top = FloatingPanelDismiss.handleRect(
            FloatingHideEdge.TOP, anchorX = 180f, anchorY = 100f,
            handleLong = long, handleThick = thick,
            screenWidth = w, screenHeight = h,
            safeLeft = 0f, safeTop = safeTop, safeRight = 0f, safeBottom = safeBottom, inset = inset
        )
        assertEquals(safeTop + inset, top.top, 0.001f) // インカメ領域より下
        assertTrue(top.top >= safeTop)
        assertEquals(180f - long / 2f, top.left, 0.001f)
        assertEquals(long, top.width, 0.001f)
        assertEquals(thick, top.height, 0.001f)

        // 端に寄りすぎた基準位置は画面内へクランプする。
        val clampedLeft = FloatingPanelDismiss.handleRect(
            FloatingHideEdge.TOP, anchorX = -100f, anchorY = 100f,
            handleLong = long, handleThick = thick,
            screenWidth = w, screenHeight = h,
            safeLeft = 0f, safeTop = safeTop, safeRight = 0f, safeBottom = safeBottom, inset = inset
        )
        assertEquals(inset, clampedLeft.left, 0.001f)
        val clampedRight = FloatingPanelDismiss.handleRect(
            FloatingHideEdge.TOP, anchorX = 2000f, anchorY = 100f,
            handleLong = long, handleThick = thick,
            screenWidth = w, screenHeight = h,
            safeLeft = 0f, safeTop = safeTop, safeRight = 0f, safeBottom = safeBottom, inset = inset
        )
        assertEquals(w - inset - long, clampedRight.left, 0.001f)

        val left = FloatingPanelDismiss.handleRect(
            FloatingHideEdge.LEFT, anchorX = 100f, anchorY = 10f,
            handleLong = long, handleThick = thick,
            screenWidth = w, screenHeight = h,
            safeLeft = 0f, safeTop = safeTop, safeRight = 0f, safeBottom = safeBottom, inset = inset
        )
        assertEquals(inset, left.left, 0.001f)
        assertEquals(safeTop + inset, left.top, 0.001f) // 上端へクランプされても安全領域内
        assertEquals(thick, left.width, 0.001f)
        assertEquals(long, left.height, 0.001f)

        val right = FloatingPanelDismiss.handleRect(
            FloatingHideEdge.RIGHT, anchorX = 100f, anchorY = 400f,
            handleLong = long, handleThick = thick,
            screenWidth = w, screenHeight = h,
            safeLeft = 0f, safeTop = safeTop, safeRight = 0f, safeBottom = safeBottom, inset = inset
        )
        assertEquals(w - inset - thick, right.left, 0.001f)
        assertEquals(400f - long / 2f, right.top, 0.001f)

        val bottom = FloatingPanelDismiss.handleRect(
            FloatingHideEdge.BOTTOM, anchorX = 180f, anchorY = 770f,
            handleLong = long, handleThick = thick,
            screenWidth = w, screenHeight = h,
            safeLeft = 0f, safeTop = safeTop, safeRight = 0f, safeBottom = safeBottom, inset = inset
        )
        assertEquals(h - safeBottom - inset - thick, bottom.top, 0.001f)
        assertEquals(thick, bottom.height, 0.001f)
    }

    @Test
    fun `複数カードのつまみが重ならないよう割合の位置にも置ける`() {
        val rectA = FloatingPanelDismiss.handleRect(
            FloatingHideEdge.TOP, anchorX = 180f, anchorY = 100f,
            handleLong = 48f, handleThick = 28f,
            screenWidth = 360f, screenHeight = 780f,
            safeLeft = 0f, safeTop = 40f, safeRight = 0f, safeBottom = 24f, inset = 4f,
            crossFraction = 0.75f
        )
        val rectB = FloatingPanelDismiss.handleRect(
            FloatingHideEdge.TOP, anchorX = 180f, anchorY = 150f,
            handleLong = 48f, handleThick = 28f,
            screenWidth = 360f, screenHeight = 780f,
            safeLeft = 0f, safeTop = 40f, safeRight = 0f, safeBottom = 24f, inset = 4f
        )
        assertEquals(4f + (356f - 4f - 48f) * 0.75f, rectA.left, 0.001f)
        assertTrue(rectA.left > rectB.left + 40f)
    }

    @Test
    fun `内側へのスワイプで再表示と判定する`() {
        val threshold = 16f
        // 上に隠れたつまみは下（内側）へスワイプ
        assertTrue(FloatingPanelDismiss.shouldRestoreBySwipe(FloatingHideEdge.TOP, 0f, 20f, threshold))
        assertFalse(FloatingPanelDismiss.shouldRestoreBySwipe(FloatingHideEdge.TOP, 0f, -20f, threshold))
        // 下に隠れたつまみは上へ
        assertTrue(FloatingPanelDismiss.shouldRestoreBySwipe(FloatingHideEdge.BOTTOM, 0f, -20f, threshold))
        assertFalse(FloatingPanelDismiss.shouldRestoreBySwipe(FloatingHideEdge.BOTTOM, 0f, 20f, threshold))
        // 左に隠れたつまみは右へ、右に隠れたつまみは左へ
        assertTrue(FloatingPanelDismiss.shouldRestoreBySwipe(FloatingHideEdge.LEFT, 20f, 0f, threshold))
        assertFalse(FloatingPanelDismiss.shouldRestoreBySwipe(FloatingHideEdge.LEFT, -20f, 0f, threshold))
        assertTrue(FloatingPanelDismiss.shouldRestoreBySwipe(FloatingHideEdge.RIGHT, -20f, 0f, threshold))
        assertFalse(FloatingPanelDismiss.shouldRestoreBySwipe(FloatingHideEdge.RIGHT, 20f, 0f, threshold))
        // しきい値未満は戻さない
        assertFalse(FloatingPanelDismiss.shouldRestoreBySwipe(FloatingHideEdge.TOP, 0f, 8f, threshold))
    }

    @Test
    fun `内側の向きは隠れた端の反対向き`() {
        assertEquals(1f to 0f, FloatingPanelDismiss.inwardDirection(FloatingHideEdge.LEFT))
        assertEquals(-1f to 0f, FloatingPanelDismiss.inwardDirection(FloatingHideEdge.RIGHT))
        assertEquals(0f to 1f, FloatingPanelDismiss.inwardDirection(FloatingHideEdge.TOP))
        assertEquals(0f to -1f, FloatingPanelDismiss.inwardDirection(FloatingHideEdge.BOTTOM))
    }

    // ---- 表示状態の遷移（投げて隠す → つまみで戻す → リセット） ----

    @Test
    fun `投げた端を覚えて再表示とリセットで必ず表示に戻る`() {
        var visibility = FloatingPanelVisibility()
        assertFalse(visibility.isHidden)

        visibility = visibility.flingTo(FloatingHideEdge.TOP)
        assertTrue(visibility.isHidden)
        assertEquals(FloatingHideEdge.TOP, visibility.hiddenEdge)

        // つまみのタップ／内側スワイプで再表示
        visibility = visibility.reveal()
        assertFalse(visibility.isHidden)
        assertNull(visibility.hiddenEdge)

        // どこかの端へ隠しても、編集モード終了などのリセットで必ず表示へ
        visibility = visibility.flingTo(FloatingHideEdge.RIGHT)
        assertTrue(visibility.isHidden)
        visibility = visibility.reset()
        assertFalse(visibility.isHidden)
        assertNull(visibility.hiddenEdge)
    }

    // ---- v2.4.1: つまみのドラッグ（端に沿った位置移動 vs 内側への復元スワイプ） ----

    @Test
    fun `つまみのドラッグは優勢軸が内側なら復元スワイプ、それ以外は位置移動と判定する`() {
        // 上端のつまみ: 下（内側）へ強く引けば復元、横へ引けば移動
        assertEquals(FloatingHandleDragMode.RESTORE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.TOP, 0f, 30f))
        assertEquals(FloatingHandleDragMode.RESTORE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.TOP, 5f, 30f))
        assertEquals(FloatingHandleDragMode.MOVE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.TOP, 40f, 5f))
        // 斜め45度に近い（優勢軸が決まらない）ときは誤復元を避けて移動
        assertEquals(FloatingHandleDragMode.MOVE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.TOP, 20f, 20f))
        // 外側へ引いただけでは復元しない
        assertEquals(FloatingHandleDragMode.MOVE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.TOP, 0f, -40f))

        // 下端のつまみ: 上（内側）へ引けば復元、横へ引けば移動
        assertEquals(FloatingHandleDragMode.RESTORE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.BOTTOM, 0f, -30f))
        assertEquals(FloatingHandleDragMode.MOVE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.BOTTOM, 30f, -5f))
        assertEquals(FloatingHandleDragMode.MOVE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.BOTTOM, 0f, 30f))

        // 左端のつまみ: 右（内側）へ引けば復元、縦へ引けば移動
        assertEquals(FloatingHandleDragMode.RESTORE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.LEFT, 30f, 0f))
        assertEquals(FloatingHandleDragMode.RESTORE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.LEFT, 30f, 5f))
        assertEquals(FloatingHandleDragMode.MOVE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.LEFT, 5f, 40f))
        assertEquals(FloatingHandleDragMode.MOVE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.LEFT, 20f, 20f))

        // 右端のつまみ: 左（内側）へ引けば復元、縦へ引けば移動
        assertEquals(FloatingHandleDragMode.RESTORE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.RIGHT, -30f, 0f))
        assertEquals(FloatingHandleDragMode.MOVE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.RIGHT, -5f, 30f))
        assertEquals(FloatingHandleDragMode.MOVE, FloatingPanelDismiss.decideHandleDragMode(FloatingHideEdge.RIGHT, 30f, 0f))
    }

    @Test
    fun `端に沿う移動量は上下端なら横、左右端なら縦`() {
        assertEquals(12f, FloatingPanelDismiss.handleAlongDelta(FloatingHideEdge.TOP, 12f, 99f), 0.001f)
        assertEquals(-7f, FloatingPanelDismiss.handleAlongDelta(FloatingHideEdge.BOTTOM, -7f, 99f), 0.001f)
        assertEquals(15f, FloatingPanelDismiss.handleAlongDelta(FloatingHideEdge.LEFT, 99f, 15f), 0.001f)
        assertEquals(-3f, FloatingPanelDismiss.handleAlongDelta(FloatingHideEdge.RIGHT, 99f, -3f), 0.001f)
        assertTrue(FloatingHideEdge.TOP.handleSlidesHorizontally())
        assertTrue(FloatingHideEdge.BOTTOM.handleSlidesHorizontally())
        assertTrue(!FloatingHideEdge.LEFT.handleSlidesHorizontally())
        assertTrue(!FloatingHideEdge.RIGHT.handleSlidesHorizontally())
    }

    @Test
    fun `つまみを端に沿って動かすと安全領域の内側へクランプされる`() {
        // 画面 360x780、安全領域は上 40・下 24、inset 4、つまみの長辺 48
        val common = arrayOf(360f, 780f, 0f, 40f, 0f, 24f, 4f)
        fun moved(edge: FloatingHideEdge, current: Float, delta: Float): Float =
            FloatingPanelDismiss.movedHandleCenter(
                edge = edge, currentCenter = current, alongDelta = delta, handleLong = 48f,
                screenWidth = common[0], screenHeight = common[1],
                safeLeft = common[2], safeTop = common[3], safeRight = common[4], safeBottom = common[5],
                inset = common[6]
            )
        // 上端のつまみは横に動く: 中心の範囲は [4+24, 360-4-24] = [28, 332]
        assertEquals(180f + 50f, moved(FloatingHideEdge.TOP, 180f, 50f), 0.001f)
        assertEquals(332f, moved(FloatingHideEdge.TOP, 180f, 500f), 0.001f)
        assertEquals(28f, moved(FloatingHideEdge.TOP, 180f, -500f), 0.001f)
        // 下端も横、範囲は同じ
        assertEquals(332f, moved(FloatingHideEdge.BOTTOM, 100f, 1000f), 0.001f)
        // 左端のつまみは縦に動く: 中心の範囲は [40+4+24, 780-24-4-24] = [68, 728]
        assertEquals(400f + 30f, moved(FloatingHideEdge.LEFT, 400f, 30f), 0.001f)
        assertEquals(728f, moved(FloatingHideEdge.LEFT, 400f, 1000f), 0.001f)
        assertEquals(68f, moved(FloatingHideEdge.LEFT, 400f, -1000f), 0.001f)
        assertEquals(68f, moved(FloatingHideEdge.RIGHT, 300f, -1000f), 0.001f)
    }

    @Test
    fun `つまみの矩形は移動した中心の位置に置かれ画面外へはみ出さない`() {
        // 上端: 中心 x=200 に置く → left=200-24=176、top=safeTop+inset=44
        val top = FloatingPanelDismiss.handleRect(
            FloatingHideEdge.TOP, anchorX = 60f, anchorY = 100f,
            handleLong = 48f, handleThick = 28f,
            screenWidth = 360f, screenHeight = 780f,
            safeLeft = 0f, safeTop = 40f, safeRight = 0f, safeBottom = 24f, inset = 4f,
            crossCenter = 200f
        )
        assertEquals(176f, top.left, 0.001f)
        assertEquals(44f, top.top, 0.001f)
        // 範囲外の中心は端へクランプ
        val topClamped = FloatingPanelDismiss.handleRect(
            FloatingHideEdge.TOP, anchorX = 60f, anchorY = 100f,
            handleLong = 48f, handleThick = 28f,
            screenWidth = 360f, screenHeight = 780f,
            safeLeft = 0f, safeTop = 40f, safeRight = 0f, safeBottom = 24f, inset = 4f,
            crossCenter = 9999f
        )
        assertEquals(360f - 4f - 48f, topClamped.left, 0.001f)
        // 右端: 中心 y=300 → top=300-24=276、left=360-4-28=328
        val right = FloatingPanelDismiss.handleRect(
            FloatingHideEdge.RIGHT, anchorX = 100f, anchorY = 100f,
            handleLong = 48f, handleThick = 28f,
            screenWidth = 360f, screenHeight = 780f,
            safeLeft = 0f, safeTop = 40f, safeRight = 0f, safeBottom = 24f, inset = 4f,
            crossCenter = 300f
        )
        assertEquals(328f, right.left, 0.001f)
        assertEquals(276f, right.top, 0.001f)
        assertEquals(48f, right.height, 0.001f)
        // crossCenter は crossFraction より優先される
        val priority = FloatingPanelDismiss.handleRect(
            FloatingHideEdge.TOP, anchorX = 60f, anchorY = 100f,
            handleLong = 48f, handleThick = 28f,
            screenWidth = 360f, screenHeight = 780f,
            safeLeft = 0f, safeTop = 40f, safeRight = 0f, safeBottom = 24f, inset = 4f,
            crossFraction = 0.75f, crossCenter = 100f
        )
        assertEquals(100f - 24f, priority.left, 0.001f)
    }

    @Test
    fun `動かしたつまみの位置は再表示して同じ端へ再度投げても覚えていてリセットで消える`() {
        var visibility = FloatingPanelVisibility()
        visibility = visibility.flingTo(FloatingHideEdge.TOP)
        visibility = visibility.moveHandle(FloatingHideEdge.TOP, 280f)
        assertEquals(280f, visibility.handleCenterFor(FloatingHideEdge.TOP)!!, 0.001f)
        // 再表示しても覚えたまま
        visibility = visibility.reveal()
        assertFalse(visibility.isHidden)
        assertEquals(280f, visibility.handleCenterFor(FloatingHideEdge.TOP)!!, 0.001f)
        // 同じ端へ再度投げても覚えた位置
        visibility = visibility.flingTo(FloatingHideEdge.TOP)
        assertEquals(280f, visibility.handleCenterFor(FloatingHideEdge.TOP)!!, 0.001f)
        // 別の端にはまだ位置がない（初期位置のまま）
        assertNull(visibility.handleCenterFor(FloatingHideEdge.LEFT))
        // リセットで消える
        visibility = visibility.reset()
        assertNull(visibility.handleCenterFor(FloatingHideEdge.TOP))
    }
}
