package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.7.0: ジャケットから主色・アクセント色を取り出す計算のテスト。
 *
 *  - 鮮やかな赤だけのジャケット → 主色は赤系（R が G・B より大きい）
 *  - 赤と青が混ざったジャケット → 主色とアクセント色の色相が離れている（2箱＝60度以上）
 *  - 白黒のジャケット → 無理に色を作らず、青みがかった暗いグレー
 *  - 空・壊れた入力でも落ちない
 */
class AlbumArtPaletteTest {

    private fun pixelsOf(argb: Int, count: Int = 64): IntArray = IntArray(count) { argb }

    private fun red(argb: Int) = (argb shr 16) and 0xFF
    private fun green(argb: Int) = (argb shr 8) and 0xFF
    private fun blue(argb: Int) = argb and 0xFF

    private fun hueOf(argb: Int): Float {
        val (h, _, _) = AlbumArtPalette.rgbToHsl(
            red(argb) / 255f,
            green(argb) / 255f,
            blue(argb) / 255f
        )
        return h
    }

    @Test
    fun `a red jacket gives a red primary tint`() {
        val tint = AlbumArtPalette.fromPixels(pixelsOf(0xFFE02020.toInt()), 8, 8)
        assertTrue(red(tint.primaryArgb) > green(tint.primaryArgb))
        assertTrue(red(tint.primaryArgb) > blue(tint.primaryArgb))
    }

    @Test
    fun `a red and blue jacket gives two separated hues`() {
        val pixels = IntArray(64) { index ->
            if (index % 2 == 0) 0xFFD02525.toInt() else 0xFF2540D0.toInt()
        }
        val tint = AlbumArtPalette.fromPixels(pixels, 8, 8)
        val primaryBucket = (hueOf(tint.primaryArgb) / 30f).toInt()
        val accentBucket = (hueOf(tint.accentArgb) / 30f).toInt()
        assertTrue(
            "主色とアクセント色の色相が離れている（$primaryBucket / $accentBucket）",
            AlbumArtPalette.hueDistanceBuckets(primaryBucket, accentBucket) >= 1
        )
        assertNotEquals(tint.primaryArgb, tint.accentArgb)
    }

    @Test
    fun `a grayscale jacket keeps its own grey instead of going black`() {
        // v1.9.8: 明るいグレーと黒の白黒ジャケット。以前は 0xFF232A38（ほぼ黒）へ落ちていた。
        val gray = IntArray(64) { index -> if (index % 2 == 0) 0xFF8A8A8A.toInt() else 0xFF202020.toInt() }
        val tint = AlbumArtPalette.fromPixels(gray, 8, 8)
        assertTrue("白黒ジャケットは isNeutral", tint.isNeutral)
        val (_, saturation, lightness) = hslOf(tint.primaryArgb)
        // 黒く沈まず、ジャケットのグレーらしい明るさを持つ
        assertTrue("明るさが黒に潰れている: $lightness", lightness >= AlbumArtTone.NEUTRAL_MIN_LIGHTNESS - 0.001f)
        assertTrue("明るすぎる: $lightness", lightness <= AlbumArtTone.NEUTRAL_MAX_LIGHTNESS + 0.001f)
        // 無理に色を作らない（うっすら寒色寄りのグレーまで）
        assertTrue("色味が付きすぎている: $saturation", saturation <= 0.16f)
        assertNotEquals("2色目は少し深いグレー", tint.primaryArgb, tint.accentArgb)
    }

    @Test
    fun `a bright grey jacket gives a bright silver ambient`() {
        val tint = AlbumArtPalette.fromPixels(pixelsOf(0xFFB4B4B4.toInt()), 8, 8)
        val (_, _, lightness) = hslOf(tint.primaryArgb)
        assertTrue("明るいグレーなのに暗い: $lightness", lightness >= 0.45f)
        assertTrue("白い文字が埋もれる上限を超えた: $lightness", lightness <= AlbumArtTone.NEUTRAL_MAX_LIGHTNESS + 0.001f)
    }

    @Test
    fun `a dark grey jacket still stays above black`() {
        val tint = AlbumArtPalette.fromPixels(pixelsOf(0xFF3A3A3A.toInt()), 8, 8)
        val (_, _, lightness) = hslOf(tint.primaryArgb)
        assertTrue("暗い灰色が黒になっている: $lightness", lightness >= AlbumArtTone.NEUTRAL_MIN_LIGHTNESS - 0.001f)
    }

    @Test
    fun `a grey jacket with a real colour keeps the grey as primary and the colour as accent`() {
        // 白黒写真に赤い帯が入ったジャケット（グレー8割・赤2割）
        val pixels = IntArray(100) { index ->
            if (index % 10 < 2) 0xFFD02525.toInt() else 0xFF9A9A9A.toInt()
        }
        val tint = AlbumArtPalette.fromPixels(pixels, 10, 10)
        val (primaryHue, primarySaturation, _) = hslOf(tint.primaryArgb)
        assertTrue("主色は灰色（彩度が低い）: $primarySaturation", primarySaturation <= 0.16f)
        assertEquals("灰色の色相は寒色寄り", 195f, primaryHue, 40f)
        val accentHue = hueOf(tint.accentArgb)
        assertTrue("2色目は赤系: $accentHue", accentHue < 30f || accentHue > 330f)
    }

    @Test
    fun `empty or broken input falls back to the neutral tint`() {
        val empty = AlbumArtPalette.fromPixels(IntArray(0), 0, 0)
        assertEquals(AlbumArtPalette.NEUTRAL_PRIMARY_ARGB, empty.primaryArgb)
        val alsoEmpty = AlbumArtPalette.fromPixels(IntArray(10), -1, 5)
        assertEquals(AlbumArtPalette.NEUTRAL_PRIMARY_ARGB, alsoEmpty.primaryArgb)
    }

    @Test
    fun `transparent pixels are ignored`() {
        val pixels = IntArray(64) { 0x00E02020 }
        val tint = AlbumArtPalette.fromPixels(pixels, 8, 8)
        assertEquals(AlbumArtPalette.NEUTRAL_PRIMARY_ARGB, tint.primaryArgb)
    }

    @Test
    fun `the tint is darkened so white text stays readable`() {
        // 真っ白に近いジャケットでも、返す色は暗い（明度0.46以下）に落とす
        val tint = AlbumArtPalette.fromPixels(pixelsOf(0xFFF5F5F5.toInt()), 8, 8)
        val lightness = (red(tint.primaryArgb) + green(tint.primaryArgb) + blue(tint.primaryArgb)) / 3f / 255f
        assertTrue("明度が暗い: $lightness", lightness <= AlbumArtPalette.MAX_LIGHTNESS + 0.02f)
    }

    @Test
    fun `hsl conversion round trips`() {
        for (hue in listOf(0f, 30f, 120f, 240f, 330f)) {
            val argb = AlbumArtPalette.hslToArgb(hue, 0.6f, 0.4f)
            val (h, s, l) = AlbumArtPalette.rgbToHsl(
                red(argb) / 255f,
                green(argb) / 255f,
                blue(argb) / 255f
            )
            assertEquals(hue, h, 2f)
            assertEquals(0.6f, s, 0.02f)
            assertEquals(0.4f, l, 0.02f)
        }
    }

    @Test
    fun `hue buckets wrap around the color wheel`() {
        assertEquals(1, AlbumArtPalette.hueDistanceBuckets(0, 1))
        assertEquals(1, AlbumArtPalette.hueDistanceBuckets(11, 0))
        assertEquals(2, AlbumArtPalette.hueDistanceBuckets(0, 2))
        assertEquals(6, AlbumArtPalette.hueDistanceBuckets(0, 6))
    }

    // ------------------------------------------------- v1.9.2: ジャケットの色に素直に寄せる

    @Test
    fun `単色系のジャケットは同系色のアクセントになる`() {
        // 赤と、そのすぐ隣の色相（だいだい寄りの赤）だけでできたジャケット。
        // v1.9.1 までは色相を60度以上回して別の色を混ぜていた。
        val pixels = IntArray(64) { index ->
            if (index % 4 == 0) 0xFFE02020.toInt() else 0xFFF06040.toInt()
        }
        val tint = AlbumArtPalette.fromPixels(pixels, 8, 8)
        val primaryBucket = (hueOf(tint.primaryArgb) / 30f).toInt()
        val accentBucket = (hueOf(tint.accentArgb) / 30f).toInt()
        assertTrue(
            "アクセントは同系色（$primaryBucket / $accentBucket）",
            AlbumArtPalette.hueDistanceBuckets(primaryBucket, accentBucket) <=
                AlbumArtPalette.SAME_FAMILY_BUCKETS
        )
        assertNotEquals(tint.primaryArgb, tint.accentArgb)
    }

    @Test
    fun `単色のジャケットでも色相は大きく回さない`() {
        val tint = AlbumArtPalette.fromPixels(pixelsOf(0xFF20A040.toInt()), 8, 8)
        val primaryBucket = (hueOf(tint.primaryArgb) / 30f).toInt()
        val accentBucket = (hueOf(tint.accentArgb) / 30f).toInt()
        assertTrue(
            "緑のジャケットに別の色が混ざらない（$primaryBucket / $accentBucket）",
            AlbumArtPalette.hueDistanceBuckets(primaryBucket, accentBucket) <=
                AlbumArtPalette.SAME_FAMILY_BUCKETS
        )
    }

    @Test
    fun `色は以前より明るく、文字の見やすさの範囲に保つ`() {
        val tint = AlbumArtPalette.fromPixels(pixelsOf(0xFFD02525.toInt()), 8, 8)
        val (_, _, lightness) = AlbumArtPalette.rgbToHsl(
            red(tint.primaryArgb) / 255f,
            green(tint.primaryArgb) / 255f,
            blue(tint.primaryArgb) / 255f
        )
        assertTrue("以前の 0.34 より明るい: $lightness", lightness >= 0.38f)
        assertTrue(
            "白い文字が埋もれない上限以下: $lightness",
            lightness <= AlbumArtPalette.MAX_LIGHTNESS + 0.02f
        )
    }

    @Test
    fun `赤と青のジャケットは実在する2色をそのまま使う`() {
        val pixels = IntArray(64) { index ->
            if (index % 2 == 0) 0xFFD02525.toInt() else 0xFF2540D0.toInt()
        }
        val tint = AlbumArtPalette.fromPixels(pixels, 8, 8)
        // 主色とアクセント色のどちらも、ジャケットに実在する色の色相から大きく外れない
        val primary = hueOf(tint.primaryArgb)
        val accent = hueOf(tint.accentArgb)
        assertTrue("主色は赤系: $primary", primary < 30f || primary > 330f)
        assertTrue("アクセントは青系: $accent", accent > 200f && accent < 260f)
    }

    // ------------------------------------------------- v1.9.4: 小面積の差し色を拾わない

    @Test
    fun `黄色メインに小さなピンクの差し色があってもアクセントは黄色系になる`() {
        // ONE OK ROCK『Ambitions』のように、黄色がほとんどで右下に小さなピンクの×だけのジャケット。
        // v1.9.3 までは次点の色を「重みが0より大きい」だけで採っていたため、この小さなピンクが
        // アクセントになりアンビエント全体がピンクに寄っていた。
        val pixels = IntArray(64) { index ->
            // 64画素中3画素（約4.7%）だけピンク
            if (index >= 61) 0xFFE02A6A.toInt() else 0xFFF5D020.toInt()
        }
        val tint = AlbumArtPalette.fromPixels(pixels, 8, 8)
        val primaryHue = hueOf(tint.primaryArgb)
        val accentHue = hueOf(tint.accentArgb)
        assertTrue("主色は黄色系: $primaryHue", primaryHue in 30f..75f)
        assertTrue(
            "アクセントも黄色の同系色（ピンクへ飛ばない）: $accentHue",
            AlbumArtPalette.hueDistanceBuckets(
                (primaryHue / 30f).toInt(),
                (accentHue / 30f).toInt()
            ) <= AlbumArtPalette.SAME_FAMILY_BUCKETS
        )
        assertTrue(
            "アクセントはピンク・マゼンタの色相（300〜350度）ではない: $accentHue",
            accentHue < 300f || accentHue > 350f
        )
    }

    @Test
    fun `面積のある2色目は今までどおりアクセントに採る`() {
        // しきい値を入れたせいで、本当に2色のジャケットの色が使えなくなっていないこと。
        // 赤 6 : 青 4 くらいの面積比。
        val pixels = IntArray(100) { index ->
            if (index % 10 < 4) 0xFF2540D0.toInt() else 0xFFD02525.toInt()
        }
        val tint = AlbumArtPalette.fromPixels(pixels, 10, 10)
        val primary = hueOf(tint.primaryArgb)
        val accent = hueOf(tint.accentArgb)
        assertTrue("主色は赤系: $primary", primary < 30f || primary > 330f)
        assertTrue("アクセントは青系: $accent", accent > 200f && accent < 260f)
    }

    @Test
    fun `ジャケット全体の5パーセント未満の色はアクセントにしない`() {
        val mostlyYellow = IntArray(200) { index ->
            if (index >= 196) 0xFF2540D0.toInt() else 0xFFF5D020.toInt()
        }
        val tint = AlbumArtPalette.fromPixels(mostlyYellow, 20, 10)
        val primaryHue = hueOf(tint.primaryArgb)
        val accentHue = hueOf(tint.accentArgb)
        assertTrue(
            "青へ飛ばず黄色の同系色: $accentHue",
            AlbumArtPalette.hueDistanceBuckets(
                (primaryHue / 30f).toInt(),
                (accentHue / 30f).toInt()
            ) <= AlbumArtPalette.SAME_FAMILY_BUCKETS
        )
    }

    // -------------------------------------- v1.9.7: 淡いジャケットは淡いまま

    private fun hslOf(argb: Int): Triple<Float, Float, Float> = AlbumArtPalette.rgbToHsl(
        red(argb) / 255f,
        green(argb) / 255f,
        blue(argb) / 255f
    )

    /**
     * 白背景に淡い水色のジャケット（明るい配色）の例。
     * 白は色としては採られないので、色の箱には淡い水色だけが入る。
     */
    private fun whiteWithPaleBlue(): IntArray = IntArray(400) { index ->
        if (index % 4 == 0) 0xFFCFE0F5.toInt() else 0xFFF7F8FB.toInt()
    }

    @Test
    fun `白ベースの淡い水色ジャケットは、淡い水色のまま出る`() {
        val tint = AlbumArtPalette.fromPixels(whiteWithPaleBlue(), 20, 20)
        val (hue, saturation, lightness) = hslOf(tint.primaryArgb)
        // 色相は水色のまま（濃い紺や青紫へ化けない）
        assertTrue("水色の色相から外れた: $hue", hue in 180f..240f)
        // 明るめ（0.48〜0.60程度）に寄る
        assertTrue("淡いのに暗い: $lightness", lightness >= AlbumArtTone.PALE_MIN_LIGHTNESS - 0.02f)
        assertTrue(
            "白い文字が埋もれる上限を超えた: $lightness",
            lightness <= AlbumArtTone.PALE_MAX_LIGHTNESS + 0.02f
        )
        // 彩度は元の淡さのまま（以前の 0.32 下限で濃くされていた）
        assertTrue("淡さが失われている（彩度 $saturation）", saturation <= 0.32f)
        assertTrue("色味が消えている（彩度 $saturation）", saturation >= 0.08f)
    }

    @Test
    fun `淡いジャケットは以前の濃い紺にならない`() {
        // v1.9.6 までは s を 0.32 以上へ強制し、明度を 0.42 に落としていた
        //（結果は RGB でおよそ (36, 84, 120) 前後の濃い紺）。
        val tint = AlbumArtPalette.fromPixels(whiteWithPaleBlue(), 20, 20)
        val bright = (red(tint.primaryArgb) + green(tint.primaryArgb) + blue(tint.primaryArgb)) / 3f
        assertTrue("淡い水色が濃い色になっている（明るさ $bright）", bright >= 120f)
    }

    @Test
    fun `暗く鮮やかなジャケットは暗いまま鮮やかに出る`() {
        val deepBlue = AlbumArtPalette.fromPixels(pixelsOf(0xFF102060.toInt()), 8, 8)
        val (hue, saturation, lightness) = hslOf(deepBlue.primaryArgb)
        assertTrue("青の色相: $hue", hue in 200f..260f)
        assertTrue("暗い: $lightness", lightness <= AlbumArtPalette.MAX_LIGHTNESS + 0.02f)
        assertTrue("鮮やかさが残る: $saturation", saturation >= 0.45f)
    }

    @Test
    fun `鮮やかな赤は明るさをそのまま使う（無理に暗くしない）`() {
        val tint = AlbumArtPalette.fromPixels(pixelsOf(0xFFD02525.toInt()), 8, 8)
        val (_, saturation, lightness) = hslOf(tint.primaryArgb)
        assertTrue("赤らしい明るさ: $lightness", lightness in 0.42f..0.56f)
        assertTrue("鮮やかさが残る: $saturation", saturation >= 0.55f)
    }

    @Test
    fun `アクセントは主色より少しだけ深い`() {
        val tint = AlbumArtPalette.fromPixels(whiteWithPaleBlue(), 20, 20)
        val primary = hslOf(tint.primaryArgb).third
        val accent = hslOf(tint.accentArgb).third
        assertTrue("アクセントが主色より暗い: $accent / $primary", accent <= primary + 0.001f)
        assertTrue("アクセントが暗すぎる: $accent", accent >= AlbumArtTone.MIN_LIGHTNESS)
    }

    // -------------------------------------- v1.9.7: 明るさの決め方（純粋な計算）

    @Test
    fun `白っぽさの割合で、明るめに寄せるかどうかが決まる`() {
        assertTrue(AlbumArtTone.isPale(0.9f))
        assertTrue(AlbumArtTone.isPale(AlbumArtTone.PALE_SHARE_START))
        assertFalse(AlbumArtTone.isPale(0.1f))
    }

    @Test
    fun `白っぽいジャケットほど明るい背景になる`() {
        val little = AlbumArtTone.targetLightness(0.85f, 0.4f)
        val much = AlbumArtTone.targetLightness(0.85f, 0.9f)
        assertTrue("白っぽいほど明るくない: $little → $much", much >= little)
        assertTrue("明るめの範囲を超えた: $much", much <= AlbumArtTone.PALE_MAX_LIGHTNESS + 0.001f)
        assertTrue("淡いのに暗い: $much", much >= AlbumArtTone.PALE_MIN_LIGHTNESS - 0.001f)
    }

    @Test
    fun `白っぽくないジャケットは元の明るさを背景の範囲でそのまま使う`() {
        assertEquals(0.34f, AlbumArtTone.targetLightness(0.34f, 0.1f), 0.001f)
        assertEquals(
            "暗すぎるジャケットは下限で止める",
            AlbumArtTone.MIN_LIGHTNESS,
            AlbumArtTone.targetLightness(0.05f, 0f),
            0.001f
        )
        assertEquals(
            "明るいが白っぽくはないジャケットは上限で止める",
            AlbumArtTone.MAX_LIGHTNESS,
            AlbumArtTone.targetLightness(0.9f, 0.2f),
            0.001f
        )
    }

    @Test
    fun `壊れた値でも落ちない`() {
        assertTrue(AlbumArtTone.targetLightness(Float.NaN, Float.NaN) in 0f..1f)
        assertFalse(AlbumArtTone.isPale(Float.NaN))
        assertTrue(AlbumArtTone.neutralLightness(Float.NaN, Float.NaN) in 0f..1f)
    }

    // -------------------------------------- v1.9.8: 複数色の抽出と灰色ジャケット

    private fun quarterColors(
        first: Int,
        second: Int,
        third: Int,
        fourth: Int
    ): IntArray = IntArray(400) { index ->
        when ((index % 40) / 10) {
            0 -> first
            1 -> second
            2 -> third
            else -> fourth
        }
    }

    @Test
    fun `カラフルなジャケットは最大4色を取り出す`() {
        // 赤・緑・青・黄が同じ面積のジャケット
        val tint = AlbumArtPalette.fromPixels(
            quarterColors(
                0xFFD02525.toInt(),
                0xFF25B040.toInt(),
                0xFF2540D0.toInt(),
                0xFFE8B020.toInt()
            ),
            20,
            20
        )
        val third = tint.thirdArgb
        val fourth = tint.fourthArgb
        assertTrue("3色目・4色目が取れていない", third != null && fourth != null)
        val buckets = listOf(tint.primaryArgb, tint.accentArgb, third!!, fourth!!)
            .map { (hueOf(it) / 30f).toInt().coerceIn(0, 11) }
        // 3色目・4色目は、主色・2色目とも60度以上離れた色（同じ色の濃淡を並べない）
        for (index in 2..3) {
            for (other in 0 until index) {
                assertTrue(
                    "3色目・4色目の色相が近すぎる（$buckets）",
                    AlbumArtPalette.hueDistanceBuckets(buckets[index], buckets[other]) >=
                        AlbumArtPalette.MIN_DISTINCT_HUE_BUCKETS
                )
            }
        }
        // 4色が同じ色の濃淡になっていない（別々の色相が3つ以上ある）
        assertTrue("色相が2つしかない（$buckets）", buckets.distinct().size >= 3)
    }

    @Test
    fun `アンビエントに置く色は重複しない`() {
        val tint = AlbumArtPalette.fromPixels(
            pixelsOf(0xFFD02525.toInt()),
            8,
            8
        )
        // 単色のジャケットは主色＋同系色の2色だけ（同じ色を並べない）
        assertEquals(2, tint.ambientArgb.size)
        assertEquals(tint.ambientArgb.distinct(), tint.ambientArgb)
    }

    @Test
    fun `単色のジャケットには3色目・4色目を作らない`() {
        val tint = AlbumArtPalette.fromPixels(pixelsOf(0xFF20A040.toInt()), 8, 8)
        assertEquals(null, tint.thirdArgb)
        assertEquals(null, tint.fourthArgb)
    }

    @Test
    fun `小面積の差し色は3色目にもしない`() {
        val pixels = IntArray(400) { index ->
            when {
                index >= 396 -> 0xFF2540D0.toInt() // 1% だけ青
                index >= 392 -> 0xFFE02A6A.toInt() // 1% だけピンク
                else -> 0xFFF5D020.toInt()
            }
        }
        val tint = AlbumArtPalette.fromPixels(pixels, 20, 20)
        assertEquals("小さな差し色を拾っている", null, tint.thirdArgb)
        assertEquals(null, tint.fourthArgb)
    }

    @Test
    fun `3色目・4色目は主色より少しずつ深い`() {
        val tint = AlbumArtPalette.fromPixels(
            quarterColors(
                0xFFD02525.toInt(),
                0xFF25B040.toInt(),
                0xFF2540D0.toInt(),
                0xFFE8B020.toInt()
            ),
            20,
            20
        )
        val primary = hslOf(tint.primaryArgb).third
        val fourth = hslOf(tint.fourthArgb!!).third
        assertTrue("4色目が主色より暗い: $fourth / $primary", fourth <= primary + 0.001f)
        assertTrue("4色目が暗すぎる: $fourth", fourth >= AlbumArtTone.MIN_LIGHTNESS - 0.001f)
    }

    @Test
    fun `灰色ジャケットのアンビエントの明度は黒に沈まない範囲に収まる`() {
        assertEquals(AlbumArtTone.NEUTRAL_MIN_LIGHTNESS, AlbumArtTone.neutralLightness(0.05f, 0f), 0.001f)
        assertEquals(AlbumArtTone.NEUTRAL_MAX_LIGHTNESS, AlbumArtTone.neutralLightness(0.95f, 1f), 0.001f)
        val middle = AlbumArtTone.neutralLightness(0.5f, 0f)
        assertTrue(middle in AlbumArtTone.NEUTRAL_MIN_LIGHTNESS..AlbumArtTone.NEUTRAL_MAX_LIGHTNESS)
    }
}
