package com.umeonigiri.chargescreensaver.ui

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.data.AlbumArtColorMode
import com.umeonigiri.chargescreensaver.data.BatteryState

internal val ShiftPattern = listOf(
    0 to 0,
    5 to 3,
    -4 to 5,
    6 to -3,
    -5 to -3,
    3 to 6,
    -6 to 0,
    0 to -6,
    4 to -5,
    -3 to 4,
    5 to 2,
    -5 to -5
)

/** v1.4.10: ビジュアライザーの状態を見る間隔と、取れていないときに取り直す間隔（ms）。 */
internal const val VISUALIZER_WATCH_TICK_MS = 3_000L
internal const val VISUALIZER_RETRY_INTERVAL_MS = 10_000L

/**
 * 充電状態の短い文（画面上部のバッジ・横向きの左ペインで共通）。v1.9.0 に切り出し。
 */
internal fun chargeStatusLabel(battery: BatteryState): String = when {
    battery.isFull -> "満充電"
    battery.isBypassPower -> "ダイレクト給電（推定）"
    battery.isCharging -> "充電中"
    battery.isOnBattery && battery.levelPercent <= 15 -> "残量少"
    battery.isOnBattery -> "バッテリー駆動"
    else -> "未充電"
}

@OptIn(ExperimentalSharedTransitionApi::class)
/**
 * v2.1.12: 1 つのウィジェットを描くときの枠の指定。
 * [widthBaselinePercent] は幅 100% の基準（向きごとの既定幅）、[framePadding] は
 * 自由配置キャンバスでの枠内余白（コンテンツのスケールに連動する）。
 */
internal data class WidgetFrameParams(
    val widthBaselinePercent: Float,
    val framePadding: Dp = 0.dp,
    /**
     * v2.1.14: カード本体のタップ通知（null ならカードに clickable を付けない）。
     * 判定範囲を実カードの枠に限定するため、renderWidget の外の全幅 Box ではなく
     * 実際にカードを描画している要素に clickable を付ける。
     */
    val onCardTap: (() -> Unit)? = null,
    /**
     * v2.3.18: 音楽（MUSIC）ウィジェットが実際に描画されているか。
     * 歌詞パネルの提供元クレジットを「音楽の右上」からフォールバック表示するために使う。
     */
    val musicVisible: Boolean = true
)

/**
 * v2.0.3: 編集モードの上部に出す小さなピルボタン（元に戻す・スナップ ON/OFF）。
 */
@Composable
internal fun EditTopPill(
    text: String,
    active: Boolean = false,
    onClick: (() -> Unit)? = null,
    /**
     * v2.3.11: 狭い縦画面の編集バー用に左右の余白を詰める（12dp → 9dp）。
     * 文字サイズ・タップしやすさ（最小44dp）は変えない。
     */
    compact: Boolean = false
) {
    // v2.3.10: 配置編集モードの上部バーを濃いスモーク色のフローティングピルにしたことに合わせ、
    //   ピルの地色・縁取り・文字の太さを上げて、背面のカード文字と重なってもはっきり読めるようにした。
    // v2.4.0: 縁取りは外付けの Modifier.border ではなく Surface の border 引数に渡す。
    //   M3 のクリック可能な Surface は最小タップ領域（48dp）を外側に広げるため、外付けの
    //   Modifier.border だと枠線が 48dp の外側に描かれ、塗りのピルとの間に空白ができて
    //   二重の楕円に見えていた（依頼「元に戻すとかのボタン、周りの楕円の囲いとの間に空白がある」）。
    //   Surface 自身の border なら塗りと同じ形・大きさに重なる（タップ領域は 48dp のまま）。
    val accent = MaterialTheme.colorScheme.primary
    val pillColor = if (active) accent.copy(alpha = 0.96f) else Color.White.copy(alpha = 0.22f)
    val pillShape = RoundedCornerShape(50)
    val pillBorder = BorderStroke(
        width = 1.dp,
        color = if (active) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.30f)
    )
    val label: @Composable () -> Unit = {
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(
                horizontal = if (compact) 9.dp else 12.dp,
                vertical = if (compact) 5.dp else 6.dp
            )
        )
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            color = pillColor,
            contentColor = Color.White,
            shape = pillShape,
            border = pillBorder
        ) { label() }
    } else {
        Surface(
            color = pillColor,
            contentColor = Color.White,
            shape = pillShape,
            border = pillBorder
        ) { label() }
    }
}

/**
 * アルバムジャケットの色フィルタ（設定の「ジャケットの色」に合わせる）。v1.5.5 で共通化。
 *
 * 小さなジャケットと拡大表示で同じ色になるよう、フィルタの生成を 1 か所にまとめた。
 *  - ORIGINAL: 元の色のまま（フィルタなし）
 *  - MATERIAL_YOU: テーマの primary を 85% 混ぜた色に寄せる
 *  - MONOCHROME: グレースケール（照度）
 */
@Composable
internal fun rememberAlbumArtFilter(mode: AlbumArtColorMode): ColorFilter? {
    val grayscaleFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }
    val materialYouColor = MaterialTheme.colorScheme.primary
    val materialYouFilter = remember(materialYouColor) {
        val r = (materialYouColor.red * 0.85f + 0.15f).coerceIn(0f, 1f)
        val g = (materialYouColor.green * 0.85f + 0.15f).coerceIn(0f, 1f)
        val b = (materialYouColor.blue * 0.85f + 0.15f).coerceIn(0f, 1f)
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.2126f * r, 0.7152f * r, 0.0722f * r, 0f, 0f,
                    0.2126f * g, 0.7152f * g, 0.0722f * g, 0f, 0f,
                    0.2126f * b, 0.7152f * b, 0.0722f * b, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
    return when (mode) {
        AlbumArtColorMode.ORIGINAL -> null
        AlbumArtColorMode.MATERIAL_YOU -> materialYouFilter
        AlbumArtColorMode.MONOCHROME -> grayscaleFilter
    }
}
