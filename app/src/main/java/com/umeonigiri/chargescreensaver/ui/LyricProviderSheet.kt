package com.umeonigiri.chargescreensaver.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import com.umeonigiri.chargescreensaver.lyrics.LyricProviderAvailability
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.LyricsUiState
import kotlinx.coroutines.launch

/**
 * 提供元シートの下スワイプ閉じの基準（v2.3.6）。
 *
 * つまみ（上部のバー）を下にドラッグすると、シート全体が指に追従して下がる。
 * 離した位置がこの距離以上か、下向きの速度がしきい値以上なら、そのまま下へ
 * スライドアウトして閉じる（[LyricProviderSheet] の onDismiss）。
 * しきい値未満なら元の位置へスプリングで戻る。
 */
internal object LyricProviderSheetStyle {
    /** これ以上下に引いて離したら閉じる距離（dp）。 */
    const val DISMISS_DISTANCE_DP = 88f

    /** これ以上の速さ（dp/秒）で下へ振り切ったら距離に関係なく閉じる。 */
    const val DISMISS_FLING_VELOCITY_DP_PER_S = 900f

    /** 下へスライドアウトして閉じる時間（ms・アプリ全体の0.75倍速を掛ける）。 */
    const val DISMISS_BASE_MS = 180

    /** しきい値未満で指を離したとき元の位置へ戻るスプリングの硬さ（M3 標準）。 */
    const val RETURN_STIFFNESS = Spring.StiffnessMediumLow

    /**
     * v2.5.1: シートの最大高さ（画面の高さに対する割合）。
     *
     * 本番のスクリーンセーバー（DreamService）では、シートが上端いっぱいまで伸びると
     * ドラッグハンドルがシステムの上端スワイプ領域（通知シェード／コントロールセンター）に
     * 重なり、下スワイプで閉じようとしてもコントロールセンターが開いて詰んでいた。
     * 画面の 86% までに抑えて、上端に必ず安全な余白を残す。
     */
    const val MAX_HEIGHT_RATIO = 0.86f

    /** 上端に確保する最低限の余白（dp）。ステータスバーが 0 の DreamService でも確保する。 */
    const val MIN_TOP_GAP_DP = 24f

    fun dismissMillis(): Int = DISMISS_BASE_MS.motionMillis()
}

/**
 * 歌詞提供元の切り替えシート（v2.2.5）。
 *
 * `Lyrics by 〜` のクレジットをタップすると開く、画面内のボトムシート。
 * DreamService（端末のスクリーンセーバー）のウィンドウ内でもそのまま動くよう、
 * 別ウィンドウの Dialog は使わず同じ画面の最前面に重ねて描く。
 *
 *  - 先頭の「自動（既定の優先順位）」は、設定の順（[autoProviders]）で最良の歌詞を探す。
 *  - その下に通信する提供元をすべて並べ、選ぶとその曲だけその提供元で取り直す。
 *  - v2.2.6: 現在の曲で歌詞があると確認できた提供元（[LyricProviderAvailability.AVAILABLE]）
 *    だけを通常の明るさで表示し、それ以外（確認中・見つからず・未確認）は暗く表示する。
 *    暗い提供元もタップして手動選択できる。
 *  - 「自分のファイル」も選択肢に並べ、取り込み済みの歌詞がある曲では明るく表示する。
 *  - いま表示中の提供元と、選択中の行に印を付ける。
 *  - 取得中・見つからない等の状態は上部の1行に出す（見つからなくてもシートは開いたままで、
 *    別の提供元をすぐ選び直せる）。
 */
@Composable
internal fun LyricProviderSheet(
    visible: Boolean,
    songTitle: String,
    songArtist: String,
    /** 設定でONになっている提供元（自動の優先順位）。 */
    autoProviders: List<LyricsProvider>,
    /** いまの曲で選んでいる提供元（null = 自動）。 */
    selectedProvider: LyricsProvider?,
    lyricsState: LyricsUiState,
    onSelect: (LyricsProvider?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /** v2.2.6: いまの曲の提供元ごとの確認状態（未取得の提供元は CHECKING 扱い）。 */
    availability: Map<LyricsProvider, LyricProviderAvailability> = emptyMap()
) {
    // v2.2.9: シートを開いている間の Android の戻る操作（ジェスチャー／戻るボタン）は
    //   充電画面やプレビューを閉じず、この提供元選択シートだけを閉じる。
    //   このシートは画面の最後に重ねて描くので、プレビューやプレーヤーモードの戻る処理より
    //   後に登録され、優先して呼ばれる。DreamService には dispatcher が無いので、
    //   あるときだけ登録する。
    if (LocalOnBackPressedDispatcherOwner.current != null) {
        BackHandler(enabled = visible) { onDismiss() }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)) + slideInVertically(tween(260)) { it / 3 },
        exit = fadeOut(tween(140)) + slideOutVertically(tween(200)) { it / 3 },
        modifier = modifier
    ) {
        // v2.3.6: つまみ（上部のバー）を下にスライドすると、シート全体が指に追従して下がり、
        //   しきい値を超えて離すと下へスライドアウトして閉じる（依頼「歌詞の提供元出してる時に
        //   バーを下にスライドしたら下に消えるようにしてほしい」）。
        //   ドラッグ中はシートを translationY で動かし、幕も同じ割合で薄くする。
        val scope = rememberCoroutineScope()
        var sheetHeightPx by remember { mutableIntStateOf(0) }
        var dragOffsetPx by remember { mutableFloatStateOf(0f) }
        var dismissing by remember { mutableStateOf(false) }
        LaunchedEffect(visible) {
            if (visible) {
                dragOffsetPx = 0f
                dismissing = false
            }
        }
        val dragProgress = if (sheetHeightPx > 0) {
            (dragOffsetPx / sheetHeightPx).coerceIn(0f, 1f)
        } else {
            0f
        }
        Box(modifier = Modifier.fillMaxSize()) {
            // 幕：タップで閉じる。背後の画面（終了タップや再生操作）へは通さない。
            //   下スワイプ中はシートの下がり具合に合わせて薄くする（v2.3.6）。
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .testTag("lyricProviderScrim")
                    .background(Color.Black.copy(alpha = 0.52f * (1f - dragProgress)))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = "歌詞の提供元を閉じる",
                        onClick = onDismiss
                    )
            )
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
            ) {
                val colors = MaterialTheme.colorScheme
                val density = LocalDensity.current
                // v2.5.1: 画面の上端に必ず安全な余白を残し、シートの最大高さを 86% に抑える。
                //   本番の DreamService では上端のドラッグハンドルがシステムのスワイプ領域に
                //   重なると、下スワイプでコントロールセンターが開いて閉じられなくなるため。
                val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val minTopGap = LyricProviderSheetStyle.MIN_TOP_GAP_DP.dp
                val topSafeGap = maxOf(
                    maxHeight * (1f - LyricProviderSheetStyle.MAX_HEIGHT_RATIO),
                    statusTop + minTopGap
                )
                val sheetMaxHeight = (maxHeight - topSafeGap).coerceAtLeast(180.dp)
                val dismissDistancePx = with(density) {
                    LyricProviderSheetStyle.DISMISS_DISTANCE_DP.dp.toPx()
                }
                val dismissVelocityPx = with(density) {
                    LyricProviderSheetStyle.DISMISS_FLING_VELOCITY_DP_PER_S.dp.toPx()
                }
                // 指を離したときの処理：しきい値以上なら下へスライドアウトして閉じる、
                //   未満なら元の位置へ戻す。
                fun settleDrag(velocity: Float) {
                    if (dismissing) return
                    val dragged = dragOffsetPx
                    val shouldDismiss = dragged >= dismissDistancePx || velocity >= dismissVelocityPx
                    if (shouldDismiss) {
                        dismissing = true
                        val target = sheetHeightPx.coerceAtLeast(1).toFloat()
                        scope.launch {
                            animate(
                                initialValue = dragged,
                                targetValue = target,
                                animationSpec = tween(
                                    durationMillis = LyricProviderSheetStyle.dismissMillis()
                                ),
                                block = { value, _ -> dragOffsetPx = value }
                            )
                            onDismiss()
                        }
                    } else if (dragged > 0f) {
                        scope.launch {
                            animate(
                                initialValue = dragged,
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = LyricProviderSheetStyle.RETURN_STIFFNESS
                                ),
                                block = { value, _ -> dragOffsetPx = value }
                            )
                        }
                    }
                }
                val sheetDragState = rememberDraggableState { delta ->
                    if (!dismissing) {
                        // 下方向（正）だけに追従し、上へは引っ張らない。
                        dragOffsetPx = (dragOffsetPx + delta).coerceAtLeast(0f)
                    }
                }
                Surface(
                    color = colors.surfaceContainerHigh,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    tonalElevation = 3.dp,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = sheetMaxHeight)
                        .testTag("lyricProviderSheet")
                        .onSizeChanged { sheetHeightPx = it.height }
                        .graphicsLayer { translationY = dragOffsetPx }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CcSpace.L)
                            .padding(top = 0.dp, bottom = CcSpace.L)
                    ) {
                        // つまみとタイトル行（× 含む）だけをドラッグ領域にする。
                        //   一覧のスクロールや出典リンクのタップとは別の領域なので競合しない。
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .draggable(
                                    state = sheetDragState,
                                    orientation = Orientation.Vertical,
                                    onDragStopped = { velocity -> settleDrag(velocity) }
                                )
                                .testTag("lyricProviderDragArea")
                        ) {
                            // つまみ（見た目は細いバー。触りやすいよう、上下に余白を取った 24dp の領域）
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(24.dp)
                                    .testTag("lyricProviderHandle"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(36.dp)
                                        .height(4.dp)
                                        .background(
                                            colors.onSurfaceVariant.copy(alpha = 0.45f),
                                            RoundedCornerShape(50)
                                        )
                                )
                            }
                            Spacer(modifier = Modifier.height(CcSpace.Hair))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "歌詞の提供元",
                                    color = colors.onSurface,
                                    fontSize = CcType.SheetTitle.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                // v2.5.1: つまみが効かない環境でも確実に閉じられる × ボタン。
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .size(CcTouch.CompactMin)
                                        .testTag("lyricProviderClose")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "閉じる",
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(CcSpace.XL)
                                    )
                                }
                            }
                        }
                        if (songTitle.isNotBlank()) {
                            val songLine = if (songArtist.isNotBlank()) {
                                "$songTitle — $songArtist"
                            } else {
                                songTitle
                            }
                            Text(
                                text = songLine,
                                color = colors.onSurfaceVariant,
                                fontSize = CcType.Label.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(CcSpace.S))
                        Text(
                            text = providerSheetStatus(lyricsState, selectedProvider, availability),
                            color = colors.primary,
                            fontSize = CcType.Label.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.testTag("lyricProviderStatus")
                        )
                        // v2.2.9: 表示中の歌詞の出典・投稿者リンク（Unison / LRC.RED のリンク義務など）。
                        val readySong = (lyricsState as? LyricsUiState.Ready)?.song
                        if (readySong != null) {
                            ProviderSourceLinks(
                                attributionText = readySong.metadata.attributionText,
                                links = LyricsAttribution.sheetLinksFor(readySong)
                            )
                        }
                        Spacer(modifier = Modifier.height(CcSpace.S))
                        // 一覧は残りの高さに収め、足りない分だけスクロールする。
                        //   weight(1f, fill = false) で中身が短いときはシートを余計に伸ばさない。
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // 自動（既定の優先順位）
                            ProviderOptionRow(
                                title = "自動",
                                subtitle = if (autoProviders.isEmpty()) {
                                    "有効な提供元がありません"
                                } else {
                                    autoProviders.joinToString(" → ") { it.displayName }
                                },
                                selected = selectedProvider == null,
                                showing = selectedProvider == null && lyricsState is LyricsUiState.Ready,
                                badgeText = null,
                                onClick = { onSelect(null) }
                            )
                            // 各提供元（通信するものすべて6つ。設定OFFのものも個別指定なら選べる）
                            val activeNow = (lyricsState as? LyricsUiState.Ready)?.song?.provider
                            LyricsProvider.SELECTABLE_ORDER.forEach { provider ->
                                val isActive = provider in autoProviders
                                val state = availability[provider] ?: LyricProviderAvailability.CHECKING
                                ProviderOptionRow(
                                    title = provider.displayName,
                                    selected = selectedProvider == provider,
                                    showing = activeNow == provider,
                                    badgeText = availabilityBadge(state, if (isActive) null else "設定OFF"),
                                    dimmed = !state.isAvailable,
                                    onClick = { onSelect(provider) }
                                )
                            }
                            // 自分のファイル（v2.2.6）。取り込み済みの歌詞がある曲なら明るく表示する。
                            val localState = availability[LyricsProvider.LOCAL]
                                ?: LyricProviderAvailability.CHECKING
                            ProviderOptionRow(
                                title = LyricsProvider.LOCAL.displayName,
                                selected = selectedProvider == LyricsProvider.LOCAL,
                                showing = activeNow == LyricsProvider.LOCAL,
                                badgeText = availabilityBadge(localState, null),
                                dimmed = !localState.isAvailable,
                                onClick = { onSelect(LyricsProvider.LOCAL) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * v2.2.9: 表示中の歌詞の出典リンク（提供元シート内）。
 *
 * Unison は規約どおり「Lyrics from Unison」→曲ページと「投稿者名」→プロフィールのリンクを、
 * LRC.RED は lrc.red へのリンクを、その他の提供元も出典を開けるボタンを出す。
 * 値が取れていないリンクは作らない（URL を捊造しない）。
 */
@Composable
private fun ProviderSourceLinks(
    attributionText: String,
    links: List<AttributionLink>
) {
    val colors = MaterialTheme.colorScheme
    val openUrl = rememberUrlOpener()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(CcSpace.Hair)
    ) {
        Text(
            text = attributionText,
            color = colors.onSurfaceVariant,
            fontSize = CcType.Caption.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("lyricProviderAttribution")
        )
        links.forEach { link ->
            TextButton(
                onClick = { openUrl(link.url) },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = CcSpace.XS,
                    vertical = 0.dp
                ),
                // v2.3.16: 28dp は最小タップ領域（44dp）を下回っていたため 44dp へ拡大。
                modifier = Modifier
                    .heightIn(min = CcTouch.CompactMin)
                    .testTag("lyricProviderLink_${link.text}")
            ) {
                Text(
                    text = link.text,
                    color = colors.primary,
                    fontSize = CcType.Label.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** シート上部に出す、いまの状態の1行。 */
internal fun providerSheetStatus(
    state: LyricsUiState,
    selected: LyricsProvider?,
    availability: Map<LyricsProvider, LyricProviderAvailability> = emptyMap()
): String = when (state) {
    LyricsUiState.Loading -> "歌詞を取得中…"
    is LyricsUiState.Ready -> "${state.song.provider.attributionLabel}・同期 ${state.song.synced.size}行"
    LyricsUiState.Hidden -> if (selected != null) {
        when (availability[selected]) {
            LyricProviderAvailability.UNKNOWN -> "歌詞を確認できませんでした（通信エラー）"
            LyricProviderAvailability.CHECKING -> "確認中…"
            else -> "歌詞が見つかりません"
        }
    } else {
        "歌詞は表示されていません"
    }
}

/** 確認状態の短いバッジ文字（AVAILABLE のときは何も出さない）。 */
private fun availabilityBadge(state: LyricProviderAvailability, settingsLabel: String?): String? {
    val stateLabel = availabilityStateLabel(state)
    return listOfNotNull(stateLabel, settingsLabel).joinToString("・").ifBlank { null }
}

/** 確認状態の短い説明（AVAILABLE は通常の明るさなのでバッジなし）。 */
private fun availabilityStateLabel(state: LyricProviderAvailability): String? = when (state) {
    LyricProviderAvailability.AVAILABLE -> null
    LyricProviderAvailability.CHECKING -> "確認中…"
    LyricProviderAvailability.NOT_FOUND -> "歌詞なし"
    LyricProviderAvailability.UNKNOWN -> "未確認"
}

@Composable
private fun ProviderOptionRow(
    title: String,
    selected: Boolean,
    showing: Boolean,
    badgeText: String?,
    onClick: () -> Unit,
    subtitle: String? = null,
    /** v2.2.6: 歌詞があると確認できていない提供元は暗く表示する（選択自体は可能）。 */
    dimmed: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = if (selected) colors.primaryContainer else colors.surfaceContainer,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        shape = RoundedCornerShape(CcRadius.Row),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lyricProviderOption_$title")
            .alpha(if (dimmed) 0.45f else 1f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = CcSpace.M, vertical = CcSpace.M),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 選択印（丸＋チェック）
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .then(
                        if (selected) {
                            Modifier.background(colors.primary, CircleShape)
                        } else {
                            Modifier.border(1.5.dp, colors.outline, CircleShape)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "選択中",
                        tint = colors.onPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(CcSpace.M))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                        fontSize = CcType.RowTitle.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showing) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "表示中",
                            color = colors.primary,
                            fontSize = CcType.Micro.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (badgeText != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = badgeText,
                            color = colors.onSurfaceVariant.copy(alpha = CcAlpha.Caption),
                            fontSize = CcType.Micro.sp,
                            maxLines = 1
                        )
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = if (selected) {
                            colors.onPrimaryContainer.copy(alpha = CcAlpha.Secondary)
                        } else {
                            colors.onSurfaceVariant
                        },
                        fontSize = CcType.Caption.sp,
                        lineHeight = 14.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
