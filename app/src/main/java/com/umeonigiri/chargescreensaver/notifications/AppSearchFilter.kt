package com.umeonigiri.chargescreensaver.notifications

/**
 * アプリ一覧の検索フィルター（表示名・パッケージ名の部分一致）。
 * Android 非依存なのでテストできる。
 */
object AppSearchFilter {
    fun matches(label: String, packageName: String, query: String): Boolean {
        val normalized = query.trim()
        if (normalized.isEmpty()) return true
        return label.contains(normalized, ignoreCase = true) ||
            packageName.contains(normalized, ignoreCase = true)
    }
}
