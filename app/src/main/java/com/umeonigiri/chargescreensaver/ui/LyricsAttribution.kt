package com.umeonigiri.chargescreensaver.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.data.LyricsAttributionPosition
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.LyricsSong

/** v2.2.9: クレジット内・提供元シートに置くリンク（表示文字と URL）。 */
data class AttributionLink(val text: String, val url: String)

/**
 * v2.2.10: 歌詞拡大モード（プレーヤーの歌詞タブ）に縦2行で出すクレジット。
 *
 *  - 上段 [submitterLine]：`submitted by 名前`（投稿者が分かる提供元だけ。無ければ null）
 *  - 下段 [providerLine]：`Lyrics from Unison` などの提供元クレジット
 *
 * 依頼：「歌詞拡大モード中は歌詞提供元の上に提供者を書くようにしよう」。
 * 上段の投稿者名は [submitterLinks]、下段の提供元は [providerLinks] のインラインリンクになる。
 */
data class LyricsCreditStack(
    val submitterLine: String? = null,
    val submitterLinks: List<AttributionLink> = emptyList(),
    val providerLine: String,
    val providerLinks: List<AttributionLink> = emptyList()
)

/**
 * 歌詞の提供元のクレジット（v1.4.6 / v1.6.0）。
 *
 * 歌詞は複数の提供元（LRC.RED / AMLL / Better Lyrics / Unison / LRCLIB / lrcmux、
 * および自分のファイル）から取得している。
 * どこから来た歌詞かを画面に控えめに添えておく。
 * v2.3.17: 依頼「歌詞の提供元は必ず表記するようにし、消せないように変更」により、
 * 提供元に関係なく **歌詞を表示しているときは必ず表示する必須表示** にした（OFFにできない）。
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
    const val ALPHA = 0.72f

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

    /**
     * クレジットを出すか。歌詞自体が非表示なら一緒に消える。
     * v2.3.17: 提供元表記は必須表示のため、[showAttribution] の値に関係なく
     * 歌詞が表示されているとき（[showLyrics]）は常に出す（引数は互換のために残す）。
     */
    fun isVisible(showLyrics: Boolean, showAttribution: Boolean): Boolean = showLyrics

    /**
     * v2.3.18: 実際にクレジットを描く位置を決める。
     *
     * 既定の「音楽の右上（[LyricsAttributionPosition.MEDIA_TOP_RIGHT]）」は、音楽欄（MediaSection）が
     * 描画されているときだけそこに出せる。音楽ウィジェットを非表示にしたまま歌詞だけ表示しても
     * 提供元表記が消えないよう、音楽欄が出ていないときは歌詞パネルの右上へフォールバックする。
     */
    fun resolvedPosition(
        attributionPosition: LyricsAttributionPosition,
        musicVisible: Boolean
    ): LyricsAttributionPosition = if (
        attributionPosition == LyricsAttributionPosition.MEDIA_TOP_RIGHT && !musicVisible
    ) {
        LyricsAttributionPosition.LYRICS_TOP_RIGHT
    } else {
        attributionPosition
    }

    /** v2.3.18: クレジットを歌詞パネルの中に描くか（解決後の位置がパネル側のとき）。 */
    fun showsInPanel(attributionPosition: LyricsAttributionPosition, musicVisible: Boolean): Boolean =
        resolvedPosition(attributionPosition, musicVisible) != LyricsAttributionPosition.MEDIA_TOP_RIGHT

    /**
     * 提供元を踏まえてクレジットを出すか（v1.6.0）。
     *
     * v1.6.7: [hasLyrics]（いま画面に出している歌詞があるか）を必須にした。
     * 「歌詞取得中…」のあいだや、歌詞が無い曲・インスト曲・通信失敗のときは、
     * 前に出した曲の提供元が残っていてもクレジットを出さない。
     *
     * v2.3.17: すべての提供元のクレジットを必須表示にしたため、
     * [showAttribution] の値（古い設定の OFF）に関係なく、歌詞を表示しているときは必ず出す
     * （引数は互換のために残す）。
     */
    fun isVisibleFor(
        provider: LyricsProvider,
        showLyrics: Boolean,
        showAttribution: Boolean,
        hasLyrics: Boolean
    ): Boolean = showLyrics && hasLyrics

    /** 設定画面に並べる提供元の一覧（v2.3.17: クレジットは全提供元で常に表示）。 */
    fun settingsSummary(provider: LyricsProvider): String =
        if (provider.attributionRequired) {
            "${provider.description}（クレジット表示は必須）"
        } else {
            provider.description
        }

    /**
     * v2.2.9: クレジット文字にインラインで付けるリンク。
     *  - Unison: 「Lyrics from Unison」→ 曲ページ、投稿者名 → プロフィール（取れた値があるときだけ）
     *  - LRC.RED: 「lrc.red」→ https://lrc.red（リンク義務）
     *  - lrcmux: 元提供元名 → 元提供元の URL（取れたときだけ）
     */
    fun linksFor(song: LyricsSong): List<AttributionLink> = when (song.provider) {
        LyricsProvider.UNISON -> listOfNotNull(
            song.metadata.providerUrl?.takeIf { it.isNotBlank() }?.let {
                AttributionLink(LyricsProvider.UNISON.attributionLabel, it)
            },
            song.metadata.submitter?.takeIf { it.isNotBlank() }?.let { name ->
                song.metadata.submitterUrl?.takeIf { it.isNotBlank() }?.let { AttributionLink(name, it) }
            }
        )
        LyricsProvider.LRC_RED -> listOf(AttributionLink("lrc.red", LyricsProvider.LRC_RED.siteUrl))
        LyricsProvider.LRCMUX -> listOfNotNull(
            song.metadata.sourceName?.takeIf { it.isNotBlank() }?.let { name ->
                song.metadata.providerUrl?.takeIf { it.isNotBlank() }?.let { AttributionLink(name, it) }
            }
        )
        else -> emptyList()
    }

    /**
     * v2.2.10: 歌詞拡大モードの2行クレジットを、表示中の歌詞（[song]）のメタデータから作る。
     *
     *  - 上段：`submitted by <投稿者>`（Unison の submitter、AMLL の authorUsernames など。
     *    投稿者が無い提供元は null で、下段の提供元だけを出す）。
     *  - 下段：提供元のクレジット（`Lyrics from Unison` など）。
     *  - インラインリンク：投稿者名 → 投稿者プロフィール、提供元 → 曲ページ/提供元サイト
     *    （値が取れていない URL は作らない）。
     */
    fun creditStackFor(song: LyricsSong): LyricsCreditStack {
        val metadata = song.metadata
        val submitterName = metadata.submitter?.takeIf { it.isNotBlank() }
        val submitterUrl = metadata.submitterUrl?.takeIf { it.isNotBlank() }
        val submitterLink = if (submitterName != null && submitterUrl != null) {
            AttributionLink(submitterName, submitterUrl)
        } else {
            null
        }
        val providerLinks = linksFor(song).filterNot { it == submitterLink }
        return LyricsCreditStack(
            submitterLine = metadata.submitterAttributionLine,
            submitterLinks = listOfNotNull(submitterLink),
            providerLine = song.provider.attributionLabel,
            providerLinks = providerLinks
        )
    }

    /**
     * v2.2.9: 提供元シートに並べるリンク（曲ページ・投稿者・出典）。
     * 値が無いものは作らない（URL を捊造しない）。
     */
    fun sheetLinksFor(song: LyricsSong): List<AttributionLink> {
        val links = ArrayList<AttributionLink>()
        val metadata = song.metadata
        when (song.provider) {
            LyricsProvider.UNISON -> {
                metadata.providerUrl?.takeIf { it.isNotBlank() }?.let {
                    links += AttributionLink("Unison の曲ページを開く", it)
                }
                metadata.submitterUrl?.takeIf { it.isNotBlank() }?.let { url ->
                    val name = metadata.submitter?.takeIf { it.isNotBlank() } ?: "投稿者"
                    links += AttributionLink("投稿者 $name を見る", url)
                }
            }
            LyricsProvider.LRC_RED -> {
                links += AttributionLink("lrc.red を開く", LyricsProvider.LRC_RED.siteUrl)
            }
            LyricsProvider.LRCMUX -> {
                metadata.sourceName?.takeIf { it.isNotBlank() }?.let { name ->
                    metadata.providerUrl?.takeIf { it.isNotBlank() }?.let {
                        links += AttributionLink("$name を開く", it)
                    }
                }
                links += AttributionLink("lrcmux を開く", LyricsProvider.LRCMUX.siteUrl)
            }
            LyricsProvider.LOCAL -> Unit
            else -> {
                val url = song.provider.siteUrl
                if (url.isNotBlank()) {
                    links += AttributionLink("${song.provider.displayName} を開く", url)
                }
            }
        }
        return links
    }
}

/**
 * v2.2.9: URL をブラウザで開く（DreamService からでも動くよう FLAG_ACTIVITY_NEW_TASK を付ける）。
 * ブラウザが無い・開けない端末では例外を握って何もしない。
 */
@Composable
internal fun rememberUrlOpener(): (String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { url ->
            if (url.isNotBlank()) {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                } catch (_: Exception) {
                    // 開けない端末では何もしない
                }
            }
        }
    }
}

/**
 * v2.2.10: 歌詞拡大モード用の2行クレジット表示。
 *
 * 上段に投稿者（`submitted by 名前`）、下段に提供元（`Lyrics from Unison`）を縦に並べる。
 * 投稿者が分からない提供元は下段の提供元だけを出す。
 *
 * タップできるとき（[onClick] が渡されているとき）は、見た目は小さく控えめのまま、
 * タッチ領域を最低 [LyricsAttribution.MIN_TOUCH_DP] dp 確保する（提供元切り替えシートを開く）。
 * 各行のインラインリンク（投稿者プロフィール・曲ページなど）は従来どおりタップで開く。
 * 右端・左端の揃えは [horizontalAlignment] で指定する（幅は中身に合わせるので、
 * 横並びの Row の中に置いても曲名・歌手名の幅を奪わない）。
 */
@Composable
internal fun LyricsAttributionStack(
    credit: LyricsCreditStack,
    color: Color,
    fontSize: TextUnit = LyricsAttribution.FONT_SIZE_SP.sp,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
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
    val urlOpener = rememberUrlOpener()
    val linkListener = remember(urlOpener) {
        androidx.compose.ui.text.LinkInteractionListener { annotation ->
            (annotation as? LinkAnnotation.Url)?.url?.let(urlOpener)
        }
    }
    Column(
        modifier = modifier.then(clickModifier),
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
    ) {
        credit.submitterLine?.takeIf { it.isNotBlank() }?.let { line ->
            CreditLineText(
                text = line,
                links = credit.submitterLinks,
                color = color,
                fontSize = fontSize,
                linkListener = linkListener
            )
        }
        CreditLineText(
            text = credit.providerLine,
            links = credit.providerLinks,
            color = color,
            fontSize = fontSize,
            linkListener = linkListener
        )
    }
}

/** 2行クレジットの1行ぶん（1行・折り返しなし。インラインリンクを埋め込む）。 */
@Composable
private fun CreditLineText(
    text: String,
    links: List<AttributionLink>,
    color: Color,
    fontSize: TextUnit,
    linkListener: androidx.compose.ui.text.LinkInteractionListener
) {
    val annotated = rememberCreditText(text, links, color, linkListener)
    Text(
        text = annotated,
        color = color,
        fontSize = fontSize,
        fontWeight = FontWeight.Normal,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}

/** クレジット文字にインラインリンクを埋め込んだ [AnnotatedString] を作る（見つからないリンクは無視）。 */
@Composable
private fun rememberCreditText(
    text: String,
    links: List<AttributionLink>,
    color: Color,
    linkListener: androidx.compose.ui.text.LinkInteractionListener
): AnnotatedString = remember(text, links, color, linkListener) {
    if (links.isEmpty()) {
        AnnotatedString(text)
    } else {
        val linkStyle = SpanStyle(
            color = color,
            textDecoration = TextDecoration.Underline,
            fontWeight = FontWeight.Medium
        )
        buildAnnotatedString {
            var cursor = 0
            links.forEach { link ->
                if (link.text.isEmpty()) return@forEach
                val index = text.indexOf(link.text, cursor)
                if (index < 0) return@forEach
                append(text.substring(cursor, index))
                withLink(LinkAnnotation.Url(link.url, TextLinkStyles(style = linkStyle), linkListener)) {
                    append(link.text)
                }
                cursor = index + link.text.length
            }
            append(text.substring(cursor))
        }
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
    /** v2.3.6: 幅の上限に当たったときの末の見せ方（既定は従来の Clip）。 */
    overflow: TextOverflow = TextOverflow.Clip,
    onClick: (() -> Unit)? = null,
    /** v2.2.9: クレジット内の一部をインラインリンクとしてタップできるようにする。 */
    links: List<AttributionLink> = emptyList()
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
    val urlOpener = rememberUrlOpener()
    val linkListener = remember(urlOpener) {
        androidx.compose.ui.text.LinkInteractionListener { annotation ->
            (annotation as? LinkAnnotation.Url)?.url?.let(urlOpener)
        }
    }
    val annotated = rememberCreditText(text, links, color, linkListener)
    Box(
        modifier = modifier.then(clickModifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = annotated,
            color = color,
            fontSize = fontSize,
            fontWeight = FontWeight.Normal,
            textAlign = textAlign,
            maxLines = 1,
            softWrap = false,
            overflow = overflow,
            modifier = if (textAlign != null) Modifier.fillMaxWidth() else Modifier
        )
    }
}
