package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.lyrics.WordHighlight
import com.umeonigiri.chargescreensaver.lyrics.WordTiming
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.9.10: カラオケの色付けが **白・薄い・白** の虫食いにならないことを、画素で確かめる。
 *
 * 依頼：「謎に白くなってないところがある／白と白に挟まれて」。
 *
 * v1.9.9 までは、浮き上がり中の文字を切り出したテクスチャの中でも
 * ブラシを `revealX - 切り出し位置` で渡していた。`drawText` のグラデーションは
 * キャンバス座標で作られるので、この数文字だけ色が左へずれ、**いま歌っている文字が
 * 薄いまま取り残され**、その手前は白・直後の文字はフェザーで半白になっていた。
 *
 * ここでは lrc.red と同じ「文節ごとの時刻」で「透明な彗星をぼんやりと」を組み、
 * 歌っている途中のいくつかの位置で **1文字ずつの明るさ** を測る。
 *  - 白くなった所より右に「薄いままの文字」が残っていない（明るさが左から右へ単調に下がる）
 *  - いま歌っている文字（境界）が、未唱のまま取り残されていない
 * を固定する。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LyricSweepHoleRenderTest {

    @get:Rule
    val rule = createComposeRule()

    private val text = "透明な彗星をぼんやりと"

    /** lrc.red 風の文節ごとの時刻（透明な→彗星→を→ぼんやりと）。 */
    private fun words(): List<WordTiming> = listOf(
        WordTiming(0, 1_050, "透明な"),
        WordTiming(1_050, 1_750, "彗星"),
        WordTiming(1_750, 1_950, "を"),
        WordTiming(1_950, 3_000, "ぼんやりと")
    )

    private var position by mutableLongStateOf(0L)

    private fun state(p: Long) = MediaInfoState(
        hasPermission = true,
        isActive = true,
        isPlaying = false,
        title = "ray",
        artist = "BUMP OF CHICKEN",
        positionMs = p,
        durationMs = 300_000L
    )

    private fun Bitmap.lum(x: Int, y: Int): Int {
        val pixel = getPixel(x, y)
        return (((pixel shr 16) and 0xFF) * 3 + ((pixel shr 8) and 0xFF) * 6 + (pixel and 0xFF)) / 10
    }

    /** 行の文字を1文字ずつに区切って、その中の一番明るい画素（0..255）を返す。 */
    private fun Bitmap.charBrightness(): List<Int> {
        val rows = (0 until height).filter { y -> (0 until width).any { x -> lum(x, y) > 20 } }
        if (rows.isEmpty()) return emptyList()
        val top = rows.first()
        val bottom = rows.last()
        val left = (0 until width).first { x -> (top..bottom).any { y -> lum(x, y) > 20 } }
        val right = (width - 1 downTo 0).first { x -> (top..bottom).any { y -> lum(x, y) > 20 } }
        val pitch = (right - left + 1) / text.length.toFloat()
        return (0 until text.length).map { index ->
            val x0 = (left + pitch * index).toInt()
            val x1 = (left + pitch * (index + 1)).toInt().coerceAtMost(width)
            var best = 0
            for (x in x0 until x1) for (y in top..bottom) {
                val value = lum(x, y)
                if (value > best) best = value
            }
            best
        }
    }

    @Test
    fun `歌っている途中で白と白に挟まれた薄い文字が残らない`() {
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    Box(Modifier.width(360.dp)) {
                        SweptLyricRow(
                            text = text,
                            words = words(),
                            media = state(position),
                            fallbackPositionMs = position,
                            color = Color.White,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            minRowHeight = 22.dp,
                            bold = true,
                            textAlign = TextAlign.Start,
                            lineStartMs = 0L,
                            lineEndMs = 3_000L,
                            maxLines = 2
                        )
                    }
                }
            }
        }
        val charWords = WordHighlight.charLevelWords(words())
        // 歌っている途中（境界が文字の内側にある）位置だけを見る。
        val positions = listOf(400L, 750L, 1_100L, 1_450L, 1_600L, 1_800L, 2_000L, 2_200L, 2_400L, 2_600L, 2_800L)
        positions.forEach { p ->
            position = p
            rule.waitForIdle()
            val bitmap: Bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
            val cells = bitmap.charBrightness()
            assertEquals("文字が${text.length}個に分かれていない", text.length, cells.size)

            val revealed = LyricSweep.revealedChars(text, charWords, p)
            // 1) 左から右へ、明るさは下がる一方（＝白くなった所の右に薄い文字が残らない）。
            for (i in cells.indices) {
                for (j in i + 1 until cells.size) {
                    assertTrue(
                        "p=$p で ${i + 1}文字目(${cells[i]})より右の ${j + 1}文字目(${cells[j]})が明るい（虫食い）: $cells",
                        cells[j] <= cells[i] + 25
                    )
                }
            }
            // 2) いま歌っている文字が、未唱の明るさのまま取り残されていない。
            val boundary = revealed.toInt().coerceIn(0, cells.size - 1)
            if (revealed - boundary > 0.15f && boundary < cells.size) {
                assertTrue(
                    "p=$p revealed=$revealed で歌っている${boundary + 1}文字目が薄いまま(${cells[boundary]}): $cells",
                    cells[boundary] > 120
                )
            }
        }
    }
}
