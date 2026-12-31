package com.umeonigiri.chargescreensaver.ui

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.sin

/**
 * v4.0-beta2.0: at Music「よく聴いた曲」の順位バッジに使う、Material 3 Expressive 風の
 * 25 種類の図形。
 *
 * v2.5.28: うらん（@zip629）の『Music Widget』v4.0.2 の RankBadgeShapes.kt を、
 * 承諾を得て ChargeClock の at Music 画面・共有カード用に移植したもの（OFL の Anton を
 * 数字の書体に使えるよう numberTypeface もそのまま）。
 *
 *  - 1〜3 位（共有カードを含む）の数字は、この 25 種類から曲ごとに決まった
 *    疑似ランダム（曲キーのハッシュ）で選んだ図形の上に置く。
 *  - 図形のパスは 0..1 の正規化座標で1回だけ作り、[draw] が描くたびに Canvas の
 *    translate / scale で実寸へ拡大する（毎フレーム Path を作らない）。
 *  - 星・花・波丸のように凹みが大きい図形は数字がはみ出しやすいので、
 *    図形ごとの内接率 [innerScale] で数字の大きさを調整する。
 *  - 形名は長い説明を UI に出さない（テスト・内部 ID のみ）。
 */
internal object RankBadgeShapes {

    val IDS = listOf(
        "burst12", "burst8", "sunburst16",
        "scallop6", "scallop8", "scallop10", "scallop12",
        "clover", "flower5", "flower6", "cookie",
        "pebble", "waveblob",
        "arch", "dome", "leaf", "heart",
        "triangle", "diamond", "pentagon", "hexagon", "heptagon", "octagon",
        "squircle", "roundrect"
    )

    init {
        require(IDS.size == 25) { "RankBadgeShapes must have 25 shapes" }
    }

    /**
     * v4.0-beta2.1: 25種類をシードでシャッフルした並び順。
     * at Music を開くたびに新しいシードで呼び、1〜3位は先頭3つ（重複なし）を使う。
     */
    fun shuffled(seed: Long): List<String> = IDS.shuffled(java.util.Random(seed))

    /** 曲キーから決まる図形（旧・決定的選択。v4.0-beta2.1 の画面では [shuffled] を使う）。 */
    fun shapeFor(key: String): String {
        val h = stableHash(key)
        return IDS[((h % IDS.size) + IDS.size) % IDS.size]
    }

    /** 少し傾ける角度（度）。1位は左へ、2位は右へ、3位は左へ。曲では変わらない。 */
    fun rotationFor(key: String, rank: Int): Float = when (rank) {
        1 -> -7f
        2 -> 6f
        3 -> -4f
        else -> {
            val h = stableHash(key + "#r$rank")
            -5f + (h % 11)
        }
    }

    /** 数字の内接率（図形の凹みに合わせて調整）。 */
    fun innerScale(id: String): Float = when (id) {
        "burst12", "burst8", "sunburst16" -> 0.56f
        "scallop6", "scallop8", "scallop10", "scallop12", "clover",
        "flower5", "flower6", "cookie" -> 0.63f
        "heart", "leaf", "triangle", "diamond" -> 0.66f
        "pentagon", "hexagon", "heptagon", "octagon" -> 0.70f
        "arch", "dome", "pebble", "waveblob" -> 0.72f
        else -> 0.74f
    }

    /** 曲キーの安定ハッシュ（Java の String.hashCode は実装依存が少なく安定）。 */
    internal fun stableHash(key: String): Int {
        var h = 0x811C9DC5.toInt()
        for (c in key) {
            h = h xor c.code
            h *= 0x01000193
        }
        return h and 0x7FFFFFFF
    }

    private val pathCache = HashMap<String, Path>()

    internal fun unitPath(id: String): Path = synchronized(pathCache) {
        pathCache.getOrPut(id) { build(id) }
    }

    private fun build(id: String): Path = when (id) {
        // v4.0-beta4.2: 尖りすぎたバースト/サンバーストを、角を丸めたふっくらした
        // Material 3 Expressive の形へ。谷も浅めにして、ジャケットや進捗バーが
        // 鋭い三角形に切り裂かれないようにした。
        "burst12" -> roundedStar(12, 0.485f, 0.385f, 0.075f)
        "burst8" -> roundedStar(8, 0.47f, 0.345f, 0.095f)
        "sunburst16" -> roundedStar(16, 0.485f, 0.435f, 0.040f)
        // スカラップ（波打つ丸）: 谷を浅くして、より丸子に。
        "scallop6" -> polar(0.415f, 0.060f, 6)
        "scallop8" -> polar(0.415f, 0.055f, 8)
        "scallop10" -> polar(0.415f, 0.050f, 10)
        "scallop12" -> polar(0.415f, 0.044f, 12)
        // v4.0-beta4.2: abs(cos) は谷が鋭いV字になるため、滑らかな正弦波の花びらに。
        "clover" -> blob { a -> 0.34f + 0.115f * cos(4f * a) }
        "flower5" -> blob { a -> 0.34f + 0.115f * cos(5f * a) }
        "flower6" -> blob { a -> 0.35f + 0.105f * cos(6f * a) }
        "cookie" -> polar(0.40f, 0.050f, 11)
        "pebble" -> blob { a -> 0.40f + 0.035f * sin(3f * a + 0.4f) + 0.02f * cos(2f * a) }
        "waveblob" -> blob { a -> 0.385f + 0.042f * sin(3f * a) + 0.020f * sin(5f * a + 1f) }
        "arch" -> roundedRect(0.08f, 0.06f, 0.92f, 0.95f, 0.44f, 0.10f)
        "dome" -> roundedRect(0.06f, 0.08f, 0.94f, 0.94f, 0.44f, 0.06f)
        "leaf" -> Path().apply {
            moveTo(0.07f, 0.50f)
            quadTo(0.50f, 0.02f, 0.93f, 0.50f)
            quadTo(0.50f, 0.98f, 0.07f, 0.50f)
            close()
        }
        "heart" -> heartPath()
        "triangle" -> roundedPolygon(3, 0.46f, 0.075f)
        "diamond" -> roundedPolygon(4, 0.47f, 0.075f)
        "pentagon" -> roundedPolygon(5, 0.46f, 0.07f)
        "hexagon" -> roundedPolygon(6, 0.46f, 0.065f)
        "heptagon" -> roundedPolygon(7, 0.46f, 0.06f)
        "octagon" -> roundedPolygon(8, 0.46f, 0.055f)
        "squircle" -> Path().apply {
            addRoundRect(RectF(0.05f, 0.05f, 0.95f, 0.95f), 0.30f, 0.30f, Path.Direction.CW)
        }
        "roundrect" -> Path().apply {
            addRoundRect(RectF(0.04f, 0.15f, 0.96f, 0.85f), 0.35f, 0.35f, Path.Direction.CW)
        }
        else -> Path().apply {
            addRoundRect(RectF(0.05f, 0.05f, 0.95f, 0.95f), 0.30f, 0.30f, Path.Direction.CW)
        }
    }

    /**
     * v4.0-beta4.2: 角を丸めた星形（Material 3 Expressive 風）。
     * 各頂点（外側の山・内側の谷）を二次ベジェで丸め、尖った三角形をなくす。
     */
    private fun roundedStar(points: Int, outer: Float, inner: Float, corner: Float): Path {
        val total = points * 2
        val pts = ArrayList<Pair<Float, Float>>(total)
        for (i in 0 until total) {
            val a = (i.toFloat() / total) * (Math.PI.toFloat() * 2f) - Math.PI.toFloat() / 2f
            val r = if (i % 2 == 0) outer else inner
            pts += (0.5f + cos(a) * r) to (0.5f + sin(a) * r)
        }
        return roundedVertexPath(pts, corner)
    }

    /** 頂点列を、各角を [corner] の距離だけ丸めたパスにする（角のない丸みのある形）。 */
    private fun roundedVertexPath(points: List<Pair<Float, Float>>, corner: Float): Path {
        val n = points.size
        val p = Path()
        for (i in 0 until n) {
            val prev = points[(i - 1 + n) % n]
            val cur = points[i]
            val next = points[(i + 1) % n]
            val p1 = toward(cur, prev, corner)
            val p2 = toward(cur, next, corner)
            if (i == 0) p.moveTo(p1.first, p1.second) else p.lineTo(p1.first, p1.second)
            p.quadTo(cur.first, cur.second, p2.first, p2.second)
        }
        p.close()
        return p
    }

    private fun polar(base: Float, lobe: Float, lobes: Int): Path = blob { a ->
        base + lobe * cos(lobes * a)
    }

    private fun blob(radiusAt: (Float) -> Float): Path {
        val steps = 180
        val p = Path()
        for (i in 0..steps) {
            val a = (i.toFloat() / steps) * (Math.PI.toFloat() * 2f)
            val r = radiusAt(a).coerceIn(0.05f, 0.5f)
            val x = 0.5f + cos(a) * r
            val y = 0.5f + sin(a) * r
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        return p
    }

    private fun roundedRect(
        left: Float, top: Float, right: Float, bottom: Float,
        topRadius: Float, bottomRadius: Float
    ): Path = Path().apply {
        addRoundRect(
            RectF(left, top, right, bottom),
            floatArrayOf(
                topRadius, topRadius, topRadius, topRadius,
                bottomRadius, bottomRadius, bottomRadius, bottomRadius
            ),
            Path.Direction.CW
        )
    }

    private fun roundedPolygon(sides: Int, radius: Float, corner: Float): Path {
        val points = ArrayList<Pair<Float, Float>>(sides)
        for (i in 0 until sides) {
            val a = (i.toFloat() / sides) * (Math.PI.toFloat() * 2f) - Math.PI.toFloat() / 2f
            points += (0.5f + cos(a) * radius) to (0.5f + sin(a) * radius)
        }
        return roundedVertexPath(points, corner)
    }

    private fun toward(from: Pair<Float, Float>, to: Pair<Float, Float>, d: Float): Pair<Float, Float> {
        val dx = to.first - from.first
        val dy = to.second - from.second
        val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(0.0001f)
        val k = d.coerceAtMost(len * 0.45f) / len
        return (from.first + dx * k) to (from.second + dy * k)
    }

    /** 標準的なハート（24x24 のパスを 0..1 に正規化）。 */
    private fun heartPath(): Path {
        val src = Path().apply {
            moveTo(12f, 21.35f)
            lineTo(10.55f, 20.03f)
            cubicTo(5.4f, 15.36f, 2f, 12.28f, 2f, 8.5f)
            cubicTo(2f, 5.42f, 4.42f, 3f, 7.5f, 3f)
            cubicTo(9.24f, 3f, 10.91f, 3.81f, 12f, 5.09f)
            cubicTo(13.09f, 3.81f, 14.76f, 3f, 16.5f, 3f)
            cubicTo(19.58f, 3f, 22f, 5.42f, 22f, 8.5f)
            cubicTo(22f, 12.28f, 18.6f, 15.36f, 13.45f, 20.04f)
            close()
        }
        val m = Matrix()
        m.setScale(1f / 24f, 1f / 24f)
        m.postTranslate(0f, 0.02f)
        val out = Path()
        src.transform(m, out)
        return out
    }

    /**
     * 図形＋数字を1つ描く（at Music の Compose Canvas と共有カードの両方で使う）。
     *
     * @param rect 描く範囲（正方形を想定）
     * @param fillColor 図形の色（ARGB）
     * @param number 数字（null なら図形だけ）
     * @param numberColor 数字の色（ARGB）
     * @param rotationDeg 少し傾ける角度
     * @param numberScale 数字の追加倍率（0.5..1.2 程度）
     */
    fun draw(
        canvas: Canvas,
        id: String,
        rect: RectF,
        fillColor: Int,
        number: String?,
        numberColor: Int,
        rotationDeg: Float = 0f,
        numberScale: Float = 1f,
        /** v4.0-beta2.1: 3位バッジのライトモード（白地＋枠線）用。 */
        strokeColor: Int? = null,
        strokeWidth: Float = 0f,
        /** v4.0-beta2.1: 順位数字の書体（Anton など）。null なら既定の sans-serif-black。 */
        numberTypeface: Typeface? = null
    ) {
        val w = rect.width()
        val h = rect.height()
        if (w <= 0f || h <= 0f) return
        val path = unitPath(id)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        canvas.save()
        canvas.rotate(rotationDeg, rect.centerX(), rect.centerY())
        canvas.save()
        canvas.translate(rect.left, rect.top)
        canvas.scale(w, h)
        canvas.drawPath(path, paint)
        if (strokeColor != null && strokeWidth > 0f) {
            val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = strokeColor
                style = Paint.Style.STROKE
                strokeJoin = Paint.Join.ROUND
                this.strokeWidth = strokeWidth / w.coerceAtLeast(1f)
            }
            canvas.drawPath(path, outline)
        }
        canvas.restore()
        if (!number.isNullOrEmpty()) {
            val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = numberColor
                textAlign = Paint.Align.CENTER
                typeface = numberTypeface ?: Typeface.create("sans-serif-black", Typeface.BOLD)
            }
            var size = h * innerScale(id) * numberScale
            numberPaint.textSize = size
            val maxWidth = w * (innerScale(id) + 0.20f) * 1.55f
            val measured = numberPaint.measureText(number)
            if (measured > maxWidth && measured > 0f) {
                size *= maxWidth / measured
                numberPaint.textSize = size
            }
            val fm = numberPaint.fontMetrics
            val baseline = rect.centerY() - (fm.ascent + fm.descent) / 2f
            canvas.drawText(number, rect.centerX(), baseline, numberPaint)
        }
        canvas.restore()
    }
}
