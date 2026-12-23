package com.umeonigiri.chargescreensaver.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// v2.1.16: 設定画面まわりで重複していた小さな UI 部品・定型ロジックをここへ集約した。

/** 設定内のグループを区切る共通の細い区切り線。 */
@Composable
internal fun SettingsGroupDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        thickness = 1.dp,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

/** [raw] を [step] 刻みに丸め、[range] に収める。 */
internal fun snapSliderToStep(raw: Float, range: IntRange, step: Int): Int {
    val safeStep = step.coerceAtLeast(1)
    val snapped = ((raw + safeStep / 2f) / safeStep).toInt() * safeStep
    return snapped.coerceIn(range.first, range.last)
}

/**
 * [SliderState] を現在値 [value] へ追従させる定型（ドラッグ中は上書きしない）。
 * [resetKey] が変わると状態を作り直す。
 */
@Composable
internal fun rememberSyncedSliderState(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    resetKey: Any? = range
): SliderState {
    val state = remember(resetKey) { SliderState(value, steps, range) }
    LaunchedEffect(value) {
        if (!state.isDragging && state.value != value) state.value = value
    }
    return state
}

/**
 * 1行の割合（%）スライダー。step 刻みに丸めて [onChange] へ渡す。
 *
 * [fontSizeSp] で文字の大きさ、[showRangeLabels] で両端の min/max ラベルを出す（ニュース設定用）。
 */
@Composable
internal fun PercentSliderRow(
    label: String,
    value: Int,
    range: IntRange,
    step: Int,
    display: String,
    fontSizeSp: Float = 13f,
    showRangeLabels: Boolean = false,
    onChange: (Int) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val state = rememberSyncedSliderState(
        value = value.toFloat(),
        range = range.first.toFloat()..range.last.toFloat()
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = if (showRangeLabels) Alignment.CenterVertically else Alignment.Top
        ) {
            Text(
                text = label,
                color = colorScheme.onSurface,
                fontSize = fontSizeSp.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = display,
                color = colorScheme.primary,
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Slider(
            state = state,
            onValueChange = { raw ->
                val snapped = snapSliderToStep(raw, range, step)
                state.value = snapped.toFloat().coerceIn(range.first.toFloat(), range.last.toFloat())
                haptics.sliderTick(snapped.toFloat())
                onChange(snapped)
            },
            onValueChangeFinished = { haptics.sliderReleased() },
            modifier = Modifier.semantics { stateDescription = "$label $display" },
            colors = SliderDefaults.colors(
                thumbColor = colorScheme.primary,
                activeTrackColor = colorScheme.primary,
                inactiveTrackColor = colorScheme.surfaceContainerHigh
            )
        )
        if (showRangeLabels) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${range.first}",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 10.sp
                )
                Text(
                    text = "${range.last}",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 10.sp
                )
            }
        }
    }
}

/**
 * v2.0.3: スロット操作の小さなピルボタン。
 * v2.1.5: [singleLine] を true にすると、ラベルを折り返さず 1 行（収まらない分は省略）に固定する。
 * プリセットの「編集」「プレビュー」「カスタムとしてコピー」を 1 行に並べるために使う。
 */
@Composable
internal fun SlotPillButton(
    text: String,
    enabled: Boolean = true,
    active: Boolean = false,
    singleLine: Boolean = false,
    horizontalPadding: androidx.compose.ui.unit.Dp = 12.dp,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = when {
            active -> colorScheme.primaryContainer
            enabled -> colorScheme.surfaceContainerHigh
            else -> colorScheme.surfaceContainerHigh.copy(alpha = 0.45f)
        },
        contentColor = when {
            active -> colorScheme.onPrimaryContainer
            enabled -> colorScheme.onSurface
            else -> colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        },
        shape = CircleShape
    ) {
        Text(
            text = text,
            color = when {
                active -> colorScheme.onPrimaryContainer
                enabled -> colorScheme.onSurface
                else -> colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            },
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = if (singleLine) 1 else Int.MAX_VALUE,
            softWrap = !singleLine,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 7.dp)
        )
    }
}
