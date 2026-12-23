package com.umeonigiri.chargescreensaver.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import com.umeonigiri.chargescreensaver.notifications.NotificationIconColorMode

/**
 * 通知カードのアイコンの色フィルター（v1.4.7）。
 *
 * アルバムアートのカラー設定（オリジナル / Material You / モノクロ）と同じ計算で、
 * 通知カードのアイコン（送信者のアイコンと右下のアプリの小アイコン）に色をかける。
 * 焼き付き防止のためのモノクロ化ではなく、ユーザーが選んだ見た目なので、
 * 画面全体の Material You の有無とは別に扱う。
 */
@Composable
internal fun rememberNotificationIconFilter(mode: NotificationIconColorMode): ColorFilter? {
    val materialYouColor = MaterialTheme.colorScheme.primary
    return remember(mode, materialYouColor) {
        when (mode) {
            NotificationIconColorMode.ORIGINAL -> null
            NotificationIconColorMode.MONOCHROME -> grayscaleFilter()
            NotificationIconColorMode.MATERIAL_YOU -> materialYouFilter(materialYouColor)
        }
    }
}

/** 彩度を 0 にする（白黒）。 */
private fun grayscaleFilter(): ColorFilter =
    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/**
 * 1 色だけの濃淡にする（テーマ色で染める）。
 * 元の明るさは残るので、アイコンの形や柄はそのまま分かる。
 */
private fun materialYouFilter(color: Color): ColorFilter {
    val r = (color.red * 0.85f + 0.15f).coerceIn(0f, 1f)
    val g = (color.green * 0.85f + 0.15f).coerceIn(0f, 1f)
    val b = (color.blue * 0.85f + 0.15f).coerceIn(0f, 1f)
    return ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.2126f * r, 0.7152f * r, 0.0722f * r, 0f, 0f,
                0.2126f * g, 0.7152f * g, 0.0722f * g, 0f, 0f,
                0.2126f * b, 0.7152f * b, 0.0722f * b, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
}
