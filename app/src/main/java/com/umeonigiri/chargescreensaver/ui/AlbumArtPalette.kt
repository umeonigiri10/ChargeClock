package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * アルバムジャケットから、アンビエント背景用の色を2色（主色・アクセント色）取り出す（v1.7.0）。
 *
 * 依頼：「ジャケットから単色ではなく複数色（主色＋アクセント色）を抽出し、深い暗色を
 * ベースに滑らかに溶け合うグラデーションにする」。
 *
 * やり方は、色を「色相12分割」の箱に分けて、鮮やかさ×明るさを重みに足し合わせ、
 * いちばん重い箱を主色、そのすぐ隣の色相（同系色）で実在するものをアクセント色にする（v1.9.2）。
 * 隣に実在の色が無ければ、実際に使われている次点の色（赤と青のジャケットなど）を使い、
 * それも無ければ主色の色相をわずかにずらす。色相を60度以上回して別色を作ることはしない。
 * v1.9.4: 次点の色は「しっかりした面積がある」ものだけを採る（小さなロゴや差し色は無視）。
 * ジャケットが白黒（モノクロ写真・ロゴ）のときは、彩度を持たない青みがかった
 * 暗いグレーを返し、無理に色を作らない。
 *
 * v1.9.7: 依頼「アンビエントをできる限りジャケットの色に合わせる」。
 *  白背景に淡い水色・紫のジャケットで、白が全部除外されたうえに
 *  彩度を `(s * 0.65 + 0.38)` まで強制で引き上げ、明度を 0.42 / 0.36 に落としていたため、
 *  淡い水色が濃い紺〜青紫に化けていた。そこで、
 *   - 彩度の強制底上げをやめ、**元の彩度をそのまま**（低彩度の淡いジャケットは淡いまま）使う
 *   - 明度は **元の明るさをそのまま** 背景として使える範囲（[MIN_LIGHTNESS]〜[MAX_LIGHTNESS]）に収める
 *   - 白・明るい画素が多いジャケット（[AlbumArtTone.isPale]）は、さらに淡く明るめ
 *     （[AlbumArtTone.PALE_MIN_LIGHTNESS]〜[AlbumArtTone.PALE_MAX_LIGHTNESS]）へ寄せる
 *   - 暗い・鮮やかなジャケットは、暗いまま鮮やかなまま出す
 *  という決まりにした。白い文字が埋もれない上限は、淡いジャケットでも 0.60 までに保つ。
 *
 * v1.9.8: 依頼「アンビエントを複数色の組み合わせに」＋「ジャケットのメインの色が灰色だと
 *  アンビエントが黒になってしまう」。
 *   - 同系色優先のため見た目が1色の濃淡になりがちだったのを、**面積のある色を最大4色**
 *     （主色・第2色・第3色・第4色）取り出せるようにした。色相が60度以上離れた色は別の色として
 *     採る（`Tint.thirdArgb` / `Tint.fourthArgb`）。小面積の差し色は従来どおり拾わない。
 *   - 灰色（無彩色）の面も1つの「色」として数える。灰色が主色のジャケットは、真っ黒な
 *     スレート色ではなく **ジャケットの明るさを活かしたグレー〜シルバー**（明度 0.34〜0.56）を
 *     返すようにした（[AlbumArtTone.neutralLightness]）。
 *
 * Android の Bitmap には触らず、`IntArray` の画素だけを見る純粋な計算にしてある
 * （端末なしでユニットテストできる）。
 */
internal object AlbumArtPalette {

    /**
     * 取り出した2色（ARGB）。
     *
     * v1.8.0: [isNeutral] は「色を取り出せず、無難な暗いグレーを返した」かどうか。
     * ジャケットが白黒・空・壊れているときは true で、Material You の色を
     * ジャケットから作らずに壁紙（システムのダイナミックカラー）へ戻す判断に使う。
     */
    data class Tint(
        val primaryArgb: Int,
        val accentArgb: Int,
        val isNeutral: Boolean = false,
        /**
         * 3色目（v1.9.8）。ジャケットに主色・2色目と十分に離れた色相の面があるときだけ入る。
         * アンビエントのブロブ（画面内の別の位置の光）に使う。
         */
        val thirdArgb: Int? = null,
        /**
         * 4色目（v1.9.8）。3色目までとさらに別の色相があるときだけ入る。
         */
        val fourthArgb: Int? = null
    ) {
        /**
         * アンビエントに置く色（主色から順・重複なし）。2〜4色。
         *
         * 同じ色が並ぶとブロブが重なって意味がないので、重複は落とす。
         */
        val ambientArgb: List<Int>
            get() = listOfNotNull(primaryArgb, accentArgb, thirdArgb, fourthArgb).distinct()
    }

    /** 色相の箱の数（30度ずつ）。 */
    const val HUE_BUCKETS = 12

    /** 主色に使う明度の下限・上限（背景として使える暗さの範囲）。 */
    const val MIN_LIGHTNESS = 0.26f
    const val MAX_LIGHTNESS = 0.54f

    /**
     * アクセント色として「同系色」とみなす色相の距離（箱の数・v1.9.2）。
     * 1箱 = 30度。隣り合う色相は同じ色味として、ジャケットの色に素直に寄せる。
     */
    const val SAME_FAMILY_BUCKETS = 1

    /**
     * 同上、ジャケット全体に対する割合（v1.9.4）。
     * 主色が小さく割れているジャケットでも、ごく一部の色しか無い色相へは飛ばない。
     */
    const val NEXT_COLOR_MIN_TOTAL_SHARE = 0.05f

    /**
     * 色として数える最小の彩度（v1.9.8）。
     *
     * これより彩度の低い画素は「灰色」として別に集める。以前は灰色の画素も
     * 色相0度（赤）の箱へ入っていたため、灰色ジャケットの色が作れずに
     * 非常に暗いスレート色（ほぼ黒）へ落ちていた。
     */
    const val COLOR_MIN_SATURATION = 0.18f

    /**
     * 色を候補として採るのに必要な、ジャケット全体に対する重みの割合（v1.9.8）。
     * 小面積の差し色（ロゴ・×印など）を拾わないための下限。
     */
    const val COLOR_MIN_TOTAL_SHARE = NEXT_COLOR_MIN_TOTAL_SHARE

    /** 灰色（無彩色）の面を1つの色として数えるのに必要な割合（v1.9.8）。 */
    const val NEUTRAL_MIN_TOTAL_SHARE = 0.12f

    /** 抽出する色の数の上限（主色・第2色・第3色・第4色・v1.9.8）。 */
    const val MAX_COLORS = 4

    /** 3色目と4色目として採るのに必要な、色相の隔たり（箱の数・2箱＝60度・v1.9.8）。 */
    const val MIN_DISTINCT_HUE_BUCKETS = 2

    /** ジャケットの色が全体のこれ未満なら「ほぼ白黒」とみなす（Material You を壁紙へ戻す）。 */
    const val MONOCHROME_COLOR_SHARE = 0.12f

    /** 3色目・4色目の明度の下げ幅（v1.9.8）。4色が同じ明るさで濁らないよう段をつける。 */
    const val THIRD_LIGHTNESS_DROP = 0.10f
    const val FOURTH_LIGHTNESS_DROP = 0.14f

    /** 灰色のアンビエントに使う色相・彩度（v1.9.8）。ごくうっすら寒色寄りの、上品なグレー。 */
    const val NEUTRAL_HUE = 215f
    const val NEUTRAL_SATURATION = 0.10f

    /** ジャケットがほぼ白黒のときに返す、青みがかった暗いグレー。 */
    const val NEUTRAL_PRIMARY_ARGB = 0xFF232A38.toInt()
    const val NEUTRAL_ACCENT_ARGB = 0xFF1B2130.toInt()

    /** アクセント色は主色より少しだけ深くする（グラデーションの奥行き・v1.9.7）。 */
    const val ACCENT_LIGHTNESS_DROP = 0.05f

    /**
     * アルバムジャケット（[Bitmap]）から2色を取り出す。
     *
     * 色の傾向だけ分かればよいので、32×32 に縮めてから [fromPixels] に渡す
     * （大きなジャケットでも数ミリ秒で終わり、画面の表示を止めない）。
     */
    fun tintOf(bitmap: Bitmap?): Tint {
        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) {
            return Tint(NEUTRAL_PRIMARY_ARGB, NEUTRAL_ACCENT_ARGB, isNeutral = true)
        }
        val small = try {
            Bitmap.createScaledBitmap(bitmap, 32, 32, true)
        } catch (e: Exception) {
            bitmap
        }
        val width = small.width
        val height = small.height
        if (width <= 0 || height <= 0) return Tint(NEUTRAL_PRIMARY_ARGB, NEUTRAL_ACCENT_ARGB, isNeutral = true)
        val pixels = IntArray(width * height)
        val tint = try {
            small.getPixels(pixels, 0, width, 0, 0, width, height)
            fromPixels(pixels, width, height)
        } catch (e: Exception) {
            Tint(NEUTRAL_PRIMARY_ARGB, NEUTRAL_ACCENT_ARGB)
        }
        if (small !== bitmap) {
            try {
                small.recycle()
            } catch (ignored: Exception) {
                // 縮小版を片付けられなくても表示には影響しない
            }
        }
        return tint
    }

    /**
     * 画素の配列から、主色・第2色（と、あれば第3色・第4色）を取り出す。
     *
     * v1.9.8: 色相12箱（彩度のある画素）と「灰色」（低彩度の画素）を別々に集め、
     * 面積のあるものを重い順に最大4色選ぶ。灰色が主色のジャケットは、ジャケットの
     * 明るさを活かしたグレーを返す（黒く沈ませない）。
     *
     * @param pixels ARGB の画素（`Bitmap.getPixels` と同じ並び）
     * @param width 幅（0以下なら [NEUTRAL_PRIMARY_ARGB] などの無難な色）
     * @param height 高さ
     */
    fun fromPixels(pixels: IntArray, width: Int, height: Int): Tint {
        if (width <= 0 || height <= 0 || pixels.isEmpty()) {
            return Tint(NEUTRAL_PRIMARY_ARGB, NEUTRAL_ACCENT_ARGB, isNeutral = true)
        }
        val count = min(pixels.size, width * height)
        val weight = FloatArray(HUE_BUCKETS)
        val sumR = FloatArray(HUE_BUCKETS)
        val sumG = FloatArray(HUE_BUCKETS)
        val sumB = FloatArray(HUE_BUCKETS)
        val area = IntArray(HUE_BUCKETS)
        var neutralArea = 0
        var colorArea = 0
        var neutralWeight = 0f
        var neutralR = 0f
        var neutralG = 0f
        var neutralB = 0f
        var colorWeight = 0f
        var colorLightSum = 0f
        var seenPixels = 0
        var brightPixels = 0
        var lightSum = 0f

        // 画素が多すぎると重いので、最大 4096 点まで間引いて見る（色の傾向は変わらない）。
        val step = max(1, count / 4096)

        var i = 0
        while (i < count) {
            val argb = pixels[i]
            i += step
            val alpha = (argb ushr 24) and 0xFF
            if (alpha < 32) continue
            val r = ((argb shr 16) and 0xFF) / 255f
            val g = ((argb shr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            val (h, s, l) = rgbToHsl(r, g, b)
            seenPixels++
            // v1.9.7: 白っぽさは、色として採らない画素（ほぼ白）も数えて測る。
            //   白背景の多いジャケットは「色の箱」には白が入らないため、
            //   ここで数えないと淡いジャケットだと分からなくなる。
            if (l >= AlbumArtTone.BRIGHT_LIGHTNESS) brightPixels++
            // v1.9.8: ジャケット全体の明るさ（灰色ジャケットの明度に使う）。
            //   ほぼ黒・ほぼ白も含めて平均する（グレーの写真は白黒の画素も多いため）。
            lightSum += l
            // ほぼ黒・ほぼ白は背景に馴染まないので、色としては見ない。
            if (l < 0.08f || l > 0.94f) continue
            // 鮮やかさと、中間の明るさを好む重み（暗すぎ・明るすぎは弱める）。
            val midBrightness = 1f - abs(l - 0.5f) * 1.4f
            val w = (0.10f + s) * (0.20f + midBrightness.coerceAtLeast(0.05f))
            if (w <= 0f) continue
            if (s >= COLOR_MIN_SATURATION) {
                val bucket = ((h / 360f) * HUE_BUCKETS).toInt().coerceIn(0, HUE_BUCKETS - 1)
                weight[bucket] += w
                sumR[bucket] += r * w
                sumG[bucket] += g * w
                sumB[bucket] += b * w
                area[bucket]++
                colorArea++
                colorWeight += w
                colorLightSum += l * w
            } else {
                // v1.9.8: 色味のない画素は「灰色の1色」としてまとめて数える。
                neutralWeight += w
                neutralR += r * w
                neutralG += g * w
                neutralB += b * w
                neutralArea++
            }
        }

        val brightShare = if (seenPixels > 0) brightPixels.toFloat() / seenPixels else 0f
        val averageLightness = if (seenPixels > 0) lightSum / seenPixels else 0.4f
        val total = colorWeight + neutralWeight
        if (total <= 0f) {
            // 画素が読めない（透明・壊れている）ときは無難な暗色。
            // 白一色のように「明るい画素しかない」ジャケットは、その明るさを活かした灰色。
            if (seenPixels == 0) return Tint(NEUTRAL_PRIMARY_ARGB, NEUTRAL_ACCENT_ARGB, isNeutral = true)
            return neutralTint(AlbumArtTone.neutralLightness(averageLightness, brightShare))
        }

        // 面積のある色（灰色を含む）を、**面積の広い順**に候補にする（v1.9.8）。
        //   「ジャケットのメインの色」は面積で決める。以前は鮮やかさで重み付けしていたため、
        //   白黒写真に小さめの色面があると、その色が主色になっていた。
        val totalArea = colorArea + neutralArea
        val candidates = ArrayList<Candidate>(HUE_BUCKETS + 1)
        for (bucket in 0 until HUE_BUCKETS) {
            if (area[bucket] <= 0 || area[bucket] < totalArea * COLOR_MIN_TOTAL_SHARE) continue
            candidates += Candidate(
                bucket = bucket,
                area = area[bucket],
                rgb = averageColor(bucket, weight, sumR, sumG, sumB)
            )
        }
        if (neutralArea > 0 && neutralArea >= totalArea * NEUTRAL_MIN_TOTAL_SHARE) {
            candidates += Candidate(
                bucket = null,
                area = neutralArea,
                rgb = Triple(neutralR / neutralWeight, neutralG / neutralWeight, neutralB / neutralWeight)
            )
        }
        if (candidates.isEmpty()) {
            // 面積のある色が無い（ごく小さな差し色だけ）→ いちばん広い色相を主色にする。
            val bucket = area.indices.maxByOrNull { area[it] } ?: 0
            if (area[bucket] <= 0) {
                return neutralTint(AlbumArtTone.neutralLightness(averageLightness, brightShare))
            }
            candidates += Candidate(bucket, area[bucket], averageColor(bucket, weight, sumR, sumG, sumB))
        }
        candidates.sortWith(compareByDescending<Candidate> { it.area }.thenBy { it.bucket ?: HUE_BUCKETS })

        val primaryCandidate = candidates.first()
        // ジャケットの色がほとんど無い（白黒写真・ロゴ）→ Material You は壁紙の色へ戻す。
        val isNeutralJacket = colorArea < totalArea * MONOCHROME_COLOR_SHARE || primaryCandidate.isNeutral
        val primaryLightness = if (primaryCandidate.isNeutral) {
            // 灰色はジャケットの明るさを活かす（暗い灰色でも真っ黒に沈ませない）。
            AlbumArtTone.neutralLightness(averageLightness, brightShare)
        } else {
            AlbumArtTone.targetLightness(
                averageLightness = if (colorWeight > 0f) colorLightSum / colorWeight else averageLightness,
                brightShare = brightShare
            )
        }

        val palette = ArrayList<Int>(MAX_COLORS)
        palette += tintArgbOf(primaryCandidate, primaryLightness, NEUTRAL_PRIMARY_ARGB)
        val used = mutableListOf(primaryCandidate)

        // 2色目: 面積のある色のうち、主色の次に重いもの。同系色でもよい（濃淡の奥行きになる）。
        val accentCandidate = candidates.getOrNull(1)
        if (accentCandidate != null) {
            palette += tintArgbOf(
                accentCandidate,
                primaryLightness - ACCENT_LIGHTNESS_DROP,
                NEUTRAL_ACCENT_ARGB
            )
            used += accentCandidate
        } else if (primaryCandidate.isNeutral) {
            palette += neutralColor(primaryLightness - ACCENT_LIGHTNESS_DROP)
        } else {
            // 実在する2色目が無ければ、主色の色相をわずかにだけずらす（同系色のまま）。
            palette += toTintArgb(
                color = shiftHue(primaryCandidate.rgb, 14f),
                fallback = NEUTRAL_ACCENT_ARGB,
                lightness = (primaryLightness - ACCENT_LIGHTNESS_DROP)
                    .coerceIn(AlbumArtTone.MIN_LIGHTNESS, primaryLightness)
            )
        }

        // v1.9.8: 3色目・4色目は、それまでに選んだ色と色相が60度以上離れた色だけを採る
        //   （同系色を並べても、アンビエントのブロブが同じ色の濃淡にしかならないため）。
        for (drop in listOf(THIRD_LIGHTNESS_DROP, FOURTH_LIGHTNESS_DROP)) {
            if (palette.size >= MAX_COLORS) break
            val next = candidates.firstOrNull { candidate ->
                candidate !in used && isDistinctHue(candidate, used)
            } ?: break
            used += next
            palette += tintArgbOf(next, primaryLightness - drop, NEUTRAL_ACCENT_ARGB)
        }

        return Tint(
            primaryArgb = palette[0],
            accentArgb = palette[1],
            isNeutral = isNeutralJacket,
            thirdArgb = palette.getOrNull(2),
            fourthArgb = palette.getOrNull(3)
        )
    }

    /** 面積のある色1つ（色相の箱。灰色は [bucket] が null）。[area] は画素の数。 */
    private data class Candidate(
        val bucket: Int?,
        val area: Int,
        val rgb: Triple<Float, Float, Float>
    ) {
        val isNeutral: Boolean get() = bucket == null
    }

    /**
     * [candidate] が、それまでに選んだ色と十分に離れた色相か（v1.9.8）。
     * 灰色は1色まで（グレーとグレーを別の色として並べない）。
     */
    private fun isDistinctHue(candidate: Candidate, used: List<Candidate>): Boolean {
        val bucket = candidate.bucket ?: return used.none { it.isNeutral }
        return used.all { other ->
            val otherBucket = other.bucket ?: return@all true
            hueDistanceBuckets(bucket, otherBucket, HUE_BUCKETS) >= MIN_DISTINCT_HUE_BUCKETS
        }
    }

    /** 候補の色を、アンビエントに置ける明るさへ整えた ARGB にする。 */
    private fun tintArgbOf(candidate: Candidate, lightness: Float, fallback: Int): Int {
        if (candidate.isNeutral) return neutralColor(lightness)
        return toTintArgb(
            color = candidate.rgb,
            fallback = fallback,
            lightness = lightness.coerceAtLeast(AlbumArtTone.MIN_LIGHTNESS)
        )
    }

    /** 灰色の1色（うっすら寒色寄り）。 */
    private fun neutralColor(lightness: Float): Int = hslToArgb(
        NEUTRAL_HUE,
        NEUTRAL_SATURATION,
        lightness.coerceIn(AlbumArtTone.MIN_LIGHTNESS, AlbumArtTone.PALE_MAX_LIGHTNESS)
    )

    /** 灰色だけのジャケットの2色（主色・少し深い2色目）。 */
    private fun neutralTint(lightness: Float): Tint = Tint(
        primaryArgb = neutralColor(lightness),
        accentArgb = neutralColor(lightness - ACCENT_LIGHTNESS_DROP),
        isNeutral = true
    )

    /** 色相の箱がいくつ離れているか（12箱の輪としての最短距離）。 */
    fun hueDistanceBuckets(a: Int, b: Int, buckets: Int = HUE_BUCKETS): Int {
        if (buckets <= 0) return 0
        val diff = abs(a % buckets - b % buckets)
        return min(diff, buckets - diff)
    }

    /** RGB（0..1）→ 色相0..360・彩度0..1・明度0..1。 */
    fun rgbToHsl(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val l = (maxC + minC) / 2f
        val delta = maxC - minC
        if (delta <= 0.00001f) return Triple(0f, 0f, l)
        val s = if (l <= 0.5f) delta / (maxC + minC) else delta / (2f - maxC - minC)
        val h = when (maxC) {
            r -> 60f * (((g - b) / delta) % 6f)
            g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        val hue = if (h < 0f) h + 360f else h
        return Triple(hue, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    /** 色相・彩度・明度（0..1）→ パックした RGB（alpha 0xFF）。 */
    fun hslToArgb(hue: Float, saturation: Float, lightness: Float): Int {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val l = lightness.coerceIn(0f, 1f)
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val r = ((r1 + m).coerceIn(0f, 1f) * 255f).roundToInt()
        val g = ((g1 + m).coerceIn(0f, 1f) * 255f).roundToInt()
        val b = ((b1 + m).coerceIn(0f, 1f) * 255f).roundToInt()
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /** パックした ARGB の RGB 成分（0..1）。 */
    private fun components(argb: Int): Triple<Float, Float, Float> = Triple(
        ((argb shr 16) and 0xFF) / 255f,
        ((argb shr 8) and 0xFF) / 255f,
        (argb and 0xFF) / 255f
    )

    /** 箱の平均色（RGB 0..1）。 */
    private fun averageColor(
        bucket: Int,
        weight: FloatArray,
        sumR: FloatArray,
        sumG: FloatArray,
        sumB: FloatArray
    ): Triple<Float, Float, Float> {
        val w = weight[bucket]
        if (w <= 0f) return components(NEUTRAL_PRIMARY_ARGB)
        return Triple(sumR[bucket] / w, sumG[bucket] / w, sumB[bucket] / w)
    }

    /** 色相を [degrees] だけ回す（同系色を作るときの微調整）。 */
    private fun shiftHue(color: Triple<Float, Float, Float>, degrees: Float): Triple<Float, Float, Float> {
        val (h, s, l) = rgbToHsl(color.first, color.second, color.third)
        return colorFromHsl(h + degrees, max(s, 0.2f), l)
    }

    /** HSL から RGB 0..1 へ。 */
    private fun colorFromHsl(hue: Float, saturation: Float, lightness: Float): Triple<Float, Float, Float> {
        val argb = hslToArgb(hue, saturation, lightness)
        return components(argb)
    }

    /**
     * 色の「鮮やかさ」を、**彩度ではなく色の幅（chroma = max − min）**で扱う（v1.9.7）。
     *
     * HSL の彩度は、白に近い淡い色ほど大きく出る（白＋淡い水色の画素は s が 0.6 を超える）。
     * そのまま彩度を保って明度だけ下げると、淡い水色が真ん中の濃い青になってしまう。
     * 色の幅を保てば、淡い水色は淡いまま、鮮やかな赤は鮮やかなまま、明度だけ背景用に整えられる。
     */
    private fun chromaOf(r: Float, g: Float, b: Float): Float =
        max(r, max(g, b)) - min(r, min(g, b))

    /**
     * 背景に重ねる色へ整える（v1.9.7）。
     *
     * 色相と色の幅（chroma）は **そのまま**、明度だけ決めておいた [lightness] に置く。
     * 以前のように彩度を強制で持ち上げて明度を落とすことはしない
     * （淡いジャケットが濃い紺に化けていた）。
     */
    private fun toTintArgb(
        color: Triple<Float, Float, Float>,
        fallback: Int,
        lightness: Float
    ): Int {
        val (r, g, b) = color
        val (h, s, _) = rgbToHsl(r, g, b)
        val chroma = chromaOf(r, g, b)
        // ほぼ無彩色 → 無理に色を作らない。
        if (chroma < AlbumArtTone.MIN_CHROMA || s < 0.04f) return fallback
        val light = if (lightness.isFinite()) {
            lightness.coerceIn(AlbumArtTone.MIN_LIGHTNESS, AlbumArtTone.PALE_MAX_LIGHTNESS)
        } else {
            AlbumArtTone.MIN_LIGHTNESS
        }
        // 同じ色の幅を、新しい明度での HSL の彩度に直す。
        val saturation = if (light > 0.5f) {
            chroma / (2f * (1f - light))
        } else {
            chroma / (2f * light)
        }
        return hslToArgb(h, saturation.coerceIn(0f, 1f), light)
    }
}

/**
 * ジャケットの「白っぽさ」から、アンビエントに置く明るさ・彩度を決める（v1.9.7）。
 *
 * 依頼：「元のジャケットの彩度・明度・白っぽさの雰囲気をできる限りそのまま反映する。
 * 白・明るい画素の割合が高いジャケットではさらに淡く・明るめ寄り（白文字が読める上限内、
 * 例：明度 0.48〜0.60 程度）に調整し、暗い・鮮やかなジャケットはそのまま濃く鮮やかに」。
 *
 * 端末なしで確かめられる純粋な計算。
 */
internal object AlbumArtTone {

    /** この明るさ以上の画素を「白・明るい画素」として数える。 */
    const val BRIGHT_LIGHTNESS = 0.78f

    /** ここまでは「白っぽくない」ジャケット（元の明るさをそのまま使う）。 */
    const val PALE_SHARE_START = 0.35f

    /** ここから先は「ほぼ白のジャケット」（いちばん淡く明るくする）。 */
    const val PALE_SHARE_END = 0.85f

    /** 背景として使える明度の範囲。 */
    const val MIN_LIGHTNESS = 0.26f
    const val MAX_LIGHTNESS = 0.54f

    /** 白っぽいジャケットで寄せる明度の範囲（白い文字が埋もれない上限）。 */
    const val PALE_MIN_LIGHTNESS = 0.48f
    const val PALE_MAX_LIGHTNESS = 0.60f

    /**
     * 灰色（モノクロ）ジャケットのアンビエントの明度の範囲（v1.9.8）。
     *
     * 依頼：「ジャケットのメインの色が灰色だとなんかアンビエントが黒になってしまう」。
     * 灰色ジャケットの明るさを背景の範囲へ収めるが、**黒く沈まないよう下限を 0.34** にした。
     * AMOLED の黒の上でアンビエントの不透明度（0.58）を掛けても、灰色の光として見える明るさ。
     */
    const val NEUTRAL_MIN_LIGHTNESS = 0.34f
    const val NEUTRAL_MAX_LIGHTNESS = 0.56f

    /**
     * 色として扱う最小の色の幅（chroma = max − min）。
     * これより狭い色（ほぼ灰色の画素）は色を作らず、無難な暗色へ。
     */
    const val MIN_CHROMA = 0.05f

    /** 白っぽいジャケットか（明るめへ寄せるか）。 */
    fun isPale(brightShare: Float): Boolean = share(brightShare) >= PALE_SHARE_START

    /** ジャケットの平均の明るさと白っぽさから、背景に置く明度を決める。 */
    fun targetLightness(averageLightness: Float, brightShare: Float): Float {
        val average = if (averageLightness.isFinite()) averageLightness.coerceIn(0f, 1f) else 0.4f
        val base = average.coerceIn(MIN_LIGHTNESS, MAX_LIGHTNESS)
        if (!isPale(brightShare)) return base
        val pale = ((share(brightShare) - PALE_SHARE_START) / (PALE_SHARE_END - PALE_SHARE_START))
            .coerceIn(0f, 1f)
        val paleLightness = PALE_MIN_LIGHTNESS + (PALE_MAX_LIGHTNESS - PALE_MIN_LIGHTNESS) * pale
        // 元の明るさ → 白っぽいジャケットの明るさへ、白っぽさの度合いに応じて寄せる。
        return (base + (paleLightness - base) * pale).coerceIn(MIN_LIGHTNESS, PALE_MAX_LIGHTNESS)
    }

    private fun share(brightShare: Float): Float =
        if (brightShare.isFinite()) brightShare.coerceIn(0f, 1f) else 0f

    /**
     * 灰色（モノクロ）ジャケットのアンビエントに置く明度（v1.9.8）。
     *
     * ジャケットの明るさ（白黒写真の明るいグレー〜中間のスレートグレー）をそのまま活かしつつ、
     * [NEUTRAL_MIN_LIGHTNESS]〜[NEUTRAL_MAX_LIGHTNESS] に収める。
     * 暗い灰色のジャケットでも真っ黒な背景にならず、上品なグレーの光になる。
     */
    fun neutralLightness(averageLightness: Float, brightShare: Float): Float =
        targetLightness(averageLightness, brightShare)
            .coerceIn(NEUTRAL_MIN_LIGHTNESS, NEUTRAL_MAX_LIGHTNESS)
}
