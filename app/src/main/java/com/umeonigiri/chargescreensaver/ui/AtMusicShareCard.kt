package com.umeonigiri.chargescreensaver.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.umeonigiri.chargescreensaver.data.AtMusicDay
import com.umeonigiri.chargescreensaver.data.AtMusicGraph
import com.umeonigiri.chargescreensaver.data.AtMusicPeriod
import com.umeonigiri.chargescreensaver.data.AtMusicSnapshot
import com.umeonigiri.chargescreensaver.data.AtMusicText
import java.io.File
import java.io.FileOutputStream

/**
 * v1.8.2: at Music の「統計カード」共有画像。
 *
 * 参考元 `Uraaaaan/music-widget` の `ShareCard.kt` と同じ考え方（1枚の PNG に
 * 期間・合計・グラフ・よく聴いた曲とアーティストをまとめる）を、ChargeClock の
 * 黒地と M3 の色で描き直したもの。
 *
 * **アルバムアートは入れない**（外部へ渡るのは曲名・アーティスト名・回数・時間だけ）。
 * 画像はアプリのキャッシュ（`cacheDir/share/`）に書き、[FileProvider] 経由の
 * `ACTION_SEND` で共有シートを開く。渡るのは本人が共有シートで選んだ相手だけ。
 */
internal object AtMusicShareCard {

    const val WIDTH = 1080

    private const val MARGIN = 64f
    private const val CARD_LEFT = MARGIN
    private const val CARD_RIGHT = WIDTH - MARGIN
    private const val CARD_RADIUS = 40f

    /** 共有画像をキャッシュに残しておく期間（7日）。 */
    internal const val SHARE_KEEP_MS = 7L * 24L * 60L * 60L * 1000L

    /** 画像に使う色（画面の MaterialTheme から作る）。 */
    data class Palette(
        val background: Int,
        val card: Int,
        val ink: Int,
        val sub: Int,
        val accent: Int,
        val accentEnd: Int,
        val track: Int,
        val footer: Int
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
        period = snapshot.title,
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

    /** 1枚の PNG（幅 [WIDTH]）を描く。高さは曲・アーティストの件数で決まる。 */
    fun render(
        snapshot: AtMusicSnapshot,
        days: List<AtMusicDay> = emptyList(),
        palette: Palette
    ): Bitmap {
        val text = labels(snapshot)
        val songs = snapshot.songs.take(5)
        val artists = snapshot.artists.take(5)

        val top = 72f
        val heroBottom = 400f
        val songsTop = 440f
        val songsHeight = 100f + songs.size.coerceAtLeast(1) * 96f + 28f
        val artistsTop = songsTop + songsHeight + 34f
        val artistsHeight = 100f + artists.size.coerceAtLeast(1) * 96f + 24f
        val footerY = artistsTop + artistsHeight + 92f
        val height = (footerY + 36f).toInt()

        val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(palette.background)

        val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val bold = Typeface.create("sans-serif", Typeface.BOLD)

        // ---- 上段: 期間・合計再生時間・回数・グラフ ----
        canvas.drawText(text.period, MARGIN, top + 46f, paint(40f, palette.sub, medium))
        val durationPaint = paint(94f, palette.ink, bold)
        canvas.drawText(text.duration, MARGIN, top + 196f, shrink(durationPaint, text.duration, 540f))
        canvas.drawText(text.plays, MARGIN, top + 268f, paint(40f, palette.sub, medium))

        drawChart(
            canvas = canvas,
            area = RectF(640f, top + 40f, CARD_RIGHT - 4f, heroBottom - 40f),
            heights = AtMusicGraph.barHeights(days, snapshot.totalSeconds),
            palette = palette
        )

        // ---- よく聴いた曲 ----
        drawCard(canvas, songsTop, songsTop + songsHeight, palette)
        canvas.drawText(text.songsTitle, CARD_LEFT + 40f, songsTop + 72f, paint(42f, palette.ink, bold))
        drawSongs(canvas, songs, songsTop + 100f, medium, bold, palette)

        // ---- よく聴いたアーティスト ----
        drawCard(canvas, artistsTop, artistsTop + artistsHeight, palette)
        canvas.drawText(text.artistsTitle, CARD_LEFT + 40f, artistsTop + 72f, paint(42f, palette.ink, bold))
        drawArtists(canvas, artists, artistsTop + 100f, medium, bold, palette)

        canvas.drawText(text.footer, MARGIN, footerY, paint(30f, palette.footer, medium))
        return bitmap
    }

    private fun drawCard(canvas: Canvas, top: Float, bottom: Float, palette: Palette) {
        canvas.drawRoundRect(
            RectF(CARD_LEFT, top, CARD_RIGHT, bottom),
            CARD_RADIUS,
            CARD_RADIUS,
            paint(0f, palette.card, Typeface.DEFAULT).apply { style = Paint.Style.FILL }
        )
    }

    private fun drawSongs(
        canvas: Canvas,
        songs: List<com.umeonigiri.chargescreensaver.data.AtMusicSong>,
        startY: Float,
        medium: Typeface,
        bold: Typeface,
        palette: Palette
    ) {
        if (songs.isEmpty()) {
            canvas.drawText("まだ記録がありません", CARD_LEFT + 40f, startY + 56f, paint(34f, palette.sub, medium))
            return
        }
        val rankPaint = paint(34f, palette.sub, bold)
        val titlePaint = paint(36f, palette.ink, bold)
        val artistPaint = paint(28f, palette.sub, medium)
        val playsPaint = paint(32f, palette.accent, bold).apply { textAlign = Paint.Align.RIGHT }
        val rowStep = 96f
        val playsLeft = CARD_RIGHT - 40f - 110f
        val textLeft = CARD_LEFT + 84f
        val textMax = playsLeft - 20f - textLeft
        songs.forEachIndexed { index, song ->
            val y = startY + 62f + index * rowStep
            canvas.drawText(
                "${index + 1}",
                CARD_LEFT + 40f,
                y,
                rankPaint.apply { color = if (index == 0) palette.accent else palette.sub }
            )
            canvas.drawText(ellipsize(titlePaint, song.title, textMax), textLeft, y, titlePaint)
            canvas.drawText(
                ellipsize(artistPaint, song.artist, textMax),
                textLeft,
                y + 30f,
                artistPaint
            )
            canvas.drawText(AtMusicText.playsText(song.plays), CARD_RIGHT - 40f, y, playsPaint)
        }
    }

    private fun drawArtists(
        canvas: Canvas,
        artists: List<com.umeonigiri.chargescreensaver.data.AtMusicArtist>,
        startY: Float,
        medium: Typeface,
        bold: Typeface,
        palette: Palette
    ) {
        if (artists.isEmpty()) {
            canvas.drawText("まだ記録がありません", CARD_LEFT + 40f, startY + 56f, paint(34f, palette.sub, medium))
            return
        }
        val rankPaint = paint(34f, palette.sub, bold)
        val namePaint = paint(36f, palette.ink, bold)
        val detailPaint = paint(28f, palette.sub, medium).apply { textAlign = Paint.Align.RIGHT }
        val rowStep = 96f
        artists.forEachIndexed { index, artist ->
            val y = startY + 62f + index * rowStep
            canvas.drawText(
                "${index + 1}",
                CARD_LEFT + 40f,
                y,
                rankPaint.apply { color = if (index == 0) palette.accent else palette.sub }
            )
            val detail = AtMusicText.playsAndTimeText(artist.plays, artist.seconds)
            val detailWidth = detailPaint.measureText(detail)
            canvas.drawText(detail, CARD_RIGHT - 40f, y, detailPaint)
            val nameMax = CARD_RIGHT - 40f - detailWidth - 24f - (CARD_LEFT + 84f)
            canvas.drawText(ellipsize(namePaint, artist.artist, nameMax), CARD_LEFT + 84f, y, namePaint)
        }
    }

    /** 隙間なしの棒グラフ＋上をなぞる折れ線（画面と同じ考え方）。 */
    private fun drawChart(canvas: Canvas, area: RectF, heights: List<Float>, palette: Palette) {
        val count = heights.size.coerceAtLeast(1)
        val barWidth = area.width() / count
        val bottom = area.bottom
        val maxBar = area.height() * 0.76f
        val barPaint = paint(0f, palette.track, Typeface.DEFAULT).apply { alpha = 70 }
        val points = ArrayList<Pair<Float, Float>>(count)
        heights.forEachIndexed { index, value ->
            val barHeight = (maxBar * value).coerceAtLeast(6f)
            val left = area.left + index * barWidth
            val top = bottom - barHeight
            val radius = minOf(barWidth * 0.5f, 10f)
            val path = Path().apply {
                moveTo(left, bottom)
                lineTo(left, top + radius)
                quadTo(left, top, left + radius, top)
                lineTo(left + barWidth - radius, top)
                quadTo(left + barWidth, top, left + barWidth, top + radius)
                lineTo(left + barWidth, bottom)
                close()
            }
            canvas.drawPath(path, barPaint)
            points += (left + barWidth * 0.5f) to (top - area.height() * 0.04f)
        }
        if (points.size < 2) return
        val line = Path().apply {
            moveTo(points.first().first, points.first().second)
            for (i in 1 until points.size) lineTo(points[i].first, points[i].second)
        }
        val arrowPaint = paint(0f, palette.accent, Typeface.DEFAULT).apply {
            style = Paint.Style.STROKE
            strokeWidth = 8f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            shader = LinearGradient(
                points.first().first,
                points.first().second,
                points.last().first,
                points.last().second,
                palette.accent,
                palette.accentEnd,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(line, arrowPaint)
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

    /** 文字が大きすぎてはみ出すときだけ縮める（拡大はしない）。 */
    private fun shrink(paint: Paint, text: String, maxWidth: Float): Paint {
        var size = paint.textSize
        while (size > 40f && paint.measureText(text) > maxWidth) {
            size -= 4f
            paint.textSize = size
        }
        return paint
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
