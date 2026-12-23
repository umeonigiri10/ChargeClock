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
import com.umeonigiri.chargescreensaver.lyrics.WordTiming
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.9.9: 2行に折り返した歌詞で、**2行目のカラオケ色が2行目の高さに出る**ことを画素で確かめる。
 *
 * 依頼：「歌詞の色付けがバグってる」。
 *
 * v1.9.7 は浮き上がり中の文字を切り出す縦の範囲を「その行の帯」に限ったが、置く位置は
 * キャンバスの先頭（0）のままだった。そのため2行目の文字が浮き上がっている数フレームだけ
 * 1行目の高さに描かれていた（＝同じ文字が上にも重なって、色付けが乱れて見える）。
 *
 * ここでは1行目を左端の「A」だけにして、2行目の「B」を右寄りに置く。2行目の文字が
 * 1行目の高さに描かれれば、1行目の右側（もともと何も無い所）に白い画素が現れる。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SweptLyricBandRenderTest {

    @get:Rule
    val rule = createComposeRule()

    // 1行目は左端に「A」、2行目は右寄りに「B」。
    private val text = "A\n" + " ".repeat(26) + "B"

    /** 2行目の「B」の文字位置（この文字が浮き上がっている瞬間を描く）。 */
    private val secondLineCharIndex = text.indexOf('B')

    private fun words(): List<WordTiming> = text.mapIndexed { index, char ->
        WordTiming(startMs = index * 120L, endMs = (index + 1) * 120L, text = char.toString())
    }

    private fun state(positionMs: Long) = MediaInfoState(
        hasPermission = true,
        isActive = true,
        isPlaying = false,
        title = "Song",
        artist = "Artist",
        positionMs = positionMs,
        durationMs = 200_000L
    )

    private var position by mutableLongStateOf(0L)

    private fun renderAt(positionMs: Long): Bitmap {
        position = positionMs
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
                            bold = false,
                            textAlign = TextAlign.Start,
                            lineStartMs = 0L,
                            lineEndMs = 200_000L,
                            maxLines = 2
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        return rule.onRoot().captureToImage().asAndroidBitmap()
    }

    private fun Bitmap.luminanceAt(x: Int, y: Int): Int {
        val pixel = getPixel(x, y)
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        return (r * 3 + g * 6 + b) / 10
    }

    /** 2行目（下の行）の文字が始まる y。行と行のあいだの隙間で区切る。 */
    private fun Bitmap.secondLineTopY(): Int {
        val textRows = (0 until height).filter { y ->
            (0 until width).any { x -> luminanceAt(x, y) > 32 }
        }
        if (textRows.size < 2) return height / 2
        for (index in 1 until textRows.size) {
            if (textRows[index] - textRows[index - 1] > 6) return textRows[index]
        }
        return height / 2
    }

    @Test
    fun `2行目の色は1行目の高さに描かれない`() {
        // 2行目の「B」を歌い始めたところ（浮き上がりの最中）。
        val bitmap = renderAt(secondLineCharIndex * 120L + 60L)
        val secondLineTop = bitmap.secondLineTopY()

        // 1行目の右側（x >= 150）はもともと何も無い。ここに白い画素があれば、
        // 2行目の文字が1行目の高さに描かれている（v1.9.8 の不具合）。
        var ghosts = 0
        var secondLineBright = 0
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                if (bitmap.luminanceAt(x, y) <= 120) continue
                if (y < secondLineTop) {
                    if (x >= 150) ghosts++
                } else {
                    secondLineBright++
                }
            }
        }
        assertTrue("2行目の文字が白くなっていない（$secondLineBright 画素）", secondLineBright > 0)
        assertTrue("2行目の文字が1行目の高さにも描かれている（$ghosts 画素）", ghosts < 12)
    }
}
