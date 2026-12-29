package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.5.8: 本番スクリーンセーバー（DreamService）の傾きセンサー自動回転のテスト。
 *
 *  - 角度 → 向きの分類とヒステリシス（境界帯・上下逆さ・ORIENTATION_UNKNOWN）
 *  - デバウンス（同じ向きが一定時間続いたときだけ切り替える）
 *  - 手動選択との共存（手動の向きを守り、端末が明確に動いたら自動へ戻る）
 */
class DreamAutoRotationTest {

    private val left = DreamDeviceOrientation.LEFT_EDGE_UP
    private val right = DreamDeviceOrientation.RIGHT_EDGE_UP
    private val portrait = DreamDeviceOrientation.PORTRAIT

    // ------------------------------------------------------------ 角度の分類

    @Test
    fun `縦付近の角度は縦`() {
        assertEquals(portrait, DreamAutoRotation.classifyAngle(0))
        assertEquals(portrait, DreamAutoRotation.classifyAngle(30))
        assertEquals(portrait, DreamAutoRotation.classifyAngle(330))
        assertEquals(portrait, DreamAutoRotation.classifyAngle(359))
    }

    @Test
    fun `左側が上 90度付近は左が上`() {
        assertEquals(left, DreamAutoRotation.classifyAngle(55))
        assertEquals(left, DreamAutoRotation.classifyAngle(90))
        assertEquals(left, DreamAutoRotation.classifyAngle(125))
    }

    @Test
    fun `右側が上 270度付近は右が上`() {
        assertEquals(right, DreamAutoRotation.classifyAngle(235))
        assertEquals(right, DreamAutoRotation.classifyAngle(270))
        assertEquals(right, DreamAutoRotation.classifyAngle(305))
    }

    @Test
    fun `境界帯と上下逆さと不明は分類しない`() {
        // 縦と横のあいだの境界帯（ヒステリシス）
        assertEquals(null, DreamAutoRotation.classifyAngle(31))
        assertEquals(null, DreamAutoRotation.classifyAngle(54))
        assertEquals(null, DreamAutoRotation.classifyAngle(126))
        assertEquals(null, DreamAutoRotation.classifyAngle(234))
        assertEquals(null, DreamAutoRotation.classifyAngle(306))
        assertEquals(null, DreamAutoRotation.classifyAngle(329))
        // 上下逆さ
        assertEquals(null, DreamAutoRotation.classifyAngle(180))
        // ORIENTATION_UNKNOWN と範囲外
        assertEquals(null, DreamAutoRotation.classifyAngle(-1))
        assertEquals(null, DreamAutoRotation.classifyAngle(360))
    }

    @Test
    fun `向きから描画の回転角は端末の回転を打ち消す向き`() {
        // 左側が上（端末を時計回りに90度）→ 中身は反時計回りに90度（-90）
        assertEquals(0, DreamAutoRotation.rotationDegreesFor(portrait))
        assertEquals(-90, DreamAutoRotation.rotationDegreesFor(left))
        // 右側が上（端末を反時計回りに90度）→ 中身は時計回りに90度（+90）
        assertEquals(90, DreamAutoRotation.rotationDegreesFor(right))
    }

    @Test
    fun `回転角から向きへ戻す`() {
        assertEquals(portrait, DreamAutoRotation.orientationForRotationDegrees(0))
        assertEquals(left, DreamAutoRotation.orientationForRotationDegrees(-90))
        assertEquals(left, DreamAutoRotation.orientationForRotationDegrees(270))
        assertEquals(right, DreamAutoRotation.orientationForRotationDegrees(90))
    }

    // ------------------------------------------------------------ デバウンス

    @Test
    fun `縦で始まり横に倒して一定時間続くと横になる`() {
        val decider = DreamAutoRotationDecider(settleMs = 500L)
        assertEquals(0, decider.rotationDegrees)

        // 横に倒した直後はまだ切り替わらない
        assertEquals(0, decider.onOrientationChanged(90, 1_000L))
        assertEquals(0, decider.onOrientationChanged(90, 1_100L))
        assertEquals(0, decider.onOrientationChanged(90, 1_499L))
        // 500ms 続いたら -90（左側が上）
        assertEquals(-90, decider.onOrientationChanged(90, 1_500L))
        assertEquals(-90, decider.rotationDegrees)
    }

    @Test
    fun `右側が上はプラス90度になる`() {
        val decider = DreamAutoRotationDecider(settleMs = 500L)
        decider.onOrientationChanged(270, 0L)
        assertEquals(90, decider.onOrientationChanged(270, 500L))
    }

    @Test
    fun `一瞬だけ傾いてすぐ戻ったら回転しない`() {
        val decider = DreamAutoRotationDecider(settleMs = 500L)
        decider.onOrientationChanged(90, 0L)
        decider.onOrientationChanged(90, 300L)
        decider.onOrientationChanged(90, 450L)
        // 500ms たつ前に縦へ戻る
        assertEquals(0, decider.onOrientationChanged(5, 480L))
        assertEquals(0, decider.onOrientationChanged(90, 600L))
        assertEquals(0, decider.onOrientationChanged(10, 900L))
        assertEquals(0, decider.rotationDegrees)
    }

    @Test
    fun `境界付近の揺れでは往復しない`() {
        val decider = DreamAutoRotationDecider(settleMs = 500L)
        // まず横（左が上）へ落ち着く
        decider.onOrientationChanged(90, 0L)
        assertEquals(-90, decider.onOrientationChanged(90, 500L))

        // 40度〜50度（境界帯）へ傾けても横のまま
        assertEquals(-90, decider.onOrientationChanged(45, 1_000L))
        assertEquals(-90, decider.onOrientationChanged(40, 1_400L))
        assertEquals(-90, decider.onOrientationChanged(50, 1_900L))
        // 縦付近（30度）まで戻して 500ms 続いたら縦へ
        assertEquals(-90, decider.onOrientationChanged(30, 2_000L))
        assertEquals(0, decider.onOrientationChanged(30, 2_500L))
    }

    @Test
    fun `分類しない角度と不明値では今の向きを維持する`() {
        val decider = DreamAutoRotationDecider(settleMs = 500L)
        decider.onOrientationChanged(90, 0L)
        assertEquals(-90, decider.onOrientationChanged(90, 500L))

        // 上下逆さ
        assertEquals(-90, decider.onOrientationChanged(180, 1_000L))
        assertEquals(-90, decider.onOrientationChanged(180, 2_000L))
        // ORIENTATION_UNKNOWN
        assertEquals(-90, decider.onOrientationChanged(-1, 2_500L))
        assertEquals(-90, decider.onOrientationChanged(-1, 5_000L))
        assertEquals(-90, decider.rotationDegrees)
    }

    @Test
    fun `横から横へ向きが変わるときもデバウンスされる`() {
        val decider = DreamAutoRotationDecider(settleMs = 500L)
        decider.onOrientationChanged(90, 0L)
        assertEquals(-90, decider.onOrientationChanged(90, 500L))

        // 右側が上へ回し始め（途中は境界帯で止まる）
        assertEquals(-90, decider.onOrientationChanged(180, 600L))
        assertEquals(-90, decider.onOrientationChanged(270, 800L))
        assertEquals(-90, decider.onOrientationChanged(270, 1_299L))
        assertEquals(90, decider.onOrientationChanged(270, 1_300L))
    }

    // ------------------------------------------------------------ 手動選択との共存

    @Test
    fun `手動で選んだ向きは端末が同じ傾きのあいだ維持される`() {
        val decider = DreamAutoRotationDecider(settleMs = 500L)
        // 端末は縦のまま
        decider.onOrientationChanged(5, 0L)
        // 手動で横向き（左が上 = -90）を選ぶ
        assertEquals(-90, decider.onManualSelection(-90, 100L))
        // センサーは縦を返し続けるが、引き戻さない
        assertEquals(-90, decider.onOrientationChanged(5, 200L))
        assertEquals(-90, decider.onOrientationChanged(10, 1_000L))
        assertEquals(-90, decider.onOrientationChanged(0, 3_000L))
        assertEquals(-90, decider.rotationDegrees)
    }

    @Test
    fun `手動選択のあと端末が別の向きへ明確に動いたら自動へ戻る`() {
        val decider = DreamAutoRotationDecider(settleMs = 500L)
        decider.onOrientationChanged(5, 0L)
        // 手動で右側が上（+90）を選ぶ（物理は縦）
        assertEquals(90, decider.onManualSelection(90, 100L))
        assertEquals(90, decider.onOrientationChanged(5, 300L))

        // 端末を左側が上（90度）へ倒す → 物理の基準（縦）と別の向きなので、
        // 500ms 続いたら自動で -90 になる
        assertEquals(90, decider.onOrientationChanged(90, 1_000L))
        assertEquals(90, decider.onOrientationChanged(90, 1_499L))
        assertEquals(-90, decider.onOrientationChanged(90, 1_500L))
        // 手動の上書きは外れている
        assertEquals(left, decider.orientation)
    }

    @Test
    fun `手動の上書きを解除すると自動判定に戻る`() {
        val decider = DreamAutoRotationDecider(settleMs = 500L)
        // 端末は縦のまま、手動で左側が上（-90）を選ぶ
        decider.onOrientationChanged(5, 0L)
        assertEquals(-90, decider.onManualSelection(-90, 100L))
        assertEquals(-90, decider.onOrientationChanged(5, 300L))

        // 解除すると、自動の向き（物理どおりの縦 = 0）へ戻る
        decider.clearManualSelection(400L)
        assertEquals(0, decider.onOrientationChanged(5, 500L))
    }

    @Test
    fun `手動の上書きを解除したとき物理が別の向きならデバウンスを経て切り替わる`() {
        val decider = DreamAutoRotationDecider(settleMs = 500L)
        decider.onOrientationChanged(5, 0L)
        assertEquals(-90, decider.onManualSelection(-90, 100L))

        // 手動のまま端末を左側が上（90度）へ倒す。物理の基準（縦）と別なので
        // 500ms 続いた時点で自動へ戻り、その向き（-90）で確定する
        assertEquals(-90, decider.onOrientationChanged(90, 1_000L))
        assertEquals(-90, decider.onOrientationChanged(90, 1_500L))
        assertEquals(left, decider.orientation)

        // 手動で縦を選び直しても、解除すれば自動で確定していた向き（左側が上）へ戻る
        assertEquals(0, decider.onManualSelection(0, 1_600L))
        assertEquals(0, decider.onOrientationChanged(90, 1_700L))
        decider.clearManualSelection(1_800L)
        assertEquals(-90, decider.onOrientationChanged(90, 1_900L))
    }

    @Test
    fun `強制縦は手動も含めて縦へ戻す`() {
        val decider = DreamAutoRotationDecider(settleMs = 500L)
        decider.onOrientationChanged(90, 0L)
        decider.onOrientationChanged(90, 500L)
        assertEquals(-90, decider.rotationDegrees)

        decider.forcePortrait()
        assertEquals(0, decider.rotationDegrees)
        // 同じ物理のままセンサーが来ても、もう一度 500ms 続くまで縦のまま
        assertEquals(0, decider.onOrientationChanged(90, 600L))
        assertEquals(0, decider.onOrientationChanged(90, 1_000L))
        assertEquals(-90, decider.onOrientationChanged(90, 1_100L))
    }

    @Test
    fun `回転角は常に0か90かマイナス90`() {
        val decider = DreamAutoRotationDecider(settleMs = 500L)
        val valid = setOf(0, 90, -90)
        var t = 0L
        for (angle in listOf(0, 45, 90, 135, 180, 270, 315, 359, -1)) {
            t += 600L
            assertTrue(decider.onOrientationChanged(angle, t) in valid)
        }
    }

    // ------------------------------------------------------------ v2.5.9: 加速度センサーの直接購読

    @Test
    fun `加速度ベクトルから縦の角度は0度になる`() {
        // 端末を立てて持ったとき（上向きの y 軸に +g）
        assertEquals(0, DreamAutoRotation.angleFromAcceleration(0f, 9.81f, 0f))
    }

    @Test
    fun `加速度ベクトルから左側が上は90度右側が上は270度になる`() {
        // 左側が上（端末を時計回りに90度）→ 左向きの -x 軸に +g がかかる向き＝ax が負
        assertEquals(90, DreamAutoRotation.angleFromAcceleration(-9.81f, 0f, 0f))
        // 右側が上（端末を反時計回りに90度）
        assertEquals(270, DreamAutoRotation.angleFromAcceleration(9.81f, 0f, 0f))
        // 上下逆さ
        assertEquals(180, DreamAutoRotation.angleFromAcceleration(0f, -9.81f, 0f))
    }

    @Test
    fun `加速度ベクトルから斜め45度は境界帯の角度になる`() {
        val angle = DreamAutoRotation.angleFromAcceleration(-6.94f, 6.94f, 0f)
        assertEquals(45, angle)
        // 45度は境界帯なので分類しない（ヒステリシス）
        assertEquals(null, DreamAutoRotation.classifyAngle(angle))
    }

    @Test
    fun `平らに置いたときとおかしな値は角度を決めない`() {
        // 端末が平ら（z が支配的）→ ORIENTATION_UNKNOWN と同じ -1
        assertEquals(DreamAutoRotation.ANGLE_UNKNOWN, DreamAutoRotation.angleFromAcceleration(0f, 0f, 9.81f))
        assertEquals(-1, DreamAutoRotation.ANGLE_UNKNOWN)
        assertEquals(DreamAutoRotation.ANGLE_UNKNOWN, DreamAutoRotation.angleFromAcceleration(Float.NaN, 9.81f, 0f))
    }

    // ------------------------------------------------------------ v2.5.9: 適用する回転角の判定

    @Test
    fun `横向きを許可していなければセンサーが横でも0度`() {
        assertEquals(
            0,
            DreamAutoRotation.effectiveRotationDegrees(
                sensorDegrees = -90,
                allowLandscape = false,
                windowWidthPx = 1080,
                windowHeightPx = 2400
            )
        )
    }

    @Test
    fun `縦の窓ならセンサーの回転角をそのまま適用する`() {
        assertEquals(
            -90,
            DreamAutoRotation.effectiveRotationDegrees(-90, true, 1080, 2400)
        )
        assertEquals(
            90,
            DreamAutoRotation.effectiveRotationDegrees(90, true, 1080, 2400)
        )
    }

    @Test
    fun `窓がすでに横長なら二重に回さない`() {
        // OS が窓ごと回して横長になっている場合は 0（中身はそのまま横向きで並ぶ）
        assertEquals(
            0,
            DreamAutoRotation.effectiveRotationDegrees(-90, true, 2400, 1080)
        )
        assertEquals(
            0,
            DreamAutoRotation.effectiveRotationDegrees(90, true, 2400, 1080)
        )
    }

    @Test
    fun `窓の大きさが分からないときはセンサーに従う`() {
        assertEquals(
            -90,
            DreamAutoRotation.effectiveRotationDegrees(-90, true, 0, 0)
        )
        assertEquals(
            90,
            DreamAutoRotation.effectiveRotationDegrees(90, true, Int.MAX_VALUE, 0)
        )
    }

    @Test
    fun `0と90とマイナス90以外のセンサー値は0に丸める`() {
        assertEquals(0, DreamAutoRotation.effectiveRotationDegrees(45, true, 1080, 2400))
        assertEquals(0, DreamAutoRotation.effectiveRotationDegrees(180, true, 1080, 2400))
        assertEquals(0, DreamAutoRotation.effectiveRotationDegrees(0, true, 1080, 2400))
    }

    @Test
    fun `直接購読の角度をデバウンスに通すと500msで回転へ切り替わる`() {
        val decider = DreamAutoRotationDecider(settleMs = 500L)
        // 左側が上になるよう傾けた加速度
        var t = 0L
        assertEquals(0, decider.onOrientationChanged(DreamAutoRotation.angleFromAcceleration(-9.81f, 0f, 0f), t))
        t += 500L
        assertEquals(-90, decider.onOrientationChanged(DreamAutoRotation.angleFromAcceleration(-9.81f, 0f, 0f), t))
        assertEquals(90, decider.lastAngle)
    }
}
