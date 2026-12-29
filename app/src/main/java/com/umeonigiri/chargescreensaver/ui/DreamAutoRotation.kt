package com.umeonigiri.chargescreensaver.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.atan2
import kotlin.math.roundToInt

/**
 * v2.5.8 / v2.5.9: 本番スクリーンセーバー（`DreamService`）のウィンドウは、端末・OS によって
 * 自動回転（`screenOrientation = FULL_SENSOR`）に従わず縦のまま固定される。
 *
 * 依頼：「本番スクリーンセーバー中に縦横回転は自動でできないの？ 今のままだとボタン押さないと
 * 切り替えられない」「疑似スクリーンセーバーだったらできてるんだよね」。
 *
 * そこで端末の傾きセンサーから向きを自前で判定し、縦 / 横（左側が上・右側が上）に合わせて
 * **コンテンツ側を回転**し、同時に縦横レイアウト（2列⇄1列）も切り替える。Android の型を持たない
 * 純粋な判定ロジック（[DreamAutoRotation]・[DreamAutoRotationDecider]）はユニットテストで確かめられる。
 *
 * v2.5.9 の変更点（v2.5.8 が実機で回らなかった原因への対応）:
 *  - 角度の取得元を `OrientationEventListener` 任せにせず、`SensorManager` の加速度センサーを
 *    **直接購読**して、[DreamAutoRotation.angleFromAcceleration]（`OrientationEventListener` と
 *    同じ数式）で角度を求めるようにした（受信回数・センサー有無を診断できるようにもした）。
 *  - 「窓がすでに横向きか」を `LocalConfiguration.orientation` ではなく、ホストが実測した
 *    **窓の px 幅・高さ**（[DreamAutoRotation.effectiveRotationDegrees]）で判定するようにした。
 *    Service の Context で作る ComposeView の `LocalConfiguration` は実際の窓の向きと
 *    食い違うことがあり、横向き扱いになって自動回転が 0° に落ちる余地があった。
 *
 * 角度の約束（Android `OrientationEventListener.onOrientationChanged` のドキュメント）:
 *  - 0°   : 端末の自然な向き（縦）
 *  - 90°  : 端末の**左側が上**（端末を時計回りに 90° 回した）
 *  - 180° : 上下逆さ
 *  - 270° : 端末の**右側が上**（端末を反時計回りに 90° 回した）
 *
 * 描画（Compose の `rotationZ`）は時計回りが正なので、端末の回転を打ち消す向きは
 *  - 左側が上（90°）→ `-90f`（反時計回りに 90°）
 *  - 右側が上（270°）→ `+90f`（時計回りに 90°）
 * になる。
 */
internal enum class DreamDeviceOrientation {
    /** 縦（自然な向き）。 */
    PORTRAIT,

    /** 端末の左側が上（角度 90° 付近）。 */
    LEFT_EDGE_UP,

    /** 端末の右側が上（角度 270° 付近）。 */
    RIGHT_EDGE_UP
}

internal object DreamAutoRotation {

    /** 角度を決められないときの値（`OrientationEventListener.ORIENTATION_UNKNOWN` と同じ -1）。 */
    const val ANGLE_UNKNOWN = -1

    /** 角度 → 向き分類のしきい値（度）。境界には幅を持たせ、机の上の微細な揺れで往復しない。 */
    const val PORTRAIT_MAX_ANGLE = 30
    const val LANDSCAPE_LEFT_MIN_ANGLE = 55
    const val LANDSCAPE_LEFT_MAX_ANGLE = 125
    const val LANDSCAPE_RIGHT_MIN_ANGLE = 235
    const val LANDSCAPE_RIGHT_MAX_ANGLE = 305

    /**
     * 同じ向きがこの時間（ms）続いてから実際に切り替えるデバウンス。
     * 充電台に置いたときの微細な揺れ・机の上での一瞬の傾き・端末を置き直す途中の通過を無視する。
     */
    const val SETTLE_MS = 500L

    /**
     * v2.5.9: 加速度センサーの値（端末座標の x, y, z。静止時は上向きの軸に +g）から
     * 端末の回転角（0..359、決められなければ [ANGLE_UNKNOWN]）を求める。
     *
     * `android.view.OrientationEventListener` の内部と同じ式（平坦に近く z が支配的なときは
     * 角度を決めない）。これにより、OS の `OrientationEventListener` を通さず
     * `SensorManager` を直接購読しても同じ角度が得られる。Android の型を持たない純粋な計算。
     */
    fun angleFromAcceleration(ax: Float, ay: Float, az: Float): Int {
        if (!ax.isFinite() || !ay.isFinite() || !az.isFinite()) return ANGLE_UNKNOWN
        val x = -ax
        val y = -ay
        val z = -az
        val magnitude = x * x + y * y
        // 端末がほぼ平ら（z が支配的）のときは向きを決められない。
        if (magnitude * 4f < z * z) return ANGLE_UNKNOWN
        val oneEightyOverPi = 57.29577957855f
        val angle = atan2(-y, x) * oneEightyOverPi
        var orientation = 90 - angle.roundToInt()
        while (orientation >= 360) orientation -= 360
        while (orientation < 0) orientation += 360
        return orientation
    }

    /** コンテンツを回転する角度（度・Compose の `rotationZ`、時計回りが正）。 */
    fun rotationDegreesFor(orientation: DreamDeviceOrientation): Int = when (orientation) {
        DreamDeviceOrientation.PORTRAIT -> 0
        DreamDeviceOrientation.LEFT_EDGE_UP -> -90
        DreamDeviceOrientation.RIGHT_EDGE_UP -> 90
    }

    /**
     * センサーの角度 [angleDegrees] を向きへ分類する。どの向きにもはっきり属さない角度
     * （31〜54°・126〜234°（上下逆さを含む）・306〜329°）と `ORIENTATION_UNKNOWN`（負の値）は
     * null を返し、呼び出し側は現在の向きを維持する。
     *
     * 縦と横のあいだに幅（31〜54°）を空けることで、境界付近の揺れに対するヒステリシスになる。
     */
    fun classifyAngle(angleDegrees: Int): DreamDeviceOrientation? {
        if (angleDegrees < 0 || angleDegrees >= 360) return null
        return when {
            angleDegrees <= PORTRAIT_MAX_ANGLE || angleDegrees >= 360 - PORTRAIT_MAX_ANGLE ->
                DreamDeviceOrientation.PORTRAIT
            angleDegrees in LANDSCAPE_LEFT_MIN_ANGLE..LANDSCAPE_LEFT_MAX_ANGLE ->
                DreamDeviceOrientation.LEFT_EDGE_UP
            angleDegrees in LANDSCAPE_RIGHT_MIN_ANGLE..LANDSCAPE_RIGHT_MAX_ANGLE ->
                DreamDeviceOrientation.RIGHT_EDGE_UP
            else -> null
        }
    }

    /**
     * 回転角（0 / 90 / -90）を向きへ戻す。手動選択の引数に使う。
     */
    fun orientationForRotationDegrees(rotationDegrees: Int): DreamDeviceOrientation {
        val normalized = ((rotationDegrees % 360) + 360) % 360
        return when (normalized) {
            90 -> DreamDeviceOrientation.RIGHT_EDGE_UP
            270 -> DreamDeviceOrientation.LEFT_EDGE_UP
            else -> DreamDeviceOrientation.PORTRAIT
        }
    }

    /**
     * v2.5.9: 実際にコンテンツへ適用する回転角（0 / 90 / -90）を決める。
     *
     *  - 「横向きを許可する」が OFF なら常に 0（縦固定）。
     *  - 窓がすでに横長（幅 > 高さ。OS が窓ごと回した場合）なら、二重に回さないよう 0。
     *  - それ以外はセンサーの回転角（0 / 90 / -90 以外の値は 0 に丸める）。
     *
     * [windowWidthPx] / [windowHeightPx] が 0 以下・Infinity のときは窓の形が分からないので
     * センサーの回転角に従う（縦の DreamService 窓の通常のケース）。
     */
    fun effectiveRotationDegrees(
        sensorDegrees: Int,
        allowLandscape: Boolean,
        windowWidthPx: Int,
        windowHeightPx: Int
    ): Int {
        if (!allowLandscape) return 0
        val measurable = windowWidthPx > 0 && windowHeightPx > 0 &&
            windowWidthPx < Int.MAX_VALUE && windowHeightPx < Int.MAX_VALUE
        if (measurable && windowWidthPx > windowHeightPx) return 0
        return when (sensorDegrees) {
            90, -90 -> sensorDegrees
            else -> 0
        }
    }
}

/**
 * 傾きセンサーの角度列から「実際にコンテンツを何度回すか」を決める純粋なロジック。
 *
 *  - 向きが変わったとみなすのは、同じ向きの角度が [settleMs] 以上続いたときだけ（デバウンス）。
 *  - どの向きにも属さない角度（31〜54° などの境界帯・上下逆さ・`ORIENTATION_UNKNOWN`）では
 *    現在の向きを維持する（ヒステリシス）。
 *  - 手動で向きを選んだとき（[onManualSelection]）は、その時点の端末の物理的な向きを
 *    覚えておき、端末が**別の向きへはっきり動いて** [settleMs] 続けるまで手動の向きを守る
 *    （手動操作の直後にセンサーが引き戻してしまわないように）。
 *
 * Android の型を持たないので JVM のユニットテストで確かめられる。
 */
internal class DreamAutoRotationDecider(
    private val settleMs: Long = DreamAutoRotation.SETTLE_MS
) {
    private var committed: DreamDeviceOrientation = DreamDeviceOrientation.PORTRAIT
    private var candidate: DreamDeviceOrientation? = null
    private var candidateSinceMs: Long = 0L
    private var lastAngleDegrees: Int? = null

    /** 手動で選んだ向き。null なら自動。 */
    private var manualRotation: DreamDeviceOrientation? = null

    /** 手動で選んだ瞬間の、端末の物理的な向き（分類できなければ null）。 */
    private var manualPhysicalBaseline: DreamDeviceOrientation? = null

    /** いま表示に使う回転角（0 / 90 / -90）。 */
    val rotationDegrees: Int
        get() = DreamAutoRotation.rotationDegreesFor(manualRotation ?: committed)

    /** いまの向き（手動を含む）。 */
    val orientation: DreamDeviceOrientation
        get() = manualRotation ?: committed

    /** 最後に受け取ったセンサーの角度（診断用。まだ無ければ null）。 */
    val lastAngle: Int?
        get() = lastAngleDegrees

    /**
     * センサーの角度 [angleDegrees] を受け取り、いま表示に使う回転角を返す。
     * [nowMs] は単調増加する時刻（`SystemClock.elapsedRealtime()`）。
     */
    fun onOrientationChanged(angleDegrees: Int, nowMs: Long): Int {
        lastAngleDegrees = angleDegrees
        val classified = DreamAutoRotation.classifyAngle(angleDegrees)

        if (manualRotation != null) {
            // 手動の向きを守る。端末が「手動選択時の物理的な向き」とは別の向きへ
            // はっきり動いて、settleMs 続いたときだけ自動へ戻す。
            if (classified == null || classified == manualPhysicalBaseline) {
                candidate = null
                return rotationDegrees
            }
            return advanceCandidate(classified, nowMs) {
                committed = classified
                manualRotation = null
                manualPhysicalBaseline = null
            }
        }

        val current = committed
        if (classified == null || classified == current) {
            candidate = null
            return rotationDegrees
        }
        return advanceCandidate(classified, nowMs) {
            committed = classified
        }
    }

    private fun advanceCandidate(target: DreamDeviceOrientation, nowMs: Long, commit: () -> Unit): Int {
        if (candidate != target) {
            candidate = target
            candidateSinceMs = nowMs
            return rotationDegrees
        }
        if (nowMs - candidateSinceMs >= settleMs) {
            commit()
            candidate = null
        }
        return rotationDegrees
    }

    /**
     * 手動で回転角 [rotationDegrees]（0 / 90 / -90）を選んだとき。
     * いまの物理的な傾き（最後に受け取った角度）を基準として覚え、その向きにいるあいだは
     * センサーで引き戻さない。端末が別の向きへ明確に動けば自動へ戻る。
     */
    fun onManualSelection(rotationDegrees: Int, nowMs: Long): Int {
        manualRotation = DreamAutoRotation.orientationForRotationDegrees(rotationDegrees)
        manualPhysicalBaseline = lastAngleDegrees?.let { DreamAutoRotation.classifyAngle(it) }
        candidate = null
        return this.rotationDegrees
    }

    /** 手動の上書きを解除して、いまの物理的な傾きから自動判定に戻る。 */
    fun clearManualSelection(nowMs: Long) {
        manualRotation = null
        manualPhysicalBaseline = null
        candidate = null
        val classified = lastAngleDegrees?.let { DreamAutoRotation.classifyAngle(it) }
        if (classified != null && classified != committed) {
            // 解除直後は即座に切り替えず、通常のデバウンスに任せる。
            candidate = classified
            candidateSinceMs = nowMs
        }
    }

    /** 「横向きを許可する」が OFF のときなど、強制的に縦へ戻す。 */
    fun forcePortrait() {
        committed = DreamDeviceOrientation.PORTRAIT
        manualRotation = null
        manualPhysicalBaseline = null
        candidate = null
    }
}

/**
 * v2.5.8 / v2.5.9: 本番 DreamService のコンテンツを、端末の傾きに合わせて回転して見せるホスト。
 *
 * [effectiveRotationDegrees] が 0 のときは何もしない（従来どおり）。±90 のときは、ウィンドウの
 * 縦横を入れ替えた寸法で中身を計測（`requiredSize`）してから `graphicsLayer.rotationZ` で
 * 回転する。`LocalConfiguration` も横画面・幅高さ入れ替えの内容に差し替えるので、
 * `OrientationLayout.usesTwoPane` などの縦横判定・`LocalConfiguration.current.screenHeightDp`
 * も横向きとして揃う。
 *
 * `graphicsLayer` の回転は Compose のヒットテストにも反映されるため、タップ・スワイプ・
 * シークバーも回転後の見た目どおりに操作できる。
 */
@Composable
internal fun DreamContentRotationHost(
    sensorRotationDegrees: Int,
    allowLandscape: Boolean = true,
    modifier: Modifier = Modifier,
    /** v2.5.9: 実測した窓の px サイズを知らせる（診断記録用。再コンポーズは起こさない）。 */
    onWindowSizePx: ((Int, Int) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val baseConfiguration = LocalConfiguration.current
    val density = LocalDensity.current
    // 縦のときも横のときも同じ構造のまま（コンポーズの位置を変えない）にして、
    // 自動回転してもプレーヤーモードの開閉・タブ・スクロール位置などの状態を保つ。
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // v2.5.9: 窓が本当に横長かは、このホストが実測した px の幅・高さで判定する
        //   （Service の Context の ComposeView では LocalConfiguration が実際の窓と
        //   食い違うことがあり、横向き扱いになって自動回転が 0° に落ちていた）。
        val windowWidthPx = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
        val windowHeightPx = if (constraints.hasBoundedHeight) constraints.maxHeight else 0
        LaunchedEffect(windowWidthPx, windowHeightPx) {
            onWindowSizePx?.invoke(windowWidthPx, windowHeightPx)
        }
        val effective = DreamAutoRotation.effectiveRotationDegrees(
            sensorDegrees = sensorRotationDegrees,
            allowLandscape = allowLandscape,
            windowWidthPx = windowWidthPx,
            windowHeightPx = windowHeightPx
        )
        val normalized = ((effective % 360) + 360) % 360
        val quarterTurn = normalized == 90 || normalized == 270
        val effectiveConfiguration = remember(baseConfiguration, quarterTurn) {
            if (quarterTurn) {
                Configuration(baseConfiguration).apply {
                    orientation = Configuration.ORIENTATION_LANDSCAPE
                    screenWidthDp = baseConfiguration.screenHeightDp
                    screenHeightDp = baseConfiguration.screenWidthDp
                }
            } else {
                baseConfiguration
            }
        }
        // 横（±90度）のときは、ウィンドウの縦横を入れ替えた寸法（幅 h × 高さ w）で
        // 中身を組んで中央に置き、回転して重ねる。回転後の外接矩形はちょうど w × h に収まる。
        val contentWidthDp = with(density) {
            if (quarterTurn) constraints.maxHeight.toDp() else constraints.maxWidth.toDp()
        }
        val contentHeightDp = with(density) {
            if (quarterTurn) constraints.maxWidth.toDp() else constraints.maxHeight.toDp()
        }
        val rotationModifier = if (quarterTurn) {
            Modifier.graphicsLayer { rotationZ = normalized.toFloat() }
        } else {
            Modifier
        }
        Box(
            modifier = Modifier
                .requiredSize(width = contentWidthDp, height = contentHeightDp)
                .then(rotationModifier)
                .align(Alignment.Center)
        ) {
            CompositionLocalProvider(LocalConfiguration provides effectiveConfiguration) {
                content()
            }
        }
    }
}
