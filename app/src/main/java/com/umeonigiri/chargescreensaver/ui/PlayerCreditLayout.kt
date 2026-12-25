package com.umeonigiri.chargescreensaver.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max

/**
 * v2.3.7: 歌詞拡大モード（プレーヤーの歌詞タブ）で、曲名・歌手名の横（右側）に置く
 * クレジットの横幅の配分を決める計算。
 *
 * 依頼「誰が提供してくれたのかが切れてる」への対応。
 * v2.3.5〜6 はクレジットの横幅を一方的に行幅の 36% に抑えていたため、曲名・アーティスト名が
 * 短くても、右側にたっぷり余白があるのに `submitted by 〜` が途中で省略されていた。
 *
 * そこで「曲名・歌手名の自然な幅（実測）」と「行全体のうちクレジットに許す上限（割合）」から
 * クレジットに使ってよい最大幅を決める:
 *  - 曲名・歌手名が短いとき → 曲名・歌手名の自然幅を残した残りいっぱい（余白をフルに使う）
 *  - 曲名・歌手名が長いとき → 行幅 × [maxFraction]（55〜60% 程度）まで
 * クレジット自体は中身の自然幅しか使わない（Column が中身幅に縮む）ので、短いクレジットが
 * 余白を無駄に占めることはない。
 */
internal object LyricsCreditWidth {

    /**
     * クレジットに許す最大幅（px）。
     *
     * @param availablePx 曲名・歌手名とクレジットで分け合う行の幅（px）
     * @param titleNaturalPx 曲名・歌手名の自然な幅（px、左右の余白込みで渡す）
     * @param maxFraction 曲名・歌手名が長いときにクレジットへ許す行幅の割合（0〜1）
     */
    fun maxWidthPx(availablePx: Float, titleNaturalPx: Float, maxFraction: Float): Float {
        if (!availablePx.isFinite() || availablePx <= 0f) return 0f
        val fraction = if (maxFraction.isFinite()) maxFraction.coerceIn(0f, 1f) else 0f
        val cap = availablePx * fraction
        // 曲名・歌手名の自然幅を残した残り。曲名が行幅を超えるときは 0。
        val freeAfterTitle = (availablePx - titleNaturalPx.coerceAtLeast(0f)).coerceAtLeast(0f)
        return max(cap, freeAfterTitle).coerceAtMost(availablePx)
    }
}

/**
 * v2.3.7: 曲名・歌手名のまとまりが実際に必要とする幅（px）を、描画と同じ文字設定で測る。
 *
 * [titleUsesBaseStyle] は曲名の描画側が `LocalTextStyle` を土台にしているか。
 * 横画面歌詞タブの `PlayerSongInfo` は曲名に `TextStyle(letterSpacing = …)` を直接渡して
 * いる（＝土台はデフォルト）ので false、縦画面のミニヘッダーは土台が `LocalTextStyle`。
 *
 * [extraWidth] には描画側が別に持つ左右の余白・計測誤差の余裕を渡す。
 */
@Composable
internal fun rememberTitleBlockNaturalWidthPx(
    title: String,
    titleFontSizeSp: Float,
    titleFontWeight: FontWeight,
    artist: String,
    artistFontSizeSp: Float,
    titleLetterSpacingSp: Float = 0f,
    titleUsesBaseStyle: Boolean = true,
    extraWidth: Dp = 0.dp
): Float {
    val base = LocalTextStyle.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(
        title, artist, titleFontSizeSp, titleFontWeight, artistFontSizeSp,
        titleLetterSpacingSp, titleUsesBaseStyle, extraWidth, base, measurer, density
    ) {
        val titleBase = if (titleUsesBaseStyle) base else TextStyle.Default
        val titleStyle = titleBase.copy(
            fontSize = titleFontSizeSp.sp,
            fontWeight = titleFontWeight,
            letterSpacing = titleLetterSpacingSp.sp
        )
        val artistStyle = base.copy(fontSize = artistFontSizeSp.sp)
        val titleWidth = if (title.isBlank()) 0f else naturalTextWidthPx(measurer, title, titleStyle)
        val artistWidth = if (artist.isBlank()) 0f else naturalTextWidthPx(measurer, artist, artistStyle)
        max(titleWidth, artistWidth) + with(density) { extraWidth.toPx() }
    }
}

/** v2.3.7: [available] の幅に対して、クレジットに許す最大幅（dp）を返す。 */
@Composable
internal fun rememberCreditMaxWidthDp(
    available: Dp,
    titleNaturalPx: Float,
    maxFraction: Float
): Dp {
    val density = LocalDensity.current
    return remember(available, titleNaturalPx, maxFraction, density) {
        with(density) {
            LyricsCreditWidth.maxWidthPx(
                availablePx = available.toPx(),
                titleNaturalPx = titleNaturalPx,
                maxFraction = maxFraction
            ).toDp()
        }
    }
}

/** 折り返さずに1行で組んだときの自然な幅（px）。 */
private fun naturalTextWidthPx(measurer: TextMeasurer, text: String, style: TextStyle): Float =
    measurer.measure(
        text = AnnotatedString(text),
        style = style,
        overflow = TextOverflow.Clip,
        softWrap = false,
        maxLines = 1
    ).size.width.toFloat()
