package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.umeonigiri.chargescreensaver.audio.AmbientPulse
import com.umeonigiri.chargescreensaver.data.AmbientStrength

/**
 * メイン画面のジャケット色アンビエントを出すかどうか（v1.8.0）。
 *
 * 依頼：「メイン画面の時でもジャケット色のアンビエントにできる設定を追加して」。
 *
 * 設定がONで、実際に再生中の曲があり、そのジャケットがあるときだけ出す。
 * 曲が止まっている・ジャケットが無いときに黒い画面へ戻すので、
 * 画面の見え方が「急に色が出る／消える」判断をここにまとめてテストできる。
 */
internal object AlbumAmbient {

    fun shouldShow(
        showMainAmbient: Boolean,
        mediaActive: Boolean,
        hasAlbumArt: Boolean
    ): Boolean = showMainAmbient && mediaActive && hasAlbumArt

    /**
     * 音に合わせた動きを入れてよいか（v1.8.1）。
     *
     * 設定がONで、曲が鳴っていて、ジャケットの色を出しているときだけ。
     * 一時停止中・無音（ビジュアライザーが 0 のとき）は、動かさずベースのアンビエントのまま。
     */
    fun shouldPulse(
        audioReactive: Boolean,
        mediaPlaying: Boolean,
        visible: Boolean
    ): Boolean = audioReactive && mediaPlaying && visible
}

/**
 * アンビエントの多色化（v1.9.8）。
 *
 * ジャケットから取り出した最大4色を、画面上の別々の位置に置くブロブとして混ぜる。
 */
internal object AlbumAmbientColor {

    /**
     * アンビエントに置く4色（主色・アクセント色・3色目・4色目・v1.9.8）。
     *
     * ジャケットに3色目・4色目が無いときは、近い色で埋める（2色のジャケットでも
     * ブロブの位置にだけ同じ色が控えめに出て、画面上で色が溶け合う）。
     */
    fun colors(tint: AlbumArtPalette.Tint): List<Int> = listOf(
        tint.primaryArgb,
        tint.accentArgb,
        tint.thirdArgb ?: tint.accentArgb,
        tint.fourthArgb ?: tint.primaryArgb
    )

    /**
     * 複数色のブロブの位置（v1.9.8）。
     *
     * 依頼：「抽出した複数色を画面内の異なる位置（例：上・左下・右下など）に
     * 柔らかな放射グラデーション（ブロブ）として配置して混ぜ合わせる」。
     * 上（4色目）・左下（3色目）・右下（2色目）に置き、縦グラデーションと重ねる。
     *
     * @param colorIndex [colors] の何番目の色を使うか（2色のジャケットでも同じ並び）
     */
    data class Blob(
        val colorIndex: Int,
        val centerXFraction: Float,
        val centerYFraction: Float,
        val radiusFraction: Float
    )

    /** 上・左下・右下の3か所。 */
    fun blobs(): List<Blob> = listOf(
        Blob(
            colorIndex = 3,
            centerXFraction = 0.50f,
            centerYFraction = 0.12f,
            radiusFraction = 0.88f
        ),
        Blob(
            colorIndex = 2,
            centerXFraction = 0.14f,
            centerYFraction = 0.84f,
            radiusFraction = 0.62f
        ),
        Blob(
            colorIndex = 1,
            centerXFraction = 0.86f,
            centerYFraction = 0.72f,
            radiusFraction = 0.62f
        )
    )
}

/**
 * v2.5.8: 曲切替の途中で `media.isActive` が一瞬 false になっても、すぐにアンビエントを
 * 消さないための猶予付きの「再生中」判定。
 *
 * 曲を飛ばした瞬間に再生状態やメタデータが一瞬空になるアプリがあり、そのまま
 * `shouldShow(mediaActive = false)` にすると、アンビエントが暗くなった直後に前の曲の色が
 * 一瞬戻る（暗転 → 旧色フラッシュ）ように見えていた。同じ時間だけ「再生中」を保ち、
 * 本当に停止したときだけアンビエントを消す。
 */
internal class AmbientActivityHold(
    private val graceMs: Long = ColorSourceArtHold.INACTIVE_GRACE_MS
) {
    private var heldActive = false
    private var inactiveSinceMs: Long? = null

    fun update(active: Boolean, nowMs: Long): Boolean {
        if (active) {
            heldActive = true
            inactiveSinceMs = null
            return true
        }
        if (!heldActive) return false
        val since = inactiveSinceMs ?: nowMs.also { inactiveSinceMs = it }
        if (nowMs - since >= graceMs) {
            heldActive = false
            return false
        }
        return true
    }
}

/** [AmbientActivityHold] を Compose で使う版。猶予時間の満了時にも再評価する。 */
@Composable
internal fun rememberAmbientMediaActive(mediaActive: Boolean): Boolean {
    val hold = remember { AmbientActivityHold() }
    var expiredTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(mediaActive) {
        if (!mediaActive) {
            delay(ColorSourceArtHold.INACTIVE_GRACE_MS)
            expiredTick += 1
        }
    }
    val nowMs = SystemClock.elapsedRealtime()
    if (expiredTick < 0) return mediaActive
    return hold.update(mediaActive, nowMs)
}

/** アンビエントの出し入れにかける時間（0.75倍速のアプリ全体に合わせる）。 */
private const val AMBIENT_FADE_MS = 600

/**
 * 曲が変わったときに、ジャケットの色を溶け込ませるアニメーション仕様（v1.8.4 / v2.3.2）。
 *
 * v2.3.2: 以前は900msベース（0.75倍で1200ms）だったが、テーマ配色・カード背景・
 * プレーヤー配色と同じ [dynamicColorFadeSpec]（600msベース＝0.75倍で800ms・
 * FastOutSlowInEasing）に揃え、画面の色がひとつながりに変わるようにした。
 */
private val AMBIENT_TINT_SPEC: TweenSpec<Color>
    get() = dynamicColorFadeSpec()

/**
 * ジャケットから取り出した主色・アクセント色を、AMOLED の黒に溶かしたアンビエント背景。
 *
 * v1.7.0 で音楽プレーヤーモードのために作った描画（[PlayerModeStyle] の縦グラデーション＋
 * 柔らかな radial glow）を v1.8.0 で共通化し、通常のスクリーンセーバー画面からも使えるようにした。
 * 夜間減光・省電力の [baseAlpha] はそのまま掛かるので、暗い時間は控えめになる。
 *
 * v1.8.1: 音に合わせて動くようにした。低音で光の半径・濃さ・グラデーションの伸びが脈打ち、
 * 中高音と低音の差で光の位置がわずかに揺れる。値は [pulse] を描画のときに読むので、
 * フレームごとにコンポーズし直さずに済む。[strength] で全体の濃さと動きの大きさを変える。
 *
 * v1.9.1: [fade] を追加。プレーヤーでジャケットを左右にスライドしているあいだ、
 * スライド量に合わせてアンビエントを薄くするために使う（値は [pulse] と同じく
 * 描画のときに読むので、ドラッグ中も再コンポーズは起こらない）。
 */
@Composable
internal fun AlbumAmbientBackground(
    albumArt: Bitmap?,
    baseAlpha: Float,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    strength: AmbientStrength = AmbientStrength.DEFAULT,
    pulse: () -> AmbientPulse = { AmbientPulse.Still },
    /** 全体の濃さに掛ける倍率（1 = そのまま、0 = 消す）。描画のときに読む。 */
    fade: () -> Float = { 1f }
) {
    val tint = remember(albumArt) { AlbumArtPalette.tintOf(albumArt) }
    AlbumAmbientBackground(
        tint = tint,
        baseAlpha = baseAlpha,
        modifier = modifier,
        visible = visible,
        strength = strength,
        pulse = pulse,
        fade = fade
    )
}

/** すでに取り出した色（[tint]）から描く版（プレーヤーモードのように色を使い回すとき）。 */
@Composable
internal fun AlbumAmbientBackground(
    tint: AlbumArtPalette.Tint,
    baseAlpha: Float,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    strength: AmbientStrength = AmbientStrength.DEFAULT,
    pulse: () -> AmbientPulse = { AmbientPulse.Still },
    /** 全体の濃さに掛ける倍率（1 = そのまま、0 = 消す）。描画のときに読む。 */
    fade: () -> Float = { 1f }
) {
    val primaryTint = Color(tint.primaryArgb)
    val accentTint = Color(tint.accentArgb)
    val dim = baseAlpha.coerceIn(0.3f, 1f)
    // v1.9.8: 3色目・4色目（無いときは近い色）も、曲が変わるときにゆっくり溶け込ませる。
    val ambientColors = AlbumAmbientColor.colors(tint)
    val thirdTint = Color(ambientColors[2])
    val fourthTint = Color(ambientColors[3])
    // v1.8.4: 曲が変わってジャケットの色が変わるとき、背景の色がパッと切り替わらずに
    //   ゆっくり溶け込むようにする。色は**描画のとき**に読む（[Canvas] の中で `.value`）ので、
    //   色が動いているあいだの再コンポーズ（＝画面全体の組み直し）は起きない。
    val primary = animateColorAsState(
        targetValue = Color(tint.primaryArgb),
        animationSpec = AMBIENT_TINT_SPEC,
        label = "ambientPrimaryTint"
    )
    val accent = animateColorAsState(
        targetValue = Color(tint.accentArgb),
        animationSpec = AMBIENT_TINT_SPEC,
        label = "ambientAccentTint"
    )
    val third = animateColorAsState(
        targetValue = thirdTint,
        animationSpec = AMBIENT_TINT_SPEC,
        label = "ambientThirdTint"
    )
    val fourth = animateColorAsState(
        targetValue = fourthTint,
        animationSpec = AMBIENT_TINT_SPEC,
        label = "ambientFourthTint"
    )
    // 設定のON/OFFや曲の切り替えで急に色が点いたり消えたりしないよう、ゆっくり出し入れする。
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = AMBIENT_FADE_MS),
        label = "ambientVisible"
    )
    if (progress <= 0.001f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        // 描画フェーズで読む（＝フレームごとの再コンポーズが起きない）。
        val primaryTint = primary.value
        val accentTint = accent.value
        val tints = listOf(primaryTint, accentTint, third.value, fourth.value)
        val pulseNow = pulse()
        // v1.9.1: ジャケットのスライドに合わせて薄くする（描画のときに読む）。
        val fadeNow = fade().let { if (it.isFinite()) it.coerceIn(0f, 1f) else 1f }
        if (fadeNow <= 0.001f) return@Canvas
        val strengthScale = dim * progress * strength.alphaScale * fadeNow
        // 動きの大きさは「強さ」の設定に合わせる（控えめ〜くっきり）。
        val pulseScale = strength.pulseScale
        val bass = (pulseNow.bass * pulseScale).coerceIn(0f, 1f)
        val energy = (pulseNow.energy * pulseScale).coerceIn(0f, 1f)
        val sway = (pulseNow.sway * pulseScale).coerceIn(-1f, 1f)

        // 低音でグラデーションが下へ伸び、光は大きくなる。
        val endY = size.height *
            (PlayerModeStyle.AMBIENT_HEIGHT_FRACTION + PlayerModeStyle.AMBIENT_HEIGHT_PULSE * bass)
        drawRect(
            brush = Brush.verticalGradient(
                0f to primaryTint.copy(
                    alpha = (
                        PlayerModeStyle.AMBIENT_PRIMARY_ALPHA * strengthScale *
                            (1f + PlayerModeStyle.AMBIENT_BASS_BOOST * bass)
                        ).coerceIn(0f, 1f)
                ),
                0.55f to accentTint.copy(
                    alpha = (
                        PlayerModeStyle.AMBIENT_ACCENT_ALPHA * strengthScale *
                            (1f + PlayerModeStyle.AMBIENT_ENERGY_BOOST * energy)
                        ).coerceIn(0f, 1f)
                ),
                1f to Color.Transparent,
                startY = 0f,
                endY = endY
            )
        )
        // ジャケットの後ろの柔らかな光（低音で脈打ち、中高音でわずかに左右へ揺れる）
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentTint.copy(
                        alpha = (
                            PlayerModeStyle.AMBIENT_GLOW_ALPHA * strengthScale *
                                (1f + PlayerModeStyle.AMBIENT_BASS_BOOST * bass)
                            ).coerceIn(0f, 1f)
                    ),
                    Color.Transparent
                ),
                center = Offset(
                    size.width * (0.5f - PlayerModeStyle.AMBIENT_SWAY_FRACTION * sway),
                    size.height * (0.26f + PlayerModeStyle.AMBIENT_PULSE_CENTER_SHIFT * bass)
                ),
                radius = size.width *
                    (0.85f + PlayerModeStyle.AMBIENT_GLOW_RADIUS_PULSE * bass)
            )
        )

        // v1.9.8: 抽出した複数色を、上・左下・右下の柔らかなブロブとして重ねる。
        //   縦グラデーション（主色→2色目）と混ざり合い、ジャケットに複数の色があるときは
        //   画面内で色が溶け合って見える。2色のジャケットでは2色目・主色が控えめに重なる。
        val blobAlpha = (PlayerModeStyle.AMBIENT_BLOB_ALPHA * strengthScale *
            (1f + PlayerModeStyle.AMBIENT_BASS_BOOST * 0.6f * bass)).coerceIn(0f, 1f)
        AlbumAmbientColor.blobs().forEach { blob ->
            val blobTint = tints[blob.colorIndex.coerceIn(0, tints.size - 1)]
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(blobTint.copy(alpha = blobAlpha), Color.Transparent),
                    center = Offset(
                        size.width * blob.centerXFraction,
                        size.height * blob.centerYFraction
                    ),
                    radius = size.width * blob.radiusFraction
                )
            )
        }
    }
}
