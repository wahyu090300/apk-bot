package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BbmaCandle
import com.example.model.BbmaSetupType
import com.example.model.MarketPair
import com.example.model.SignalDirection
import com.example.ui.theme.BbBandCyan
import com.example.ui.theme.BbMidGold
import com.example.ui.theme.BearishCoral
import com.example.ui.theme.BullishEmerald
import com.example.ui.theme.Ema50Orange
import com.example.ui.theme.Ma10HighPurple
import com.example.ui.theme.Ma10LowIndigo
import com.example.ui.theme.Ma5HighMagenta
import com.example.ui.theme.Ma5LowTeal
import com.example.ui.theme.MonoPriceStyle
import com.example.ui.theme.WaitAmber
import kotlin.math.max
import kotlin.math.min

@Composable
fun SetupTooltipBadge(
    setupType: BbmaSetupType,
    direction: SignalDirection,
    onTooltipClick: (BbmaSetupType) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when {
        setupType == BbmaSetupType.WAIT || direction == SignalDirection.NEUTRAL -> WaitAmber
        direction == SignalDirection.BUY -> BullishEmerald
        else -> BearishCoral
    }
    val container = accent.copy(alpha = 0.14f)

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onTooltipClick(setupType) }
            .testTag("setup_tooltip_${setupType.code.lowercase()}"),
        color = container,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(accent, CircleShape)
            )
            val label = if (setupType == BbmaSetupType.WAIT) {
                "WAIT"
            } else {
                "${setupType.code} • ${direction.label}"
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                contentDescription = "Cara membaca sinyal ${setupType.code}",
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupEducationSheet(
    setupType: BbmaSetupType,
    onDismiss: () -> Unit
) {
    val accent = when (setupType) {
        BbmaSetupType.WAIT -> WaitAmber
        BbmaSetupType.CSAK -> BbBandCyan
        BbmaSetupType.CSM -> BullishEmerald
        BbmaSetupType.REENTRY -> BbMidGold
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = accent.copy(alpha = 0.16f),
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = accent
                        )
                    }
                }
                Column {
                    Text(
                        text = setupType.fullTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Panduan Cepat BBMA Oma Ally",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = setupType.definition,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Kriteria & Tindakan Disarankan",
                style = MaterialTheme.typography.titleSmall,
                color = accent
            )

            setupType.validationChecklist.forEach { point ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = point,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BbmaCandlestickChart(
    candles: List<BbmaCandle>,
    pair: MarketPair,
    entryPrice: Double?,
    stopLoss: Double?,
    takeProfit: Double?,
    showBbBands: Boolean,
    showMa5: Boolean,
    showMa10: Boolean,
    showEma50: Boolean,
    onToggleBb: () -> Unit,
    onToggleMa5: () -> Unit,
    onToggleMa10: () -> Unit,
    onToggleEma50: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = candles.takeLast(38)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (visible.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Belum ada data grafik untuk ditampilkan",
                    style = MaterialTheme.typography.bodyMedium,
                    color = labelColor
                )
            }
        } else {
            val allValues = buildList {
                visible.forEach { b ->
                    add(b.candle.high)
                    add(b.candle.low)
                    if (showBbBands) {
                        b.bbTop?.let { add(it) }
                        b.bbLow?.let { add(it) }
                    }
                    if (showEma50) b.ema50?.let { add(it) }
                }
                entryPrice?.let { add(it) }
                stopLoss?.let { add(it) }
                takeProfit?.let { add(it) }
            }
            val rawMin = allValues.minOrNull() ?: 0.0
            val rawMax = allValues.maxOrNull() ?: 1.0
            val pad = max((rawMax - rawMin) * 0.08, pair.pipSize * 4.0)
            val minP = rawMin - pad
            val maxP = rawMax + pad
            val range = max(maxP - minP, 1e-6)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(235.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val leftMargin = 8.dp.toPx()
                    val rightMargin = 8.dp.toPx()
                    val topMargin = 10.dp.toPx()
                    val bottomMargin = 10.dp.toPx()
                    val chartW = size.width - leftMargin - rightMargin
                    val chartH = size.height - topMargin - bottomMargin

                    fun yFor(price: Double): Float {
                        val norm = ((price - minP) / range).toFloat().coerceIn(0f, 1f)
                        return topMargin + chartH * (1f - norm)
                    }

                    // Horizontal subtle grid lines
                    for (step in 0..3) {
                        val y = topMargin + (chartH / 3f) * step
                        drawLine(
                            color = gridColor,
                            start = Offset(leftMargin, y),
                            end = Offset(size.width - rightMargin, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val count = visible.size
                    val slotW = chartW / count.toFloat()
                    val bodyW = (slotW * 0.58f).coerceIn(3.dp.toPx(), 12.dp.toPx())

                    fun xFor(index: Int): Float = leftMargin + slotW * index + slotW / 2f

                    // Bollinger Band Fill & Lines
                    if (showBbBands) {
                        drawBbEnvelope(visible, ::xFor, ::yFor)
                        drawIndicatorLine(visible.map { it.bbTop }, BbBandCyan, 1.4.dp.toPx(), ::xFor, ::yFor)
                        drawIndicatorLine(visible.map { it.bbMid }, BbMidGold, 1.5.dp.toPx(), ::xFor, ::yFor)
                        drawIndicatorLine(visible.map { it.bbLow }, BbBandCyan, 1.4.dp.toPx(), ::xFor, ::yFor)
                    }

                    if (showEma50) {
                        drawIndicatorLine(visible.map { it.ema50 }, Ema50Orange, 1.8.dp.toPx(), ::xFor, ::yFor)
                    }
                    if (showMa10) {
                        drawIndicatorLine(visible.map { it.ma10High }, Ma10HighPurple, 1.1.dp.toPx(), ::xFor, ::yFor)
                        drawIndicatorLine(visible.map { it.ma10Low }, Ma10LowIndigo, 1.1.dp.toPx(), ::xFor, ::yFor)
                    }
                    if (showMa5) {
                        drawIndicatorLine(visible.map { it.ma5High }, Ma5HighMagenta, 1.2.dp.toPx(), ::xFor, ::yFor)
                        drawIndicatorLine(visible.map { it.ma5Low }, Ma5LowTeal, 1.2.dp.toPx(), ::xFor, ::yFor)
                    }

                    // Draw OHLC Candlesticks
                    visible.forEachIndexed { idx, bar ->
                        val c = bar.candle
                        val xCenter = xFor(idx)
                        val isBull = c.close >= c.open
                        val candleColor = if (isBull) BullishEmerald else BearishCoral

                        drawLine(
                            color = candleColor,
                            start = Offset(xCenter, yFor(c.high)),
                            end = Offset(xCenter, yFor(c.low)),
                            strokeWidth = 1.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        val openY = yFor(c.open)
                        val closeY = yFor(c.close)
                        val topY = min(openY, closeY)
                        val heightPx = max(kotlin.math.abs(closeY - openY), 2.dp.toPx())
                        drawRect(
                            color = candleColor,
                            topLeft = Offset(xCenter - bodyW / 2f, topY),
                            size = Size(bodyW, heightPx)
                        )
                    }

                    // Active TP / SL / Entry levels
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    entryPrice?.let {
                        val y = yFor(it)
                        drawLine(
                            color = BbMidGold,
                            start = Offset(leftMargin, y),
                            end = Offset(size.width - rightMargin, y),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }
                    takeProfit?.let {
                        val y = yFor(it)
                        drawLine(
                            color = BullishEmerald,
                            start = Offset(leftMargin, y),
                            end = Offset(size.width - rightMargin, y),
                            strokeWidth = 1.3.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }
                    stopLoss?.let {
                        val y = yFor(it)
                        drawLine(
                            color = BearishCoral,
                            start = Offset(leftMargin, y),
                            end = Offset(size.width - rightMargin, y),
                            strokeWidth = 1.3.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }
                }

                // Price scale labels on top-right and bottom-right
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = pair.formatPrice(maxP),
                        style = MonoPriceStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = labelColor
                    )
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = pair.formatPrice(minP),
                        style = MonoPriceStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = labelColor
                    )
                }
            }

            // Interactive Indicator Legend Toggles
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IndicatorToggleChip("BB 20", BbBandCyan, showBbBands, onToggleBb)
                IndicatorToggleChip("MA5 H/L", Ma5HighMagenta, showMa5, onToggleMa5)
                IndicatorToggleChip("MA10 H/L", Ma10HighPurple, showMa10, onToggleMa10)
                IndicatorToggleChip("EMA 50", Ema50Orange, showEma50, onToggleEma50)
            }
        }
    }
}

@Composable
private fun IndicatorToggleChip(
    label: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = if (enabled) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (enabled) color.copy(alpha = 0.5f) else Color.Transparent)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(if (enabled) color else MaterialTheme.colorScheme.outline, CircleShape)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun DrawScope.drawIndicatorLine(
    values: List<Double?>,
    color: Color,
    strokeWidthPx: Float,
    xFor: (Int) -> Float,
    yFor: (Double) -> Float
) {
    val path = Path()
    var started = false
    values.forEachIndexed { idx, value ->
        if (value != null) {
            val x = xFor(idx)
            val y = yFor(value)
            if (!started) {
                path.moveTo(x, y)
                started = true
            } else {
                path.lineTo(x, y)
            }
        }
    }
    if (started) {
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawBbEnvelope(
    candles: List<BbmaCandle>,
    xFor: (Int) -> Float,
    yFor: (Double) -> Float
) {
    val topPoints = mutableListOf<Offset>()
    val lowPoints = mutableListOf<Offset>()
    candles.forEachIndexed { idx, bar ->
        val top = bar.bbTop
        val low = bar.bbLow
        if (top != null && low != null) {
            val x = xFor(idx)
            topPoints.add(Offset(x, yFor(top)))
            lowPoints.add(Offset(x, yFor(low)))
        }
    }
    if (topPoints.size < 2) return
    val fillPath = Path().apply {
        moveTo(topPoints.first().x, topPoints.first().y)
        for (p in topPoints.drop(1)) lineTo(p.x, p.y)
        for (p in lowPoints.reversed()) lineTo(p.x, p.y)
        close()
    }
    drawPath(fillPath, color = BbBandCyan.copy(alpha = 0.07f))
}
