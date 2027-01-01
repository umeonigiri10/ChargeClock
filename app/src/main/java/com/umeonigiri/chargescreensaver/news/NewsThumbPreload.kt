package com.umeonigiri.chargescreensaver.news

/**
 * ニュースカードのサムネイルを、スライド前に先読みする対象を決める（v2.6.1）。
 *
 * スワイプで隣のページを描き始めた最初のフレームから画像を出すには、その画像が
 * すでに [NewsImageLoader] のメモリキャッシュにある必要がある。そこで現在の記事が
 * 決まった時点で、前後の記事（次の記事・前の記事）のサムネイルを温めておく。
 * Android の型を持たない純粋な計算だけにして、そのままユニットテストできる。
 */
object NewsThumbPreload {

    /**
     * 先読みする隣の記事の番号（次の記事 → 前の記事の順、重複なし）。
     * 記事が1件以下のときは隣が無いので空。記事が2件のときは次の記事と前の記事が
     * 同じ番号になるので1つだけ返す。
     */
    fun neighborIndexes(current: Int, count: Int): List<Int> {
        if (count <= 1) return emptyList()
        return listOf(
            NewsSwipeGesture.nextIndex(current, count),
            NewsSwipeGesture.previousIndex(current, count)
        ).distinct()
    }

    /**
     * 先読みするサムネイルの URL（[articles] の [current] 番目の記事に対する、前後の記事の画像）。
     * 画像の無い記事・空の URL は飛ばし、同じ URL が重なるときは1回だけ返す。
     */
    fun imageUrls(articles: List<NewsArticle>, current: Int): List<String> {
        if (articles.isEmpty()) return emptyList()
        return neighborIndexes(current, articles.size)
            .mapNotNull { index -> articles.getOrNull(index)?.imageUrl }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
}
