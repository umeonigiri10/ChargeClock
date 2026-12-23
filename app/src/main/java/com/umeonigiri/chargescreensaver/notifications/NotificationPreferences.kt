package com.umeonigiri.chargescreensaver.notifications

/**
 * 通知カードに出すアイコンの色（v1.4.7）。
 *
 * アルバムアートのカラー設定（`AlbumArtColorMode`）と同じ3択にして、
 * 充電画面全体のトーンを揃えられるようにする。
 * - [ORIGINAL]：通知元のアイコンをそのまま（従来の見た目）
 * - [MATERIAL_YOU]：端末のテーマ色（primary）で染める
 * - [MONOCHROME]：白黒にする
 */
enum class NotificationIconColorMode(val label: String, val description: String) {
    ORIGINAL("オリジナル", "通知元のアイコンをそのまま表示します"),
    MATERIAL_YOU("Material You", "端末のテーマ色（Material You）でアイコンを染めます"),
    MONOCHROME("モノクロ", "アイコンを白黒にします");
}

/**
 * 通知カードの表示設定。
 * どのアプリの通知を出すかは、インストール済みアプリ一覧から選んだパッケージ名の集合で持つ。
 * 初期状態は「未選択（空集合）」＝何も表示しない。
 *
 * v1.4.7: 「すべてのアプリから通知を受け取る」([allowAllApps]) を足した。
 * ON のあいだは個別選択に関わらず、インストール済みのアプリすべての通知を出す
 * （個別選択はそのまま残しておくので、OFF に戻すと前の選択に戻る）。
 * アイコンの色は [iconColorMode] で選ぶ（既定は従来どおり [NotificationIconColorMode.ORIGINAL]）。
 */
data class NotificationPreferences(
    val enabled: Boolean = true,
    val selectedPackages: Set<String> = emptySet(),
    val showBody: Boolean = true,
    /** すべてのアプリから通知を受け取る（個別選択より優先）。 */
    val allowAllApps: Boolean = false,
    val iconColorMode: NotificationIconColorMode = NotificationIconColorMode.ORIGINAL
) {
    fun isPackageSelected(packageName: String?): Boolean =
        !packageName.isNullOrBlank() && (allowAllApps || selectedPackages.contains(packageName))

    /** 選択件数（表示用）。 */
    val selectedCount: Int get() = selectedPackages.size

    /** 「すべてのアプリ」が ON で、実際に対象が全アプリになっているか。 */
    val isAllAppsSelected: Boolean get() = allowAllApps
}

/**
 * SharedPreferences への読み書きを、Android 非依存の関数として切り出したもの。
 * 読み込みはキーごとの取得関数、書き込みは保存するキーと値の対応表を返す。
 */
object NotificationPreferencesStorage {
    const val KEY_ENABLED = "notificationDisplayEnabled"
    const val KEY_SELECTED_APPS = "notificationSelectedApps"
    const val KEY_SHOW_BODY = "notificationShowBody"
    const val KEY_ALLOW_ALL_APPS = "notificationAllowAllApps"
    const val KEY_ICON_COLOR_MODE = "notificationIconColorMode"

    fun read(
        getBoolean: (String) -> Boolean?,
        getStringSet: (String) -> Set<String>?,
        getString: (String) -> String? = { null }
    ): NotificationPreferences = NotificationPreferences(
        enabled = getBoolean(KEY_ENABLED) ?: true,
        selectedPackages = getStringSet(KEY_SELECTED_APPS)?.filter { it.isNotBlank() }?.toSet()
            ?: emptySet(),
        showBody = getBoolean(KEY_SHOW_BODY) ?: true,
        allowAllApps = getBoolean(KEY_ALLOW_ALL_APPS) ?: false,
        iconColorMode = enumOrDefault(
            name = getString(KEY_ICON_COLOR_MODE),
            fallback = NotificationIconColorMode.ORIGINAL
        )
    )

    fun writeBooleans(preferences: NotificationPreferences): Map<String, Boolean> = mapOf(
        KEY_ENABLED to preferences.enabled,
        KEY_SHOW_BODY to preferences.showBody,
        KEY_ALLOW_ALL_APPS to preferences.allowAllApps
    )

    fun writeStrings(preferences: NotificationPreferences): Map<String, String> = mapOf(
        KEY_ICON_COLOR_MODE to preferences.iconColorMode.name
    )

    fun writeSelectedPackages(preferences: NotificationPreferences): Set<String> =
        preferences.selectedPackages.filter { it.isNotBlank() }.toSet()

    /** 保存された名前から enum を戻す。未保存・壊れた値は [fallback]。 */
    inline fun <reified T : Enum<T>> enumOrDefault(name: String?, fallback: T): T =
        name?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback
}
