package com.umeonigiri.chargescreensaver.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.umeonigiri.chargescreensaver.data.AtMusicArtist
import com.umeonigiri.chargescreensaver.data.AtMusicPeriod
import com.umeonigiri.chargescreensaver.data.AtMusicSnapshot
import com.umeonigiri.chargescreensaver.data.AtMusicSong
import com.umeonigiri.chargescreensaver.data.AtMusicText
import java.io.File
import java.io.FileOutputStream
import java.util.Random

/**
 * v2.5.28: at Music の「統計カード」共有画像。
 *
 * うらん（@zip629）の『Music Widget』v4.0.2 の ShareCard.kt を、承諾を得て
 * ChargeClock の at Music 用に移植したもの（9:16・1080×1920 基本）。
 *
 *  - テーマ連動（モノクロ＋差し色1色）・テーマ色のマット地＋大きなランダム M3 Expressive 図形
 *  - 「at Music」見出し・期間・再生時間の大きな数字・順位数字は Anton（SIL OFL）
 *  - よく聴いた曲トップ3は 1〜3位の M3 図形バッジ（RankBadgeShapes）を縦一列に整列
 *  - よく聴いたアーティストトップ3は細い区切り線の行・右揃えの数字
 *  - 波グラフ（棒＋矢印）は廃止（v4.0-beta3.0 と同じ）
 *
 * **アルバムアートは入れない**（外部へ渡るのは曲名・アーティスト名・回数・時間だけ）。
 * 画像はアプリのキャッシュ（`cacheDir/share/`）に書き、[FileProvider] 経由の
 * `ACTION_SEND` で共有シートを開く。渡るのは本人が共有シートで選んだ相手だけ。
 */
internal object AtMusicShareCard {

    const val WIDTH = 1080

    /** v4.0.2: 共有カードの基本の高さ。スマホの画面と同じ 9:16（1080×1920）。 */
    const val HEIGHT = 1920

    private const val MARGIN = 64f
    private const val CARD_RIGHT = WIDTH - MARGIN

    /** 共有画像をキャッシュに残しておく期間（7日）。 */
    internal const val SHARE_KEEP_MS = 7L * 24L * 60L * 60L * 1000L

    /** v4.0.2: 1枚の配置（純粋計算の結果）。 */
    data class ShareLayout(
        val width: Int,
        val height: Int,
        val headerBaseline: Float,
        val periodBaseline: Float,
        val captionBaseline: Float,
        val heroBaseline: Float,
        val heroScale: Float,
        val heroRight: Float,
        val songsTitleBaseline: Float,
        val songsStartY: Float,
        val songRowStep: Float,
        val songBadgeSize: Float,
        val artistsTitleBaseline: Float,
        val artistsStartY: Float,
        val artistRowStep: Float,
        val footerBaseline: Float
    )

    /** カードに載る文字（テスト用。「アルバムアートを入れない」こともここで確かめる）。 */
    data class Labels(
        val period: String,
        val duration: String,
        val plays: String,
        val songsTitle: String,
        val artistsTitle: String,
        val footer: String,
        val songLines: List<String>,
        val artistLines: List<String>
    )

    /** 文字だけを組み立てる（Context を使わないので、そのままテストできる）。 */
    fun labels(snapshot: AtMusicSnapshot): Labels = Labels(
        period = AtMusicText.shortPeriodText(snapshot.period),
        duration = AtMusicText.durationText(snapshot.totalSeconds),
        plays = "${AtMusicText.playsText(snapshot.totalPlays)} 再生",
        songsTitle = "よく聴いた曲",
        artistsTitle = "よく聴いたアーティスト",
        footer = "ChargeClock · at Music",
        songLines = snapshot.songs.take(5).map { song ->
            "${song.title} · ${AtMusicText.playsText(song.plays)}"
        },
        artistLines = snapshot.artists.take(5).map { artist ->
            "${artist.artist} · ${AtMusicText.playsAndTimeText(artist.plays, artist.seconds)}"
        }
    )

    /**
     * v4.0.2: 9:16 の基本レイアウトを組む。
     * ヒーロー文字は「右端（[CARD_RIGHT]）に収まる最大の縮小率」だけを見て決める
     * （4桁時間でも画面外へはみ出さない）。
     */
    internal fun computeLayout(
        songCount: Int,
        artistCount: Int,
        heroRightAt: (Float) -> Float
    ): ShareLayout {
        val scales = floatArrayOf(1f, 0.88f, 0.78f, 0.68f, 0.58f, 0.50f)
        var heroScale = scales.last()
        var heroRight = heroRightAt(heroScale)
        for (sc in scales) {
            val right = heroRightAt(sc)
            if (right <= CARD_RIGHT - 4f) {
                heroScale = sc
                heroRight = right
                break
            }
        }
        if (heroRight > CARD_RIGHT - 4f) {
            heroRight = CARD_RIGHT - 4f
        }

        val top = 96f
        val headerBaseline = top + 88f
        // 期間は見出し「at Music」の右に下端揃えで置くので、専用の行は使わない。
        val periodBaseline = headerBaseline
        val captionBaseline = headerBaseline + 128f
        val heroBaseline = captionBaseline + 172f
        val gapAfterHero = 100f

        // 曲名・順位のバッジ・行間を大きくして、共有カードでも力強く読めるように。
        val songRowStep = 168f
        val songBadgeSize = 122f
        val artistRowStep = 144f
        val songsTitleBaseline = heroBaseline + gapAfterHero
        val songsStartY = songsTitleBaseline + 34f
        val songsHeight = songCount.coerceAtLeast(1) * songRowStep
        val artistsTitleBaseline = songsStartY + songsHeight + 54f
        val artistsStartY = artistsTitleBaseline + 40f
        val artistsHeight = artistCount.coerceAtLeast(1) * artistRowStep
        val naturalBottom = artistsStartY + artistsHeight + 40f

        val baseHeight = HEIGHT.toFloat()
        val footerBaseline = maxOf(baseHeight - 84f, naturalBottom + 36f)
        val height = maxOf(HEIGHT, (footerBaseline + 84f).toInt())

        // 中身が少ないときは、余った縦の余白をセクションの間に配分して下まで自然に見せる。
        var sTitle = songsTitleBaseline
        var sStart = songsStartY
        var aTitle = artistsTitleBaseline
        var aStart = artistsStartY
        if (height == HEIGHT && naturalBottom < footerBaseline - 84f - 40f) {
            val extra = footerBaseline - 84f - naturalBottom
            val shiftSongs = extra * 0.35f
            val shiftArtists = extra * 0.45f
            sTitle += shiftSongs
            sStart += shiftSongs
            aTitle += shiftSongs + shiftArtists
            aStart += shiftSongs + shiftArtists
        }
        return ShareLayout(
            width = WIDTH,
            height = height,
            headerBaseline = headerBaseline,
            periodBaseline = periodBaseline,
            captionBaseline = captionBaseline,
            heroBaseline = heroBaseline,
            heroScale = heroScale,
            heroRight = heroRight,
            songsTitleBaseline = sTitle,
            songsStartY = sStart,
            songRowStep = songRowStep,
            songBadgeSize = songBadgeSize,
            artistsTitleBaseline = aTitle,
            artistsStartY = aStart,
            artistRowStep = artistRowStep,
            footerBaseline = footerBaseline
        )
    }

    /** ヒーロー（時間・分・単位）の文字サイズ（[scale] 倍）。 */
    private fun heroHoursSize(anton: Typeface?, scale: Float): Float =
        (if (anton != null) 168f else 118f) * scale

    private fun heroMinutesSize(anton: Typeface?, scale: Float): Float =
        (if (anton != null) 124f else 92f) * scale

    private fun heroUnitSize(scale: Float): Float = 38f * scale

    /** v4.0.2: ヒーロー文字列（「1,000時間 59分」）の右端（px）を実測する。 */
    internal fun measureHeroRight(
        context: Context,
        totalSeconds: Long,
        scale: Float,
        anton: Typeface? = AtMusicFont.typeface(context)
    ): Float {
        val (hours, minutes) = AtMusicText.heroParts(totalSeconds)
        val bold = Typeface.create("sans-serif", Typeface.BOLD)
        val hoursPaint = paint(heroHoursSize(anton, scale), 0, anton ?: bold)
        val minutesPaint = paint(heroMinutesSize(anton, scale), 0, anton ?: bold)
        val unitPaint = paint(heroUnitSize(scale), 0, bold)
        var cursor = MARGIN + 2f
        cursor += hoursPaint.measureText(hours.toString()) + 10f * scale
        cursor += unitPaint.measureText("時間") + 22f * scale
        cursor += minutesPaint.measureText(minutes.toString()) + 10f * scale
        cursor += unitPaint.measureText("分")
        return cursor
    }

    /**
     * 1枚の PNG（幅 [WIDTH]、基本の高さ [HEIGHT] = 9:16）を描く。
     * [seed] は背景図形と1〜3位バッジの図形を選ぶ乱数シード。
     * [theme] は画面の AtMusicTheme（ライト/ダーク・テーマ色・アルバム色）に連動する。
     */
    fun render(
        context: Context,
        snapshot: AtMusicSnapshot,
        theme: AtMusicThemeColors,
        seed: Long = Random().nextLong()
    ): Bitmap {
        val text = labels(snapshot)
        val songs = snapshot.songs.filter { it.plays > 0 }.take(3)
        val artists = snapshot.artists.take(3)

        val backdropShapes = AtMusicShapes.backdrop(seed)
        val rankShapes = RankBadgeShapes.shuffled(seed)
        val anton = AtMusicFont.typeface(context)

        val layout = computeLayout(songs.size, artists.size) { scale ->
            measureHeroRight(context, snapshot.totalSeconds, scale, anton)
        }
        val bitmap = Bitmap.createBitmap(layout.width, layout.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(theme.background)
        AtMusicShapes.drawBackdrop(
            canvas = canvas,
            width = layout.width.toFloat(),
            height = layout.height.toFloat(),
            shapes = backdropShapes,
            strokeColor = theme.shapeStroke,
            fillColor = theme.shapeFill
        )

        val regular = Typeface.create("sans-serif", Typeface.NORMAL)
        val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val bold = Typeface.create("sans-serif", Typeface.BOLD)

        // ---- 見出し「at Music」＋期間（右・下端揃え） ----
        val titleText = "at Music"
        val titlePaint = if (anton != null) paint(92f, theme.ink, anton) else paint(60f, theme.ink, bold)
        canvas.drawText(titleText, MARGIN, layout.headerBaseline, titlePaint)
        val titleWidth = titlePaint.measureText(titleText)
        val periodPaint = paint(64f, theme.ink, anton ?: bold).apply { textAlign = Paint.Align.RIGHT }
        val periodMax = CARD_RIGHT - 2f - (MARGIN + titleWidth + 36f)
        if (periodMax > 80f) {
            fitTextSize(periodPaint, text.period, periodMax, 34f)
            canvas.drawText(text.period, CARD_RIGHT - 2f, layout.headerBaseline, periodPaint)
        }

        // ---- 再生時間（水平） ----
        canvas.drawText("再生時間", MARGIN + 3f, layout.captionBaseline, paint(34f, theme.subInk, medium))
        val (hours, minutes) = AtMusicText.heroParts(snapshot.totalSeconds)
        val sc = layout.heroScale
        var cursor = MARGIN + 2f
        val hoursPaint = paint(heroHoursSize(anton, sc), theme.ink, anton ?: bold)
        canvas.drawText(hours.toString(), cursor, layout.heroBaseline, hoursPaint)
        cursor += hoursPaint.measureText(hours.toString()) + 10f * sc
        val unitPaint = paint(heroUnitSize(sc), theme.subInk, bold)
        canvas.drawText("時間", cursor, layout.heroBaseline, unitPaint)
        cursor += unitPaint.measureText("時間") + 22f * sc
        val minutesPaint = paint(heroMinutesSize(anton, sc), theme.ink, anton ?: bold)
        canvas.drawText(minutes.toString(), cursor, layout.heroBaseline, minutesPaint)
        cursor += minutesPaint.measureText(minutes.toString()) + 10f * sc
        canvas.drawText("分", cursor, layout.heroBaseline, unitPaint)

        // ---- よく聴いた曲（トップ3・縦一列整列） ----
        canvas.drawText(text.songsTitle, MARGIN + 3f, layout.songsTitleBaseline, paint(52f, theme.ink, bold))
        drawSongs(
            canvas = canvas,
            songs = songs,
            startY = layout.songsStartY,
            rowStep = layout.songRowStep,
            badgeSize = layout.songBadgeSize,
            font = regular,
            bold = bold,
            anton = anton,
            theme = theme,
            rankShapes = rankShapes
        )

        // ---- よく聴いたアーティスト（トップ3・細い区切り線） ----
        canvas.drawText(text.artistsTitle, MARGIN + 3f, layout.artistsTitleBaseline, paint(52f, theme.ink, bold))
        if (artists.isEmpty()) {
            canvas.drawText(
                "まだ記録がありません", MARGIN + 3f, layout.artistsStartY + 54f,
                paint(36f, theme.subInk, regular)
            )
        } else {
            drawArtists(canvas, artists, layout.artistsStartY, layout.artistRowStep, regular, bold, theme)
        }

        // ---- フッター ----
        canvas.drawText(
            text.footer, MARGIN + 2f, layout.footerBaseline,
            paint(30f, theme.mutedInk, medium)
        )
        return bitmap
    }

    private fun drawSongs(
        canvas: Canvas,
        songs: List<AtMusicSong>,
        startY: Float,
        rowStep: Float,
        badgeSize: Float,
        font: Typeface,
        bold: Typeface,
        anton: Typeface?,
        theme: AtMusicThemeColors,
        rankShapes: List<String>
    ) {
        if (songs.isEmpty()) {
            canvas.drawText("まだ記録がありません", MARGIN + 3f, startY + 54f, paint(36f, theme.subInk, font))
            return
        }
        val textLeft = MARGIN + 4f + badgeSize + 28f
        val playsPaint = paint(42f, theme.mutedInk, bold).apply { textAlign = Paint.Align.RIGHT }
        val playsWidth = playsPaint.measureText("9999回") + 28f
        val textMax = CARD_RIGHT - playsWidth - textLeft
        songs.forEachIndexed { index, song ->
            val rank = index + 1
            val rowTop = startY + index * rowStep
            val badgeRect = RectF(
                MARGIN + 4f,
                rowTop + (rowStep - badgeSize) / 2f,
                MARGIN + 4f + badgeSize,
                rowTop + (rowStep - badgeSize) / 2f + badgeSize
            )
            val colors = rankBadgeColors(rank, theme)
            RankBadgeShapes.draw(
                canvas = canvas,
                id = rankShapes.getOrElse(index) { RankBadgeShapes.IDS[index % RankBadgeShapes.IDS.size] },
                rect = badgeRect,
                fillColor = colors.fill,
                number = rank.toString(),
                numberColor = colors.ink,
                rotationDeg = 0f,
                numberScale = 0.84f,
                strokeColor = if (colors.stroke != 0) colors.stroke else null,
                strokeWidth = if (colors.stroke != 0) 8f else 0f,
                numberTypeface = anton
            )
            val baseline = rowTop + 68f
            val titlePaint = paint(if (rank == 1) 50f else 48f, theme.ink, bold)
            fitTextSize(titlePaint, song.title, textMax, 24f)
            canvas.drawText(ellipsize(titlePaint, song.title, textMax), textLeft, baseline, titlePaint)
            val artistPaint = paint(34f, theme.subInk, font)
            canvas.drawText(
                ellipsize(artistPaint, song.artist, textMax),
                textLeft, baseline + 46f, artistPaint
            )
            playsPaint.color = if (rank == 1) theme.accent else theme.mutedInk
            canvas.drawText(
                AtMusicText.playsText(song.plays), CARD_RIGHT - 4f, baseline + 2f, playsPaint
            )
        }
    }

    private fun drawArtists(
        canvas: Canvas,
        artists: List<AtMusicArtist>,
        startY: Float,
        rowStep: Float,
        font: Typeface,
        bold: Typeface,
        theme: AtMusicThemeColors
    ) {
        val rankPaint = paint(46f, theme.mutedInk, bold)
        val namePaint = paint(48f, theme.ink, bold)
        val detailPaint = paint(34f, theme.subInk, Typeface.create("sans-serif-medium", Typeface.NORMAL))
            .apply { textAlign = Paint.Align.RIGHT }
        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.divider
            strokeWidth = 2f
        }
        artists.forEachIndexed { index, artist ->
            val rank = index + 1
            val rowTop = startY + index * rowStep
            if (index > 0) {
                canvas.drawLine(MARGIN + 2f, rowTop, CARD_RIGHT - 2f, rowTop, divider)
            }
            val baseline = rowTop + 88f
            rankPaint.color = if (rank == 1) theme.accent else theme.mutedInk
            canvas.drawText(rank.toString(), MARGIN + 4f, baseline, rankPaint)
            val detail = "${artist.plays}回・${AtMusicText.durationText(artist.seconds)}"
            val detailWidth = detailPaint.measureText(detail)
            canvas.drawText(detail, CARD_RIGHT - 4f, baseline, detailPaint)
            val nameMax = CARD_RIGHT - 4f - detailWidth - 30f - (MARGIN + 62f)
            canvas.drawText(
                ellipsize(namePaint, artist.artist, nameMax), MARGIN + 62f, baseline, namePaint
            )
        }
    }

    private fun paint(size: Float, color: Int, typeface: Typeface): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            this.typeface = typeface
            textAlign = Paint.Align.LEFT
        }

    /** [maxWidth] に収まるよう、末尾を「…」にする。 */
    internal fun ellipsize(paint: Paint, text: String, maxWidth: Float): String {
        if (maxWidth <= 0f || paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) end--
        return text.substring(0, end) + "…"
    }

    /** 1行に収まるよう文字サイズを縮小する（[minSize] 未満にはしない）。 */
    private fun fitTextSize(paint: Paint, text: String, maxWidth: Float, minSize: Float) {
        if (maxWidth <= 0f) return
        var size = paint.textSize
        while (size > minSize && paint.measureText(text) > maxWidth) {
            size -= 1f
            paint.textSize = size
        }
    }

    // ------------------------------------------------------------ 保存・共有 --

    internal fun shareDir(context: Context): File = File(context.cacheDir, "share")

    /** キャッシュに PNG を書く（`cacheDir/share/at-music-<期間>.png`）。 */
    fun save(context: Context, bitmap: Bitmap, period: AtMusicPeriod): File {
        val dir = shareDir(context).apply { mkdirs() }
        pruneOld(context)
        val name = "at-music-" + period.id.replace(':', '-').replace('/', '-') + ".png"
        val file = File(dir, name)
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    /** [keepMs] より古い共有画像を消す（新しく作るときに片付ける）。 */
    internal fun pruneOld(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
        keepMs: Long = SHARE_KEEP_MS
    ): Int {
        val files = try {
            shareDir(context).listFiles()
        } catch (_: Throwable) {
            null
        } ?: return 0
        var removed = 0
        for (file in files) {
            try {
                if (file.isFile && nowMs - file.lastModified() > keepMs && file.delete()) removed++
            } catch (_: Throwable) {
                // 消せないファイルは次の共有で再挑戦する。
            }
        }
        return removed
    }

    /**
     * 共有シートを開く Intent（FileProvider 経由・読み取りだけ許可）。
     * `clipData` は send と chooser の両方に付ける（Android 13 以降のプレビュー用）。
     */
    fun shareIntent(context: Context, file: File): Intent {
        val uri: Uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        val clip = ClipData.newUri(context.contentResolver, CLIP_LABEL, uri)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, CLIP_LABEL)
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, "at Music を共有").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = clip
        }
    }

    /** v2.5.27: X へ添える短い文面（画面の参考元 at Music と同じく画像＋ひとこと）。 */
    fun shareText(snapshot: AtMusicSnapshot): String =
        "at Musicレコード（${snapshot.title}）\n" +
            "再生時間 ${AtMusicText.durationText(snapshot.totalSeconds)} · ${AtMusicText.playsText(snapshot.totalPlays)} 再生"

    /**
     * v2.5.27: 共有カードを X（旧 Twitter）アプリへ直接渡す Intent。
     *
     * X アプリが入っていない端末では、例外にせず通常の共有シートへフォールバックする。
     */
    fun xShareIntent(context: Context, file: File, text: String): Intent {
        val uri: Uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        val clip = ClipData.newUri(context.contentResolver, CLIP_LABEL, uri)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, CLIP_LABEL)
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val xSend = Intent(send).apply {
            `package` = X_PACKAGE
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val available = runCatching { xSend.resolveActivity(context.packageManager) != null }.getOrDefault(false)
        return if (available) xSend else Intent.createChooser(send, "at Music を X で共有").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = clip
        }
    }

    /** X アプリのパッケージ名。 */
    private const val X_PACKAGE = "com.twitter.android"

    private const val CLIP_LABEL = "at Music"
}
