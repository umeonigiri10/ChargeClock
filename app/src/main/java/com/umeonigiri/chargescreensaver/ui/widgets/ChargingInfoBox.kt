package com.umeonigiri.chargescreensaver.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.data.ChargingCell
import com.umeonigiri.chargescreensaver.data.ChargingCellKind
import com.umeonigiri.chargescreensaver.ui.AppIcons

/**
 * 充電情報をまとめた1つの枠（v2.0.0）。
 *
 * 状態・速度・温度・電圧・電力・残り時間の予測を、複数のカードに分けず
 * 原則1つの角丸枠の中にセルとして並べる。取得できなかった値は
 * [ChargingCell] 自体が作られないので、空のセルは表示されない。
 */
/**
 * v2.1.4: 充電情報セルの項目数に応じた文字サイズ・余白・段組みのスタイル。
 *  - 1〜2個: 1列で大きめ・余裕のある間隔
 *  - 3〜4個: 2列×2行の標準サイズ
 *  - 5個以上: 2列で、カード内に収まるよう少しコンパクト
 */
private data class ChargingCellsStyle(
    val labelSp: Float,
    val valueSp: Float,
    val subSp: Float,
    val iconDp: Float,
    val cellHorizontalPaddingDp: Float,
    val cellVerticalPaddingDp: Float,
    val labelValueSpacerDp: Float,
    val dividerHeightDp: Float,
    val rowDividerPaddingDp: Float
)

private fun chargingCellsColumns(cellCount: Int): Int = if (cellCount <= 2) 1 else 2

private fun chargingCellsStyle(cellCount: Int, compact: Boolean): ChargingCellsStyle = when {
    cellCount <= 2 -> if (compact) {
        ChargingCellsStyle(
            labelSp = 10.5f,
            valueSp = 14.5f,
            subSp = 10f,
            iconDp = 12.5f,
            cellHorizontalPaddingDp = 6f,
            cellVerticalPaddingDp = 1f,
            labelValueSpacerDp = 2f,
            dividerHeightDp = 30f,
            rowDividerPaddingDp = 5f
        )
    } else {
        ChargingCellsStyle(
            labelSp = 12f,
            valueSp = 17f,
            subSp = 11.5f,
            iconDp = 15f,
            cellHorizontalPaddingDp = 8f,
            cellVerticalPaddingDp = 2f,
            labelValueSpacerDp = 3f,
            dividerHeightDp = 40f,
            rowDividerPaddingDp = 9f
        )
    }
    cellCount <= 4 -> if (compact) {
        ChargingCellsStyle(
            labelSp = 9f,
            valueSp = 12f,
            subSp = 9f,
            iconDp = 11f,
            cellHorizontalPaddingDp = 6f,
            cellVerticalPaddingDp = 0f,
            labelValueSpacerDp = 1f,
            dividerHeightDp = 24f,
            rowDividerPaddingDp = 3f
        )
    } else {
        ChargingCellsStyle(
            labelSp = 10f,
            valueSp = 13f,
            subSp = 10f,
            iconDp = 12f,
            cellHorizontalPaddingDp = 6f,
            cellVerticalPaddingDp = 0f,
            labelValueSpacerDp = 2f,
            dividerHeightDp = 30f,
            rowDividerPaddingDp = 4f
        )
    }
    else -> if (compact) {
        ChargingCellsStyle(
            labelSp = 8f,
            valueSp = 10.5f,
            subSp = 8f,
            iconDp = 10f,
            cellHorizontalPaddingDp = 3f,
            cellVerticalPaddingDp = 0f,
            labelValueSpacerDp = 1f,
            dividerHeightDp = 18f,
            rowDividerPaddingDp = 1.5f
        )
    } else {
        ChargingCellsStyle(
            labelSp = 8.5f,
            valueSp = 11.5f,
            subSp = 8.5f,
            iconDp = 10.5f,
            cellHorizontalPaddingDp = 4f,
            cellVerticalPaddingDp = 0f,
            labelValueSpacerDp = 1f,
            dividerHeightDp = 22f,
            rowDividerPaddingDp = 2.5f
        )
    }
}

@Composable
internal fun ChargingInfoBox(
    cells: List<ChargingCell>,
    containerColor: Color,
    titleColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    subtleColor: Color,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    columns: Int = 3,
    /**
     * v2.2.2: スタック内でカード背景ごと枠いっぱいに広げる（[LocalStackPageFill]）。
     * false（単体カード）では従来どおり中身の自然な高さのカードになる。
     */
    stretch: Boolean = false
) {
    if (cells.isEmpty()) return
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(if (compact) 16.dp else 20.dp),
        modifier = if (stretch) modifier.fillMaxHeight() else modifier
    ) {
        // v2.2.2: stretch のときはカード本体を枠いっぱいに広げ、グリッドは歪めず中央揃え。
        Box(
            modifier = Modifier
                .then(if (stretch) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .padding(horizontal = 10.dp, vertical = if (compact) 4.dp else 6.dp),
            contentAlignment = Alignment.Center
        ) {
            ChargingCellsGrid(
                cells = cells,
                columns = columns,
                titleColor = titleColor,
                secondaryColor = secondaryColor,
                accentColor = accentColor,
                subtleColor = subtleColor,
                style = chargingCellsStyle(cells.size, compact),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * v2.0.2: 充電関連（バッテリー残量＋充電情報）を1つの枠にまとめた表示。
 *
 * 左側に大きなバッテリー残量（% とプログレスバー、充電方式）、右側にそれ以外の
 * 充電情報（状態・速度・温度・電圧・電力・予測時間）を整理して並べる。
 * 取得できなかった項目は [cells] に含まれないので空のマスは出ない。
 * [showBatteryPart] が false のときは右の充電情報だけ、[cells] が空のときは
 * 左の残量だけを表示する（1枠のまま崩れない）。
 */
@Composable
internal fun CombinedChargingBox(
    levelPercent: Int,
    progress: Float,
    plugLabel: String,
    showPlugBolt: Boolean,
    cells: List<ChargingCell>,
    containerColor: Color,
    titleColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    subtleColor: Color,
    barTrackColor: Color,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showBatteryPart: Boolean = true,
    batteryNumberSp: Float = if (compact) 48f else 68f,
    /**
     * v2.2.2: スタック内でカード背景ごと枠いっぱいに広げる（[LocalStackPageFill]）。
     * false（単体カード）では従来どおり中身の自然な高さのカードになる。
     */
    stretch: Boolean = false
) {
    if (!showBatteryPart && cells.isEmpty()) return
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(if (compact) 16.dp else 20.dp),
        modifier = if (stretch) modifier.fillMaxHeight() else modifier
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .then(if (stretch) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .padding(
                    horizontal = if (compact) 8.dp else 12.dp,
                    vertical = if (compact) 5.dp else 8.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            val twoSided = showBatteryPart && cells.isNotEmpty()
            val cellCount = cells.size
            // v2.1.4: 項目数に応じて段組み・文字サイズ・余白を切り替える。
            val cellColumns = chargingCellsColumns(cellCount)
            val cellsStyle = chargingCellsStyle(cellCount, compact)
            if (twoSided) {
                val batteryWeight = when {
                    cellCount <= 2 -> 0.42f
                    cellCount >= 5 -> 0.40f
                    else -> 0.46f
                }
                val dividerHeight = when {
                    cellCount <= 2 -> if (compact) 60.dp else 104.dp
                    cellCount >= 5 -> if (compact) 46.dp else 76.dp
                    else -> if (compact) 54.dp else 92.dp
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BatteryLevelBlock(
                        levelPercent = levelPercent,
                        progress = progress,
                        plugLabel = plugLabel,
                        showPlugBolt = showPlugBolt,
                        titleColor = titleColor,
                        secondaryColor = secondaryColor,
                        accentColor = accentColor,
                        barTrackColor = barTrackColor,
                        compact = compact,
                        numberSp = batteryNumberSp,
                        modifier = Modifier.weight(batteryWeight)
                    )
                    VerticalDivider(
                        modifier = Modifier
                            .height(dividerHeight)
                            .padding(horizontal = if (compact) 4.dp else 8.dp),
                        thickness = 1.dp,
                        color = subtleColor
                    )
                    ChargingCellsGrid(
                        cells = cells,
                        columns = cellColumns,
                        titleColor = titleColor,
                        secondaryColor = secondaryColor,
                        accentColor = accentColor,
                        subtleColor = subtleColor,
                        style = cellsStyle,
                        modifier = Modifier.weight(1f - batteryWeight)
                    )
                }
            } else if (showBatteryPart) {
                // v2.1.4: 右の情報セルが 0 個のときは、残量を中央にゆったり大きく見せる。
                BatteryLevelBlock(
                    levelPercent = levelPercent,
                    progress = progress,
                    plugLabel = plugLabel,
                    showPlugBolt = showPlugBolt,
                    titleColor = titleColor,
                    secondaryColor = secondaryColor,
                    accentColor = accentColor,
                    barTrackColor = barTrackColor,
                    compact = compact,
                    numberSp = batteryNumberSp,
                    spacious = true,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                ChargingCellsGrid(
                    cells = cells,
                    columns = cellColumns,
                    titleColor = titleColor,
                    secondaryColor = secondaryColor,
                    accentColor = accentColor,
                    subtleColor = subtleColor,
                    style = cellsStyle,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun BatteryLevelBlock(
    levelPercent: Int,
    progress: Float,
    plugLabel: String,
    showPlugBolt: Boolean,
    titleColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    barTrackColor: Color,
    compact: Boolean,
    numberSp: Float,
    spacious: Boolean = false,
    modifier: Modifier = Modifier
) {
    val effectiveNumberSp = if (spacious) numberSp * 1.16f else numberSp
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "$levelPercent",
                color = titleColor,
                style = TextStyle(
                    fontSize = effectiveNumberSp.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    letterSpacing = (-2).sp
                ),
                maxLines = 1
            )
            Text(
                text = "%",
                color = titleColor,
                fontSize = (effectiveNumberSp * 0.46f).sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(
                    start = 2.dp,
                    bottom = (effectiveNumberSp * 0.12f).dp
                )
            )
        }
        Spacer(modifier = Modifier.height(if (compact) { if (spacious) 4.dp else 2.dp } else { if (spacious) 8.dp else 5.dp }))
        val barHeight = when {
            compact -> if (spacious) 12.dp else 10.dp
            else -> if (spacious) 20.dp else 16.dp
        }
        val radius = barHeight / 2f
        Box(
            modifier = Modifier
                .fillMaxWidth(if (spacious) 0.86f else 0.9f)
                .height(barHeight)
                .clip(RoundedCornerShape(radius))
                .background(barTrackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(radius))
                    .background(accentColor)
            )
        }
        if (plugLabel.isNotBlank()) {
            Spacer(modifier = Modifier.height(if (compact) { if (spacious) 5.dp else 3.dp } else { if (spacious) 10.dp else 7.dp }))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showPlugBolt) {
                    Icon(
                        imageVector = AppIcons.Bolt,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(
                            if (compact) { if (spacious) 13.dp else 11.dp } else { if (spacious) 20.dp else 16.dp }
                        )
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                }
                Text(
                    text = plugLabel,
                    color = secondaryColor,
                    fontSize = if (compact) { if (spacious) 11.5.sp else 10.sp } else { if (spacious) 17.sp else 14.sp },
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ChargingCellsGrid(
    cells: List<ChargingCell>,
    columns: Int,
    titleColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    subtleColor: Color,
    style: ChargingCellsStyle,
    modifier: Modifier = Modifier
) {
    val cols = columns.coerceAtLeast(1)
    Column(modifier = modifier) {
        val rows = cells.chunked(cols)
        rows.forEachIndexed { rowIndex, rowCells ->
            if (rowIndex > 0) {
                HorizontalDivider(
                    color = subtleColor.copy(alpha = subtleColor.alpha * 0.55f),
                    thickness = 1.dp,
                    modifier = Modifier.padding(vertical = style.rowDividerPaddingDp.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (col in 0 until cols) {
                    val cell = rowCells.getOrNull(col)
                    if (cell != null) {
                        ChargingInfoCell(
                            cell = cell,
                            titleColor = titleColor,
                            secondaryColor = secondaryColor,
                            accentColor = accentColor,
                            style = style,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    if (col < cols - 1 && rowCells.getOrNull(col + 1) != null) {
                        VerticalDivider(
                            modifier = Modifier.height(style.dividerHeightDp.dp),
                            thickness = 1.dp,
                            color = subtleColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChargingInfoCell(
    cell: ChargingCell,
    titleColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    style: ChargingCellsStyle,
    modifier: Modifier = Modifier
) {
    val icon = when (cell.kind) {
        ChargingCellKind.TEMPERATURE -> AppIcons.Thermostat
        ChargingCellKind.ESTIMATE -> AppIcons.Schedule
        else -> AppIcons.Bolt
    }
    Column(
        modifier = modifier.padding(
            horizontal = style.cellHorizontalPaddingDp.dp,
            vertical = style.cellVerticalPaddingDp.dp
        ),
        verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(style.iconDp.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = cell.label,
                color = secondaryColor,
                fontSize = style.labelSp.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(style.labelValueSpacerDp.dp))
        Text(
            text = cell.value,
            color = titleColor,
            fontSize = style.valueSp.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
        if (!cell.sub.isNullOrBlank()) {
            Text(
                text = cell.sub,
                color = secondaryColor,
                fontSize = style.subSp.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
