package com.umeonigiri.chargescreensaver.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.8.3: ジャケットのサムネイルの保存と表示設定（本物の Bitmap とファイルで確かめる）。
 *
 * 依頼：「あとAt Music機能にアルバムのジャケットは追加できないのかな／さすがに著作権？」
 *       「設定に追加しといて」。
 *
 * 確かめること:
 *  - 設定は既定 ON で、OFF にすると保存しない（＝著作権配慮のトグルが効いている）。
 *  - 再生中に受け取ったジャケットは 96px 角に小さくされて、曲ごとのファイルに残る。
 *  - 同じ曲をもう一度観測しても書き直さない（無駄な I/O をしない）。
 *  - 統計をすべて消すと、集めたジャケットも一緒に消える。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AtMusicArtCacheTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        AtMusicRepository.setShowArt(context, true)
        AtMusicRepository.setEnabled(context, true)
        AtMusicArtCache.clear(context)
        AtMusicArtCache.forgetForTest()
        AtMusicRepository.forgetForTest()
    }

    /** テスト用のジャケット（400×300 の絵）。 */
    private fun art(width: Int = 400, height: Int = 300): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(30, 60, 90))
        canvas.drawRect(10f, 10f, width - 10f, height - 10f, Paint().apply { color = Color.WHITE })
        return bitmap
    }

    @Test
    fun `ジャケット表示の設定は既定ONで保存できる`() {
        assertTrue("既定は ON", AtMusicRepository.isShowArt(context))
        AtMusicRepository.setShowArt(context, false)
        assertTrue("OFF が保存される", !AtMusicRepository.isShowArt(context))
        AtMusicRepository.setShowArt(context, true)
        assertTrue("また ON にできる", AtMusicRepository.isShowArt(context))
    }

    @Test
    fun `再生中のジャケットは小さく保存される`() {
        AtMusicArtCache.capture(context, "SampleSong", "Sample Artist", art())
        AtMusicArtCache.awaitForTest()

        val file = AtMusicArtCache.fileFor(context, "SampleSong", "Sample Artist")
        assertNotNull("保存されたファイルがある", file)
        assertTrue("中身がある（${file?.length()}バイト）", (file?.length() ?: 0L) > 0L)

        val decoded = AtMusicArtCache.load(context, "SampleSong", "Sample Artist")
        assertNotNull("読み戻せる", decoded)
        assertEquals("96px 角に縮小される", AtMusicArtRules.THUMB_PX, decoded?.width)
        assertEquals(AtMusicArtRules.THUMB_PX, decoded?.height)
    }

    @Test
    fun `表示OFFのときは保存しない（著作権への配慮）`() {
        AtMusicRepository.setShowArt(context, false)
        AtMusicArtCache.forgetForTest()

        AtMusicArtCache.capture(context, "SampleSong", "Sample Artist", art())
        AtMusicArtCache.awaitForTest()

        assertNull(AtMusicArtCache.fileFor(context, "SampleSong", "Sample Artist"))
        assertEquals(0, AtMusicArtCache.count(context))
    }

    @Test
    fun `同じ曲は書き直さない`() {
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()
        val file = AtMusicArtCache.fileFor(context, "曲", "歌手")
        val firstLength = file?.length() ?: 0L
        val firstModified = file?.lastModified() ?: 0L

        Thread.sleep(1100L)
        // もう一度観測しても（毎秒ティックと同じ）、保存済みなので何もしない。
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()

        val again = AtMusicArtCache.fileFor(context, "曲", "歌手")
        assertEquals(firstLength, again?.length() ?: 0L)
        assertEquals(firstModified, again?.lastModified() ?: 0L)
        assertEquals(1, AtMusicArtCache.count(context))
    }

    @Test
    fun `統計をすべて消すとジャケットも消える`() {
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()
        assertNotNull(AtMusicArtCache.fileFor(context, "曲", "歌手"))

        AtMusicRepository.clearAll(context)

        assertNull(AtMusicArtCache.fileFor(context, "曲", "歌手"))
        assertEquals(0, AtMusicArtCache.count(context))
    }

    @Test
    fun `曲名やアーティストが空のときは保存しない`() {
        AtMusicArtCache.capture(context, "", "歌手", art())
        AtMusicArtCache.capture(context, "曲", "", art())
        AtMusicArtCache.awaitForTest()
        assertEquals(0, AtMusicArtCache.count(context))
    }

    @Test
    fun `上限を超えたら古いジャケットから消える`() {
        // 上限（200枚）を実際に作るのは重いので、消す対象の決め方は
        // [AtMusicArtRulesTest] で確かめている。ここでは上限の値だけ固定しておく。
        assertEquals(200, AtMusicArtRules.MAX_FILES)
        val dir = AtMusicArtCache.dir(context)
        assertTrue("保存先は filesDir の下", dir.absolutePath.contains("at_music_art"))
    }

    @Test
    fun `統計のリセットと同時に終わった保存が、消したサムネイルを復活させない`() {
        // 依頼書 §1「AtMusicArtCache.kt の非同期保存とキャッシュ削除の競合」。
        // 裏スレッドが書き終わる前に消しても、書き終わった側が自分のファイルを消す。
        val before = AtMusicArtCache.generationForTest()
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicRepository.clearAll(context)
        AtMusicArtCache.awaitForTest()
        AtMusicArtCache.awaitForTest()

        assertEquals(0, AtMusicArtCache.count(context))
        assertNull(AtMusicArtCache.fileFor(context, "曲", "歌手"))
        assertTrue("削除で世代が進む（飛んでいる保存を無効にする）", AtMusicArtCache.generationForTest() > before)
    }

    // ------------------------------------------------- v2.5.12: 表示漏れの修正 --

    @Test
    fun `保存が終わると版が上がり画面が読み直せる`() {
        val before = AtMusicArtCache.version.value
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()
        assertTrue("保存後に版が上がる", AtMusicArtCache.version.value > before)

        val beforeClear = AtMusicArtCache.version.value
        AtMusicArtCache.clear(context)
        assertTrue("削除でも版が上がる", AtMusicArtCache.version.value > beforeClear)
    }

    @Test
    fun `ジャケットがまだ届いていない時は何もせず後から届いたぶんを保存する`() {
        // 曲が変わった直後はアルバムアートが null のことがある（albumArtPending）。
        AtMusicArtCache.capture(context, "曲", "歌手", null)
        AtMusicArtCache.awaitForTest()
        assertNull("null のときは作らない", AtMusicArtCache.fileFor(context, "曲", "歌手"))

        // 後から届いたジャケットを観測（毎秒ティック／状態更新）すると保存される。
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()
        assertNotNull("後から届いたジャケットが保存される", AtMusicArtCache.fileFor(context, "曲", "歌手"))
    }

    @Test
    fun `保存済みのファイルが消えたら同じ起動中でももう一度保存する`() {
        // 上限（200枚）で古いものから追い出された場合など。
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()
        val file = AtMusicArtCache.fileFor(context, "曲", "歌手")
        assertNotNull(file)
        assertTrue("ファイルを消す（追い出しを再現）", file!!.delete())

        val before = AtMusicArtCache.version.value
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()
        assertNotNull("消えたファイルは再保存される", AtMusicArtCache.fileFor(context, "曲", "歌手"))
        assertTrue("画面が読み直せるよう版が上がる", AtMusicArtCache.version.value > before)
    }

    @Test
    fun `書きかけの一時ファイルは枚数に数えず完成品だけ残す`() {
        val dir = AtMusicArtCache.dir(context).apply { mkdirs() }
        val key = AtMusicArtCache.keyFor("曲", "歌手")
        val temp = File(dir, AtMusicArtCache.fileName(key) + AtMusicArtCache.TEMP_SUFFIX)
        temp.writeBytes(byteArrayOf(1, 2, 3))
        assertEquals("一時ファイルは数えない", 0, AtMusicArtCache.count(context))
        assertNull("一時ファイルはサムネイルとして見せない", AtMusicArtCache.fileFor(context, "曲", "歌手"))

        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()
        assertEquals(1, AtMusicArtCache.count(context))
        val leftovers = dir.listFiles()?.filter { it.name.endsWith(AtMusicArtCache.TEMP_SUFFIX) } ?: emptyList()
        assertTrue("完成したら一時ファイルは残さない: ${leftovers.map { it.name }}", leftovers.isEmpty())
        assertNotNull(AtMusicArtCache.load(context, "曲", "歌手"))
    }

    @Test
    fun `一時ファイルはサムネイルのファイルとして扱わない`() {
        val dir = AtMusicArtCache.dir(context).apply { mkdirs() }
        val key = AtMusicArtCache.keyFor("別の曲", "歌手")
        val temp = File(dir, AtMusicArtCache.fileName(key) + AtMusicArtCache.TEMP_SUFFIX)
        temp.writeBytes(byteArrayOf(9, 9, 9))
        assertNull(AtMusicArtCache.fileFor(context, "別の曲", "歌手"))
        assertFalse(AtMusicArtCache.fileName(key).endsWith(AtMusicArtCache.TEMP_SUFFIX))
    }

    // ---------------------------------------- v2.5.13: 保存処理の堅牢化 --

    /** エピソードのファイルとして使える小さな JPEG のバイト列。 */
    private fun jpgBytes(): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        art(16, 16).compress(Bitmap.CompressFormat.JPEG, 80, out)
        return out.toByteArray()
    }

    @Test
    fun `前回の保存中に終了して残った一時ファイルは次の保存で片付ける`() {
        val dir = AtMusicArtCache.dir(context).apply { mkdirs() }
        val stale = File(dir, "0123456789abcdef0123.jpg" + AtMusicArtCache.TEMP_SUFFIX)
        stale.writeBytes(byteArrayOf(1, 2, 3, 4))
        val stale2 = File(dir, "another-old.jpg.tmp")
        stale2.writeBytes(byteArrayOf(5, 6))

        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()

        assertFalse("古い一時ファイルは残さない", stale.exists())
        assertFalse(stale2.exists())
        val leftovers = dir.listFiles()
            ?.filter { it.name.endsWith(AtMusicArtCache.TEMP_SUFFIX) } ?: emptyList()
        assertTrue("一時ファイルは残らない: ${leftovers.map { it.name }}", leftovers.isEmpty())
        assertNotNull(AtMusicArtCache.load(context, "曲", "歌手"))
    }

    @Test
    fun `同じ曲の保存が重なっても二重に保存せず版も1回だけ上がる`() {
        val before = AtMusicArtCache.version.value
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()

        assertEquals(1, AtMusicArtCache.count(context))
        assertEquals("保存は1回だけ版が上がる", before + 1, AtMusicArtCache.version.value)
        assertNotNull(AtMusicArtCache.load(context, "曲", "歌手"))
    }

    @Test
    fun `上限を超えたら古い画像から消え、新しい画像と最近の200枚は残る`() {
        val dir = AtMusicArtCache.dir(context).apply { mkdirs() }
        val bytes = jpgBytes()
        val base = System.currentTimeMillis() - 1_000_000L
        for (i in 0 until AtMusicArtRules.MAX_FILES) {
            val file = File(dir, String.format("dummy%03d.jpg", i))
            file.writeBytes(bytes)
            file.setLastModified(base + i * 1_000L)
        }
        assertEquals(AtMusicArtRules.MAX_FILES, AtMusicArtCache.count(context))

        AtMusicArtCache.capture(context, "新しい曲", "歌手", art())
        AtMusicArtCache.awaitForTest()

        assertEquals("上限は200枚のまま", AtMusicArtRules.MAX_FILES, AtMusicArtCache.count(context))
        assertFalse("いちばん古い1枚が消える", File(dir, "dummy000.jpg").exists())
        assertTrue("次の古い1枚は残る", File(dir, "dummy001.jpg").exists())
        assertNotNull("新しい画像は残る", AtMusicArtCache.fileFor(context, "新しい曲", "歌手"))
    }

    @Test
    fun `統計リセットの直後に同じ曲が届いても新しい保存が残る`() {
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicRepository.clearAll(context)
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()
        AtMusicArtCache.awaitForTest()

        assertNotNull("リセット後の保存は残る", AtMusicArtCache.fileFor(context, "曲", "歌手"))
        assertNotNull(AtMusicArtCache.load(context, "曲", "歌手"))
        assertEquals(1, AtMusicArtCache.count(context))
    }

    @Test
    fun `大量の保存とリセットが同時に起きてもリセット後に古い保存が復活しない`() {
        for (i in 0 until 12) {
            AtMusicArtCache.capture(context, "曲$i", "歌手", art())
        }
        AtMusicRepository.clearAll(context)
        AtMusicArtCache.awaitForTest()
        AtMusicArtCache.awaitForTest()

        assertEquals("リセット後に古い保存は残らない", 0, AtMusicArtCache.count(context))
        val leftovers = AtMusicArtCache.dir(context).listFiles()?.map { it.name } ?: emptyList()
        assertTrue("一時ファイルも残らない: $leftovers", leftovers.isEmpty())
    }

    @Test
    fun `破損した画像は読み込みで削除され、次の保存で正しく作り直される`() {
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()
        val file = AtMusicArtCache.fileFor(context, "曲", "歌手")
        assertNotNull(file)
        file!!.writeBytes(byteArrayOf(0x11, 0x22, 0x33, 0x44))

        assertNull("破損ファイルは読めない", AtMusicArtCache.load(context, "曲", "歌手"))
        assertNull("破損ファイルは削除される", AtMusicArtCache.fileFor(context, "曲", "歌手"))

        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()
        val decoded = AtMusicArtCache.load(context, "曲", "歌手")
        assertNotNull("保存し直した画像を読める", decoded)
        assertEquals(AtMusicArtRules.THUMB_PX, decoded?.width)
    }

    @Test
    fun `破損したファイルが残っていても次の保存で上書きして直す`() {
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()
        val file = AtMusicArtCache.fileFor(context, "曲", "歌手")!!
        file.writeBytes(byteArrayOf(0x55, 0x66, 0x77))
        // アプリを再起動した想定（メモリ上の「保存済み」の印がない）。
        AtMusicArtCache.forgetForTest()

        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()
        val decoded = AtMusicArtCache.load(context, "曲", "歌手")
        assertNotNull("破損していたファイルは作り直される", decoded)
        assertEquals(AtMusicArtRules.THUMB_PX, decoded?.width)
    }

    @Test
    fun `保存に失敗しても既存の正常な画像は失わない`() {
        AtMusicArtCache.capture(context, "曲", "歌手", art())
        AtMusicArtCache.awaitForTest()
        val file = AtMusicArtCache.fileFor(context, "曲", "歌手")!!
        val sizeBefore = file.length()
        assertNotNull(AtMusicArtCache.load(context, "曲", "歌手"))

        // アプリ再起動後に、使い物にならない Bitmap が届いた想定。
        AtMusicArtCache.forgetForTest()
        val broken = art()
        broken.recycle()
        AtMusicArtCache.capture(context, "曲", "歌手", broken)
        AtMusicArtCache.awaitForTest()

        assertEquals("既存のファイルは残る", sizeBefore, file.length())
        val after = AtMusicArtCache.load(context, "曲", "歌手")
        assertNotNull("既存の正常な画像を読める", after)
        assertEquals(AtMusicArtRules.THUMB_PX, after?.width)
        assertEquals(1, AtMusicArtCache.count(context))
    }
}
