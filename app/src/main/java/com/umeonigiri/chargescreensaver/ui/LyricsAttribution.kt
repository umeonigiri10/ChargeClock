package com.umeonigiri.chargescreensaver.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider

/**
 * 歌詞の提供元のクレジット（v1.4.6 / v1.6.0）。
 *
 * 歌詞は3つの提供元（LRC.RED / NetEase Cloud Music / LRCLIB）から取得している。
 * どこから来た歌詞かを画面に控えめに添えておく。lrc.red の歌詞は利用条件として、
 * 設定の「提供元を表示」がOFFでも必ず出す。
 * 文字の大きさ・薄さ・表示条件をここにまとめ、パネルと設定画面の両方で同じ文言を使う。
 */
object LyricsAttribution {

    /** 既定（LRCLIB）のクレジット。以前からの呼び出し元との互換用。 */
    const val LABEL = "Lyrics by LRCLIB"

    /** 提供元の名前。設定画面の案内にも使う。 */
    const val SOURCE_NAME = "LRCLIB"

    /** 提供元のサイト。 */
    const val SOURCE_URL = "https://lrclib.net"

    /** 設定画面の案内行に出す表記。 */
    const val SOURCE_LABEL = "LRCLIB (lrclib.net)"

    /** クレジットの文字サイズ。歌詞より小さく、邪魔にならない大きさ。 */
    const val FONT_SIZE_SP = 9.5f

    /** クレジットの不透明度（前後行の色に対してさらに薄くする）。 */
    const val ALPHA = 0.65f

    /** クレジットをタップできるときの最小の高さ（dp・v2.2.5）。 */
    const val MIN_TOUCH_DP = 24f

    /** クレジットをタップしたときの読み上げラベル（v2.2.5）。 */
    const val SWITCH_ON_CLICK_LABEL = "歌詞の提供元を切り替え"

    /** クレジットと現在行のあいだに空ける高さ。 */
    const val TOP_PADDING_DP = 2f

    /** 提供元ごとのクレジット（`Lyrics by lrc.red` など）。 */
    fun labelFor(provider: LyricsProvider): String = provider.attributionLabel

    /** クレジットをタップしたときに開くサイト。 */
    fun urlFor(provider: LyricsProvider): String = provider.siteUrl

    /** クレジットを出すか。歌詞自体が非表示なら一緒に消える。 */
    fun isVisible(showLyrics: Boolean, showAttribution: Boolean): Boolean =
        showLyrics && showAttribution

    /**
     * 提供元を踏まえてクレジットを出すか（v1.6.0）。
     * lrc.red のようにクレジット必須の提供元は、設定がOFFでも必ず出す。
     *
     * v1.6.7: [hasLyrics]（いま画面に出している歌詞があるか）を必須にした。
     * 「歌詞取得中…」のあいだや、歌詞が無い曲・インスト曲・通信失敗のときは、
     * 前に出した曲の提供元が残っていてもクレジットを出さない。
     */
    fun isVisibleFor(
        provider: LyricsProvider,
        showLyrics: Boolean,
        showAttribution: Boolean,
        hasLyrics: Boolean
    ): Boolean = showLyrics && hasLyrics && (provider.attributionRequired || showAttribution)

    /** 設定画面に並べる提供元の一覧（クレジット必須かどうかの注記付き）。 */
    fun settingsSummary(provider: LyricsProvider): String =
        if (provider.attributionRequired) {
            "${provider.description}（クレジット表示は必須）"
        } else {
            provider.description
        }
}

/**
 * `Lyrics by 〜` のクレジット表示（v2.2.5）。
 *
 * タップできるとき（[onClick] が渡されているとき）は、見た目は小さく控えめのまま、
 * タッチ領域を最低 [LyricsAttribution.MIN_TOUCH_DP] dp 確保して押しやすくする。
 * 押すと提供元の切り替えシートを開く。
 */
@Composable
internal fun LyricsAttributionText(
    text: String,
    color: Color,
    fontSize: TextUnit = LyricsAttribution.FONT_SIZE_SP.sp,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
    onClick: (() -> Unit)? = null
) {
    val clickModifier = if (onClick != null) {
        Modifier
            .heightIn(min = LyricsAttribution.MIN_TOUCH_DP.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = LyricsAttribution.SWITCH_ON_CLICK_LABEL,
                onClick = onClick
            )
    } else {
        Modifier
    }
    Box(
        modifier = modifier.then(clickModifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = color,
            fontSize = fontSize,
            fontWeight = FontWeight.Normal,
            textAlign = textAlign,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = if (textAlign != null) Modifier.fillMaxWidth() else Modifier
        )
    }
}
