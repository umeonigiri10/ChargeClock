package com.umeonigiri.chargescreensaver.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * v1.8.3: 「at Music」の曲リストに出す、アルバムジャケットの小さなサムネイル。
 *
 * 依頼：「あとAt Music機能にアルバムのジャケットは追加できないのかな／さすがに著作権？」
 * 「設定に追加しといて」。
 *
 * 方針（本人の「著作権？」という気づきを汲む）:
 *  - **外へ出る共有画像（`AtMusicShareCard`）にはジャケットを入れない**。統計カードは
 *    SNS へ貼られるものなので、他人のジャケット画像を焼き込まない。
 *  - アプリの中の「よく聴いた曲」にだけ、曲ごとに小さく保存したサムネイルを出す。
 *    画面で見ているぶんには、音楽アプリと同じ「自分の再生履歴」の見た目になる。
 *  - 既定 ON・設定で OFF にできる（OFF にすると保存もしない）。
 *
 * 保存は [THUMB_PX] 角の JPEG（[JPEG_QUALITY]）で数KB。曲の数だけ増えるので
 * [MAX_FILES] 件を上限に、古いものから消す（[AtMusicArtRules.evictionPlan]）。
 * 書き込みは1本の裏スレッドで行い、同じ曲を何度も書き直さない
 * （[AtMusicArtRules.shouldAttempt] で失敗の連発も抑える）。
 */
object AtMusicArtCache {

    /** サムネイルを置くフォルダ（`filesDir` の下）。 */
    const val DIR_NAME = "at_music_art"

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "at-music-art").apply { isDaemon = true }
    }

    private val lock = Any()

    /**
     * 保存の世代（v1.9.12）。
     *
     * [clear] で増える。裏スレッドの保存は始めたときの世代を覚えておき、書き終わったときに
     * 世代が変わっていたら（＝その間に削除されたら）**書いたファイルをすぐ消す**。
     * v1.9.11 までは、統計のリセットと同時に飛んでいた保存が後から完了し、
     * 消したはずのサムネイルが復活していた。
     */
    private var generation = 0

    /** この起動で「もう保存した／試した」曲キー（毎秒のティックで何度も保存を積まない）。 */
    private val saved = HashSet<String>()
    private val lastAttemptAt = HashMap<String, Long>()

    /**
     * いま裏スレッドで保存中の曲キー → 予約したときの世代（v2.5.13）。
     *
     * 同じ曲を二重に積まない／ファイル未完成を消えたと誤認しないためのもの。
     * 世代も持つのは、clear() のあとに新しく同じ曲の保存が予約されたとき、
     * 古い保存の完了が新しい予約の印を消してしまわないようにするため。
     */
    private val pending = HashMap<String, Int>()

    private val _version = MutableStateFlow(0)

    /**
     * v2.5.12: サムネイルの保存・削除のたびに増える。
     *
     * 再生統計の画面は、曲が始まった直後（ジャケットの保存がまだ終わっていない）に
     * 一覧を描くことがある。従来は行を最初に描いたときの1回しか読み込まなかったため、
     * 後から保存されても音符アイコンのまま更新されなかった。画面はこれを見て読み直す。
     */
    val version: StateFlow<Int> = _version.asStateFlow()

    private fun bump() {
        _version.value = _version.value + 1
    }

    /** 曲（曲名＋アーティスト名）のキー。集計と同じものを使う。 */
    fun keyFor(title: String, artist: String): String = AtMusicTracker.songKey(title, artist)

    /** 保存するファイル名（曲キーのハッシュ）。 */
    fun fileName(key: String): String = AtMusicArtRules.fileName(key)

    /** サムネイルのフォルダ。 */
    fun dir(context: Context): File = File(context.applicationContext.filesDir, DIR_NAME)

    /** その曲のサムネイルのファイル（無ければ null）。 */
    fun fileFor(context: Context, title: String, artist: String): File? {
        if (title.isBlank() || artist.isBlank()) return null
        val file = File(dir(context), fileName(keyFor(title, artist)))
        return if (file.isFile && file.length() > 0L) file else null
    }

    /** 表示用に読み込む（無ければ null）。 */
    fun load(context: Context, title: String, artist: String): Bitmap? = try {
        val file = fileFor(context, title, artist)
        if (file == null) {
            null
        } else {
            val bitmap = BitmapFactory.decodeFile(file.absolutePath)
            if (bitmap == null) {
                // v2.5.13: 破損した画像ファイル（途中で切れた JPEG など）は削除し、
                //   「保存済み」の印も外して次の capture で保存し直せるようにする。
                onCorruptFile(file, keyFor(title, artist))
                null
            } else {
                bitmap
            }
        }
    } catch (_: Throwable) {
        null
    }

    /**
     * 復号できなかった画像ファイルを片付ける。
     *
     * 保存中の曲（pending）は書きかけの競合を避けるため触らない（保存が終われば
     * 書き直され、版が上がって画面も読み直す）。
     */
    private fun onCorruptFile(file: File, key: String) {
        var removed = false
        synchronized(lock) {
            if (key in pending) return
            if (file.exists()) runCatching { file.delete() }
            if (!file.exists()) {
                removed = true
                saved -= key
                lastAttemptAt.remove(key)
            }
        }
        if (removed) bump()
    }

    /**
     * 再生中の曲のジャケットを、必要なら裏で保存する。
     *
     * 1秒ティックから毎回呼ばれるので、ここでは何も重いことをしない
     * （設定の読み出し・メモリ上のフラグ・ファイルの有無だけ）。
     */
    fun capture(
        context: Context,
        title: String,
        artist: String,
        art: Bitmap?,
        nowElapsedMs: Long = SystemClock.elapsedRealtime()
    ) {
        if (title.isBlank() || artist.isBlank() || art == null) return
        val key = keyFor(title, artist)
        val appContext = context.applicationContext
        val source: Bitmap
        val startedGeneration: Int
        synchronized(lock) {
            if (key in saved) {
                // v2.5.12: 保存済みでも、ファイルが消えていれば（上限で古い順に消された等）
                //   もう一度保存し直す。保存中のあいだは二重に積まない。
                if (key in pending) return
                val existing = File(dir(appContext), fileName(key))
                if (existing.isFile && existing.length() > 0L) return
                saved -= key
                // 上限で追い出されて消えた場合は、失敗の連発を抑える間隔を待たずに
                // その場で保存し直せるようにする。
                lastAttemptAt.remove(key)
            }
            if (key in pending) return
            if (!AtMusicArtRules.shouldAttempt(nowElapsedMs, lastAttemptAt[key])) return
            if (!AtMusicRepository.isShowArt(context)) return
            // 記録してから投げる（同じ曲を何度も積まない）。
            lastAttemptAt[key] = nowElapsedMs
            saved += key
            // v1.9.15: 保存の予約と世代番号の取得を同じロックの中で行う。
            //   v1.9.12 はロックを離れてから世代を読んでいたため、その直前に
            //   clear() が走ると「削除後の世代」を拾ってしまい、保存し終わった
            //   古いタスクが自分を最新と誤認して、消したサムネイルを復活させていた。
            startedGeneration = generation
            pending[key] = startedGeneration
            source = art
        }
        executor.execute {
            val ok = save(appContext, key, source)
            synchronized(lock) {
                // 自分の予約（同じ世代のもの）だけを外す。clear() のあとに同じ曲が
                //   新しく予約されていたら、その印は残す。
                if (pending[key] == startedGeneration) pending.remove(key)
                if (!ok && generation == startedGeneration) saved -= key
            }
            if (ok && !isCurrentGeneration(startedGeneration)) {
                // 保存している間に削除された（統計のリセット）。書いたものをすぐ消す。
                // saved は clear() が空にしている。削除後に新しく予約された同じ曲の
                // 登録を消さないよう、ここでは saved に触らない。
                synchronized(lock) {
                    if (!isCurrentGeneration(startedGeneration)) {
                        runCatching { File(dir(appContext), fileName(key)).delete() }
                    }
                }
                return@execute
            }
            if (ok) bump()
        }
    }

    /** その世代がまだ最新か（[clear] されていないか）。 */
    private fun isCurrentGeneration(value: Int): Boolean = synchronized(lock) { generation == value }

    /** 保存したサムネイルの枚数（設定の説明に出す）。書きかけの一時ファイルは数えない。 */
    fun count(context: Context): Int = try {
        dir(context).listFiles()?.count { it.isFile && it.name.endsWith(FINAL_SUFFIX) } ?: 0
    } catch (_: Throwable) {
        0
    }

    /** すべてのサムネイルを消す（統計のリセット時に一緒に消す）。 */
    fun clear(context: Context) {
        synchronized(lock) {
            // v1.9.12: 飛んでいる保存を無効にする（保存が後から終わっても復活させない）。
            generation += 1
            saved.clear()
            lastAttemptAt.clear()
            pending.clear()
        }
        try {
            dir(context).listFiles()?.forEach { it.delete() }
        } catch (_: Throwable) {
            // 消せなくても表示には影響しない。
        }
        bump()
    }

    // ------------------------------------------------------------------ 保存 --

    private fun save(context: Context, key: String, source: Bitmap): Boolean {
        if (source.isRecycled) return false
        val dir = dir(context).apply { if (!isDirectory) mkdirs() }
        val file = File(dir, fileName(key))
        var temp: File? = null
        try {
            // v2.5.13: 前回の保存中にアプリが終了して残った .tmp を片付ける
            //   （保存は1本の裏スレッドで直列なので、ここで残っている .tmp は古いものだけ）。
            cleanupTempFiles(dir)
            // すでに同じファイルがあれば書き直さない（既存の正常な画像を上書きしない）。
            //   v2.5.13: 中身が壊れていないかも確かめ、復号できないファイルだけ作り直す。
            if (file.isFile && file.length() > 0L) {
                val existing = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
                if (existing != null) {
                    existing.recycle()
                    enforceLimit(context)
                    return true
                }
                runCatching { file.delete() }
            }
            val thumb = AtMusicArtRules.thumbnail(source) ?: return false
            val t = File(dir, file.name + TEMP_SUFFIX)
            temp = t
            // v2.5.12: 書きかけのファイルを画面が読むと、途中で切れた JPEG を
            //   復号できず「ジャケット無し」のまま固定される。いったん .tmp に
            //   書き終えてから一気に .jpg へ置き換え、完成したものだけを見せる。
            val written = try {
                java.io.FileOutputStream(t).use { out ->
                    thumb.compress(Bitmap.CompressFormat.JPEG, AtMusicArtRules.JPEG_QUALITY, out)
                }
            } finally {
                if (thumb !== source) thumb.recycle()
            }
            if (!written || !t.isFile || t.length() <= 0L) {
                runCatching { t.delete() }
                temp = null
                enforceLimit(context)
                return false
            }
            if (!replaceWithTemp(dir, file, t)) {
                runCatching { t.delete() }
                temp = null
                enforceLimit(context)
                return false
            }
            temp = null
        } catch (_: Throwable) {
            // 書き込めない（容量不足など）ときは、次にまた試す。既存の正常な画像は残す。
            temp?.let { runCatching { it.delete() } }
            enforceLimit(context)
            return false
        }
        // 保存できたときも、増えすぎた分は古いものから消す。
        enforceLimit(context)
        return true
    }

    /**
     * 一時ファイルを完成品へ置き換える（v2.5.13）。
     *
     * 置き換え先に古いファイルが残っていて rename できない環境でも、既存の正常な画像を
     * 失わないよう、退避 → 置換 → 不要になった退避を削除、の順で行う。
     * 置換に失敗したときは退避した元の画像を戻す。
     */
    private fun replaceWithTemp(dir: File, file: File, temp: File): Boolean {
        if (temp.renameTo(file)) return true
        if (!file.exists()) return temp.renameTo(file)
        val backup = File(dir, file.name + BACKUP_SUFFIX)
        runCatching { backup.delete() }
        if (!file.renameTo(backup)) return false
        val replaced = temp.renameTo(file)
        if (replaced) {
            runCatching { backup.delete() }
            return true
        }
        runCatching { backup.renameTo(file) }
        return false
    }

    /** 書きかけの一時ファイル（前回の保存中にアプリが終了して残ったもの）を削除する。 */
    private fun cleanupTempFiles(dir: File) {
        try {
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.endsWith(TEMP_SUFFIX)) runCatching { f.delete() }
            }
        } catch (_: Throwable) {
            // 消せなくても保存は続ける。
        }
    }

    /** 上限を超えたぶんを、古いものから消す。 */
    private fun enforceLimit(context: Context) {
        try {
            val files = dir(context).listFiles()
                ?.filter { it.isFile && it.name.endsWith(FINAL_SUFFIX) } ?: return
            if (files.size <= AtMusicArtRules.MAX_FILES) return
            val entries = files.map { AtMusicArtRules.ArtEntry(it.name, it.lastModified()) }
            val plan = AtMusicArtRules.evictionPlan(entries)
            plan.forEach { name -> File(dir(context), name).delete() }
        } catch (_: Throwable) {
            // 消せなくても表示には影響しない。
        }
    }

    /** テスト用: メモリ上のフラグを捨てる。 */
    internal fun forgetForTest() {
        synchronized(lock) {
            generation += 1
            saved.clear()
            lastAttemptAt.clear()
            pending.clear()
        }
    }

    /** テスト用: 保存の世代（削除との競合の確認に使う）。 */
    internal fun generationForTest(): Int = synchronized(lock) { generation }

    /** テスト用: 裏スレッドの書き込みが終わるのを待つ。 */
    internal fun awaitForTest() {
        val done = AtomicBoolean(false)
        executor.execute { done.set(true) }
        val deadline = System.currentTimeMillis() + 5_000L
        while (!done.get() && System.currentTimeMillis() < deadline) {
            Thread.sleep(5L)
        }
    }

    /** 完成したサムネイルの拡張子。 */
    private const val FINAL_SUFFIX = ".jpg"

    /** 書きかけの一時ファイルの拡張子。 */
    internal const val TEMP_SUFFIX = ".tmp"

    /** 置き換え中だけ使う退避ファイルの拡張子（v2.5.13）。 */
    internal const val BACKUP_SUFFIX = ".bak"
}

/**
 * v1.8.3: ジャケットのサムネイルに関する純粋な決まりごと（Android に触らない）。
 *
 * ファイル名・小さくする大きさ・古いものの消し方・試しすぎない間隔を、ユニットテストで
 * そのまま確かめられるようにここへ分けた。
 */
internal object AtMusicArtRules {

    /** サムネイルの1辺（px）。曲リストの 44dp 表示に 420dpi でも足りる大きさ。 */
    const val THUMB_PX = 96

    /** JPEG の品質。数KBに収めたいので 80。 */
    const val JPEG_QUALITY = 80

    /** 保存する枚数の上限。超えたら古いものから消す。 */
    const val MAX_FILES = 200

    /** 同じ曲を試す最短の間隔（ジャケットがまだ届いていない時に毎秒試さない）。 */
    const val RETRY_COOLDOWN_MS = 60_000L

    /** 消すかどうかを決めるための1件分。 */
    data class ArtEntry(val name: String, val lastModifiedMs: Long)

    /**
     * 曲キーから作るファイル名。SHA-256 の先頭20文字＋`.jpg`。
     *
     * 曲名・アーティスト名をそのままファイル名にすると、使えない文字（`/`・`:` など）と
     * 長すぎる名前で失敗するので、ハッシュにする。同じ曲はいつも同じ名前になる。
     */
    fun fileName(key: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        val hex = buildString(digest.size * 2) {
            digest.forEach { byte ->
                val value = byte.toInt() and 0xFF
                append(HEX[value ushr 4])
                append(HEX[value and 0x0F])
            }
        }
        return hex.take(20) + ".jpg"
    }

    /**
     * その曲をもう一度試してよいか。
     *
     * @param lastAttemptMs 前に試した時刻（無ければ null）
     */
    fun shouldAttempt(
        nowMs: Long,
        lastAttemptMs: Long?,
        cooldownMs: Long = RETRY_COOLDOWN_MS
    ): Boolean {
        if (lastAttemptMs == null) return true
        if (cooldownMs <= 0L) return true
        return nowMs - lastAttemptMs >= cooldownMs
    }

    /**
     * 上限 [maxFiles] を超えたときに消すファイル名（古い順）。
     *
     * 最終更新が古いものから消す。同じ時刻なら名前順（決まった順番にするため）。
     */
    fun evictionPlan(
        entries: List<ArtEntry>,
        maxFiles: Int = MAX_FILES
    ): List<String> {
        if (maxFiles < 0) return emptyList()
        val excess = entries.size - maxFiles
        if (excess <= 0) return emptyList()
        return entries
            .sortedWith(compareBy({ it.lastModifiedMs }, { it.name }))
            .take(excess)
            .map { it.name }
    }

    /**
     * 中央を正方形に切り出す範囲（left, top, size）。
     *
     * ジャケットは正方形のことが多いが、横長・縦長でも歪ませずに中央を残す。
     */
    fun squareCrop(width: Int, height: Int): IntArray {
        if (width <= 0 || height <= 0) return IntArray(3)
        val size = minOf(width, height)
        val left = (width - size) / 2
        val top = (height - size) / 2
        return intArrayOf(left, top, size)
    }

    /** 元の画像から、中央正方形を [THUMB_PX] 角へ縮小したもの（縮小できない時は null）。 */
    fun thumbnail(source: Bitmap, size: Int = THUMB_PX): Bitmap? {
        if (size <= 0) return null
        val crop = squareCrop(source.width, source.height)
        if (crop[2] <= 0) return null
        val square = if (source.width == crop[2] && source.height == crop[2]) {
            source
        } else {
            Bitmap.createBitmap(source, crop[0], crop[1], crop[2], crop[2])
        }
        if (square.width == size && square.height == size) return square
        val scaled = Bitmap.createScaledBitmap(square, size, size, true)
        if (scaled !== square && square !== source) square.recycle()
        return scaled
    }

    private const val HEX = "0123456789abcdef"
}
