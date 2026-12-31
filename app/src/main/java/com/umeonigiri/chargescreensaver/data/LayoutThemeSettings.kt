package com.umeonigiri.chargescreensaver.data

/**
 * v2.5.29: 設定画面全体のテーマ（MainActivity の ChargeClockTheme）に使う設定を、
 * 編集中のプロファイル（本番／疑似）で「いまアクティブなレイアウト」の appearance から作る。
 *
 * これまで設定画面のテーマは共通設定（AppSettings の旧 materialYouSource / useMaterialYou）を
 * 直接読んでいたため、レイアウトごとの appearance（LayoutAppearanceEditor）で
 * 「ジャケット色ベース ↔ 壁紙ベース」や Material You の ON/OFF を変えても
 * 設定画面・at Music のテーマ色に反映されなかった（v2.5.29 で修正）。
 *
 * レイアウトのアプリ保存先（LayoutRepository の library / realPlan / pseudoPlan）が
 * 更新されると、この関数の結果も自動的に変わる（レイアウトの保存・選択・適用に即追従）。
 */
fun AppSettings.withActiveLayoutAppearance(
    profile: SettingsProfile,
    library: LayoutLibrary,
    realPlan: ProfileLayoutPlan,
    pseudoPlan: ProfileLayoutPlan,
    minuteOfDay: Int
): AppSettings {
    val plan = when (profile) {
        SettingsProfile.REAL_SCREENSAVER -> realPlan
        SettingsProfile.PSEUDO_SCREENSAVER -> pseudoPlan
    }
    val definition = LayoutResolver.resolveWithRule(library, plan, minuteOfDay).definition
    return withLayoutVisibility(definition)
}
