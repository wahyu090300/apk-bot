package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BbmaSetupType
import com.example.model.LiveScanResult
import com.example.model.MarketPair
import com.example.model.SignalDirection
import com.example.model.Timeframe
import com.example.ui.components.BbmaCandlestickChart
import com.example.ui.components.SetupTooltipBadge
import com.example.ui.theme.BearishCoral
import com.example.ui.theme.BullishEmerald
import com.example.ui.theme.MonoPriceStyle
import com.example.ui.theme.WaitAmber
import com.example.ui.viewmodel.ScannerUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ScannerScreen(
    state: ScannerUiState,
    onSelectPair: (MarketPair) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onRefreshPair: () -> Unit,
    onScanAllPairs: () -> Unit,
    onTooltipClick: (BbmaSetupType) -> Unit,
    onToggleIndicator: (bb: Boolean?, ma5: Boolean?, ma10: Boolean?, ema50: Boolean?) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Market Session & Liquidity Header
        item {
            SessionStatusCard(state = state, onRefresh = onRefreshPair)
        }

        // 2. Pair Selector Row
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Pilih Instrumen (Forex Major & Gold)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(MarketPair.entries) { pair ->
                        FilterChip(
                            selected = state.selectedPair == pair,
                            onClick = { onSelectPair(pair) },
                            label = {
                                Text(
                                    text = pair.code,
                                    fontWeight = if (state.selectedPair == pair) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("pair_chip_${pair.code.lowercase()}")
                        )
                    }
                }
            }
        }

        // 3. Timeframe Selector Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Timeframe.entries.forEach { tf ->
                    val selected = state.selectedTimeframe == tf
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectTimeframe(tf) }
                            .testTag("tf_chip_${tf.code.lowercase()}"),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = if (selected) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        } else null
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tf.code,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }

        // 4. Error Banner if API call failed
        item {
            AnimatedVisibility(
                visible = state.errorMessage != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = state.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = onRefreshPair) {
                            Text("Coba Lagi")
                        }
                    }
                }
            }
        }

        // 5. Price & Interactive BBMA Candlestick Chart Card
        item {
            ChartCard(
                state = state,
                onToggleIndicator = onToggleIndicator
            )
        }

        // 6. Active BBMA Signal Card (CSAK / CSM / REENTRY / WAIT)
        item {
            state.currentScan?.let { scan ->
                ActiveSignalCard(scan = scan, onTooltipClick = onTooltipClick)
            }
        }

        // 7. Quick Multi-Pair Market Scanner
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pemindai Semua Pair (${state.selectedTimeframe.code})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Ketuk pair untuk membuka grafik & level entry",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onScanAllPairs,
                    enabled = !state.isScanningAll,
                    modifier = Modifier.testTag("scan_all_button")
                ) {
                    if (state.isScanningAll) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Memindai...")
                    } else {
                        Icon(
                            imageVector = Icons.Default.Radar,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Pindai Semua")
                    }
                }
            }
        }

        items(MarketPair.entries) { pair ->
            val quick = state.quickScans[pair]
            QuickPairScanRow(
                pair = pair,
                scan = quick,
                isSelected = state.selectedPair == pair,
                onSelect = { onSelectPair(pair) },
                onTooltipClick = onTooltipClick
            )
        }
    }
}

@Composable
private fun SessionStatusCard(
    state: ScannerUiState,
    onRefresh: () -> Unit
) {
    val session = state.sessionStatus
    val statusColor = when {
        session.isWeekendClosed -> BearishCoral
        session.isHighLiquidity -> BullishEmerald
        else -> WaitAmber
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            statusColor.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.0f)
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = statusColor.copy(alpha = 0.18f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = statusColor
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = session.liquidityLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = statusColor
                        )
                        Text(
                            text = "• ${session.activeSessions.joinToString("/")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = session.guidanceMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_scanner_button")
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Muat ulang harga pasar"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartCard(
    state: ScannerUiState,
    onToggleIndicator: (bb: Boolean?, ma5: Boolean?, ma10: Boolean?, ema50: Boolean?) -> Unit
) {
    val scan = state.currentScan
    val pair = state.selectedPair
    val isUp = (scan?.priceChangePercent ?: 0.0) >= 0.0
    val changeColor = if (isUp) BullishEmerald else BearishCoral

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = "${pair.code} • ${pair.displayName}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${pair.category} • TF ${state.selectedTimeframe.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (scan != null) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = pair.formatPrice(scan.currentPrice),
                            style = MonoPriceStyle.copy(
                                fontSize = MaterialTheme.typography.headlineSmall.fontSize,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val sign = if (isUp) "+" else ""
                        Text(
                            text = "$sign${"%.2f".format(scan.priceChangePercent)}%",
                            style = MonoPriceStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                            color = changeColor
                        )
                    }
                }
            }

            if (state.isLoading && scan == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(235.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "Mengambil data candlestick real-time...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val activeSignal = scan?.takeIf { it.setupType != BbmaSetupType.WAIT }
                BbmaCandlestickChart(
                    candles = scan?.candles.orEmpty(),
                    pair = pair,
                    entryPrice = activeSignal?.entryPrice,
                    stopLoss = activeSignal?.stopLoss,
                    takeProfit = activeSignal?.takeProfit,
                    showBbBands = state.showBbBands,
                    showMa5 = state.showMa5,
                    showMa10 = state.showMa10,
                    showEma50 = state.showEma50,
                    onToggleBb = { onToggleIndicator(!state.showBbBands, null, null, null) },
                    onToggleMa5 = { onToggleIndicator(null, !state.showMa5, null, null) },
                    onToggleMa10 = { onToggleIndicator(null, null, !state.showMa10, null) },
                    onToggleEma50 = { onToggleIndicator(null, null, null, !state.showEma50) }
                )
            }
        }
    }
}

@Composable
private fun ActiveSignalCard(
    scan: LiveScanResult,
    onTooltipClick: (BbmaSetupType) -> Unit
) {
    val accent = when {
        scan.setupType == BbmaSetupType.WAIT -> WaitAmber
        scan.direction == SignalDirection.BUY -> BullishEmerald
        else -> BearishCoral
    }
    val timeFormat = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SetupTooltipBadge(
                    setupType = scan.setupType,
                    direction = scan.direction,
                    onTooltipClick = onTooltipClick
                )
                Column(horizontalAlignment = Alignment.End) {
                    if (scan.validityScore > 0) {
                        Text(
                            text = "Validitas ${scan.validityScore}%",
                            style = MonoPriceStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                            color = if (scan.validityScore >= 80) BullishEmerald else WaitAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Close • ${timeFormat.format(Date(scan.candleTimestampSec * 1000L))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = scan.reasonSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (scan.reentryZoneLow != null && scan.reentryZoneHigh != null && scan.setupType != BbmaSetupType.WAIT) {
                Surface(
                    color = accent.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Zona Re-entry LWMA 5/10",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${scan.pair.formatPrice(scan.reentryZoneLow)} – ${scan.pair.formatPrice(scan.reentryZoneHigh)}",
                            style = MonoPriceStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            scan.mtfValidation?.let { mtf ->
                val mtfColor = if (mtf.isConfirmed) BullishEmerald else WaitAmber
                Surface(
                    color = mtfColor.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(mtfColor, CircleShape)
                        )
                        Text(
                            text = "MTF ${mtf.lowerTimeframe.code}: ${mtf.detail}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (scan.setupType != BbmaSetupType.WAIT && scan.riskReward > 0.0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PriceMetricPill(
                        label = "ENTRY",
                        value = scan.pair.formatPrice(scan.entryPrice),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    PriceMetricPill(
                        label = "STOP LOSS",
                        value = scan.pair.formatPrice(scan.stopLoss),
                        color = BearishCoral,
                        modifier = Modifier.weight(1f)
                    )
                    PriceMetricPill(
                        label = "TAKE PROFIT",
                        value = scan.pair.formatPrice(scan.takeProfit),
                        color = BullishEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    PriceMetricPill(
                        label = "R:R",
                        value = "1:${"%.1f".format(scan.riskReward)}",
                        color = WaitAmber,
                        modifier = Modifier.weight(0.85f)
                    )
                }
            }

            scan.cautionNotice?.let { notice ->
                Surface(
                    color = WaitAmber.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = WaitAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceMetricPill(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MonoPriceStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickPairScanRow(
    pair: MarketPair,
    scan: LiveScanResult?,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onTooltipClick: (BbmaSetupType) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onSelect)
            .testTag("quick_pair_${pair.code.lowercase()}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pair.code,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = pair.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (scan != null) {
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.padding(end = 10.dp)
                ) {
                    Text(
                        text = pair.formatPrice(scan.currentPrice),
                        style = MonoPriceStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize)
                    )
                    if (scan.riskReward > 0.0) {
                        Text(
                            text = "RR 1:${"%.1f".format(scan.riskReward)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                SetupTooltipBadge(
                    setupType = scan.setupType,
                    direction = scan.direction,
                    onTooltipClick = onTooltipClick
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Autorenew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Ketuk pindai",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
