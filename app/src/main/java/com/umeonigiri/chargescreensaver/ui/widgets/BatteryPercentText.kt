package com.umeonigiri.chargescreensaver.ui.widgets

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * v2.5.1: バッテリー残量の「数字＋%」を、与えられた幅に必ず収める共通部品。
 *
 * これまでは `100`（3桁）になると、統合充電カードの左側（幅 0.40〜0.46 の重み付け）や
 * 狭い幅のバッテリーカードで「100%」が枠からはみ出して見切れていた。
 * 実際の文字幅を [rememberTextMeasurer] で測り、収まらないときだけ数字と % を
 * 同じ倍率で縮小する（2桁以下・十分な幅では従来どおりの大きさのまま）。
 */
internal object BatteryPercentFit {
    /** 収まる倍率（1f 以下）。[totalWidthPx] が [availableWidthPx] 以下なら 1f。 */
    fun scale(availableWidthPx: Float, totalWidthPx: Float): Float {
        if (availableWidthPx <= 0f || totalWidthPx <= 0f || totalWidthPx <= availableWidthPx) return 1f
        // 端の 2px は丸め差のための余白として残す。
        return ((availableWidthPx - 2f).coerceAtLeast(1f) / totalWidthPx).coerceIn(0.1f, 1f)
    }
}

/**
 * 数字（Bold・等幅数字）＋小さい「%」を横に並べ、幅に収まるよう自動で縮小する。
 *
 * @param numberSp 数字の基本サイズ（sp）
 * @param percentScale 「%」の相対サイズ（数字に対する割合）
 * @param percentStartPaddingDp 数字と「%」の間隔（dp）
 * @param percentBottomPaddingDp 「%」の下端を浮かせる量（dp）
 */
@Composable
internal fun BatteryPercentText(
    levelPercent: Int,
    numberSp: Float,
    color: Color,
    modifier: Modifier = Modifier,
    percentScale: Float = 0.46f,
    percentStartPaddingDp: Float = 2f,
    percentBottomPaddingDp: Float = numberSp * 0.12f,
    letterSpacingSp: Float = -2f
) {
    val numberText = remember(levelPercent) { levelPercent.toString() }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val gapPx = with(density) { percentStartPaddingDp.dp.toPx() }
    val numberStyle = TextStyle(
        fontSize = numberSp.sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
        letterSpacing = letterSpacingSp.sp
    )
    val percentStyle = TextStyle(
        fontSize = (numberSp * percentScale).sp,
        fontWeight = FontWeight.SemiBold
    )
    // 幅は親の制約で決まる。フォントサイズが変わったときだけ測り直す。
    val numberWidthPx = remember(numberText, numberSp, letterSpacingSp, density, measurer) {
        measurer.measure(numberText, style = numberStyle).size.width.toFloat()
    }
    val percentWidthPx = remember(numberSp, percentScale, density, measurer) {
        measurer.measure("%", style = percentStyle).size.width.toFloat()
    }
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val availablePx = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else Float.MAX_VALUE
        val fit = BatteryPercentFit.scale(availablePx, numberWidthPx + gapPx + percentWidthPx)
        val fittedNumberSp = numberSp * fit
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.testTag("batteryPercentRow")
        ) {
            Text(
                text = numberText,
                color = color,
                style = TextStyle(
                    fontSize = fittedNumberSp.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    letterSpacing = (letterSpacingSp * fit).sp
                ),
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "%",
                color = color,
                fontSize = (fittedNumberSp * percentScale).sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(
                    start = (percentStartPaddingDp * fit).dp,
                    bottom = (percentBottomPaddingDp * fit).dp
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
