package com.umeonigiri.chargescreensaver.service

/**
 * アルバムアートのデコード結果を「曲キー」ごとに保持するキャッシュ。
 *
 * v1.0.12: Apple Music などのメディアアプリは、曲が変わった瞬間に
 * 「曲名・アーティストだけ更新され、アートはまだ null」のメタデータを先に通知し、
 * 数十〜数百ms 後にアート付きでもう一度通知してくることが多い。
 *
 * v1.0.10〜11 は「キーが同じならキャッシュを返す」だけだったため、
 * 1回目の null をそのままキャッシュしてしまい、2回目のアート付き更新でも
 * 同じキーだからと取り直さず、次の曲からジャケットが出なくなっていた。
 *
 * ここでは保持しているアートが無効（null / recycle 済みなど）なら、
 * キーが同じでも必ず [fetch] を呼び直す。null はキャッシュとして確定させない。
 * 同じ曲キーのまま画像だけ差し替わったケースも、元画像の同一性（[AlbumArtCache.art] の stamp）で拾う。
 *
 * Android の Bitmap に依存しない純粋なロジックなので、JVM のユニットテストで検証する。
 */
class AlbumArtCache<Art : Any>(
    /** 保持しているアートがまだ表示に使えるか。recycle 済みの Bitmap を弾くために使う。 */
    private val isValid: (Art) -> Boolean = { true }
) {
    var cachedKey: String? = null
        private set

    var cachedArt: Art? = null
        private set

    /** 保持しているアートの元になった画像（Bitmap インスタンスや URI）。 */
    private var cachedStamp: Any? = null

    /** 表示に使えるアートを保持しているか。 */
    val hasUsableArt: Boolean
        get() = cachedArt?.let(isValid) == true

    /**
     * v2.3.18: スタンプの比較。Bitmap は参照が同じ、URI 文字列などは値が同じなら同一とみなす。
     * （MediaController.metadata の読み直しで String は別インスタンスになることがあるため）
     */
    private fun sameStamp(a: Any?, b: Any?): Boolean =
        a === b || (a != null && b != null && a == b)

    /**
     * [key] に対応するアートを返す。[key] が null なら空にする。
     * 保持しているアートが有効でキーも同じときだけ [fetch] を省く。
     * [stamp] には元画像の同一性を渡す。同じ曲キーでも画像が差し替わったら取り直す。
     */
    fun art(key: String?, stamp: Any? = null, fetch: () -> Art?): Art? {
        if (key == null) {
            clear()
            return null
        }
        val current = cachedArt
        if (key == cachedKey && sameStamp(stamp, cachedStamp) && current != null && isValid(current)) {
            return current
        }

        val fetched = fetch()?.takeIf(isValid)
        cachedKey = key
        cachedStamp = stamp
        cachedArt = fetched
        return fetched
    }

    /**
     * v2.3.18: 取得せずに、[key]・[stamp] に一致する有効なキャッシュだけを返す（非同期取得用）。
     */
    fun peek(key: String?, stamp: Any? = null): Art? {
        if (key == null) return null
        val current = cachedArt
        return if (key == cachedKey && sameStamp(stamp, cachedStamp) && current != null && isValid(current)) {
            current
        } else {
            null
        }
    }

    /**
     * v2.3.18: 同じ曲キーなら、画像が差し替わって取得中のあいだも保持中の有効なアートを返す
     * （ジャケットが一瞬消えてちらつかないようにする）。
     */
    fun peekKey(key: String?): Art? {
        if (key == null || key != cachedKey) return null
        val current = cachedArt
        return if (current != null && isValid(current)) current else null
    }

    /**
     * v2.3.18: バックグラウンド取得の結果を保存する。null・無効なアートは保存しない
     * （null を確定させない従来の性質を守る）。
     */
    fun store(key: String?, stamp: Any?, art: Art?) {
        if (key == null || art == null || !isValid(art)) return
        cachedKey = key
        cachedStamp = stamp
        cachedArt = art
    }

    /** キーが変わったときに呼ぶ。次の取得は必ず [art] の [fetch] から。 */
    fun forget() {
        cachedKey = null
        cachedStamp = null
        cachedArt = null
    }

    fun clear() {
        forget()
    }
}
